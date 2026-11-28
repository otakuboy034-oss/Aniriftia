package com.example.domain

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R
import kotlin.math.ceil
import kotlin.math.pow

data class RankTier(
    val id: String,
    val name: String,
    val minLevel: Int,
    val maxLevel: Int,
    val accentColor: Color,
    @DrawableRes val drawableRes: Int?
) {
    val label: String get() = name
}

data class LevelProgress(
    val level: Int,
    val percent: Float,
    val nextLevel: Int,
    val nextAtAnime: Int,
    val remainingAnime: Int,
    val prestige: Int,
    val maxed: Boolean
)

object RankSystem {
    const val ADMIN_EMAIL = "lawlie147@gmail.com"
    const val MAX_LEVEL = 100
    const val MAX_ANIME = 10_000

    val UNRANKED = RankTier(
        id = "unranked",
        name = "Unranked",
        minLevel = 0,
        maxLevel = 0,
        accentColor = Color(0xFF8B88A3),
        drawableRes = null
    )

    val RANKS: List<RankTier> = listOf(
        RankTier("newbie_1", "Newbie I", 1, 5, Color(0xFF9CA3AF), R.drawable.rank_newbie_1),
        RankTier("newbie_2", "Newbie II", 6, 10, Color(0xFF9CA3AF), R.drawable.rank_newbie_2),
        RankTier("casual_1", "Casual I", 11, 15, Color(0xFF60A5FA), R.drawable.rank_casual_1),
        RankTier("casual_2", "Casual II", 16, 20, Color(0xFF60A5FA), R.drawable.rank_casual_2),
        RankTier("regular_1", "Regular I", 21, 25, Color(0xFF34D399), R.drawable.rank_regular_1),
        RankTier("regular_2", "Regular II", 26, 30, Color(0xFF34D399), R.drawable.rank_regular_2),
        RankTier("seasonal", "Seasonal", 31, 40, Color(0xFF22D3EE), R.drawable.rank_seasonal),
        RankTier("veteran", "Veteran", 41, 50, Color(0xFFA78BFA), R.drawable.rank_veteran),
        RankTier("elite_otaku_1", "Elite Otaku I", 51, 55, Color(0xFFF472B6), R.drawable.rank_elite_otaku_1),
        RankTier("elite_otaku_2", "Elite Otaku II", 56, 60, Color(0xFFFB7185), R.drawable.rank_elite_otaku_2),
        RankTier("master", "Master", 61, 70, Color(0xFFFB923C), R.drawable.rank_master),
        RankTier("grandmaster", "Grandmaster", 71, 80, Color(0xFFF59E0B), R.drawable.rank_grandmaster),
        RankTier("legend", "Legend", 81, 90, Color(0xFFFBBF24), R.drawable.rank_legend),
        RankTier("otaku_god", "Otaku God", 91, 100, Color(0xFFEF4444), R.drawable.rank_otaku_god)
    )

    fun countFor(level: Int): Int {
        if (level <= 0) return 0
        if (level <= 1) return 1
        return ceil(1.0 + 9999.0 * ((level - 1) / 99.0).pow(2.0)).toInt()
    }

    fun levelFrom(animeCount: Int): Int {
        if (animeCount < 1) return 0
        if (animeCount >= MAX_ANIME) return MAX_LEVEL
        for (l in MAX_LEVEL downTo 1) {
            if (animeCount >= countFor(l)) return l
        }
        return 1
    }

    fun prestigeOf(animeCount: Int): Int {
        if (animeCount < MAX_ANIME) return 0
        return (animeCount - MAX_ANIME) / 1000
    }

    fun progress(animeCount: Int): LevelProgress {
        val safeAnime = animeCount.coerceAtLeast(0)
        val level = levelFrom(safeAnime)
        val prestige = prestigeOf(safeAnime)
        if (level == 0) {
            return LevelProgress(
                level = 0,
                percent = 0f,
                nextLevel = 1,
                nextAtAnime = 1,
                remainingAnime = 1,
                prestige = 0,
                maxed = false
            )
        }
        if (level >= MAX_LEVEL) {
            val prevTierBase = MAX_ANIME + prestige * 1000
            val nextTierTarget = MAX_ANIME + (prestige + 1) * 1000
            val pct = ((safeAnime - prevTierBase).toFloat() / 1000f).coerceIn(0f, 1f)
            return LevelProgress(
                level = MAX_LEVEL,
                percent = pct,
                nextLevel = MAX_LEVEL,
                nextAtAnime = nextTierTarget,
                remainingAnime = (nextTierTarget - safeAnime).coerceAtLeast(0),
                prestige = prestige,
                maxed = true
            )
        }
        val cur = countFor(level)
        val nxt = countFor(level + 1)
        val span = (nxt - cur).coerceAtLeast(1)
        val pct = ((safeAnime - cur).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        return LevelProgress(
            level = level,
            percent = pct,
            nextLevel = level + 1,
            nextAtAnime = nxt,
            remainingAnime = (nxt - safeAnime).coerceAtLeast(0),
            prestige = 0,
            maxed = false
        )
    }

    fun getRank(level: Int): RankTier {
        if (level <= 0) return UNRANKED
        val clamped = level.coerceIn(1, MAX_LEVEL)
        return RANKS.firstOrNull { clamped in it.minLevel..it.maxLevel } ?: RANKS.first()
    }

    fun nextRank(level: Int): RankTier? {
        val current = getRank(level)
        if (current == UNRANKED) return RANKS.first()
        val idx = RANKS.indexOf(current)
        if (idx < 0 || idx >= RANKS.lastIndex) return null
        return RANKS[idx + 1]
    }

    private val USERNAME_ALLOWED_REGEX = Regex("^[\\p{L}\\p{M}\\p{N} _.\\-]{2,24}$")
    private val USERNAME_HAS_ALNUM_REGEX = Regex("[\\p{L}\\p{N}]")

    fun normalizeDisplayName(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ")

    fun isValidDisplayName(raw: String): Boolean {
        val clean = normalizeDisplayName(raw)
        return clean.length in 2..24 &&
            USERNAME_ALLOWED_REGEX.matches(clean) &&
            USERNAME_HAS_ALNUM_REGEX.containsMatchIn(clean)
    }

    fun usernameKeyOf(raw: String): String =
        normalizeDisplayName(raw).lowercase().replace(Regex("\\s+"), "_")
}
