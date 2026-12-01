package com.example

import com.example.data.model.WallpaperCategory
import com.example.data.model.WallpaperItem
import com.example.data.model.WallpaperStatus
import com.example.domain.WallpaperUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WallpaperUtilsUnitTest {

    private val sampleItems = listOf(
        WallpaperItem(
            id = "1",
            title = "Gojo Unlimited Void",
            animeTitle = "Jujutsu Kaisen",
            category = WallpaperCategory.MOBILE.label,
            status = WallpaperStatus.APPROVED.raw,
            uploaderName = "Satoru"
        ),
        WallpaperItem(
            id = "2",
            title = "Tokyo Night Rain",
            animeTitle = "Weathering With You",
            category = WallpaperCategory.SCENERY.label,
            status = WallpaperStatus.APPROVED.raw,
            uploaderName = "Makoto"
        ),
        WallpaperItem(
            id = "3",
            title = "Unapproved Draft",
            animeTitle = "Bleach",
            category = WallpaperCategory.CHARACTER.label,
            status = WallpaperStatus.PENDING.raw,
            uploaderName = "Ichigo"
        )
    )

    @Test
    fun `filterApprovedWallpapers excludes pending and respects category and search`() {
        val allApproved = WallpaperUtils.filterApprovedWallpapers(sampleItems, WallpaperCategory.ALL, "")
        assertEquals(listOf("1", "2"), allApproved.map { it.id })

        val sceneryOnly = WallpaperUtils.filterApprovedWallpapers(sampleItems, WallpaperCategory.SCENERY, "")
        assertEquals(listOf("2"), sceneryOnly.map { it.id })

        val byAnimeQuery = WallpaperUtils.filterApprovedWallpapers(sampleItems, WallpaperCategory.ALL, "jujutsu")
        assertEquals(listOf("1"), byAnimeQuery.map { it.id })
    }

    @Test
    fun `validateSubmission checks title anime and https or data url`() {
        assertNull(
            WallpaperUtils.validateSubmission(
                title = "Gojo Blue",
                animeTitle = "Jujutsu Kaisen",
                imageUrl = "https://cdn.example.com/wallpapers/gojo.jpg"
            )
        )
        assertNull(
            WallpaperUtils.validateSubmission(
                title = "Gojo Blue",
                animeTitle = "Jujutsu Kaisen",
                imageUrl = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQEASABIAAD/2wBD"
            )
        )
        assertNotNull(
            WallpaperUtils.validateSubmission(
                title = "A",
                animeTitle = "Jujutsu Kaisen",
                imageUrl = "https://cdn.example.com/gojo.jpg"
            )
        )
        assertNotNull(
            WallpaperUtils.validateSubmission(
                title = "Valid Title",
                animeTitle = "Naruto",
                imageUrl = "http://insecure.example.com/naruto.jpg"
            )
        )
    }

    @Test
    fun `sanitizeFileName strips unsafe characters`() {
        assertEquals("Aniriftia_Gojo_Satoru_4K", WallpaperUtils.sanitizeFileName(" Gojo: Satoru (4K)! "))
        assertEquals("Aniriftia_wallpaper", WallpaperUtils.sanitizeFileName("   "))
    }
}
