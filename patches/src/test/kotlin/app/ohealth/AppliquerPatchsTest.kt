package app.ohealth

import app.morphe.patcher.PatcherResult
import app.morphe.patcher.patch.packageMetadata
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceXml
import app.ohealth.outils.apkAPatcher
import app.ohealth.outils.appliquer
import app.ohealth.outils.nouveauPatcher
import app.ohealth.patches.copie.copieOHealthPatch
import app.ohealth.patches.journal.journalDiagnosticPatch
import app.ohealth.patches.shared.Compatibilite
import app.ohealth.patches.signature.controleSignaturePatch
import app.ohealth.patches.signature.signatureOriginePatch
import app.ohealth.patches.sommeil.envoiAutomatiquePatch
import app.ohealth.patches.sommeil.phasesSommeilPatch
import app.ohealth.patches.sommeil.renvoiCompletPatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile
import kotlin.io.path.createTempDirectory
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

private const val PHASES_SOMMEIL = "Lapp/ohealth/extension/PhasesSommeil;"

/**
 * Applique les patchs au vrai OHealth, puis vérifie le bytecode obtenu.
 *
 * Il faut l'APKM (ou l'APK) d'OHealth : variable d'environnement OHEALTH_APK. Sans elle, le test est ignoré.
 */
class AppliquerPatchsTest {
    @Test
    fun `les patchs s'appliquent a OHealth et produisent le bytecode attendu`() {
        val entree = System.getenv("OHEALTH_APK")?.let(::File)
        assumeTrue(entree != null && entree.isFile, "OHEALTH_APK n'indique pas l'APKM d'OHealth")

        val dossierTravail = createTempDirectory("ohealth-test").toFile()
        try {
            val apk = apkAPatcher(entree!!, dossierTravail)
            val original = lireClasses(apk)

            val resultat = nouveauPatcher(apk, dossierTravail).use { patcher ->
                patcher.appliquer(setOf(inspection, verificationTache, phasesSommeilPatch, envoiAutomatiquePatch, renvoiCompletPatch, controleSignaturePatch, signatureOriginePatch))
                patcher.get()
            }
            val patche = original + lireClasses(resultat)

            verifierPhasesSommeil(patche)
            verifierControleSignature(patche)
            verifierRenvoiComplet(patche)
            verifierEnvoiAutomatique(patche)
            verifierReferencesExtension(patche, original)
            assertNotNull(patche["Lapp/morphe/extension/signature/SignatureSpoof;"], "extension « Spoof signature » absente")
        } finally {
            dossierTravail.deleteRecursively()
        }
    }

    private fun verifierPhasesSommeil(classes: Map<String, ClassDef>) {
        val next = classes.values.flatMap { it.methods }.single { methode ->
            methode.name == "next" &&
                methode.parameterTypes == listOf("Lcom/heytap/databaseengine/model/CommonBackBean;") &&
                methode.chaines().any { it.endsWith("sleepdaystat.SleepDayStat") }
        }
        // Le patcheur peut d'abord copier p1 dans un registre bas (move-object/from16) :
        // on vérifie que le premier appel de la méthode est celui du patch.
        val premierAppel = next.instructions().first { (it as? ReferenceInstruction)?.reference is MethodReference }
        assertTrue(premierAppel.opcode in setOf(Opcode.INVOKE_STATIC, Opcode.INVOKE_STATIC_RANGE))
        val appel = (premierAppel as ReferenceInstruction).reference as MethodReference
        assertEquals(PHASES_SOMMEIL, appel.definingClass)
        assertEquals("completer", appel.name)
        // L'argument est bien p1, le résultat lu dans la base : le dernier registre de la méthode
        // (p0 = this, p1 = CommonBackBean).
        val p1 = next.implementation!!.registerCount - 1
        val registres = when (premierAppel) {
            is RegisterRangeInstruction -> (premierAppel.startRegister until premierAppel.startRegister + premierAppel.registerCount).toList()
            is FiveRegisterInstruction -> listOf(premierAppel.registerC).take(premierAppel.registerCount)
            else -> fail("appel inattendu : $premierAppel")
        }
        assertEquals(listOf(p1), registres)
        println("Phases de sommeil : ${next.definingClass}->next appelle d'abord PhasesSommeil.completer")
    }

    /**
     * Bouton de l'écran Santé Connect : juste avant d'ouvrir les réglages, il appelle la réponse aux autorisations
     * (celle qui lance l'envoi complet) avec l'ensemble des autorisations demandées par l'écran.
     */
    private fun verifierRenvoiComplet(classes: Map<String, ClassDef>) {
        val ecran = classes.getValue("Lcom/heytap/health/dataShare/HealthConnectActivity;")
        val reponse = ecran.methods.single { "has all permissions" in it.chaines() }
        val bouton = ecran.methods.single { methode ->
            methode.parameterTypes == listOf(ecran.type, "Landroid/view/View;") &&
                methode.instructions().any { ((it as? ReferenceInstruction)?.reference as? MethodReference)?.name == "goToHCSettings" }
        }
        val instructions = bouton.instructions()
        val reglages = instructions.indexOfFirst { ((it as? ReferenceInstruction)?.reference as? MethodReference)?.name == "goToHCSettings" }
        val appel = instructions.subList(0, reglages).last { it.opcode == Opcode.INVOKE_STATIC || it.opcode == Opcode.INVOKE_STATIC_RANGE }
        val reference = (appel as ReferenceInstruction).reference as MethodReference
        assertEquals("${reponse.definingClass}->${reponse.name}", "${reference.definingClass}->${reference.name}")
        val lecture = instructions.subList(0, reglages).last { it.opcode == Opcode.IGET_OBJECT }
        val champ = (lecture as ReferenceInstruction).reference as FieldReference
        assertEquals("Ljava/util/Set;", champ.type)
        assertNotNull(ecran.fields.singleOrNull { it.name == champ.name && it.type == champ.type }, "champ $champ absent")
        // p0 = l'écran (méthode statique), puis l'ensemble lu juste avant.
        val p0 = bouton.implementation!!.registerCount - bouton.parameterTypes.size
        val registres = (appel as FiveRegisterInstruction).let { listOf(it.registerC, it.registerD) }
        assertEquals(listOf(p0, (lecture as com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction).registerA), registres)
        println("Renvoi complet : le bouton Santé Connect appelle ${reponse.name} avec ${champ.name}")
    }

    private fun verifierControleSignature(classes: Map<String, ClassDef>) {
        val controle = classes.values.flatMap { it.methods }.single { "sig count" in it.chaines() }
        assertEquals(Opcode.RETURN_VOID, controle.instructions().first().opcode)
        val echec = classes.values.flatMap { it.methods }.single { "doOnCheckFailed..." in it.chaines() }
        assertEquals(Opcode.RETURN_VOID, echec.instructions().first().opcode)
        println("Contrôle de signature : ${controle.definingClass}->${controle.name} rend la main aussitôt")
    }

    /**
     * Le code Java ajouté est compilé contre des copies des classes d'OHealth : chaque méthode ou champ
     * d'OHealth qu'il utilise doit exister dans le vrai OHealth, sinon il planterait sur le téléphone.
     */
    private fun verifierReferencesExtension(patche: Map<String, ClassDef>, original: Map<String, ClassDef>) {
        val extension = patche.values.filter { it.type.startsWith("Lapp/ohealth/extension/") }
        assertTrue(extension.isNotEmpty(), "code Java ajouté absent")

        val references = extension.flatMap { it.methods }.flatMap { methode ->
            methode.instructions().mapNotNull { (it as? ReferenceInstruction)?.reference }
        }
        var verifiees = 0
        references.forEach { reference ->
            when (reference) {
                is MethodReference -> if (reference.definingClass.startsWith("Lcom/heytap/")) {
                    trouverMethode(original, reference) ?: fail("Absent d'OHealth : $reference")
                    verifiees++
                }
                is FieldReference -> if (reference.definingClass.startsWith("Lcom/heytap/")) {
                    fail("Le code ajouté ne devrait pas lire de champ d'OHealth : $reference")
                }
            }
        }
        assertTrue(verifiees > 0)
        println("Code ajouté : $verifiees appels vers OHealth, tous présents dans l'appli")
    }

    private fun trouverMethode(classes: Map<String, ClassDef>, reference: MethodReference): Method? {
        var type: String? = reference.definingClass
        while (type != null) {
            val classe = classes[type] ?: return null
            classe.methods.firstOrNull {
                it.name == reference.name &&
                    it.parameterTypes == reference.parameterTypes &&
                    it.returnType == reference.returnType
            }?.let { return it }
            type = classe.superclass
        }
        return null
    }
}

/** Même démarche, avec les patchs « copie » et « journal » : dans une autre classe, donc un autre processus (voir forkEvery). */
class AppliquerCopieTest {
    @Test
    fun `la copie change le nom de paquet, les permissions et les fournisseurs`() {
        val entree = System.getenv("OHEALTH_APK")?.let(::File)
        assumeTrue(entree != null && entree.isFile, "OHEALTH_APK n'indique pas l'APKM d'OHealth")

        val dossierTravail = createTempDirectory("ohealth-test").toFile()
        try {
            val apk = apkAPatcher(entree!!, dossierTravail)
            val original = lireClasses(apk)
            val resultat = nouveauPatcher(apk, dossierTravail).use { patcher ->
                patcher.appliquer(
                    setOf(verificationCopie, verificationTache, phasesSommeilPatch, envoiAutomatiquePatch, renvoiCompletPatch, controleSignaturePatch, signatureOriginePatch, journalDiagnosticPatch),
                )
                patcher.get()
            }
            val patche = original + lireClasses(resultat)
            verifierBuildConfigCopie(patche)
            verifierAdressesContenuCopie(original, patche)
            verifierJournalDiagnostic(patche)
            verifierEnvoiAutomatique(patche)
            verifierNomDuPaquetInterne(original, patche)
        } finally {
            dossierTravail.deleteRecursively()
        }
    }
}

private fun Method.instructions() = implementation?.instructions?.toList().orEmpty()

private fun Method.chaines() = instructions().mapNotNull {
    ((it as? ReferenceInstruction)?.reference as? StringReference)?.string
}

private fun Method.appels() = instructions().filter { (it as? ReferenceInstruction)?.reference is MethodReference }

private fun Instruction.appele() = ((this as ReferenceInstruction).reference as MethodReference).let {
    "${it.definingClass}->${it.name}(${it.parameterTypes.joinToString("")})${it.returnType}"
}

internal fun lireClasses(apk: File): Map<String, ClassDef> = ZipFile(apk).use { zip ->
    zip.entries().asSequence()
        .filter { it.name.matches(Regex("classes\\d*\\.dex")) }
        .flatMap { entree -> zip.getInputStream(entree).use { lireDex(it.readBytes()) } }
        .associateBy { it.type }
}

private fun lireClasses(resultat: PatcherResult): Map<String, ClassDef> =
    resultat.dexFiles.flatMap { dex -> dex.stream.use { lireDex(it.readBytes()) } }.associateBy { it.type }

internal fun lireDex(octets: ByteArray) =
    DexBackedDexFile(Opcodes.getDefault(), java.nio.ByteBuffer.wrap(octets)).classes.toList<ClassDef>()

/**
 * Au démarrage, OHealth lit ses constantes de compilation dans « <nom du paquet>.BuildConfig » (classe masquée
 * tg0 en 5.1.16). Dans la copie, ce nom doit rester celui d'origine, sinon l'appli plante aussitôt.
 * La lecture des métadonnées du manifeste, elle, garde le vrai nom.
 */
private fun verifierBuildConfigCopie(classes: Map<String, ClassDef>) {
    val lecture = classes.values.flatMap { it.methods }.single { ".BuildConfig" in it.chaines() }
    val constantes = classes.getValue(lecture.definingClass)

    val initialisation = constantes.methods.single { it.name == "<clinit>" }
    val suivantes = initialisation.instructionsApresGetPackageName()
    assertEquals(1, suivantes.size, "un seul getPackageName() attendu dans ${constantes.type}.<clinit>")
    val nom = ((suivantes.single() as? ReferenceInstruction)?.reference as? StringReference)?.string
    assertEquals(Compatibilite.PAQUET_OHEALTH, nom, "le nom du paquet de ${constantes.type} n'est pas celui d'origine")

    constantes.methods.filter { it.name != "<clinit>" }.forEach { methode ->
        methode.instructionsApresGetPackageName().forEach {
            assertEquals(Opcode.MOVE_RESULT_OBJECT, it.opcode, "${methode.name} doit garder le vrai nom du paquet")
        }
    }
    println("Copie : ${constantes.type} cherche BuildConfig sous ${Compatibilite.PAQUET_OHEALTH}")
}

/**
 * Les adresses content:// écrites en dur vers les fournisseurs d'OHealth (clé d'échange des requêtes au cloud,
 * fichiers…) doivent suivre le renommage des fournisseurs, sinon la copie interroge ceux de l'officiel.
 */
private fun verifierAdressesContenuCopie(original: Map<String, ClassDef>, patche: Map<String, ClassDef>) {
    fun adresses(classes: Map<String, ClassDef>) = classes.values.asSequence()
        .filterNot { it.type.startsWith("Lapp/") }
        .flatMap { it.methods.asSequence() }
        .flatMap { it.chaines().asSequence() }
        .filter { it.startsWith("content://com.heytap.health") }
        .toSortedSet()
    val avant = adresses(original)
    val apres = adresses(patche)
    println("Adresses content:// d'OHealth avant : $avant")
    println("Adresses content:// d'OHealth après : $apres")
    // Fournisseurs déclarés par OHealth (les autres, comme com.heytap.health.sporthealthprovider, sont à
    // d'autres applis et ne changent pas).
    val nouveau = "${Compatibilite.PAQUET_OHEALTH}.phases"
    val dOHealth = listOf("content://${Compatibilite.PAQUET_OHEALTH}.", "content://com.heytap.health.network.overseas.exchangeKey")
    apres.filter { adresse -> dOHealth.any { adresse.startsWith(it) } }.forEach { adresse ->
        assertTrue(adresse.startsWith("content://$nouveau"), "adresse non renommée : $adresse")
    }
    assertTrue(apres.any { it.endsWith("exchangeKey.provider.ExchangeKeyProvider") && it.startsWith("content://$nouveau") })
}

/**
 * Journal de diagnostic : démarré par Application.onCreate avec l'appli (p0), et les deux journaux d'OHealth
 * (appli et base/synchronisation) écrivent leurs messages détaillés.
 */
private fun verifierJournalDiagnostic(classes: Map<String, ClassDef>) {
    verifierAppelAuDemarrage(classes, "Lapp/ohealth/extension/JournalDiagnostic;->demarrer(Landroid/content/Context;)V")

    listOf(
        "Lcom/heytap/health/dataShare/healthconnect/data/HCSleepDataStore;" to "fetch sleep data begin",
        "Lcom/heytap/databaseengineservice/sync/syncdata/SyncSleepDayStat;" to "pushData start!",
    ).forEach { (classe, texte) ->
        val methode = classes.getValue(classe).methods.single { texte in it.chaines() }
        val liste = methode.instructions()
        val apresTexte = liste.drop(liste.indexOfFirst { (it as? ReferenceInstruction)?.reference.let { r -> r is StringReference && r.string == texte } } + 1)
        val journal = apresTexte.firstNotNullOf { ((it as? ReferenceInstruction)?.reference as? MethodReference)?.definingClass }
        val initialisation = classes.getValue(journal).methods.single { it.name == "<clinit>" }.instructions()
        val ecriture = initialisation.indexOfFirst {
            it.opcode == Opcode.SPUT_BOOLEAN && ((it as ReferenceInstruction).reference as FieldReference).definingClass == journal
        }
        val valeur = initialisation[ecriture - 1]
        assertTrue(valeur is NarrowLiteralInstruction && valeur.narrowLiteral == 1, "journal $journal non activé : ${valeur.opcode}")
        println("Journal de diagnostic : $journal écrit ses messages détaillés")
    }
}

/**
 * Application.onCreate appelle [methode] avec l'appli (p0), avant tout code d'OHealth : seuls d'autres appels
 * ajoutés par les patchs peuvent passer avant.
 */
private fun verifierAppelAuDemarrage(classes: Map<String, ClassDef>, methode: String) {
    val onCreate = classes.getValue("Lcom/heytap/health/SportHealthApplication;").methods
        .single { it.name == "onCreate" && it.parameterTypes.isEmpty() }
    val ajoutes = onCreate.appels().takeWhile { it.appele().startsWith("Lapp/ohealth/extension/") }
    val appel = ajoutes.singleOrNull { it.appele() == methode } ?: fail("$methode absent du démarrage : ${ajoutes.map { it.appele() }}")
    val p0 = onCreate.implementation!!.registerCount - 1
    assertTrue(appel is RegisterRangeInstruction && appel.startRegister == p0 && appel.registerCount == 1)
}

/**
 * Envoi automatique des nuits : les nuits reçues du cloud partent vers Santé Connect une fois dans la base
 * d'OHealth, et la tâche de fond les tire du cloud par la méthode prévue pour ça.
 */
private fun verifierEnvoiAutomatique(classes: Map<String, ClassDef>) {
    val synchro = classes.getValue("Lcom/heytap/databaseengineservice/sync/syncdata/SyncSleepDayStat;")

    val enregistrement = synchro.methods.single { "saveDownloadData list: " in it.chaines() }
    assertEquals(listOf("Ljava/util/List;"), enregistrement.parameterTypes.map { it.toString() })
    val appels = enregistrement.appels()
    assertEquals("Lapp/ohealth/extension/EnvoiNuits;->recues(Ljava/util/List;)V", appels.first().appele())
    val p1 = enregistrement.implementation!!.registerCount - 1
    assertTrue((appels.first() as? RegisterRangeInstruction)?.startRegister == p1, "les nuits reçues ne sont pas transmises")
    // Le dernier appel d'OHealth écrit les nuits dans la base ; l'envoi est programmé juste après.
    assertEquals("Lapp/ohealth/extension/EnvoiNuits;->enregistrees()V", appels.last().appele())
    assertEquals(Opcode.RETURN_VOID, enregistrement.instructions().last().opcode)
    assertEquals(1, enregistrement.instructions().count { it.opcode == Opcode.RETURN_VOID })

    verifierAppelAuDemarrage(classes, "Lapp/ohealth/extension/RapatriementNuits;->demarrer(Landroid/content/Context;)V")

    val rapatriement = synchro.methods.single { "pullDataByVersion begin!" in it.chaines() }
    val lancer = classes.getValue("Lapp/ohealth/extension/RapatriementNuits;").methods.single { it.name == "lancer" }
    assertTrue("${synchro.type}->${rapatriement.name}()V" in lancer.appels().map { it.appele() }, "la tâche n'appelle pas ${rapatriement.name}")

    assertEquals("Landroid/app/job/JobService;", classes.getValue("Lapp/ohealth/extension/RapatriementNuitsService;").superclass)
    println("Envoi automatique : ${enregistrement.name} transmet les nuits du cloud, la tâche appelle ${rapatriement.name}")
}

/**
 * Le nom d'origine écrit en dur (BuildConfig.APPLICATION_ID recopié par le compilateur) : là où OHealth s'adresse
 * à lui-même, la copie doit utiliser son propre nom. Sans ça, elle se connecte au service de données de l'OHealth
 * officiel, ce qu'Android refuse : ni données, ni synchronisation.
 */
private fun verifierNomDuPaquetInterne(original: Map<String, ClassDef>, patche: Map<String, ClassDef>) {
    val ancien = Compatibilite.PAQUET_OHEALTH
    val nouveau = "$ancien.phases"
    val identite = setOf(
        "Lcom/heytap/device/data/DeviceAccountServiceImpl;",
        "Lcom/heytap/wearable/watch/weather/WeatherDataClientWrap;",
    )
    fun usages(classes: Map<String, ClassDef>, nom: String) = classes.values
        .filterNot { it.type.startsWith("Lapp/") }
        .flatMap { classe -> classe.methods.filter { nom in it.chaines() }.map { "${classe.type}->${it.name}" } }
        .toSet()

    val avant = usages(original, ancien)
    val internes = avant.filterNot { usage -> identite.any { usage.startsWith(it) } }.toSet()
    assertTrue(internes.any { it.startsWith("Lcom/heytap/databaseengine/api/SportHealthDataAPI;->initApiHolder") })
    assertEquals(internes, internes.intersect(usages(patche, nouveau)), "usages internes sans le nouveau nom")

    val lectureBuildConfig = patche.values.flatMap { it.methods }.single { ".BuildConfig" in it.chaines() }.definingClass
    val restants = usages(patche, ancien) - internes.minus(usages(patche, nouveau)) 
    restants.forEach { usage ->
        assertTrue(
            identite.any { usage.startsWith(it) } || usage == "$lectureBuildConfig-><clinit>",
            "nom d'origine encore utilisé : $usage",
        )
    }
    println("Copie : ${internes.size} usages internes du nom d'origine passent à $nouveau, ${restants.size} gardent l'original")
}

private fun Method.instructionsApresGetPackageName() = instructions().let { liste ->
    liste.indices.filter { i ->
        val appel = (liste[i] as? ReferenceInstruction)?.reference as? MethodReference
        appel?.name == "getPackageName" && appel.parameterTypes.isEmpty() && appel.returnType == "Ljava/lang/String;"
    }.map { liste[it + 1] }
}

/** Lit le manifeste une fois la copie faite (ses dépendances passent avant lui). */
private val verificationCopie = patch {
    dependsOn(copieOHealthPatch)

    execute {
        val nouveau = "${Compatibilite.PAQUET_OHEALTH}.phases"
        resourceXml("AndroidManifest.xml").use { manifeste ->
            assertEquals(nouveau, manifeste.root.attribute("package"))
            manifeste.elements("permission").forEach { permission ->
                val nom = permission.attribute("android:name")!!
                assertTrue(nom.startsWith(nouveau), "permission non renommée : $nom")
            }
            manifeste.elements("provider").forEach { fournisseur ->
                val autorites = fournisseur.attribute("android:authorities")!!
                autorites.split(';').filterNot { it.startsWith("@") }.forEach {
                    assertTrue(it.startsWith(nouveau), "fournisseur non renommé : $it")
                }
            }
            assertEquals("OHealth Phases", manifeste.elements("application").single().attribute("android:label"))
            println("Copie : paquet $nouveau, permissions et fournisseurs renommés, nom « OHealth Phases »")
        }
    }
}

/** Lit le manifeste une fois la tâche de fond déclarée. */
private val verificationTache = patch {
    dependsOn(envoiAutomatiquePatch)

    execute {
        resourceXml("AndroidManifest.xml").use { manifeste ->
            val services = manifeste.elements("application").single().children("service")
            val tache = services.singleOrNull { it.attribute("android:name") == "app.ohealth.extension.RapatriementNuitsService" }
                ?: fail("tâche de fond absente du manifeste")
            // Sans cette permission, Android refuse la tâche ; elle la réserve aussi au système.
            assertEquals("android.permission.BIND_JOB_SERVICE", tache.attribute("android:permission"))
            assertEquals("false", tache.attribute("android:exported"))
            // Le processus de la base et du cloud : celui du service de données d'OHealth.
            val donnees = services.single { it.attribute("android:name") == "com.heytap.databaseengineservice.SportHealthDataService" }
            assertEquals(donnees.attribute("android:process"), tache.attribute("android:process"))

            // JobScheduler les exige : tâche qui survit au redémarrage, condition de réseau.
            val permissions = manifeste.elements("uses-permission").map { it.attribute("android:name") }.toSet()
            listOf("android.permission.RECEIVE_BOOT_COMPLETED", "android.permission.ACCESS_NETWORK_STATE").forEach {
                assertTrue(it in permissions, "permission absente : $it")
            }
            println("Tâche de fond déclarée dans le processus ${tache.attribute("android:process")}")
        }
    }
}

/** Affiche ce qu'il faut savoir d'OHealth pour écrire les patchs ; ne modifie rien. */
private val inspection = patch {
    execute {
        println("Paquet : ${packageMetadata.packageName}, version ${packageMetadata.versionName}")
        assertEquals(Compatibilite.PAQUET_OHEALTH, packageMetadata.packageName)
        packageMetadata.signingCertificates.values.flatten().distinct().forEach { certificat ->
            val empreinte = MessageDigest.getInstance("SHA-256").digest(certificat.encoded)
                .joinToString("") { "%02x".format(it) }
            println("Certificat : ${certificat.subjectX500Principal.name} SHA-256 $empreinte")
        }
        resourceXml("AndroidManifest.xml").use { manifeste ->
            listOf("permission", "uses-permission", "provider").forEach { nom ->
                manifeste.elements(nom).forEach { element ->
                    val valeur = element.attribute("android:authorities") ?: element.attribute("android:name")
                    if (nom != "uses-permission" || valeur?.startsWith(Compatibilite.PAQUET_OHEALTH) == true) {
                        println("Manifeste <$nom> $valeur ${element.attribute("android:protectionLevel").orEmpty()}")
                    }
                }
            }
            manifeste.elements("application").forEach { println("Manifeste <application> label=${it.attribute("android:label")}") }
            println("Manifeste sharedUserId=${manifeste.root.attribute("android:sharedUserId")}")
        }
    }
}
