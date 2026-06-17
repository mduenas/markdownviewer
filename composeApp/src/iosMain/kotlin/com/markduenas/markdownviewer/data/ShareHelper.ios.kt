package com.markduenas.markdownviewer.data

import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIWindow

actual object ShareHelper {
    actual fun shareText(text: String, title: String) {
        val activityItems = listOf(text)
        val activityVC = UIActivityViewController(activityItems = activityItems, applicationActivities = null)
        
        val keyWindow = UIApplication.sharedApplication.keyWindow ?: UIApplication.sharedApplication.windows.firstOrNull() as? UIWindow
        keyWindow?.rootViewController?.presentViewController(
            activityVC, animated = true, completion = null
        )
    }
}
