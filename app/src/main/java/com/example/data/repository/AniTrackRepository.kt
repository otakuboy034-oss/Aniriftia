package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.AdminNotice
import com.example.data.model.AppConfig
import com.example.data.model.CatalogPick
import com.example.data.model.CommunityPost
import com.example.data.model.FavoriteCharacter
import com.example.data.model.FollowerEntry
import com.example.data.model.FollowingEntry
import com.example.data.model.LeaderboardEntry
import com.example.data.model.PostComment
import com.example.data.model.UserProfile
import com.example.data.model.WatchStatus
import com.example.data.model.WatchlistEntry
import com.example.data.network.AniListApi
import com.example.data.network.AniListCoverImage
import com.example.data.network.AniListMedia
import com.example.data.network.AniListTitle
import com.example.data.network.AnimeCharacterItem
import com.example.data.network.GraphQlRequest
import com.example.data.network.JikanApi
import com.example.domain.RankSystem
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import retrofit2.HttpException
import kotlin.coroutines.cancellation.CancellationException

class UsernameTakenException(message: String) : Exception(message)

data class SessionBootstrapResult(
    val profile: UserProfile,
    val isNewUser: Boolean
)

class AniTrackRepository(
    private val db: FirebaseFirestore,
    private val jikanApi: JikanApi = JikanApi.create(),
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

    private fun sanitizeAvatarUrl(url: String?): String? {
        val trimmed = url?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return when {
            trimmed.startsWith("data:image/") && trimmed.length <= 60_000 -> trimmed
            !trimmed.startsWith("data:") && trimmed.length <= 500 -> trimmed
            else -> null
        }
    }

    private suspend fun <T> jikanWithRetry(tries: Int = 3, block: suspend () -> T): T {
        var lastError: Exception? = null
        for (attempt in 1..tries) {
            try {
                return block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                if (e.code() == 429 && attempt < tries) {
                    lastError = e
                    delay(1000L * attempt)
                } else {
                    throw e
                }
            }
        }
        throw lastError ?: IllegalStateException("Jikan rate limit")
    }

    // --- Public Anime Catalog (Jikan v4 primary with 429 retry, AniList GraphQL & offline fallback) ---
    suspend fun fetchTopAnime(filter: String? = null, limit: Int = 25): Result<List<AniListMedia>> {
        return try {
            val jikanRes = jikanWithRetry {
                jikanApi.getTopAnime(filter = filter, limit = limit)
            }.data
                .map { it.toAniListMedia() }
                .filter { it.id > 0 }
            if (jikanRes.isNotEmpty()) {
                Result.success(jikanRes)
            } else {
                fetchAniListFallback(
                    sort = if (filter == "airing") "TRENDING_DESC" else "SCORE_DESC",
                    search = null,
                    perPage = limit
                ).recoverCatching { OFFLINE_FALLBACK_CATALOG }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Jikan fetchTopAnime failed, falling back to AniList", e)
            fetchAniListFallback(
                sort = if (filter == "airing") "TRENDING_DESC" else "SCORE_DESC",
                search = null,
                perPage = limit
            ).recoverCatching { OFFLINE_FALLBACK_CATALOG }
        }
    }

    suspend fun fetchSeasonalAnime(limit: Int = 20): Result<List<AniListMedia>> {
        return try {
            val jikanRes = jikanWithRetry {
                jikanApi.getSeasonalNow(limit = limit)
            }.data
                .map { it.toAniListMedia() }
                .filter { it.id > 0 }
            if (jikanRes.isNotEmpty()) {
                Result.success(jikanRes)
            } else {
                fetchAniListFallback(sort = "TRENDING_DESC", search = null, perPage = limit)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Jikan fetchSeasonalAnime failed, falling back to AniList", e)
            fetchAniListFallback(sort = "TRENDING_DESC", search = null, perPage = limit)
        }
    }

    suspend fun searchAnime(query: String, limit: Int = 25): Result<List<AniListMedia>> {
        val clean = query.trim()
        return try {
            val jikanRes = jikanWithRetry {
                jikanApi.searchAnime(
                    query = clean.ifBlank { null },
                    orderBy = if (clean.isBlank()) "popularity" else "members",
                    sort = if (clean.isBlank()) "asc" else "desc",
                    limit = limit
                )
            }.data.map { it.toAniListMedia() }.filter { it.id > 0 }
            if (jikanRes.isNotEmpty()) {
                Result.success(jikanRes)
            } else {
                fetchAniListFallback(sort = "POPULARITY_DESC", search = clean.ifBlank { null }, perPage = limit)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Jikan searchAnime failed, falling back to AniList", e)
            fetchAniListFallback(sort = "POPULARITY_DESC", search = clean.ifBlank { null }, perPage = limit)
        }
    }

    suspend fun fetchAnimeById(animeId: Int): Result<AniListMedia> {
        return try {
            val dto = jikanWithRetry { jikanApi.getAnimeById(animeId) }.data
            val media = dto?.toAniListMedia()?.takeIf { it.id > 0 }
            if (media != null) {
                Result.success(media)
            } else {
                OFFLINE_FALLBACK_CATALOG.firstOrNull { it.id == animeId }
                    ?.let { Result.success(it) }
                    ?: Result.failure(NoSuchElementException("Anime $animeId not found"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            OFFLINE_FALLBACK_CATALOG.firstOrNull { it.id == animeId }
                ?.let { Result.success(it) }
                ?: Result.failure(e)
        }
    }

    suspend fun fetchAnimeCharacters(animeId: Int): Result<List<AnimeCharacterItem>> {
        return try {
            val chars = jikanWithRetry { jikanApi.getAnimeCharacters(animeId) }.data
                .mapNotNull { wrapper ->
                    val info = wrapper.character ?: return@mapNotNull null
                    if (info.malId <= 0 || info.name.isNullOrBlank()) return@mapNotNull null
                    AnimeCharacterItem(
                        charId = info.malId,
                        name = info.name,
                        role = wrapper.role ?: "Supporting",
                        imageUrl = info.images?.jpg?.imageUrl ?: info.images?.webp?.imageUrl,
                        favorites = wrapper.favorites
                    )
                }
                .sortedWith(
                    compareByDescending<AnimeCharacterItem> { it.role.equals("Main", ignoreCase = true) }
                        .thenByDescending { it.favorites }
                )
                .take(18)
            Result.success(chars)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load characters for anime $animeId", e)
            Result.failure(e)
        }
    }

    private suspend fun fetchAniListFallback(
        sort: String,
        search: String?,
        perPage: Int
    ): Result<List<AniListMedia>> {
        return try {
            val vars = buildMap<String, Any?> {
                put("page", 1)
                put("perPage", perPage)
                put("sort", listOf(sort))
                if (!search.isNullOrBlank()) put("search", search)
            }
            val response = aniListApi.queryAnime(
                GraphQlRequest(query = AniListApi.DISCOVER_QUERY, variables = vars)
            )
            Result.success(response.data?.Page?.media.orEmpty())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Bootstrap User Profile & Public Leaderboard (No Gmail PII stored in Firestore) ---
    suspend fun ensureUserProfileAndSync(user: FirebaseUser): Result<SessionBootstrapResult> {
        val path = "users/${user.uid}"
        return try {
            val uid = user.uid
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            val isAdmin = user.isEmailVerified &&
                user.email?.equals(RankSystem.ADMIN_EMAIL, ignoreCase = true) == true
            val safeName = RankSystem.normalizeDisplayName(
                user.displayName?.takeIf { it.isNotBlank() } ?: "Otaku"
            ).ifBlank { "Otaku" }.take(24)
            val safePhoto = sanitizeAvatarUrl(user.photoUrl?.toString())

            val isNewUser: Boolean
            val profile: UserProfile
            if (!snap.exists()) {
                isNewUser = true
                val initialRank = RankSystem.getRank(1).id
                val createMap = mapOf(
                    "uid" to uid,
                    "displayName" to safeName,
                    "nameSet" to false,
                    "photoUrl" to safePhoto,
                    "bio" to "",
                    "role" to if (isAdmin) "admin" else "user",
                    "banned" to false,
                    "verified" to isAdmin,
                    "animeCount" to 0L,
                    "episodes" to 0L,
                    "reviews" to 0L,
                    "level" to 1L,
                    "prestige" to 0L,
                    "rankVersion" to RankSystem.RANK_VERSION.toLong(),
                    "lastNotifiedLevel" to 1L,
                    "lastNotifiedRank" to initialRank,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userRef.set(createMap).await()
                profile = UserProfile(
                    id = uid,
                    uid = uid,
                    displayName = safeName,
                    usernameKey = null,
                    nameSet = false,
                    photoUrl = safePhoto,
                    bio = "",
                    role = if (isAdmin) "admin" else "user",
                    banned = false,
                    verified = isAdmin,
                    animeCount = 0L,
                    episodes = 0L,
                    reviews = 0L,
                    level = 1L,
                    prestige = 0L,
                    rankVersion = RankSystem.RANK_VERSION.toLong(),
                    lastNotifiedLevel = 1L,
                    lastNotifiedRank = initialRank
                )
            } else {
                isNewUser = false
                val existing = snap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfile(id = uid, uid = uid, displayName = safeName)

                val computedLevel = RankSystem.levelFrom(existing.animeCount.toInt()).toLong()
                val computedPrestige = RankSystem.prestigeOf(existing.animeCount.toInt()).toLong()
                val resolvedName = existing.displayName.ifBlank { safeName }
                val resolvedPhoto = sanitizeAvatarUrl(existing.photoUrl) ?: safePhoto
                val patch = mutableMapOf<String, Any?>(
                    "displayName" to resolvedName,
                    "photoUrl" to resolvedPhoto,
                    "level" to computedLevel,
                    "prestige" to computedPrestige,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (snap.contains("email")) {
                    // Scrub any legacy Gmail field from user documents
                    patch["email"] = FieldValue.delete()
                }
                if (isAdmin && existing.role != "admin") {
                    patch["role"] = "admin"
                    patch["verified"] = true
                }
                userRef.update(patch.filterValues { it != null }).await()
                profile = existing.copy(
                    displayName = resolvedName,
                    photoUrl = resolvedPhoto,
                    level = computedLevel,
                    prestige = computedPrestige,
                    role = if (isAdmin) "admin" else existing.role,
                    verified = if (isAdmin) true else existing.verified
                )
            }

            syncLeaderboardEntry(profile)
            Result.success(SessionBootstrapResult(profile = profile, isNewUser = isNewUser))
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
            val safeLevel = profile.level.coerceIn(1L, RankSystem.MAX_LEVEL.toLong())
            val safePrestige = profile.prestige.coerceIn(0L, 1000L)
            val rankLabel = RankSystem.getRank(safeLevel.toInt()).label.take(40)
            val isAdmin = isCurrentUserAdmin()
            if (!snap.exists()) {
                val payload = mapOf(
                    "uid" to profile.uid,
                    "displayName" to profile.displayName.ifBlank { "Otaku" }.take(80),
                    "usernameKey" to profile.usernameKey?.take(24),
                    "nameSet" to profile.nameSet,
                    "photoUrl" to sanitizeAvatarUrl(profile.photoUrl),
                    "bio" to profile.bio.take(300),
                    "level" to safeLevel,
                    "prestige" to safePrestige,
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
                    "usernameKey" to profile.usernameKey?.take(24),
                    "nameSet" to profile.nameSet,
                    "photoUrl" to sanitizeAvatarUrl(profile.photoUrl),
                    "bio" to profile.bio.take(300),
                    "level" to safeLevel,
                    "prestige" to safePrestige,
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

    fun observePublicWatchlist(targetUid: String, currentUid: String): Flow<List<WatchlistEntry>> = flow {
        val path = "leaderboard/$targetUid/watchlist"
        emitAll(
            db.collection("leaderboard").document(targetUid).collection("watchlist")
                .whereEqualTo("publicVisible", true)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WatchlistEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, currentUid)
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
                        compareByDescending<LeaderboardEntry> { it.prestige }
                            .thenByDescending { it.level }
                            .thenByDescending { it.animeCount }
                            .thenByDescending { it.episodes }
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observePosts(userId: String): Flow<List<CommunityPost>> = flow {
        val path = "posts"
        emitAll(
            db.collection("posts")
                .whereEqualTo("publicVisible", true)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CommunityPost::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observePostLike(postId: String, userId: String): Flow<Boolean> = flow {
        val path = "posts/$postId/likes/$userId"
        emitAll(
            db.collection("posts").document(postId).collection("likes").document(userId)
                .snapshots()
                .map { it.exists() }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observePostComments(postId: String, userId: String): Flow<List<PostComment>> = flow {
        val path = "posts/$postId/comments"
        emitAll(
            db.collection("posts").document(postId).collection("comments")
                .whereEqualTo("publicVisible", true)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PostComment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeFavorites(targetUid: String, currentUid: String): Flow<List<FavoriteCharacter>> = flow {
        val path = "leaderboard/$targetUid/favorites"
        emitAll(
            db.collection("leaderboard").document(targetUid).collection("favorites")
                .whereEqualTo("publicVisible", true)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FavoriteCharacter::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, currentUid)
                    throw error
                }
        )
    }

    fun observeFollowers(targetUid: String, currentUid: String): Flow<List<FollowerEntry>> = flow {
        val path = "leaderboard/$targetUid/followers"
        emitAll(
            db.collection("leaderboard").document(targetUid).collection("followers")
                .whereEqualTo("publicVisible", true)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FollowerEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, currentUid)
                    throw error
                }
        )
    }

    fun observeFollowing(userId: String): Flow<Set<String>> = flow {
        val path = "users/$userId/following"
        emitAll(
            db.collection("users").document(userId).collection("following")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FollowingEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.targetUid.ifBlank { it.id } }.toSet()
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

    fun observeAppConfig(userId: String): Flow<AppConfig?> = flow {
        val path = "config/app"
        emitAll(
            db.collection("config").document("app")
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        AppConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, userId)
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
                    ).sortedWith(
                        compareByDescending<UserProfile> { it.prestige }
                            .thenByDescending { it.level }
                            .thenByDescending { it.animeCount }
                    )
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

            val privateRef = db.collection("users").document(activeUid)
                .collection("watchlist").document(animeId.toString())
            val publicRef = db.collection("leaderboard").document(activeUid)
                .collection("watchlist").document(animeId.toString())
            val existing = privateRef.get().await()
            val publicExisting = publicRef.get().await()

            val batch = db.batch()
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
                    "publicVisible" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(privateRef, createMap)
                batch.set(publicRef, createMap)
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
                batch.update(privateRef, updateMap)
                if (publicExisting.exists()) {
                    batch.update(publicRef, updateMap)
                } else {
                    val createPublicMap = mapOf(
                        "userId" to activeUid,
                        "animeId" to animeId.toLong(),
                        "title" to safeTitle,
                        "coverUrl" to coverUrl?.take(500),
                        "status" to status.name,
                        "episodesWatched" to safeEpisodes.toLong(),
                        "totalEpisodes" to safeTotal.toLong(),
                        "score" to safeScore.toLong(),
                        "genres" to safeGenres,
                        "publicVisible" to true,
                        "createdAt" to (existing.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    batch.set(publicRef, createPublicMap)
                }
            }
            batch.commit().await()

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
            val batch = db.batch()
            batch.delete(
                db.collection("users").document(activeUid)
                    .collection("watchlist").document(animeId.toString())
            )
            batch.delete(
                db.collection("leaderboard").document(activeUid)
                    .collection("watchlist").document(animeId.toString())
            )
            batch.commit().await()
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
        val animeCount = entries.count { it.watchStatus == WatchStatus.COMPLETED }
        val episodesSum = entries.sumOf { it.episodesWatched.toInt().coerceAtLeast(0) }

        val userRef = db.collection("users").document(uid)
        val userSnap = userRef.get().await()
        val currentProfile = userSnap.toObject(
            UserProfile::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        ) ?: return

        val newReviews = (currentProfile.reviews.toInt() + reviewsDelta).coerceAtLeast(0)
        val newLevel = RankSystem.levelFrom(animeCount)
        val newPrestige = RankSystem.prestigeOf(animeCount)

        userRef.update(
            mapOf(
                "animeCount" to animeCount.toLong(),
                "episodes" to episodesSum.toLong(),
                "reviews" to newReviews.toLong(),
                "level" to newLevel.toLong(),
                "prestige" to newPrestige.toLong(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val updatedProfile = currentProfile.copy(
            animeCount = animeCount.toLong(),
            episodes = episodesSum.toLong(),
            reviews = newReviews.toLong(),
            level = newLevel.toLong(),
            prestige = newPrestige.toLong()
        )
        syncLeaderboardEntry(updatedProfile)
    }

    suspend fun saveRankNotificationState(
        rankVersion: Int,
        lastNotifiedLevel: Int,
        lastNotifiedRank: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val docPath = "users/$uid"
        return try {
            val activeUid = requireUserId()
            db.collection("users").document(activeUid).update(
                mapOf(
                    "rankVersion" to rankVersion.coerceIn(0, 1000).toLong(),
                    "lastNotifiedLevel" to lastNotifiedLevel.coerceIn(0, RankSystem.MAX_LEVEL).toLong(),
                    "lastNotifiedRank" to lastNotifiedRank.take(40),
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

    // --- Favorite Characters ---
    suspend fun toggleFavoriteCharacter(
        character: AnimeCharacterItem,
        animeId: Int,
        animeTitle: String,
        currentlyFavorited: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val docPath = "leaderboard/$uid/favorites/${character.charId}"
        return try {
            val activeUid = requireUserId()
            val ref = db.collection("leaderboard").document(activeUid)
                .collection("favorites").document(character.charId.toString())
            if (currentlyFavorited) {
                ref.delete().await()
            } else {
                val payload = mapOf(
                    "userId" to activeUid,
                    "charId" to character.charId.toLong(),
                    "name" to character.name.take(120),
                    "imageUrl" to character.imageUrl?.take(500),
                    "animeId" to animeId.coerceAtLeast(1).toLong(),
                    "animeTitle" to animeTitle.ifBlank { "Anime" }.take(200),
                    "role" to character.role.take(40),
                    "publicVisible" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Follow / Unfollow Public Users ---
    suspend fun toggleFollowUser(
        targetUid: String,
        myProfile: UserProfile,
        currentlyFollowing: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val docPath = "leaderboard/$targetUid/followers/$uid"
        return try {
            val activeUid = requireUserId()
            require(targetUid != activeUid) { "You cannot follow yourself." }
            val followerRef = db.collection("leaderboard").document(targetUid)
                .collection("followers").document(activeUid)
            val followingRef = db.collection("users").document(activeUid)
                .collection("following").document(targetUid)

            val batch = db.batch()
            if (currentlyFollowing) {
                batch.delete(followerRef)
                batch.delete(followingRef)
            } else {
                val followerMap = mapOf(
                    "followerUid" to activeUid,
                    "followerName" to myProfile.displayName.ifBlank { "Otaku" }.take(80),
                    "followerPhotoUrl" to sanitizeAvatarUrl(myProfile.photoUrl),
                    "followerLevel" to myProfile.level.coerceIn(1L, RankSystem.MAX_LEVEL.toLong()),
                    "followerPrestige" to myProfile.prestige.coerceIn(0L, 1000L),
                    "targetUid" to targetUid,
                    "publicVisible" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(followerRef, followerMap)
                batch.set(
                    followingRef,
                    mapOf(
                        "targetUid" to targetUid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Community Feed Posts, Likes & Comments ---
    suspend fun createPost(
        profile: UserProfile,
        type: String,
        text: String,
        animeId: Int? = null,
        animeTitle: String? = null,
        animeCoverUrl: String? = null,
        rating: Int? = null
    ): Result<Unit> {
        val docRef = db.collection("posts").document()
        val docPath = "posts/${docRef.id}"
        return try {
            val activeUid = requireUserId()
            require(!profile.banned) { "Your account is suspended from posting." }
            val trimmed = text.trim()
            require(trimmed.length in 1..2000) { "Post must be between 1 and 2000 characters." }
            val safeType = if (type == "review" && animeId != null && animeId >= 1) "review" else "text"
            val safeLevel = profile.level.coerceIn(1L, RankSystem.MAX_LEVEL.toLong())
            val safePrestige = profile.prestige.coerceIn(0L, 1000L)
            val rankLabel = RankSystem.getRank(safeLevel.toInt()).label.take(40)

            val payload = mutableMapOf<String, Any?>(
                "uid" to activeUid,
                "authorName" to profile.displayName.ifBlank { "Otaku" }.take(80),
                "authorPhotoUrl" to sanitizeAvatarUrl(profile.photoUrl),
                "authorLevel" to safeLevel,
                "authorPrestige" to safePrestige,
                "authorRankLabel" to rankLabel,
                "authorVerified" to if (isCurrentUserAdmin()) profile.verified else false,
                "type" to safeType,
                "text" to trimmed,
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "publicVisible" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safeType == "review" && animeId != null) {
                payload["animeId"] = animeId.toLong()
                payload["animeTitle"] = (animeTitle ?: "Anime").trim().take(200)
                if (!animeCoverUrl.isNullOrBlank()) payload["animeCoverUrl"] = animeCoverUrl.take(500)
                if (rating != null) payload["rating"] = rating.coerceIn(1, 10).toLong()
            }

            docRef.set(payload.filterValues { it != null }).await()
            if (safeType == "review") {
                recalculateAndSyncStats(activeUid, reviewsDelta = 1)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> {
        val docPath = "posts/$postId"
        return try {
            requireUserId()
            db.collection("posts").document(postId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleLikePost(postId: String, currentlyLiked: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val docPath = "posts/$postId/likes/$uid"
        return try {
            val activeUid = requireUserId()
            val postRef = db.collection("posts").document(postId)
            val likeRef = postRef.collection("likes").document(activeUid)

            db.runTransaction { tx ->
                val postSnap = tx.get(postRef)
                val likeSnap = tx.get(likeRef)
                val currentLikes = (postSnap.getLong("likesCount") ?: 0L).coerceAtLeast(0L)
                if (likeSnap.exists()) {
                    tx.delete(likeRef)
                    if (currentLikes > 0L) {
                        tx.update(
                            postRef,
                            mapOf(
                                "likesCount" to currentLikes - 1L,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                } else {
                    tx.set(
                        likeRef,
                        mapOf(
                            "uid" to activeUid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(
                        postRef,
                        mapOf(
                            "likesCount" to currentLikes + 1L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addComment(postId: String, profile: UserProfile, text: String): Result<Unit> {
        val commentRef = db.collection("posts").document(postId).collection("comments").document()
        val docPath = "posts/$postId/comments/${commentRef.id}"
        return try {
            val activeUid = requireUserId()
            require(!profile.banned) { "Your account is suspended from commenting." }
            val trimmed = text.trim()
            require(trimmed.length in 1..600) { "Comment must be 1 to 600 characters." }

            val postRef = db.collection("posts").document(postId)
            db.runTransaction { tx ->
                val postSnap = tx.get(postRef)
                val currentComments = (postSnap.getLong("commentsCount") ?: 0L).coerceAtLeast(0L)
                val payload = mapOf(
                    "uid" to activeUid,
                    "authorName" to profile.displayName.ifBlank { "Otaku" }.take(80),
                    "authorPhotoUrl" to sanitizeAvatarUrl(profile.photoUrl),
                    "authorLevel" to profile.level.coerceIn(1L, RankSystem.MAX_LEVEL.toLong()),
                    "authorPrestige" to profile.prestige.coerceIn(0L, 1000L),
                    "authorVerified" to if (isCurrentUserAdmin()) profile.verified else false,
                    "text" to trimmed,
                    "publicVisible" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                tx.set(commentRef, payload)
                tx.update(
                    postRef,
                    mapOf(
                        "commentsCount" to currentComments + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(postId: String, commentId: String): Result<Unit> {
        val docPath = "posts/$postId/comments/$commentId"
        return try {
            requireUserId()
            val postRef = db.collection("posts").document(postId)
            val commentRef = postRef.collection("comments").document(commentId)
            db.runTransaction { tx ->
                val postSnap = tx.get(postRef)
                val currentComments = (postSnap.getLong("commentsCount") ?: 0L).coerceAtLeast(0L)
                tx.delete(commentRef)
                tx.update(
                    postRef,
                    mapOf(
                        "commentsCount" to (currentComments - 1L).coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Unique Username Claim, Profile Photo & Bio Edit ---
    suspend fun claimUsername(rawName: String): Result<String> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val docPath = "users/$uid"
        return try {
            val activeUid = requireUserId()
            val cleanName = RankSystem.normalizeDisplayName(rawName)
            if (!RankSystem.isValidDisplayName(cleanName)) {
                return Result.failure(
                    IllegalArgumentException("Use 2–24 characters (letters, numbers, spaces, _ . -)")
                )
            }
            val key = RankSystem.usernameKeyOf(cleanName)
            val userRef = db.collection("users").document(activeUid)
            val lbRef = db.collection("leaderboard").document(activeUid)
            val nameRef = db.collection("usernames").document(key)
            val currentUser = auth.currentUser
            val isAdmin = isCurrentUserAdmin()
            val fallbackPhoto = sanitizeAvatarUrl(currentUser?.photoUrl?.toString())

            db.runTransaction { tx ->
                // All reads MUST happen before any writes in Firestore transactions
                val nameSnap = tx.get(nameRef)
                val userSnap = tx.get(userRef)
                val lbSnap = tx.get(lbRef)
                val oldKey = userSnap.getString("usernameKey")
                val oldNameRef = if (!oldKey.isNullOrBlank() && oldKey != key) {
                    db.collection("usernames").document(oldKey)
                } else null
                val oldNameSnap = oldNameRef?.let { tx.get(it) }

                val ownerUid = nameSnap.getString("uid")
                if (nameSnap.exists() && ownerUid != activeUid) {
                    throw UsernameTakenException("That name is already taken")
                }

                if (oldNameSnap != null && oldNameSnap.exists() && oldNameSnap.getString("uid") == activeUid) {
                    tx.delete(oldNameRef)
                }
                if (!nameSnap.exists()) {
                    tx.set(nameRef, mapOf("uid" to activeUid))
                }

                if (!userSnap.exists()) {
                    val createUserMap = mapOf(
                        "uid" to activeUid,
                        "displayName" to cleanName,
                        "usernameKey" to key,
                        "nameSet" to true,
                        "photoUrl" to fallbackPhoto,
                        "bio" to "",
                        "role" to if (isAdmin) "admin" else "user",
                        "banned" to false,
                        "verified" to isAdmin,
                        "animeCount" to 0L,
                        "episodes" to 0L,
                        "reviews" to 0L,
                        "level" to 1L,
                        "prestige" to 0L,
                        "rankVersion" to RankSystem.RANK_VERSION.toLong(),
                        "lastNotifiedLevel" to 1L,
                        "lastNotifiedRank" to RankSystem.getRank(1).id,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    tx.set(userRef, createUserMap)
                } else {
                    tx.update(
                        userRef,
                        mapOf(
                            "displayName" to cleanName,
                            "usernameKey" to key,
                            "nameSet" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (!lbSnap.exists()) {
                    val existingAnime = (userSnap.getLong("animeCount") ?: 0L).coerceAtLeast(0L)
                    val lvl = RankSystem.levelFrom(existingAnime.toInt()).toLong()
                    val prestige = RankSystem.prestigeOf(existingAnime.toInt()).toLong()
                    val createLbMap = mapOf(
                        "uid" to activeUid,
                        "displayName" to cleanName,
                        "usernameKey" to key,
                        "nameSet" to true,
                        "photoUrl" to (sanitizeAvatarUrl(userSnap.getString("photoUrl")) ?: fallbackPhoto),
                        "bio" to (userSnap.getString("bio") ?: "").take(300),
                        "level" to lvl,
                        "prestige" to prestige,
                        "rankLabel" to RankSystem.getRank(lvl.toInt()).label.take(40),
                        "animeCount" to existingAnime,
                        "episodes" to (userSnap.getLong("episodes") ?: 0L).coerceAtLeast(0L),
                        "reviews" to (userSnap.getLong("reviews") ?: 0L).coerceAtLeast(0L),
                        "verified" to if (isAdmin) (userSnap.getBoolean("verified") == true) else false,
                        "customTitle" to userSnap.getString("customTitle")?.take(50),
                        "publicVisible" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    tx.set(lbRef, createLbMap)
                } else {
                    tx.update(
                        lbRef,
                        mapOf(
                            "displayName" to cleanName,
                            "usernameKey" to key,
                            "nameSet" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(cleanName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: UsernameTakenException) {
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePhoto(photoUrl: String?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val docPath = "users/$uid"
        return try {
            val activeUid = requireUserId()
            val sanitized = if (photoUrl == null) null else sanitizeAvatarUrl(photoUrl)
                ?: return Result.failure(IllegalArgumentException("Image is too large or invalid format"))

            val userRef = db.collection("users").document(activeUid)
            val lbRef = db.collection("leaderboard").document(activeUid)
            val lbExists = lbRef.get().await().exists()

            val photoValue: Any = sanitized ?: FieldValue.delete()
            val batch = db.batch()
            batch.update(
                userRef,
                mapOf(
                    "photoUrl" to photoValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (lbExists) {
                batch.update(
                    lbRef,
                    mapOf(
                        "photoUrl" to photoValue,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBio(bio: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val docPath = "users/$uid"
        return try {
            val activeUid = requireUserId()
            val safeBio = bio.trim().take(300)
            val userRef = db.collection("users").document(activeUid)
            val lbRef = db.collection("leaderboard").document(activeUid)
            val lbExists = lbRef.get().await().exists()

            val batch = db.batch()
            batch.update(
                userRef,
                mapOf(
                    "bio" to safeBio,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (lbExists) {
                batch.update(
                    lbRef,
                    mapOf(
                        "bio" to safeBio,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfileInfo(displayName: String, bio: String): Result<Unit> {
        val nameRes = claimUsername(displayName)
        if (nameRes.isFailure) return Result.failure(nameRes.exceptionOrNull()!!)
        return updateBio(bio)
    }

    suspend fun updateCustomTitle(customTitle: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val docPath = "users/$uid"
        return try {
            val activeUid = requireUserId()
            val cleaned = customTitle.trim().take(50)
            val batch = db.batch()
            batch.update(
                db.collection("users").document(activeUid),
                mapOf("customTitle" to cleaned, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                db.collection("leaderboard").document(activeUid),
                mapOf("customTitle" to cleaned, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Admin Actions (verified admin JWT only; no Gmail stored in Firestore) ---
    suspend fun publishAppVersion(latestVersion: String, notes: String): Result<Unit> {
        val docPath = "config/app"
        return try {
            requireUserId()
            require(isCurrentUserAdmin()) { "Admin privileges required." }
            val safeVersion = latestVersion.trim().take(40)
            val safeNotes = notes.trim().take(500)
            require(safeVersion.isNotEmpty() && safeNotes.isNotEmpty()) {
                "Version tag and release notes are required."
            }
            db.collection("config").document("app").set(
                mapOf(
                    "latestVersion" to safeVersion,
                    "notes" to safeNotes,
                    "publishedBy" to "AniTrack Admin",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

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
                "authorEmail" to "AniTrack Admin",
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

    private companion object {
        const val TAG = "AniTrackRepo"

        val OFFLINE_FALLBACK_CATALOG = listOf(
            AniListMedia(
                id = 16498,
                title = AniListTitle(romaji = "Shingeki no Kyojin", english = "Attack on Titan"),
                coverImage = AniListCoverImage(
                    large = "https://cdn.myanimelist.net/images/anime/10/47347.jpg",
                    extraLarge = "https://cdn.myanimelist.net/images/anime/10/47347l.jpg"
                ),
                episodes = 25,
                averageScore = 85,
                seasonYear = 2013,
                format = "TV",
                genres = listOf("Action", "Drama", "Fantasy"),
                studiosList = listOf("Wit Studio")
            ),
            AniListMedia(
                id = 1535,
                title = AniListTitle(romaji = "Death Note", english = "Death Note"),
                coverImage = AniListCoverImage(
                    large = "https://cdn.myanimelist.net/images/anime/9/9453.jpg",
                    extraLarge = "https://cdn.myanimelist.net/images/anime/9/9453l.jpg"
                ),
                episodes = 37,
                averageScore = 86,
                seasonYear = 2006,
                format = "TV",
                genres = listOf("Mystery", "Suspense", "Supernatural"),
                studiosList = listOf("Madhouse")
            )
        )
    }
}
