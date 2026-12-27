plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "eu.kanade.tachiyomi.extension.es.demo"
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
    // API de extensiones de Mihon y núcleo KeiSource: compileOnly, los aporta
    // la app anfitriona / el repo de extensiones al integrar. Ajusta las
    // coordenadas a las del repo destino antes de compilar el APK final.
    // compileOnly("eu.kanade.tachiyomi:extensions-lib:1.6")
    // compileOnly(project(":core")) // KeiSource, en el repo de extensiones

    implementation(libs.okhttp)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.jsoup) // solo para ScrapingFallback
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.serialization.json)
}
