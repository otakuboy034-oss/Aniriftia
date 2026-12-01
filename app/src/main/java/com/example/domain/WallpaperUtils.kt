package com.example.domain

import com.example.data.model.WallpaperCategory
import com.example.data.model.WallpaperItem
import com.example.data.model.WallpaperStatus

object WallpaperUtils {
    const val MAX_DATA_URL_LENGTH = 470_000
    const val MAX_HTTPS_URL_LENGTH = 600

    val REPORT_REASONS = listOf(
        "Inappropriate Content",
        "Copyright / Watermark",
        "Low Quality / Blurry",
        "Wrong Anime / Category",
        "Spam / Misleading"
    )

    fun filterApprovedWallpapers(
        items: List<WallpaperItem>,
        category: WallpaperCategory,
        query: String
    ): List<WallpaperItem> {
        val cleanQuery = query.trim()
        return items.filter { item ->
            val isApproved = item.wallpaperStatus == WallpaperStatus.APPROVED
            val matchesCategory = category == WallpaperCategory.ALL ||
                item.category.equals(category.label, ignoreCase = true)
            val matchesQuery = cleanQuery.isEmpty() ||
                item.title.contains(cleanQuery, ignoreCase = true) ||
                item.animeTitle.contains(cleanQuery, ignoreCase = true) ||
                item.uploaderName.contains(cleanQuery, ignoreCase = true) ||
                item.category.contains(cleanQuery, ignoreCase = true)
            isApproved && matchesCategory && matchesQuery
        }
    }

    fun validateSubmission(
        title: String,
        animeTitle: String,
        imageUrl: String
    ): String? {
        val cleanTitle = title.trim()
        val cleanAnime = animeTitle.trim()
        val cleanImage = imageUrl.trim()

        if (cleanTitle.length < 2) return "Title must be at least 2 characters."
        if (cleanTitle.length > 120) return "Title must be 120 characters or less."
        if (cleanAnime.isEmpty()) return "Please enter the anime name."
        if (cleanAnime.length > 120) return "Anime name must be 120 characters or less."
        if (cleanImage.isEmpty()) return "Please pick a wallpaper image or paste an HTTPS URL."

        val validHttps = cleanImage.startsWith("https://") &&
            cleanImage.length in 12..MAX_HTTPS_URL_LENGTH
        val validDataUri = cleanImage.startsWith("data:image/") &&
            cleanImage.contains(";base64,") &&
            cleanImage.length in 30..MAX_DATA_URL_LENGTH

        if (!validHttps && !validDataUri) {
            return "Image must be a selected photo or an HTTPS URL under 600 chars."
        }
        return null
    }

    fun sanitizeFileName(title: String): String {
        val cleaned = title.trim()
            .replace(Regex("[^A-Za-z0-9]+"), "_")
            .trim('_')
            .take(40)
            .ifBlank { "wallpaper" }
        return "Aniriftia_$cleaned"
    }
}
