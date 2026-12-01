package com.example.domain

import com.example.data.model.CommunityPost
import kotlin.math.pow

enum class FeedSortOption(
    val label: String,
    val description: String
) {
    HOT("Hot", "Trending recent discussions"),
    TOP("Top", "Highest likes & engagement"),
    NEW("New", "Newest created first")
}

enum class FeedContentFilter(val label: String) {
    ALL("All"),
    REVIEWS("Reviews")
}

object CommunitySortUtils {

    fun engagementScore(post: CommunityPost): Long {
        val likes = post.likesCount.coerceAtLeast(0L)
        val comments = post.commentsCount.coerceAtLeast(0L)
        return (likes * 2L) + comments
    }

    fun hotScore(post: CommunityPost, nowSeconds: Long): Double {
        val engagement = engagementScore(post).toDouble() + 1.0
        val createdSeconds = post.createdAt?.seconds ?: nowSeconds
        val ageHours = ((nowSeconds - createdSeconds).coerceAtLeast(0L)) / 3600.0
        return engagement / (ageHours + 2.0).pow(1.4)
    }

    fun sortPosts(
        posts: List<CommunityPost>,
        sortOption: FeedSortOption,
        nowSeconds: Long = System.currentTimeMillis() / 1000L
    ): List<CommunityPost> {
        return when (sortOption) {
            FeedSortOption.NEW -> posts.sortedWith(
                compareByDescending<CommunityPost> { it.createdAt?.seconds ?: 0L }
                    .thenByDescending { it.createdAt?.nanoseconds ?: 0 }
                    .thenByDescending { it.id }
            )
            FeedSortOption.TOP -> posts.sortedWith(
                compareByDescending<CommunityPost> { it.likesCount }
                    .thenByDescending { engagementScore(it) }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
                    .thenByDescending { it.createdAt?.nanoseconds ?: 0 }
                    .thenByDescending { it.id }
            )
            FeedSortOption.HOT -> posts.sortedWith(
                compareByDescending<CommunityPost> { hotScore(it, nowSeconds) }
                    .thenByDescending { it.likesCount }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
                    .thenByDescending { it.createdAt?.nanoseconds ?: 0 }
                    .thenByDescending { it.id }
            )
        }
    }

    fun filterAndSort(
        posts: List<CommunityPost>,
        filter: FeedContentFilter,
        sortOption: FeedSortOption,
        nowSeconds: Long = System.currentTimeMillis() / 1000L
    ): List<CommunityPost> {
        val filtered = when (filter) {
            FeedContentFilter.ALL -> posts
            FeedContentFilter.REVIEWS -> posts.filter { it.type == "review" }
        }
        return sortPosts(filtered, sortOption, nowSeconds)
    }
}
