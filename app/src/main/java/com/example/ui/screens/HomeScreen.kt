package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AdminNotice
import com.example.data.model.AppConfig
import com.example.data.model.CatalogPick
import com.example.data.model.UserProfile
import com.example.data.model.WatchStatus
import com.example.data.model.WatchlistEntry
import com.example.data.network.AniListCoverImage
import com.example.data.network.AniListMedia
import com.example.data.network.AniListTitle
import com.example.ui.components.RankProgressCard
import com.example.ui.components.StatusBadgePill
import com.example.ui.theme.AccentPink
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.CosmicBg
import com.example.ui.theme.MythicGold
import com.example.ui.theme.NeonCyan
import com.example.ui.viewmodel.UiState
import java.util.Calendar

private data class OfficialChannel(
    val name: String,
    val subtitle: String,
    val url: String,
    val accent: Color
)

private val LEGAL_CHANNELS = listOf(
    OfficialChannel("Muse Asia", "Free Legal YouTube Anime", "https://www.youtube.com/@MuseAsia", NeonCyan),
    OfficialChannel("Ani-One Asia", "Official Simulcasts", "https://www.youtube.com/@AniOneAsia", AccentPink),
    OfficialChannel("Crunchyroll", "Official Catalog", "https://www.crunchyroll.com/", MythicGold)
)

@Composable
fun HomeScreen(
    profile: UserProfile?,
    airingState: UiState<List<AniListMedia>>,
    popularState: UiState<List<AniListMedia>>,
    topRatedState: UiState<List<AniListMedia>>,
    upcomingState: UiState<List<AniListMedia>>,
    continueWatchingState: UiState<List<WatchlistEntry>>,
    statusByAnimeId: Map<String, String>,
    noticesState: UiState<List<AdminNotice>>,
    catalogPicksState: UiState<List<CatalogPick>>,
    appConfig: AppConfig?,
    onAnimeClick: (AniListMedia) -> Unit,
    onIncrementEpisode: (WatchlistEntry) -> Unit,
    onRetryCatalog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    fun openUrl(url: String) {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    val topList = (topRatedState as? UiState.Success)?.data.orEmpty()
    val airingList = (airingState as? UiState.Success)?.data.orEmpty()
    val dayIndex = remember { Calendar.getInstance().get(Calendar.DAY_OF_MONTH) % 10 }
    val featured = topList.getOrNull(dayIndex) ?: topList.firstOrNull() ?: airingList.firstOrNull()

    val watchingList = (continueWatchingState as? UiState.Success)?.data
        ?.filter { it.watchStatus == WatchStatus.WATCHING }
        .orEmpty()

    val catalogRows = listOf(
        "Airing Now" to airingState,
        "Most Popular" to popularState,
        "Top Rated" to topRatedState,
        "Coming Soon" to upcomingState
    )
    val allRowsError = catalogRows.all { it.second is UiState.Error }
    val allRowsLoading = catalogRows.all { it.second is UiState.Loading }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Daily Rotating Featured Anime Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(
                        1.dp,
                        Brush.horizontalGradient(listOf(AccentViolet.copy(alpha = 0.55f), AccentPink.copy(alpha = 0.55f))),
                        RoundedCornerShape(22.dp)
                    )
                    .clickable(enabled = featured != null) { featured?.let(onAnimeClick) }
                    .testTag("home_hero_card")
            ) {
                if (featured != null) {
                    AsyncImage(
                        model = featured.bannerImage ?: featured.coverImage?.extraLarge ?: featured.coverImage?.large,
                        contentDescription = featured.displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_banner),
                        contentDescription = "Aniriftia featured anime banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.15f), CosmicBg.copy(alpha = 0.94f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Surface(
                        color = AccentViolet.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (featured != null) "TODAY'S FEATURED" else "ANIRIFTIA SOCIAL",
                            style = MaterialTheme.typography.labelMedium,
                            color = AccentViolet,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = featured?.displayTitle ?: "Track Anime, Climb Ranks & Connect",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (featured != null) {
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            featured.averageScore?.let { sc ->
                                Text(
                                    text = "★ ${String.format("%.1f", sc / 10.0)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MythicGold
                                )
                            }
                            Text(
                                text = featured.genres.take(3).joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Latest App Version Banner from Admin
        if (appConfig != null && appConfig.latestVersion.isNotBlank()) {
            item {
                Surface(
                    color = AccentViolet.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AccentViolet.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NewReleases,
                            contentDescription = "Latest update",
                            tint = AccentViolet,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Latest Release: v${appConfig.latestVersion}",
                                style = MaterialTheme.typography.titleSmall,
                                color = AccentViolet
                            )
                            Text(
                                text = appConfig.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Active Admin Notices
        if (noticesState is UiState.Success && noticesState.data.isNotEmpty()) {
            val latest = noticesState.data.first()
            item {
                Surface(
                    color = AccentPink.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AccentPink.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Campaign,
                            contentDescription = "Community announcement",
                            tint = AccentPink,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = latest.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = AccentPink
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = latest.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Level & Rank Card
        if (profile != null) {
            item {
                RankProgressCard(
                    animeCount = profile.animeCount.toInt(),
                    episodes = profile.episodes.toInt(),
                    reviews = profile.reviews.toInt()
                )
            }
        }

        // Continue Watching Row
        if (watchingList.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Continue Watching",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(watchingList, key = { it.animeId }) { entry ->
                            ContinueWatchingCard(
                                entry = entry,
                                onIncrement = { onIncrementEpisode(entry) },
                                onClick = {
                                    onAnimeClick(
                                        AniListMedia(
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
                                }
                            )
                        }
                    }
                }
            }
        }

        // 4-Row Home Catalog (~100 anime with 6h local cache)
        when {
            allRowsLoading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = AccentViolet)
                    }
                }
            }
            allRowsError -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Could not load catalog",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Check your connection and try again",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Button(
                                onClick = onRetryCatalog,
                                colors = ButtonDefaults.buttonColors(containerColor = AccentViolet)
                            ) {
                                Text("Retry")
                            }
                        }
                    }
                }
            }
            else -> {
                catalogRows.forEach { (rowTitle, rowState) ->
                    val shouldRender = rowState !is UiState.Success || rowState.data.isNotEmpty()
                    if (shouldRender) {
                        item(key = "home_row_$rowTitle") {
                            AnimeHorizontalSection(
                                title = rowTitle,
                                state = rowState,
                                statusByAnimeId = statusByAnimeId,
                                onAnimeClick = onAnimeClick,
                                onRetry = onRetryCatalog
                            )
                        }
                    }
                }
            }
        }

        // Official Legal Channels
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Official Legal Channels",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(LEGAL_CHANNELS) { channel ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .border(1.dp, channel.accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { openUrl(channel.url) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayCircle,
                                    contentDescription = channel.name,
                                    tint = channel.accent,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(channel.name, style = MaterialTheme.typography.titleSmall, color = channel.accent)
                                    Text(channel.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // Admin-Curated Legal Picks
        if (catalogPicksState is UiState.Success && catalogPicksState.data.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Admin Curated Legal Picks",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(catalogPicksState.data, key = { it.id }) { pick ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .width(220.dp)
                                    .border(1.dp, MythicGold.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { openUrl(pick.officialUrl) }
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Surface(color = MythicGold.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = pick.badgeNote,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MythicGold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(pick.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("Watch on ${pick.channelName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
private fun ContinueWatchingCard(
    entry: WatchlistEntry,
    onIncrement: () -> Unit,
    onClick: () -> Unit
) {
    val rawPct = if (entry.totalEpisodes > 0) {
        (entry.episodesWatched.toFloat() / entry.totalEpisodes.toFloat()).coerceIn(0f, 1f)
    } else 0.4f
    val pct by animateFloatAsState(
        targetValue = rawPct,
        animationSpec = tween(durationMillis = 550),
        label = "continueWatchingProgress"
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .width(235.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = entry.coverUrl,
                contentDescription = entry.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(56.dp)
                    .height(78.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Ep ${entry.episodesWatched} / ${if (entry.totalEpisodes > 0) entry.totalEpisodes else "?"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AccentViolet
                )
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { pct },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = AccentViolet,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round
                )
            }
            Spacer(Modifier.width(6.dp))
            FilledTonalIconButton(
                onClick = onIncrement,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Watch +1", tint = AccentViolet)
            }
        }
    }
}

@Composable
private fun AnimeHorizontalSection(
    title: String,
    state: UiState<List<AniListMedia>>,
    statusByAnimeId: Map<String, String>,
    onAnimeClick: (AniListMedia) -> Unit,
    onRetry: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        when (state) {
            UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = AccentViolet)
                }
            }
            is UiState.Error -> {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(containerColor = AccentViolet)
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }
            is UiState.Success -> {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(state.data, key = { "${title}_${it.id}" }) { media ->
                        AnimePosterTile(
                            media = media,
                            watchStatus = WatchStatus.fromCode(statusByAnimeId[media.id.toString()]),
                            onClick = { onAnimeClick(media) },
                            modifier = Modifier.width(142.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AnimePosterTile(
    media: AniListMedia,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    watchStatus: WatchStatus? = null
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("anime_card_${media.id}"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.70f)
        ) {
            AsyncImage(
                model = media.coverImage?.extraLarge ?: media.coverImage?.large,
                contentDescription = media.displayTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, CosmicBg.copy(alpha = 0.9f))
                        )
                    )
            )
            if (watchStatus != null) {
                StatusBadgePill(
                    status = watchStatus,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp)
                )
            }
            media.averageScore?.let { scorePct ->
                Surface(
                    color = CosmicBg.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = MythicGold,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = String.format("%.1f", scorePct / 10.0),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = media.displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(media.format ?: "TV")
                        media.episodes?.let { append(" • ${it}ep") }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = AccentViolet
                )
            }
        }
    }
}
