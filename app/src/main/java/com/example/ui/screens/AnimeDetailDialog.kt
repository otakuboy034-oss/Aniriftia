package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.CommunityPost
import com.example.data.model.PostComment
import com.example.data.model.WatchStatus
import com.example.data.model.WatchlistEntry
import com.example.data.model.formatRating1
import com.example.data.network.AniListMedia
import com.example.data.network.AnimeCharacterItem
import com.example.data.network.RelatedAnimeItem
import com.example.data.network.StreamingLink
import com.example.domain.AnimeEpisodeUtils
import com.example.domain.CommunitySortUtils
import com.example.domain.FeedSortOption
import com.example.ui.components.FeedSortDropdown
import com.example.ui.components.PostCard
import com.example.ui.components.rememberReducedMotion
import com.example.ui.theme.AccentPink
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.CosmicBg
import com.example.ui.theme.MythicGold
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnimeDetailDialog(
    media: AniListMedia,
    existingEntry: WatchlistEntry?,
    charactersState: UiState<List<AnimeCharacterItem>>,
    streamingLinksState: UiState<List<StreamingLink>>,
    reviewsFlow: Flow<List<CommunityPost>>,
    favoriteCharIds: Set<Int>,
    isFavAnime: Boolean,
    canNavigateBack: Boolean = false,
    currentUserId: String,
    isAdmin: Boolean,
    observePostLiked: (String) -> Flow<Boolean>,
    observePostComments: (String) -> Flow<List<PostComment>>,
    onDismiss: () -> Unit,
    onNavigateBack: () -> Unit = {},
    onOpenRelatedAnime: (RelatedAnimeItem) -> Unit = {},
    onBlockedEpisodeTap: () -> Unit = {},
    onSaveWatchlist: (WatchStatus, Int, Int) -> Unit,
    onRemoveWatchlist: (Int) -> Unit,
    onToggleFavoriteAnime: () -> Unit,
    onToggleFavoriteChar: (AnimeCharacterItem, Boolean) -> Unit,
    onSubmitStructuredReview: (story: Double, sound: Double, art: Double, text: String, spoiler: Boolean) -> Unit,
    onDeletePost: (String) -> Unit,
    onToggleLike: (String, Boolean) -> Unit,
    onAddComment: (String, String) -> Unit,
    onDeleteComment: (String, String) -> Unit,
    onOpenAuthorProfile: (CommunityPost) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()

    var dirtyProgress by remember(media.id) { mutableStateOf(false) }
    var selectedStatus by remember(media.id) {
        mutableStateOf(existingEntry?.watchStatus ?: WatchStatus.WATCHING)
    }
    var episodesWatched by remember(media.id) {
        mutableIntStateOf(existingEntry?.episodesWatched?.toInt() ?: 0)
    }
    var score by remember(media.id) {
        mutableIntStateOf(existingEntry?.score?.toInt() ?: 8)
    }
    LaunchedEffect(existingEntry) {
        if (!dirtyProgress && existingEntry != null) {
            selectedStatus = existingEntry.watchStatus
            episodesWatched = existingEntry.episodesWatched.toInt()
            score = existingEntry.score.toInt()
        }
    }

    val reviews by reviewsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val mine = remember(reviews, currentUserId) {
        reviews.firstOrNull { it.uid == currentUserId && it.ratings != null }
    }

    var dirtyReview by remember(media.id) { mutableStateOf(false) }
    var storyScore by remember(media.id) { mutableFloatStateOf(7f) }
    var soundScore by remember(media.id) { mutableFloatStateOf(7f) }
    var artScore by remember(media.id) { mutableFloatStateOf(7f) }
    var reviewText by remember(media.id) { mutableStateOf("") }
    var containsSpoilers by remember(media.id) { mutableStateOf(false) }
    var reviewValidationError by remember(media.id) { mutableStateOf<String?>(null) }
    val shakeOffset = remember(media.id) { Animatable(0f) }

    LaunchedEffect(mine) {
        if (mine != null && !dirtyReview) {
            storyScore = (mine.ratings?.story?.toFloat() ?: 7f).coerceIn(0f, 10f)
            soundScore = (mine.ratings?.sound?.toFloat() ?: 7f).coerceIn(0f, 10f)
            artScore = (mine.ratings?.art?.toFloat() ?: 7f).coerceIn(0f, 10f)
            reviewText = mine.text
            containsSpoilers = mine.spoiler
        }
    }

    val totalEps = media.episodes ?: 0
    val airedEps = media.airedEpisodes
    val nextEpNum = media.nextEpisodeNumber
    val epLabel = AnimeEpisodeUtils.formatEpisodeLabel(media.episodes, airedEps, nextEpNum)
    val openEpisodeLimit = AnimeEpisodeUtils.openEpisodeLimit(media.episodes, airedEps, media.status, nextEpNum)
    val episodeGridCount = AnimeEpisodeUtils.episodeGridTotal(media.episodes, airedEps)
    val isNotAiredYet = (media.status == "NOT_YET_RELEASED" ||
        (media.status == "RELEASING" && nextEpNum == 1 && airedEps <= 0)) && totalEps <= 0

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler {
            if (canNavigateBack) onNavigateBack() else onDismiss()
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(14.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 20.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                ) {
                    AsyncImage(
                        model = media.bannerImage ?: media.coverImage?.extraLarge ?: media.coverImage?.large,
                        contentDescription = media.displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.25f), CosmicBg)
                                )
                            )
                    )
                    if (canNavigateBack) {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .background(CosmicBg.copy(alpha = 0.65f), CircleShape)
                                .testTag("detail_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to previous season",
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .background(CosmicBg.copy(alpha = 0.65f), CircleShape)
                            .testTag("close_detail_dialog")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        AsyncImage(
                            model = media.coverImage?.extraLarge ?: media.coverImage?.large,
                            contentDescription = media.displayTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(64.dp)
                                .height(92.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = media.displayTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = buildString {
                                    append(media.format ?: "TV")
                                    append(" • $epLabel ep")
                                    media.seasonYear?.let { append(" • $it") }
                                    if (media.studiosList.isNotEmpty()) append(" • ${media.studiosList.first()}")
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = AccentViolet
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (media.genres.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            media.genres.take(6).forEach { genre ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = genre,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (media.relations.isNotEmpty()) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.testTag("detail_relations_section")
                        ) {
                            Text(
                                text = "Related Seasons",
                                style = MaterialTheme.typography.labelLarge,
                                color = AccentViolet,
                                fontWeight = FontWeight.Bold
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(media.relations, key = { it.malId }) { rel ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .border(
                                                1.dp,
                                                MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                                                RoundedCornerShape(12.dp)
                                            )
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onOpenRelatedAnime(rel) }
                                            .testTag("rel_card_${rel.malId}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(start = 6.dp, top = 6.dp, bottom = 6.dp, end = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AsyncImage(
                                                model = rel.coverUrl,
                                                contentDescription = rel.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .width(36.dp)
                                                    .height(50.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Column(modifier = Modifier.width(134.dp)) {
                                                Text(
                                                    text = AnimeEpisodeUtils.formatRelationType(rel.relationType).uppercase(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 10.sp,
                                                    color = AccentViolet,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = rel.title,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = media.cleanDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Official Trailer / Legal Info Link
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val trailerUrl = media.youtubeTrailerUrl
                        if (trailerUrl != null) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(trailerUrl)))
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = AccentPink)
                                Spacer(Modifier.width(6.dp))
                                Text("YouTube Trailer", color = AccentPink)
                            }
                        }
                        val infoUrl = media.siteUrl ?: "https://myanimelist.net/anime/${media.id}"
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(infoUrl)))
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Official Info", color = AccentViolet)
                        }
                    }

                    OutlinedButton(
                        onClick = onToggleFavoriteAnime,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isFavAnime) MythicGold else MaterialTheme.colorScheme.outline
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isFavAnime) MythicGold.copy(alpha = 0.16f) else Color.Transparent,
                            contentColor = if (isFavAnime) MythicGold else MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("fav_anime_button")
                    ) {
                        Icon(
                            imageVector = if (isFavAnime) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = null,
                            tint = if (isFavAnime) MythicGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isFavAnime) "★ In Top 5" else "☆ Add to Top 5",
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Watch on (Official Streaming Platforms via Jikan)
                    when (streamingLinksState) {
                        UiState.Loading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = AccentViolet,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Checking official streams...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        is UiState.Error -> Unit
                        is UiState.Success -> {
                            val links = streamingLinksState.data
                            if (links.isEmpty()) {
                                Text(
                                    text = "No official streaming links found",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Watch on",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = AccentViolet
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.testTag("watch_on_links_row")
                                    ) {
                                        links.forEach { link ->
                                            OutlinedButton(
                                                onClick = {
                                                    runCatching {
                                                        context.startActivity(
                                                            Intent(Intent.ACTION_VIEW, Uri.parse(link.url))
                                                        )
                                                    }
                                                },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                modifier = Modifier.heightIn(min = 40.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PlayArrow,
                                                    contentDescription = null,
                                                    tint = AccentViolet,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = link.name,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Watchlist Status + Episode Grid
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Track Status & Episodes",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = AccentViolet
                                )
                                if (existingEntry != null) {
                                    IconButton(
                                        onClick = {
                                            onRemoveWatchlist(media.id)
                                            onDismiss()
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove from list",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                WatchStatus.entries.forEach { st ->
                                    FilterChip(
                                        selected = selectedStatus == st,
                                        onClick = {
                                            dirtyProgress = true
                                            selectedStatus = st
                                            if (st == WatchStatus.COMPLETED && totalEps > 0) {
                                                if (openEpisodeLimit >= totalEps) {
                                                    episodesWatched = totalEps
                                                } else if (openEpisodeLimit > 0) {
                                                    episodesWatched = openEpisodeLimit
                                                } else {
                                                    episodesWatched = 0
                                                }
                                            }
                                        },
                                        label = { Text(st.label, style = MaterialTheme.typography.labelSmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AccentViolet.copy(alpha = 0.25f),
                                            selectedLabelColor = AccentViolet
                                        )
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Episodes: ${AnimeEpisodeUtils.formatWatchProgressLabel(episodesWatched, media.episodes, airedEps)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.testTag("detail_ep_count")
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            if (episodesWatched > 0) {
                                                dirtyProgress = true
                                                val nextEp = episodesWatched - 1
                                                episodesWatched = nextEp
                                                if (selectedStatus == WatchStatus.COMPLETED && (totalEps <= 0 || nextEp < totalEps)) {
                                                    selectedStatus = WatchStatus.WATCHING
                                                }
                                            }
                                        },
                                        modifier = Modifier.testTag("decrement_ep_button")
                                    ) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease episodes")
                                    }
                                    IconButton(
                                        onClick = {
                                            val nextEp = episodesWatched + 1
                                            if (AnimeEpisodeUtils.isUnairedBlocked(nextEp, airedEps, media.status, nextEpNum) || nextEp > openEpisodeLimit) {
                                                onBlockedEpisodeTap()
                                            } else {
                                                dirtyProgress = true
                                                episodesWatched = nextEp
                                                if (totalEps > 0 && nextEp >= totalEps) {
                                                    selectedStatus = WatchStatus.COMPLETED
                                                } else if (nextEp > 0 && selectedStatus == WatchStatus.PLANNING) {
                                                    selectedStatus = WatchStatus.WATCHING
                                                }
                                            }
                                        },
                                        modifier = Modifier.testTag("increment_ep_button")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Increase episodes")
                                    }
                                }
                            }

                            if (isNotAiredYet) {
                                Text(
                                    text = "Not aired yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("detail_not_aired_msg")
                                )
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.testTag("detail_ep_grid")
                                ) {
                                    (1..episodeGridCount).forEach { epNum ->
                                        val watched = epNum <= episodesWatched
                                        val locked = epNum > openEpisodeLimit ||
                                            AnimeEpisodeUtils.isUnairedBlocked(epNum, airedEps, media.status, nextEpNum)
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                            modifier = Modifier
                                                .width(44.dp)
                                                .height(42.dp)
                                                .alpha(if (locked) 0.4f else 1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    if (watched) AccentViolet.copy(alpha = 0.28f)
                                                    else MaterialTheme.colorScheme.surface
                                                )
                                                .border(
                                                    1.dp,
                                                    if (watched) AccentViolet else MaterialTheme.colorScheme.outline,
                                                    RoundedCornerShape(8.dp)
                                                )
                                                .clickable(enabled = !locked) {
                                                    dirtyProgress = true
                                                    val nextEp = if (episodesWatched == epNum) epNum - 1 else epNum
                                                    episodesWatched = nextEp
                                                    if (totalEps > 0 && nextEp >= totalEps) {
                                                        selectedStatus = WatchStatus.COMPLETED
                                                    } else if (selectedStatus == WatchStatus.COMPLETED && (totalEps <= 0 || nextEp < totalEps)) {
                                                        selectedStatus = WatchStatus.WATCHING
                                                    } else if (nextEp > 0 && selectedStatus == WatchStatus.PLANNING) {
                                                        selectedStatus = WatchStatus.WATCHING
                                                    }
                                                }
                                                .testTag("ep_btn_$epNum")
                                        ) {
                                            Text(
                                                text = epNum.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (watched) AccentViolet else MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = when {
                                                    watched -> "✓"
                                                    locked -> "Soon"
                                                    else -> "Play"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 9.sp,
                                                color = if (watched) AccentViolet else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                if ((media.episodes ?: airedEps) > 300) {
                                    Text(
                                        text = "Showing episodes 1–300 • Use + / − above for Ep 301+",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Text(
                                text = "Your Rating: $score / 10",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MythicGold
                            )
                            Slider(
                                value = score.toFloat(),
                                onValueChange = {
                                    dirtyProgress = true
                                    score = it.roundToInt().coerceIn(0, 10)
                                },
                                valueRange = 0f..10f,
                                steps = 9
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                (0..10).forEach { s ->
                                    val selectedScore = score == s
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (selectedScore) MythicGold.copy(alpha = 0.28f)
                                                else MaterialTheme.colorScheme.surface
                                            )
                                            .border(
                                                1.dp,
                                                if (selectedScore) MythicGold else MaterialTheme.colorScheme.outline,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .clickable {
                                                dirtyProgress = true
                                                score = s
                                            }
                                            .testTag("rating_pill_$s"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = s.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selectedScore) MythicGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (selectedScore) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                            Button(
                                onClick = {
                                    onSaveWatchlist(selectedStatus, episodesWatched, score)
                                    onDismiss()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AccentViolet,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("save_watchlist_button")
                            ) {
                                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (existingEntry == null) "Save to My List & Level Up" else "Save Progress",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Characters & Favorite Star Section
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Characters (Tap ★ to Favorite)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        when (charactersState) {
                            UiState.Loading -> {
                                CircularProgressIndicator(color = AccentViolet, modifier = Modifier.size(24.dp))
                            }
                            is UiState.Error -> {
                                Text("Characters unavailable", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            is UiState.Success -> {
                                if (charactersState.data.isEmpty()) {
                                    Text("No character credits found.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        items(charactersState.data, key = { it.charId }) { ch ->
                                            val isFav = ch.charId in favoriteCharIds
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .width(116.dp)
                                                    .border(
                                                        1.dp,
                                                        if (isFav) MythicGold else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                                        RoundedCornerShape(14.dp)
                                                    )
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable { onToggleFavoriteChar(ch, isFav) }
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(8.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Box {
                                                        AsyncImage(
                                                            model = ch.imageUrl,
                                                            contentDescription = ch.name,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier
                                                                .size(56.dp)
                                                                .clip(CircleShape)
                                                        )
                                                        Icon(
                                                            imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                                            contentDescription = "Favorite character",
                                                            tint = if (isFav) MythicGold else Color.White,
                                                            modifier = Modifier
                                                                .align(Alignment.BottomEnd)
                                                                .size(20.dp)
                                                                .background(CosmicBg.copy(alpha = 0.75f), CircleShape)
                                                                .padding(2.dp)
                                                        )
                                                    }
                                                    Spacer(Modifier.height(6.dp))
                                                    Text(
                                                        text = ch.name,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = ch.role,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Structured Multi-Category Reviews Section
                    val structuredReviews = remember(reviews) { reviews.filter { it.ratings != null } }
                    val allScores = remember(reviews) { reviews.mapNotNull { it.score ?: it.rating?.toDouble() } }
                    val reviewCount = reviews.size
                    val overallAvg = if (allScores.isNotEmpty()) formatRating1(allScores.average()) else "–"
                    val storyAvg = if (structuredReviews.isNotEmpty()) {
                        formatRating1(structuredReviews.map { it.ratings!!.story }.average())
                    } else "–"
                    val soundAvg = if (structuredReviews.isNotEmpty()) {
                        formatRating1(structuredReviews.map { it.ratings!!.sound }.average())
                    } else "–"
                    val artAvg = if (structuredReviews.isNotEmpty()) {
                        formatRating1(structuredReviews.map { it.ratings!!.art }.average())
                    } else "–"

                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        Text(
                            text = "⭐ Reviews",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.testTag("reviews_summary_row")
                        ) {
                            Text(
                                text = "⭐ $overallAvg ($reviewCount review${if (reviewCount == 1) "" else "s"})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MythicGold
                            )
                            Text(
                                text = "📖 $storyAvg",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "🎵 $soundAvg",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "🎨 $artAvg",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Structured Review Composer / Editor
                        val liveOverall = (storyScore.toDouble() + soundScore.toDouble() + artScore.toDouble()) / 3.0
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ReviewCategorySlider(
                                    label = "📖 Story",
                                    value = storyScore,
                                    onValueChange = {
                                        dirtyReview = true
                                        storyScore = it
                                    }
                                )
                                ReviewCategorySlider(
                                    label = "🎵 Sound",
                                    value = soundScore,
                                    onValueChange = {
                                        dirtyReview = true
                                        soundScore = it
                                    }
                                )
                                ReviewCategorySlider(
                                    label = "🎨 Art",
                                    value = artScore,
                                    onValueChange = {
                                        dirtyReview = true
                                        artScore = it
                                    }
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Overall",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = formatRating1(liveOverall),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MythicGold,
                                        modifier = Modifier.testTag("review_live_overall")
                                    )
                                    Text(
                                        text = "/ 10",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                OutlinedTextField(
                                    value = reviewText,
                                    onValueChange = {
                                        if (it.length <= 2000) {
                                            dirtyReview = true
                                            reviewText = it
                                            if (reviewValidationError != null && it.trim().length >= 10) {
                                                reviewValidationError = null
                                            }
                                        }
                                    },
                                    placeholder = { Text("Write your review (at least 10 characters)...") },
                                    minLines = 3,
                                    maxLines = 6,
                                    isError = reviewValidationError != null,
                                    supportingText = reviewValidationError?.let { err ->
                                        { Text(err, color = MaterialTheme.colorScheme.error) }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                                        .testTag("review_body_input")
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            dirtyReview = true
                                            containsSpoilers = !containsSpoilers
                                        }
                                        .padding(vertical = 2.dp)
                                        .testTag("review_spoiler_toggle")
                                ) {
                                    Checkbox(
                                        checked = containsSpoilers,
                                        onCheckedChange = { checked ->
                                            dirtyReview = true
                                            containsSpoilers = checked
                                        },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = AccentPink,
                                            checkmarkColor = Color.White
                                        )
                                    )
                                    Text(
                                        text = "Contains spoilers",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Button(
                                    onClick = {
                                        val trimmed = reviewText.trim()
                                        if (trimmed.length < 10) {
                                            reviewValidationError = "Write at least 10 characters"
                                            if (!reducedMotion) {
                                                scope.launch {
                                                    val swings = listOf(-14f, 14f, -10f, 10f, -6f, 0f)
                                                    for (target in swings) {
                                                        shakeOffset.animateTo(target, tween(45))
                                                    }
                                                }
                                            }
                                            return@Button
                                        }
                                        reviewValidationError = null
                                        dirtyReview = false
                                        onSubmitStructuredReview(
                                            storyScore.toDouble(),
                                            soundScore.toDouble(),
                                            artScore.toDouble(),
                                            trimmed,
                                            containsSpoilers
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AccentViolet,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("publish_review_button")
                                ) {
                                    Text(
                                        text = if (mine != null) "Update review" else "Post review",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (reviews.isEmpty()) {
                            Text(
                                text = "No reviews yet. Be the first!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            var reviewSort by rememberSaveable { mutableStateOf(FeedSortOption.NEW) }
                            val sortedReviews = remember(reviews, reviewSort) {
                                val nowSeconds = System.currentTimeMillis() / 1000L
                                CommunitySortUtils.sortPosts(reviews, reviewSort, nowSeconds)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Community Reviews (${sortedReviews.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                FeedSortDropdown(
                                    selectedSort = reviewSort,
                                    onSelectSort = { reviewSort = it },
                                    testTagPrefix = "anime_reviews"
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                sortedReviews.forEach { reviewPost ->
                                    key(reviewPost.id) {
                                        PostCard(
                                            post = reviewPost,
                                            currentUserId = currentUserId,
                                            isAdmin = isAdmin,
                                            likedFlow = remember(reviewPost.id) { observePostLiked(reviewPost.id) },
                                            commentsFlow = remember(reviewPost.id) { observePostComments(reviewPost.id) },
                                            onToggleLike = { currentlyLiked -> onToggleLike(reviewPost.id, currentlyLiked) },
                                            onDeletePost = { onDeletePost(reviewPost.id) },
                                            onAddComment = { commentText -> onAddComment(reviewPost.id, commentText) },
                                            onDeleteComment = { commentId -> onDeleteComment(reviewPost.id, commentId) },
                                            hideAnimeBanner = true,
                                            onAuthorClick = onOpenAuthorProfile
                                        )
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
private fun ReviewCategorySlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(82.dp)
        )
        Slider(
            value = value,
            onValueChange = { raw ->
                val snapped = ((raw * 2f).roundToInt() / 2f).coerceIn(0f, 10f)
                onValueChange(snapped)
            },
            valueRange = 0f..10f,
            steps = 19,
            colors = SliderDefaults.colors(
                thumbColor = AccentViolet,
                activeTrackColor = AccentViolet
            ),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = formatRating1(value.toDouble()),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MythicGold,
            textAlign = TextAlign.End,
            modifier = Modifier.width(34.dp)
        )
    }
}
