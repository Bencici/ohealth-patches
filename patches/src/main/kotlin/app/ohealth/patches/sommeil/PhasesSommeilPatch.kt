package app.ohealth.patches.sommeil

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.patch
import app.ohealth.patches.shared.Compatibilite.OHEALTH
import app.ohealth.patches.shared.Extension.EXTENSION
import app.ohealth.patches.shared.Extension.PHASES_SOMMEIL

@Suppress("unused")
val phasesSommeilPatch = patch(
    name = "Phases de sommeil dans Santé Connect",
    description = "OHealth envoie ses nuits à Santé Connect sans les phases (léger, profond, paradoxal, " +
        "éveil) : il les garde pour le sommeil principal mais crée chaque morceau de nuit sans elles. " +
        "Ce patch donne à chaque morceau les phases du sommeil principal sur ses horaires. " +
        "Les nuits déjà envoyées sont remplacées à la prochaine synchronisation complète.",
    default = true,
) {
    compatibleWith(OHEALTH)

    extendWith(EXTENSION)

    execute {
        // Avant toute lecture des nuits : p1 est le résultat de la lecture de la base.
        // Forme « range » : p1 dépasse v15 dans cette méthode, et Morphe 2.8.2 abandonne sans rien dire
        // un « invoke-static { p1 } » qu'il ne peut pas coder, au lieu de le convertir.
        NuitsLuesPourSanteConnectFingerprint.method.addInstructions(
            0,
            "invoke-static/range { p1 .. p1 }, $PHASES_SOMMEIL->completer(Lcom/heytap/databaseengine/model/CommonBackBean;)V",
        )
    }
}
