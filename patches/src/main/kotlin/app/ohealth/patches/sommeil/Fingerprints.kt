package app.ohealth.patches.sommeil

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.methodCall
import app.morphe.patcher.string

/**
 * HCSleepDataStore$insert$2.next(CommonBackBean) : reçoit les nuits lues dans la base d'OHealth
 * et en fait les sessions de sommeil envoyées à Santé Connect.
 *
 * Les autres envois à Santé Connect ont une méthode next() semblable ; le message de conversion
 * vers SleepDayStat n'existe que dans celle du sommeil.
 */
internal object NuitsLuesPourSanteConnectFingerprint : Fingerprint(
    name = "next",
    returnType = "V",
    parameters = listOf("Lcom/heytap/databaseengine/model/CommonBackBean;"),
    filters = listOf(
        string("null cannot be cast to non-null type com.heytap.databaseengine.model.sleepdaystat.SleepDayStat"),
    ),
)

private const val ECRAN_SANTE_CONNECT = "Lcom/heytap/health/dataShare/HealthConnectActivity;"

/**
 * Réponse à la demande d'autorisations Santé Connect (HealthConnectActivity.requestPermissions$lambda$4) :
 * si toutes sont accordées, OHealth lance l'envoi complet de l'historique.
 */
internal object AutorisationsAccordeesFingerprint : Fingerprint(
    definingClass = ECRAN_SANTE_CONNECT,
    returnType = "V",
    parameters = listOf(ECRAN_SANTE_CONNECT, "Ljava/util/Set;"),
    filters = listOf(
        string("has all permissions"),
    ),
)

/**
 * Clic sur le bouton de l'écran Santé Connect d'OHealth (HealthConnectActivity.initView$lambda$0) : une fois
 * les autorisations accordées, il ouvre seulement les réglages de Santé Connect.
 */
internal object BoutonSanteConnectFingerprint : Fingerprint(
    definingClass = ECRAN_SANTE_CONNECT,
    returnType = "V",
    parameters = listOf(ECRAN_SANTE_CONNECT, "Landroid/view/View;"),
    filters = listOf(
        methodCall(definingClass = ECRAN_SANTE_CONNECT, name = "goToHCSettings"),
    ),
)

private const val SYNCHRO_DES_NUITS = "Lcom/heytap/databaseengineservice/sync/syncdata/SyncSleepDayStat;"

/** SyncSleepDayStat, « saveDownloadData » (r0 en 5.1.16) : range dans la base d'OHealth les nuits venues du cloud. */
internal object NuitsDuCloudEnregistreesFingerprint : Fingerprint(
    definingClass = SYNCHRO_DES_NUITS,
    returnType = "V",
    parameters = listOf("Ljava/util/List;"),
    filters = listOf(
        string("saveDownloadData list: "),
    ),
)

/** SyncSleepDayStat, « pullDataByVersion » (b en 5.1.16) : tire du cloud les nuits nouvelles ou modifiées. */
internal object NuitsTireesDuCloudFingerprint : Fingerprint(
    definingClass = SYNCHRO_DES_NUITS,
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        string("pullDataByVersion begin!"),
    ),
)
