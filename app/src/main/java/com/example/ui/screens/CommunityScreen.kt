package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Diversity3
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.CommunityPost
import com.example.data.model.LeaderboardEntry
import com.example.data.model.PostComment
import com.example.data.model.UserProfile
import com.example.data.network.AniListMedia
import com.example.domain.RankSystem
import com.example.ui.components.AvatarImage
import com.example.ui.components.RankBadge
import com.example.ui.components.RankEmblemIcon
import com.example.ui.theme.AccentPink
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.MythicGold
import com.example.ui.theme.NeonCyan
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.flow.Flow
import kotlin.math.roundToInt

@Composable
fun CommunityScreen(
    activeProfile: UserProfile?,
    postsState: UiState<List<CommunityPost>>,
    leaderboardState: UiState<List<LeaderboardEntry>>,
    availableAnime: List<AniListMedia>,
    followingUids: Set<String>,
    currentUserId: String,
    isAdmin: Boolean,
    observePostLiked: (String) -> Flow<Boolean>,
    observePostComments: (String) -> Flow<List<PostComment>>,
    onCreatePost: (type: String, text: String, anime: AniListMedia?, rating: Int?) -> Unit,
    onDeletePost: (String) -> Unit,
    onToggleLike: (String, Boolean) -> Unit,
    onAddComment: (String, String) -> Unit,
    onDeleteComment: (String, String) -> Unit,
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
                availableAnime = availableAnime,
                currentUserId = currentUserId,
                isAdmin = isAdmin,
                observePostLiked = observePostLiked,
                observePostComments = observePostComments,
                onCreatePost = onCreatePost,
                onDeletePost = onDeletePost,
                onToggleLike = onToggleLike,
                onAddComment = onAddComment,
                onDeleteComment = onDeleteComment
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeedTab(
    activeProfile: UserProfile?,
    postsState: UiState<List<CommunityPost>>,
    availableAnime: List<AniListMedia>,
    currentUserId: String,
    isAdmin: Boolean,
    observePostLiked: (String) -> Flow<Boolean>,
    observePostComments: (String) -> Flow<List<PostComment>>,
    onCreatePost: (type: String, text: String, anime: AniListMedia?, rating: Int?) -> Unit,
    onDeletePost: (String) -> Unit,
    onToggleLike: (String, Boolean) -> Unit,
    onAddComment: (String, String) -> Unit,
    onDeleteComment: (String, String) -> Unit
) {
    var postType by remember { mutableStateOf("text") }
    var postText by remember { mutableStateOf("") }
    var selectedAnimeId by remember { mutableStateOf<Int?>(null) }
    val selectedAnime = remember(availableAnime, selectedAnimeId) {
        availableAnime.firstOrNull { it.id == selectedAnimeId } ?: availableAnime.firstOrNull()
    }
    var animePickerExpanded by remember { mutableStateOf(false) }
    var rating by remember { mutableIntStateOf(9) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Post Composer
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = postType == "text",
                            onClick = { postType = "text" },
                            label = { Text("Text Post") }
                        )
                        FilterChip(
                            selected = postType == "review",
                            onClick = { postType = "review" },
                            label = { Text("Anime Review") },
                            enabled = availableAnime.isNotEmpty()
                        )
                    }

                    if (postType == "review" && availableAnime.isNotEmpty()) {
                        Box {
                            OutlinedButton(
                                onClick = { animePickerExpanded = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = selectedAnime?.displayTitle ?: "Select Anime",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            DropdownMenu(
                                expanded = animePickerExpanded,
                                onDismissRequest = { animePickerExpanded = false }
                            ) {
                                availableAnime.take(25).forEach { media ->
                                    DropdownMenuItem(
                                        text = { Text(media.displayTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        onClick = {
                                            selectedAnimeId = media.id
                                            animePickerExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Score: $rating / 10",
                            style = MaterialTheme.typography.labelLarge,
                            color = MythicGold
                        )
                        Slider(
                            value = rating.toFloat(),
                            onValueChange = { rating = it.roundToInt().coerceIn(1, 10) },
                            valueRange = 1f..10f,
                            steps = 8
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            (1..10).forEach { s ->
                                val selectedScore = rating == s
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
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
                                        .clickable { rating = s },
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
                    }

                    OutlinedTextField(
                        value = postText,
                        onValueChange = { if (it.length <= 2000) postText = it },
                        placeholder = {
                            Text(
                                if (postType == "review") "Share your review of this anime..."
                                else "Share what you're watching with the community..."
                            )
                        },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("feed_composer_input")
                    )

                    Button(
                        onClick = {
                            onCreatePost(
                                postType,
                                postText,
                                if (postType == "review") selectedAnime else null,
                                if (postType == "review") rating else null
                            )
                            postText = ""
                        },
                        enabled = activeProfile != null && postText.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = Color(0xFF0E091E)),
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
                if (postsState.data.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No posts yet. Be the first to post or review an anime!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(postsState.data, key = { it.id }) { post ->
                        PostCard(
                            post = post,
                            currentUserId = currentUserId,
                            isAdmin = isAdmin,
                            likedFlow = remember(post.id) { observePostLiked(post.id) },
                            commentsFlow = remember(post.id) { observePostComments(post.id) },
                            onToggleLike = { currentlyLiked -> onToggleLike(post.id, currentlyLiked) },
                            onDeletePost = { onDeletePost(post.id) },
                            onAddComment = { commentText -> onAddComment(post.id, commentText) },
                            onDeleteComment = { commentId -> onDeleteComment(post.id, commentId) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PostCard(
    post: CommunityPost,
    currentUserId: String,
    isAdmin: Boolean,
    likedFlow: Flow<Boolean>,
    commentsFlow: Flow<List<PostComment>>,
    onToggleLike: (Boolean) -> Unit,
    onDeletePost: () -> Unit,
    onAddComment: (String) -> Unit,
    onDeleteComment: (String) -> Unit
) {
    val isLiked by likedFlow.collectAsStateWithLifecycle(initialValue = false)
    var commentsExpanded by remember { mutableStateOf(false) }
    val comments by commentsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    var commentDraft by remember { mutableStateOf("") }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AvatarImage(
                    photoUrl = post.authorPhotoUrl,
                    displayName = post.authorName,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(post.authorName, style = MaterialTheme.typography.titleSmall)
                        if (post.authorVerified) {
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Rounded.Verified, contentDescription = "Verified", tint = NeonCyan, modifier = Modifier.size(15.dp))
                        }
                    }
                    RankBadge(
                        level = post.authorLevel.toInt(),
                        prestige = post.authorPrestige.toInt(),
                        compact = true
                    )
                }
                if (post.uid == currentUserId || isAdmin) {
                    IconButton(
                        onClick = onDeletePost,
                        modifier = Modifier.testTag("delete_post_${post.id}")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete post", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            if (post.type == "review" && !post.animeTitle.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!post.animeCoverUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = post.animeCoverUrl,
                                contentDescription = post.animeTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(42.dp)
                                    .height(58.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = post.animeTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = AccentViolet,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            post.rating?.let { score ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Star, contentDescription = null, tint = MythicGold, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("$score / 10", style = MaterialTheme.typography.labelMedium, color = MythicGold)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = post.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TextButton(
                    onClick = { onToggleLike(isLiked) },
                    modifier = Modifier.testTag("like_post_${post.id}")
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (isLiked) AccentPink else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "${post.likesCount}",
                        color = if (isLiked) AccentPink else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                TextButton(
                    onClick = { commentsExpanded = !commentsExpanded },
                    modifier = Modifier.testTag("comments_toggle_${post.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChatBubbleOutline,
                        contentDescription = "Comments",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "${post.commentsCount}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(visible = commentsExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    comments.forEach { comment ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RankEmblemIcon(level = comment.authorLevel.toInt(), size = 22.dp)
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(comment.authorName, style = MaterialTheme.typography.labelLarge)
                                    Text(comment.text, style = MaterialTheme.typography.bodySmall)
                                }
                                if (comment.uid == currentUserId || isAdmin) {
                                    IconButton(
                                        onClick = { onDeleteComment(comment.id) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete comment",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = commentDraft,
                            onValueChange = { if (it.length <= 600) commentDraft = it },
                            placeholder = { Text("Write a comment...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                if (commentDraft.isNotBlank()) {
                                    onAddComment(commentDraft)
                                    commentDraft = ""
                                }
                            },
                            enabled = commentDraft.isNotBlank()
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send comment", tint = AccentViolet)
                        }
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
