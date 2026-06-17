package com.markduenas.markdownviewer

import java.awt.Desktop
import java.net.URI

class DesktopPlatform : Platform {
    override val name: String =
        "Desktop ${System.getProperty("os.name")} ${System.getProperty("os.version")}"
}

actual fun getPlatform(): Platform = DesktopPlatform()

actual fun getAppVersion(): String = "1.0"

actual fun getInitialContent(): InitialContent? = null

actual fun clearInitialContent() {}

actual fun openDeveloperApps() {
    try {
        Desktop.getDesktop().browse(URI("https://apps.apple.com/us/developer/mark-duenas/id1083533055"))
    } catch (_: Exception) {}
}
