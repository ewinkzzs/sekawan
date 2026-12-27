package com.museai.container

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

enum class Language(val id: String, val label: String) {
    INDONESIAN("id", "Indonesia"),
    ENGLISH("en", "English")
}

/** The app's own language setting, separate from the phone's. */
object Lang {
    /** Snapshot state, so every screen showing text recomposes when it changes. */
    var current by mutableStateOf(Language.INDONESIAN)
        internal set

    val locale: Locale
        get() = if (current == Language.ENGLISH) Locale.US else Locale("id", "ID")

    fun load(context: Context) {
        val id = AppPrefs.of(context).getString(AppPrefs.LANGUAGE, null)
        current = Language.entries.firstOrNull { it.id == id } ?: Language.INDONESIAN
    }

    fun set(context: Context, language: Language) {
        current = language
        AppPrefs.of(context).edit().putString(AppPrefs.LANGUAGE, language.id).apply()
    }
}

/** Both versions of a text live next to each other where it is used, so neither can be forgotten. */
fun tr(indonesian: String, english: String): String =
    if (Lang.current == Language.ENGLISH) english else indonesian

class SekawanApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Services and alarms can start the process without the activity.
        Lang.load(this)
    }
}
