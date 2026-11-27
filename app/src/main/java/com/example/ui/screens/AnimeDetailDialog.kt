package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.WatchStatus
import com.example.data.model.WatchlistEntry
import com.example.data.network.AniListMedia
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.MythicGold
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnimeDetailDialog(
    media: AniListMedia,
    existingEntry: WatchlistEntry?,
    onDismiss: () -> Unit,
    onSaveWatchlist: (WatchStatus, Int, Int) -> Unit,
    onSubmitReview: (Int, String) -> Unit
) {
    val context = LocalContext.current
    var selectedStatus by remember(media.id, existingEntry) {
        mutableStateOf(existingEntry?.watchStatus ?: WatchStatus.WATCHING)
    }
    var episodesWatched by remember(media.id, existingEntry) {
        mutableIntStateOf(existingEntry?.episodesWatched?.toInt() ?: 0)
    }
    var score by remember(media.id, existingEntry) {
        mutableIntStateOf(existingEntry?.score?.toInt() ?: 8)
    }
    var showReviewBox by remember { mutableStateOf(false) }
    var reviewText by remember { mutableStateOf("") }
    var reviewRating by remember { mutableIntStateOf(9) }

    val maxEps = media.episodes ?: 500

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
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
                        .height(190.dp)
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
                                    listOf(Color.Black.copy(alpha = 0.25f), MidnightBg)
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
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = media.displayTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                        Text(
                            text = "${media.format ?: "TV"} • ${media.episodes ?: "?"} eps • ${media.seasonYear ?: ""}",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonCyan
                        )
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
                            media.genres.take(5).forEach { genre ->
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
                        maxLines = 5
                    )

                    // Official Trailer / Legal Link
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val trailerUrl = media.youtubeTrailerUrl
                        if (trailerUrl != null) {
                            OutlinedButton(
                                onClick = {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(trailerUrl)))
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = NeonMagenta)
                                Spacer(Modifier.width(6.dp))
                                Text("YouTube Trailer", color = NeonMagenta)
                            }
                        }
                        val anilistUrl = media.siteUrl ?: "https://anilist.co/anime/${media.id}"
                        OutlinedButton(
                            onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(anilistUrl)))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("AniList Info", color = NeonCyan)
                        }
                    }

                    // Watchlist Tracker Controls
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
                            Text(
                                text = "Watchlist & XP Tracker",
                                style = MaterialTheme.typography.titleSmall,
                                color = NeonCyan
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                WatchStatus.entries.forEach { st ->
                                    FilterChip(
                                        selected = selectedStatus == st,
                                        onClick = { selectedStatus = st },
                                        label = { Text(st.label, style = MaterialTheme.typography.labelSmall) }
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
                                        onClick = { if (episodesWatched > 0) episodesWatched-- },
                                        modifier = Modifier.testTag("decrement_ep_button")
                                    ) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease episodes")
                                    }
                                    IconButton(
                                        onClick = { if (episodesWatched < maxEps) episodesWatched++ },
                                        modifier = Modifier.testTag("increment_ep_button")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Increase episodes")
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
                                onValueChange = { score = it.toInt() },
                                valueRange = 0f..10f,
                                steps = 9
                            )
                            Button(
                                onClick = {
                                    onSaveWatchlist(selectedStatus, episodesWatched, score)
                                    onDismiss()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NeonCyan,
                                    contentColor = Color(0xFF04222B)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("save_watchlist_button")
                            ) {
                                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (existingEntry == null) "Add to Watchlist (+XP)" else "Update Progress",
                                    fontWeight = FontWeight.Bold
                                )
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
                        Text(if (showReviewBox) "Hide Review Form" else "Write Community Review (+XP)")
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
                                onValueChange = { reviewRating = it.toInt().coerceIn(1, 10) },
                                valueRange = 1f..10f,
                                steps = 8
                            )
                            OutlinedTextField(
                                value = reviewText,
                                onValueChange = { reviewText = it },
                                label = { Text("Share your thoughts (min 5 chars)") },
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("review_body_input")
                            )
                            Button(
                                onClick = {
                                    onSubmitReview(reviewRating, reviewText)
                                    onDismiss()
                                },
                                enabled = reviewText.trim().length >= 5,
                                colors = ButtonDefaults.buttonColors(containerColor = NeonMagenta),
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
