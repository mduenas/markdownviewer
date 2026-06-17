package com.markduenas.markdownviewer.data

import android.content.Intent
import com.markduenas.markdownviewer.AppVersionHolder

actual object ShareHelper {
    actual fun shareText(text: String, title: String) {
        val context = AppVersionHolder.activityContext ?: return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_TITLE, title)
            putExtra(Intent.EXTRA_SUBJECT, title)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }
}
