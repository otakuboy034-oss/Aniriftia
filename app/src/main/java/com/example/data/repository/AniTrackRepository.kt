package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.AdminNotice
import com.example.data.model.AnimeReview
import com.example.data.model.CatalogPick
import com.example.data.model.LeaderboardEntry
import com.example.data.model.UserProfile
import com.example.data.model.WatchStatus
import com.example.data.model.WatchlistEntry
import com.example.data.network.AniListApi
import com.example.data.network.AniListMedia
import com.example.data.network.GraphQlRequest
import com.example.domain.RankSystem
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.cancellation.CancellationException

class AniTrackRepository(
    private val db: FirebaseFirestore,
    private val aniListApi: AniListApi = AniListApi.create(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified &&
            user.email?.equals(RankSystem.ADMIN_EMAIL, ignoreCase = true) == true
    }

    // --- AniList Public GraphQL Catalog ---
    suspend fun fetchAnimeList(
        sort: String = "TRENDING_DESC",
        search: String? = null,
        page: Int = 1,
        perPage: Int = 24
    ): Result<List<AniListMedia>> {
        return try {
            val vars = buildMap<String, Any?> {
                put("page", page)
                put("perPage", perPage)
                put("sort", listOf(sort))
                if (!search.isNullOrBlank()) {
                    put("search", search.trim())
                }
            }
            val response = aniListApi.queryAnime(
                GraphQlRequest(query = AniListApi.DISCOVER_QUERY, variables = vars)
            )
            Result.success(response.data?.Page?.media.orEmpty())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("AniListApi", "Failed to fetch AniList catalog", e)
            Result.failure(e)
        }
    }

    // --- Bootstrap User Profile & Public Leaderboard ---
    suspend fun ensureUserProfileAndSync(user: FirebaseUser): Result<UserProfile> {
        val path = "users/${user.uid}"
        return try {
            val uid = user.uid
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            val isAdmin = user.isEmailVerified &&
                user.email?.equals(RankSystem.ADMIN_EMAIL, ignoreCase = true) == true
            val safeName = (user.displayName?.takeIf { it.isNotBlank() } ?: "Otaku").take(80)
            val safeEmail = (user.email ?: "").take(200)
            val safePhoto = user.photoUrl?.toString()?.take(500)

            val profile: UserProfile
            if (!snap.exists()) {
                val createMap = mapOf(
                    "uid" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "photoUrl" to safePhoto,
                    "role" to if (isAdmin) "admin" else "user",
                    "banned" to false,
                    "verified" to isAdmin,
                    "animeCount" to 0L,
                    "episodes" to 0L,
                    "reviews" to 0L,
                    "level" to 1L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userRef.set(createMap).await()
                profile = UserProfile(
                    id = uid,
                    uid = uid,
                    displayName = safeName,
                    email = safeEmail,
                    photoUrl = safePhoto,
                    role = if (isAdmin) "admin" else "user",
                    banned = false,
                    verified = isAdmin,
                    animeCount = 0L,
                    episodes = 0L,
                    reviews = 0L,
                    level = 1L
                )
            } else {
                val existing = snap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfile(id = uid, uid = uid, displayName = safeName, email = safeEmail)

                val patch = mutableMapOf<String, Any?>(
                    "displayName" to safeName,
                    "photoUrl" to safePhoto,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (isAdmin && existing.role != "admin") {
                    patch["role"] = "admin"
                    patch["verified"] = true
                }
                userRef.update(patch.filterValues { it != null }).await()
                profile = existing.copy(
                    displayName = safeName,
                    photoUrl = safePhoto,
                    role = if (isAdmin) "admin" else existing.role,
                    verified = if (isAdmin) true else existing.verified
                )
            }

            syncLeaderboardEntry(profile)
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun syncLeaderboardEntry(profile: UserProfile) {
        val lbPath = "leaderboard/${profile.uid}"
        try {
            val lbRef = db.collection("leaderboard").document(profile.uid)
            val snap = lbRef.get().await()
            val rankLabel = RankSystem.getRank(profile.level.toInt()).label.take(40)
            val isAdmin = isCurrentUserAdmin()
            if (!snap.exists()) {
                val payload = mapOf(
                    "uid" to profile.uid,
                    "displayName" to profile.displayName.ifBlank { "Otaku" }.take(80),
                    "photoUrl" to profile.photoUrl?.take(500),
                    "level" to profile.level.coerceIn(1L, 1000L),
                    "rankLabel" to rankLabel,
                    "animeCount" to profile.animeCount.coerceAtLeast(0L),
                    "episodes" to profile.episodes.coerceAtLeast(0L),
                    "reviews" to profile.reviews.coerceAtLeast(0L),
                    "verified" to if (isAdmin) profile.verified else false,
                    "customTitle" to profile.customTitle?.take(50),
                    "publicVisible" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                lbRef.set(payload).await()
            } else {
                val updatePayload = mapOf(
                    "displayName" to profile.displayName.ifBlank { "Otaku" }.take(80),
                    "photoUrl" to profile.photoUrl?.take(500),
                    "level" to profile.level.coerceIn(1L, 1000L),
                    "rankLabel" to rankLabel,
                    "animeCount" to profile.animeCount.coerceAtLeast(0L),
                    "episodes" to profile.episodes.coerceAtLeast(0L),
                    "reviews" to profile.reviews.coerceAtLeast(0L),
                    "customTitle" to profile.customTitle?.take(50),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                lbRef.update(updatePayload).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, lbPath)
        }
    }

    // --- Real-Time Observations ---
    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeWatchlist(userId: String): Flow<List<WatchlistEntry>> = flow {
        val path = "users/$userId/watchlist"
        emitAll(
            db.collection("users").document(userId).collection("watchlist")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WatchlistEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeLeaderboard(userId: String): Flow<List<LeaderboardEntry>> = flow {
        val path = "leaderboard"
        emitAll(
            db.collection("leaderboard")
                .whereEqualTo("publicVisible", true)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<LeaderboardEntry> { it.level }
                            .thenByDescending { it.episodes }
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeReviews(userId: String): Flow<List<AnimeReview>> = flow {
        val path = "reviews"
        emitAll(
            db.collection("reviews")
                .whereEqualTo("publicVisible", true)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AnimeReview::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeNotices(userId: String): Flow<List<AdminNotice>> = flow {
        val path = "notices"
        emitAll(
            db.collection("notices")
                .whereEqualTo("active", true)
                .limit(20)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AdminNotice::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeCatalogPicks(userId: String): Flow<List<CatalogPick>> = flow {
        val path = "catalog"
        emitAll(
            db.collection("catalog")
                .whereEqualTo("active", true)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CatalogPick::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeAllUsersForAdmin(userId: String): Flow<List<UserProfile>> = flow {
        val path = "users"
        emitAll(
            db.collection("users")
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.level }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    private fun handleFlowError(
        error: Throwable,
        op: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(toLog, op, path)
        }
    }

    // --- Watchlist & Stats Sync ---
    suspend fun upsertWatchlistItem(
        animeId: Int,
        title: String,
        coverUrl: String?,
        status: WatchStatus,
        episodesWatched: Int,
        totalEpisodes: Int,
        score: Int,
        genres: List<String>
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val docPath = "users/$uid/watchlist/$animeId"
        return try {
            val activeUid = requireUserId()
            require(animeId >= 1) { "Anime ID must be >= 1" }
            val safeTitle = title.trim().ifBlank { "Untitled Anime" }.take(200)
            val safeEpisodes = episodesWatched.coerceIn(0, 5000)
            val safeTotal = totalEpisodes.coerceIn(0, 5000)
            val safeScore = score.coerceIn(0, 10)
            val safeGenres = genres.take(10)

            val docRef = db.collection("users").document(activeUid)
                .collection("watchlist").document(animeId.toString())
            val existing = docRef.get().await()

            if (!existing.exists()) {
                val createMap = mapOf(
                    "userId" to activeUid,
                    "animeId" to animeId.toLong(),
                    "title" to safeTitle,
                    "coverUrl" to coverUrl?.take(500),
                    "status" to status.name,
                    "episodesWatched" to safeEpisodes.toLong(),
                    "totalEpisodes" to safeTotal.toLong(),
                    "score" to safeScore.toLong(),
                    "genres" to safeGenres,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createMap).await()
            } else {
                val updateMap = mapOf(
                    "title" to safeTitle,
                    "coverUrl" to coverUrl?.take(500),
                    "status" to status.name,
                    "episodesWatched" to safeEpisodes.toLong(),
                    "totalEpisodes" to safeTotal.toLong(),
                    "score" to safeScore.toLong(),
                    "genres" to safeGenres,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updateMap).await()
            }

            recalculateAndSyncStats(activeUid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun removeWatchlistItem(animeId: Int): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val docPath = "users/$uid/watchlist/$animeId"
        return try {
            val activeUid = requireUserId()
            db.collection("users").document(activeUid)
                .collection("watchlist").document(animeId.toString())
                .delete()
                .await()
            recalculateAndSyncStats(activeUid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun recalculateAndSyncStats(uid: String, reviewsDelta: Int = 0) {
        val watchlistSnap = db.collection("users").document(uid)
            .collection("watchlist").get().await()
        val entries = watchlistSnap.toObjects(
            WatchlistEntry::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        )
        val animeCount = entries.size
        val episodesSum = entries.sumOf { it.episodesWatched.toInt().coerceAtLeast(0) }

        val userRef = db.collection("users").document(uid)
        val userSnap = userRef.get().await()
        val currentProfile = userSnap.toObject(
            UserProfile::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        ) ?: return

        val newReviews = (currentProfile.reviews.toInt() + reviewsDelta).coerceAtLeast(0)
        val newLevel = RankSystem.computeLevel(animeCount, episodesSum, newReviews)

        userRef.update(
            mapOf(
                "animeCount" to animeCount.toLong(),
                "episodes" to episodesSum.toLong(),
                "reviews" to newReviews.toLong(),
                "level" to newLevel.toLong(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val updatedProfile = currentProfile.copy(
            animeCount = animeCount.toLong(),
            episodes = episodesSum.toLong(),
            reviews = newReviews.toLong(),
            level = newLevel.toLong()
        )
        syncLeaderboardEntry(updatedProfile)
    }

    // --- Community Reviews ---
    suspend fun postReview(
        profile: UserProfile,
        animeId: Int,
        animeTitle: String,
        animeCoverUrl: String?,
        rating: Int,
        body: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val docRef = db.collection("reviews").document()
        val docPath = "reviews/${docRef.id}"
        return try {
            val activeUid = requireUserId()
            require(!profile.banned) { "Your account is currently suspended from posting reviews." }
            val trimmedBody = body.trim()
            require(trimmedBody.length in 5..2000) { "Review must be between 5 and 2000 characters." }
            val safeRating = rating.coerceIn(1, 10)
            val safeRankLabel = RankSystem.getRank(profile.level.toInt()).label.take(40)

            val payload = mapOf(
                "uid" to activeUid,
                "authorName" to profile.displayName.ifBlank { "Otaku" }.take(80),
                "authorPhotoUrl" to profile.photoUrl?.take(500),
                "authorLevel" to profile.level.coerceIn(1L, 1000L),
                "authorRankLabel" to safeRankLabel,
                "authorVerified" to if (isCurrentUserAdmin()) profile.verified else false,
                "animeId" to animeId.toLong(),
                "animeTitle" to animeTitle.trim().ifBlank { "Anime" }.take(200),
                "animeCoverUrl" to animeCoverUrl?.take(500),
                "rating" to safeRating.toLong(),
                "body" to trimmedBody,
                "publicVisible" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            recalculateAndSyncStats(activeUid, reviewsDelta = 1)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteReview(reviewId: String): Result<Unit> {
        val docPath = "reviews/$reviewId"
        return try {
            val activeUid = requireUserId()
            require(reviewId.isNotBlank()) { "Review ID cannot be blank" }
            db.collection("reviews").document(reviewId).delete().await()
            recalculateAndSyncStats(activeUid, reviewsDelta = 0)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Profile Custom Title ---
    suspend fun updateCustomTitle(customTitle: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val docPath = "users/$uid"
        return try {
            val activeUid = requireUserId()
            val cleaned = customTitle.trim().take(50)
            db.collection("users").document(activeUid).update(
                mapOf(
                    "customTitle" to cleaned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("leaderboard").document(activeUid).update(
                mapOf(
                    "customTitle" to cleaned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Admin Actions (lawlie147@gmail.com only) ---
    suspend fun postAdminNotice(title: String, message: String): Result<Unit> {
        val docRef = db.collection("notices").document()
        val docPath = "notices/${docRef.id}"
        return try {
            requireUserId()
            require(isCurrentUserAdmin()) { "Admin privileges required." }
            val safeTitle = title.trim().take(120)
            val safeMessage = message.trim().take(1000)
            require(safeTitle.isNotEmpty() && safeMessage.isNotEmpty()) {
                "Title and message are required."
            }
            val payload = mapOf(
                "title" to safeTitle,
                "message" to safeMessage,
                "authorEmail" to (auth.currentUser?.email ?: RankSystem.ADMIN_EMAIL).take(200),
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAdminNotice(noticeId: String): Result<Unit> {
        val docPath = "notices/$noticeId"
        return try {
            requireUserId()
            require(isCurrentUserAdmin()) { "Admin privileges required." }
            db.collection("notices").document(noticeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun postCatalogPick(
        animeId: Int,
        title: String,
        coverUrl: String?,
        channelName: String,
        officialUrl: String,
        badgeNote: String
    ): Result<Unit> {
        val docRef = db.collection("catalog").document()
        val docPath = "catalog/${docRef.id}"
        return try {
            requireUserId()
            require(isCurrentUserAdmin()) { "Admin privileges required." }
            val safeUrl = officialUrl.trim()
            require(safeUrl.startsWith("https://")) { "Official legal link must start with https://" }
            val payload = mapOf(
                "animeId" to animeId.coerceAtLeast(1).toLong(),
                "title" to title.trim().take(200),
                "coverUrl" to coverUrl?.takeIf { it.isNotBlank() }?.take(500),
                "channelName" to channelName.trim().take(80),
                "officialUrl" to safeUrl.take(500),
                "badgeNote" to badgeNote.trim().ifBlank { "Official Stream" }.take(80),
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCatalogPick(pickId: String): Result<Unit> {
        val docPath = "catalog/$pickId"
        return try {
            requireUserId()
            require(isCurrentUserAdmin()) { "Admin privileges required." }
            db.collection("catalog").document(pickId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateUserStatus(
        targetUid: String,
        verified: Boolean,
        banned: Boolean
    ): Result<Unit> {
        val docPath = "users/$targetUid"
        return try {
            requireUserId()
            require(isCurrentUserAdmin()) { "Admin privileges required." }
            db.collection("users").document(targetUid).update(
                mapOf(
                    "verified" to verified,
                    "banned" to banned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val lbRef = db.collection("leaderboard").document(targetUid)
            if (lbRef.get().await().exists()) {
                lbRef.update(
                    mapOf(
                        "verified" to verified,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
