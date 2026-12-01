package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.CommunityPost
import com.example.data.model.FavoriteCharacter
import com.example.data.model.FollowerEntry
import com.example.data.model.LeaderboardEntry
import com.example.data.model.PostComment
import com.example.data.network.AniListCoverImage
import com.example.data.network.AniListMedia
import com.example.data.network.AniListTitle
import com.example.domain.CommunitySortUtils
import com.example.domain.FeedSortOption
import com.example.domain.ProfileAnalytics
import com.example.domain.RankSystem
import com.example.ui.components.AvatarImage
import com.example.ui.components.FeedSortDropdown
import com.example.ui.components.PostCard
import com.example.ui.components.ProfileAnalyticsSection
import com.example.ui.components.RankBadge
import com.example.ui.components.RankProgressCard
import com.example.ui.components.TasteMatchChip
import com.example.ui.components.watchStatusColor
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.CosmicBg
import com.example.ui.theme.CosmicOutline
import com.example.ui.theme.CosmicSurface
import com.example.ui.theme.CosmicSurface2
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.MythicGold
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.PublicWatchlistPageUiState
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublicProfileScreen(
    userId: String,
    publicUserState: UiState<LeaderboardEntry>,
    currentUserId: String,
    isAdmin: Boolean,
    followingUids: Set<String>,
    viewerGenreCnt: Map<String, Long>,
    publicWatchlistState: PublicWatchlistPageUiState,
    publicFavoritesFlow: Flow<List<FavoriteCharacter>>,
    publicFollowersFlow: Flow<List<FollowerEntry>>,
    userReviewsFlow: Flow<List<CommunityPost>>,
    observePostLiked: (String) -> Flow<Boolean>,
    observePostComments: (String) -> Flow<List<PostComment>>,
    onToggleLike: (String, Boolean) -> Unit,
    onDeletePost: (String) -> Unit,
    onAddComment: (String, String) -> Unit,
    onDeleteComment: (String, String) -> Unit,
    onLoadMoreWatchlist: () -> Unit,
    onRetryWatchlist: () -> Unit,
    onRetryProfile: () -> Unit,
    onBack: () -> Unit,
    onToggleFollow: (LeaderboardEntry, Boolean) -> Unit,
    onAnimeClick: (AniListMedia) -> Unit,
    onOpenUserProfile: (LeaderboardEntry) -> Unit
) {
    BackHandler(onBack = onBack)

    val loadedUser = (publicUserState as? UiState.Success)?.data
    val favorites by publicFavoritesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val followers by publicFollowersFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val userReviews by userReviewsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    var selectedTab by rememberSaveable(userId) { mutableIntStateOf(0) }
    var reviewSort by rememberSaveable(userId) { mutableStateOf(FeedSortOption.NEW) }
    val sortedUserReviews = remember(userReviews, reviewSort) {
        CommunitySortUtils.sortPosts(userReviews, reviewSort)
    }

    Scaffold(
        containerColor = CosmicBg,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("public_profile_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to feed",
                            tint = Color.White
                        )
                    }
                },
                title = {
                    Text(
                        text = loadedUser?.displayName ?: "Public Profile",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = CosmicBg
                )
            )
        }
    ) { innerPadding ->
        when (publicUserState) {
            UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = ElectricBlue)
                }
            }
            is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = publicUserState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onRetryProfile,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricBlue,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Retry", fontWeight = FontWeight.Bold)
                    }
                }
            }
            is UiState.Success -> {
                val user = publicUserState.data
                val isMe = user.uid == currentUserId
                val isFollowing = user.uid in followingUids
                val rank = RankSystem.getRank(user.level.toInt())
                val tasteMatch = remember(viewerGenreCnt, user.genreCnt, isMe) {
                    if (isMe) 0 else ProfileAnalytics.matchPercent(viewerGenreCnt, user.genreCnt)
                }
                val headerBackdropUrl = user.favAnime.firstOrNull()?.poster?.takeIf { it.isNotBlank() }
                val totalTracked = remember(user.statusCnt, publicWatchlistState.items.size, user.animeCount) {
                    ProfileAnalytics.totalTrackedCount(user.statusCnt).takeIf { it > 0 }
                        ?: user.animeCount.toInt().takeIf { it > 0 }
                        ?: publicWatchlistState.items.size
                }
                val reviewsDisplayCount = maxOf(userReviews.size, user.reviews.toInt())

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    val tabTitles = listOf(
                        "Overview",
                        "Reviews (${userReviews.size})",
                        "List ($totalTracked)",
                        "Favorites (${favorites.size})",
                        "Followers (${followers.size})"
                    )

                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item(key = "public_profile_header") {
                            Surface(
                                color = CosmicSurface,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, rank.accentColor.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                                    .testTag("public_profile_header_card")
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
                                                            CosmicBg.copy(alpha = 0.62f),
                                                            CosmicBg.copy(alpha = 0.95f)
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
                                                .size(80.dp)
                                                .clip(CircleShape)
                                                .border(2.5.dp, rank.accentColor, CircleShape)
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = user.displayName,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White
                                            )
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
                                                color = ElectricBlueSoft
                                            )
                                        }
                                        if (user.bio.isNotBlank()) {
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = user.bio,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        RankBadge(level = user.level.toInt(), prestige = user.prestige.toInt())
                                        Spacer(Modifier.height(12.dp))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ProfileQuickStatTile(
                                                label = "Watched",
                                                value = totalTracked.toString(),
                                                accent = ElectricBlueSoft,
                                                modifier = Modifier.weight(1f)
                                            )
                                            ProfileQuickStatTile(
                                                label = "Episodes",
                                                value = user.episodes.toString(),
                                                accent = Color.White,
                                                modifier = Modifier.weight(1f)
                                            )
                                            ProfileQuickStatTile(
                                                label = "Reviews",
                                                value = reviewsDisplayCount.toString(),
                                                accent = MythicGold,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }

                                        if (!isMe) {
                                            Spacer(Modifier.height(10.dp))
                                            TasteMatchChip(matchPercent = tasteMatch)
                                            Spacer(Modifier.height(10.dp))
                                            if (isFollowing) {
                                                OutlinedButton(
                                                    onClick = { onToggleFollow(user, true) },
                                                    border = BorderStroke(1.dp, CosmicOutline),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(48.dp)
                                                ) {
                                                    Text("Following (${followers.size})", color = Color.White)
                                                }
                                            } else {
                                                Button(
                                                    onClick = { onToggleFollow(user, false) },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = ElectricBlue,
                                                        contentColor = Color.White
                                                    ),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(48.dp)
                                                ) {
                                                    Text("Follow (${followers.size})", fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "public_profile_tabs") {
                            ScrollableTabRow(
                                selectedTabIndex = selectedTab,
                                containerColor = CosmicSurface2,
                                contentColor = ElectricBlueSoft,
                                edgePadding = 8.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                            ) {
                                tabTitles.forEachIndexed { idx, title ->
                                    Tab(
                                        selected = selectedTab == idx,
                                        onClick = { selectedTab = idx },
                                        text = {
                                            Text(
                                                text = title,
                                                fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selectedTab == idx) Color.White else TextSecondary
                                            )
                                        },
                                        modifier = Modifier.testTag("public_profile_tab_$idx")
                                    )
                                }
                            }
                        }

                        when (selectedTab) {
                            0 -> {
                                item(key = "public_stats_progress") {
                                    RankProgressCard(
                                        animeCount = totalTracked,
                                        episodes = user.episodes.toInt(),
                                        reviews = reviewsDisplayCount
                                    )
                                }
                                item(key = "public_stats_analytics") {
                                    ProfileAnalyticsSection(
                                        animeCount = totalTracked,
                                        episodes = user.episodes.toInt(),
                                        statusCnt = user.statusCnt,
                                        genreCnt = user.genreCnt,
                                        favAnime = user.favAnime,
                                        onFavoriteAnimeClick = onAnimeClick
                                    )
                                }
                                item(key = "public_recent_reviews_header") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Posted Reviews (${userReviews.size})",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        if (userReviews.size > 3) {
                                            TextButton(onClick = { selectedTab = 1 }) {
                                                Text("View all", color = ElectricBlueSoft, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                                if (userReviews.isEmpty()) {
                                    item(key = "public_recent_reviews_empty") {
                                        Surface(
                                            color = CosmicSurface,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "No posted reviews yet.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = TextSecondary,
                                                modifier = Modifier.padding(16.dp)
                                            )
                                        }
                                    }
                                } else {
                                    items(userReviews.take(3), key = { "overview_${it.id}" }) { reviewPost ->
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
                                            onAnimeBannerClick = { animeId, title, coverUrl ->
                                                onAnimeClick(
                                                    AniListMedia(
                                                        id = animeId,
                                                        title = AniListTitle(english = title),
                                                        coverImage = AniListCoverImage(large = coverUrl, extraLarge = coverUrl)
                                                    )
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                            1 -> {
                                if (sortedUserReviews.isNotEmpty()) {
                                    item(key = "public_reviews_sort_row") {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${sortedUserReviews.size} Review${if (sortedUserReviews.size == 1) "" else "s"}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                            FeedSortDropdown(
                                                selectedSort = reviewSort,
                                                onSelectSort = { reviewSort = it },
                                                testTagPrefix = "public_user_reviews"
                                            )
                                        }
                                    }
                                }
                                if (sortedUserReviews.isEmpty()) {
                                    item(key = "public_reviews_empty") {
                                        Surface(
                                            color = CosmicSurface,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "This user hasn't posted any anime reviews yet.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = TextSecondary,
                                                modifier = Modifier.padding(20.dp)
                                            )
                                        }
                                    }
                                } else {
                                    items(sortedUserReviews, key = { "review_${it.id}" }) { reviewPost ->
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
                                            onAnimeBannerClick = { animeId, title, coverUrl ->
                                                onAnimeClick(
                                                    AniListMedia(
                                                        id = animeId,
                                                        title = AniListTitle(english = title),
                                                        coverImage = AniListCoverImage(large = coverUrl, extraLarge = coverUrl)
                                                    )
                                                )
                                            }
                                        )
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
                                                CircularProgressIndicator(color = ElectricBlue)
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
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = ElectricBlue,
                                                        contentColor = Color.White
                                                    ),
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
                                            Text("No tracked anime yet.", color = TextSecondary)
                                        }
                                    }
                                    else -> {
                                        items(publicWatchlistState.items, key = { it.animeId }) { entry ->
                                            val statusColor = watchStatusColor(entry.watchStatus)
                                            Surface(
                                                color = CosmicSurface,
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
                                                            color = Color.White,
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
                                                                color = ElectricBlue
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
                                if (favorites.isEmpty()) {
                                    item {
                                        Text("No favorite characters yet.", color = TextSecondary)
                                    }
                                } else {
                                    items(favorites, key = { it.charId }) { fav ->
                                        Surface(
                                            color = CosmicSurface,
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
                                                    Text(fav.name, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                                    Text(
                                                        "${fav.animeTitle} • ${fav.role}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = TextSecondary
                                                    )
                                                }
                                                Icon(Icons.Rounded.Star, contentDescription = null, tint = MythicGold)
                                            }
                                        }
                                    }
                                }
                            }
                            4 -> {
                                if (followers.isEmpty()) {
                                    item {
                                        Text("No followers yet.", color = TextSecondary)
                                    }
                                } else {
                                    items(followers, key = { it.followerUid }) { follower ->
                                        Surface(
                                            color = CosmicSurface,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable {
                                                    onOpenUserProfile(
                                                        LeaderboardEntry(
                                                            id = follower.followerUid,
                                                            uid = follower.followerUid,
                                                            displayName = follower.followerName,
                                                            photoUrl = follower.followerPhotoUrl,
                                                            level = follower.followerLevel.coerceAtLeast(1L),
                                                            prestige = follower.followerPrestige.coerceAtLeast(0L)
                                                        )
                                                    )
                                                }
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
                                                    Text(follower.followerName, style = MaterialTheme.typography.titleSmall, color = Color.White)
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
}

@Composable
private fun ProfileQuickStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CosmicSurface2,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CosmicOutline.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1
            )
        }
    }
}
