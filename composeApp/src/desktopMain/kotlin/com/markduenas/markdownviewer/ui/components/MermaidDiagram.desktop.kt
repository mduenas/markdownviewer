package com.markduenas.markdownviewer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import javafx.application.Platform
import javafx.embed.swing.JFXPanel
import javafx.scene.Scene
import javafx.scene.web.WebView
import markdownviewer.composeapp.generated.resources.Res
import org.jetbrains.compose.resources.ExperimentalResourceApi
import java.awt.BorderLayout
import javax.swing.JPanel

@OptIn(ExperimentalResourceApi::class)
@Composable
actual fun MermaidDiagram(
    code: String,
    modifier: Modifier
) {
    val isDarkTheme = isSystemInDarkTheme()
    var htmlContent by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(code, isDarkTheme) {
        try {
            val template = Res.readBytes("files/mermaid_template.html").decodeToString()
            val themeClass = if (isDarkTheme) "dark" else "light"
            val mermaidTheme = if (isDarkTheme) "dark" else "default"
            htmlContent = template
                .replace("{{THEME}}", themeClass)
                .replace("{{MERMAID_THEME}}", mermaidTheme)
                .replace("{{MERMAID_CODE}}", code.trim())
        } catch (e: Exception) {
            htmlContent = """
                <!DOCTYPE html>
                <html><body style="color:red;font-family:monospace;padding:16px;">
                Error loading Mermaid template: ${e.message}
                </body></html>
            """.trimIndent()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        val html = htmlContent
        if (html != null) {
            val panel = remember { createJavaFxWebViewPanel() }

            LaunchedEffect(html) {
                Platform.runLater {
                    val webView = panel.getClientProperty("webView") as? WebView
                    webView?.engine?.loadContent(html, "text/html")
                }
            }

            SwingPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 200.dp, max = 800.dp),
                factory = { panel }
            )
        }
    }
}

private fun createJavaFxWebViewPanel(): JPanel {
    val jfxPanel = JFXPanel()
    val container = JPanel(BorderLayout()).apply {
        add(jfxPanel, BorderLayout.CENTER)
    }

    Platform.startup {}
    Platform.runLater {
        val webView = WebView()
        webView.isContextMenuEnabled = false
        jfxPanel.scene = Scene(webView)
        container.putClientProperty("webView", webView)
    }

    return container
}
