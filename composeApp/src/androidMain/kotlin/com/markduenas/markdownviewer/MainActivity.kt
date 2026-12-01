package com.markduenas.markdownviewer

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.lifecycleScope
import com.markduenas.markdownviewer.model.MAX_DOCUMENT_CHARS
import java.io.Reader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val READ_BUFFER_CHARS = 8192
private const val TOO_LARGE_MESSAGE = "# File too large\n\nThis file is larger than 10 MB and can't be opened."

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

    /**
     * Reads the file off the main thread, then hands it to the Compose UI through
     * [ContentBridge], which holds it until the UI is listening (cold start) or
     * delivers it immediately (warm start).
     */
    private fun loadContentFromUri(uri: Uri, @Suppress("UNUSED_PARAMETER") warm: Boolean = false) {
        lifecycleScope.launch {
            val content = withContext(Dispatchers.IO) { readBounded(uri) }
            if (content != null) {
                ContentBridge.deliver(content = content, fileName = uri.lastPathSegment ?: "Unknown")
            }
        }
    }

    private fun readBounded(uri: Uri): String? {
        return try {
            contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader().use { reader -> readUpTo(reader, MAX_DOCUMENT_CHARS) }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun readUpTo(reader: Reader, limit: Int): String {
        val out = StringBuilder()
        val buffer = CharArray(READ_BUFFER_CHARS)
        while (out.length <= limit) {
            val count = reader.read(buffer)
            if (count < 0) break
            out.append(buffer, 0, count)
        }
        return if (out.length > limit) TOO_LARGE_MESSAGE else out.toString()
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