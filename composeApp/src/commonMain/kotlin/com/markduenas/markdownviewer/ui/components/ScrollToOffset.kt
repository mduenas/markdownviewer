package com.markduenas.markdownviewer.ui.components

import androidx.compose.foundation.lazy.LazyListState
import com.markduenas.markdownviewer.model.MarkdownChunk
import com.markduenas.markdownviewer.model.chunkIndexForOffset

/**
 * Jumps so the chunk containing character [offset] is at the top.
 *
 * This snaps instead of animating: chunks are several screens tall, and
 * animateScrollToItem was observed stopping well short of far targets.
 */
suspend fun LazyListState.scrollToOffset(chunks: List<MarkdownChunk>, offset: Int) {
    if (chunks.isEmpty()) return
    scrollToItem(chunkIndexForOffset(chunks, offset))
}
