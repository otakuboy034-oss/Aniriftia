package com.example.ui.screens

import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.text.style.TextAlign
import com.example.data.model.WatchStatus
import com.example.data.model.WatchlistEntry
import com.example.data.network.AniListCoverImage
import com.example.data.network.AniListMedia
import com.example.data.network.AniListTitle
import com.example.domain.AnimeEpisodeUtils
import com.example.domain.ProfileAnalytics
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MythicGold
import com.example.ui.viewmodel.WatchlistPageUiState

@Composable
fun WatchlistScreen(
    watchlistPageState: WatchlistPageUiState,
    statusCnt: Map<String, Long>,
    catalogMetadataById: Map<Int, AniListMedia> = emptyMap(),
    onSelectFilter: (WatchStatus?) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onIncrementEpisode: (WatchlistEntry) -> Unit,
    onRemoveEntry: (Int) -> Unit,
    onAnimeClick: (AniListMedia) -> Unit,
    modifier: Modifier = Modifier
) {
    val allCount = if (statusCnt.isEmpty() && watchlistPageState.selectedFilter == null) {
        watchlistPageState.items.size
    } else {
        ProfileAnalytics.totalTrackedCount(statusCnt)
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = watchlistPageState.selectedFilter == null,
                    onClick = { onSelectFilter(null) },
                    label = { Text("All ($allCount)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentViolet.copy(alpha = 0.22f),
                        selectedLabelColor = AccentViolet
                    ),
                    modifier = Modifier.testTag("watchlist_filter_all")
                )
            }
            items(WatchStatus.entries) { status ->
                val count = ProfileAnalytics.statusCount(statusCnt, status)
                FilterChip(
                    selected = watchlistPageState.selectedFilter == status,
                    onClick = { onSelectFilter(status) },
                    label = { Text("${status.label} ($count)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentViolet.copy(alpha = 0.22f),
                        selectedLabelColor = AccentViolet
                    ),
                    modifier = Modifier.testTag("watchlist_filter_${status.shortCode}")
                )
            }
        }

        when {
            watchlistPageState.isInitialLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AccentViolet)
                }
            }
            watchlistPageState.errorMessage != null && watchlistPageState.items.isEmpty() -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = watchlistPageState.errorMessage,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(containerColor = AccentViolet),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("watchlist_retry_button")
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }
            watchlistPageState.items.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkBorder,
                            contentDescription = null,
                            tint = AccentViolet,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (watchlistPageState.selectedFilter == null) {
                                "Your list is empty"
                            } else {
                                "No ${watchlistPageState.selectedFilter.label} anime yet"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Open any anime in Home or Browse to track episodes and level up your rank!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(watchlistPageState.items, key = { it.animeId }) { entry ->
                        val liveMedia = catalogMetadataById[entry.animeId.toInt()]
                        WatchlistCard(
                            entry = entry,
                            liveMedia = liveMedia,
                            onClick = {
                                onAnimeClick(
                                    liveMedia ?: AniListMedia(
                                        id = entry.animeId.toInt(),
                                        title = AniListTitle(english = entry.title),
                                        coverImage = AniListCoverImage(
                                            large = entry.coverUrl,
                                            extraLarge = entry.coverUrl
                                        ),
                                        episodes = entry.totalEpisodes.toInt().takeIf { it > 0 },
                                        genres = entry.genres
                                    )
                                )
                            },
                            onIncrementEpisode = { onIncrementEpisode(entry) },
                            onRemove = { onRemoveEntry(entry.animeId.toInt()) }
                        )
                    }

                    if (watchlistPageState.hasMore || watchlistPageState.isLoadingMore) {
                        item(key = "watchlist_load_more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                OutlinedButton(
                                    onClick = onLoadMore,
                                    enabled = !watchlistPageState.isLoadingMore,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 320.dp)
                                        .height(48.dp)
                                        .testTag("watchlist_load_more_button")
                                ) {
                                    if (watchlistPageState.isLoadingMore) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = AccentViolet
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text("Loading more...")
                                    } else {
                                        Text("Load more", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchlistCard(
    entry: WatchlistEntry,
    liveMedia: AniListMedia?,
    onClick: () -> Unit,
    onIncrementEpisode: () -> Unit,
    onRemove: () -> Unit
) {
    val total = entry.totalEpisodes.toInt().takeIf { it > 0 } ?: (liveMedia?.episodes ?: 0)
    val aired = liveMedia?.airedEpisodes ?: 0
    val watched = entry.episodesWatched.toInt()
    val done = total > 0 && watched >= total
    val waitingNext = !done && AnimeEpisodeUtils.isUnairedBlocked(
        targetEpisode = watched + 1,
        airedEpisodes = aired,
        status = liveMedia?.status,
        nextEpisodeNumber = liveMedia?.nextEpisodeNumber
    )
    val progress = if (total > 0) {
        (watched.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    } else if (aired > 0) {
        (watched.toFloat() / aired.toFloat()).coerceIn(0f, 1f)
    } else 0.5f

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("watchlist_card_${entry.animeId}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = entry.coverUrl,
                contentDescription = entry.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(74.dp)
                    .height(102.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val statusColor = when (entry.watchStatus) {
                        WatchStatus.COMPLETED -> EmeraldSuccess
                        WatchStatus.ON_HOLD -> MythicGold
                        WatchStatus.DROPPED -> CrimsonDanger
                        else -> AccentViolet
                    }
                    Surface(
                        color = statusColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = entry.watchStatus.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    if (entry.score > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Star,
                                contentDescription = null,
                                tint = MythicGold,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = "${entry.score}/10",
                                style = MaterialTheme.typography.labelSmall,
                                color = MythicGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${AnimeEpisodeUtils.formatWatchProgressLabel(watched, total.takeIf { it > 0 }, aired)} episodes",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = if (entry.watchStatus == WatchStatus.COMPLETED) EmeraldSuccess else AccentViolet,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                FilledTonalIconButton(
                    onClick = onIncrementEpisode,
                    enabled = !done && !waitingNext,
                    modifier = Modifier.testTag("quick_add_ep_${entry.animeId}")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Watch +1 episode", tint = AccentViolet)
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("remove_watchlist_${entry.animeId}")
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove from watchlist",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
