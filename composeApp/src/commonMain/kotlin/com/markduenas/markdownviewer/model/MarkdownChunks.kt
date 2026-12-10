package com.markduenas.markdownviewer.model

const val DEFAULT_CHUNK_CHARS = 4000
const val MAX_DOCUMENT_CHARS = 10_000_000
private const val MAX_LINK_DEFINITIONS = 200
private val LINK_DEFINITION = Regex("""(?m)^ {0,3}\[(?!\^)[^\]]+]:[ \t]*\S.*$""")

/**
 * A slice of the document rendered as one lazy list item.
 * [start] and [end] are offsets into the original content; [text] is what gets rendered.
 */
data class MarkdownChunk(val start: Int, val end: Int, val text: String)

fun isWithinSizeLimit(content: String): Boolean = content.length <= MAX_DOCUMENT_CHARS

/**
 * Splits [content] into chunks at safe top-level block boundaries so each chunk can be
 * parsed and rendered independently. A boundary is only placed after a blank line,
 * outside a fenced code block, before a line that cannot continue the previous block.
 * Link reference definitions are appended to every chunk so reference links still resolve.
 */
fun splitIntoChunks(content: String, targetChars: Int = DEFAULT_CHUNK_CHARS): List<MarkdownChunk> {
    if (content.isEmpty()) return emptyList()
    val starts = findChunkStarts(content, targetChars)
    val suffix = linkDefinitionSuffix(content)
    return starts.mapIndexed { index, start ->
        val end = if (index + 1 < starts.size) starts[index + 1] else content.length
        MarkdownChunk(start = start, end = end, text = content.substring(start, end) + suffix)
    }
}

/** Index of the chunk containing [offset], clamped to the valid range. */
fun chunkIndexForOffset(chunks: List<MarkdownChunk>, offset: Int): Int {
    if (chunks.isEmpty()) return 0
    var low = 0
    var high = chunks.lastIndex
    while (low < high) {
        val mid = (low + high + 1) / 2
        if (chunks[mid].start <= offset) low = mid else high = mid - 1
    }
    return low
}

private fun findChunkStarts(content: String, targetChars: Int): List<Int> {
    val starts = mutableListOf(0)
    var chunkStart = 0
    var fence: String? = null
    var previousBlank = false
    var pos = 0
    while (pos < content.length) {
        val eol = content.indexOf('\n', pos).let { if (it == -1) content.length else it }
        val line = content.substring(pos, eol)
        val openFence = fence
        if (openFence == null) {
            if (previousBlank && pos - chunkStart >= targetChars && isBlockStart(line)) {
                starts.add(pos)
                chunkStart = pos
            }
            fence = fenceMarker(line)
        } else if (closesFence(line, openFence)) {
            fence = null
        }
        previousBlank = line.isBlank()
        pos = eol + 1
    }
    return starts
}

/** Returns the fence run (e.g. "```") if [line] opens a fenced code block. */
internal fun fenceMarker(line: String): String? {
    val trimmed = line.trimStart()
    if (line.length - trimmed.length > 3) return null
    val ch = trimmed.firstOrNull() ?: return null
    if (ch != '`' && ch != '~') return null
    val run = trimmed.takeWhile { it == ch }
    if (run.length < 3) return null
    // A backtick fence's info string may not contain backticks (e.g. "```code```" is inline code).
    if (ch == '`' && trimmed.indexOf('`', run.length) != -1) return null
    return run
}

/** True when [line] closes a fence opened with [marker]: at most 3 spaces of indent, then a run at least as long. */
internal fun closesFence(line: String, marker: String): Boolean {
    val indent = line.takeWhile { it == ' ' }.length
    if (indent > 3) return false
    val rest = line.substring(indent).trimEnd()
    return rest.length >= marker.length && rest.all { it == marker[0] }
}

/** True when [line] starts a new top-level block and cannot continue a list, quote, table or HTML block. */
private fun isBlockStart(line: String): Boolean {
    val first = line.firstOrNull() ?: return false
    if (first == ' ' || first == '\t' || first == '>' || first == '|' || first == '<') return false
    if (first == '\r') return false
    return !startsWithListMarker(line)
}

private fun startsWithListMarker(line: String): Boolean {
    val first = line[0]
    if ((first == '-' || first == '*' || first == '+') && line.length > 1 && (line[1] == ' ' || line[1] == '\t')) {
        return true
    }
    val digits = line.takeWhile { it.isDigit() }.length
    if (digits == 0 || digits >= line.length - 1) return false
    val delimiter = line[digits]
    return (delimiter == '.' || delimiter == ')') && (line[digits + 1] == ' ' || line[digits + 1] == '\t')
}

private fun linkDefinitionSuffix(content: String): String {
    val definitions = LINK_DEFINITION.findAll(content).take(MAX_LINK_DEFINITIONS).map { it.value }.toList()
    return if (definitions.isEmpty()) "" else "\n\n" + definitions.joinToString("\n")
}
