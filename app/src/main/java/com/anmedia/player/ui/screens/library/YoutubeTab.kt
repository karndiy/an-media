package com.anmedia.player.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.anmedia.player.data.local.entity.MediaItemEntity
import com.anmedia.player.domain.youtube.YoutubeSearchResult
import com.anmedia.player.domain.youtube.YoutubeUrlUtils
import com.anmedia.player.ui.components.AppSearchField
import com.anmedia.player.ui.components.formatTime
import com.anmedia.player.ui.theme.LocalExtendedColors

/**
 * Library > YouTube. One box does both jobs: type to search YouTube, or paste a link to add it.
 * Below it: search results (when there are any), then the user's saved YouTube videos.
 * Every row is tap-to-play, with its secondary actions tucked into a single ⋮ menu.
 */
@Composable
internal fun YoutubeTab(
    viewModel: LibraryViewModel,
    onAddUrl: (prefilledUrl: String) -> Unit,
    onAddToPlaylist: (MediaItemEntity) -> Unit,
    onDeleteItem: (MediaItemEntity) -> Unit,
    onSearchResultAddToPlaylist: (YoutubeSearchResult) -> Unit,
    onDownload: (url: String, title: String) -> Unit
) {
    val extended = LocalExtendedColors.current
    val items by viewModel.youtubeQueue.collectAsStateWithLifecycle()
    val query by viewModel.youtubeSearchQuery.collectAsStateWithLifecycle()
    val searchState by viewModel.youtubeSearchState.collectAsStateWithLifecycle()
    val resolvingUrl by viewModel.resolvingSearchUrl.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current

    fun submit() {
        val text = query.trim()
        if (text.isEmpty()) return
        focusManager.clearFocus()
        if (YoutubeUrlUtils.isYoutubeUrl(text)) {
            onAddUrl(text)
            viewModel.clearYoutubeSearch()
        } else {
            viewModel.searchYoutube()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            AppSearchField(
                value = query,
                onValueChange = { if (it.isEmpty()) viewModel.clearYoutubeSearch() else viewModel.setYoutubeSearchQuery(it) },
                placeholder = "Search YouTube or paste a link",
                onSearch = ::submit,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = {
                        val pasted = clipboard.getText()?.text?.trim().orEmpty()
                        onAddUrl(if (YoutubeUrlUtils.isYoutubeUrl(pasted)) pasted else "")
                    },
                    label = { Text("Paste link") },
                    leadingIcon = { Icon(Icons.Filled.ContentPaste, null, Modifier.size(AssistChipDefaults.IconSize)) }
                )
                AssistChip(
                    onClick = { onAddUrl("") },
                    label = { Text("Add URL") },
                    leadingIcon = { Icon(Icons.Filled.Link, null, Modifier.size(AssistChipDefaults.IconSize)) }
                )
            }
        }

        when (val state = searchState) {
            YoutubeSearchUiState.Loading -> item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("  Searching…", color = extended.textSecondary)
                }
            }
            is YoutubeSearchUiState.Error -> item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(state.message, color = extended.danger, modifier = Modifier.weight(1f))
                    TextButton(onClick = ::submit) { Text("Retry") }
                }
            }
            is YoutubeSearchUiState.Success -> {
                item {
                    SectionHeader(
                        title = if (state.results.isEmpty()) "No results found" else "Results · ${state.results.size}",
                        action = "Clear",
                        onAction = viewModel::clearYoutubeSearch
                    )
                }
                items(state.results, key = { "r:" + it.url }) { result ->
                    VideoRow(
                        title = result.title,
                        subtitle = result.channelName,
                        thumbnailUrl = result.thumbnailUrl,
                        durationMs = result.durationSeconds * 1000,
                        isBusy = resolvingUrl == result.url,
                        onClick = { viewModel.playYoutubeSearchResult(result) },
                        actions = listOf(
                            RowAction("Add to playlist", Icons.AutoMirrored.Filled.PlaylistAdd) { onSearchResultAddToPlaylist(result) },
                            RowAction("Download", Icons.Filled.Download) { onDownload(result.url, result.title) }
                        )
                    )
                }
            }
            YoutubeSearchUiState.Idle -> Unit
        }

        item { SectionHeader(title = if (items.isEmpty()) "My videos" else "My videos · ${items.size}") }

        if (items.isEmpty()) {
            item { EmptyState() }
        } else {
            items(items, key = { it.id }) { entity ->
                VideoRow(
                    title = entity.title,
                    subtitle = entity.channelName ?: entity.artist,
                    thumbnailUrl = entity.thumbnailUrl,
                    durationMs = entity.durationMs,
                    isBusy = false,
                    onClick = { viewModel.playYoutubeQueueFrom(entity) },
                    actions = listOf(
                        RowAction("Add to playlist", Icons.AutoMirrored.Filled.PlaylistAdd) { onAddToPlaylist(entity) },
                        RowAction("Download", Icons.Filled.Download) { onDownload(entity.sourceUri, entity.title) },
                        RowAction("Delete", Icons.Filled.DeleteOutline, destructive = true) { onDeleteItem(entity) }
                    )
                )
            }
        }
    }
}

private data class RowAction(
    val label: String,
    val icon: ImageVector,
    val destructive: Boolean = false,
    val onClick: () -> Unit
)

@Composable
private fun SectionHeader(title: String, action: String? = null, onAction: () -> Unit = {}) {
    val extended = LocalExtendedColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp, top = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = extended.textSecondary,
            modifier = Modifier.weight(1f).padding(vertical = 10.dp)
        )
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}

@Composable
private fun VideoRow(
    title: String,
    subtitle: String?,
    thumbnailUrl: String?,
    durationMs: Long,
    isBusy: Boolean,
    onClick: () -> Unit,
    actions: List<RowAction>
) {
    val extended = LocalExtendedColors.current
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isBusy, onClick = onClick)
            .padding(start = 12.dp, end = 0.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 16:9 thumbnail with duration badge; a spinner covers it while the stream resolves.
        Box(
            modifier = Modifier
                .width(120.dp)
                .height(68.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(extended.surfaceSunken),
            contentAlignment = Alignment.Center
        ) {
            if (thumbnailUrl != null) {
                AsyncImage(
                    model = thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(Icons.Filled.SmartDisplay, contentDescription = null, tint = extended.textTertiary)
            }
            if (durationMs > 0 && !isBusy) {
                Text(
                    formatTime(durationMs),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
            if (isBusy) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp, color = Color.White)
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp)
        ) {
            Text(
                title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = extended.textSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        Box {
            IconButton(onClick = { menuOpen = true }, enabled = !isBusy) {
                Icon(Icons.Filled.MoreVert, contentDescription = "More options", tint = extended.textSecondary)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                actions.forEach { action ->
                    val tint = if (action.destructive) extended.danger else MaterialTheme.colorScheme.onSurface
                    DropdownMenuItem(
                        text = { Text(action.label, color = tint) },
                        leadingIcon = { Icon(action.icon, contentDescription = null, tint = tint) },
                        onClick = {
                            menuOpen = false
                            action.onClick()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyState() {
    val extended = LocalExtendedColors.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Filled.SmartDisplay,
            contentDescription = null,
            tint = extended.textTertiary,
            modifier = Modifier.size(48.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text("No YouTube videos yet", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "Search above, or copy a YouTube link and tap Paste link.",
            color = extended.textSecondary,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
