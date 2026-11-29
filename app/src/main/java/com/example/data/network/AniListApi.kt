package com.example.data.network

import com.example.domain.AnimeEpisodeUtils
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
data class AniListError(
    val message: String? = null
)

@JsonClass(generateAdapter = true)
data class AniListResponse(
    val data: AniListData? = null,
    val errors: List<AniListError>? = null
)

@JsonClass(generateAdapter = true)
data class AniListData(
    val Page: AniListPage? = null,
    val Media: AniListMediaDto? = null,
    val airing: AniListPage? = null,
    val popular: AniListPage? = null,
    val top: AniListPage? = null,
    val upcoming: AniListPage? = null
)

@JsonClass(generateAdapter = true)
data class AniListPage(
    val media: List<AniListMediaDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AniListNextAiringEpisode(
    val episode: Int? = null
)

@JsonClass(generateAdapter = true)
data class AniListStudioNode(
    val name: String? = null
)

@JsonClass(generateAdapter = true)
data class AniListStudiosConnection(
    val nodes: List<AniListStudioNode> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AniListRelationNode(
    val id: Int = 0,
    val idMal: Int? = null,
    val type: String? = null,
    val format: String? = null,
    val episodes: Int? = null,
    val status: String? = null,
    val seasonYear: Int? = null,
    val title: AniListTitle? = null,
    val coverImage: AniListCoverImage? = null
)

@JsonClass(generateAdapter = true)
data class AniListRelationEdge(
    val relationType: String? = null,
    val node: AniListRelationNode? = null
)

@JsonClass(generateAdapter = true)
data class AniListRelationsConnection(
    val edges: List<AniListRelationEdge> = emptyList()
)

@JsonClass(generateAdapter = true)
data class RelatedAnimeItem(
    val malId: Int,
    val relationType: String,
    val title: String,
    val coverUrl: String? = null,
    val seasonYear: Int? = null,
    val format: String? = null,
    val episodes: Int? = null,
    val status: String? = null
)

@JsonClass(generateAdapter = true)
data class AniListMediaDto(
    val id: Int = 0,
    val idMal: Int? = null,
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
    val isAdult: Boolean? = null,
    val description: String? = null,
    val siteUrl: String? = null,
    val trailer: AniListTrailer? = null,
    val studios: AniListStudiosConnection? = null,
    val nextAiringEpisode: AniListNextAiringEpisode? = null,
    val relations: AniListRelationsConnection? = null
) {
    fun toAniListMediaOrNull(): AniListMedia? {
        val malId = idMal ?: return null
        if (malId <= 0) return null
        val nextEp = nextAiringEpisode?.episode
        val computedAired = when {
            nextEp != null && nextEp > 0 -> (nextEp - 1).coerceAtLeast(0)
            status == "FINISHED" -> (episodes ?: 0).coerceAtLeast(0)
            else -> 0
        }
        val studioNames = studios?.nodes?.mapNotNull { it.name?.trim()?.takeIf(String::isNotEmpty) }.orEmpty()
        val relatedItems = relations?.edges.orEmpty()
            .asSequence()
            .filter { edge ->
                val rel = edge.relationType
                val node = edge.node
                rel != null &&
                    rel in AnimeEpisodeUtils.KEEP_RELATION_TYPES &&
                    node?.type == "ANIME" &&
                    (node.idMal ?: 0) > 0
            }
            .mapNotNull { edge ->
                val node = edge.node ?: return@mapNotNull null
                val relMalId = node.idMal ?: return@mapNotNull null
                val titleText = node.title?.english?.takeIf { it.isNotBlank() }
                    ?: node.title?.romaji?.takeIf { it.isNotBlank() }
                    ?: node.title?.native?.takeIf { it.isNotBlank() }
                    ?: "Related Anime"
                RelatedAnimeItem(
                    malId = relMalId,
                    relationType = edge.relationType ?: "RELATED",
                    title = titleText,
                    coverUrl = node.coverImage?.extraLarge ?: node.coverImage?.large ?: node.coverImage?.medium,
                    seasonYear = node.seasonYear,
                    format = node.format,
                    episodes = node.episodes,
                    status = node.status
                )
            }
            .distinctBy { it.malId }
            .toList()

        return AniListMedia(
            id = malId,
            alId = id.takeIf { it > 0 },
            title = title,
            coverImage = coverImage,
            bannerImage = bannerImage,
            episodes = episodes?.takeIf { it > 0 },
            airedEpisodes = computedAired,
            averageScore = averageScore,
            popularity = popularity,
            status = status,
            seasonYear = seasonYear,
            format = format,
            genres = genres,
            isAdult = isAdult == true,
            description = description,
            siteUrl = siteUrl ?: "https://myanimelist.net/anime/$malId",
            trailer = trailer,
            studiosList = studioNames,
            relations = relatedItems
        )
    }
}

@JsonClass(generateAdapter = true)
data class AniListMedia(
    val id: Int = 0,
    val alId: Int? = null,
    val title: AniListTitle? = null,
    val coverImage: AniListCoverImage? = null,
    val bannerImage: String? = null,
    val episodes: Int? = null,
    val airedEpisodes: Int = 0,
    val averageScore: Int? = null,
    val popularity: Int? = null,
    val status: String? = null,
    val seasonYear: Int? = null,
    val format: String? = null,
    val genres: List<String> = emptyList(),
    val isAdult: Boolean = false,
    val description: String? = null,
    val siteUrl: String? = null,
    val trailer: AniListTrailer? = null,
    val studiosList: List<String> = emptyList(),
    val relations: List<RelatedAnimeItem> = emptyList()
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
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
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
    val medium: String? = null,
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

        private const val MEDIA_FRAGMENT = """
            fragment F on Media {
              id
              idMal
              title { romaji english native }
              coverImage { medium large extraLarge }
              bannerImage
              episodes
              averageScore
              popularity
              status
              seasonYear
              format
              genres
              isAdult
              studios(isMain: true) { nodes { name } }
              description(asHtml: false)
              siteUrl
              trailer { id site }
              nextAiringEpisode { episode }
            }
        """

        const val HOME_QUERY = """
            $MEDIA_FRAGMENT
            query {
              airing: Page(perPage: 30) {
                media(type: ANIME, status: RELEASING, format_in: [TV, MOVIE, ONA], sort: POPULARITY_DESC, isAdult: false) { ...F }
              }
              popular: Page(perPage: 30) {
                media(type: ANIME, format_in: [TV, MOVIE, ONA], sort: POPULARITY_DESC, isAdult: false) { ...F }
              }
              top: Page(perPage: 30) {
                media(type: ANIME, format_in: [TV, MOVIE, ONA], sort: SCORE_DESC, isAdult: false) { ...F }
              }
              upcoming: Page(perPage: 30) {
                media(type: ANIME, status: NOT_YET_RELEASED, sort: POPULARITY_DESC, isAdult: false) { ...F }
              }
            }
        """

        const val DETAIL_WITH_RELATIONS_QUERY = """
            $MEDIA_FRAGMENT
            query (${'$'}id: Int) {
              Media(idMal: ${'$'}id, type: ANIME) {
                ...F
                relations {
                  edges {
                    relationType
                    node {
                      id
                      idMal
                      type
                      format
                      episodes
                      status
                      seasonYear
                      title { romaji english native }
                      coverImage { medium large extraLarge }
                    }
                  }
                }
              }
            }
        """

        const val GENRE_REC_QUERY = """
            $MEDIA_FRAGMENT
            query (${'$'}genre: String) {
              Page(perPage: 30) {
                media(
                  type: ANIME,
                  genre: ${'$'}genre,
                  sort: SCORE_DESC,
                  isAdult: false,
                  format_in: [TV, MOVIE, ONA],
                  popularity_greater: 20000
                ) {
                  ...F
                }
              }
            }
        """

        const val DISCOVER_QUERY = """
            $MEDIA_FRAGMENT
            query (${'$'}page: Int, ${'$'}perPage: Int, ${'$'}sort: [MediaSort], ${'$'}search: String) {
              Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                media(type: ANIME, sort: ${'$'}sort, search: ${'$'}search, isAdult: false) {
                  ...F
                }
              }
            }
        """
    }
}
