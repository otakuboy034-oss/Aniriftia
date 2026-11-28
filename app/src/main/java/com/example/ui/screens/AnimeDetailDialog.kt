package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.FavoriteCharacter
import com.example.data.model.WatchStatus
import com.example.data.model.WatchlistEntry
import com.example.data.network.AniListMedia
import com.example.data.network.AnimeCharacterItem
import com.example.ui.theme.AccentPink
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.CosmicBg
import com.example.ui.theme.MythicGold
import com.example.ui.viewmodel.UiState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnimeDetailDialog(
    media: AniListMedia,
    existingEntry: WatchlistEntry?,
    charactersState: UiState<List<AnimeCharacterItem>>,
    favoriteCharIds: Set<Int>,
    onDismiss: () -> Unit,
    onSaveWatchlist: (WatchStatus, Int, Int) -> Unit,
    onRemoveWatchlist: (Int) -> Unit,
    onToggleFavoriteChar: (AnimeCharacterItem, Boolean) -> Unit,
    onSubmitReview: (Int, String) -> Unit
) {
    val context = LocalContext.current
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
    var showReviewBox by remember(media.id) { mutableStateOf(false) }
    var reviewText by remember(media.id) { mutableStateOf("") }
    var reviewRating by remember(media.id) { mutableIntStateOf(9) }

    val totalEps = media.episodes ?: 0
    val maxEps = if (totalEps > 0) totalEps else 500
    val episodeGridCount = (media.episodes ?: 24).coerceIn(1, 60)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)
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
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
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
                                    media.episodes?.let { append(" • $it eps") }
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
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(trailerUrl)))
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
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(infoUrl)))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Official Info", color = AccentViolet)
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
                                                episodesWatched = totalEps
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
                                    text = "Episodes: $episodesWatched / ${media.episodes ?: "?"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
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
                                            if (episodesWatched < maxEps) {
                                                dirtyProgress = true
                                                val nextEp = episodesWatched + 1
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

                            // Interactive Episode Grid (tap any episode pill to mark watched & level up!)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                (1..episodeGridCount).forEach { epNum ->
                                    val watched = epNum <= episodesWatched
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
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
                                            .clickable {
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
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = epNum.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (watched) AccentViolet else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (watched) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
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
                                    contentColor = Color(0xFF0E091E)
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

                    // Community Review Section
                    OutlinedButton(
                        onClick = { showReviewBox = !showReviewBox },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("toggle_review_box_button")
                    ) {
                        Icon(Icons.Rounded.RateReview, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (showReviewBox) "Hide Review Form" else "Write Community Review")
                    }

                    if (showReviewBox) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Review Score: $reviewRating / 10",
                                style = MaterialTheme.typography.titleSmall,
                                color = MythicGold
                            )
                            Slider(
                                value = reviewRating.toFloat(),
                                onValueChange = { reviewRating = it.roundToInt().coerceIn(1, 10) },
                                valueRange = 1f..10f,
                                steps = 8
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                (1..10).forEach { s ->
                                    val selectedScore = reviewRating == s
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (selectedScore) MythicGold.copy(alpha = 0.28f)
                                                else MaterialTheme.colorScheme.surfaceVariant
                                            )
                                            .border(
                                                1.dp,
                                                if (selectedScore) MythicGold else MaterialTheme.colorScheme.outline,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .clickable { reviewRating = s }
                                            .testTag("review_rating_pill_$s"),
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
                            OutlinedTextField(
                                value = reviewText,
                                onValueChange = { if (it.length <= 2000) reviewText = it },
                                label = { Text("Share your thoughts (1–2000 chars)") },
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("review_body_input")
                            )
                            if (reviewText.isBlank()) {
                                Text(
                                    text = "Write a short review above to publish",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = {
                                    onSubmitReview(reviewRating, reviewText)
                                    onDismiss()
                                },
                                enabled = reviewText.trim().isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(containerColor = AccentPink),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("publish_review_button")
                            ) {
                                Text("Publish Review", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
