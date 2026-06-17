package com.markduenas.markdownviewer

import com.markduenas.markdownviewer.data.UrlFetcher
import kotlin.test.Test
import kotlin.test.assertEquals

class ComposeAppCommonTest {

    @Test
    fun example() {
        assertEquals(3, 1 + 2)
    }

    @Test
    fun githubBlobUrlTransformedToRaw() {
        val blob = "https://github.com/markduenas/myrepo/blob/main/docs/README.md"
        val expected = "https://raw.githubusercontent.com/markduenas/myrepo/main/docs/README.md"
        assertEquals(expected, UrlFetcher.transformToRawUrl(blob))
    }

    @Test
    fun gitlabBlobUrlTransformedToRaw() {
        val blob = "https://gitlab.com/markduenas/myrepo/-/blob/main/docs/README.md"
        val expected = "https://gitlab.com/markduenas/myrepo/-/raw/main/docs/README.md"
        assertEquals(expected, UrlFetcher.transformToRawUrl(blob))
    }

    @Test
    fun rawUrlPassedThrough() {
        val raw = "https://raw.githubusercontent.com/markduenas/myrepo/main/README.md"
        assertEquals(raw, UrlFetcher.transformToRawUrl(raw))
    }

    @Test
    fun plainHttpsUrlPassedThrough() {
        val url = "https://example.com/docs/guide.md"
        assertEquals(url, UrlFetcher.transformToRawUrl(url))
    }
}