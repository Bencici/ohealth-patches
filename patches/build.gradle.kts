import com.android.tools.r8.CompilationMode
import com.android.tools.r8.D8
import com.android.tools.r8.D8Command
import com.android.tools.r8.OutputMode
import com.android.tools.r8.utils.ArchiveResourceProvider
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import ru.vyarus.gradle.plugin.animalsniffer.AnimalSniffer

plugins {
    // Fails the build if the patches file uses JDK APIs that do not exist on Android.
    alias(libs.plugins.animalsniffer)
}

group = "app.ohealth"

patches {
    about {
        name = "Patchs OHealth de ben-3"
        description = "Corrige OHealth pour que les phases de sommeil arrivent dans Santé Connect"
        source = "https://github.com/Bencici/ohealth-patches"
        author = "ben-3"
        contact = "https://github.com/Bencici/ohealth-patches/issues"
        website = "https://github.com/Bencici/ohealth-patches"
        license = "GPLv3"
    }
}

// region Code Java ajouté à OHealth

// Copie minimale de l'API Android utilisée par ce code. À part : le contrôle d'API Android 26 doit voir
// ces appels, alors qu'il ignore les classes de son classpath.
val stubsAndroid: SourceSet = sourceSets.create("stubsAndroid")

// Copies minimales des classes d'OHealth qu'utilise ce code (mêmes noms, mêmes signatures).
// Elles servent à compiler et aux tests, mais n'entrent jamais dans le DEX ajouté à OHealth :
// à l'exécution, ce sont les vraies classes d'OHealth qui répondent.
val stubs: SourceSet = sourceSets.create("stubs") {
    compileClasspath += stubsAndroid.output
}

// Le code ajouté à OHealth. Le modèle Morphe le compilerait comme projet Android, ce qui demande
// le SDK Android ; ici javac et D8 suffisent (voir dexExtension).
val extension: SourceSet = sourceSets.create("extension") {
    compileClasspath += stubs.output + stubsAndroid.output
}

// Outils pour le PC : fabriquer l'APK patché (voir fabriquerApk).
val outils: SourceSet = sourceSets.create("outils") {
    compileClasspath += sourceSets["main"].output + sourceSets["main"].compileClasspath
    runtimeClasspath += sourceSets["main"].output + sourceSets["main"].runtimeClasspath
}

sourceSets.test {
    compileClasspath += extension.output + stubs.output + stubsAndroid.output + outils.output
    runtimeClasspath += extension.output + stubs.output + stubsAndroid.output + outils.output
}

listOf(stubs, stubsAndroid, extension).forEach { sourceSet ->
    // Java 8 : la concaténation de chaînes passe par StringBuilder, sans invokedynamic,
    // donc D8 n'a rien à « désucrer » et n'a pas besoin de android.jar.
    tasks.named<JavaCompile>(sourceSet.compileJavaTaskName) {
        options.release = 8
        // Sans quoi Java 17 sous Windows lirait mal les accents.
        options.encoding = "UTF-8"
        options.compilerArgs.add("-Xlint:-options")
    }
    tasks.named<KotlinCompile>(sourceSet.getCompileTaskName("kotlin")) {
        compilerOptions.jvmTarget = JvmTarget.JVM_1_8
    }
}

val extensionDexDir = layout.buildDirectory.dir("generated/extension-dex")

val dexExtension = tasks.register("dexExtension") {
    description = "Compile le code Java ajouté à OHealth en DEX : extensions/ohealth.mpe."
    group = "build"

    val classes = extension.output.classesDirs
    val stubClasses = stubs.output.classesDirs + stubsAndroid.output.classesDirs
    inputs.files(classes)
    inputs.files(stubClasses)
    outputs.dir(extensionDexDir)

    doLast {
        val output = extensionDexDir.get().asFile.apply {
            deleteRecursively()
            resolve("extensions").mkdirs()
        }
        val workDir = temporaryDir.apply {
            deleteRecursively()
            mkdirs()
        }

        D8.run(
            D8Command.builder()
                .addProgramFiles(classes.asFileTree.matching { include("**/*.class") }.files.map { it.toPath() })
                .addClasspathFiles(stubClasses.files.filter { it.exists() }.map { it.toPath() })
                .setMode(CompilationMode.RELEASE)
                .setMinApiLevel(26)
                .setDisableDesugaring(true)
                .setOutput(workDir.toPath(), OutputMode.DexIndexed)
                .build()
        )

        workDir.resolve("classes.dex").copyTo(output.resolve("extensions/ohealth.mpe"))
    }
}

tasks.processResources {
    from(dexExtension)
    // Les conditions de Morphe demandent que ces avis accompagnent aussi le paquet publié (.mpp).
    from(rootProject.files("LICENSE", "NOTICE"))
}

// endregion

// Separate configuration so gson is available at runtime for the
// generatePatchesList task but never bundled into the APK.
val patchListGeneratorClasspath = configurations.create("patchListGeneratorClasspath")

dependencies {
    compileOnly(libs.gson)
    patchListGeneratorClasspath(libs.gson)

    // Patch « Spoof signature » de Morphe, réutilisé par le patch de signature.
    implementation(libs.morphe.patches.library)

    // Pour attendre la fin des patchs dans l'outil qui fabrique l'APK (fourni à l'exécution par le patcheur).
    "outilsImplementation"(libs.kotlinx.coroutines.core)

    testImplementation(kotlin("test"))
    testImplementation(platform(libs.junit.bom))
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.junit.platform.launcher)

    // Android API level 26 is the minimum API the patches are compiled for (see buildAndroid).
    signature(libs.android.api.signature) { artifact { type = "signature" } }
}

animalsniffer {
    // Checking only the compiled sources would miss bundled dependencies,
    // so the whole patches file is checked by checkAndroidApi below.
    sourceSets = emptyList()
}

tasks {
    val patchesFile = jar.flatMap { it.archiveFile }

    register<JavaExec>("generatePatchesList") {
        description = "Build patch with patch list"

        dependsOn(build)

        classpath = sourceSets["main"].runtimeClasspath + patchListGeneratorClasspath
        mainClass.set("util.PatchListGeneratorKt")
        argumentProviders.add(CommandLineArgumentProvider {
            listOf(patchesFile.get().asFile.absolutePath)
        })
    }

    // Runs D8 on every class in the patches file (the patches and all bundled dependencies)
    // but outputs class files instead of dex, so the check sees the code as it runs on Android,
    // after D8 has replaced methods it backports such as List.of() and Optional.isEmpty().
    val desugarPatchesClasses = register("desugarPatchesClasses") {
        val classpath = sourceSets["main"].compileClasspath
        val output = layout.buildDirectory.file("animalsniffer/patches-desugared.jar")

        inputs.file(patchesFile)
        inputs.files(classpath)
        outputs.file(output)

        doLast {
            val patchesPath = patchesFile.get().asFile.toPath()
            val outputPath = output.get().asFile.toPath()

            D8.run(
                D8Command.builder()
                    .addProgramResourceProvider(ArchiveResourceProvider.fromArchive(patchesPath, true))
                    .addClasspathFiles(classpath.files.filter { it.exists() }.map { it.toPath() })
                    .setMode(CompilationMode.DEBUG)
                    .setMinApiLevel(26)
                    .setOutput(outputPath, OutputMode.ClassFile)
                    .build()
            )
        }
    }

    val extractPatchesClasses = register<Sync>("extractPatchesClasses") {
        from(desugarPatchesClasses.map { zipTree(it.outputs.files.singleFile) }) {
            include("**/*.class")
        }
        into(layout.buildDirectory.dir("animalsniffer/patches-classes"))
    }

    val checkAndroidApi = register<AnimalSniffer>("checkAndroidApi") {
        description = "Checks that the patches file only uses APIs available on Android."
        group = "verification"

        source(extractPatchesClasses)
        classpath = sourceSets["main"].compileClasspath
        animalsnifferSignatures = configurations["signature"]
        animalsnifferClasspath = configurations["animalsniffer"]
        // Only used to show source lines in the report.
        sourcesDirs = sourceSets["main"].allSource.sourceDirectories
        reports.text.outputLocation = layout.buildDirectory.file("reports/animalsniffer/patches.text")
        reports.csv.outputLocation = layout.buildDirectory.file("reports/animalsniffer/patches.csv")
    }

    // Le code ajouté à OHealth tourne sur le téléphone : il ne doit utiliser que l'API Android 26.
    val checkExtensionAndroidApi = register<AnimalSniffer>("checkExtensionAndroidApi") {
        description = "Vérifie que le code ajouté à OHealth n'utilise que l'API Android 26."
        group = "verification"

        source(extension.output.classesDirs)
        classpath = stubs.output.classesDirs
        animalsnifferSignatures = configurations["signature"]
        animalsnifferClasspath = configurations["animalsniffer"]
        sourcesDirs = extension.allSource.sourceDirectories
        reports.text.outputLocation = layout.buildDirectory.file("reports/animalsniffer/extension.text")
        reports.csv.outputLocation = layout.buildDirectory.file("reports/animalsniffer/extension.csv")
    }

    check {
        dependsOn(checkAndroidApi, checkExtensionAndroidApi)
    }

    // buildAndroid does not depend on check.
    named("buildAndroid") {
        dependsOn(checkAndroidApi, checkExtensionAndroidApi)
    }

    test {
        useJUnitPlatform()
        // Le test d'application des patchs ouvre un APK de 150 Mo.
        maxHeapSize = "6g"
        // Morphe garde en mémoire ce que chaque empreinte a trouvé : un second patchage dans le même
        // processus viserait encore les classes du premier. Un processus par classe de test, donc.
        forkEvery = 1
        jvmArgs("-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8")
        // L'APKM (ou APK) d'OHealth pour ce test : OHEALTH_APK, sinon celui rangé dans le dossier du projet.
        // Sans aucun des deux, le test est ignoré.
        val apkmDuProjet = rootDir.listFiles { fichier -> fichier.extension == "apkm" }?.maxByOrNull { it.lastModified() }
        (providers.environmentVariable("OHEALTH_APK").orNull ?: apkmDuProjet?.absolutePath)
            ?.let { environment("OHEALTH_APK", it) }
        testLogging {
            events("passed", "skipped", "failed")
            showStandardStreams = true
        }
    }

    register<JavaExec>("fabriquerApk") {
        description = "Applique les patchs à l'APKM d'OHealth (celui du projet par défaut) et signe l'APK : [-Papkm=…] [-Pcopie] [-Pjournal] [-Psortie=…]"
        group = "build"

        classpath = outils.runtimeClasspath
        mainClass.set("app.ohealth.outils.FabriquerApkKt")
        maxHeapSize = "6g"
        // Accents lisibles dans la console Windows.
        jvmArgs("-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8")
        args(
            listOfNotNull(
                providers.gradleProperty("apkm").orNull?.let { "--apkm=$it" },
                providers.gradleProperty("sortie").orNull?.let { "--sortie=$it" },
                // Les APK vont dans le dossier du projet (exclus de git).
                "--dossier=${rootDir.absolutePath}",
                providers.gradleProperty("cle").orNull?.let { "--cle=$it" },
                if (providers.gradleProperty("copie").isPresent) "--copie" else null,
                if (providers.gradleProperty("journal").isPresent) "--journal" else null,
            )
        )
    }

    register<JavaExec>("inspecterApk") {
        description = "Diagnostic : affiche le bytecode de classes d'un APK : -Papk=… -Pclasses=Lcom/a/,Lcom/b/"
        group = "help"

        classpath = outils.runtimeClasspath
        mainClass.set("app.ohealth.outils.InspecterKt")
        maxHeapSize = "4g"
        jvmArgs("-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8")
        args(
            listOfNotNull(providers.gradleProperty("apk").orNull) +
                providers.gradleProperty("classes").orNull.orEmpty().split(',').filter { it.isNotBlank() }
        )
    }

    // Used by gradle-semantic-release-plugin.
    publish {
        dependsOn("generatePatchesList")
    }
}
