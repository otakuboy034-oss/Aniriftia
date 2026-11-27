package com.example.domain

import androidx.compose.ui.graphics.Color

data class RankTier(
    val tier: String,
    val sub: String,
    val minLevel: Int,
    val maxLevel: Int,
    val accentColor: Color,
    val badgeTag: String
) {
    val label: String
        get() = if (sub.isNotBlank()) "$tier $sub" else tier
}

data class NextRankProgress(
    val nextRank: RankTier,
    val progressFraction: Float,
    val levelsRemaining: Int
)

data class RankPerks(
    val tierName: String,
    val canReview: Boolean,
    val canComment: Boolean,
    val hasProfileFrame: Boolean,
    val hasCustomTitle: Boolean,
    val hasVerifiedCrown: Boolean,
    val summary: String
)

object RankSystem {
    const val ADMIN_EMAIL = "lawlie147@gmail.com"

    val RANKS: List<RankTier> = listOf(
        RankTier("Warrior", "III", 1, 10, Color(0xFF9CA3AF), "W3"),
        RankTier("Warrior", "II", 11, 20, Color(0xFF9CA3AF), "W2"),
        RankTier("Warrior", "I", 21, 30, Color(0xFF9CA3AF), "W1"),
        RankTier("Elite", "III", 31, 50, Color(0xFF60A5FA), "E3"),
        RankTier("Elite", "II", 51, 70, Color(0xFF60A5FA), "E2"),
        RankTier("Elite", "I", 71, 90, Color(0xFF60A5FA), "E1"),
        RankTier("Master", "III", 91, 115, Color(0xFF34D399), "M3"),
        RankTier("Master", "II", 116, 140, Color(0xFF34D399), "M2"),
        RankTier("Master", "I", 141, 170, Color(0xFF34D399), "M1"),
        RankTier("Grandmaster", "III", 171, 200, Color(0xFFA78BFA), "GM3"),
        RankTier("Grandmaster", "II", 201, 235, Color(0xFFA78BFA), "GM2"),
        RankTier("Grandmaster", "I", 236, 270, Color(0xFFA78BFA), "GM1"),
        RankTier("Epic", "III", 271, 310, Color(0xFFF472B6), "EP3"),
        RankTier("Epic", "II", 311, 350, Color(0xFFF472B6), "EP2"),
        RankTier("Epic", "I", 351, 400, Color(0xFFF472B6), "EP1"),
        RankTier("Legend", "III", 401, 450, Color(0xFFFB923C), "L3"),
        RankTier("Legend", "II", 451, 500, Color(0xFFFB923C), "L2"),
        RankTier("Legend", "I", 501, 570, Color(0xFFFB923C), "L1"),
        RankTier("Mythic", "", 571, 650, Color(0xFF22D3EE), "MY"),
        RankTier("Mythic", "Honor", 651, 750, Color(0xFF22D3EE), "MH"),
        RankTier("Mythic", "Glory", 751, 850, Color(0xFFFBBF24), "MG"),
        RankTier("Mythic", "Immortal", 851, 950, Color(0xFFF43F5E), "MI"),
        RankTier("Mythical Glory", "", 951, 1000, Color(0xFFEF4444), "TOP")
    )

    fun getRank(level: Int): RankTier {
        val clamped = level.coerceIn(1, 1000)
        return RANKS.firstOrNull { clamped in it.minLevel..it.maxLevel } ?: RANKS.first()
    }

    fun nextRank(level: Int): NextRankProgress? {
        val clamped = level.coerceIn(1, 1000)
        val current = getRank(clamped)
        val idx = RANKS.indexOf(current)
        if (idx < 0 || idx >= RANKS.lastIndex) return null
        val next = RANKS[idx + 1]
        val span = (next.minLevel - current.minLevel).coerceAtLeast(1)
        val done = (clamped - current.minLevel).coerceAtLeast(0)
        val fraction = (done.toFloat() / span.toFloat()).coerceIn(0f, 1f)
        return NextRankProgress(
            nextRank = next,
            progressFraction = fraction,
            levelsRemaining = (next.minLevel - clamped).coerceAtLeast(0)
        )
    }

    /**
     * Computes Level 1..1000 smoothly from tracked anime, watched episodes, and authored reviews.
     */
    fun computeLevel(animeCount: Int, episodes: Int, reviews: Int): Int {
        val xp = (animeCount.coerceAtLeast(0) * 6) +
            (episodes.coerceAtLeast(0) * 1) +
            (reviews.coerceAtLeast(0) * 10)
        return (1 + xp / 2).coerceIn(1, 1000)
    }

    fun perksFor(level: Int): RankPerks {
        val tier = getRank(level).tier
        return when (tier) {
            "Warrior" -> RankPerks(
                tierName = tier,
                canReview = true,
                canComment = true,
                hasProfileFrame = false,
                hasCustomTitle = false,
                hasVerifiedCrown = false,
                summary = "Watchlist sync, community reviews & starter badge"
            )
            "Elite" -> RankPerks(
                tierName = tier,
                canReview = true,
                canComment = true,
                hasProfileFrame = false,
                hasCustomTitle = false,
                hasVerifiedCrown = false,
                summary = "Featured review highlights & Elite cobalt crest"
            )
            "Master", "Grandmaster", "Epic" -> RankPerks(
                tierName = tier,
                canReview = true,
                canComment = true,
                hasProfileFrame = false,
                hasCustomTitle = false,
                hasVerifiedCrown = false,
                summary = "Glowing tier crest & priority leaderboard flair"
            )
            "Legend" -> RankPerks(
                tierName = tier,
                canReview = true,
                canComment = true,
                hasProfileFrame = true,
                hasCustomTitle = false,
                hasVerifiedCrown = false,
                summary = "Golden-orange Legend avatar frame & all review perks"
            )
            "Mythic" -> RankPerks(
                tierName = tier,
                canReview = true,
                canComment = true,
                hasProfileFrame = true,
                hasCustomTitle = true,
                hasVerifiedCrown = false,
                summary = "Custom Otaku Title + Neon Mythic avatar frame"
            )
            else -> RankPerks(
                tierName = tier,
                canReview = true,
                canComment = true,
                hasProfileFrame = true,
                hasCustomTitle = true,
                hasVerifiedCrown = true,
                summary = "Mythical Glory Verified Crown, custom title & frame"
            )
        }
    }
}
