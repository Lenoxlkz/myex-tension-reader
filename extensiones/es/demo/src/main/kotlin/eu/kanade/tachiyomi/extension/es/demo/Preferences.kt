@file:Suppress("ktlint:standard:filename")

package eu.kanade.tachiyomi.extension.es.demo

import android.content.SharedPreferences
import androidx.preference.ListPreference
import androidx.preference.PreferenceScreen

/** Preferencias de la fuente: espejo e idioma. Sin credenciales aquí. */
object DemoPreferences {
    const val KEY_MIRROR = "mirror"
    const val KEY_LANGUAGE = "language"

    fun setup(screen: PreferenceScreen) {
        ListPreference(screen.context)
            .apply {
                key = KEY_MIRROR
                title = "Espejo"
                entries = arrayOf("Principal")
                entryValues = arrayOf("https://example.com")
                setDefaultValue("https://example.com")
            }.also(screen::addPreference)

        ListPreference(screen.context)
            .apply {
                key = KEY_LANGUAGE
                title = "Idioma"
                entries = arrayOf("Español")
                entryValues = arrayOf("es")
                setDefaultValue("es")
            }.also(screen::addPreference)
    }

    fun mirror(
        prefs: SharedPreferences,
        fallback: String,
    ): String = prefs.getString(KEY_MIRROR, fallback) ?: fallback
}
