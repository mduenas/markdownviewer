package com.markduenas.markdownviewer.data

import java.awt.Toolkit
import java.awt.datatransfer.StringSelection

actual object ShareHelper {
    actual fun shareText(text: String, title: String) {
        val selection = StringSelection(text)
        val clipboard = Toolkit.getDefaultToolkit().systemClipboard
        clipboard.setContents(selection, selection)
    }
}
