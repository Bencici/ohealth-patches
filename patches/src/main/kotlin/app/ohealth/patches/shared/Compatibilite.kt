package app.ohealth.patches.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

object Compatibilite {
    const val PAQUET_OHEALTH = "com.heytap.health.international"

    val OHEALTH = Compatibility(
        name = "OHealth",
        packageName = PAQUET_OHEALTH,
        // Comme sur APKMirror, où OHealth est livré en plusieurs morceaux.
        apkFileType = ApkFileType.APKM,
        appIconColor = 0x4F86F7,
        targets = listOf(
            // Version étudiée et vérifiée. Les empreintes visent du code stable (textes de journal,
            // classes non masquées) : d'autres versions peuvent marcher, sans garantie.
            AppTarget(version = "5.1.16_6754b7e_261203", minSdk = 29),
        ),
    )
}
