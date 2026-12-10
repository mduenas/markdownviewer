package com.markduenas.markdownviewer.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecentItemTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun localFileSourceKeepsPathNameAndCachedContent() {
        val before = currentTimeMillis()
        val item = RecentItem.fromSource(ContentSource.LocalFile(path = "/docs/a.md", name = "a.md"), "# A")
        val after = currentTimeMillis()

        assertEquals(RecentItemType.FILE, item.type)
        assertEquals("/docs/a.md", item.path)
        assertEquals("a.md", item.displayName)
        assertEquals("# A", item.cachedContent)
        assertTrue(item.lastOpened in before..after, "lastOpened ${item.lastOpened} not in $before..$after")
    }

    @Test
    fun remoteUrlSourceNeverCachesContent() {
        val url = "https://example.com/docs/guide.md"
        val item = RecentItem.fromSource(ContentSource.RemoteUrl(url), "# fetched body")

        assertEquals(RecentItemType.URL, item.type)
        assertEquals(url, item.path)
        assertEquals("guide.md", item.displayName)
        assertNull(item.cachedContent)
    }

    @Test
    fun jsonRoundTripPreservesAllFields() {
        val item = RecentItem(RecentItemType.FILE, "/a.md", "a.md", 1234L, "body")
        val decoded = json.decodeFromString<RecentItem>(json.encodeToString(item))
        assertEquals(item, decoded)
    }

    @Test
    fun jsonWithoutCachedContentDecodesToNull() {
        val stored = """{"type":"URL","path":"https://x.io/a.md","displayName":"a.md","lastOpened":5}"""
        assertNull(json.decodeFromString<RecentItem>(stored).cachedContent)
    }
}
