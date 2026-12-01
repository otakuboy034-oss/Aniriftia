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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Diversity3
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CommunityPost
import com.example.data.model.LeaderboardEntry
import com.example.data.model.PostComment
import com.example.data.model.UserProfile
import com.example.domain.CommunitySortUtils
import com.example.domain.FeedContentFilter
import com.example.domain.FeedSortOption
import com.example.domain.RankSystem
import com.example.ui.components.AvatarImage
import com.example.ui.components.FeedSortDropdown
import com.example.ui.components.PostCard
import com.example.ui.components.RankBadge
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.CosmicOutline
import com.example.ui.theme.CosmicSurface2
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.MythicGold
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.flow.Flow

@Composable
fun CommunityScreen(
    activeProfile: UserProfile?,
    postsState: UiState<List<CommunityPost>>,
    leaderboardState: UiState<List<LeaderboardEntry>>,
    followingUids: Set<String>,
    currentUserId: String,
    isAdmin: Boolean,
    observePostLiked: (String) -> Flow<Boolean>,
    observePostComments: (String) -> Flow<List<PostComment>>,
    onCreatePost: (text: String) -> Unit,
    onDeletePost: (String) -> Unit,
    onToggleLike: (String, Boolean) -> Unit,
    onAddComment: (String, String) -> Unit,
    onDeleteComment: (String, String) -> Unit,
    onOpenAnimeFromFeed: (animeId: Int, title: String, coverUrl: String?) -> Unit,
    onOpenAuthorProfile: (CommunityPost) -> Unit,
    onOpenPublicProfile: (LeaderboardEntry) -> Unit,
    onToggleFollow: (String, Boolean) -> Unit,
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
                icon = { Icon(Icons.Rounded.Forum, contentDescription = null) },
                modifier = Modifier.testTag("community_tab_feed")
            ) {
                Text("Feed")
            }
            SegmentedButton(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                icon = { Icon(Icons.Rounded.Diversity3, contentDescription = null) },
                modifier = Modifier.testTag("community_tab_people")
            ) {
                Text("People")
            }
        }

        if (selectedTab == 0) {
            FeedTab(
                activeProfile = activeProfile,
                postsState = postsState,
                currentUserId = currentUserId,
                isAdmin = isAdmin,
                observePostLiked = observePostLiked,
                observePostComments = observePostComments,
                onCreatePost = onCreatePost,
                onDeletePost = onDeletePost,
                onToggleLike = onToggleLike,
                onAddComment = onAddComment,
                onDeleteComment = onDeleteComment,
                onOpenAnimeFromFeed = onOpenAnimeFromFeed,
                onOpenAuthorProfile = onOpenAuthorProfile
            )
        } else {
            PeopleTab(
                leaderboardState = leaderboardState,
                followingUids = followingUids,
                currentUserId = currentUserId,
                onOpenPublicProfile = onOpenPublicProfile,
                onToggleFollow = onToggleFollow
            )
        }
    }
}

@Composable
private fun FeedTab(
    activeProfile: UserProfile?,
    postsState: UiState<List<CommunityPost>>,
    currentUserId: String,
    isAdmin: Boolean,
    observePostLiked: (String) -> Flow<Boolean>,
    observePostComments: (String) -> Flow<List<PostComment>>,
    onCreatePost: (text: String) -> Unit,
    onDeletePost: (String) -> Unit,
    onToggleLike: (String, Boolean) -> Unit,
    onAddComment: (String, String) -> Unit,
    onDeleteComment: (String, String) -> Unit,
    onOpenAnimeFromFeed: (animeId: Int, title: String, coverUrl: String?) -> Unit,
    onOpenAuthorProfile: (CommunityPost) -> Unit
) {
    var postText by remember { mutableStateOf("") }
    var selectedSort by rememberSaveable { mutableStateOf(FeedSortOption.NEW) }
    var contentFilter by rememberSaveable { mutableStateOf(FeedContentFilter.ALL) }
    val rawPosts = (postsState as? UiState.Success)?.data
    val sortedPosts = remember(rawPosts, selectedSort, contentFilter) {
        if (rawPosts == null) emptyList()
        else CommunitySortUtils.filterAndSort(
            posts = rawPosts,
            filter = contentFilter,
            sortOption = selectedSort,
            nowSeconds = System.currentTimeMillis() / 1000L
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Community Text Post Composer (Reviews are written on each anime's detail page)
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = postText,
                        onValueChange = { if (it.length <= 2000) postText = it },
                        placeholder = {
                            Text("Share what you're watching with the community...")
                        },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("feed_composer_input")
                    )

                    Text(
                        text = "Tip: Open any anime to write a rated Story / Sound / Art review.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = {
                            onCreatePost(postText)
                            postText = ""
                        },
                        enabled = activeProfile != null && postText.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("feed_publish_button")
                    ) {
                        Text("Post to Feed", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Filter & Sort Controls Row above the review/feed list
        item(key = "feed_controls_row") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FeedContentFilter.entries.forEach { filter ->
                        val active = filter == contentFilter
                        FilterChip(
                            selected = active,
                            onClick = { contentFilter = filter },
                            label = {
                                Text(
                                    text = filter.label,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricBlue.copy(alpha = 0.22f),
                                selectedLabelColor = Color.White,
                                containerColor = CosmicSurface2,
                                labelColor = TextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = active,
                                borderColor = CosmicOutline,
                                selectedBorderColor = ElectricBlueSoft
                            ),
                            modifier = Modifier.testTag("feed_filter_${filter.name.lowercase()}")
                        )
                    }
                }

                FeedSortDropdown(
                    selectedSort = selectedSort,
                    onSelectSort = { selectedSort = it },
                    testTagPrefix = "feed"
                )
            }
        }

        when (postsState) {
            UiState.Loading -> {
                item {
                    Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AccentViolet)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(postsState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
                }
            }
            is UiState.Success -> {
                if (sortedPosts.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (contentFilter == FeedContentFilter.REVIEWS) {
                                    "No reviews yet. Open any anime to write a rated review!"
                                } else {
                                    "No posts yet. Be the first to share a thought or review an anime!"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(sortedPosts, key = { it.id }) { post ->
                        PostCard(
                            post = post,
                            currentUserId = currentUserId,
                            isAdmin = isAdmin,
                            likedFlow = remember(post.id) { observePostLiked(post.id) },
                            commentsFlow = remember(post.id) { observePostComments(post.id) },
                            onToggleLike = { currentlyLiked -> onToggleLike(post.id, currentlyLiked) },
                            onDeletePost = { onDeletePost(post.id) },
                            onAddComment = { commentText -> onAddComment(post.id, commentText) },
                            onDeleteComment = { commentId -> onDeleteComment(post.id, commentId) },
                            onAnimeBannerClick = onOpenAnimeFromFeed,
                            onAuthorClick = onOpenAuthorProfile
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PeopleTab(
    leaderboardState: UiState<List<LeaderboardEntry>>,
    followingUids: Set<String>,
    currentUserId: String,
    onOpenPublicProfile: (LeaderboardEntry) -> Unit,
    onToggleFollow: (String, Boolean) -> Unit
) {
    var userSearch by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = userSearch,
            onValueChange = { userSearch = it },
            placeholder = { Text("Search users by name...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )

        when (leaderboardState) {
            UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AccentViolet)
                }
            }
            is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(leaderboardState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                val filtered = remember(leaderboardState.data, userSearch) {
                    val q = userSearch.trim()
                    if (q.isBlank()) leaderboardState.data
                    else {
                        val keyQuery = q.removePrefix("@")
                        leaderboardState.data.filter {
                            it.displayName.contains(q, ignoreCase = true) ||
                                (it.usernameKey?.contains(keyQuery, ignoreCase = true) == true)
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text("No matching users found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(filtered, key = { _, e -> e.uid }) { index, entry ->
                            val isMe = entry.uid == currentUserId
                            val isFollowing = entry.uid in followingUids
                            val rankColor = RankSystem.getRank(entry.level.toInt()).accentColor
                            val podiumColor = when (index) {
                                0 -> MythicGold
                                1 -> Color(0xFFE2E8F0)
                                2 -> Color(0xFFFB923C)
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }

                            Surface(
                                color = if (isMe) AccentViolet.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (isMe) AccentViolet.copy(alpha = 0.7f) else rankColor.copy(alpha = 0.35f),
                                        RoundedCornerShape(16.dp)
                                    )
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onOpenPublicProfile(entry) }
                                    .testTag("user_card_${entry.uid}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "#${index + 1}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = podiumColor,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.width(34.dp)
                                    )
                                    AvatarImage(
                                        photoUrl = entry.photoUrl,
                                        displayName = entry.displayName,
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
                                                Icon(Icons.Rounded.Verified, contentDescription = "Verified", tint = NeonCyan, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                        Spacer(Modifier.height(3.dp))
                                        RankBadge(
                                            level = entry.level.toInt(),
                                            prestige = entry.prestige.toInt(),
                                            compact = true
                                        )
                                        if (entry.bio.isNotBlank()) {
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                text = entry.bio,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (!isMe) {
                                        Spacer(Modifier.width(8.dp))
                                        OutlinedButton(
                                            onClick = { onToggleFollow(entry.uid, isFollowing) },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = if (isFollowing) "Following" else "Follow",
                                                style = MaterialTheme.typography.labelMedium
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
