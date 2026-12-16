package app.ohealth.outils

import app.morphe.patcher.Patcher
import app.morphe.patcher.PatcherConfig
import app.morphe.patcher.apk.ApkMerger
import app.morphe.patcher.patch.Patch
import kotlinx.coroutines.runBlocking
import java.io.File

/** Formats où l'appli est livrée en plusieurs morceaux, que Morphe fusionne en un seul APK. */
private val FORMATS_EN_MORCEAUX = setOf("apkm", "apks", "xapk")

/**
 * L'APK à patcher : [entree] si c'est déjà un APK, sinon ses morceaux fusionnés dans [dossierTravail].
 */
fun apkAPatcher(entree: File, dossierTravail: File): File {
    require(entree.isFile) { "Fichier introuvable : $entree" }
    if (entree.extension.lowercase() !in FORMATS_EN_MORCEAUX) return entree

    val fusionne = File(dossierTravail, "fusionne.apk")
    println("Fusion des morceaux de ${entree.name}…")
    ApkMerger().merge(entree, fusionne)
    return fusionne
}

fun nouveauPatcher(apk: File, dossierTravail: File) =
    Patcher(PatcherConfig(apkFile = apk, temporaryFilesPath = File(dossierTravail, "morphe")))

/** Applique [patchs] ; s'arrête sur le premier patch qui échoue. */
fun Patcher.appliquer(patchs: Set<Patch>) {
    this += patchs
    runBlocking {
        this@appliquer().collect { resultat ->
            resultat.exception?.let { erreur ->
                throw IllegalStateException("Le patch « ${resultat.patch.name} » a échoué", erreur)
            }
            resultat.patch.name?.let { println("Patch appliqué : $it") }
        }
    }
}
