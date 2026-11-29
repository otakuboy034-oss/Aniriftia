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

    fun formatEpisodeLabel(episodes: Int?, airedEpisodes: Int): String {
        val total = episodes ?: 0
        val aired = airedEpisodes.coerceAtLeast(0)
        return when {
            total > 0 -> if (aired in 1 until total) "$aired/$total" else total.toString()
            aired > 0 -> "${aired}+"
            else -> "?"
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

    fun openEpisodeLimit(episodes: Int?, airedEpisodes: Int, status: String?): Int {
        val total = episodeGridTotal(episodes, airedEpisodes)
        return when {
            status == "NOT_YET_RELEASED" -> 0
            airedEpisodes in 1 until total -> airedEpisodes
            else -> total
        }
    }

    fun isUnairedBlocked(targetEpisode: Int, airedEpisodes: Int, status: String?): Boolean {
        if (targetEpisode <= 0) return false
        if (status == "NOT_YET_RELEASED") return true
        return airedEpisodes > 0 && targetEpisode > airedEpisodes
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
