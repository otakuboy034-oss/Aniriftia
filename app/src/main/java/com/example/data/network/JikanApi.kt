package com.example.data.network

import com.example.domain.AnimeEpisodeUtils
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class JikanPagination(
    @Json(name = "last_visible_page") val lastVisiblePage: Int = 1,
    @Json(name = "has_next_page") val hasNextPage: Boolean = false
)

@JsonClass(generateAdapter = true)
data class JikanListResponse<T>(
    val data: List<T> = emptyList(),
    val pagination: JikanPagination? = null
)

@JsonClass(generateAdapter = true)
data class JikanSingleResponse<T>(
    val data: T? = null
)

@JsonClass(generateAdapter = true)
data class JikanAnimeDto(
    @Json(name = "mal_id") val malId: Int = 0,
    val title: String? = null,
    @Json(name = "title_english") val titleEnglish: String? = null,
    @Json(name = "title_japanese") val titleJapanese: String? = null,
    val images: JikanImages? = null,
    val trailer: JikanTrailer? = null,
    val episodes: Int? = null,
    val score: Double? = null,
    val year: Int? = null,
    val type: String? = null,
    val status: String? = null,
    val rating: String? = null,
    val synopsis: String? = null,
    val url: String? = null,
    val genres: List<JikanNamedItem> = emptyList(),
    @Json(name = "explicit_genres") val explicitGenres: List<JikanNamedItem> = emptyList(),
    val themes: List<JikanNamedItem> = emptyList(),
    val demographics: List<JikanNamedItem> = emptyList(),
    val studios: List<JikanNamedItem> = emptyList()
) {
    fun hasPoster(): Boolean {
        return !(images?.jpg?.largeImageUrl
            ?: images?.jpg?.imageUrl
            ?: images?.webp?.largeImageUrl
            ?: images?.webp?.imageUrl).isNullOrBlank()
    }

    fun isExplicitlyBlocked(): Boolean {
        return com.example.domain.ContentFilter.isBlocked(
            rating = rating,
            explicitGenres = explicitGenres.mapNotNull { it.name },
            genres = genres.mapNotNull { it.name },
            themes = themes.mapNotNull { it.name },
            demographics = demographics.mapNotNull { it.name },
            titles = listOf(title, titleEnglish, titleJapanese)
        )
    }

    fun toAniListMedia(): AniListMedia {
        val studioNames = studios.mapNotNull { it.name }
        val banner = trailer?.images?.maximumImageUrl
            ?: images?.jpg?.largeImageUrl
            ?: images?.jpg?.imageUrl
        val normalizedStatus = AnimeEpisodeUtils.normalizeJikanStatus(status)
        val computedAired = if (normalizedStatus == "FINISHED") (episodes ?: 0).coerceAtLeast(0) else 0
        return AniListMedia(
            id = malId,
            title = AniListTitle(
                romaji = title,
                english = titleEnglish ?: title,
                native = titleJapanese
            ),
            coverImage = AniListCoverImage(
                large = images?.jpg?.imageUrl ?: images?.webp?.imageUrl,
                extraLarge = images?.jpg?.largeImageUrl ?: images?.webp?.largeImageUrl ?: images?.jpg?.imageUrl
            ),
            bannerImage = banner,
            episodes = episodes?.takeIf { it > 0 },
            airedEpisodes = computedAired,
            averageScore = score?.let { (it * 10.0).toInt().coerceIn(0, 100) },
            popularity = null,
            status = normalizedStatus.ifBlank { null },
            seasonYear = year,
            format = type ?: "TV",
            genres = genres.mapNotNull { it.name },
            description = synopsis,
            siteUrl = url ?: "https://myanimelist.net/anime/$malId",
            trailer = trailer?.youtubeId?.let { AniListTrailer(id = it, site = "youtube") },
            studiosList = studioNames
        )
    }
}

@JsonClass(generateAdapter = true)
data class JikanImages(
    val jpg: JikanImageUrls? = null,
    val webp: JikanImageUrls? = null
)

@JsonClass(generateAdapter = true)
data class JikanImageUrls(
    @Json(name = "image_url") val imageUrl: String? = null,
    @Json(name = "large_image_url") val largeImageUrl: String? = null,
    @Json(name = "maximum_image_url") val maximumImageUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class JikanTrailer(
    @Json(name = "youtube_id") val youtubeId: String? = null,
    val images: JikanImageUrls? = null
)

@JsonClass(generateAdapter = true)
data class JikanNamedItem(
    @Json(name = "mal_id") val malId: Int = 0,
    val name: String? = null
)

@JsonClass(generateAdapter = true)
data class JikanCharacterWrapper(
    val character: JikanCharacterInfo? = null,
    val role: String? = null,
    val favorites: Int = 0
)

@JsonClass(generateAdapter = true)
data class JikanCharacterInfo(
    @Json(name = "mal_id") val malId: Int = 0,
    val name: String? = null,
    val images: JikanImages? = null
)

data class AnimeCharacterItem(
    val charId: Int,
    val name: String,
    val role: String,
    val imageUrl: String?,
    val favorites: Int
)

@JsonClass(generateAdapter = true)
data class JikanStreamingLink(
    val name: String? = null,
    val url: String? = null
)

data class StreamingLink(
    val name: String,
    val url: String
)

data class JikanGenreOption(
    val name: String,
    val id: Int
)

object JikanGenres {
    val ALL: List<JikanGenreOption> = listOf(
        JikanGenreOption("All", 0),
        JikanGenreOption("Action", 1),
        JikanGenreOption("Adventure", 2),
        JikanGenreOption("Comedy", 4),
        JikanGenreOption("Drama", 8),
        JikanGenreOption("Fantasy", 10),
        JikanGenreOption("Horror", 14),
        JikanGenreOption("Mystery", 7),
        JikanGenreOption("Romance", 22),
        JikanGenreOption("Sci-Fi", 24),
        JikanGenreOption("Slice of Life", 36),
        JikanGenreOption("Sports", 30),
        JikanGenreOption("Supernatural", 37),
        JikanGenreOption("Suspense", 41)
    )
}

interface JikanApi {
    @GET("top/anime")
    suspend fun getTopAnime(
        @Query("filter") filter: String? = null,
        @Query("limit") limit: Int = 25,
        @Query("sfw") sfw: Boolean = true
    ): JikanListResponse<JikanAnimeDto>

    @GET("seasons/now")
    suspend fun getSeasonalNow(
        @Query("limit") limit: Int = 25,
        @Query("sfw") sfw: Boolean = true
    ): JikanListResponse<JikanAnimeDto>

    @GET("seasons/upcoming")
    suspend fun getSeasonalUpcoming(
        @Query("limit") limit: Int = 25,
        @Query("sfw") sfw: Boolean = true
    ): JikanListResponse<JikanAnimeDto>

    @GET("anime")
    suspend fun searchAnime(
        @Query("page") page: Int = 1,
        @Query("q") query: String? = null,
        @Query("genres") genres: Int? = null,
        @Query("order_by") orderBy: String? = "members",
        @Query("sort") sort: String? = "desc",
        @Query("limit") limit: Int = 24,
        @Query("sfw") sfw: Boolean = true
    ): JikanListResponse<JikanAnimeDto>

    @GET("anime/{id}")
    suspend fun getAnimeById(
        @Path("id") animeId: Int
    ): JikanSingleResponse<JikanAnimeDto>

    @GET("anime/{id}/characters")
    suspend fun getAnimeCharacters(
        @Path("id") animeId: Int
    ): JikanListResponse<JikanCharacterWrapper>

    @GET("anime/{id}/streaming")
    suspend fun getAnimeStreaming(
        @Path("id") animeId: Int
    ): JikanListResponse<JikanStreamingLink>

    companion object {
        private const val BASE_URL = "https://api.jikan.moe/v4/"

        fun create(): JikanApi {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            val client = OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(8, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val req = chain.request().newBuilder()
                        .header("Accept", "application/json")
                        .header("User-Agent", "Aniriftia-Android/1.0")
                        .build()
                    chain.proceed(req)
                }
                .addInterceptor(logging)
                .build()
            val moshi = Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()
            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(JikanApi::class.java)
        }
    }
}
