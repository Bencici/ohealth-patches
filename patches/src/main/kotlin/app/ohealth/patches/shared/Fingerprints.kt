package app.ohealth.patches.shared

import app.morphe.patcher.Fingerprint

/** Démarrage de l'appli : toujours le premier code d'OHealth exécuté dans chaque processus. */
internal object DemarrageApplicationFingerprint : Fingerprint(
    definingClass = "Lcom/heytap/health/SportHealthApplication;",
    name = "onCreate",
    returnType = "V",
    parameters = listOf(),
)
