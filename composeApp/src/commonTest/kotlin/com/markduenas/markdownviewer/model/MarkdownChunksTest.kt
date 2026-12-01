package com.markduenas.markdownviewer.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.measureTime

class MarkdownChunksTest {

    private fun reassemble(content: String, chunks: List<MarkdownChunk>): String =
        chunks.joinToString("") { content.substring(it.start, it.end) }

    @Test
    fun emptyContentHasNoChunks() {
        assertTrue(splitIntoChunks("").isEmpty())
    }

    @Test
    fun smallDocumentIsOneChunk() {
        val content = "# Title\n\nHello\n"
        val chunks = splitIntoChunks(content, targetChars = 4000)
        assertEquals(1, chunks.size)
        assertEquals(content, chunks[0].text)
    }

    @Test
    fun chunksCoverContentExactlyWithoutGaps() {
        val content = MarkdownFixtures.build(200_000)
        val chunks = splitIntoChunks(content, targetChars = 4000)
        assertTrue(chunks.size > 1)
        assertEquals(content, reassemble(content, chunks))
    }

    @Test
    fun blankLinesInsideFenceNeverSplit() {
        val fence = "```text\n" + "line\n\nline\n\n".repeat(50) + "```\n\n"
        val content = "intro\n\n$fence" + "after\n"
        val chunks = splitIntoChunks(content, targetChars = 20)
        val fenceChunk = chunks.single { it.text.contains("```text") }
        assertEquals(2, fenceChunk.text.split("```").size - 1)
    }

    @Test
    fun listItemsSeparatedByBlankLineStayTogether() {
        val content = "- a\n\n- b\n\n- c\n\nParagraph\n"
        val chunks = splitIntoChunks(content, targetChars = 1)
        val listChunk = chunks.first()
        assertTrue(listChunk.text.contains("- a") && listChunk.text.contains("- c"))
    }

    @Test
    fun linkReferenceDefinitionsAreAvailableToEveryChunk() {
        val content = "See [x][ref].\n\n" + "filler paragraph\n\n".repeat(20) + "[ref]: https://example.com\n"
        val chunks = splitIntoChunks(content, targetChars = 30)
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.text.contains("[ref]: https://example.com") })
    }

    @Test
    fun chunkIndexForOffsetFindsContainingChunk() {
        val content = MarkdownFixtures.build(50_000)
        val chunks = splitIntoChunks(content, targetChars = 4000)
        assertEquals(0, chunkIndexForOffset(chunks, 0))
        assertEquals(chunks.lastIndex, chunkIndexForOffset(chunks, content.length - 1))
        val mid = chunks[chunks.size / 2]
        assertEquals(chunks.size / 2, chunkIndexForOffset(chunks, mid.start))
        assertEquals(chunks.size / 2, chunkIndexForOffset(chunks, mid.end - 1))
    }

    @Test
    fun twoMegabyteDocumentSplitsAndParsesTocWithinBudget() {
        val content = MarkdownFixtures.build(2_000_000)
        val elapsed = measureTime {
            val chunks = splitIntoChunks(content)
            assertTrue(chunks.size > 100)
            assertTrue(parseToc(content).isNotEmpty())
        }
        assertTrue(elapsed.inWholeMilliseconds < 2_000, "took $elapsed")
    }

    @Test
    fun everyChunkStaysNearTargetSize() {
        val content = MarkdownFixtures.build(1_000_000)
        val chunks = splitIntoChunks(content, targetChars = 4000)
        val largest = chunks.maxOf { it.end - it.start }
        assertTrue(largest < 4000 + 2_000, "largest chunk $largest")
    }

    @Test
    fun documentSizeLimitIsEnforced() {
        assertTrue(isWithinSizeLimit("x".repeat(1000)))
        assertTrue(!isWithinSizeLimit("x".repeat(MAX_DOCUMENT_CHARS + 1)))
    }
}
