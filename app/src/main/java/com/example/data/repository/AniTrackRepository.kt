package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.R
import com.example.data.model.AdminNotice
import com.example.data.model.AppConfig
import com.example.data.model.CatalogPick
import com.example.data.model.CommunityPost
import com.example.data.model.FavoriteAnime
import com.example.data.model.FavoriteCharacter
import com.example.data.model.FollowerEntry
import com.example.data.model.FollowingEntry
import com.example.data.model.LeaderboardEntry
import com.example.data.model.PostComment
import com.example.data.model.UserProfile
import com.example.data.model.WallpaperCategory
import com.example.data.model.WallpaperItem
import com.example.data.model.WallpaperReport
import com.example.data.model.WallpaperStatus
import com.example.data.model.WatchStatus
import com.example.data.model.WatchlistEntry
import com.example.data.network.AniListApi
import com.example.data.network.AniListCoverImage
import com.example.data.network.AniListMedia
import com.example.data.network.AniListMediaDto
import com.example.data.network.AniListTitle
import com.example.data.network.AnimeCharacterItem
import com.example.data.network.GraphQlRequest
import com.example.data.network.JikanAnimeDto
import com.example.data.network.JikanApi
import com.example.data.network.JikanGenres
import com.example.data.network.StreamingLink
import com.example.domain.AnimeEpisodeUtils
import com.example.domain.ContentFilter
import com.example.domain.RankSystem
import com.example.domain.WallpaperUtils
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.WriteBatch
import com.google.firebase.firestore.snapshots
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import retrofit2.HttpException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt

@JsonClass(generateAdapter = true)
data class HomeCatalogCachePayload(
    val at: Long = 0L,
    val airing: List<AniListMedia> = emptyList(),
    val popular: List<AniListMedia> = emptyList(),
    val top: List<AniListMedia> = emptyList(),
    val upcoming: List<AniListMedia> = emptyList()
)

data class HomeCatalogRows(
    val airing: List<AniListMedia> = emptyList(),
    val popular: List<AniListMedia> = emptyList(),
    val top: List<AniListMedia> = emptyList(),
    val upcoming: List<AniListMedia> = emptyList()
) {
    val nonEmptyRowCount: Int
        get() = listOf(airing, popular, top, upcoming).count { it.isNotEmpty() }
    val isEmpty: Boolean
        get() = nonEmptyRowCount == 0
}

data class BrowsePageResult(
    val items: List<AniListMedia>,
    val hasNextPage: Boolean
)

data class WatchlistPageResult(
    val items: List<WatchlistEntry>,
    val lastSnapshot: DocumentSnapshot?,
    val hasMore: Boolean
)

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

    private val cachedAniListCharacters = ConcurrentHashMap<Int, List<AnimeCharacterItem>>()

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

    private suspend fun DocumentReference.getServerFirst(): DocumentSnapshot {
        return try {
            this.get(Source.SERVER).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                e.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
            ) {
                this.get(Source.DEFAULT).await()
            } else {
                throw e
            }
        }
    }

    private fun serializeFavAnimeList(favs: List<FavoriteAnime>): List<Map<String, Any>> {
        return favs.take(5).mapNotNull { fav ->
            if (fav.id < 1L) return@mapNotNull null
            buildMap {
                put("id", fav.id)
                put("title", fav.title.trim().ifBlank { "Anime #${fav.id}" }.take(200))
                fav.poster?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    put("poster", it.take(500))
                }
            }
        }
    }

    private fun WriteBatch.updateFieldPaths(
        docRef: DocumentReference,
        entries: List<Pair<FieldPath, Any>>
    ) {
        if (entries.isEmpty()) return
        val first = entries.first()
        if (entries.size == 1) {
            update(docRef, first.first, first.second)
        } else {
            val rest = Array<Any?>((entries.size - 1) * 2) { idx ->
                val pair = entries[1 + idx / 2]
                if (idx % 2 == 0) pair.first else pair.second
            }
            update(docRef, first.first, first.second, *rest)
        }
    }

    private fun DocumentSnapshot.readLongMap(field: String): Map<String, Long> {
        val raw = get(field) as? Map<*, *> ?: return emptyMap()
        val out = LinkedHashMap<String, Long>()
        for ((k, v) in raw) {
            val key = k as? String ?: continue
            val num = (v as? Number)?.toLong() ?: continue
            out[key] = num
        }
        return out
    }

    private fun DocumentSnapshot.readFavAnimeList(): List<FavoriteAnime> {
        val raw = get("favAnime") as? List<*> ?: return emptyList()
        return raw.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            val id = (m["id"] as? Number)?.toLong() ?: return@mapNotNull null
            val title = (m["title"] as? String)?.trim().orEmpty()
            if (id < 1L || title.isEmpty()) return@mapNotNull null
            val poster = (m["poster"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            FavoriteAnime(id = id, title = title, poster = poster)
        }.take(5)
    }

    private suspend fun <T> jikanWithRetry(tries: Int = 3, block: suspend () -> T): T {
        var lastError: Exception? = null
        val maxNetworkAttempts = minOf(tries, 2)
        for (attempt in 1..tries) {
            try {
                return block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                if (e.code() == 429 && attempt < tries) {
                    lastError = e
                    val waitMs = 2000L * attempt
                    Log.w(TAG, "Jikan rate limited (429) — waiting ${waitMs}ms")
                    delay(waitMs)
                } else {
                    throw e
                }
            } catch (e: IOException) {
                if (attempt < maxNetworkAttempts) {
                    lastError = e
                    delay(500L)
                } else {
                    throw e
                }
            }
        }
        throw lastError ?: IllegalStateException("Jikan request failed")
    }

    private fun filterSafeJikanList(dtos: List<JikanAnimeDto>, label: String): List<AniListMedia> {
        val withPoster = dtos.filter { it.malId > 0 && it.hasPoster() }
        val safeDtos = ContentFilter.filterList(
            list = withPoster,
            isBlockedPredicate = { it.isExplicitlyBlocked() },
            onFailsafeTriggered = { blocked, total ->
                Log.w(TAG, "[ContentFilter] Failsafe triggered on Jikan $label: $blocked/$total blocked")
            }
        )
        return safeDtos
            .map { it.toAniListMedia() }
            .filter { it.id > 0 }
            .distinctBy { it.id }
    }

    private fun filterSafeAniListDtos(dtos: List<AniListMediaDto>, label: String): List<AniListMedia> {
        val mapped = dtos
            .mapNotNull { it.toAniListMediaOrNull() }
            .filter { media ->
                !(media.coverImage?.extraLarge ?: media.coverImage?.large ?: media.coverImage?.medium).isNullOrBlank()
            }
        return ContentFilter.filterList(
            list = mapped,
            isBlockedPredicate = { ContentFilter.isBlocked(it) },
            onFailsafeTriggered = { blocked, total ->
                Log.w(TAG, "[ContentFilter] Failsafe triggered on AniList $label: $blocked/$total blocked")
            }
        ).distinctBy { it.id }
    }

    private val homeCacheMoshi: Moshi by lazy {
        Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    }
    private val homeCacheAdapter by lazy {
        homeCacheMoshi.adapter(HomeCatalogCachePayload::class.java)
    }

    private fun readCachedHomeRows(prefs: SharedPreferences): HomeCatalogRows? {
        val raw = prefs.getString(KEY_HOME_ROWS_CACHE, null) ?: return null
        return runCatching {
            val payload = homeCacheAdapter.fromJson(raw) ?: return null
            val ageMs = System.currentTimeMillis() - payload.at
            if (ageMs in 0L until HOME_CACHE_TTL_MS && payload.top.isNotEmpty()) {
                HomeCatalogRows(
                    airing = payload.airing,
                    popular = payload.popular,
                    top = payload.top,
                    upcoming = payload.upcoming
                )
            } else {
                null
            }
        }.getOrNull()
    }

    private fun writeCachedHomeRows(prefs: SharedPreferences, rows: HomeCatalogRows) {
        if (rows.nonEmptyRowCount < 3) return
        fun trimList(list: List<AniListMedia>) = list.map { media ->
            media.copy(description = media.description?.take(400))
        }
        runCatching {
            val payload = HomeCatalogCachePayload(
                at = System.currentTimeMillis(),
                airing = trimList(rows.airing),
                popular = trimList(rows.popular),
                top = trimList(rows.top),
                upcoming = trimList(rows.upcoming)
            )
            prefs.edit().putString(KEY_HOME_ROWS_CACHE, homeCacheAdapter.toJson(payload)).apply()
        }
    }

    // --- Public Anime Catalog (AniList Primary 1-Call Home + Jikan Backup + 6h v2 Cache) ---
    suspend fun fetchHomeRows(
        prefs: SharedPreferences?,
        force: Boolean = false,
        onProgress: suspend (Float, String) -> Unit = { _, _ -> }
    ): Result<HomeCatalogRows> {
        if (!force && prefs != null) {
            readCachedHomeRows(prefs)?.let { return Result.success(it) }
        }

        onProgress(0.10f, "Loading anime catalog...")

        var airing: List<AniListMedia> = emptyList()
        var popular: List<AniListMedia> = emptyList()
        var top: List<AniListMedia> = emptyList()
        var upcoming: List<AniListMedia> = emptyList()

        try {
            val response = aniListApi.queryAnime(
                GraphQlRequest(query = AniListApi.HOME_QUERY)
            )
            val firstError = response.errors?.firstOrNull()?.message
            if (!firstError.isNullOrBlank()) {
                throw IllegalStateException(firstError)
            }
            val data = response.data
            airing = filterSafeAniListDtos(data?.airing?.media.orEmpty(), "home_airing").take(25)
            popular = filterSafeAniListDtos(data?.popular?.media.orEmpty(), "home_popular").take(25)
            top = filterSafeAniListDtos(data?.top?.media.orEmpty(), "home_top").take(25)
            upcoming = filterSafeAniListDtos(data?.upcoming?.media.orEmpty(), "home_upcoming").take(25)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "AniList home batch failed, falling back to Jikan", e)
        }

        val aniListRowCount = listOf(airing, popular, top, upcoming).count { it.isNotEmpty() }
        if (aniListRowCount < 3) {
            fun uniqueCountSoFar(): Int =
                (airing + popular + top + upcoming).distinctBy { it.id }.size

            onProgress(0.28f, "Fetching seasonal & airing anime...")

            suspend fun fetchJikanRow(label: String, block: suspend () -> List<JikanAnimeDto>): List<AniListMedia> {
                return try {
                    filterSafeJikanList(jikanWithRetry { block() }, label).take(25)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Jikan home row backup failed ($label)", e)
                    emptyList()
                }
            }

            if (airing.isEmpty()) {
                airing = fetchJikanRow("airing") { jikanApi.getSeasonalNow(limit = 25, sfw = true).data }
                delay(800)
            }
            if (popular.isEmpty()) {
                popular = fetchJikanRow("popular") { jikanApi.getTopAnime(filter = "bypopularity", limit = 25, sfw = true).data }
                onProgress(0.55f, "${uniqueCountSoFar()} anime — loading top rated...")
                delay(800)
            }
            if (top.isEmpty()) {
                top = fetchJikanRow("top") { jikanApi.getTopAnime(filter = null, limit = 25, sfw = true).data }
                onProgress(0.80f, "${uniqueCountSoFar()} anime — loading upcoming...")
                delay(800)
            }
            if (upcoming.isEmpty()) {
                upcoming = fetchJikanRow("upcoming") { jikanApi.getSeasonalUpcoming(limit = 25, sfw = true).data }
            }
        }

        val resultRows = HomeCatalogRows(
            airing = airing,
            popular = popular,
            top = top,
            upcoming = upcoming
        )

        if (resultRows.top.isEmpty() && resultRows.airing.isEmpty() && resultRows.popular.isEmpty()) {
            return Result.failure(IllegalStateException("Could not load anime catalog. Check your connection and retry."))
        }

        val totalUnique = (airing + popular + top + upcoming).distinctBy { it.id }.size
        onProgress(1f, "Loaded $totalUnique anime ✓")
        delay(250)

        if (prefs != null && resultRows.nonEmptyRowCount >= 3) {
            writeCachedHomeRows(prefs, resultRows)
        }

        return Result.success(resultRows)
    }

    suspend fun fetchGenreRecommendations(
        genre: String,
        excludedMalIds: Set<Int>
    ): Result<List<AniListMedia>> {
        return try {
            val response = aniListApi.queryAnime(
                GraphQlRequest(
                    query = AniListApi.GENRE_REC_QUERY,
                    variables = mapOf("genre" to genre)
                )
            )
            val firstError = response.errors?.firstOrNull()?.message
            if (!firstError.isNullOrBlank()) {
                return Result.failure(IllegalStateException(firstError))
            }
            val items = filterSafeAniListDtos(response.data?.Page?.media.orEmpty(), "rec_$genre")
                .filter { it.id !in excludedMalIds }
                .take(20)
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to fetch AniList genre recs for $genre", e)
            Result.failure(e)
        }
    }

    suspend fun fetchTopAnime(filter: String? = null, limit: Int = 25): Result<List<AniListMedia>> {
        val primary = fetchAniListDiscoverPage(
            sort = if (filter == "airing") "TRENDING_DESC" else "SCORE_DESC",
            search = null,
            perPage = limit,
            page = 1,
            genre = null
        )
        val primaryItems = primary.getOrNull()?.items.orEmpty()
        if (primaryItems.isNotEmpty()) {
            return Result.success(primaryItems)
        }
        return try {
            val jikanDtos = jikanWithRetry {
                jikanApi.getTopAnime(filter = filter, limit = limit)
            }.data
            val jikanRes = filterSafeJikanList(jikanDtos, "top_${filter ?: "all"}")
            Result.success(jikanRes.ifEmpty { OFFLINE_FALLBACK_CATALOG })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "fetchTopAnime AniList & Jikan failed, returning offline fallback", e)
            Result.success(OFFLINE_FALLBACK_CATALOG)
        }
    }

    suspend fun fetchBrowsePage(
        query: String,
        genreId: Int,
        page: Int,
        limit: Int = 24
    ): Result<BrowsePageResult> {
        val clean = query.trim().ifBlank { null }
        val genreParam = genreId.takeIf { it > 0 }
        val genreOption = genreParam?.let { id -> JikanGenres.ALL.firstOrNull { it.id == id } }
        val aniListGenre = AnimeEpisodeUtils.mapGenreForAniList(genreOption?.name)
        val safePage = page.coerceAtLeast(1)
        val aniListSort = if (clean == null) "POPULARITY_DESC" else "SEARCH_MATCH"

        // Primary: AniList GraphQL (fast, reliable, accurate airedEpisodes)
        val aniListResult = fetchAniListDiscoverPage(
            sort = aniListSort,
            search = clean,
            perPage = limit,
            page = safePage,
            genre = aniListGenre
        )
        aniListResult.onSuccess { pageRes ->
            val unfilteredEmptyPage1 = clean == null && aniListGenre == null && safePage == 1 && pageRes.items.isEmpty()
            if (!unfilteredEmptyPage1) {
                return Result.success(pageRes)
            }
        }
        val aniListError = aniListResult.exceptionOrNull()
        if (aniListError != null) {
            Log.w(TAG, "AniList fetchBrowsePage failed, trying Jikan fallback (q=$clean genre=$genreParam page=$safePage)", aniListError)
        }

        // Secondary: Jikan REST API fallback
        return try {
            val res = jikanWithRetry {
                jikanApi.searchAnime(
                    page = safePage,
                    query = clean,
                    genres = genreParam,
                    orderBy = if (clean == null) "members" else null,
                    sort = if (clean == null) "desc" else null,
                    limit = limit,
                    sfw = true
                )
            }
            val items = filterSafeJikanList(res.data, "browse_p$safePage")
            Result.success(
                BrowsePageResult(
                    items = items,
                    hasNextPage = res.pagination?.hasNextPage == true
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (jikanError: Exception) {
            Log.w(TAG, "Jikan fetchBrowsePage fallback failed (q=$clean genre=$genreParam page=$safePage)", jikanError)
            if (safePage == 1) {
                val offlineMatches = filterLocalMediaList(
                    source = OFFLINE_FALLBACK_CATALOG,
                    query = clean,
                    genreName = genreOption?.name
                )
                if (offlineMatches.isNotEmpty() && clean == null) {
                    return Result.success(BrowsePageResult(items = offlineMatches, hasNextPage = false))
                }
            }
            Result.failure(aniListError ?: jikanError)
        }
    }

    suspend fun searchAnime(query: String, limit: Int = 25): Result<List<AniListMedia>> {
        val clean = query.trim().ifBlank { null }
        val aniListResult = fetchAniListDiscoverPage(
            sort = if (clean == null) "POPULARITY_DESC" else "SEARCH_MATCH",
            search = clean,
            perPage = limit,
            page = 1,
            genre = null
        )
        val aniListItems = aniListResult.getOrNull()?.items
        if (aniListItems != null && (aniListItems.isNotEmpty() || clean != null)) {
            return Result.success(aniListItems)
        }
        return try {
            val jikanDtos = jikanWithRetry {
                jikanApi.searchAnime(
                    page = 1,
                    query = clean,
                    orderBy = if (clean == null) "popularity" else "members",
                    sort = if (clean == null) "asc" else "desc",
                    limit = limit
                )
            }.data
            Result.success(filterSafeJikanList(jikanDtos, "search"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "searchAnime AniList & Jikan failed", e)
            Result.failure(aniListResult.exceptionOrNull() ?: e)
        }
    }

    suspend fun fetchAnimeById(animeId: Int): Result<AniListMedia> {
        // Primary: live AniList fetch (accurate nextAiringEpisode + season relations + characters)
        try {
            val response = aniListApi.queryAnime(
                GraphQlRequest(
                    query = AniListApi.DETAIL_WITH_RELATIONS_QUERY,
                    variables = mapOf("id" to animeId)
                )
            )
            if (response.errors.isNullOrEmpty()) {
                val dto = response.data?.Media
                val alMedia = dto?.toAniListMediaOrNull()
                if (alMedia != null) {
                    val alChars = dto.toCharacterItems()
                    if (alChars.isNotEmpty()) {
                        cachedAniListCharacters[animeId] = alChars
                    }
                    return Result.success(alMedia)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "AniList detail fetch failed for $animeId, falling back to Jikan", e)
        }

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
        cachedAniListCharacters[animeId]?.takeIf { it.isNotEmpty() }?.let { cached ->
            return Result.success(cached)
        }

        try {
            val response = aniListApi.queryAnime(
                GraphQlRequest(
                    query = AniListApi.DETAIL_WITH_RELATIONS_QUERY,
                    variables = mapOf("id" to animeId)
                )
            )
            if (response.errors.isNullOrEmpty()) {
                val alChars = response.data?.Media?.toCharacterItems().orEmpty()
                if (alChars.isNotEmpty()) {
                    cachedAniListCharacters[animeId] = alChars
                    return Result.success(alChars)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "AniList characters fetch failed for $animeId, trying Jikan", e)
        }

        return try {
            val chars = jikanWithRetry { jikanApi.getAnimeCharacters(animeId) }.data
                .mapNotNull { wrapper ->
                    val info = wrapper.character ?: return@mapNotNull null
                    if (info.malId <= 0 || info.name.isNullOrBlank()) return@mapNotNull null
                    val img = info.images?.jpg?.imageUrl ?: info.images?.webp?.imageUrl
                    if (img.isNullOrBlank()) return@mapNotNull null
                    AnimeCharacterItem(
                        charId = info.malId,
                        name = info.name,
                        role = wrapper.role ?: "Supporting",
                        imageUrl = img,
                        favorites = wrapper.favorites
                    )
                }
                .sortedWith(
                    compareByDescending<AnimeCharacterItem> { it.role.equals("Main", ignoreCase = true) }
                        .thenByDescending { it.favorites }
                )
                .take(24)
            Result.success(chars)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load characters for anime $animeId", e)
            Result.failure(e)
        }
    }

    suspend fun fetchAnimeStreamingLinks(animeId: Int): Result<List<StreamingLink>> {
        return try {
            val links = jikanWithRetry { jikanApi.getAnimeStreaming(animeId) }.data
                .mapNotNull { dto ->
                    val name = dto.name?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                    val url = dto.url?.trim()?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                        ?: return@mapNotNull null
                    StreamingLink(name = name, url = url)
                }
                .distinctBy { it.url }
            Result.success(links)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load streaming links for anime $animeId", e)
            Result.failure(e)
        }
    }

    private suspend fun fetchAniListDiscoverPage(
        sort: String,
        search: String?,
        perPage: Int,
        page: Int = 1,
        genre: String? = null
    ): Result<BrowsePageResult> {
        return try {
            val vars = buildMap<String, Any?> {
                put("page", page.coerceAtLeast(1))
                put("perPage", perPage)
                put("sort", listOf(sort))
                if (!search.isNullOrBlank()) put("search", search)
                if (!genre.isNullOrBlank()) put("genre", genre)
            }
            val response = aniListApi.queryAnime(
                GraphQlRequest(query = AniListApi.DISCOVER_QUERY, variables = vars)
            )
            val firstError = response.errors?.firstOrNull()?.message
            if (!firstError.isNullOrBlank()) {
                return Result.failure(IllegalStateException(firstError))
            }
            val pageObj = response.data?.Page
            val rawDtos = pageObj?.media.orEmpty()
            val mapped = filterSafeAniListDtos(rawDtos, "anilist_discover_p$page")
            val hasNextPage = pageObj?.pageInfo?.hasNextPage ?: (rawDtos.size >= perPage)
            Result.success(
                BrowsePageResult(
                    items = mapped,
                    hasNextPage = hasNextPage
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun filterLocalMediaList(
        source: List<AniListMedia>,
        query: String?,
        genreName: String?
    ): List<AniListMedia> {
        val cleanGenre = genreName?.trim()?.takeIf { it.isNotEmpty() && it != "All" }
        val aniListMappedGenre = AnimeEpisodeUtils.mapGenreForAniList(cleanGenre)
        return source.filter { media ->
            val matchesQuery = query.isNullOrBlank() ||
                media.displayTitle.contains(query, ignoreCase = true) ||
                media.title?.romaji?.contains(query, ignoreCase = true) == true
            val matchesGenre = cleanGenre == null || media.genres.any { g ->
                g.equals(cleanGenre, ignoreCase = true) ||
                    (aniListMappedGenre != null && g.equals(aniListMappedGenre, ignoreCase = true))
            }
            matchesQuery && matchesGenre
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
                    "idx" to emptyMap<String, String>(),
                    "statusCnt" to emptyMap<String, Long>(),
                    "genreCnt" to emptyMap<String, Long>(),
                    "favAnime" to emptyList<Map<String, Any>>(),
                    "statsMigrated" to true,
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
                    lastNotifiedRank = initialRank,
                    statsMigrated = true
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
                    "statusCnt" to profile.statusCnt,
                    "genreCnt" to profile.genreCnt,
                    "favAnime" to serializeFavAnimeList(profile.favAnime),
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
                    "statusCnt" to profile.statusCnt,
                    "genreCnt" to profile.genreCnt,
                    "favAnime" to serializeFavAnimeList(profile.favAnime),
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

    fun observeContinueWatching(userId: String): Flow<List<WatchlistEntry>> = flow {
        val path = "users/$userId/watchlist"
        emitAll(
            db.collection("users").document(userId).collection("watchlist")
                .whereEqualTo("status", WatchStatus.WATCHING.name)
                .limit(12)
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

    suspend fun fetchMyWatchlistPage(
        userId: String,
        status: WatchStatus?,
        lastDoc: DocumentSnapshot?,
        pageSize: Int = 24
    ): Result<WatchlistPageResult> {
        val path = "users/$userId/watchlist"
        return try {
            var query: Query = db.collection("users").document(userId).collection("watchlist")
            if (status != null) {
                query = query.whereEqualTo("status", status.name)
            }
            if (lastDoc != null) {
                query = query.startAfter(lastDoc)
            }
            val snap = query.limit(pageSize.toLong()).get().await()
            val items = snap.toObjects(
                WatchlistEntry::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(
                WatchlistPageResult(
                    items = items,
                    lastSnapshot = snap.documents.lastOrNull(),
                    hasMore = snap.documents.size >= pageSize
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchPublicWatchlistPage(
        targetUid: String,
        lastDoc: DocumentSnapshot?,
        pageSize: Int = 24
    ): Result<WatchlistPageResult> {
        val path = "leaderboard/$targetUid/watchlist"
        return try {
            var query: Query = db.collection("leaderboard").document(targetUid).collection("watchlist")
                .whereEqualTo("publicVisible", true)
            if (lastDoc != null) {
                query = query.startAfter(lastDoc)
            }
            val snap = query.limit(pageSize.toLong()).get().await()
            val items = snap.toObjects(
                WatchlistEntry::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(
                WatchlistPageResult(
                    items = items,
                    lastSnapshot = snap.documents.lastOrNull(),
                    hasMore = snap.documents.size >= pageSize
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchMyWatchlistEntry(userId: String, animeId: Int): Result<WatchlistEntry?> {
        val path = "users/$userId/watchlist/$animeId"
        return try {
            val snap = db.collection("users").document(userId)
                .collection("watchlist").document(animeId.toString())
                .get().await()
            val entry = if (snap.exists()) {
                snap.toObject(
                    WatchlistEntry::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else null
            Result.success(entry)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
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

    fun observeAnimeReviews(animeId: Int, userId: String): Flow<List<CommunityPost>> = flow {
        val path = "posts"
        emitAll(
            db.collection("posts")
                .whereEqualTo("animeId", animeId.toLong())
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CommunityPost::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .filter { it.type == "review" && it.publicVisible }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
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

    fun observePublicUser(targetUid: String, currentUid: String): Flow<LeaderboardEntry?> = flow {
        val path = "leaderboard/$targetUid"
        emitAll(
            db.collection("leaderboard").document(targetUid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        LeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.takeIf { it.publicVisible || targetUid == currentUid }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, currentUid)
                    throw error
                }
        )
    }

    fun observeUserReviews(targetUid: String, currentUid: String): Flow<List<CommunityPost>> = flow {
        val path = "posts"
        emitAll(
            db.collection("posts")
                .whereEqualTo("uid", targetUid)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CommunityPost::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .filter { it.publicVisible && it.type == "review" }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, currentUid)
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

    // --- One-time Stats Counter Backfill & Atomic Server-Delta Watchlist Sync ---
    suspend fun migrateStatsCountersIfNeeded(userId: String): Result<Boolean> {
        val path = "users/$userId"
        return try {
            val activeUid = requireUserId()
            require(activeUid == userId) { "UID mismatch during stats migration." }
            val userRef = db.collection("users").document(activeUid)
            val userSnap = userRef.getServerFirst()
            if (!userSnap.exists() || userSnap.getBoolean("statsMigrated") == true) {
                return Result.success(false)
            }

            val watchlistSnap = userRef.collection("watchlist").get().await()
            val entries = watchlistSnap.toObjects(
                WatchlistEntry::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )

            val idx = LinkedHashMap<String, String>()
            val statusCnt = LinkedHashMap<String, Long>()
            val genreCnt = LinkedHashMap<String, Long>()
            var animeCount = 0L
            var episodesSum = 0L

            for (entry in entries) {
                val st = entry.watchStatus
                val aid = entry.animeId.takeIf { it > 0L }?.toString() ?: entry.id
                if (aid.isNotBlank()) {
                    idx[aid] = st.toCode()
                }
                statusCnt[st.statusKey] = (statusCnt[st.statusKey] ?: 0L) + 1L
                episodesSum += entry.episodesWatched.coerceAtLeast(0L)
                if (st == WatchStatus.COMPLETED) {
                    animeCount++
                    entry.genres.map { it.trim().take(40) }
                        .filter { it.isNotEmpty() }
                        .distinct()
                        .forEach { g ->
                            genreCnt[g] = (genreCnt[g] ?: 0L) + 1L
                        }
                }
            }

            val computedLevel = RankSystem.levelFrom(animeCount.toInt()).toLong()
            val computedPrestige = RankSystem.prestigeOf(animeCount.toInt()).toLong()
            val rankLabel = RankSystem.getRank(computedLevel.toInt()).label.take(40)

            val lbRef = db.collection("leaderboard").document(activeUid)
            val lbSnap = lbRef.getServerFirst()
            val batch = db.batch()

            batch.update(
                userRef,
                mapOf(
                    "idx" to idx,
                    "statusCnt" to statusCnt,
                    "genreCnt" to genreCnt,
                    "animeCount" to animeCount,
                    "episodes" to episodesSum,
                    "level" to computedLevel,
                    "prestige" to computedPrestige,
                    "statsMigrated" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            if (lbSnap.exists()) {
                batch.update(
                    lbRef,
                    mapOf(
                        "statusCnt" to statusCnt,
                        "genreCnt" to genreCnt,
                        "animeCount" to animeCount,
                        "episodes" to episodesSum,
                        "level" to computedLevel,
                        "prestige" to computedPrestige,
                        "rankLabel" to rankLabel,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val profile = userSnap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                val createLbPayload = mapOf(
                    "uid" to activeUid,
                    "displayName" to (profile?.displayName?.ifBlank { "Otaku" } ?: "Otaku").take(80),
                    "usernameKey" to profile?.usernameKey?.take(24),
                    "nameSet" to (profile?.nameSet == true),
                    "photoUrl" to sanitizeAvatarUrl(profile?.photoUrl),
                    "bio" to (profile?.bio ?: "").take(300),
                    "level" to computedLevel,
                    "prestige" to computedPrestige,
                    "rankLabel" to rankLabel,
                    "animeCount" to animeCount,
                    "episodes" to episodesSum,
                    "reviews" to (profile?.reviews ?: 0L).coerceAtLeast(0L),
                    "verified" to if (isCurrentUserAdmin()) (profile?.verified == true) else false,
                    "customTitle" to profile?.customTitle?.take(50),
                    "statusCnt" to statusCnt,
                    "genreCnt" to genreCnt,
                    "favAnime" to serializeFavAnimeList(profile?.favAnime.orEmpty()),
                    "publicVisible" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(lbRef, createLbPayload)
            }

            batch.commit().await()
            Result.success(entries.isNotEmpty())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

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
            val cleanedGenres = genres.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(10)

            val userRef = db.collection("users").document(activeUid)
            val lbRef = db.collection("leaderboard").document(activeUid)
            val privateRef = userRef.collection("watchlist").document(animeId.toString())
            val publicRef = lbRef.collection("watchlist").document(animeId.toString())

            val existing = privateRef.getServerFirst()
            val publicExisting = publicRef.getServerFirst()
            val userSnap = userRef.getServerFirst()
            val lbSnap = lbRef.getServerFirst()

            val prevEntry = if (existing.exists()) {
                existing.toObject(
                    WatchlistEntry::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else null
            val prevGenres = prevEntry?.genres
                ?.map { it.trim().take(40) }
                ?.filter { it.isNotEmpty() }
                ?.distinct()
                ?.take(10)
                .orEmpty()
            val resolvedGenres = cleanedGenres.ifEmpty { prevGenres }

            val dStatus = LinkedHashMap<WatchStatus, Long>()
            val dGenre = LinkedHashMap<String, Long>()
            if (prevEntry != null) {
                val prevSt = prevEntry.watchStatus
                dStatus[prevSt] = (dStatus[prevSt] ?: 0L) - 1L
                if (prevSt == WatchStatus.COMPLETED) {
                    prevGenres.forEach { g -> dGenre[g] = (dGenre[g] ?: 0L) - 1L }
                }
            }
            dStatus[status] = (dStatus[status] ?: 0L) + 1L
            if (status == WatchStatus.COMPLETED) {
                resolvedGenres.forEach { g -> dGenre[g] = (dGenre[g] ?: 0L) + 1L }
            }

            val dCompleted = (if (status == WatchStatus.COMPLETED) 1L else 0L) -
                (if (prevEntry?.watchStatus == WatchStatus.COMPLETED) 1L else 0L)
            val dEpisodes = safeEpisodes.toLong() - (prevEntry?.episodesWatched ?: 0L).coerceAtLeast(0L)

            val prevAnimeCount = (userSnap.getLong("animeCount") ?: 0L).coerceAtLeast(0L)
            val prevEpisodes = (userSnap.getLong("episodes") ?: 0L).coerceAtLeast(0L)
            val newAnimeCount = (prevAnimeCount + dCompleted).coerceAtLeast(0L)
            val newEpisodes = (prevEpisodes + dEpisodes).coerceAtLeast(0L)
            val safeDCompleted = newAnimeCount - prevAnimeCount
            val safeDEpisodes = newEpisodes - prevEpisodes
            val newLevel = RankSystem.levelFrom(newAnimeCount.toInt()).toLong()
            val newPrestige = RankSystem.prestigeOf(newAnimeCount.toInt()).toLong()
            val newRankLabel = RankSystem.getRank(newLevel.toInt()).label.take(40)

            val curStatusMap = userSnap.readLongMap("statusCnt")
            val curGenreMap = userSnap.readLongMap("genreCnt")

            val batch = db.batch()
            if (prevEntry == null) {
                val createMap = mapOf(
                    "userId" to activeUid,
                    "animeId" to animeId.toLong(),
                    "title" to safeTitle,
                    "coverUrl" to coverUrl?.take(500),
                    "status" to status.name,
                    "episodesWatched" to safeEpisodes.toLong(),
                    "totalEpisodes" to safeTotal.toLong(),
                    "score" to safeScore.toLong(),
                    "genres" to resolvedGenres,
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
                    "genres" to resolvedGenres,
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
                        "genres" to resolvedGenres,
                        "publicVisible" to true,
                        "createdAt" to (existing.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    batch.set(publicRef, createPublicMap)
                }
            }

            val userFieldUpdates = mutableListOf<Pair<FieldPath, Any>>()
            val lbFieldUpdates = mutableListOf<Pair<FieldPath, Any>>()

            userFieldUpdates.add(FieldPath.of("idx", animeId.toString()) to status.toCode())
            for ((st, delta) in dStatus) {
                if (delta == 0L) continue
                val cur = (curStatusMap[st.statusKey] ?: 0L).coerceAtLeast(0L)
                val value: Any = if (delta < 0L && cur + delta < 0L) {
                    0L
                } else {
                    FieldValue.increment(delta)
                }
                val fp = FieldPath.of("statusCnt", st.statusKey)
                userFieldUpdates.add(fp to value)
                lbFieldUpdates.add(fp to value)
            }
            for ((genre, delta) in dGenre) {
                if (delta == 0L) continue
                val cur = (curGenreMap[genre] ?: 0L).coerceAtLeast(0L)
                val value: Any = if (delta < 0L && cur + delta < 0L) {
                    0L
                } else {
                    FieldValue.increment(delta)
                }
                val fp = FieldPath.of("genreCnt", genre)
                userFieldUpdates.add(fp to value)
                lbFieldUpdates.add(fp to value)
            }
            if (safeDCompleted != 0L) {
                userFieldUpdates.add(FieldPath.of("animeCount") to FieldValue.increment(safeDCompleted))
                lbFieldUpdates.add(FieldPath.of("animeCount") to FieldValue.increment(safeDCompleted))
            }
            if (safeDEpisodes != 0L) {
                userFieldUpdates.add(FieldPath.of("episodes") to FieldValue.increment(safeDEpisodes))
                lbFieldUpdates.add(FieldPath.of("episodes") to FieldValue.increment(safeDEpisodes))
            }
            userFieldUpdates.add(FieldPath.of("level") to newLevel)
            userFieldUpdates.add(FieldPath.of("prestige") to newPrestige)
            userFieldUpdates.add(FieldPath.of("updatedAt") to FieldValue.serverTimestamp())
            batch.updateFieldPaths(userRef, userFieldUpdates)

            if (lbSnap.exists()) {
                lbFieldUpdates.add(FieldPath.of("level") to newLevel)
                lbFieldUpdates.add(FieldPath.of("prestige") to newPrestige)
                lbFieldUpdates.add(FieldPath.of("rankLabel") to newRankLabel)
                lbFieldUpdates.add(FieldPath.of("updatedAt") to FieldValue.serverTimestamp())
                batch.updateFieldPaths(lbRef, lbFieldUpdates)
            } else {
                val nextStatusCnt = curStatusMap.toMutableMap().apply {
                    for ((st, delta) in dStatus) {
                        this[st.statusKey] = ((this[st.statusKey] ?: 0L) + delta).coerceAtLeast(0L)
                    }
                }
                val nextGenreCnt = curGenreMap.toMutableMap().apply {
                    for ((genre, delta) in dGenre) {
                        this[genre] = ((this[genre] ?: 0L) + delta).coerceAtLeast(0L)
                    }
                }
                val profile = userSnap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                val createLbPayload = mapOf(
                    "uid" to activeUid,
                    "displayName" to (profile?.displayName?.ifBlank { "Otaku" } ?: "Otaku").take(80),
                    "usernameKey" to profile?.usernameKey?.take(24),
                    "nameSet" to (profile?.nameSet == true),
                    "photoUrl" to sanitizeAvatarUrl(profile?.photoUrl),
                    "bio" to (profile?.bio ?: "").take(300),
                    "level" to newLevel,
                    "prestige" to newPrestige,
                    "rankLabel" to newRankLabel,
                    "animeCount" to newAnimeCount,
                    "episodes" to newEpisodes,
                    "reviews" to (profile?.reviews ?: 0L).coerceAtLeast(0L),
                    "verified" to if (isCurrentUserAdmin()) (profile?.verified == true) else false,
                    "customTitle" to profile?.customTitle?.take(50),
                    "statusCnt" to nextStatusCnt,
                    "genreCnt" to nextGenreCnt,
                    "favAnime" to serializeFavAnimeList(profile?.favAnime.orEmpty()),
                    "publicVisible" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(lbRef, createLbPayload)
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

    suspend fun removeWatchlistItem(animeId: Int): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val docPath = "users/$uid/watchlist/$animeId"
        return try {
            val activeUid = requireUserId()
            val userRef = db.collection("users").document(activeUid)
            val lbRef = db.collection("leaderboard").document(activeUid)
            val privateRef = userRef.collection("watchlist").document(animeId.toString())
            val publicRef = lbRef.collection("watchlist").document(animeId.toString())

            val existing = privateRef.getServerFirst()
            val userSnap = userRef.getServerFirst()
            val lbSnap = lbRef.getServerFirst()

            val batch = db.batch()
            batch.delete(privateRef)
            batch.delete(publicRef)

            if (existing.exists()) {
                val prevEntry = existing.toObject(
                    WatchlistEntry::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                val prevStatus = prevEntry?.watchStatus ?: WatchStatus.WATCHING
                val prevEpisodes = (prevEntry?.episodesWatched ?: 0L).coerceAtLeast(0L)
                val prevGenres = prevEntry?.genres
                    ?.map { it.trim().take(40) }
                    ?.filter { it.isNotEmpty() }
                    ?.distinct()
                    ?.take(10)
                    .orEmpty()

                val dCompleted = if (prevStatus == WatchStatus.COMPLETED) -1L else 0L
                val dEpisodes = -prevEpisodes

                val prevAnimeCount = (userSnap.getLong("animeCount") ?: 0L).coerceAtLeast(0L)
                val prevUserEpisodes = (userSnap.getLong("episodes") ?: 0L).coerceAtLeast(0L)
                val newAnimeCount = (prevAnimeCount + dCompleted).coerceAtLeast(0L)
                val newEpisodes = (prevUserEpisodes + dEpisodes).coerceAtLeast(0L)
                val safeDCompleted = newAnimeCount - prevAnimeCount
                val safeDEpisodes = newEpisodes - prevUserEpisodes
                val newLevel = RankSystem.levelFrom(newAnimeCount.toInt()).toLong()
                val newPrestige = RankSystem.prestigeOf(newAnimeCount.toInt()).toLong()
                val newRankLabel = RankSystem.getRank(newLevel.toInt()).label.take(40)

                val curStatusMap = userSnap.readLongMap("statusCnt")
                val curGenreMap = userSnap.readLongMap("genreCnt")

                val userUpdates = mutableListOf<Pair<FieldPath, Any>>()
                val lbUpdates = mutableListOf<Pair<FieldPath, Any>>()

                userUpdates.add(FieldPath.of("idx", animeId.toString()) to FieldValue.delete())

                val curStVal = (curStatusMap[prevStatus.statusKey] ?: 0L).coerceAtLeast(0L)
                val stValue: Any = if (curStVal > 0L) FieldValue.increment(-1L) else 0L
                userUpdates.add(FieldPath.of("statusCnt", prevStatus.statusKey) to stValue)
                lbUpdates.add(FieldPath.of("statusCnt", prevStatus.statusKey) to stValue)

                if (prevStatus == WatchStatus.COMPLETED) {
                    for (genre in prevGenres) {
                        val curGVal = (curGenreMap[genre] ?: 0L).coerceAtLeast(0L)
                        val gValue: Any = if (curGVal > 0L) FieldValue.increment(-1L) else 0L
                        val fp = FieldPath.of("genreCnt", genre)
                        userUpdates.add(fp to gValue)
                        lbUpdates.add(fp to gValue)
                    }
                }

                if (safeDCompleted != 0L) {
                    userUpdates.add(FieldPath.of("animeCount") to FieldValue.increment(safeDCompleted))
                    lbUpdates.add(FieldPath.of("animeCount") to FieldValue.increment(safeDCompleted))
                }
                if (safeDEpisodes != 0L) {
                    userUpdates.add(FieldPath.of("episodes") to FieldValue.increment(safeDEpisodes))
                    lbUpdates.add(FieldPath.of("episodes") to FieldValue.increment(safeDEpisodes))
                }
                userUpdates.add(FieldPath.of("level") to newLevel)
                userUpdates.add(FieldPath.of("prestige") to newPrestige)
                userUpdates.add(FieldPath.of("updatedAt") to FieldValue.serverTimestamp())
                batch.updateFieldPaths(userRef, userUpdates)

                if (lbSnap.exists()) {
                    lbUpdates.add(FieldPath.of("level") to newLevel)
                    lbUpdates.add(FieldPath.of("prestige") to newPrestige)
                    lbUpdates.add(FieldPath.of("rankLabel") to newRankLabel)
                    lbUpdates.add(FieldPath.of("updatedAt") to FieldValue.serverTimestamp())
                    batch.updateFieldPaths(lbRef, lbUpdates)
                }
            } else if (userSnap.exists()) {
                batch.update(
                    userRef,
                    FieldPath.of("idx", animeId.toString()),
                    FieldValue.delete(),
                    FieldPath.of("updatedAt"),
                    FieldValue.serverTimestamp()
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleFavoriteAnime(media: AniListMedia): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val docPath = "users/$uid"
        return try {
            val activeUid = requireUserId()
            require(media.id >= 1) { "Invalid anime ID." }
            val userRef = db.collection("users").document(activeUid)
            val lbRef = db.collection("leaderboard").document(activeUid)

            val userSnap = userRef.getServerFirst()
            val lbSnap = lbRef.getServerFirst()

            val currentFavs = userSnap.readFavAnimeList()
            val targetId = media.id.toLong()
            val alreadyFav = currentFavs.any { it.id == targetId }
            val nextFavs: List<FavoriteAnime> = if (alreadyFav) {
                currentFavs.filterNot { it.id == targetId }
            } else {
                if (currentFavs.size >= 5) {
                    return Result.failure(IllegalStateException("Top 5 is full. Remove one first."))
                }
                val poster = (media.coverImage?.extraLarge ?: media.coverImage?.large)
                    ?.trim()?.takeIf { it.isNotEmpty() }?.take(500)
                val nextItem = FavoriteAnime(
                    id = targetId,
                    title = media.displayTitle.trim().ifBlank { "Anime #$targetId" }.take(200),
                    poster = poster
                )
                currentFavs + nextItem
            }

            val serialized = serializeFavAnimeList(nextFavs)
            val batch = db.batch()
            batch.update(
                userRef,
                mapOf(
                    "favAnime" to serialized,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (lbSnap.exists()) {
                batch.update(
                    lbRef,
                    mapOf(
                        "favAnime" to serialized,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val profile = userSnap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                val safeLevel = (profile?.level ?: 1L).coerceIn(1L, RankSystem.MAX_LEVEL.toLong())
                val safePrestige = (profile?.prestige ?: 0L).coerceIn(0L, 1000L)
                val createLbPayload = mapOf(
                    "uid" to activeUid,
                    "displayName" to (profile?.displayName?.ifBlank { "Otaku" } ?: "Otaku").take(80),
                    "usernameKey" to profile?.usernameKey?.take(24),
                    "nameSet" to (profile?.nameSet == true),
                    "photoUrl" to sanitizeAvatarUrl(profile?.photoUrl),
                    "bio" to (profile?.bio ?: "").take(300),
                    "level" to safeLevel,
                    "prestige" to safePrestige,
                    "rankLabel" to RankSystem.getRank(safeLevel.toInt()).label.take(40),
                    "animeCount" to (profile?.animeCount ?: 0L).coerceAtLeast(0L),
                    "episodes" to (profile?.episodes ?: 0L).coerceAtLeast(0L),
                    "reviews" to (profile?.reviews ?: 0L).coerceAtLeast(0L),
                    "verified" to if (isCurrentUserAdmin()) (profile?.verified == true) else false,
                    "customTitle" to profile?.customTitle?.take(50),
                    "statusCnt" to profile?.statusCnt.orEmpty(),
                    "genreCnt" to profile?.genreCnt.orEmpty(),
                    "favAnime" to serialized,
                    "publicVisible" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(lbRef, createLbPayload)
            }
            batch.commit().await()
            Result.success(!alreadyFav)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun adjustReviewCount(uid: String, reviewsDelta: Int) {
        if (reviewsDelta == 0) return
        val userRef = db.collection("users").document(uid)
        val lbRef = db.collection("leaderboard").document(uid)
        val userSnap = userRef.getServerFirst()
        val lbSnap = lbRef.getServerFirst()
        val currentReviews = (userSnap.getLong("reviews") ?: 0L).coerceAtLeast(0L)
        val nextReviews = (currentReviews + reviewsDelta.toLong()).coerceAtLeast(0L)
        val batch = db.batch()
        batch.update(
            userRef,
            mapOf(
                "reviews" to nextReviews,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        if (lbSnap.exists()) {
            batch.update(
                lbRef,
                mapOf(
                    "reviews" to nextReviews,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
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
                adjustReviewCount(activeUid, reviewsDelta = 1)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitAnimeReview(
        profile: UserProfile,
        animeId: Int,
        animeTitle: String,
        animeCoverUrl: String?,
        story: Double,
        sound: Double,
        art: Double,
        text: String,
        spoiler: Boolean
    ): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val postId = "r_${uid}_$animeId"
        val docPath = "posts/$postId"
        return try {
            val activeUid = requireUserId()
            require(!profile.banned) { "Your account is suspended from posting." }
            require(animeId >= 1) { "Invalid anime." }
            val trimmed = text.trim().take(2000)
            require(trimmed.length >= 10) { "Write at least 10 characters for a review." }

            val safeStory = (story.coerceIn(0.0, 10.0) * 10.0).roundToInt() / 10.0
            val safeSound = (sound.coerceIn(0.0, 10.0) * 10.0).roundToInt() / 10.0
            val safeArt = (art.coerceIn(0.0, 10.0) * 10.0).roundToInt() / 10.0
            val overallScore = (((safeStory + safeSound + safeArt) / 3.0) * 10.0).roundToInt() / 10.0

            val safeLevel = profile.level.coerceIn(1L, RankSystem.MAX_LEVEL.toLong())
            val safePrestige = profile.prestige.coerceIn(0L, 1000L)
            val rankLabel = RankSystem.getRank(safeLevel.toInt()).label.take(40)
            val ratingsMap = mapOf(
                "story" to safeStory,
                "sound" to safeSound,
                "art" to safeArt
            )

            val actualPostId = "r_${activeUid}_$animeId"
            val docRef = db.collection("posts").document(actualPostId)
            val existing = docRef.get().await()
            val isUpdate = existing.exists()

            if (isUpdate) {
                val updateMap = mapOf(
                    "authorName" to profile.displayName.ifBlank { "Otaku" }.take(80),
                    "authorPhotoUrl" to sanitizeAvatarUrl(profile.photoUrl),
                    "authorLevel" to safeLevel,
                    "authorPrestige" to safePrestige,
                    "authorRankLabel" to rankLabel,
                    "text" to trimmed,
                    "ratings" to ratingsMap,
                    "score" to overallScore,
                    "spoiler" to spoiler,
                    "editedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updateMap).await()
            } else {
                val createMap = mapOf(
                    "uid" to activeUid,
                    "authorName" to profile.displayName.ifBlank { "Otaku" }.take(80),
                    "authorPhotoUrl" to sanitizeAvatarUrl(profile.photoUrl),
                    "authorLevel" to safeLevel,
                    "authorPrestige" to safePrestige,
                    "authorRankLabel" to rankLabel,
                    "authorVerified" to if (isCurrentUserAdmin()) profile.verified else false,
                    "type" to "review",
                    "text" to trimmed,
                    "animeId" to animeId.toLong(),
                    "animeTitle" to animeTitle.trim().ifBlank { "Anime" }.take(200),
                    "animeCoverUrl" to animeCoverUrl?.takeIf { it.isNotBlank() }?.take(500),
                    "ratings" to ratingsMap,
                    "score" to overallScore,
                    "spoiler" to spoiler,
                    "likesCount" to 0L,
                    "commentsCount" to 0L,
                    "publicVisible" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createMap).await()
                adjustReviewCount(activeUid, reviewsDelta = 1)
            }
            Result.success(isUpdate)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> {
        val docPath = "posts/$postId"
        return try {
            val activeUid = requireUserId()
            val docRef = db.collection("posts").document(postId)
            val snap = docRef.get().await()
            val wasMyReview = snap.exists() &&
                snap.getString("uid") == activeUid &&
                snap.getString("type") == "review"
            docRef.delete().await()
            if (wasMyReview) {
                adjustReviewCount(activeUid, reviewsDelta = -1)
            }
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
                        "idx" to emptyMap<String, String>(),
                        "statusCnt" to emptyMap<String, Long>(),
                        "genreCnt" to emptyMap<String, Long>(),
                        "favAnime" to emptyList<Map<String, Any>>(),
                        "statsMigrated" to true,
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
                        "statusCnt" to userSnap.readLongMap("statusCnt"),
                        "genreCnt" to userSnap.readLongMap("genreCnt"),
                        "favAnime" to serializeFavAnimeList(userSnap.readFavAnimeList()),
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
                    "publishedBy" to "Aniriftia Admin",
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
                "authorEmail" to "Aniriftia Admin",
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

    // --- Admin-Approved Community Anime Wallpapers ---
    fun observeApprovedWallpapers(userId: String): Flow<List<WallpaperItem>> = flow {
        val path = "wallpapers"
        emitAll(
            db.collection("wallpapers")
                .whereEqualTo("status", WallpaperStatus.APPROVED.raw)
                .limit(120)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WallpaperItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeMyWallpapers(userId: String): Flow<List<WallpaperItem>> = flow {
        val path = "wallpapers"
        emitAll(
            db.collection("wallpapers")
                .whereEqualTo("uploaderUid", userId)
                .limit(60)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WallpaperItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observePendingWallpapersForAdmin(userId: String): Flow<List<WallpaperItem>> = flow {
        if (!isCurrentUserAdmin()) {
            emit(emptyList())
            return@flow
        }
        val path = "wallpapers"
        emitAll(
            db.collection("wallpapers")
                .whereEqualTo("status", WallpaperStatus.PENDING.raw)
                .limit(80)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WallpaperItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeReportedWallpapersForAdmin(userId: String): Flow<List<WallpaperItem>> = flow {
        if (!isCurrentUserAdmin()) {
            emit(emptyList())
            return@flow
        }
        val path = "wallpapers"
        emitAll(
            db.collection("wallpapers")
                .whereGreaterThan("reportsCount", 0L)
                .limit(60)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WallpaperItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.reportsCount }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeWallpaperReports(wallpaperId: String, userId: String): Flow<List<WallpaperReport>> {
        if (!isCurrentUserAdmin() || wallpaperId.isBlank()) return flowOf(emptyList())
        val path = "wallpapers/$wallpaperId/reports"
        return db.collection("wallpapers").document(wallpaperId).collection("reports")
            .limit(50)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    WallpaperReport::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                handleFlowError(error, OperationType.LIST, path, userId)
                throw error
            }
    }

    suspend fun submitWallpaper(
        profile: UserProfile,
        title: String,
        animeTitle: String,
        category: WallpaperCategory,
        imageUrl: String
    ): Result<Unit> {
        val docRef = db.collection("wallpapers").document()
        val docPath = "wallpapers/${docRef.id}"
        return try {
            val uid = requireUserId()
            val validationError = WallpaperUtils.validateSubmission(title, animeTitle, imageUrl)
            require(validationError == null) { validationError ?: "Invalid wallpaper." }

            val safeCategory = if (category == WallpaperCategory.ALL) WallpaperCategory.MOBILE else category
            val payload = mapOf(
                "uploaderUid" to uid,
                "uploaderName" to profile.displayName.ifBlank { "Otaku" }.take(80),
                "uploaderPhotoUrl" to sanitizeAvatarUrl(profile.photoUrl),
                "uploaderLevel" to profile.level.coerceIn(0L, 1050L),
                "title" to title.trim().take(120),
                "animeTitle" to animeTitle.trim().take(120),
                "category" to safeCategory.label,
                "imageUrl" to imageUrl.trim(),
                "status" to WallpaperStatus.PENDING.raw,
                "downloadsCount" to 0L,
                "reportsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun incrementWallpaperDownload(wallpaperId: String): Result<Unit> {
        val docPath = "wallpapers/$wallpaperId"
        return try {
            requireUserId()
            db.collection("wallpapers").document(wallpaperId).update(
                mapOf(
                    "downloadsCount" to FieldValue.increment(1L),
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

    suspend fun reportWallpaper(
        wallpaperId: String,
        wallpaperTitle: String,
        reporterProfile: UserProfile,
        reason: String,
        details: String
    ): Result<Unit> {
        val wpRef = db.collection("wallpapers").document(wallpaperId)
        val docPath = "wallpapers/$wallpaperId"
        return try {
            val uid = requireUserId()
            val safeReason = reason.trim().take(80)
            require(safeReason.length >= 2) { "Please select a report reason." }
            val reportRef = wpRef.collection("reports").document(uid)
            if (reportRef.get().await().exists()) {
                return Result.failure(IllegalStateException("You already reported this wallpaper."))
            }

            val cleanDetails = details.trim().take(300)
            val reportPayload = buildMap<String, Any> {
                put("wallpaperId", wallpaperId)
                put("reporterUid", uid)
                put("reporterName", reporterProfile.displayName.ifBlank { "Otaku" }.take(80))
                put("reason", safeReason)
                if (cleanDetails.isNotEmpty()) put("details", cleanDetails)
                put("wallpaperTitle", wallpaperTitle.ifBlank { "Wallpaper" }.take(120))
                put("createdAt", FieldValue.serverTimestamp())
            }

            db.runBatch { batch ->
                batch.set(reportRef, reportPayload)
                batch.update(
                    wpRef,
                    mapOf(
                        "reportsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWallpaper(wallpaperId: String): Result<Unit> {
        val docPath = "wallpapers/$wallpaperId"
        return try {
            requireUserId()
            db.collection("wallpapers").document(wallpaperId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun moderateWallpaper(
        wallpaperId: String,
        approve: Boolean,
        rejectionReason: String? = null
    ): Result<Unit> {
        val docPath = "wallpapers/$wallpaperId"
        return try {
            requireUserId()
            require(isCurrentUserAdmin()) { "Admin privileges required." }
            val patch = mutableMapOf<String, Any>(
                "status" to if (approve) WallpaperStatus.APPROVED.raw else WallpaperStatus.REJECTED.raw,
                "reviewedBy" to "Aniriftia Admin",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (approve) {
                patch["rejectionReason"] = FieldValue.delete()
            } else {
                val safeReason = rejectionReason?.trim()?.ifBlank { null }?.take(200)
                    ?: "Does not meet community wallpaper guidelines."
                patch["rejectionReason"] = safeReason
            }
            db.collection("wallpapers").document(wallpaperId).update(patch).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun dismissWallpaperReports(wallpaperId: String): Result<Unit> {
        val docPath = "wallpapers/$wallpaperId"
        return try {
            requireUserId()
            require(isCurrentUserAdmin()) { "Admin privileges required." }
            db.collection("wallpapers").document(wallpaperId).update(
                mapOf(
                    "reportsCount" to 0L,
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

    private companion object {
        const val TAG = "AniTrackRepo"
        const val KEY_HOME_ROWS_CACHE = "home_rows_v2"
        const val HOME_CACHE_TTL_MS = 6L * 3600L * 1000L

        val OFFLINE_FALLBACK_CATALOG = listOf(
            AniListMedia(
                id = 16498,
                title = AniListTitle(romaji = "Shingeki no Kyojin", english = "Attack on Titan"),
                coverImage = AniListCoverImage(
                    large = "https://cdn.myanimelist.net/images/anime/10/47347.jpg",
                    extraLarge = "https://cdn.myanimelist.net/images/anime/10/47347l.jpg"
                ),
                episodes = 25,
                airedEpisodes = 25,
                status = "FINISHED",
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
                airedEpisodes = 37,
                status = "FINISHED",
                averageScore = 86,
                seasonYear = 2006,
                format = "TV",
                genres = listOf("Mystery", "Suspense", "Supernatural"),
                studiosList = listOf("Madhouse")
            ),
            AniListMedia(
                id = 5114,
                title = AniListTitle(romaji = "Fullmetal Alchemist: Brotherhood", english = "Fullmetal Alchemist: Brotherhood"),
                coverImage = AniListCoverImage(
                    large = "https://cdn.myanimelist.net/images/anime/1223/96541.jpg",
                    extraLarge = "https://cdn.myanimelist.net/images/anime/1223/96541l.jpg"
                ),
                episodes = 64,
                airedEpisodes = 64,
                status = "FINISHED",
                averageScore = 91,
                seasonYear = 2009,
                format = "TV",
                genres = listOf("Action", "Adventure", "Drama", "Fantasy"),
                studiosList = listOf("Bones")
            ),
            AniListMedia(
                id = 9253,
                title = AniListTitle(romaji = "Steins;Gate", english = "Steins;Gate"),
                coverImage = AniListCoverImage(
                    large = "https://cdn.myanimelist.net/images/anime/5/73199.jpg",
                    extraLarge = "https://cdn.myanimelist.net/images/anime/5/73199l.jpg"
                ),
                episodes = 24,
                airedEpisodes = 24,
                status = "FINISHED",
                averageScore = 90,
                seasonYear = 2011,
                format = "TV",
                genres = listOf("Drama", "Sci-Fi", "Suspense"),
                studiosList = listOf("White Fox")
            )
        )
    }
}
