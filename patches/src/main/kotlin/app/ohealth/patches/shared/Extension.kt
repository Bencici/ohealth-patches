package app.ohealth.patches.shared

internal object Extension {
    /** Le code Java ajouté à OHealth, compilé en DEX par la tâche dexExtension. */
    const val EXTENSION = "extensions/ohealth.mpe"

    const val PHASES_SOMMEIL = "Lapp/ohealth/extension/PhasesSommeil;"

    const val ENVOI_NUITS = "Lapp/ohealth/extension/EnvoiNuits;"

    const val RAPATRIEMENT_NUITS = "Lapp/ohealth/extension/RapatriementNuits;"

    /** La tâche de fond, telle que le manifeste la nomme. */
    const val TACHE_RAPATRIEMENT = "app.ohealth.extension.RapatriementNuitsService"

    const val JOURNAL_DIAGNOSTIC = "Lapp/ohealth/extension/JournalDiagnostic;"
}
