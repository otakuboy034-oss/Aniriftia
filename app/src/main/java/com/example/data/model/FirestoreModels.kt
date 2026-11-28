package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class WatchStatus(val label: String) {
    WATCHING("Watching"),
    COMPLETED("Completed"),
    ON_HOLD("On Hold"),
    PLANNING("Planning"),
    DROPPED("Dropped");

    companion object {
        fun fromRaw(raw: String?): WatchStatus = when (raw) {
            "PLAN_TO_WATCH" -> PLANNING
            else -> entries.firstOrNull { it.name == raw } ?: WATCHING
        }
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val usernameKey: String? = null,
    val nameSet: Boolean = false,
    val photoUrl: String? = null,
    val bio: String = "",
    val role: String = "user",
    val banned: Boolean = false,
    val verified: Boolean = false,
    val customTitle: String? = null,
    val animeCount: Long = 0L,
    val episodes: Long = 0L,
    val reviews: Long = 0L,
    val level: Long = 1L,
    val prestige: Long = 0L,
    val rankVersion: Long = 0L,
    val lastNotifiedLevel: Long = 0L,
    val lastNotifiedRank: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isAdminRole: Boolean
        get() = role == "admin"
}

@Keep
@IgnoreExtraProperties
data class WatchlistEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val animeId: Long = 0L,
    val title: String = "",
    val coverUrl: String? = null,
    val status: String = WatchStatus.WATCHING.name,
    val episodesWatched: Long = 0L,
    val totalEpisodes: Long = 0L,
    val score: Long = 0L,
    val genres: List<String> = emptyList(),
    val publicVisible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val watchStatus: WatchStatus
        get() = WatchStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val usernameKey: String? = null,
    val nameSet: Boolean = false,
    val photoUrl: String? = null,
    val bio: String = "",
    val level: Long = 1L,
    val prestige: Long = 0L,
    val rankLabel: String = "NEWBIE I",
    val animeCount: Long = 0L,
    val episodes: Long = 0L,
    val reviews: Long = 0L,
    val verified: Boolean = false,
    val customTitle: String? = null,
    val publicVisible: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FavoriteCharacter(
    @DocumentId val id: String = "",
    val userId: String = "",
    val charId: Long = 0L,
    val name: String = "",
    val imageUrl: String? = null,
    val animeId: Long = 0L,
    val animeTitle: String = "",
    val role: String = "Main",
    val publicVisible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowerEntry(
    @DocumentId val id: String = "",
    val followerUid: String = "",
    val followerName: String = "",
    val followerPhotoUrl: String? = null,
    val followerLevel: Long = 0L,
    val followerPrestige: Long = 0L,
    val targetUid: String = "",
    val publicVisible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowingEntry(
    @DocumentId val id: String = "",
    val targetUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityPost(
    @DocumentId val id: String = "",
    val uid: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String? = null,
    val authorLevel: Long = 1L,
    val authorPrestige: Long = 0L,
    val authorRankLabel: String = "NEWBIE I",
    val authorVerified: Boolean = false,
    val type: String = "text", // "text" or "review"
    val text: String = "",
    val animeId: Long? = null,
    val animeTitle: String? = null,
    val animeCoverUrl: String? = null,
    val rating: Long? = null,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val publicVisible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostLike(
    @DocumentId val id: String = "",
    val uid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostComment(
    @DocumentId val id: String = "",
    val uid: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String? = null,
    val authorLevel: Long = 0L,
    val authorPrestige: Long = 0L,
    val authorVerified: Boolean = false,
    val text: String = "",
    val publicVisible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminNotice(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val authorEmail: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CatalogPick(
    @DocumentId val id: String = "",
    val animeId: Long = 0L,
    val title: String = "",
    val coverUrl: String? = null,
    val channelName: String = "",
    val officialUrl: String = "",
    val badgeNote: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppConfig(
    @DocumentId val id: String = "",
    val latestVersion: String = "",
    val notes: String = "",
    val publishedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)
