package com.markduenas.markdownviewer.data

import java.util.prefs.Preferences

actual class KeyValueStorage(
    private val prefs: Preferences = Preferences.userRoot().node("com/markduenas/markdownviewer")
) {
    actual fun getString(key: String, defaultValue: String): String =
        prefs.get(key, defaultValue)

    actual fun putString(key: String, value: String) {
        prefs.put(key, value)
        prefs.flush()
    }
}
