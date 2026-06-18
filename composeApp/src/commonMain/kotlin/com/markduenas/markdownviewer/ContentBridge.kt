package com.markduenas.markdownviewer

object ContentBridge {
    private var listener: ((InitialContent) -> Unit)? = null

    fun setListener(listener: ((InitialContent) -> Unit)?) {
        this.listener = listener
    }

    fun deliver(content: String, fileName: String) {
        listener?.invoke(InitialContent(content = content, fileName = fileName))
    }
}
