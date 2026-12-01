package com.example.domain

import java.util.Locale

object AnimeEpisodeUtils {

    val KEEP_RELATION_TYPES: Set<String> = setOf(
        "PREQUEL",
        "SEQUEL",
        "PARENT",
        "SIDE_STORY",
        "SPIN_OFF"
    )

    val SUPPORTED_ANILIST_GENRES: Set<String> = setOf(
        "Action",
        "Adventure",
        "Comedy",
        "Drama",
        "Fantasy",
        "Horror",
        "Mystery",
        "Romance",
        "Sci-Fi",
        "Slice of Life",
        "Sports",
        "Supernatural"
    )

    fun normalizeJikanStatus(rawStatus: String?): String {
        return when (rawStatus?.trim()) {
            "Finished Airing" -> "FINISHED"
            "Currently Airing" -> "RELEASING"
            "Not yet aired" -> "NOT_YET_RELEASED"
            else -> rawStatus?.trim().orEmpty()
        }
    }

    fun formatEpisodeLabel(
        episodes: Int?,
        airedEpisodes: Int,
        nextEpisodeNumber: Int? = null
    ): String {
        val total = episodes ?: 0
        val aired = airedEpisodes.coerceAtLeast(0)
        return when {
            total > 0 -> when {
                aired in 1 until total -> "$aired/$total"
                aired == 0 && nextEpisodeNumber == 1 -> "0/$total"
                else -> total.toString()
            }
            aired > 0 -> "${aired}+"
            nextEpisodeNumber != null && nextEpisodeNumber > 1 -> "${nextEpisodeNumber - 1}+"
            else -> "?"
        }
    }

    fun formatWatchProgressLabel(
        watched: Int,
        episodes: Int?,
        airedEpisodes: Int
    ): String {
        val safeWatched = watched.coerceAtLeast(0)
        val total = (episodes ?: 0).coerceAtLeast(0)
        val aired = airedEpisodes.coerceAtLeast(0)
        return when {
            total > 0 && aired in 1 until total -> "$safeWatched / $total ($aired aired)"
            total > 0 -> "$safeWatched / $total"
            aired > 0 -> "$safeWatched / ${aired}+"
            else -> "$safeWatched / ?"
        }
    }

    fun episodeGridTotal(episodes: Int?, airedEpisodes: Int): Int {
        val raw = when {
            episodes != null && episodes > 0 -> episodes
            airedEpisodes > 0 -> airedEpisodes
            else -> 12
        }
        return raw.coerceIn(1, 300)
    }

    fun openEpisodeLimit(
        episodes: Int?,
        airedEpisodes: Int,
        status: String?,
        nextEpisodeNumber: Int? = null
    ): Int {
        return when {
            status == "NOT_YET_RELEASED" -> 0
            status == "RELEASING" && nextEpisodeNumber == 1 && airedEpisodes <= 0 -> 0
            airedEpisodes > 0 && (episodes == null || episodes <= 0 || airedEpisodes < episodes) -> airedEpisodes
            episodes != null && episodes > 0 -> episodes
            else -> 5000
        }
    }

    fun isUnairedBlocked(
        targetEpisode: Int,
        airedEpisodes: Int,
        status: String?,
        nextEpisodeNumber: Int? = null
    ): Boolean {
        if (targetEpisode <= 0) return false
        if (status == "NOT_YET_RELEASED") return true
        if (status == "RELEASING" && nextEpisodeNumber == 1 && airedEpisodes <= 0) return true
        return airedEpisodes > 0 && targetEpisode > airedEpisodes
    }

    fun mapGenreForAniList(jikanGenreName: String?): String? {
        val clean = jikanGenreName?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return when (clean) {
            "All" -> null
            "Suspense" -> "Thriller"
            else -> clean
        }
    }

    fun formatRelationType(rawType: String?): String {
        if (rawType.isNullOrBlank()) return "Related"
        return rawType
            .replace('_', ' ')
            .lowercase(Locale.US)
            .split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
                }
            }
    }

    fun pickRecommendedGenre(animeCount: Long, genreCnt: Map<String, Long>): String? {
        if (animeCount < 3L) return null
        return genreCnt.entries
            .asSequence()
            .filter { (genre, count) -> count > 0L && genre in SUPPORTED_ANILIST_GENRES }
            .maxByOrNull { it.value }
            ?.key
    }
}
