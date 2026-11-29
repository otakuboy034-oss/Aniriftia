package com.example.domain

import com.example.data.model.WatchStatus
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class ArchetypeResult(
    val name: String,
    val emoji: String,
    val desc: String
)

private data class ArchetypeRule(
    val result: ArchetypeResult,
    val genres: List<String>
)

data class GenreProfileResult(
    val counts: Map<String, Long>,
    val percentages: Map<String, Double>,
    val total: Long
)

object ProfileAnalytics {
    private val ARCHETYPE_RULES = listOf(
        ArchetypeRule(
            result = ArchetypeResult("The Storyweaver", "📖", "Plot and mystery pull you in."),
            genres = listOf("Drama", "Mystery", "Suspense")
        ),
        ArchetypeRule(
            result = ArchetypeResult("The Action Seeker", "⚔️", "Non-stop adrenaline is your vibe."),
            genres = listOf("Action", "Adventure")
        ),
        ArchetypeRule(
            result = ArchetypeResult("The Dreamer", "🌌", "Fantasy worlds and big ideas."),
            genres = listOf("Fantasy", "Sci-Fi")
        ),
        ArchetypeRule(
            result = ArchetypeResult("The Romantic", "💕", "Slow burns and heart flutters."),
            genres = listOf("Romance", "Slice of Life")
        ),
        ArchetypeRule(
            result = ArchetypeResult("The Comedian", "😂", "Laughter is your medicine."),
            genres = listOf("Comedy")
        ),
        ArchetypeRule(
            result = ArchetypeResult("The Thrill Chaser", "👻", "You like it dark and tense."),
            genres = listOf("Horror", "Supernatural", "Suspense")
        )
    )

    val NEWCOMER = ArchetypeResult(
        name = "The Newcomer",
        emoji = "🌱",
        desc = "Complete 3 anime to reveal your archetype."
    )

    val EXPLORER = ArchetypeResult(
        name = "The Explorer",
        emoji = "🧭",
        desc = "You wander every genre."
    )

    val ECLECTIC = ArchetypeResult(
        name = "The Eclectic",
        emoji = "🎭",
        desc = "A unique mix of tastes."
    )

    fun genreProfile(genreCnt: Map<String, Long>): GenreProfileResult {
        val counts = LinkedHashMap<String, Long>()
        var total = 0L
        for ((genre, rawVal) in genreCnt) {
            if (rawVal > 0L) {
                counts[genre] = rawVal
                total += rawVal
            }
        }
        val percentages = LinkedHashMap<String, Double>()
        if (total > 0L) {
            for ((genre, count) in counts) {
                percentages[genre] = (count.toDouble() / total.toDouble()) * 100.0
            }
        }
        return GenreProfileResult(counts = counts, percentages = percentages, total = total)
    }

    fun computeArchetype(animeCount: Long, genreCnt: Map<String, Long>): ArchetypeResult {
        if (animeCount < 3L) return NEWCOMER
        val gp = genreProfile(genreCnt)
        var best: ArchetypeResult? = null
        var bestScore = 0.0
        for (rule in ARCHETYPE_RULES) {
            val score = rule.genres.sumOf { gp.percentages[it] ?: 0.0 }
            if (score > bestScore) {
                bestScore = score
                best = rule.result
            }
        }
        if (best != null && bestScore >= 30.0) return best
        return if (gp.percentages.size >= 8) EXPLORER else ECLECTIC
    }

    fun matchPercent(genreCntA: Map<String, Long>, genreCntB: Map<String, Long>): Int {
        val x = genreProfile(genreCntA).percentages
        val y = genreProfile(genreCntB).percentages
        val keys = x.keys + y.keys
        var dot = 0.0
        var mx = 0.0
        var my = 0.0
        for (key in keys) {
            val u = x[key] ?: 0.0
            val v = y[key] ?: 0.0
            dot += u * v
            mx += u * u
            my += v * v
        }
        return if (mx > 0.0 && my > 0.0) {
            ((dot / sqrt(mx * my)) * 100.0).roundToInt().coerceIn(0, 100)
        } else {
            0
        }
    }

    fun statusCount(statusCnt: Map<String, Long>, status: WatchStatus): Int {
        return (statusCnt[status.statusKey] ?: 0L).coerceAtLeast(0L).toInt()
    }

    fun totalTrackedCount(statusCnt: Map<String, Long>): Int {
        return WatchStatus.entries.sumOf { statusCount(statusCnt, it) }
    }

    fun completionRatePercent(statusCnt: Map<String, Long>): Int {
        val done = statusCount(statusCnt, WatchStatus.COMPLETED)
        val dropped = statusCount(statusCnt, WatchStatus.DROPPED)
        val total = done + dropped
        return if (total > 0) {
            ((done.toDouble() / total.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        } else {
            0
        }
    }
}
