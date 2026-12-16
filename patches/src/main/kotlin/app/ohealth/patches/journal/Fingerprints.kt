package app.ohealth.patches.journal

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.string

/**
 * Un message du journal de l'appli (classe masquée f2b en 5.1.16), dans l'envoi des nuits à Santé Connect :
 * l'appel qui suit ce texte désigne la classe du journal.
 */
internal object MessageJournalAppliFingerprint : Fingerprint(
    filters = listOf(
        string("fetch sleep data begin"),
    ),
)

/**
 * Un message du journal de la base de données et de la synchronisation avec le cloud (classe masquée wm4
 * en 5.1.16), dans l'envoi des nuits au cloud.
 */
internal object MessageJournalBaseFingerprint : Fingerprint(
    // Plusieurs synchronisations écrivent ce texte ; celle du sommeil n'est pas masquée.
    definingClass = "Lcom/heytap/databaseengineservice/sync/syncdata/SyncSleepDayStat;",
    filters = listOf(
        string("pushData start!"),
    ),
)
