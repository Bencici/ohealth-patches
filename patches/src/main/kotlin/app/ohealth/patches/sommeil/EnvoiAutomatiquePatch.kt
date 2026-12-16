package app.ohealth.patches.sommeil

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceXml
import app.ohealth.patches.shared.Compatibilite.OHEALTH
import app.ohealth.patches.shared.DemarrageApplicationFingerprint
import app.ohealth.patches.shared.Extension.ENVOI_NUITS
import app.ohealth.patches.shared.Extension.EXTENSION
import app.ohealth.patches.shared.Extension.RAPATRIEMENT_NUITS
import app.ohealth.patches.shared.Extension.TACHE_RAPATRIEMENT
import com.android.tools.smali.dexlib2.Opcode

/** Nom de pullDataByVersion que le code ajouté appelle (voir RapatriementNuits.lancer et les stubs). */
private const val TIRER_LES_NUITS = "b"

@Suppress("unused")
val envoiAutomatiquePatch = patch(
    name = "Envoi automatique des nuits",
    description = "Les nuits reçues du cloud HeyTap partent aussitôt vers Santé Connect, avec leurs phases, et " +
        "l'appli va chercher les nouvelles toutes les quatre heures environ, sans qu'on l'ouvre. Utile surtout à " +
        "la copie, qui n'a pas de montre. Autoriser l'appli à fonctionner en arrière-plan sans restriction de batterie.",
    default = true,
) {
    compatibleWith(OHEALTH)

    // Sans lui, les nuits partiraient sans phases.
    dependsOn(phasesSommeilPatch)

    extendWith(EXTENSION)

    execute {
        resourceXml("AndroidManifest.xml").use { manifeste ->
            manifeste.elements("application").single().appendChild("service") {
                setAttribute("android:name", TACHE_RAPATRIEMENT)
                setAttribute("android:permission", "android.permission.BIND_JOB_SERVICE")
                setAttribute("android:exported", "false")
                // Celui du service de données d'OHealth, qui tient la base et parle au cloud.
                setAttribute("android:process", ":SportDaemonService")
            }
        }

        // Forme « range » : p0 et p1 peuvent dépasser v15 (voir le patch des phases de sommeil).
        DemarrageApplicationFingerprint.method.addInstructions(
            0,
            "invoke-static/range { p0 .. p0 }, $RAPATRIEMENT_NUITS->demarrer(Landroid/content/Context;)V",
        )

        NuitsDuCloudEnregistreesFingerprint.method.apply {
            // p1, la liste reçue, est réutilisé plus loin dans la méthode : il faut la lire dès le début.
            val retours = implementation!!.instructions.withIndex().filter { it.value.opcode == Opcode.RETURN_VOID }
            val fin = retours.singleOrNull()?.index
                ?: throw PatchException("Une seule sortie attendue dans l'enregistrement des nuits, ${retours.size} trouvées")
            addInstructions(fin, "invoke-static { }, $ENVOI_NUITS->enregistrees()V")
            addInstructions(0, "invoke-static/range { p1 .. p1 }, $ENVOI_NUITS->recues(Ljava/util/List;)V")
        }

        val tirer = NuitsTireesDuCloudFingerprint.originalMethod.name
        if (tirer != TIRER_LES_NUITS) {
            throw PatchException("Le rapatriement des nuits s'appelle $tirer dans cette version, et non $TIRER_LES_NUITS")
        }
    }
}
