package com.example

import com.example.data.model.CommunityPost
import com.example.domain.CommunitySortUtils
import com.example.domain.FeedContentFilter
import com.example.domain.FeedSortOption
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Test

class CommunitySortUnitTest {

    private fun post(
        id: String,
        type: String = "review",
        createdSec: Long,
        likes: Long,
        comments: Long = 0L
    ) = CommunityPost(
        id = id,
        uid = "u1",
        authorName = "Otaku",
        type = type,
        text = "Review $id",
        likesCount = likes,
        commentsCount = comments,
        createdAt = Timestamp(createdSec, 0)
    )

    @Test
    fun sortByNew_ordersNewestCreatedAtFirst() {
        val p1 = post(id = "a", createdSec = 1_000L, likes = 50L)
        val p2 = post(id = "b", createdSec = 3_000L, likes = 1L)
        val p3 = post(id = "c", createdSec = 2_000L, likes = 20L)

        val sorted = CommunitySortUtils.sortPosts(listOf(p1, p2, p3), FeedSortOption.NEW)
        assertEquals(listOf("b", "c", "a"), sorted.map { it.id })
    }

    @Test
    fun sortByTop_ordersHighestLikesAndEngagementFirst() {
        val p1 = post(id = "a", createdSec = 5_000L, likes = 12L, comments = 1L)
        val p2 = post(id = "b", createdSec = 1_000L, likes = 40L, comments = 0L)
        val p3 = post(id = "c", createdSec = 2_000L, likes = 12L, comments = 9L)

        val sorted = CommunitySortUtils.sortPosts(listOf(p1, p2, p3), FeedSortOption.TOP)
        assertEquals(listOf("b", "c", "a"), sorted.map { it.id })
    }

    @Test
    fun sortByHot_favorsRecentHighEngagementOverStalePosts() {
        val now = 1_000_000L
        val stale = post(id = "stale", createdSec = now - (14 * 86_400L), likes = 25L, comments = 5L)
        val freshTrending = post(id = "fresh", createdSec = now - 3_600L, likes = 18L, comments = 4L)
        val brandNewEmpty = post(id = "new_empty", createdSec = now - 60L, likes = 0L, comments = 0L)

        val sorted = CommunitySortUtils.sortPosts(
            posts = listOf(stale, brandNewEmpty, freshTrending),
            sortOption = FeedSortOption.HOT,
            nowSeconds = now
        )
        assertEquals(listOf("fresh", "new_empty", "stale"), sorted.map { it.id })
    }

    @Test
    fun filterAndSort_filtersReviewsOnlyWhenSelected() {
        val textPost = post(id = "t1", type = "text", createdSec = 5_000L, likes = 99L)
        val review1 = post(id = "r1", type = "review", createdSec = 2_000L, likes = 5L)
        val review2 = post(id = "r2", type = "review", createdSec = 4_000L, likes = 15L)

        val reviewsTop = CommunitySortUtils.filterAndSort(
            posts = listOf(textPost, review1, review2),
            filter = FeedContentFilter.REVIEWS,
            sortOption = FeedSortOption.TOP
        )
        assertEquals(listOf("r2", "r1"), reviewsTop.map { it.id })

        val allNew = CommunitySortUtils.filterAndSort(
            posts = listOf(textPost, review1, review2),
            filter = FeedContentFilter.ALL,
            sortOption = FeedSortOption.NEW
        )
        assertEquals(listOf("t1", "r2", "r1"), allNew.map { it.id })
    }
}
