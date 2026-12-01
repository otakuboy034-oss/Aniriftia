package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.AdminNotice
import com.example.data.model.AppConfig
import com.example.data.model.CatalogPick
import com.example.data.model.UserProfile
import com.example.data.model.WatchStatus
import com.example.data.model.WatchlistEntry
import com.example.data.network.AniListCoverImage
import com.example.data.network.AniListMedia
import com.example.data.network.AniListTitle
import com.example.data.network.JikanGenres
import com.example.domain.AnimeEpisodeUtils
import com.example.ui.components.CatalogLoadingView
import com.example.ui.components.HeroSlideItem
import com.example.ui.components.HomeHeroCarousel
import com.example.ui.components.RankProgressCard
import com.example.ui.components.ShimmerPosterRow
import com.example.ui.components.StatusBadgePill
import com.example.ui.theme.AccentPink
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.CosmicBg
import com.example.ui.theme.CosmicSurface
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MythicGold
import com.example.ui.theme.NeonCyan
import com.example.ui.viewmodel.CatalogLoadingState
import com.example.ui.viewmodel.RecommendedGenreRow
import com.example.ui.viewmodel.UiState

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
    recommendedGenreState: RecommendedGenreRow?,
    catalogMetadataById: Map<Int, AniListMedia>,
    statusByAnimeId: Map<String, String>,
    noticesState: UiState<List<AdminNotice>>,
    catalogPicksState: UiState<List<CatalogPick>>,
    appConfig: AppConfig?,
    onAnimeClick: (AniListMedia) -> Unit,
    onIncrementEpisode: (WatchlistEntry) -> Unit,
    onRetryCatalog: () -> Unit,
    onQuickGenreClick: (Int) -> Unit,
    onBrowseAllClick: () -> Unit,
    modifier: Modifier = Modifier,
    catalogLoadingState: CatalogLoadingState = CatalogLoadingState()
) {
    val context = LocalContext.current
    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    val topList = (topRatedState as? UiState.Success)?.data.orEmpty()
    val airingList = (airingState as? UiState.Success)?.data.orEmpty()
    val popularList = (popularState as? UiState.Success)?.data.orEmpty()

    val heroSlides = remember(topList, airingList, popularList) {
        val candidates = buildList {
            topList.take(3).forEach { add(HeroSlideItem(it, "⭐ Best Anime")) }
            popularList.take(3).forEach { add(HeroSlideItem(it, "🔥 Popular")) }
            airingList.take(3).forEach { add(HeroSlideItem(it, "📡 Airing Now")) }
        }
        val seen = HashSet<Int>()
        candidates.filter { seen.add(it.media.id) }.take(6)
    }

    val watchingList = (continueWatchingState as? UiState.Success)?.data
        ?.filter { it.watchStatus == WatchStatus.WATCHING }
        .orEmpty()

    val catalogRows = listOf(
        "Best Anime" to topRatedState,
        "Popular" to popularState,
        "Airing Now" to airingState,
        "Coming Soon" to upcomingState
    )
    val allRowsError = catalogRows.all { it.second is UiState.Error }
    val allRowsLoading = catalogRows.all { it.second is UiState.Loading }
    val quickGenres = remember { JikanGenres.ALL.drop(1) }

    if (allRowsLoading && heroSlides.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(CosmicBg, CosmicSurface))),
            contentAlignment = Alignment.Center
        ) {
            CatalogLoadingView(
                progress = catalogLoadingState.progress,
                statusText = catalogLoadingState.statusText
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(CosmicBg, CosmicSurface, CosmicBg))),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 6-Slide Auto Hero Carousel (with Ken Burns zoom & Swipe)
        item(key = "home_hero_carousel") {
            HomeHeroCarousel(
                slides = heroSlides,
                onAnimeClick = onAnimeClick,
                onBrowseAllClick = onBrowseAllClick
            )
        }

        // Latest App Version Banner from Admin
        if (appConfig != null && appConfig.latestVersion.isNotBlank()) {
            item(key = "home_app_config") {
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
            item(key = "home_admin_notice") {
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
            item(key = "home_rank_card") {
                RankProgressCard(
                    animeCount = profile.animeCount.toInt(),
                    episodes = profile.episodes.toInt(),
                    reviews = profile.reviews.toInt()
                )
            }
        }

        // Quick Genre Filter Chips -> Jump directly to Browse
        item(key = "home_quick_genres") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag("home_quick_genres_row")
            ) {
                items(quickGenres, key = { it.id }) { genre ->
                    FilterChip(
                        selected = false,
                        onClick = { onQuickGenreClick(genre.id) },
                        label = {
                            Text(
                                text = genre.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.testTag("home_quick_genre_${genre.id}")
                    )
                }
            }
        }

        // Continue Watching Row
        if (watchingList.isNotEmpty()) {
            item(key = "home_continue_watching") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Continue Watching",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(watchingList, key = { it.animeId }) { entry ->
                            val liveMedia = catalogMetadataById[entry.animeId.toInt()]
                            ContinueWatchingCard(
                                entry = entry,
                                liveMedia = liveMedia,
                                onIncrement = { onIncrementEpisode(entry) },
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
                                }
                            )
                        }
                    }
                }
            }
        }

        // Personalized "Because you like <Genre>" Row
        if (recommendedGenreState != null && recommendedGenreState.items.isNotEmpty()) {
            item(key = "home_rec_${recommendedGenreState.genre}") {
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(animationSpec = tween(300)),
                    exit = fadeOut(animationSpec = tween(200))
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.testTag("home_rec_row")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Because you like ",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = recommendedGenreState.genre,
                                style = MaterialTheme.typography.titleLarge,
                                color = AccentViolet,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(recommendedGenreState.items, key = { "rec_${it.id}" }) { media ->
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

        // 4-Row Home Catalog (AniList Primary + Jikan Backup + 6h Cache)
        when {
            allRowsLoading -> {
                item(key = "home_skeleton_loading") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Discovering Anime...",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ShimmerPosterRow(count = 6)
                    }
                }
            }
            allRowsError -> {
                item(key = "home_offline_error") {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        ShimmerPosterRow(count = 6)
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                                    RoundedCornerShape(18.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Couldn’t load anime",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "The anime service may be busy. Check your connection and try again.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Button(
                                    onClick = onRetryCatalog,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AccentViolet,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("home_retry_button")
                                ) {
                                    Text("Retry", fontWeight = FontWeight.Bold)
                                }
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
                                onSeeAllClick = onBrowseAllClick,
                                onRetry = onRetryCatalog
                            )
                        }
                    }
                }
            }
        }

        // Official Legal Channels
        item(key = "home_legal_channels") {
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
            item(key = "home_admin_picks") {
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
    liveMedia: AniListMedia?,
    onIncrement: () -> Unit,
    onClick: () -> Unit
) {
    val watched = entry.episodesWatched.toInt().coerceAtLeast(0)
    val nextEp = watched + 1
    val total = entry.totalEpisodes.toInt().takeIf { it > 0 } ?: (liveMedia?.episodes ?: 0)
    val aired = liveMedia?.airedEpisodes ?: 0
    val status = liveMedia?.status
    val done = total > 0 && watched >= total
    val waitingNext = !done && AnimeEpisodeUtils.isUnairedBlocked(
        targetEpisode = nextEp,
        airedEpisodes = aired,
        status = status,
        nextEpisodeNumber = liveMedia?.nextEpisodeNumber
    )

    val rawPct = if (total > 0) {
        (watched.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    } else if (aired > 0) {
        (watched.toFloat() / aired.toFloat()).coerceIn(0f, 1f)
    } else 0.35f

    val pct by animateFloatAsState(
        targetValue = rawPct,
        animationSpec = tween(durationMillis = 550),
        label = "continueWatchingProgress"
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .width(214.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("continue_watching_card_${entry.animeId}")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = entry.coverUrl,
                    contentDescription = entry.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(54.dp)
                        .height(76.dp)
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
                        text = "Ep ${AnimeEpisodeUtils.formatWatchProgressLabel(watched, total.takeIf { it > 0 }, aired)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentViolet,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White.copy(alpha = 0.10f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(pct)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(Brush.horizontalGradient(listOf(AccentViolet, AccentPink)))
                )
            }

            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onIncrement,
                enabled = !done && !waitingNext,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .testTag("cw_next_${entry.animeId}")
            ) {
                Text(
                    text = when {
                        done -> "Finished"
                        waitingNext -> "Up to date ✓"
                        else -> "▶ Ep $nextEp"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (done || waitingNext) MaterialTheme.colorScheme.onSurfaceVariant else AccentViolet
                )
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
    onSeeAllClick: () -> Unit,
    onRetry: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            TextButton(
                onClick = onSeeAllClick,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier.testTag("see_all_${title.lowercase().replace(' ', '_')}")
            ) {
                Text(
                    text = "See all",
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricBlueSoft,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "See all $title",
                    tint = ElectricBlueSoft,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        when (state) {
            UiState.Loading -> {
                ShimmerPosterRow(count = 5)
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
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentViolet,
                                contentColor = Color.White
                            )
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
    watchStatus: WatchStatus? = null,
    onMarkCompleted: (() -> Unit)? = null
) {
    val isCompleted = watchStatus == WatchStatus.COMPLETED
    val isUnaired = media.status == "NOT_YET_RELEASED" ||
        (media.status == "RELEASING" && media.nextEpisodeNumber == 1 && media.airedEpisodes <= 0)

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("anime_card_${media.id}"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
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
                                listOf(Color.Transparent, CosmicBg.copy(alpha = 0.92f))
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
                    val epText = AnimeEpisodeUtils.formatEpisodeLabel(
                        episodes = media.episodes,
                        airedEpisodes = media.airedEpisodes,
                        nextEpisodeNumber = media.nextEpisodeNumber
                    )
                    val prefix = media.seasonYear?.toString() ?: (media.format ?: "TV")
                    Text(
                        text = "$prefix • $epText ep",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricBlueSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onMarkCompleted != null) {
                FilledTonalButton(
                    onClick = onMarkCompleted,
                    enabled = !isCompleted && !isUnaired,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = AccentViolet.copy(alpha = 0.18f),
                        contentColor = AccentViolet,
                        disabledContainerColor = if (isCompleted) {
                            EmeraldSuccess.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        },
                        disabledContentColor = if (isCompleted) {
                            EmeraldSuccess
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .heightIn(min = 48.dp)
                        .testTag("mark_completed_${media.id}")
                ) {
                    Icon(
                        imageVector = if (isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.Done,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = when {
                            isCompleted -> "Completed"
                            isUnaired -> "Not Aired Yet"
                            else -> "Mark as Completed"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
