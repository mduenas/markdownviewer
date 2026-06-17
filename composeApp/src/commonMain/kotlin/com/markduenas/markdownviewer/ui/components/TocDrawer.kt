package com.markduenas.markdownviewer.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.markduenas.markdownviewer.model.TocEntry

@Composable
fun TocDrawerContent(
    tocEntries: List<TocEntry>,
    onEntryClick: (TocEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .padding(16.dp)
            .statusBarsPadding()
    ) {
        Text(
            text = "Table of Contents",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 16.dp, start = 8.dp)
        )

        if (tocEntries.isEmpty()) {
            Text(
                text = "No headings found in this document.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(tocEntries) { entry ->
                    Text(
                        text = entry.title,
                        style = when (entry.level) {
                            1 -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            2 -> MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                            else -> MaterialTheme.typography.bodyMedium
                        },
                        color = when (entry.level) {
                            1 -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEntryClick(entry) }
                            .padding(
                                start = (entry.level * 12).dp,
                                top = 8.dp,
                                bottom = 8.dp,
                                end = 8.dp
                            )
                    )
                }
            }
        }
    }
}
