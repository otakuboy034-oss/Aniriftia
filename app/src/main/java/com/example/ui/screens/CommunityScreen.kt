package com.example.ui.screens

import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.AnimeReview
import com.example.data.model.LeaderboardEntry
import com.example.domain.RankSystem
import com.example.ui.components.RankBadge
import com.example.ui.theme.MythicGold
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.viewmodel.UiState

@Composable
fun CommunityScreen(
    leaderboardState: UiState<List<LeaderboardEntry>>,
    reviewsState: UiState<List<AnimeReview>>,
    currentUserId: String,
    isAdmin: Boolean,
    onDeleteReview: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            SegmentedButton(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                icon = { Icon(Icons.Rounded.EmojiEvents, contentDescription = null) },
                modifier = Modifier.testTag("community_tab_leaderboard")
            ) {
                Text("Leaderboard")
            }
            SegmentedButton(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                icon = { Icon(Icons.Rounded.RateReview, contentDescription = null) },
                modifier = Modifier.testTag("community_tab_reviews")
            ) {
                Text("Reviews")
            }
        }

        if (selectedTab == 0) {
            LeaderboardTab(leaderboardState = leaderboardState, currentUserId = currentUserId)
        } else {
            ReviewsTab(
                reviewsState = reviewsState,
                currentUserId = currentUserId,
                isAdmin = isAdmin,
                onDeleteReview = onDeleteReview
            )
        }
    }
}

@Composable
private fun LeaderboardTab(
    leaderboardState: UiState<List<LeaderboardEntry>>,
    currentUserId: String
) {
    when (leaderboardState) {
        UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = NeonCyan)
            }
        }
        is UiState.Error -> {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(leaderboardState.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is UiState.Success -> {
            if (leaderboardState.data.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No otaku rankings yet. Track an anime to claim #1!",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(leaderboardState.data, key = { _, e -> e.uid }) { index, entry ->
                        val isMe = entry.uid == currentUserId
                        val rankColor = RankSystem.getRank(entry.level.toInt()).accentColor
                        val podiumColor = when (index) {
                            0 -> MythicGold
                            1 -> Color(0xFFE2E8F0)
                            2 -> Color(0xFFFB923C)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }

                        Surface(
                            color = if (isMe) NeonCyan.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (isMe) NeonCyan.copy(alpha = 0.7f) else rankColor.copy(alpha = 0.3f),
                                    RoundedCornerShape(16.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "#${index + 1}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = podiumColor,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.width(36.dp)
                                )
                                AsyncImage(
                                    model = entry.photoUrl,
                                    contentDescription = entry.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, rankColor, CircleShape)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = entry.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (entry.verified) {
                                            Spacer(Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.Rounded.Verified,
                                                contentDescription = "Verified Otaku",
                                                tint = NeonCyan,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    if (!entry.customTitle.isNullOrBlank()) {
                                        Text(
                                            text = entry.customTitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NeonMagenta
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    RankBadge(level = entry.level.toInt(), compact = true)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "LV.${entry.level}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = rankColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${entry.episodes} eps",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

@Composable
private fun ReviewsTab(
    reviewsState: UiState<List<AnimeReview>>,
    currentUserId: String,
    isAdmin: Boolean,
    onDeleteReview: (String) -> Unit
) {
    when (reviewsState) {
        UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = NeonCyan)
            }
        }
        is UiState.Error -> {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(reviewsState.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is UiState.Success -> {
            if (reviewsState.data.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No community reviews yet. Open any anime in Discover to write the first review!",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(reviewsState.data, key = { it.id }) { review ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AsyncImage(
                                        model = review.authorPhotoUrl,
                                        contentDescription = review.authorName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = review.authorName,
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            if (review.authorVerified) {
                                                Spacer(Modifier.width(4.dp))
                                                Icon(
                                                    Icons.Rounded.Verified,
                                                    contentDescription = "Verified",
                                                    tint = NeonCyan,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                        RankBadge(level = review.authorLevel.toInt(), compact = true)
                                    }
                                    Surface(
                                        color = MythicGold.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Rounded.Star,
                                                contentDescription = null,
                                                tint = MythicGold,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(Modifier.width(3.dp))
                                            Text(
                                                text = "${review.rating}/10",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MythicGold
                                            )
                                        }
                                    }
                                    if (review.uid == currentUserId || isAdmin) {
                                        IconButton(
                                            onClick = { onDeleteReview(review.id) },
                                            modifier = Modifier.testTag("delete_review_${review.id}")
                                        ) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete review",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = review.animeTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NeonCyan
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = review.body,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
