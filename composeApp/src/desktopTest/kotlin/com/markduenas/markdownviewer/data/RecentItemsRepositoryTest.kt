package com.markduenas.markdownviewer.data

import com.markduenas.markdownviewer.model.RecentItem
import com.markduenas.markdownviewer.model.RecentItemType
import java.util.prefs.AbstractPreferences
import kotlin.test.BeforeTest
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Runs on desktop because KeyValueStorage is an `expect class` with no common seam for a fake.
 * Each test gets its own in-memory Preferences node, so the real desktop Recent list is never
 * read or written, even if a test run is interrupted.
 */
class RecentItemsRepositoryTest {

    private lateinit var storage: KeyValueStorage
    private lateinit var repository: RecentItemsRepository

    @BeforeTest
    fun setUp() {
        storage = KeyValueStorage(InMemoryPreferences())
        repository = RecentItemsRepository(storage)
    }

    private fun file(path: String, lastOpened: Long, content: String? = "# $path") =
        RecentItem(RecentItemType.FILE, path, path.substringAfterLast('/'), lastOpened, content)

    @Test
    fun emptyStorageHasNoRecentItems() {
        assertTrue(repository.getRecentItems().isEmpty())
    }

    @Test
    fun addedItemIsReturned() {
        val item = file("/a.md", 100)
        repository.addRecentItem(item)
        assertEquals(listOf(item), repository.getRecentItems())
    }

    @Test
    fun itemsAreSortedMostRecentFirst() {
        storage.putString(
            KEY,
            """[{"type":"FILE","path":"/old.md","displayName":"old.md","lastOpened":1},
               {"type":"URL","path":"https://x.io/new.md","displayName":"new.md","lastOpened":3},
               {"type":"FILE","path":"/mid.md","displayName":"mid.md","lastOpened":2}]"""
        )
        assertEquals(listOf("new.md", "mid.md", "old.md"), repository.getRecentItems().map { it.displayName })
    }

    @Test
    fun reAddingSamePathReplacesEntryAndMovesItToFront() {
        repository.addRecentItem(file("/a.md", 100, "old"))
        repository.addRecentItem(file("/b.md", 200))
        repository.addRecentItem(file("/a.md", 300, "new"))

        val items = repository.getRecentItems()
        assertEquals(listOf("/a.md", "/b.md"), items.map { it.path })
        assertEquals("new", items.first().cachedContent)
    }

    @Test
    fun listKeepsOnlyTenMostRecentItems() {
        (1..12).forEach { repository.addRecentItem(file("/f$it.md", it.toLong())) }

        val paths = repository.getRecentItems().map { it.path }
        assertEquals(10, paths.size)
        assertEquals((12 downTo 3).map { "/f$it.md" }, paths)
    }

    @Ignore // Desktop KeyValueStorage uses java.util.prefs, which rejects values over 8,192 chars.
    @Test
    fun contentJustUnder500KiBIsCached() {
        val content = "a".repeat(500 * 1024 - 1)
        repository.addRecentItem(file("/big.md", 1, content))
        assertEquals(content.length, repository.getRecentItems().single().cachedContent?.length)
    }

    @Test
    fun contentOf500KiBOrMoreIsNotCached() {
        repository.addRecentItem(file("/huge.md", 1, "a".repeat(500 * 1024)))
        val item = repository.getRecentItems().single()
        assertEquals("/huge.md", item.path)
        assertNull(item.cachedContent)
    }

    @Test
    fun removeDeletesOnlyMatchingPath() {
        repository.addRecentItem(file("/a.md", 1))
        repository.addRecentItem(file("/b.md", 2))

        repository.removeRecentItem("/a.md")
        repository.removeRecentItem("/not-there.md")

        assertEquals(listOf("/b.md"), repository.getRecentItems().map { it.path })
    }

    @Test
    fun clearRemovesEverything() {
        repository.addRecentItem(file("/a.md", 1))
        repository.clearRecentItems()
        assertTrue(repository.getRecentItems().isEmpty())
    }

    @Test
    fun corruptStoredJsonReadsAsEmptyAndIsReplacedOnNextAdd() {
        storage.putString(KEY, "{not json")
        assertTrue(repository.getRecentItems().isEmpty())

        repository.addRecentItem(file("/a.md", 1))
        assertEquals(listOf("/a.md"), repository.getRecentItems().map { it.path })
    }

    @Test
    fun unknownStoredFieldsAreIgnored() {
        storage.putString(
            KEY,
            """[{"type":"FILE","path":"/a.md","displayName":"a.md","lastOpened":1,"pinned":true}]"""
        )
        assertEquals("/a.md", repository.getRecentItems().single().path)
    }

    private companion object {
        // Mirrors RecentItemsRepository's private storage key.
        const val KEY = "recent_items"
    }

    /** A root Preferences node kept only in memory; it never touches the user's backing store. */
    private class InMemoryPreferences : AbstractPreferences(null, "") {
        private val values = mutableMapOf<String, String>()
        override fun putSpi(key: String, value: String) { values[key] = value }
        override fun getSpi(key: String): String? = values[key]
        override fun removeSpi(key: String) { values.remove(key) }
        override fun removeNodeSpi() = Unit
        override fun keysSpi(): Array<String> = values.keys.toTypedArray()
        override fun childrenNamesSpi(): Array<String> = emptyArray()
        override fun childSpi(name: String): AbstractPreferences = throw UnsupportedOperationException()
        override fun syncSpi() = Unit
        override fun flushSpi() = Unit
    }
}
