plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "eu.kanade.tachiyomi.extension.es.olympus"
    compileSdk = 35

    defaultConfig {
        minSdk = 21
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    // KeiSource y la API de extensiones no son dependencias públicas de este
    // repo: la compilación real sincroniza esta carpeta dentro del checkout
    // fijado de keiyoushi/extensions-source (scripts/sync-keiyoushi.py), que
    // genera su propio build.gradle.kts con el DSL keiyoushi { ... } y
    // sustituye a este. Este archivo existe para la estructura del repo y
    // para que CI descubra la extensión; ver docs/COMPILACION.md.
    implementation(libs.okhttp)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.jsoup) // solo para ScrapingFallback
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.serialization.json)
}
