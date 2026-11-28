package com.example.domain

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R

data class RankTier(
    val tier: Int,
    val id: String,
    val name: String,
    val minLevel: Int,
    val maxLevel: Int,
    val accentColor: Color,
    @DrawableRes val drawableRes: Int?
) {
    val label: String get() = name
    val isElite: Boolean get() = tier >= 20
    val isOtakuGod: Boolean get() = tier == 22
}

data class LevelProgress(
    val level: Int,
    val percent: Float,
    val nextLevel: Int?,
    val nextAtAnime: Int,
    val remainingAnime: Int,
    val prestige: Int,
    val maxed: Boolean
)

object RankSystem {
    const val ADMIN_EMAIL = "lawlie147@gmail.com"
    const val MAX_LEVEL = 1050
    const val MAX_ANIME = 10_500
    const val ANIME_PER_LEVEL = 10
    const val PRESTIGE_STEP = 1000
    const val RANK_VERSION = 2

    val UNRANKED = RankTier(
        tier = 0,
        id = "unranked",
        name = "Unranked",
        minLevel = 0,
        maxLevel = 0,
        accentColor = Color(0xFF8B88A3),
        drawableRes = null
    )

    val RANKS: List<RankTier> = listOf(
        RankTier(1, "newbie_1", "NEWBIE I", 1, 10, Color(0xFF9CA3AF), R.drawable.rank_01_newbie_1),
        RankTier(2, "newbie_2", "NEWBIE II", 11, 20, Color(0xFF9CA3AF), R.drawable.rank_02_newbie_2),
        RankTier(3, "casual_1", "CASUAL I", 21, 35, Color(0xFF60A5FA), R.drawable.rank_03_casual_1),
        RankTier(4, "casual_2", "CASUAL II", 36, 50, Color(0xFF60A5FA), R.drawable.rank_04_casual_2),
        RankTier(5, "regular_1", "REGULAR I", 51, 70, Color(0xFF34D399), R.drawable.rank_05_regular_1),
        RankTier(6, "regular_2", "REGULAR II", 71, 90, Color(0xFF34D399), R.drawable.rank_06_regular_2),
        RankTier(7, "seasonal_1", "SEASONAL I", 91, 115, Color(0xFF22D3EE), R.drawable.rank_07_seasonal_1),
        RankTier(8, "seasonal_2", "SEASONAL II", 116, 140, Color(0xFF22D3EE), R.drawable.rank_08_seasonal_2),
        RankTier(9, "veteran_1", "VETERAN I", 141, 170, Color(0xFFA78BFA), R.drawable.rank_09_veteran_1),
        RankTier(10, "veteran_2", "VETERAN II", 171, 200, Color(0xFFA78BFA), R.drawable.rank_10_veteran_2),
        RankTier(11, "elite_otaku_1", "ELITE OTAKU I", 201, 240, Color(0xFFF472B6), R.drawable.rank_11_elite_otaku_1),
        RankTier(12, "elite_otaku_2", "ELITE OTAKU II", 241, 280, Color(0xFFF472B6), R.drawable.rank_12_elite_otaku_2),
        RankTier(13, "master_1", "MASTER I", 281, 330, Color(0xFFFB923C), R.drawable.rank_13_master_1),
        RankTier(14, "legend_1", "LEGEND I", 331, 380, Color(0xFFFBBF24), R.drawable.rank_14_legend_1),
        RankTier(15, "master_2", "MASTER II", 381, 435, Color(0xFFFB923C), R.drawable.rank_15_master_2),
        RankTier(16, "legend_2", "LEGEND II", 436, 490, Color(0xFFFBBF24), R.drawable.rank_16_legend_2),
        RankTier(17, "grandmaster_1", "GRANDMASTER I", 491, 560, Color(0xFFF59E0B), R.drawable.rank_17_grandmaster_1),
        RankTier(18, "mythic", "MYTHIC", 561, 640, Color(0xFF22D3EE), R.drawable.rank_18_mythic),
        RankTier(19, "grandmaster_2", "GRANDMASTER II", 641, 730, Color(0xFFF59E0B), R.drawable.rank_19_grandmaster_2),
        RankTier(20, "beyonder", "BEYONDER", 731, 830, Color(0xFFA855F7), R.drawable.rank_20_beyonder),
        RankTier(21, "archon", "ARCHON", 831, 940, Color(0xFFEF4444), R.drawable.rank_21_archon),
        RankTier(22, "otaku_god", "OTAKU GOD", 941, 1050, Color(0xFFFBBF24), R.drawable.rank_22_otaku_god)
    )

    fun countFor(level: Int): Int {
        if (level <= 1) return 0
        if (level >= MAX_LEVEL) return MAX_ANIME
        return (level - 1) * ANIME_PER_LEVEL
    }

    fun levelFrom(animeCount: Int): Int {
        if (animeCount < 1) return 1
        if (animeCount >= MAX_ANIME) return MAX_LEVEL
        return minOf(MAX_LEVEL, (animeCount / ANIME_PER_LEVEL) + 1)
    }

    fun prestigeOf(animeCount: Int): Int {
        if (animeCount < MAX_ANIME) return 0
        return (animeCount - MAX_ANIME) / PRESTIGE_STEP
    }

    fun progress(animeCount: Int): LevelProgress {
        val safeAnime = animeCount.coerceAtLeast(0)
        val level = levelFrom(safeAnime)
        val prestige = prestigeOf(safeAnime)

        if (level >= MAX_LEVEL) {
            val over = (safeAnime - MAX_ANIME).coerceAtLeast(0)
            val intoNext = over % PRESTIGE_STEP
            return LevelProgress(
                level = MAX_LEVEL,
                percent = if (over == 0) 1f else (intoNext.toFloat() / PRESTIGE_STEP.toFloat()).coerceIn(0f, 1f),
                nextLevel = null,
                nextAtAnime = MAX_ANIME + (prestige + 1) * PRESTIGE_STEP,
                remainingAnime = if (over == 0) 0 else PRESTIGE_STEP - intoNext,
                prestige = prestige,
                maxed = (over == 0)
            )
        }

        val curFloor = countFor(level)
        val nextFloor = countFor(level + 1)
        val span = (nextFloor - curFloor).coerceAtLeast(1)
        val pct = ((safeAnime - curFloor).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        return LevelProgress(
            level = level,
            percent = pct,
            nextLevel = level + 1,
            nextAtAnime = nextFloor,
            remainingAnime = (nextFloor - safeAnime).coerceAtLeast(0),
            prestige = 0,
            maxed = false
        )
    }

    fun getRank(level: Int): RankTier {
        if (level <= 0) return RANKS.first()
        val clamped = level.coerceIn(1, MAX_LEVEL)
        return RANKS.firstOrNull { clamped in it.minLevel..it.maxLevel } ?: RANKS.first()
    }

    fun nextRank(level: Int): RankTier? {
        val current = getRank(level)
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
