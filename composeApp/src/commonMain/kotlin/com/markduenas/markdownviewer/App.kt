package com.markduenas.markdownviewer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.markduenas.markdownviewer.data.RecentItemsRepository
import com.markduenas.markdownviewer.data.UrlFetcher
import com.markduenas.markdownviewer.data.rememberKeyValueStorage
import com.markduenas.markdownviewer.model.ContentSource
import com.markduenas.markdownviewer.model.MarkdownChunk
import com.markduenas.markdownviewer.model.isWithinSizeLimit
import com.markduenas.markdownviewer.model.splitIntoChunks
import com.markduenas.markdownviewer.model.RecentItem
import com.markduenas.markdownviewer.model.RecentItemType
import com.markduenas.markdownviewer.model.ViewerState
import com.markduenas.markdownviewer.model.currentTimeMillis
import com.markduenas.markdownviewer.model.parseToc
import com.markduenas.markdownviewer.model.TocEntry
import com.markduenas.markdownviewer.ui.components.EmptyState
import com.markduenas.markdownviewer.ui.components.ErrorDisplay
import com.markduenas.markdownviewer.ui.components.LoadingIndicator
import com.markduenas.markdownviewer.ui.components.scrollToOffset
import com.markduenas.markdownviewer.ui.components.MarkdownContent
import com.markduenas.markdownviewer.ui.components.SearchBar
import com.markduenas.markdownviewer.ui.components.TocDrawerContent
import com.markduenas.markdownviewer.ui.dialogs.AboutDialog
import com.markduenas.markdownviewer.ui.dialogs.RecentFilesDialog
import com.markduenas.markdownviewer.ui.dialogs.UrlInputDialog
import com.markduenas.markdownviewer.ui.theme.MarkdownViewerTheme
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitMode
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.path
import io.github.vinceglb.filekit.readString
import com.markduenas.markdownviewer.analytics.Analytics
import com.markduenas.markdownviewer.data.ShareHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.ui.tooling.preview.Preview

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Preview
fun App() {
    MarkdownViewerTheme {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 600.dp

            var viewerState by remember { mutableStateOf(ViewerState()) }
            var showMenu by remember { mutableStateOf(false) }
            var showUrlDialog by remember { mutableStateOf(false) }
            var showRecentDialog by remember { mutableStateOf(false) }
            var showAboutDialog by remember { mutableStateOf(false) }
            var showFontSizeDialog by remember { mutableStateOf(false) }
            var recentItems by remember { mutableStateOf<List<RecentItem>>(emptyList()) }

            val coroutineScope = rememberCoroutineScope()
            val urlFetcher = remember { UrlFetcher() }
            val listState = rememberLazyListState()

            // Recent items storage
            val storage = rememberKeyValueStorage()
            val recentRepository = remember(storage) { RecentItemsRepository(storage) }

            // Helper function to add item to recent and update state
            fun addToRecent(source: ContentSource, content: String? = null) {
                val item = RecentItem.fromSource(source, content)
                recentRepository.addRecentItem(item)
            }

            // Helper function to load URL
            fun loadUrl(url: String) {
                val savedScale = viewerState.fontScale
                viewerState = ViewerState(
                    source = ContentSource.RemoteUrl(url),
                    isLoading = true,
                    fontScale = savedScale
                )
                coroutineScope.launch {
                    urlFetcher.fetch(url)
                        .onSuccess { content ->
                            val source = ContentSource.RemoteUrl(url)
                            viewerState = ViewerState(
                                source = source,
                                content = content,
                                isLoading = false,
                                fontScale = savedScale
                            )
                            addToRecent(source, content)
                            Analytics.logUrlOpened(url)
                        }
                        .onFailure { error ->
                            viewerState = ViewerState(
                                source = ContentSource.RemoteUrl(url),
                                isLoading = false,
                                error = error.message ?: "Failed to load URL",
                                fontScale = savedScale
                            )
                            Analytics.logError("url_load_failed", error.message ?: "Unknown error")
                        }
                }
            }

            // Shared handler: process incoming content whether cold or warm start
            fun handleIncomingContent(initial: InitialContent) {
                val trimmed = initial.content.trim()
                if (trimmed.startsWith("https://") || trimmed.startsWith("http://")) {
                    loadUrl(trimmed)
                } else {
                    viewerState = ViewerState(
                        source = ContentSource.LocalFile(
                            path = initial.fileName,
                            name = initial.fileName
                        ),
                        content = initial.content,
                        fontScale = viewerState.fontScale
                    )
                    Analytics.logFileOpened(initial.fileName, "intent")
                }
            }

            // Load fontScale preference on start, and check initial content (cold start)
            LaunchedEffect(Unit) {
                val savedScale = storage.getString("pref_font_scale", "1.0").toFloatOrNull() ?: 1.0f
                viewerState = viewerState.copy(fontScale = savedScale)
                getInitialContent()?.let { initial ->
                    clearInitialContent()
                    handleIncomingContent(initial)
                }
            }

            // Warm start: listen for content delivered while the app is already running
            DisposableEffect(Unit) {
                ContentBridge.setListener { initial ->
                    handleIncomingContent(initial)
                }
                onDispose {
                    ContentBridge.setListener(null)
                }
            }

            // Reset scroll position when content changes
            LaunchedEffect(viewerState.content) {
                listState.scrollToItem(0)
            }

            // File picker launcher
            val filePickerLauncher = rememberFilePickerLauncher(
                type = FileKitType.File(extensions = listOf("md", "markdown")),
                mode = FileKitMode.Single
            ) { file: PlatformFile? ->
                file?.let {
                    coroutineScope.launch {
                        val savedScale = viewerState.fontScale
                        val source = ContentSource.LocalFile(
                            path = it.path,
                            name = it.name
                        )
                        val content = try {
                            it.readString()
                        } catch (e: Exception) {
                            null
                        }
                        if (content == null || !isWithinSizeLimit(content)) {
                            viewerState = ViewerState(
                                source = source,
                                error = if (content == null) "Could not read this file." else "This file is larger than 10 MB and can't be opened.",
                                fontScale = savedScale
                            )
                            Analytics.logError("file_open_failed", it.name)
                        } else {
                            viewerState = ViewerState(
                                source = source,
                                content = content,
                                fontScale = savedScale
                            )
                            addToRecent(source, content)
                            Analytics.logFileOpened(it.name, "file_picker")
                        }
                    }
                }
            }

            // Document chunks for lazy rendering, split off the main thread
            val chunks by produceState(emptyList<MarkdownChunk>(), viewerState.content) {
                value = emptyList()
                value = withContext(Dispatchers.Default) { splitIntoChunks(viewerState.content) }
            }

            fun jumpToOffset(offset: Int) {
                coroutineScope.launch { listState.scrollToOffset(chunks, offset) }
            }

            // TOC entries list
            val tocEntries = remember(viewerState.content) {
                if (viewerState.hasContent) parseToc(viewerState.content) else emptyList()
            }

            // Search matches list
            val matches = remember(viewerState.content, viewerState.searchQuery) {
                if (viewerState.searchQuery.isNotEmpty()) {
                    val query = viewerState.searchQuery
                    val matchesList = mutableListOf<Int>()
                    var index = viewerState.content.indexOf(query, ignoreCase = true)
                    while (index != -1) {
                        matchesList.add(index)
                        index = viewerState.content.indexOf(query, index + query.length, ignoreCase = true)
                    }
                    matchesList
                } else {
                    emptyList()
                }
            }

            // Reactive count/index synchronization
            LaunchedEffect(matches) {
                viewerState = viewerState.copy(
                    searchMatchCount = matches.size,
                    searchCurrentIndex = if (matches.isNotEmpty()) {
                        viewerState.searchCurrentIndex.coerceIn(0, matches.size - 1)
                    } else {
                        0
                    }
                )
            }

            // Scroll to highlighted match
            LaunchedEffect(viewerState.searchCurrentIndex, chunks) {
                if (matches.isNotEmpty() && viewerState.searchCurrentIndex in matches.indices) {
                    listState.scrollToOffset(chunks, matches[viewerState.searchCurrentIndex])
                }
            }

            val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = drawerState.isOpen,
                drawerContent = {
                    ModalDrawerSheet {
                        TocDrawerContent(
                            tocEntries = tocEntries,
                            onEntryClick = { entry ->
                                coroutineScope.launch { drawerState.close() }
                                jumpToOffset(entry.characterOffset)
                            }
                        )
                    }
                }
            ) {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text(viewerState.title) },
                            colors = TopAppBarDefaults.topAppBarColors(),
                            actions = {
                                IconButton(onClick = { showMenu = true }) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "Menu"
                                    )
                                }
                                DropdownMenu(
                                    expanded = showMenu,
                                    onDismissRequest = { showMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Open File") },
                                        onClick = {
                                            showMenu = false
                                            filePickerLauncher.launch()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Open URL") },
                                        onClick = {
                                            showMenu = false
                                            showUrlDialog = true
                                        }
                                    )
                                    if (viewerState.hasContent) {
                                        DropdownMenuItem(
                                            text = { Text("Find in Document") },
                                            onClick = {
                                                showMenu = false
                                                viewerState = viewerState.copy(isSearchVisible = true)
                                            }
                                        )
                                        // Only show Contents menu item if we are on a narrow screen
                                        if (!isWideScreen) {
                                            DropdownMenuItem(
                                                text = { Text("Contents") },
                                                onClick = {
                                                    showMenu = false
                                                    coroutineScope.launch {
                                                        drawerState.open()
                                                    }
                                                }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text("Share") },
                                            onClick = {
                                                showMenu = false
                                                val title = viewerState.title
                                                ShareHelper.shareText(viewerState.content, title)
                                                Analytics.logEvent("share", mapOf("source" to (viewerState.source?.toString() ?: "unknown")))
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Text Size") },
                                            onClick = {
                                                showMenu = false
                                                showFontSizeDialog = true
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Close") },
                                            onClick = {
                                                showMenu = false
                                                viewerState = ViewerState(fontScale = viewerState.fontScale)
                                                Analytics.logFileClosed()
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Recent") },
                                        onClick = {
                                            showMenu = false
                                            recentItems = recentRepository.getRecentItems()
                                            showRecentDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("About") },
                                        onClick = {
                                            showMenu = false
                                            showAboutDialog = true
                                            Analytics.logAboutShown()
                                        }
                                    )
                                }
                            }
                        )
                    },
                    bottomBar = {
                        if (viewerState.isSearchVisible) {
                            SearchBar(
                                query = viewerState.searchQuery,
                                matchCount = viewerState.searchMatchCount,
                                currentIndex = viewerState.searchCurrentIndex,
                                onQueryChange = { newQuery ->
                                    viewerState = viewerState.copy(searchQuery = newQuery)
                                },
                                onPrevious = {
                                    if (viewerState.searchMatchCount > 0) {
                                        val prevIndex = (viewerState.searchCurrentIndex - 1 + viewerState.searchMatchCount) % viewerState.searchMatchCount
                                        viewerState = viewerState.copy(searchCurrentIndex = prevIndex)
                                    }
                                },
                                onNext = {
                                    if (viewerState.searchMatchCount > 0) {
                                        val nextIndex = (viewerState.searchCurrentIndex + 1) % viewerState.searchMatchCount
                                        viewerState = viewerState.copy(searchCurrentIndex = nextIndex)
                                    }
                                },
                                onClose = {
                                    viewerState = viewerState.copy(
                                        searchQuery = "",
                                        isSearchVisible = false,
                                        searchMatchCount = 0,
                                        searchCurrentIndex = 0
                                    )
                                }
                            )
                        }
                    }
                ) { paddingValues ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues)
                    ) {
                        when {
                            viewerState.isLoading -> {
                                LoadingIndicator()
                            }
                            viewerState.error != null -> {
                                ErrorDisplay(
                                    error = viewerState.error!!,
                                    onRetry = {
                                        val source = viewerState.source
                                        if (source is ContentSource.RemoteUrl) {
                                            loadUrl(source.url)
                                        }
                                    },
                                    onDismiss = {
                                        viewerState = ViewerState(fontScale = viewerState.fontScale)
                                    }
                                )
                            }
                            viewerState.hasContent && chunks.isEmpty() -> {
                                LoadingIndicator()
                            }
                            viewerState.hasContent -> {
                                val isUrl = viewerState.source is ContentSource.RemoteUrl

                                @Composable
                                fun MainContentArea(modifier: Modifier = Modifier) {
                                    if (isUrl) {
                                        PullToRefreshBox(
                                            isRefreshing = viewerState.isLoading,
                                            onRefresh = {
                                                val url = (viewerState.source as ContentSource.RemoteUrl).url
                                                loadUrl(url)
                                            },
                                            modifier = modifier
                                        ) {
                                            MarkdownContent(
                                                chunks = chunks,
                                                listState = listState,
                                                searchQuery = viewerState.searchQuery,
                                                highlightIndex = viewerState.searchCurrentIndex,
                                                matches = matches,
                                                fontScale = viewerState.fontScale,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    } else {
                                        MarkdownContent(
                                            chunks = chunks,
                                            listState = listState,
                                            searchQuery = viewerState.searchQuery,
                                            highlightIndex = viewerState.searchCurrentIndex,
                                            matches = matches,
                                            fontScale = viewerState.fontScale,
                                            modifier = modifier.fillMaxSize()
                                        )
                                    }
                                }

                                if (isWideScreen && tocEntries.isNotEmpty()) {
                                    Row(modifier = Modifier.fillMaxSize()) {
                                        LazyColumn(
                                            modifier = Modifier
                                                .width(240.dp)
                                                .fillMaxHeight()
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                                .padding(8.dp)
                                        ) {
                                            items(tocEntries) { entry ->
                                                Text(
                                                    text = entry.title,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            jumpToOffset(entry.characterOffset)
                                                        }
                                                        .padding(start = (entry.level * 8).dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        }
                                        VerticalDivider(modifier = Modifier.fillMaxHeight().width(1.dp))
                                        MainContentArea(modifier = Modifier.weight(1f))
                                    }
                                } else {
                                    MainContentArea(modifier = Modifier.fillMaxSize())
                                }
                            }
                            else -> {
                                EmptyState(
                                    onOpenFile = { filePickerLauncher.launch() },
                                    onOpenUrl = { showUrlDialog = true }
                                )
                            }
                        }
                    }
                }
            }

            // URL input dialog
            if (showUrlDialog) {
                UrlInputDialog(
                    onDismiss = { showUrlDialog = false },
                    onUrlSubmit = { url ->
                        showUrlDialog = false
                        loadUrl(url)
                    }
                )
            }

            // Recent files dialog
            if (showRecentDialog) {
                RecentFilesDialog(
                    recentItems = recentItems,
                    onItemClick = { item ->
                        showRecentDialog = false
                        Analytics.logRecentFileOpened(item.displayName)
                        when (item.type) {
                            RecentItemType.URL -> {
                                loadUrl(item.path)
                            }
                            RecentItemType.FILE -> {
                                val cached = item.cachedContent
                                if (cached != null) {
                                    val savedScale = viewerState.fontScale
                                    viewerState = ViewerState(
                                        source = ContentSource.LocalFile(path = item.path, name = item.displayName),
                                        content = cached,
                                        fontScale = savedScale
                                    )
                                    recentRepository.addRecentItem(item.copy(lastOpened = currentTimeMillis()))
                                } else {
                                    // Content too large to have been cached — ask user to re-open via picker
                                    val savedScale = viewerState.fontScale
                                    viewerState = ViewerState(
                                        error = "File is too large to cache. Please use 'Open File' to re-open it.",
                                        fontScale = savedScale
                                    )
                                }
                            }
                        }
                    },
                    onItemRemove = { item ->
                        recentRepository.removeRecentItem(item.path)
                        recentItems = recentRepository.getRecentItems()
                    },
                    onClearAll = {
                        recentRepository.clearRecentItems()
                        recentItems = emptyList()
                    },
                    onDismiss = { showRecentDialog = false }
                )
            }

            // About dialog
            if (showAboutDialog) {
                AboutDialog(
                    onDismiss = { showAboutDialog = false }
                )
            }

            // Font size settings dialog
            if (showFontSizeDialog) {
                AlertDialog(
                    onDismissRequest = { showFontSizeDialog = false },
                    title = { Text("Text Size") },
                    text = {
                        Column {
                            val sizes = listOf(
                                "Small" to 0.8f,
                                "Medium" to 1.0f,
                                "Large" to 1.2f,
                                "Extra Large" to 1.4f
                            )
                            sizes.forEach { (label, scale) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewerState = viewerState.copy(fontScale = scale)
                                            storage.putString("pref_font_scale", scale.toString())
                                            showFontSizeDialog = false
                                        }
                                        .padding(vertical = 12.dp, horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = viewerState.fontScale == scale,
                                        onClick = {
                                            viewerState = viewerState.copy(fontScale = scale)
                                            storage.putString("pref_font_scale", scale.toString())
                                            showFontSizeDialog = false
                                        }
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(text = label, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }
                    },
                    confirmButton = {},
                    dismissButton = {
                        TextButton(onClick = { showFontSizeDialog = false }) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }
    }
}
