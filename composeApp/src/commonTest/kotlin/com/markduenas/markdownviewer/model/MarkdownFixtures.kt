package com.markduenas.markdownviewer.model

/** Builds synthetic markdown documents of roughly [targetChars] characters. */
object MarkdownFixtures {
    private const val SECTION_LIMIT = 100_000

    fun build(targetChars: Int, mermaidEvery: Int = 20): String {
        val out = StringBuilder(targetChars + 1024)
        var section = 0
        while (out.length < targetChars && section < SECTION_LIMIT) {
            appendSection(out, section, mermaidEvery)
            section++
        }
        return out.toString()
    }

    private fun appendSection(out: StringBuilder, n: Int, mermaidEvery: Int) {
        out.append("# Section ").append(n).append("\n\n")
        out.append("Paragraph with **bold**, `code` and a [link](https://example.com/").append(n).append(").\n")
        out.append("Second line of the paragraph to give it some body text.\n\n")
        out.append("- item one\n- item two\n\n  continued item two\n- item three\n\n")
        out.append("| a | b |\n|---|---|\n| 1 | 2 |\n\n")
        out.append("```kotlin\nfun f() {\n\n    println(").append(n).append(")\n}\n```\n\n")
        if (mermaidEvery > 0 && n % mermaidEvery == 0) {
            out.append("```mermaid\ngraph TD\n  A-->B\n\n  B-->C\n```\n\n")
        }
    }
}
