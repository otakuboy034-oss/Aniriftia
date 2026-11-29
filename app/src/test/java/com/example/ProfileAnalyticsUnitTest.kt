package com.example

import com.example.data.model.WatchStatus
import com.example.domain.ProfileAnalytics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileAnalyticsUnitTest {

    @Test
    fun `computeArchetype returns Newcomer when fewer than 3 completed anime`() {
        val result = ProfileAnalytics.computeArchetype(
            animeCount = 2L,
            genreCnt = mapOf("Action" to 5L, "Drama" to 4L)
        )
        assertEquals("The Newcomer", result.name)
        assertEquals("🌱", result.emoji)
    }

    @Test
    fun `computeArchetype classifies all 6 dominant genre buckets at 30 percent or higher`() {
        assertEquals(
            "The Storyweaver",
            ProfileAnalytics.computeArchetype(5L, mapOf("Drama" to 3L, "Mystery" to 1L, "Sports" to 3L, "Mecha" to 3L)).name
        )
        assertEquals(
            "The Action Seeker",
            ProfileAnalytics.computeArchetype(5L, mapOf("Action" to 4L, "Sports" to 3L, "Mecha" to 3L)).name
        )
        assertEquals(
            "The Dreamer",
            ProfileAnalytics.computeArchetype(5L, mapOf("Fantasy" to 2L, "Sci-Fi" to 2L, "Sports" to 3L, "Mecha" to 3L)).name
        )
        assertEquals(
            "The Romantic",
            ProfileAnalytics.computeArchetype(5L, mapOf("Romance" to 2L, "Slice of Life" to 2L, "Sports" to 3L, "Mecha" to 3L)).name
        )
        assertEquals(
            "The Comedian",
            ProfileAnalytics.computeArchetype(5L, mapOf("Comedy" to 4L, "Sports" to 3L, "Mecha" to 3L)).name
        )
        assertEquals(
            "The Thrill Chaser",
            ProfileAnalytics.computeArchetype(5L, mapOf("Horror" to 2L, "Supernatural" to 2L, "Sports" to 3L, "Mecha" to 3L)).name
        )
    }

    @Test
    fun `computeArchetype falls back to Explorer when 8 plus genres have no 30 percent bucket`() {
        val balancedEightGenres = mapOf(
            "Action" to 1L,
            "Drama" to 1L,
            "Fantasy" to 1L,
            "Romance" to 1L,
            "Comedy" to 1L,
            "Horror" to 1L,
            "Sports" to 1L,
            "Music" to 1L,
            "Mecha" to 1L,
            "Mahou Shoujo" to 1L
        )
        val result = ProfileAnalytics.computeArchetype(10L, balancedEightGenres)
        assertEquals("The Explorer", result.name)
        assertEquals("🧭", result.emoji)
    }

    @Test
    fun `computeArchetype falls back to Eclectic when fewer than 8 genres and none reach 30 percent`() {
        val mixed = mapOf(
            "Action" to 2L,
            "Drama" to 2L,
            "Fantasy" to 2L,
            "Comedy" to 2L,
            "Sports" to 2L
        )
        val result = ProfileAnalytics.computeArchetype(5L, mixed)
        assertEquals("The Eclectic", result.name)
        assertEquals("🎭", result.emoji)
    }

    @Test
    fun `genreProfile ignores non-positive counts and computes percentages`() {
        val profile = ProfileAnalytics.genreProfile(
            mapOf("Action" to 3L, "Drama" to 1L, "Zero" to 0L, "Negative" to -2L)
        )
        assertEquals(4L, profile.total)
        assertEquals(2, profile.counts.size)
        assertEquals(75.0, profile.percentages["Action"] ?: 0.0, 0.01)
        assertEquals(25.0, profile.percentages["Drama"] ?: 0.0, 0.01)
    }

    @Test
    fun `completionRatePercent computes completed over completed plus dropped`() {
        assertEquals(0, ProfileAnalytics.completionRatePercent(emptyMap()))
        assertEquals(
            80,
            ProfileAnalytics.completionRatePercent(
                mapOf(
                    "completed" to 8L,
                    "dropped" to 2L,
                    "watching" to 10L,
                    "planning" to 20L,
                    "on_hold" to 5L
                )
            )
        )
    }

    @Test
    fun `statusCount and totalTrackedCount clamp negatives and include on_hold`() {
        val map = mapOf(
            "completed" to 4L,
            "watching" to 2L,
            "on_hold" to 1L,
            "planning" to 3L,
            "dropped" to -5L
        )
        assertEquals(1, ProfileAnalytics.statusCount(map, WatchStatus.ON_HOLD))
        assertEquals(0, ProfileAnalytics.statusCount(map, WatchStatus.DROPPED))
        assertEquals(10, ProfileAnalytics.totalTrackedCount(map))
    }

    @Test
    fun `matchPercent computes cosine similarity between genre profiles`() {
        val a = mapOf("Action" to 4L, "Drama" to 2L)
        val b = mapOf("Action" to 8L, "Drama" to 4L)
        val disjoint = mapOf("Romance" to 5L)

        assertEquals(100, ProfileAnalytics.matchPercent(a, b))
        assertEquals(0, ProfileAnalytics.matchPercent(a, disjoint))
        assertEquals(0, ProfileAnalytics.matchPercent(emptyMap(), a))

        val partial = ProfileAnalytics.matchPercent(
            mapOf("Action" to 3L, "Drama" to 1L),
            mapOf("Action" to 1L, "Comedy" to 1L)
        )
        assertTrue("Expected partial match between 40 and 90, was $partial", partial in 40..90)
    }

    @Test
    fun `WatchStatus shortCode roundtrips cleanly`() {
        WatchStatus.entries.forEach { st ->
            val code = st.toCode()
            assertEquals(st, WatchStatus.fromCode(code))
        }
        assertNull(WatchStatus.fromCode(null))
        assertNull(WatchStatus.fromCode(""))
        assertNull(WatchStatus.fromCode("z"))
    }
}
