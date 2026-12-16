package com.example.wifidrop.pc

import java.util.Locale

/** Resolve retained labels and results when displayed. Network fields remain locale independent. */
internal data class DesktopText(val spanish: String, val english: String) {
    fun resolve(locale: Locale = Locale.getDefault()): String = desktopCopy(spanish, english, locale)
}

// Match the Android resources and the language used by Flash on desktop.
internal fun desktopCopy(es: String, en: String, locale: Locale = Locale.getDefault()): String =
    if (locale.language == "es") es else en

internal fun desktopDeviceCount(count: Int): String =
    if (count == 1) desktopCopy("1 equipo", "1 device") else desktopCopy("$count equipos", "$count devices")
