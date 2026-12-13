package com.markduenas.markdownviewer.data

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess

class UrlFetcher(private val client: HttpClient = createHttpClient()) {

    suspend fun fetch(url: String): Result<String> = runCatching {
        require(url.startsWith("https://") || url.startsWith("http://")) {
            "URL must start with https:// or http://"
        }

        val resolvedUrl = transformToRawUrl(url)
        val response = client.get(resolvedUrl)
        require(response.status.isSuccess()) {
            "Server returned ${response.status.value} ${response.status.description}"
        }

        val contentLength = response.headers["Content-Length"]?.toLongOrNull() ?: 0
        require(contentLength <= MAX_SIZE_BYTES) {
            "File too large (max ${MAX_SIZE_BYTES / 1024 / 1024}MB)"
        }

        val contentType = response.headers["Content-Type"] ?: ""
        require(contentType.contains("text/") || contentType.contains("application/octet-stream") || contentType.isEmpty()) {
            "URL does not point to a text file (received: $contentType). For GitHub files, use the raw URL or paste the blob URL and the app will convert it automatically."
        }

        val body = response.bodyAsText()

        // Reject responses that look like HTML pages (catches cases where Content-Type was wrong)
        require(!looksLikeHtml(body)) {
            "URL returned an HTML page instead of markdown. For GitHub files, use the raw URL (raw.githubusercontent.com) or the app will convert GitHub blob URLs automatically."
        }

        body
    }

    companion object {
        private const val MAX_SIZE_BYTES = 5 * 1024 * 1024L

        // GitHub: https://github.com/user/repo/blob/branch/path/file.md
        //      → https://raw.githubusercontent.com/user/repo/branch/path/file.md
        private val GITHUB_BLOB_REGEX = Regex(
            "^https://github\\.com/([^/]+)/([^/]+)/blob/(.+)$"
        )

        // GitLab: https://gitlab.com/user/repo/-/blob/branch/path/file.md
        //       → https://gitlab.com/user/repo/-/raw/branch/path/file.md
        private val GITLAB_BLOB_REGEX = Regex(
            "^(https://gitlab\\.com/[^/]+/[^/]+/-)/blob/(.+)$"
        )

        fun transformToRawUrl(url: String): String {
            GITHUB_BLOB_REGEX.matchEntire(url)?.let { match ->
                val (user, repo, branchAndPath) = match.destructured
                return "https://raw.githubusercontent.com/$user/$repo/$branchAndPath"
            }
            GITLAB_BLOB_REGEX.matchEntire(url)?.let { match ->
                val (base, branchAndPath) = match.destructured
                return "$base/raw/$branchAndPath"
            }
            return url
        }

        private fun looksLikeHtml(content: String): Boolean {
            val trimmed = content.trimStart()
            return trimmed.startsWith("<!DOCTYPE html", ignoreCase = true) ||
                trimmed.startsWith("<html", ignoreCase = true) ||
                (trimmed.startsWith("<") && trimmed.contains("<head") && trimmed.contains("<body"))
        }
    }
}
