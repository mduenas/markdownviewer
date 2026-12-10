package com.markduenas.markdownviewer.model

import kotlin.test.Test
import kotlin.test.assertEquals

class ContentSourceTest {

    @Test
    fun remoteUrlDisplayNameIsLastPathSegment() {
        val source = ContentSource.RemoteUrl("https://example.com/docs/guide.md")
        assertEquals("guide.md", source.displayName)
    }

    @Test
    fun remoteUrlWithTrailingSlashFallsBackToFullUrl() {
        val url = "https://example.com/docs/"
        assertEquals(url, ContentSource.RemoteUrl(url).displayName)
    }

    @Test
    fun remoteUrlWithoutSlashFallsBackToItself() {
        assertEquals("README.md", ContentSource.RemoteUrl("README.md").displayName)
    }
}
