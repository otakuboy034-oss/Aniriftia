package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class WatchStatus(val label: String) {
    WATCHING("Watching"),
    COMPLETED("Completed"),
    PLAN_TO_WATCH("Plan to Watch"),
    ON_HOLD("On Hold"),
    DROPPED("Dropped");

    companion object {
        fun fromRaw(raw: String?): WatchStatus =
            entries.firstOrNull { it.name == raw } ?: WATCHING
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val role: String = "user",
    val banned: Boolean = false,
    val verified: Boolean = false,
    val customTitle: String? = null,
    val animeCount: Long = 0L,
    val episodes: Long = 0L,
    val reviews: Long = 0L,
    val level: Long = 1L,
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
    val photoUrl: String? = null,
    val level: Long = 1L,
    val rankLabel: String = "Warrior III",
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
data class AnimeReview(
    @DocumentId val id: String = "",
    val uid: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String? = null,
    val authorLevel: Long = 1L,
    val authorRankLabel: String = "Warrior III",
    val authorVerified: Boolean = false,
    val animeId: Long = 0L,
    val animeTitle: String = "",
    val animeCoverUrl: String? = null,
    val rating: Long = 8L,
    val body: String = "",
    val publicVisible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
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
