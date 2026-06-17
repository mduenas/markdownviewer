# First Release — June Implementation Guide

## Project Overview

This is a Kotlin Multiplatform (KMP) app targeting Android and iOS using Compose Multiplatform. All shared UI and logic lives in `composeApp/src/commonMain/`. Platform-specific code lives in `androidMain/` and `iosMain/`. The app is a markdown viewer with Mermaid diagram support.

**Package:** `com.markduenas.markdownviewer`
**Theme:** Material 3, orange primary color
**Key dependencies:**
- `com.mikepenz:multiplatform-markdown-renderer` — markdown rendering
- `io.ktor:ktor-client-*` — HTTP fetching
- `io.github.vinceglb:filekit-dialogs-compose` — file picker

---

## Item 9 — Fix Recent Files: Re-Open Local Files Without Error

**Priority: Implement this first. It is a bug-level UX failure.**

### Problem
When a user taps a local file in the Recent Files dialog, the app shows the error:
> "Please use 'Open File' to re-open local files due to security restrictions."

This is in `composeApp/src/commonMain/kotlin/com/markduenas/markdownviewer/App.kt` around line 267–278.

### Solution
Cache the file content when a file is first opened and store it alongside the recent item. When the user taps a recent local file, load from cache instead of trying to re-read from disk.

### Step-by-Step Instructions

**Step 1 — Update `RecentItem` model**

File: `composeApp/src/commonMain/kotlin/com/markduenas/markdownviewer/model/RecentItem.kt`

Add an optional `cachedContent: String?` field to the `RecentItem` data class.

```kotlin
data class RecentItem(
    val path: String,
    val displayName: String,
    val type: RecentItemType,
    val lastOpened: Long,
    val cachedContent: String? = null  // ADD THIS
)
```

**Step 2 — Update `RecentItemsStorage` to persist cached content**

File: `composeApp/src/commonMain/kotlin/com/markduenas/markdownviewer/data/RecentItemsStorage.kt`

When serializing/deserializing `RecentItem` to/from the key-value store, include the `cachedContent` field. Keep a size cap: only cache content if it is under 500KB (500 * 1024 characters). If the content is too large, store `null`.

**Step 3 — Update `addToRecent` in `App.kt` to pass file content**

File: `composeApp/src/commonMain/kotlin/com/markduenas/markdownviewer/App.kt`

Change the `addToRecent` helper function to also accept the file content string. Pass the content to `RecentItemsRepository` so it can be stored.

In the file picker callback (around line 127), after reading the file content into `content`, pass it when calling `addToRecent`.

**Step 4 — Fix the recent file tap handler in `App.kt`**

Replace the `RecentItemType.FILE` branch (lines 267–278) with:

```kotlin
RecentItemType.FILE -> {
    val cached = item.cachedContent
    if (cached != null) {
        viewerState = ViewerState(
            source = ContentSource.LocalFile(path = item.path, name = item.displayName),
            content = cached
        )
        recentRepository.addRecentItem(item.copy(lastOpened = currentTimeMillis()))
    } else {
        // Content too large to have been cached — ask user to re-open via picker
        viewerState = ViewerState(
            error = "File is too large to cache. Please use 'Open File' to re-open it."
        )
    }
}
```

---

## Item 1 — Search / Find in Document

### Goal
Let users search text within the currently displayed markdown document. Show a search bar, highlight all matches, and provide Previous / Next buttons to step through them.

### Step-by-Step Instructions

**Step 1 — Add search state to `ViewerState`**

File: `composeApp/src/commonMain/kotlin/com/markduenas/markdownviewer/model/ViewerState.kt`

Add these fields to the `ViewerState` data class:

```kotlin
val searchQuery: String = "",
val isSearchVisible: Boolean = false,
val searchMatchCount: Int = 0,
val searchCurrentIndex: Int = 0
```

**Step 2 — Create a `SearchBar` composable**

Create a new file: `composeApp/src/commonMain/kotlin/com/markduenas/markdownviewer/ui/components/SearchBar.kt`

This composable should show:
- A `TextField` for the search query
- A label like "3 / 12" showing current match / total matches (hidden when query is empty)
- An up-arrow `IconButton` for Previous
- A down-arrow `IconButton` for Next
- An X `IconButton` to close/clear search

```kotlin
@Composable
fun SearchBar(
    query: String,
    matchCount: Int,
    currentIndex: Int,
    onQueryChange: (String) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
)
```

Place it as a `bottomBar` in the `Scaffold` in `App.kt`, only visible when `viewerState.isSearchVisible` is `true`.

**Step 3 — Highlight matches in `MarkdownContent`**

File: `composeApp/src/commonMain/kotlin/com/markduenas/markdownviewer/ui/components/MarkdownContent.kt`

Accept two new parameters: `searchQuery: String` and `highlightIndex: Int`.

After the markdown is rendered, use a post-render approach: pass the search query down to the `Markdown` composable via a custom `AnnotatedString` transformation, or overlay highlights using a `Canvas` drawn on top of the scroll area.

The simpler approach: use `SpannableString`-style annotation — search the raw content string for all occurrences of the query, build an `AnnotatedString` with `SpanStyle(background = Color.Yellow)` applied to each match, and pass it to the markdown renderer's text nodes.

For the current match, use `SpanStyle(background = Color(0xFFFF9800))` (orange) to distinguish it.

**Step 4 — Add search toggle to the menu in `App.kt`**

In the `DropdownMenu` in `App.kt`, add a menu item "Find in Document" that sets `viewerState = viewerState.copy(isSearchVisible = true)`.

Only show this item when `viewerState.hasContent` is true.

**Step 5 — Wire up Previous / Next logic in `App.kt`**

Compute match positions from `viewerState.content` and `viewerState.searchQuery` using `Regex` or `String.indexOf`. Store the list of match start indices. Increment/decrement `searchCurrentIndex` (wrapping around) when the user taps Next/Previous. Pass the updated state to `MarkdownContent` and `SearchBar`.

Scroll the `ScrollState` to bring the current match into view using `scrollState.animateScrollTo(position)`.

---

## Item 3 — Copy Code Block Button

### Goal
Show a small "Copy" icon button in the top-right corner of every code fence block. Tapping it copies the code content to the clipboard.

### Step-by-Step Instructions

**Step 1 — Create a `CopyableCodeBlock` composable**

Create: `composeApp/src/commonMain/kotlin/com/markduenas/markdownviewer/ui/components/CopyableCodeBlock.kt`

Wrap the existing `MarkdownCodeFence` composable in a `Box` with `contentAlignment = Alignment.TopEnd`. Overlay a small `IconButton` using `Icons.Default.ContentCopy`. Tapping it copies `codeContent` to the system clipboard.

Use `LocalClipboardManager.current` (available in Compose) to write to clipboard:

```kotlin
val clipboardManager = LocalClipboardManager.current

IconButton(
    onClick = { clipboardManager.setText(AnnotatedString(codeContent)) },
    modifier = Modifier.size(32.dp)
) {
    Icon(Icons.Default.ContentCopy, contentDescription = "Copy code")
}
```

Show a brief visual confirmation: change the icon to a checkmark (`Icons.Default.Check`) for 2 seconds after copying, then revert. Use a `var copied by remember { mutableStateOf(false) }` and a `LaunchedEffect(copied)` with `delay(2000)`.

**Step 2 — Use `CopyableCodeBlock` in `MarkdownContent.kt`**

File: `composeApp/src/commonMain/kotlin/com/markduenas/markdownviewer/ui/components/MarkdownContent.kt`

In the `codeFence` lambda (around line 48), in the `else` branch where `MarkdownCodeFence` is called, replace it with `CopyableCodeBlock`, passing the raw code string extracted from the fence node.

You already have `extractCodeContent(codeFenceData.node, codeFenceData.content)` available — use the same call for the copy button's content, not just for Mermaid.

---

## Item 5 — Pull-to-Refresh for URL Content

### Goal
When the user is viewing a URL-sourced document, they can swipe down from the top to reload it from the network.

### Step-by-Step Instructions

**Step 1 — Add the pull-to-refresh dependency**

File: `composeApp/build.gradle.kts`

Add to `commonMain.dependencies`:

```kotlin
implementation("androidx.compose.material:material:1.7.x")  // for PullRefreshIndicator
```

Or use the Material 3 experimental pull-to-refresh:

```kotlin
implementation("androidx.compose.material3:material3:1.3.x")
```

Material 3 has `PullToRefreshBox` available as of 1.3.0. Use that.

**Step 2 — Wrap `MarkdownContent` in `PullToRefreshBox` in `App.kt`**

In the `viewerState.hasContent` branch of the `when` block (around line 227 in `App.kt`), conditionally wrap with `PullToRefreshBox`:

```kotlin
val isUrl = viewerState.source is ContentSource.RemoteUrl

if (isUrl) {
    PullToRefreshBox(
        isRefreshing = viewerState.isLoading,
        onRefresh = {
            val url = (viewerState.source as ContentSource.RemoteUrl).url
            loadUrl(url)
        }
    ) {
        MarkdownContent(content = viewerState.content, modifier = Modifier.fillMaxSize())
    }
} else {
    MarkdownContent(content = viewerState.content, modifier = Modifier.fillMaxSize())
}
```

No changes needed to `MarkdownContent` itself.

---

## Item 6 — Reading Progress Indicator

### Goal
Show a thin horizontal progress bar at the very top of the content area that fills from left to right as the user scrolls down through the document.

### Step-by-Step Instructions

**Step 1 — Compute scroll progress**

In `MarkdownContent.kt`, the `scrollState` already exists (line 27). Derive progress as:

```kotlin
val progress = if (scrollState.maxValue > 0) {
    scrollState.value.toFloat() / scrollState.maxValue.toFloat()
} else {
    0f
}
```

**Step 2 — Draw the progress bar**

At the top of the outer `Box` in `MarkdownContent.kt`, add a `LinearProgressIndicator` pinned to the top:

```kotlin
Box(modifier = modifier.fillMaxSize()) {
    // existing scrollable content
    Box(modifier = Modifier.fillMaxSize().verticalScroll(scrollState)) { ... }

    // progress bar pinned to top
    LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier
            .fillMaxWidth()
            .height(2.dp)
            .align(Alignment.TopCenter),
        color = MaterialTheme.colorScheme.primary,
        trackColor = Color.Transparent
    )
}
```

Use `height(2.dp)` for a subtle look. The bar disappears naturally when progress is 0 (top of document).

---

## Item 7 — Font Size Control

### Goal
Add a font size setting (Small / Medium / Large / Extra Large) to the menu that adjusts the base text size used when rendering markdown.

### Step-by-Step Instructions

**Step 1 — Add font scale to `ViewerState`**

File: `composeApp/src/commonMain/kotlin/com/markduenas/markdownviewer/model/ViewerState.kt`

Add:

```kotlin
val fontScale: Float = 1.0f  // 0.8f = Small, 1.0f = Medium, 1.2f = Large, 1.4f = XL
```

**Step 2 — Persist font scale preference**

In `App.kt`, read and write `fontScale` from the `KeyValueStorage` (already wired up for recents). Use the key `"pref_font_scale"`. Load it on first launch via a `LaunchedEffect(Unit)` and save it whenever it changes.

**Step 3 — Add font size submenu to the `DropdownMenu` in `App.kt`**

Add a menu item "Text Size" that opens a secondary dropdown or a simple dialog with four options: Small, Medium, Large, Extra Large. Each sets `viewerState = viewerState.copy(fontScale = selectedScale)` and saves the preference.

**Step 4 — Apply `fontScale` in `MarkdownContent`**

File: `composeApp/src/commonMain/kotlin/com/markduenas/markdownviewer/ui/components/MarkdownContent.kt`

Add a `fontScale: Float = 1.0f` parameter.

Wrap the `Markdown` composable in a `CompositionLocalProvider` that overrides the local text style:

```kotlin
CompositionLocalProvider(LocalDensity provides Density(density = LocalDensity.current.density, fontScale = fontScale)) {
    Markdown(...)
}
```

Pass `fontScale` from `App.kt` down to `MarkdownContent`.

---

## Item 8 — Pinch-to-Zoom on Content

### Goal
Let the user pinch to zoom in and out on the entire markdown content, not just Mermaid diagrams.

### Step-by-Step Instructions

**Step 1 — Add zoom state to `MarkdownContent`**

File: `composeApp/src/commonMain/kotlin/com/markduenas/markdownviewer/ui/components/MarkdownContent.kt`

Add local zoom state:

```kotlin
var zoom by remember { mutableStateOf(1f) }
val minZoom = 0.7f
val maxZoom = 3.0f
```

**Step 2 — Apply `transformable` modifier**

Compose provides `rememberTransformableState` and the `.transformable()` modifier for handling pinch gestures.

```kotlin
val transformState = rememberTransformableState { zoomChange, _, _ ->
    zoom = (zoom * zoomChange).coerceIn(minZoom, maxZoom)
}
```

Apply `.transformable(state = transformState)` to the outer `Box`.

**Step 3 — Apply zoom via `graphicsLayer`**

Wrap the inner content `Box` (the one with `widthIn(max = 800.dp)`) with `.graphicsLayer(scaleX = zoom, scaleY = zoom)`.

Note: `graphicsLayer` scales in place. For a better feel, also apply a layout scale using `Modifier.scale(zoom)` which affects layout dimensions. Test both and keep whichever feels more natural.

**Step 4 — Add double-tap to reset zoom**

Apply `.pointerInput(Unit)` with `detectTapGestures(onDoubleTap = { zoom = 1f })` on the same outer `Box` to reset zoom on double-tap.

---

## Item 2 — Table of Contents (TOC) Drawer

### Goal
Parse all headings from the markdown content and display them in a navigation drawer. Tapping a heading scrolls the document to that section.

### Step-by-Step Instructions

**Step 1 — Parse headings from markdown content**

Create: `composeApp/src/commonMain/kotlin/com/markduenas/markdownviewer/model/TocEntry.kt`

```kotlin
data class TocEntry(
    val title: String,
    val level: Int,        // 1–6 matching H1–H6
    val characterOffset: Int  // position in the raw content string
)
```

Create a utility function `fun parseToc(content: String): List<TocEntry>` that scans the raw markdown string line-by-line and extracts lines starting with `#`. Use a simple regex:

```kotlin
val headingRegex = Regex("^(#{1,6})\\s+(.+)$", RegexOption.MULTILINE)
```

For each match, record the heading level (number of `#` chars), the heading text, and the character offset in the string.

**Step 2 — Add TOC drawer state to `App.kt`**

Add `var showTocDrawer by remember { mutableStateOf(false) }`.

In the `DropdownMenu`, add a "Contents" menu item (only visible when `viewerState.hasContent` is true) that sets `showTocDrawer = true`.

**Step 3 — Create a `TocDrawer` composable**

Create: `composeApp/src/commonMain/kotlin/com/markduenas/markdownviewer/ui/components/TocDrawer.kt`

Use a `ModalDrawerSheet` or a `ModalNavigationDrawer` from Material 3. Show a `LazyColumn` of the TOC entries. Each entry is a `Text` composable with left padding proportional to `entry.level * 12.dp` to show hierarchy. Clicking an entry calls `onEntryClick(entry)` and dismisses the drawer.

**Step 4 — Scroll to heading on tap**

In `App.kt`, implement `onEntryClick`:

The challenge here is mapping a character offset in the raw markdown string to a pixel scroll position. The approach:
- Estimate the scroll position by calculating `(entry.characterOffset.toFloat() / content.length.toFloat()) * scrollState.maxValue`
- This is an approximation but works well enough for navigation

```kotlin
coroutineScope.launch {
    val estimatedPosition = ((entry.characterOffset.toFloat() / viewerState.content.length) * scrollState.maxValue).toInt()
    scrollState.animateScrollTo(estimatedPosition)
}
showTocDrawer = false
```

Pass `scrollState` from `MarkdownContent` up to `App.kt` or hoist it to `App.kt` and pass it down.

---

## Item 4 — Share / Export

### Goal
Add a "Share" option to the menu that opens the system share sheet, allowing the user to share the current document's plain text content with other apps.

### Step-by-Step Instructions

**Step 1 — Create a platform-specific `ShareHelper`**

Create the expect declaration:

File: `composeApp/src/commonMain/kotlin/com/markduenas/markdownviewer/data/ShareHelper.kt`

```kotlin
expect object ShareHelper {
    fun shareText(text: String, title: String)
}
```

**Step 2 — Implement for Android**

File: `composeApp/src/androidMain/kotlin/com/markduenas/markdownviewer/data/ShareHelper.android.kt`

```kotlin
actual object ShareHelper {
    actual fun shareText(text: String, title: String) {
        val context = // get application context (store it in a companion object in MainActivity)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_TITLE, title)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }
}
```

Store the application context in `MainActivity` on `onCreate` in a companion object:
```kotlin
companion object {
    lateinit var appContext: Context
}
```

**Step 3 — Implement for iOS**

File: `composeApp/src/iosMain/kotlin/com/markduenas/markdownviewer/data/ShareHelper.ios.kt`

```kotlin
actual object ShareHelper {
    actual fun shareText(text: String, title: String) {
        val activityItems = listOf(text)
        val activityVC = UIActivityViewController(activityItems = activityItems, applicationActivities = null)
        UIApplication.sharedApplication.keyWindow?.rootViewController?.presentViewController(
            activityVC, animated = true, completion = null
        )
    }
}
```

**Step 4 — Add "Share" to the menu in `App.kt`**

In the `DropdownMenu`, add a "Share" item only visible when `viewerState.hasContent`:

```kotlin
DropdownMenuItem(
    text = { Text("Share") },
    onClick = {
        showMenu = false
        val title = viewerState.title
        ShareHelper.shareText(viewerState.content, title)
        Analytics.logEvent("share", mapOf("source" to (viewerState.source?.toString() ?: "unknown")))
    }
)
```

---

## Item 10 — Landscape / Split Support on iPad

### Goal
When the app runs on iPad in landscape or split-screen, use a two-column layout: TOC on the left, document content on the right.

### Step-by-Step Instructions

**Step 1 — Detect screen width**

In `App.kt`, use `LocalWindowInfo` or `BoxWithConstraints` to get the current screen width:

```kotlin
BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
    val isWideScreen = maxWidth >= 600.dp
    // use isWideScreen to choose layout
}
```

**Step 2 — Build a wide-screen layout**

When `isWideScreen` is true and `viewerState.hasContent` is true, show a `Row`:

```kotlin
Row(modifier = Modifier.fillMaxSize()) {
    // TOC panel on the left
    if (tocEntries.isNotEmpty()) {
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
                        .padding(start = (entry.level * 8).dp, vertical = 4.dp)
                        .clickable { /* scroll to entry */ },
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        Divider(modifier = Modifier.fillMaxHeight().width(1.dp))
    }

    // Main content
    MarkdownContent(
        content = viewerState.content,
        modifier = Modifier.weight(1f).fillMaxHeight()
    )
}
```

**Step 3 — Parse TOC entries in `App.kt`**

Use the `parseToc` function from Item 2. Compute `tocEntries` whenever `viewerState.content` changes:

```kotlin
val tocEntries = remember(viewerState.content) {
    if (viewerState.hasContent) parseToc(viewerState.content) else emptyList()
}
```

When `isWideScreen` is false, fall back to the existing single-column layout with the drawer from Item 2.

---

## Testing Checklist

After implementing all items, verify the following on both Android and iOS:

- [ ] Open a local `.md` file, close the app, reopen — file appears in Recent and opens correctly
- [ ] Search finds all matches, highlights them, and previous/next navigation works
- [ ] Copy button on a code block copies content to clipboard and shows checkmark confirmation
- [ ] Swipe down on a URL-sourced document triggers a network reload
- [ ] Progress bar fills as you scroll and reaches 100% at the bottom
- [ ] Changing font size in the menu immediately updates the rendered text size and persists after restart
- [ ] Pinch zoom scales the content; double-tap resets to 100%
- [ ] TOC drawer shows all headings with correct hierarchy; tapping scrolls to the section
- [ ] Share menu item opens the system share sheet with the document text
- [ ] On a wide screen (iPad landscape / tablet), the TOC panel appears on the left automatically
