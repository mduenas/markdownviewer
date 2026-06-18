package com.markduenas.markdownviewer

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import java.io.BufferedReader

object IntentContentHolder {
    var initialContent: String? = null
    var initialFileName: String? = null
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Set app version and activity context
        try {
            val packageInfo = packageManager.getPackageInfo(packageName, 0)
            AppVersionHolder.versionName = packageInfo.versionName ?: "1.0"
        } catch (e: Exception) {
            AppVersionHolder.versionName = "1.0"
        }
        AppVersionHolder.activityContext = this

        // Handle incoming intent
        handleIntent(intent)

        setContent {
            App()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // For warm starts, deliver directly via ContentBridge so the running Compose UI reacts
        handleIntent(intent, warm = true)
    }

    private fun handleIntent(intent: Intent?, warm: Boolean = false) {
        if (intent == null) return

        when (intent.action) {
            Intent.ACTION_VIEW -> {
                intent.data?.let { uri ->
                    loadContentFromUri(uri, warm)
                }
            }
            Intent.ACTION_SEND -> {
                if (intent.type?.startsWith("text/") == true) {
                    intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.let { uri ->
                        loadContentFromUri(uri, warm)
                    } ?: run {
                        intent.getStringExtra(Intent.EXTRA_TEXT)?.let { text ->
                            deliverContent(text, "Shared Text", warm)
                        }
                    }
                }
            }
        }
    }

    private fun loadContentFromUri(uri: Uri, warm: Boolean = false) {
        try {
            val content = contentResolver.openInputStream(uri)?.use { inputStream ->
                inputStream.bufferedReader().use(BufferedReader::readText)
            }
            if (content != null) {
                deliverContent(content, uri.lastPathSegment ?: "Unknown", warm)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun deliverContent(content: String, fileName: String, warm: Boolean) {
        if (warm) {
            ContentBridge.deliver(content = content, fileName = fileName)
        } else {
            IntentContentHolder.initialContent = content
            IntentContentHolder.initialFileName = fileName
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}