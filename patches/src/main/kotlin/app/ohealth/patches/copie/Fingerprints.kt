package app.ohealth.patches.copie

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.string

/**
 * Lit une constante de compilation dans « <nom du paquet>.BuildConfig » par réflexion
 * (méthode get de la classe masquée tg0 en 5.1.16). Sa classe garde le nom du paquet dans un champ
 * statique, rempli au démarrage de l'appli.
 */
internal object LectureBuildConfigFingerprint : Fingerprint(
    returnType = "Ljava/lang/Object;",
    parameters = listOf("Ljava/lang/String;"),
    filters = listOf(
        string(".BuildConfig"),
    ),
)
