package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.FavoriteCharacter
import com.example.data.model.FollowerEntry
import com.example.data.model.LeaderboardEntry
import com.example.data.model.WatchStatus
import com.example.data.network.AniListCoverImage
import com.example.data.network.AniListMedia
import com.example.data.network.AniListTitle
import com.example.domain.ProfileAnalytics
import com.example.domain.RankSystem
import com.example.ui.components.AvatarImage
import com.example.ui.components.ProfileAnalyticsSection
import com.example.ui.components.RankBadge
import com.example.ui.components.RankProgressCard
import com.example.ui.components.TasteMatchChip
import com.example.ui.components.watchStatusColor
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.CosmicBg
import com.example.ui.theme.MythicGold
import com.example.ui.theme.NeonCyan
import com.example.ui.viewmodel.PublicWatchlistPageUiState
import kotlinx.coroutines.flow.Flow

@Composable
fun PublicProfileDialog(
    user: LeaderboardEntry,
    isMe: Boolean,
    isFollowing: Boolean,
    viewerGenreCnt: Map<String, Long>,
    publicWatchlistState: PublicWatchlistPageUiState,
    publicFavoritesFlow: Flow<List<FavoriteCharacter>>,
    publicFollowersFlow: Flow<List<FollowerEntry>>,
    onLoadMoreWatchlist: () -> Unit,
    onRetryWatchlist: () -> Unit,
    onDismiss: () -> Unit,
    onToggleFollow: () -> Unit,
    onAnimeClick: (AniListMedia) -> Unit
) {
    val favorites by publicFavoritesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val followers by publicFollowersFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    var selectedTab by remember(user.uid) { mutableIntStateOf(0) }
    val rank = RankSystem.getRank(user.level.toInt())
    val tasteMatch = remember(viewerGenreCnt, user.genreCnt, isMe) {
        if (isMe) 0 else ProfileAnalytics.matchPercent(viewerGenreCnt, user.genreCnt)
    }
    val headerBackdropUrl = user.favAnime.firstOrNull()?.poster?.takeIf { it.isNotBlank() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Public Profile", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close public profile")
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .border(1.dp, rank.accentColor.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (headerBackdropUrl != null) {
                            AsyncImage(
                                model = headerBackdropUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                CosmicBg.copy(alpha = 0.58f),
                                                CosmicBg.copy(alpha = 0.94f)
                                            )
                                        )
                                    )
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AvatarImage(
                                photoUrl = user.photoUrl,
                                displayName = user.displayName,
                                modifier = Modifier
                                    .size(78.dp)
                                    .clip(CircleShape)
                                    .border(2.5.dp, rank.accentColor, CircleShape)
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(user.displayName, style = MaterialTheme.typography.titleLarge)
                                if (user.verified) {
                                    Spacer(Modifier.width(5.dp))
                                    Icon(
                                        Icons.Rounded.Verified,
                                        contentDescription = "Verified",
                                        tint = NeonCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (!user.usernameKey.isNullOrBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "@${user.usernameKey}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AccentViolet
                                )
                            }
                            if (user.bio.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = user.bio,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            RankBadge(level = user.level.toInt(), prestige = user.prestige.toInt())
                            if (!isMe) {
                                Spacer(Modifier.height(8.dp))
                                TasteMatchChip(matchPercent = tasteMatch)
                                Spacer(Modifier.height(10.dp))
                                if (isFollowing) {
                                    OutlinedButton(onClick = onToggleFollow, modifier = Modifier.fillMaxWidth()) {
                                        Text("Following (${followers.size})")
                                    }
                                } else {
                                    Button(
                                        onClick = onToggleFollow,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = AccentViolet,
                                            contentColor = Color(0xFF0E091E)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Follow (${followers.size})", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                val totalTracked = remember(user.statusCnt, publicWatchlistState.items.size) {
                    ProfileAnalytics.totalTrackedCount(user.statusCnt).takeIf { it > 0 }
                        ?: publicWatchlistState.items.size
                }
                val tabTitles = listOf(
                    "Stats",
                    "Favorites (${favorites.size})",
                    "List ($totalTracked)",
                    "Followers (${followers.size})"
                )
                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    edgePadding = 16.dp
                ) {
                    tabTitles.forEachIndexed { idx, title ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = { Text(title) }
                        )
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    when (selectedTab) {
                        0 -> {
                            item {
                                RankProgressCard(
                                    animeCount = user.animeCount.toInt(),
                                    episodes = user.episodes.toInt(),
                                    reviews = user.reviews.toInt()
                                )
                            }
                            item {
                                ProfileAnalyticsSection(
                                    animeCount = user.animeCount.toInt(),
                                    episodes = user.episodes.toInt(),
                                    statusCnt = user.statusCnt,
                                    genreCnt = user.genreCnt,
                                    favAnime = user.favAnime,
                                    onFavoriteAnimeClick = onAnimeClick
                                )
                            }
                        }
                        1 -> {
                            if (favorites.isEmpty()) {
                                item {
                                    Text(
                                        "No favorite characters yet.",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                items(favorites, key = { it.charId }) { fav ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AsyncImage(
                                                model = fav.imageUrl,
                                                contentDescription = fav.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(46.dp)
                                                    .clip(CircleShape)
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(fav.name, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    "${fav.animeTitle} • ${fav.role}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Icon(Icons.Rounded.Star, contentDescription = null, tint = MythicGold)
                                        }
                                    }
                                }
                            }
                        }
                        2 -> {
                            when {
                                publicWatchlistState.isInitialLoading -> {
                                    item {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(140.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(color = AccentViolet)
                                        }
                                    }
                                }
                                publicWatchlistState.errorMessage != null && publicWatchlistState.items.isEmpty() -> {
                                    item {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 16.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = publicWatchlistState.errorMessage,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error,
                                                textAlign = TextAlign.Center
                                            )
                                            Spacer(Modifier.height(10.dp))
                                            Button(
                                                onClick = onRetryWatchlist,
                                                colors = ButtonDefaults.buttonColors(containerColor = AccentViolet),
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("public_watchlist_retry_button")
                                            ) {
                                                Text("Retry")
                                            }
                                        }
                                    }
                                }
                                publicWatchlistState.items.isEmpty() -> {
                                    item {
                                        Text(
                                            "No tracked anime yet.",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                else -> {
                                    items(publicWatchlistState.items, key = { it.animeId }) { entry ->
                                        val statusColor = watchStatusColor(entry.watchStatus)
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable {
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
                                                .testTag("public_watchlist_${entry.animeId}")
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
                                                        .width(46.dp)
                                                        .height(64.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                )
                                                Spacer(Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        entry.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${entry.watchStatus.label} • Ep ${entry.episodesWatched}/${if (entry.totalEpisodes > 0) entry.totalEpisodes else "?"}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = statusColor
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (publicWatchlistState.hasMore || publicWatchlistState.isLoadingMore) {
                                        item(key = "public_watchlist_load_more") {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                OutlinedButton(
                                                    onClick = onLoadMoreWatchlist,
                                                    enabled = !publicWatchlistState.isLoadingMore,
                                                    shape = RoundedCornerShape(14.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .widthIn(max = 320.dp)
                                                        .height(48.dp)
                                                        .testTag("public_watchlist_load_more_button")
                                                ) {
                                                    if (publicWatchlistState.isLoadingMore) {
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
                        3 -> {
                            if (followers.isEmpty()) {
                                item {
                                    Text(
                                        "No followers yet.",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                items(followers, key = { it.followerUid }) { follower ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AvatarImage(
                                                photoUrl = follower.followerPhotoUrl,
                                                displayName = follower.followerName,
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape)
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(follower.followerName, style = MaterialTheme.typography.titleSmall)
                                                RankBadge(
                                                    level = follower.followerLevel.toInt(),
                                                    prestige = follower.followerPrestige.toInt(),
                                                    compact = true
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
    }
}
