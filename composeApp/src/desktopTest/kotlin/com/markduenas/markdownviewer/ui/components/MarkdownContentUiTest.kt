package com.markduenas.markdownviewer.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.markduenas.markdownviewer.model.MarkdownFixtures
import com.markduenas.markdownviewer.model.chunkIndexForOffset
import com.markduenas.markdownviewer.model.parseToc
import com.markduenas.markdownviewer.model.splitIntoChunks
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class MarkdownContentUiTest {

    // No mermaid blocks: they would create real WebViews.
    private val content = MarkdownFixtures.build(300_000, mermaidEvery = 0)
    private val chunks = splitIntoChunks(content)

    private class Handles {
        lateinit var listState: LazyListState
        val target = mutableStateOf<Int?>(null)
    }

    private fun ComposeUiTest.showDocument(): Handles {
        val handles = Handles()
        setContent {
            MaterialTheme {
                handles.listState = rememberLazyListState()
                val target = handles.target.value
                LaunchedEffect(target) {
                    if (target != null) handles.listState.scrollToOffset(chunks, target)
                }
                Box(modifier = Modifier.size(600.dp, 800.dp)) {
                    MarkdownContent(chunks = chunks, listState = handles.listState)
                }
            }
        }
        return handles
    }

    private fun describeLayout(state: LazyListState): String {
        val info = state.layoutInfo
        val visible = info.visibleItemsInfo.joinToString { "${it.index}:${it.size}px" }
        return "totalItems=${info.totalItemsCount}, viewport=${info.viewportSize}, visible=[$visible], " +
            "firstOffset=${state.firstVisibleItemScrollOffset}"
    }

    /** Requests a scroll through a LaunchedEffect (as the app does) and checks where the list landed. */
    private fun ComposeUiTest.scrollToOffsetAndSettle(handles: Handles, offset: Int) {
        val expected = chunkIndexForOffset(chunks, offset)
        runOnIdle { handles.target.value = offset }
        runCatching { waitUntil(timeoutMillis = 10_000) { handles.listState.firstVisibleItemIndex == expected } }
        waitForIdle()
        assertEquals(
            expected,
            handles.listState.firstVisibleItemIndex,
            "list did not scroll to the chunk containing offset $offset " +
                "(scrollInProgress=${handles.listState.isScrollInProgress}, " +
                "canScrollForward=${handles.listState.canScrollForward}, " + describeLayout(handles.listState) + ")"
        )
    }

    @Test
    fun onlyChunksNearTheViewportAreComposed() = runComposeUiTest {
        assertTrue(chunks.size > 50, "fixture should produce many chunks")
        showDocument()
        onNodeWithText("Section 0").assertExists()
        onNodeWithText("Section 150").assertDoesNotExist()
    }

    @Test
    fun tocEntryOffsetScrollsToItsSection() = runComposeUiTest {
        val handles = showDocument()
        val entry = parseToc(content).first { it.title == "Section 150" }
        scrollToOffsetAndSettle(handles, entry.characterOffset)
        onNodeWithText("Section 150").assertExists()
        onNodeWithText("Section 0").assertDoesNotExist()
    }

    @Test
    fun searchMatchOffsetScrollsToItsChunk() = runComposeUiTest {
        val handles = showDocument()
        val offset = content.indexOf("# Section 200\n")
        assertTrue(offset > 0)
        scrollToOffsetAndSettle(handles, offset)
        onNodeWithText("Section 200").assertExists()
    }
}
