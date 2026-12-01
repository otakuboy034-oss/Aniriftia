package com.example

import com.example.data.model.ReviewRatings
import com.example.data.model.WatchStatus
import com.example.data.model.formatRating1
import com.example.domain.RankSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RankSystemUnitTest {

    @Test
    fun `rank system level 1 to 1050 linear formula and all 22 ranks`() {
        assertEquals(22, RankSystem.RANKS.size)
        assertEquals(1050, RankSystem.MAX_LEVEL)
        assertEquals(10_500, RankSystem.MAX_ANIME)
        assertEquals(10, RankSystem.ANIME_PER_LEVEL)
        assertEquals(2, RankSystem.RANK_VERSION)

        val checkpoints = listOf(
            0 to (1 to "NEWBIE I"),
            100 to (11 to "NEWBIE II"),
            200 to (21 to "CASUAL I"),
            500 to (51 to "REGULAR I"),
            1000 to (101 to "SEASONAL I"),
            2000 to (201 to "ELITE OTAKU I"),
            2500 to (251 to "ELITE OTAKU II"),
            2800 to (281 to "LEGEND I"),
            3000 to (301 to "LEGEND I"),
            3300 to (331 to "LEGEND II"),
            3800 to (381 to "MASTER I"),
            4000 to (401 to "MASTER I"),
            4350 to (436 to "MASTER II"),
            4900 to (491 to "GRANDMASTER I"),
            5000 to (501 to "GRANDMASTER I"),
            5600 to (561 to "GRANDMASTER II"),
            6000 to (601 to "GRANDMASTER II"),
            6400 to (641 to "MYTHIC"),
            7000 to (701 to "MYTHIC"),
            8000 to (801 to "BEYONDER"),
            9000 to (901 to "ARCHON"),
            10000 to (1001 to "OTAKU GOD"),
            10490 to (1050 to "OTAKU GOD"),
            10500 to (1050 to "OTAKU GOD"),
            11500 to (1050 to "OTAKU GOD")
        )

        checkpoints.forEach { (anime, expected) ->
            val (expectedLvl, expectedRank) = expected
            val actualLvl = RankSystem.levelFrom(anime)
            val actualRank = RankSystem.getRank(actualLvl)
            assertEquals("Level mismatch for $anime anime", expectedLvl, actualLvl)
            assertEquals("Rank mismatch for $anime anime", expectedRank, actualRank.name)
            assertNotNull("Drawable missing for $expectedRank", actualRank.drawableRes)
        }

        // Verify exact tier ordering and level bounds for tiers 13..19
        val legend1 = RankSystem.RANKS[12]
        val legend2 = RankSystem.RANKS[13]
        val master1 = RankSystem.RANKS[14]
        val master2 = RankSystem.RANKS[15]
        val gm1 = RankSystem.RANKS[16]
        val gm2 = RankSystem.RANKS[17]
        val mythic = RankSystem.RANKS[18]

        assertEquals(13, legend1.tier)
        assertEquals("LEGEND I", legend1.name)
        assertEquals(281, legend1.minLevel)
        assertEquals(330, legend1.maxLevel)
        assertEquals(R.drawable.rank_14_legend_1, legend1.drawableRes)

        assertEquals(14, legend2.tier)
        assertEquals("LEGEND II", legend2.name)
        assertEquals(331, legend2.minLevel)
        assertEquals(380, legend2.maxLevel)
        assertEquals(R.drawable.rank_16_legend_2, legend2.drawableRes)

        assertEquals(15, master1.tier)
        assertEquals("MASTER I", master1.name)
        assertEquals(381, master1.minLevel)
        assertEquals(435, master1.maxLevel)
        assertEquals(R.drawable.rank_13_master_1, master1.drawableRes)

        assertEquals(16, master2.tier)
        assertEquals("MASTER II", master2.name)
        assertEquals(436, master2.minLevel)
        assertEquals(490, master2.maxLevel)
        assertEquals(R.drawable.rank_15_master_2, master2.drawableRes)

        assertEquals(17, gm1.tier)
        assertEquals("GRANDMASTER I", gm1.name)
        assertEquals(491, gm1.minLevel)
        assertEquals(560, gm1.maxLevel)

        assertEquals(18, gm2.tier)
        assertEquals("GRANDMASTER II", gm2.name)
        assertEquals(561, gm2.minLevel)
        assertEquals(640, gm2.maxLevel)
        assertEquals(R.drawable.rank_19_grandmaster_2, gm2.drawableRes)

        assertEquals(19, mythic.tier)
        assertEquals("MYTHIC", mythic.name)
        assertEquals(641, mythic.minLevel)
        assertEquals(730, mythic.maxLevel)
        assertEquals(R.drawable.rank_18_mythic, mythic.drawableRes)

        // countFor checks
        assertEquals(0, RankSystem.countFor(1))
        assertEquals(10, RankSystem.countFor(2))
        assertEquals(10_480, RankSystem.countFor(1049))
        assertEquals(10_500, RankSystem.countFor(1050))

        // Prestige checks
        assertEquals(0, RankSystem.prestigeOf(10_500))
        assertEquals(1, RankSystem.prestigeOf(11_500))
        assertEquals(2, RankSystem.prestigeOf(12_500))

        // Progress checks
        val pStart = RankSystem.progress(0)
        assertEquals(1, pStart.level)
        assertEquals(2, pStart.nextLevel)
        assertEquals(10, pStart.remainingAnime)
        assertFalse(pStart.maxed)

        val pMid = RankSystem.progress(5)
        assertEquals(1, pMid.level)
        assertEquals(0.5f, pMid.percent, 0.001f)

        val pMax = RankSystem.progress(10_500)
        assertEquals(1050, pMax.level)
        assertNull(pMax.nextLevel)
        assertTrue(pMax.maxed)
        assertEquals(1f, pMax.percent, 0.001f)
        assertEquals(0, pMax.remainingAnime)

        val pPrestige = RankSystem.progress(11_750)
        assertEquals(1050, pPrestige.level)
        assertEquals(1, pPrestige.prestige)
        assertFalse(pPrestige.maxed)
        assertEquals(0.25f, pPrestige.percent, 0.001f)
        assertEquals(750, pPrestige.remainingAnime)
    }

    @Test
    fun `watch status and username helpers validate properly`() {
        assertEquals(WatchStatus.ON_HOLD, WatchStatus.fromRaw("ON_HOLD"))
        assertEquals("On Hold", WatchStatus.ON_HOLD.label)

        assertEquals("Otaku Hero", RankSystem.normalizeDisplayName("  Otaku   Hero  "))
        assertEquals("otaku_hero", RankSystem.usernameKeyOf("  Otaku   Hero  "))
        assertTrue(RankSystem.isValidDisplayName("Satoru_Gojo-01"))
        assertTrue(RankSystem.isValidDisplayName("রাকিব"))
        assertTrue(RankSystem.isValidDisplayName("আরিফ_01"))
        assertTrue(RankSystem.isValidDisplayName("Gojo Satoru"))
        assertEquals("আরিফ_01", RankSystem.usernameKeyOf("আরিফ_01"))
        assertFalse(RankSystem.isValidDisplayName("a"))
        assertFalse(RankSystem.isValidDisplayName("___"))
        assertFalse(RankSystem.isValidDisplayName("bad@email.com"))
    }

    @Test
    fun `formatRating1 handles zero, half-steps, and decimals cleanly`() {
        assertEquals("0", formatRating1(0.0))
        assertEquals("7", formatRating1(7.0))
        assertEquals("7.5", formatRating1(7.5))
        assertEquals("10", formatRating1(10.0))
        assertEquals("8.3", formatRating1((8.0 + 8.5 + 8.5) / 3.0))

        val r = ReviewRatings(story = 9.0, sound = 8.5, art = 9.5)
        assertEquals("9", formatRating1((r.story + r.sound + r.art) / 3.0))
    }

    @Test
    fun `jikan browse genres and home catalog rows work as expected`() {
        val genres = com.example.data.network.JikanGenres.ALL
        assertEquals(14, genres.size)
        assertEquals("All", genres.first().name)
        assertEquals(0, genres.first().id)
        assertEquals("Suspense", genres.last().name)
        assertEquals(41, genres.last().id)

        val emptyRows = com.example.data.repository.HomeCatalogRows()
        assertTrue(emptyRows.isEmpty)
        assertEquals(0, emptyRows.nonEmptyRowCount)

        val media = com.example.data.network.AniListMedia(id = 1)
        val partialRows = com.example.data.repository.HomeCatalogRows(
            airing = listOf(media),
            popular = listOf(media),
            top = listOf(media)
        )
        assertFalse(partialRows.isEmpty)
        assertEquals(3, partialRows.nonEmptyRowCount)

        val pagination = com.example.data.network.JikanPagination(lastVisiblePage = 42, hasNextPage = true)
        assertTrue(pagination.hasNextPage)
        assertEquals(42, pagination.lastVisiblePage)
    }
}
