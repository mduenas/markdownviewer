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

    @Test
    fun chunkIndexForOffsetOnEmptyListIsZero() {
        assertEquals(0, chunkIndexForOffset(emptyList(), 42))
    }

    @Test
    fun chunkIndexForOffsetClampsOutOfRangeOffsets() {
        val content = MarkdownFixtures.build(20_000)
        val chunks = splitIntoChunks(content, targetChars = 2000)
        assertEquals(0, chunkIndexForOffset(chunks, -5))
        assertEquals(chunks.lastIndex, chunkIndexForOffset(chunks, content.length + 100))
    }

    @Test
    fun blankLinesInsideTildeFenceNeverSplit() {
        val fence = "~~~\n" + "code\n\n".repeat(30) + "~~~\n\n"
        val content = "intro\n\n$fence" + "after\n"
        val chunks = splitIntoChunks(content, targetChars = 10)
        assertEquals(1, chunks.count { it.text.contains("~~~") })
    }

    @Test
    fun orderedListItemsSeparatedByBlankLineStayTogether() {
        val content = "1. one\n\n2. two\n\n3) three\n\nParagraph\n"
        val chunks = splitIntoChunks(content, targetChars = 1)
        assertTrue(chunks.first().text.contains("1. one") && chunks.first().text.contains("3) three"))
        assertEquals(content, reassemble(content, chunks))
    }

    @Test
    fun indentedContinuationAndQuotesStayWithPreviousBlock() {
        val content = "- item\n\n  continued\n\n> quote\n\n> more quote\n\nNext\n"
        val chunks = splitIntoChunks(content, targetChars = 1)
        assertTrue(chunks.none { it.text.startsWith("  continued") })
        assertTrue(chunks.none { it.text.startsWith("> more quote") })
    }

    @Test
    fun boundariesFallOnlyAfterBlankLines() {
        val content = MarkdownFixtures.build(100_000)
        val chunks = splitIntoChunks(content, targetChars = 1000)
        chunks.drop(1).forEach { chunk ->
            assertTrue(content.substring(0, chunk.start).endsWith("\n\n"), "split at ${chunk.start}")
        }
    }

    @Test
    fun footnoteDefinitionsAreNotCopiedIntoOtherChunks() {
        val content = "Text[^1].\n\n" + "filler paragraph\n\n".repeat(20) + "[^1]: The note\n"
        val chunks = splitIntoChunks(content, targetChars = 30)
        assertTrue(chunks.size > 1)
        assertEquals(1, chunks.count { it.text.contains("[^1]: The note") })
    }

    @Test
    fun linkDefinitionSuffixIsCappedAt200() {
        val definitions = (1..250).joinToString("\n") { "[r$it]: https://example.com/$it" }
        val content = "Para\n\n$definitions\n"
        val text = splitIntoChunks(content).single().text
        val appended = text.removePrefix(content)
        assertEquals(200, appended.lines().count { it.startsWith("[r") })
    }
}
