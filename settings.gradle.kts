rootProject.name = "ohealth-patchs"

pluginManagement {
    repositories {
        gradlePluginPortal()
        google()
    }
}

plugins {
    id("software.morphe.patches") version "2.3.0"
}

configure<app.morphe.patches.gradle.SettingsExtension> {
    extensions {
        // Pas de projet d'extension Android (il faudrait le SDK Android) :
        // le code Java ajouté à OHealth est compilé en DEX par patches/build.gradle.kts.
        projectsPath = null
    }
}
