package com.example.data.network

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GraphQlRequest(
    val query: String,
    val variables: Map<String, Any?> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class AniListResponse(
    val data: AniListData? = null
)

@JsonClass(generateAdapter = true)
data class AniListData(
    val Page: AniListPage? = null
)

@JsonClass(generateAdapter = true)
data class AniListPage(
    val media: List<AniListMedia> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AniListMedia(
    val id: Int = 0,
    val title: AniListTitle? = null,
    val coverImage: AniListCoverImage? = null,
    val bannerImage: String? = null,
    val episodes: Int? = null,
    val averageScore: Int? = null,
    val popularity: Int? = null,
    val status: String? = null,
    val seasonYear: Int? = null,
    val format: String? = null,
    val genres: List<String> = emptyList(),
    val description: String? = null,
    val siteUrl: String? = null,
    val trailer: AniListTrailer? = null,
    val studiosList: List<String> = emptyList()
) {
    val displayTitle: String
        get() = title?.english?.takeIf { it.isNotBlank() }
            ?: title?.romaji?.takeIf { it.isNotBlank() }
            ?: title?.native
            ?: "Unknown Anime"

    val cleanDescription: String
        get() = description
            ?.replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            ?.replace(Regex("<[^>]+>"), "")
            ?.trim()
            ?: "No synopsis available yet."

    val youtubeTrailerUrl: String?
        get() = if (trailer?.site?.equals("youtube", ignoreCase = true) == true && !trailer.id.isNullOrBlank()) {
            "https://www.youtube.com/watch?v=${trailer.id}"
        } else null
}

@JsonClass(generateAdapter = true)
data class AniListTitle(
    val romaji: String? = null,
    val english: String? = null,
    val native: String? = null
)

@JsonClass(generateAdapter = true)
data class AniListCoverImage(
    val large: String? = null,
    val extraLarge: String? = null
)

@JsonClass(generateAdapter = true)
data class AniListTrailer(
    val id: String? = null,
    val site: String? = null
)

interface AniListApi {
    @POST(".")
    suspend fun queryAnime(@Body body: GraphQlRequest): AniListResponse

    companion object {
        private const val BASE_URL = "https://graphql.anilist.co/"

        fun create(): AniListApi {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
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
                .create(AniListApi::class.java)
        }

        const val DISCOVER_QUERY = """
            query (${'$'}page: Int, ${'$'}perPage: Int, ${'$'}sort: [MediaSort], ${'$'}search: String) {
              Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                media(type: ANIME, sort: ${'$'}sort, search: ${'$'}search, isAdult: false) {
                  id
                  title { romaji english native }
                  coverImage { large extraLarge }
                  bannerImage
                  episodes
                  averageScore
                  popularity
                  status
                  seasonYear
                  format
                  genres
                  description(asHtml: false)
                  siteUrl
                  trailer { id site }
                }
              }
            }
        """
    }
}
