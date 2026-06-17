# Next Two Releases — Enhancement Backlog

## Must-Have (Release 1)

1. **Search / Find in Document** — Floating search bar with highlight, prev/next navigation. Mobile: bottom sheet or toolbar. Keyboard shortcut on desktop.
2. **Table of Contents (TOC) Drawer** — Parse headings, show slide-in navigation drawer. Tap heading to jump to section.
3. **Copy Code Block Button** — Tap-to-copy icon in the corner of every code fence block.
4. **Share / Export** — System share sheet for rendered text, "Copy as plain text," long-press link to copy URL.
5. **Pull-to-Refresh for URLs** — Swipe down to reload URL-sourced markdown content.
6. **Reading Progress Indicator** — Thin progress bar at top of screen showing scroll position through document.
7. **Font Size Control** — In-app +/- or slider in the menu to override system font size.
8. **Pinch-to-Zoom on Content** — Pinch gesture to zoom the entire document (not just Mermaid diagrams).
9. **Recent Files — Actually Re-Open Local Files** — Cache file content in recent items so local files can be re-opened without the file picker. Currently shows an error.
10. **Landscape / Split Support on iPad** — Wide-format optimized layout for iPad landscape and split-screen modes.

## High-Impact UX (Release 2)

11. **Home Screen Widget (iOS) / Pinned Shortcuts (Android)** — Open last-viewed file from the home screen.
12. **iCloud / Files App Integration (iOS)** — Appear in the Files browser, not just "Open In."
13. **Spotlight Search Integration (iOS)** — Index opened files so they appear in Spotlight search.
14. **"Open in..." from other apps (Android)** — Ensure share target works for text/plain from Notes, Obsidian exports, Notion, etc.
15. **Syntax Highlighting in Code Blocks** — Language-aware highlighting using dev.snipme:highlights (already a planned dependency).
16. **Inline Link Preview / Long-Press** — Long-press a link to preview or open in an in-app browser instead of leaving the app.
17. **Night Mode / Reader Theme** — Sepia and pure-dark reader modes, adjustable independent of system dark mode.
18. **Scroll Position Memory** — Remember and restore scroll position per file across app restarts.
19. **Mermaid Theme Toggle** — Let users switch diagram theme: default / dark / forest / neutral.
20. **Better Empty State** — Show recent files immediately on the empty state screen (no extra tap) with a quick-paste URL field.

## Stretch / v3

- **GitHub / GitLab repo browser** — Browse a repo's markdown files by entering a repo URL.
- **Bookmark / Favorites** — Star files and URLs for quick access separate from recents.
- **Offline cache management UI** — View, refresh, and delete cached URL content.
- **Print support** — iOS via UIPrintInteractionController; Android via PrintManager.
- **Obsidian vault compatibility** — Open a folder and navigate between linked `.md` files via wikilinks (`[[page]]`).
