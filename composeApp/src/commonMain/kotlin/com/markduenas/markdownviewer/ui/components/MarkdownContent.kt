package com.markduenas.markdownviewer.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.mikepenz.markdown.coil3.Coil3ImageTransformerImpl
import com.mikepenz.markdown.compose.Markdown
import com.mikepenz.markdown.compose.components.markdownComponents
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.markdownAnnotator
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode

@Composable
fun MarkdownContent(
    content: String,
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
    searchQuery: String = "",
    highlightIndex: Int = -1,
    matches: List<Int> = emptyList(),
    fontScale: Float = 1.0f
) {
    var zoom by remember { mutableStateOf(1f) }
    val minZoom = 0.7f
    val maxZoom = 3.0f

    val transformState = rememberTransformableState { zoomChange, _, _ ->
        zoom = (zoom * zoomChange).coerceIn(minZoom, maxZoom)
    }

    val progress = if (scrollState.maxValue > 0) {
        scrollState.value.toFloat() / scrollState.maxValue.toFloat()
    } else {
        0f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .transformable(state = transformState)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        zoom = 1f
                    }
                )
            },
        contentAlignment = Alignment.TopCenter
    ) {
        // Main scrollable content
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 800.dp)
                    .fillMaxWidth()
                    .graphicsLayer(
                        scaleX = zoom,
                        scaleY = zoom,
                        transformOrigin = TransformOrigin(0.5f, 0f)
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                CompositionLocalProvider(
                    LocalDensity provides Density(
                        density = LocalDensity.current.density,
                        fontScale = fontScale
                    )
                ) {
                    Markdown(
                        content = content,
                        colors = markdownColor(),
                        typography = markdownTypography(),
                        imageTransformer = Coil3ImageTransformerImpl,
                        annotator = remember(searchQuery, highlightIndex, matches) {
                            markdownAnnotator { docContent, child ->
                                if (searchQuery.isNotEmpty() && child.type == MarkdownTokenTypes.TEXT) {
                                    val text = docContent.substring(child.startOffset, child.endOffset)
                                    var lastIndex = 0
                                    var index = text.indexOf(searchQuery, ignoreCase = true)
                                    if (index != -1) {
                                        while (index != -1) {
                                            if (index > lastIndex) {
                                                append(text.substring(lastIndex, index))
                                            }

                                            val absolutePos = child.startOffset + index
                                            val isCurrent = matches.getOrNull(highlightIndex) == absolutePos

                                            val bgStyle = SpanStyle(
                                                background = if (isCurrent) Color(0xFFFF9800) else Color.Yellow,
                                                color = Color.Black
                                            )

                                            pushStyle(bgStyle)
                                            append(text.substring(index, index + searchQuery.length))
                                            pop()

                                            lastIndex = index + searchQuery.length
                                            index = text.indexOf(searchQuery, lastIndex, ignoreCase = true)
                                        }
                                        if (lastIndex < text.length) {
                                            append(text.substring(lastIndex))
                                        }
                                        true
                                    } else {
                                        false
                                    }
                                } else {
                                    false
                                }
                            }
                        },
                        components = markdownComponents(
                            codeFence = { codeFenceData ->
                                val language = codeFenceData.node.findChildOfType(
                                    org.intellij.markdown.MarkdownTokenTypes.FENCE_LANG
                                )?.let { langNode ->
                                    codeFenceData.content.substring(langNode.startOffset, langNode.endOffset)
                                }?.trim()?.lowercase()

                                val codeContent = extractCodeContent(codeFenceData.node, codeFenceData.content)

                                if (language == "mermaid") {
                                    MermaidDiagram(code = codeContent)
                                } else {
                                    CopyableCodeBlock(
                                        content = codeFenceData.content,
                                        node = codeFenceData.node,
                                        rawCodeContent = codeContent
                                    )
                                }
                            }
                        )
                    )
                }
            }
        }

        // Reading progress indicator pinned to top
        LinearProgressIndicator(
            progress = progress,
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .align(Alignment.TopCenter),
            color = MaterialTheme.colorScheme.primary,
            trackColor = Color.Transparent
        )
    }
}

/**
 * Extract the actual code content from a code fence node.
 */
private fun extractCodeContent(node: ASTNode, content: String): String {
    // Find the CODE_FENCE_CONTENT children
    val codeLines = mutableListOf<String>()

    node.children.forEach { child ->
        if (child.type.toString() == "CODE_FENCE_CONTENT") {
            codeLines.add(content.substring(child.startOffset, child.endOffset))
        }
    }

    return if (codeLines.isNotEmpty()) {
        codeLines.joinToString("\n")
    } else {
        // Fallback: try to extract content between fence markers
        val lines = content.substring(node.startOffset, node.endOffset).lines()
        if (lines.size > 2) {
            lines.drop(1).dropLast(1).joinToString("\n")
        } else {
            ""
        }
    }
}

/**
 * Extension to find a child node of a specific type.
 */
private fun ASTNode.findChildOfType(type: org.intellij.markdown.IElementType): ASTNode? {
    return children.firstOrNull { it.type == type }
}
