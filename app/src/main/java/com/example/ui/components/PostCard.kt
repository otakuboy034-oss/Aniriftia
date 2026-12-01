package com.example.ui.components

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.CommunityPost
import com.example.data.model.PostComment
import com.example.data.model.formatRating1
import com.example.ui.theme.AccentPink
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.MythicGold
import com.example.ui.theme.NeonCyan
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
}

private fun formatTimeAgo(ts: Timestamp?): String {
    val seconds = ts?.seconds ?: return "just now"
    val diff = ((System.currentTimeMillis() / 1000L) - seconds).coerceAtLeast(0L)
    return when {
        diff < 60L -> "just now"
        diff < 3600L -> "${diff / 60L}m ago"
        diff < 86400L -> "${diff / 3600L}h ago"
        diff < 2592000L -> "${diff / 86400L}d ago"
        else -> "${diff / 2592000L}mo ago"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostCard(
    post: CommunityPost,
    currentUserId: String,
    isAdmin: Boolean,
    likedFlow: Flow<Boolean>,
    commentsFlow: Flow<List<PostComment>>,
    onToggleLike: (Boolean) -> Unit,
    onDeletePost: () -> Unit,
    onAddComment: (String) -> Unit,
    onDeleteComment: (String) -> Unit,
    hideAnimeBanner: Boolean = false,
    onAnimeBannerClick: ((animeId: Int, title: String, coverUrl: String?) -> Unit)? = null,
    onAuthorClick: ((CommunityPost) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isLiked by likedFlow.collectAsStateWithLifecycle(initialValue = false)
    var commentsExpanded by remember { mutableStateOf(false) }
    val comments by commentsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    var commentDraft by remember { mutableStateOf("") }
    var spoilerRevealed by remember(post.id, post.text, post.spoiler) { mutableStateOf(false) }

    val isReview = post.type == "review"
    val ratings = post.ratings
    val authorClickable = onAuthorClick != null && post.uid.isNotBlank()

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = authorClickable) {
                            onAuthorClick?.invoke(post)
                        }
                        .testTag("post_author_avatar_${post.id}")
                ) {
                    AvatarImage(
                        photoUrl = post.authorPhotoUrl,
                        displayName = post.authorName,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .then(
                                if (authorClickable) {
                                    Modifier.border(1.dp, ElectricBlue.copy(alpha = 0.45f), CircleShape)
                                } else Modifier
                            )
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = authorClickable) {
                                    onAuthorClick?.invoke(post)
                                }
                                .padding(horizontal = 2.dp, vertical = 2.dp)
                                .testTag("post_author_name_${post.id}")
                        ) {
                            Text(
                                text = post.authorName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (post.authorVerified) {
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    Icons.Rounded.Verified,
                                    contentDescription = "Verified",
                                    tint = NeonCyan,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = buildString {
                                append(formatTimeAgo(post.createdAt))
                                if (post.editedAt != null) append(" · edited")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(enabled = authorClickable) {
                                onAuthorClick?.invoke(post)
                            }
                            .padding(vertical = 2.dp)
                            .testTag("post_author_rank_${post.id}")
                    ) {
                        RankBadge(
                            level = post.authorLevel.toInt(),
                            prestige = post.authorPrestige.toInt(),
                            compact = true
                        )
                    }
                }
                if (post.uid == currentUserId || isAdmin) {
                    IconButton(
                        onClick = onDeletePost,
                        modifier = Modifier.testTag("delete_post_${post.id}")
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete post",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (ratings != null) {
                Spacer(Modifier.height(10.dp))
                val overall = post.score ?: ((ratings.story + ratings.sound + ratings.art) / 3.0)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RatingChip(
                        text = "★ ${formatRating1(overall)}",
                        isHighlight = true
                    )
                    RatingChip(text = "Story ${formatRating1(ratings.story)}")
                    RatingChip(text = "Sound ${formatRating1(ratings.sound)}")
                    RatingChip(text = "Art ${formatRating1(ratings.art)}")
                }
            }

            if (post.text.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                if (post.spoiler && !spoilerRevealed) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .border(1.dp, AccentPink.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .clickable { spoilerRevealed = true }
                            .padding(12.dp)
                            .testTag("spoiler_mask_${post.id}")
                    ) {
                        Text(
                            text = post.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 3,
                            modifier = Modifier
                                .blur(8.dp)
                                .alpha(0.14f)
                        )
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Visibility,
                                contentDescription = "Reveal spoiler",
                                tint = AccentPink,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Spoiler · Tap to reveal",
                                style = MaterialTheme.typography.labelMedium,
                                color = AccentPink,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else {
                    Text(
                        text = post.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (isReview && !hideAnimeBanner && !post.animeTitle.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                val targetAnimeId = post.animeId?.toInt()
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = targetAnimeId != null && onAnimeBannerClick != null) {
                            if (targetAnimeId != null) {
                                onAnimeBannerClick?.invoke(
                                    targetAnimeId,
                                    post.animeTitle,
                                    post.animeCoverUrl
                                )
                            }
                        }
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
                            if (ratings == null && post.rating != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = MythicGold,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        "${post.rating} / 10",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MythicGold
                                    )
                                }
                            } else if (post.score != null) {
                                Text(
                                    text = "Overall ★ ${formatRating1(post.score)} / 10",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MythicGold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TextButton(
                    onClick = { onToggleLike(isLiked) },
                    modifier = Modifier.testTag("like_post_${post.id}")
                ) {
                    if (isReview) {
                        Icon(
                            imageVector = if (isLiked) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                            contentDescription = "Helpful",
                            tint = if (isLiked) AccentViolet else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "Helpful (${post.likesCount})",
                            color = if (isLiked) AccentViolet else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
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
                            Icon(
                                Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send comment",
                                tint = AccentViolet
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RatingChip(
    text: String,
    isHighlight: Boolean = false
) {
    Surface(
        color = if (isHighlight) MythicGold.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp),
        modifier = if (isHighlight) Modifier else Modifier.border(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
            RoundedCornerShape(8.dp)
        )
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (isHighlight) MythicGold else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}
