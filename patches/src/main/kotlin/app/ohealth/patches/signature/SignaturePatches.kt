package app.ohealth.patches.signature

import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.returnEarly
import app.morphe.patches.all.misc.fix.spoofsignature.spoofSignaturePatch
import app.ohealth.patches.shared.Compatibilite.OHEALTH

@Suppress("unused")
val controleSignaturePatch = patch(
    name = "Pas de fermeture une fois re-signé",
    description = "Une appli patchée est signée avec une autre clé que celle de OnePlus. " +
        "OHealth le détecte quand il a besoin d'une de ses clés d'API (réglages, compte, Strava…) " +
        "et se ferme aussitôt. Ce patch retire ce contrôle.",
    default = true,
) {
    compatibleWith(OHEALTH)

    execute {
        ControleSignatureFingerprint.method.returnEarly()
        EchecControleSignatureFingerprint.method.returnEarly()
    }
}

@Suppress("unused")
val signatureOriginePatch = patch(
    name = "Signature d'origine",
    description = "Quand OHealth lit sa propre signature, par exemple pour le compte HeyTap, il obtient " +
        "celle de OnePlus et non celle de la clé du patch. Augmente les chances que la connexion " +
        "au compte soit acceptée. Utilise le patch « Spoof signature » de Morphe.",
    default = true,
) {
    compatibleWith(OHEALTH)

    dependsOn(spoofSignaturePatch)
}
