package com.example.domain

import com.example.data.network.AniListMedia

/**
 * CONTENT FILTER v2 — safe & non-overblocking.
 * Only blocks explicit Hentai / Erotica metadata and whole-word explicit title markers.
 * Includes a >50% batch safety failsafe so normal anime (e.g. "Hero", "Zero", "Ecchi")
 * are never accidentally wiped out.
 */
object ContentFilter {

    private val BLOCKED_RATINGS: Set<String> = setOf(
        "Rx - Hentai"
    )

    private val BLOCKED_GENRES: Set<String> = setOf(
        "Hentai",
        "Erotica"
    )

    private val BLOCKED_WORDS_REGEX = Regex(
        pattern = "\\b(hentai|xxx|r-?18|uncensored)\\b",
        option = RegexOption.IGNORE_CASE
    )

    fun isBlocked(
        rating: String? = null,
        explicitGenres: List<String> = emptyList(),
        genres: List<String> = emptyList(),
        themes: List<String> = emptyList(),
        demographics: List<String> = emptyList(),
        isAdult: Boolean = false,
        titles: List<String?> = emptyList()
    ): Boolean {
        if (isAdult) return true
        val normalizedRating = rating?.trim()
        if (!normalizedRating.isNullOrEmpty() && normalizedRating in BLOCKED_RATINGS) return true
        if (explicitGenres.any { it.isNotBlank() }) return true

        val allLabels = genres + explicitGenres + themes + demographics
        if (allLabels.any { it.trim() in BLOCKED_GENRES }) return true

        val titleText = titles.filterNotNull().joinToString(" ").trim()
        if (titleText.isNotEmpty() && BLOCKED_WORDS_REGEX.containsMatchIn(titleText)) {
            return true
        }
        return false
    }

    fun isBlocked(media: AniListMedia?): Boolean {
        if (media == null) return true
        return isBlocked(
            genres = media.genres,
            isAdult = media.isAdult,
            titles = listOf(media.title?.romaji, media.title?.english, media.title?.native)
        )
    }

    fun <T> filterList(
        list: List<T>,
        isBlockedPredicate: (T) -> Boolean,
        onFailsafeTriggered: ((blockedCount: Int, totalCount: Int) -> Unit)? = null
    ): List<T> {
        if (list.isEmpty()) return list
        val blockedFlags = list.map(isBlockedPredicate)
        val blockedCount = blockedFlags.count { it }
        if (blockedCount.toDouble() / list.size.toDouble() > 0.5) {
            onFailsafeTriggered?.invoke(blockedCount, list.size)
            return list
        }
        return list.filterIndexed { index, _ -> !blockedFlags[index] }
    }
}
