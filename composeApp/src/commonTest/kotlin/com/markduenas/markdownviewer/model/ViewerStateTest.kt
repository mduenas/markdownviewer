package com.markduenas.markdownviewer.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ViewerStateTest {

    @Test
    fun defaultStateShowsAppTitleAndNoContent() {
        val state = ViewerState()
        assertEquals("Markdown Mermaid", state.title)
        assertFalse(state.hasContent)
        assertFalse(state.isLoading)
        assertEquals(1.0f, state.fontScale)
    }

    @Test
    fun titleUsesLocalFileName() {
        val state = ViewerState(source = ContentSource.LocalFile(path = "/tmp/notes.md", name = "notes.md"))
        assertEquals("notes.md", state.title)
    }

    @Test
    fun titleUsesRemoteUrlDisplayName() {
        val state = ViewerState(source = ContentSource.RemoteUrl("https://example.com/a/b/README.md"))
        assertEquals("README.md", state.title)
    }

    @Test
    fun hasContentNeedsBothSourceAndText() {
        val source = ContentSource.LocalFile(path = "/tmp/a.md", name = "a.md")
        assertTrue(ViewerState(source = source, content = "# Hi").hasContent)
        assertFalse(ViewerState(source = source, content = "").hasContent)
        assertFalse(ViewerState(source = null, content = "# Hi").hasContent)
    }

    @Test
    fun loadingStateForUrlHasTitleButNoContent() {
        val state = ViewerState(source = ContentSource.RemoteUrl("https://example.com/x.md"), isLoading = true)
        assertEquals("x.md", state.title)
        assertFalse(state.hasContent)
    }
}
