package com.example

import com.example.data.network.AniListCoverImage
import com.example.data.network.AniListMediaDto
import com.example.data.network.AniListNextAiringEpisode
import com.example.data.network.AniListRelationEdge
import com.example.data.network.AniListRelationNode
import com.example.data.network.AniListRelationsConnection
import com.example.data.network.AniListTitle
import com.example.data.network.JikanAnimeDto
import com.example.domain.AnimeEpisodeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeAndCatalogUnitTest {

    @Test
    fun `formatEpisodeLabel formats airing, complete, ongoing unknown total, and unknown`() {
        assertEquals("13/24", AnimeEpisodeUtils.formatEpisodeLabel(episodes = 24, airedEpisodes = 13))
        assertEquals("24", AnimeEpisodeUtils.formatEpisodeLabel(episodes = 24, airedEpisodes = 24))
        assertEquals("12", AnimeEpisodeUtils.formatEpisodeLabel(episodes = 12, airedEpisodes = 0))
        assertEquals("1120+", AnimeEpisodeUtils.formatEpisodeLabel(episodes = null, airedEpisodes = 1120))
        assertEquals("?", AnimeEpisodeUtils.formatEpisodeLabel(episodes = null, airedEpisodes = 0))
    }

    @Test
    fun `openEpisodeLimit and isUnairedBlocked enforce aired boundary and cap grid at 300`() {
        assertEquals(0, AnimeEpisodeUtils.openEpisodeLimit(episodes = 12, airedEpisodes = 0, status = "NOT_YET_RELEASED"))
        assertTrue(AnimeEpisodeUtils.isUnairedBlocked(targetEpisode = 1, airedEpisodes = 0, status = "NOT_YET_RELEASED"))
        assertFalse(AnimeEpisodeUtils.isUnairedBlocked(targetEpisode = 0, airedEpisodes = 0, status = "NOT_YET_RELEASED"))

        assertEquals(13, AnimeEpisodeUtils.openEpisodeLimit(episodes = 24, airedEpisodes = 13, status = "RELEASING"))
        assertFalse(AnimeEpisodeUtils.isUnairedBlocked(targetEpisode = 13, airedEpisodes = 13, status = "RELEASING"))
        assertTrue(AnimeEpisodeUtils.isUnairedBlocked(targetEpisode = 14, airedEpisodes = 13, status = "RELEASING"))

        assertEquals(300, AnimeEpisodeUtils.episodeGridTotal(episodes = 1120, airedEpisodes = 1120))
        assertEquals(12, AnimeEpisodeUtils.episodeGridTotal(episodes = null, airedEpisodes = 0))
    }

    @Test
    fun `AniListMediaDto requires idMal, computes airedEpisodes, and filters anime relations`() {
        val noMalDto = AniListMediaDto(id = 100, idMal = null, title = AniListTitle(romaji = "Missing MAL"))
        assertNull(noMalDto.toAniListMediaOrNull())

        val validDto = AniListMediaDto(
            id = 154587,
            idMal = 52991,
            title = AniListTitle(romaji = "Sousou no Frieren", english = "Frieren: Beyond Journey's End"),
            coverImage = AniListCoverImage(large = "https://img/l.jpg", extraLarge = "https://img/xl.jpg"),
            episodes = 28,
            status = "RELEASING",
            nextAiringEpisode = AniListNextAiringEpisode(episode = 14),
            description = "<p>An <i>elf</i> mage.<br/>Journey begins.</p>",
            relations = AniListRelationsConnection(
                edges = listOf(
                    AniListRelationEdge(
                        relationType = "SEQUEL",
                        node = AniListRelationNode(
                            id = 200,
                            idMal = 58567,
                            type = "ANIME",
                            title = AniListTitle(english = "Frieren Season 2")
                        )
                    ),
                    AniListRelationEdge(
                        relationType = "ADAPTATION",
                        node = AniListRelationNode(
                            id = 201,
                            idMal = 126287,
                            type = "MANGA",
                            title = AniListTitle(english = "Frieren Manga")
                        )
                    ),
                    AniListRelationEdge(
                        relationType = "SIDE_STORY",
                        node = AniListRelationNode(
                            id = 202,
                            idMal = null,
                            type = "ANIME",
                            title = AniListTitle(english = "No MAL Side Story")
                        )
                    )
                )
            )
        )

        val media = validDto.toAniListMediaOrNull()
        assertNotNull(media)
        media!!
        assertEquals(52991, media.id)
        assertEquals(13, media.airedEpisodes)
        assertEquals("An elf mage. Journey begins.", media.cleanDescription)
        assertEquals(1, media.relations.size)
        assertEquals(58567, media.relations.first().malId)
        assertEquals("Sequel", AnimeEpisodeUtils.formatRelationType(media.relations.first().relationType))
    }

    @Test
    fun `JikanAnimeDto normalizes status strings and sets airedEpisodes for finished shows`() {
        val finished = JikanAnimeDto(malId = 1, title = "Cowboy Bebop", episodes = 26, status = "Finished Airing").toAniListMedia()
        assertEquals("FINISHED", finished.status)
        assertEquals(26, finished.airedEpisodes)

        val airing = JikanAnimeDto(malId = 2, title = "Ongoing", episodes = 24, status = "Currently Airing").toAniListMedia()
        assertEquals("RELEASING", airing.status)
        assertEquals(0, airing.airedEpisodes)

        val upcoming = JikanAnimeDto(malId = 3, title = "Soon", episodes = null, status = "Not yet aired").toAniListMedia()
        assertEquals("NOT_YET_RELEASED", upcoming.status)
        assertEquals(0, upcoming.airedEpisodes)
    }

    @Test
    fun `pickRecommendedGenre requires 3 completed anime and selects top supported AniList genre`() {
        assertNull(AnimeEpisodeUtils.pickRecommendedGenre(2L, mapOf("Action" to 5L)))
        val genre = AnimeEpisodeUtils.pickRecommendedGenre(
            animeCount = 5L,
            genreCnt = mapOf("Suspense" to 9L, "Drama" to 4L, "Action" to 6L)
        )
        assertEquals("Action", genre)
    }

    @Test
    fun `ContentFilter v2 allows Hero, Zero, R+ Mild Nudity, Ecchi while blocking Rx Hentai and explicit words`() {
        assertFalse(
            com.example.domain.ContentFilter.isBlocked(
                rating = "PG-13 - Teens 13 or older",
                genres = listOf("Action", "Superhero"),
                titles = listOf("My Hero Academia", "Re:Zero")
            )
        )
        assertFalse(
            com.example.domain.ContentFilter.isBlocked(
                rating = "R+ - Mild Nudity",
                genres = listOf("Action", "Ecchi"),
                titles = listOf("Kill la Kill")
            )
        )
        assertTrue(
            com.example.domain.ContentFilter.isBlocked(
                rating = "Rx - Hentai",
                titles = listOf("Sample")
            )
        )
        assertTrue(
            com.example.domain.ContentFilter.isBlocked(
                genres = listOf("Action", "Erotica"),
                titles = listOf("Sample")
            )
        )
        assertTrue(
            com.example.domain.ContentFilter.isBlocked(
                explicitGenres = listOf("Hentai"),
                titles = listOf("Sample")
            )
        )
        assertTrue(
            com.example.domain.ContentFilter.isBlocked(
                titles = listOf("Some R-18 Uncensored Title")
            )
        )
    }

    @Test
    fun `ContentFilter filterList keeps normal items and triggers failsafe if over 50 percent blocked`() {
        val mixed = listOf("My Hero Academia", "Re:Zero", "Bad R18 Title")
        val filtered = com.example.domain.ContentFilter.filterList(
            list = mixed,
            isBlockedPredicate = { title -> com.example.domain.ContentFilter.isBlocked(titles = listOf(title)) }
        )
        assertEquals(listOf("My Hero Academia", "Re:Zero"), filtered)

        val mostlyBlocked = listOf("Title R18", "Title XXX", "Safe Hero")
        var failsafeFired = false
        val failsafeResult = com.example.domain.ContentFilter.filterList(
            list = mostlyBlocked,
            isBlockedPredicate = { title -> com.example.domain.ContentFilter.isBlocked(titles = listOf(title)) },
            onFailsafeTriggered = { _, _ -> failsafeFired = true }
        )
        assertTrue(failsafeFired)
        assertEquals(mostlyBlocked, failsafeResult)
    }

    @Test
    fun `openEpisodeLimit allows over 300 episodes while grid stays capped at 300 and blocks ep 1 before airing`() {
        assertEquals(500, AnimeEpisodeUtils.openEpisodeLimit(episodes = 500, airedEpisodes = 500, status = "FINISHED"))
        assertEquals(1120, AnimeEpisodeUtils.openEpisodeLimit(episodes = null, airedEpisodes = 1120, status = "RELEASING"))
        assertEquals(5000, AnimeEpisodeUtils.openEpisodeLimit(episodes = null, airedEpisodes = 0, status = "RELEASING"))
        assertEquals(300, AnimeEpisodeUtils.episodeGridTotal(episodes = 500, airedEpisodes = 500))

        assertEquals(0, AnimeEpisodeUtils.openEpisodeLimit(episodes = 12, airedEpisodes = 0, status = "RELEASING", nextEpisodeNumber = 1))
        assertTrue(AnimeEpisodeUtils.isUnairedBlocked(targetEpisode = 1, airedEpisodes = 0, status = "RELEASING", nextEpisodeNumber = 1))
        assertEquals("0/12", AnimeEpisodeUtils.formatEpisodeLabel(episodes = 12, airedEpisodes = 0, nextEpisodeNumber = 1))
        assertEquals("4+", AnimeEpisodeUtils.formatEpisodeLabel(episodes = null, airedEpisodes = 0, nextEpisodeNumber = 5))
    }

    @Test
    fun `formatWatchProgressLabel avoids double slash strings and mapGenreForAniList maps Suspense`() {
        assertEquals("5 / 24 (13 aired)", AnimeEpisodeUtils.formatWatchProgressLabel(watched = 5, episodes = 24, airedEpisodes = 13))
        assertEquals("24 / 24", AnimeEpisodeUtils.formatWatchProgressLabel(watched = 24, episodes = 24, airedEpisodes = 24))
        assertEquals("5 / 1120+", AnimeEpisodeUtils.formatWatchProgressLabel(watched = 5, episodes = null, airedEpisodes = 1120))
        assertEquals("5 / ?", AnimeEpisodeUtils.formatWatchProgressLabel(watched = 5, episodes = null, airedEpisodes = 0))

        assertNull(AnimeEpisodeUtils.mapGenreForAniList("All"))
        assertEquals("Thriller", AnimeEpisodeUtils.mapGenreForAniList("Suspense"))
        assertEquals("Action", AnimeEpisodeUtils.mapGenreForAniList("Action"))
    }
}
