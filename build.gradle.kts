// Un dossier synchronisé (OneDrive…) gêne les écritures massives : construire.cmd et fabriquer-apk.cmd règlent
// OHEALTH_PATCHS_BUILD pour que les sorties de compilation aillent ailleurs.
// Sans cette variable (Linux, GitHub), Gradle garde son dossier build/ habituel.
providers.environmentVariable("OHEALTH_PATCHS_BUILD").orNull?.let { base ->
    allprojects {
        layout.buildDirectory.set(file("$base/${path.trim(':').replace(':', '/').ifEmpty { "racine" }}"))
    }
}
