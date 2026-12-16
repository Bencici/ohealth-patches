package app.ohealth.patches.signature

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.string

/**
 * EnvChecker (classe masquée, sy6 dans 5.1.16), méthode qui compare les certificats de l'APK
 * à ceux de OnePlus avant de déchiffrer une clé d'API.
 */
internal object ControleSignatureFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    filters = listOf(
        // Seul texte nécessaire : l'ordre des blocs compilés peut varier d'une version à l'autre.
        string("sig count"),
    ),
)

/** EnvChecker : ce qu'il fait quand le contrôle échoue, c'est-à-dire tuer le processus. */
internal object EchecControleSignatureFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        string("doOnCheckFailed..."),
    ),
)
