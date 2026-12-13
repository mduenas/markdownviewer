package com.markduenas.markdownviewer.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class UrlFetcherTest {

    private val requestedUrls = mutableListOf<String>()

    private fun fetcher(
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData
    ): UrlFetcher {
        val engine = MockEngine { request ->
            requestedUrls += request.url.toString()
            handler(request)
        }
        return UrlFetcher(HttpClient(engine))
    }

    private fun MockRequestHandleScope.text(
        body: String,
        contentType: String? = "text/plain; charset=utf-8",
        status: HttpStatusCode = HttpStatusCode.OK,
        contentLength: Long? = null
    ): HttpResponseData {
        val pairs = buildList {
            contentType?.let { add("Content-Type" to listOf(it)) }
            contentLength?.let { add("Content-Length" to listOf(it.toString())) }
        }
        return respond(body, status, headersOf(*pairs.toTypedArray()))
    }

    private fun errorMessage(result: Result<String>): String =
        result.exceptionOrNull()?.message ?: error("expected failure but got ${result.getOrNull()}")

    // --- transformToRawUrl ---

    @Test
    fun githubBlobUrlTransformedToRaw() {
        val blob = "https://github.com/markduenas/myrepo/blob/main/docs/README.md"
        val expected = "https://raw.githubusercontent.com/markduenas/myrepo/main/docs/README.md"
        assertEquals(expected, UrlFetcher.transformToRawUrl(blob))
    }

    @Test
    fun gitlabBlobUrlTransformedToRaw() {
        val blob = "https://gitlab.com/markduenas/myrepo/-/blob/main/docs/README.md"
        val expected = "https://gitlab.com/markduenas/myrepo/-/raw/main/docs/README.md"
        assertEquals(expected, UrlFetcher.transformToRawUrl(blob))
    }

    @Test
    fun rawUrlPassedThrough() {
        val raw = "https://raw.githubusercontent.com/markduenas/myrepo/main/README.md"
        assertEquals(raw, UrlFetcher.transformToRawUrl(raw))
    }

    @Test
    fun plainHttpsUrlPassedThrough() {
        val url = "https://example.com/docs/guide.md"
        assertEquals(url, UrlFetcher.transformToRawUrl(url))
    }

    @Test
    fun githubRepoPageWithoutBlobIsNotTransformed() {
        val url = "https://github.com/markduenas/myrepo"
        assertEquals(url, UrlFetcher.transformToRawUrl(url))
    }

    @Test
    fun githubHttpBlobUrlIsNotTransformed() {
        val url = "http://github.com/u/r/blob/main/README.md"
        assertEquals(url, UrlFetcher.transformToRawUrl(url))
    }

    // --- fetch ---

    @Test
    fun fetchReturnsBodyForPlainTextResponse() = runTest {
        val result = fetcher { text("# Title\n\nBody") }.fetch("https://example.com/a.md")
        assertEquals("# Title\n\nBody", result.getOrThrow())
    }

    @Test
    fun fetchRequestsRawUrlForGithubBlob() = runTest {
        fetcher { text("# ok") }.fetch("https://github.com/u/r/blob/main/README.md").getOrThrow()
        assertEquals(listOf("https://raw.githubusercontent.com/u/r/main/README.md"), requestedUrls)
    }

    @Test
    fun fetchRejectsNonHttpSchemeWithoutMakingRequest() = runTest {
        val result = fetcher { text("unused") }.fetch("ftp://example.com/a.md")
        assertTrue(errorMessage(result).contains("https://"))
        assertTrue(requestedUrls.isEmpty())
    }

    @Test
    fun fetchRejectsBlankUrl() = runTest {
        val result = fetcher { text("unused") }.fetch("")
        assertTrue(result.isFailure)
        assertTrue(requestedUrls.isEmpty())
    }

    @Test
    fun fetchAcceptsPlainHttp() = runTest {
        assertEquals("ok", fetcher { text("ok") }.fetch("http://example.com/a.md").getOrThrow())
    }

    @Test
    fun fetchAcceptsOctetStreamAndMissingContentType() = runTest {
        assertEquals("a", fetcher { text("a", "application/octet-stream") }.fetch("https://x.io/a.md").getOrThrow())
        assertEquals("b", fetcher { text("b", contentType = null) }.fetch("https://x.io/b.md").getOrThrow())
    }

    @Test
    fun fetchRejectsNonTextContentType() = runTest {
        val result = fetcher { text("{}", "application/json") }.fetch("https://x.io/a.json")
        assertTrue(errorMessage(result).contains("application/json"))
    }

    @Test
    fun fetchAcceptsBodyExactlyAtFiveMegabyteLimit() = runTest {
        val limit = 5 * 1024 * 1024 // 5,242,880 bytes; Ktor checks the body matches Content-Length
        val body = "a".repeat(limit)
        val result = fetcher { text(body, contentLength = limit.toLong()) }.fetch("https://x.io/a.md")
        assertEquals(limit, result.getOrThrow().length)
    }

    @Test
    fun fetchRejectsBodyOneByteOverLimit() = runTest {
        val overLimit = 5 * 1024 * 1024 + 1
        val body = "a".repeat(overLimit)
        val result = fetcher { text(body, contentLength = overLimit.toLong()) }.fetch("https://x.io/a.md")
        assertTrue(errorMessage(result).contains("too large"))
    }

    @Test
    fun fetchRejectsHtmlBodyEvenWhenLabelledAsText() = runTest {
        val pages = listOf(
            "<!DOCTYPE html><html><body>hi</body></html>",
            "  \n<html lang=\"en\"><body></body></html>",
            "<meta charset=utf-8><head></head><body></body>"
        )
        pages.forEach { page ->
            val result = fetcher { text(page, "text/plain") }.fetch("https://x.io/a.md")
            assertTrue(errorMessage(result).contains("HTML page"), "not rejected: $page")
        }
    }

    @Test
    fun fetchKeepsMarkdownThatStartsWithInlineHtml() = runTest {
        val markdown = "<div align=\"center\">\n  <img src=\"logo.png\">\n</div>\n\n# Project\n"
        assertEquals(markdown, fetcher { text(markdown) }.fetch("https://x.io/README.md").getOrThrow())
    }

    @Test
    fun fetchFailsForHttpErrorStatus() = runTest {
        // raw.githubusercontent.com answers a bad path with 404 and a text/plain body "404: Not Found".
        val result = fetcher { text("404: Not Found", status = HttpStatusCode.NotFound) }
            .fetch("https://raw.githubusercontent.com/u/r/main/missing.md")
        assertTrue(errorMessage(result).contains("404"))
    }

    @Test
    fun fetchFailsForServerError() = runTest {
        val result = fetcher { text("oops", status = HttpStatusCode.InternalServerError) }.fetch("https://x.io/a.md")
        assertTrue(result.isFailure)
    }

    @Test
    fun fetchWrapsEngineExceptionsInFailure() = runTest {
        val result = fetcher { throw IllegalStateException("network down") }.fetch("https://x.io/a.md")
        assertEquals("network down", errorMessage(result))
    }
}
