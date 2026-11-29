package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class WatchStatus(
    val label: String,
    val shortCode: String,
    val statusKey: String
) {
    WATCHING("Watching", "w", "watching"),
    COMPLETED("Completed", "c", "completed"),
    ON_HOLD("On Hold", "o", "on_hold"),
    PLANNING("Planning", "p", "planning"),
    DROPPED("Dropped", "d", "dropped");

    fun toCode(): String = shortCode

    companion object {
        fun fromRaw(raw: String?): WatchStatus = when (raw) {
            "PLAN_TO_WATCH" -> PLANNING
            else -> entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.statusKey.equals(raw, ignoreCase = true) } ?: WATCHING
        }

        fun fromCode(code: String?): WatchStatus? =
            entries.firstOrNull { it.shortCode == code }
    }
}

@Keep
@IgnoreExtraProperties
data class FavoriteAnime(
    val id: Long = 0L,
    val title: String = "",
    val poster: String? = null
)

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
    val idx: Map<String, String> = emptyMap(),
    val statusCnt: Map<String, Long> = emptyMap(),
    val genreCnt: Map<String, Long> = emptyMap(),
    val favAnime: List<FavoriteAnime> = emptyList(),
    val statsMigrated: Boolean = false,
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
    val statusCnt: Map<String, Long> = emptyMap(),
    val genreCnt: Map<String, Long> = emptyMap(),
    val favAnime: List<FavoriteAnime> = emptyList(),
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
data class ReviewRatings(
    val story: Double = 0.0,
    val sound: Double = 0.0,
    val art: Double = 0.0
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
    val ratings: ReviewRatings? = null,
    val score: Double? = null,
    val spoiler: Boolean = false,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val publicVisible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @ServerTimestamp val editedAt: Timestamp? = null
)

fun formatRating1(value: Double): String {
    val rounded = (kotlin.math.round(value * 10.0) / 10.0)
    val asInt = rounded.toInt()
    return if (rounded == asInt.toDouble()) asInt.toString() else String.format(java.util.Locale.US, "%.1f", rounded)
}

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
