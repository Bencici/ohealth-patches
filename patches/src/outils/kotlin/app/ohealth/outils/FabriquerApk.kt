package app.ohealth.outils

import app.morphe.patcher.apk.ApkUtils
import app.morphe.patcher.patch.Patch
import app.ohealth.patches.copie.copieOHealthPatch
import app.ohealth.patches.journal.journalDiagnosticPatch
import app.ohealth.patches.shared.Compatibilite.PAQUET_OHEALTH
import app.ohealth.patches.signature.controleSignaturePatch
import app.ohealth.patches.signature.signatureOriginePatch
import app.ohealth.patches.sommeil.envoiAutomatiquePatch
import app.ohealth.patches.sommeil.phasesSommeilPatch
import app.ohealth.patches.sommeil.renvoiCompletPatch
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import java.io.File
import java.nio.ByteBuffer
import java.util.zip.ZipFile
import kotlin.io.path.createTempDirectory
import kotlin.system.exitProcess

private const val TACHE_RAPATRIEMENT = "app.ohealth.extension.RapatriementNuitsService"

private const val AIDE = """
Fabrique l'APK d'OHealth patché, signé et prêt à installer.

  --apkm=FICHIER   l'APKM (ou l'APK) d'OHealth téléchargé sur APKMirror (par défaut celui de --dossier)
  --copie          installer à côté de l'OHealth officiel (autre nom de paquet)
  --journal        ajouter le journal de diagnostic (Téléchargements/OHealth-journal), le temps d'une panne
  --sortie=FICHIER l'APK à écrire (par défaut dans --dossier)
  --dossier=DOSSIER où écrire l'APK (fabriquerApk : le dossier du projet ; sinon à côté de l'APKM)
  --cle=FICHIER    la clé de signature (par défaut %USERPROFILE%\.ohealth-patchs\cle-ohealth.keystore)

Garder la même clé : Android n'accepte une mise à jour de l'appli patchée que signée par la même clé.
"""

fun main(arguments: Array<String>) {
    val options = arguments.associate { argument ->
        argument.removePrefix("--").split("=", limit = 2).let { it[0] to it.getOrElse(1) { "" } }
    }
    val dossierProjet = options["dossier"]?.takeIf { it.isNotBlank() }?.let(::File)
    // Sans --apkm : l'APKM d'OHealth rangé dans le dossier du projet (le plus récent s'il y en a plusieurs).
    val apkm = options["apkm"]?.takeIf { it.isNotBlank() }?.let(::File)
        ?: dossierProjet?.listFiles { fichier -> fichier.name.startsWith(PAQUET_OHEALTH) && fichier.extension == "apkm" }
            ?.maxByOrNull { it.lastModified() }
        ?: run {
            println(AIDE)
            exitProcess(2)
        }
    println("APKM : ${apkm.name}")
    val copie = "copie" in options
    val journal = "journal" in options
    // Par défaut dans le dossier du projet, que la tâche Gradle indique ; à défaut, à côté de l'APKM.
    val dossierSortie = dossierProjet ?: apkm.absoluteFile.parentFile
    val sortie = options["sortie"]?.takeIf { it.isNotBlank() }?.let(::File)
        ?: File(
            dossierSortie,
            "OHealth-phases" + (if (copie) "-copie" else "") + (if (journal) "-journal" else "") + ".apk",
        )
    sortie.absoluteFile.parentFile.mkdirs()
    val cle = options["cle"]?.takeIf { it.isNotBlank() }?.let(::File)
        ?: File(System.getProperty("user.home"), ".ohealth-patchs/cle-ohealth.keystore")

    val patchs: Set<Patch> = buildSet {
        add(phasesSommeilPatch)
        add(envoiAutomatiquePatch)
        add(renvoiCompletPatch)
        add(controleSignaturePatch)
        add(signatureOriginePatch)
        if (copie) add(copieOHealthPatch)
        if (journal) add(journalDiagnosticPatch)
    }

    val dossierTravail = createTempDirectory("ohealth-apk").toFile()
    try {
        val apk = apkAPatcher(apkm, dossierTravail)
        val nonSigne = File(dossierTravail, "patche-non-signe.apk")
        nouveauPatcher(apk, dossierTravail).use { patcher ->
            patcher.appliquer(patchs)
            println("Écriture de l'APK…")
            patcher.writeApk(nonSigne)
        }

        cle.absoluteFile.parentFile.mkdirs()
        if (!cle.exists()) println("Nouvelle clé de signature : $cle (à garder pour les mises à jour)")
        ApkUtils.signApk(
            nonSigne,
            sortie,
            "ohealth-patchs",
            ApkUtils.KeyStoreDetails(keyStore = cle, alias = "ohealth", password = "ohealth-patchs"),
        )
        verifierApk(sortie, copie, journal)
        println("APK prêt : ${sortie.absolutePath}")
    } finally {
        dossierTravail.deleteRecursively()
    }
}

/**
 * Relit l'APK écrit : signature acceptée par Android 10 (le minimum d'OHealth) et 14, et nuits
 * envoyées à Santé Connect qui passent bien par le correctif.
 */
private fun verifierApk(apk: File, copie: Boolean, journal: Boolean) {
    listOf(29, 34).forEach { android ->
        val certificats = ApkUtils.verifiedSigningCertificates(apk, android)
        check(!certificats.isNullOrEmpty()) { "Signature refusée pour l'API Android $android : $apk" }
    }

    val classes = ZipFile(apk).use { zip ->
        zip.entries().asSequence().filter { it.name.matches(Regex("classes\\d*\\.dex")) }.flatMap { entree ->
            DexBackedDexFile(Opcodes.getDefault(), ByteBuffer.wrap(zip.getInputStream(entree).use { it.readBytes() })).classes
        }.toList()
    }

    val correctifAppele = classes
        .filter { it.type.startsWith("Lcom/heytap/health/dataShare/healthconnect/data/HCSleepDataStore") }
        .flatMap { it.methods }
        .filter { it.name == "next" }
        .any { methode -> methode.references().any { (it as? MethodReference)?.definingClass == "Lapp/ohealth/extension/PhasesSommeil;" } }
    check(correctifAppele) { "Le correctif des phases de sommeil est absent de $apk" }
    val renvoi = classes.single { it.type == "Lcom/heytap/health/dataShare/HealthConnectActivity;" }.methods
        .filter { it.parameterTypes.size == 2 && it.parameterTypes[1] == "Landroid/view/View;" }
        .any { methode ->
            val appels = methode.references().mapNotNull { (it as? MethodReference)?.name }
            "goToHCSettings" in appels && appels.any { it.startsWith("requestPermissions") }
        }
    check(renvoi) { "Le bouton Santé Connect ne relance pas l'envoi complet dans $apk" }
    val nuitsDuCloud = classes.single { it.type == "Lcom/heytap/databaseengineservice/sync/syncdata/SyncSleepDayStat;" }
        .methods.flatMap { it.references() }
        .mapNotNull { it as? MethodReference }.filter { it.definingClass == "Lapp/ohealth/extension/EnvoiNuits;" }.map { it.name }
    check(nuitsDuCloud == listOf("recues", "enregistrees")) { "Les nuits du cloud ne partent pas vers Santé Connect dans $apk" }
    val manifeste = ZipFile(apk).use { zip -> zip.getInputStream(zip.getEntry("AndroidManifest.xml")).use { it.readBytes() } }
    // Le manifeste compilé range ses textes en UTF-8 ou en UTF-16 : comparaison octet par octet.
    val tacheDeclaree = listOf(Charsets.UTF_8, Charsets.UTF_16LE).any { codage ->
        String(TACHE_RAPATRIEMENT.toByteArray(codage), Charsets.ISO_8859_1) in String(manifeste, Charsets.ISO_8859_1)
    }
    check(tacheDeclaree) { "La tâche de fond est absente du manifeste de $apk" }
    if (copie) {
        // Sinon la copie plante au démarrage : OHealth cherche « <nom du paquet>.BuildConfig ».
        val lectureBuildConfig = classes.single { classe -> classe.methods.any { m -> m.references().any { (it as? StringReference)?.string == ".BuildConfig" } } }
        val nomOrigine = lectureBuildConfig.methods.single { it.name == "<clinit>" }.references()
            .any { (it as? StringReference)?.string == PAQUET_OHEALTH }
        check(nomOrigine) { "La copie chercherait BuildConfig sous le nouveau nom de paquet : $apk" }
        // Sinon la copie se connecte au service de données de l'OHealth officiel, ce qu'Android refuse.
        val serviceDeDonnees = classes.single { it.type == "Lcom/heytap/databaseengine/api/SportHealthDataAPI;" }
            .methods.single { it.name == "initApiHolder" }.references().mapNotNull { (it as? StringReference)?.string }
        check(PAQUET_OHEALTH !in serviceDeDonnees && serviceDeDonnees.any { it.startsWith("$PAQUET_OHEALTH.") }) {
            "La copie viserait le service de données de l'OHealth officiel : $apk"
        }
    }
    if (journal) {
        val demarrage = classes.single { it.type == "Lcom/heytap/health/SportHealthApplication;" }
            .methods.single { it.name == "onCreate" && it.parameterTypes.isEmpty() }
        check(demarrage.references().any { (it as? MethodReference)?.definingClass == "Lapp/ohealth/extension/JournalDiagnostic;" }) {
            "Le journal de diagnostic n'est pas démarré par $apk"
        }
    }
    println(
        "Vérifié : signature valide (Android 10 et 14), correctif des phases, renvoi complet et envoi automatique présents" +
            (if (copie) ", BuildConfig sous le nom d'origine, service de données de la copie" else "") +
            (if (journal) ", journal de diagnostic démarré avec l'appli" else ""),
    )
}

private fun Method.references() =
    implementation?.instructions?.mapNotNull { (it as? ReferenceInstruction)?.reference }.orEmpty()
