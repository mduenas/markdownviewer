package com.markduenas.markdownviewer

object ContentBridge {
    private var listener: ((InitialContent) -> Unit)? = null
    private var pending: InitialContent? = null

    fun setListener(listener: ((InitialContent) -> Unit)?) {
        this.listener = listener
        if (listener != null) {
            pending?.let { initial ->
                pending = null
                listener(initial)
            }
        }
    }

    fun deliver(content: String, fileName: String) {
        val initial = InitialContent(content = content, fileName = fileName)
        val current = listener
        if (current != null) {
            current(initial)
        } else {
            pending = initial
        }
    }
}
