package com.markduenas.markdownviewer.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TocEntryTest {

    @Test
    fun emptyContentHasNoEntries() {
        assertTrue(parseToc("").isEmpty())
    }

    @Test
    fun contentWithoutHeadingsHasNoEntries() {
        assertTrue(parseToc("Just a paragraph.\n\n- a list\n- of items\n").isEmpty())
    }

    @Test
    fun allSixHeadingLevelsAreRecognised() {
        val content = (1..6).joinToString("\n") { level -> "#".repeat(level) + " Level $level" }
        val toc = parseToc(content)
        assertEquals((1..6).toList(), toc.map { it.level })
        assertEquals((1..6).map { "Level $it" }, toc.map { it.title })
    }

    @Test
    fun sevenHashesIsNotAHeading() {
        assertTrue(parseToc("####### Too deep").isEmpty())
    }

    @Test
    fun hashWithoutFollowingSpaceIsNotAHeading() {
        assertTrue(parseToc("#hashtag\n##also-not").isEmpty())
    }

    @Test
    fun hashOnItsOwnIsNotAHeading() {
        assertTrue(parseToc("#\n##\n").isEmpty())
    }

    @Test
    fun indentedHashIsNotTreatedAsHeading() {
        assertTrue(parseToc("    # indented code").isEmpty())
    }

    @Test
    fun titleKeepsInlineMarkupAndIsTrimmed() {
        val toc = parseToc("## **Bold** and `code`   ")
        assertEquals(TocEntry(title = "**Bold** and `code`", level = 2, characterOffset = 0), toc.single())
    }

    @Test
    fun tabAfterHashesIsAccepted() {
        assertEquals("Tabbed", parseToc("#\tTabbed").single().title)
    }

    @Test
    fun characterOffsetPointsAtStartOfHeadingLine() {
        val content = "intro\n\n# First\ntext\n## Second\n"
        val toc = parseToc(content)
        assertEquals(2, toc.size)
        toc.forEach { entry ->
            assertTrue(content.startsWith("#", entry.characterOffset), "offset ${entry.characterOffset}")
        }
        assertEquals(content.indexOf("# First"), toc[0].characterOffset)
        assertEquals(content.indexOf("## Second"), toc[1].characterOffset)
    }

    @Test
    fun headingOnLastLineWithoutTrailingNewlineIsFound() {
        val content = "text\n# End"
        assertEquals(TocEntry("End", 1, 5), parseToc(content).single())
    }

    @Test
    fun commentsInsideFencedCodeBlocksAreNotHeadings() {
        val content = "# Setup\n\n```bash\n# install deps\nnpm i\n```\n\n~~~python\n# a comment\n~~~\n\n## Usage\n"
        assertEquals(listOf("Setup", "Usage"), parseToc(content).map { it.title })
    }

    @Test
    fun longerFenceIsNotClosedByShorterRun() {
        val content = "````md\n```\n# still code\n```\n````\n# Real\n"
        assertEquals(listOf("Real"), parseToc(content).map { it.title })
    }

    @Test
    fun inlineCodeSpanWithThreeBackticksDoesNotOpenFence() {
        // CommonMark: a backtick fence's info string may not contain backticks.
        val content = "# One\n```code```\n# Two\n"
        assertEquals(listOf("One", "Two"), parseToc(content).map { it.title })
    }

    @Test
    fun tildeFenceInfoStringMayContainBackticks() {
        val content = "~~~ a`b`\n# inside\n~~~\n# After\n"
        assertEquals(listOf("After"), parseToc(content).map { it.title })
    }

    @Test
    fun closingFenceIndentedFourSpacesIsStillCode() {
        // CommonMark: a closing fence may be indented at most three spaces.
        val content = "```\n    ```\n# inside\n```\n# After\n"
        assertEquals(listOf("After"), parseToc(content).map { it.title })
    }

    @Test
    fun closingFenceIndentedThreeSpacesClosesBlock() {
        val content = "```\n# inside\n   ```  \n# After\n"
        assertEquals(listOf("After"), parseToc(content).map { it.title })
    }

    @Test
    fun unclosedFenceHidesRestOfDocument() {
        // CommonMark: an unclosed fence runs to the end of the document.
        val content = "# Before\n```\n# inside\n"
        assertEquals(listOf("Before"), parseToc(content).map { it.title })
    }

    @Test
    fun windowsLineEndingsStillProduceHeadingsWithCorrectOffsets() {
        val content = "# One\r\nbody\r\n## Two\r\n"
        val toc = parseToc(content)
        assertEquals(listOf("One", "Two"), toc.map { it.title })
        assertEquals(listOf(0, content.indexOf("## Two")), toc.map { it.characterOffset })
    }
}
