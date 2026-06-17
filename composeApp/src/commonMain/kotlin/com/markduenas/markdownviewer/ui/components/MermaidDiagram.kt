package com.markduenas.markdownviewer.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
expect fun MermaidDiagram(
    code: String,
    modifier: Modifier = Modifier
)

