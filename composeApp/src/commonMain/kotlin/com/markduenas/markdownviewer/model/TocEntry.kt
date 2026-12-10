package com.markduenas.markdownviewer.model

data class TocEntry(
    val title: String,
    val level: Int,        // 1-6 matching H1-H6
    val characterOffset: Int  // position in the raw content string
)

fun parseToc(content: String): List<TocEntry> {
    val entries = mutableListOf<TocEntry>()
    val lines = content.split('\n')
    var currentOffset = 0
    val headingRegex = Regex("^(#{1,6})\\s+(.+)$")

    var fence: String? = null

    for (rawLine in lines) {
        val line = rawLine.removeSuffix("\r")
        val openFence = fence
        val match = if (openFence == null) headingRegex.matchEntire(line) else null
        if (openFence == null) {
            fence = fenceMarker(line)
        } else if (closesFence(line, openFence)) {
            fence = null
        }
        if (match != null) {
            val level = match.groupValues[1].length
            val title = match.groupValues[2].trim()
            entries.add(
                TocEntry(
                    title = title,
                    level = level,
                    characterOffset = currentOffset
                )
            )
        }
        currentOffset += rawLine.length + 1 // +1 for the newline character
    }
    return entries
}
