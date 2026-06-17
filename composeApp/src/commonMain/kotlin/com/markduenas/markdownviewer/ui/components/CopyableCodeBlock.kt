package com.markduenas.markdownviewer.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.mikepenz.markdown.compose.elements.MarkdownCodeFence
import org.intellij.markdown.ast.ASTNode
import kotlinx.coroutines.delay

@Composable
fun CopyableCodeBlock(
    content: String,
    node: ASTNode,
    rawCodeContent: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopEnd
    ) {
        MarkdownCodeFence(
            content = content,
            node = node
        )

        var copied by remember { mutableStateOf(false) }
        val clipboardManager = LocalClipboardManager.current

        LaunchedEffect(copied) {
            if (copied) {
                delay(2000)
                copied = false
            }
        }

        IconButton(
            onClick = {
                clipboardManager.setText(AnnotatedString(rawCodeContent))
                copied = true
            },
            modifier = Modifier
                .padding(top = 8.dp, end = 8.dp)
                .size(32.dp)
        ) {
            Icon(
                imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                contentDescription = "Copy code",
                tint = if (copied) Color.Green else MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
