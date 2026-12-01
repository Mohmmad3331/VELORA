package com.velora.musicplayer

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

object Language {
    /** "fa" or "en". */
    fun current(): String {
        val tag = AppCompatDelegate.getApplicationLocales().get(0)?.language ?: Locale.getDefault().language
        return if (tag == "fa") "fa" else "en"
    }

    /** Applies the language app-wide; the Activity is recreated and RTL/LTR follows the locale. */
    fun set(tag: String) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
    }

    fun toggle() = set(if (current() == "fa") "en" else "fa")
}
