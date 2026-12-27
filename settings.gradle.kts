pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://www.jitpack.io")
    }
}
rootProject.name = "myex-tension-reader"

// Estructura: raíz -> extensiones -> <idioma> -> carpeta por extensión.
// Cada extensión lleva su propio build.gradle.kts y se descubre sola.
file("extensiones").listFiles()?.filter { it.isDirectory }?.sortedBy { it.name }?.forEach { lang ->
    lang.listFiles()
        ?.filter { it.isDirectory && File(it, "build.gradle.kts").exists() }
        ?.sortedBy { it.name }?.forEach { ext ->
            include(":extensiones:${lang.name}:${ext.name}")
        }
}
