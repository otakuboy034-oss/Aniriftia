package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.FavoriteAnime
import com.example.data.model.WatchStatus
import com.example.data.network.AniListCoverImage
import com.example.data.network.AniListMedia
import com.example.data.network.AniListTitle
import com.example.domain.ProfileAnalytics
import com.example.ui.theme.AccentPink
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.CosmicBg
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MythicGold
import com.example.ui.theme.NeonCyan
import kotlin.math.roundToInt

fun watchStatusColor(status: WatchStatus): Color = when (status) {
    WatchStatus.COMPLETED -> EmeraldSuccess
    WatchStatus.WATCHING -> AccentViolet
    WatchStatus.ON_HOLD -> MythicGold
    WatchStatus.PLANNING -> NeonCyan
    WatchStatus.DROPPED -> CrimsonDanger
}

@Composable
fun StatusBadgePill(
    status: WatchStatus,
    modifier: Modifier = Modifier
) {
    val accent = watchStatusColor(status)
    Surface(
        color = CosmicBg.copy(alpha = 0.86f),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
            .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
            .testTag("status_badge_${status.shortCode}")
    ) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun TasteMatchChip(
    matchPercent: Int,
    modifier: Modifier = Modifier
) {
    val safePct = matchPercent.coerceIn(0, 100)
    Surface(
        color = NeonCyan.copy(alpha = 0.14f),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
            .border(1.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
            .testTag("taste_match_chip")
    ) {
        Text(
            text = "🤝 $safePct% match",
            style = MaterialTheme.typography.labelMedium,
            color = NeonCyan,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun ProfileAnalyticsSection(
    animeCount: Int,
    episodes: Int,
    statusCnt: Map<String, Long>,
    genreCnt: Map<String, Long>,
    favAnime: List<FavoriteAnime>,
    onFavoriteAnimeClick: (AniListMedia) -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    var barsRevealed by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(Unit) {
        barsRevealed = true
    }

    val archetype = remember(animeCount, genreCnt) {
        ProfileAnalytics.computeArchetype(animeCount.toLong(), genreCnt)
    }
    val genreProfile = remember(genreCnt) {
        ProfileAnalytics.genreProfile(genreCnt)
    }
    val topGenres = remember(genreProfile) {
        genreProfile.counts.entries
            .sortedByDescending { it.value }
            .take(6)
    }
    val completionRate = remember(statusCnt) {
        ProfileAnalytics.completionRatePercent(statusCnt)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val twoColumn = maxWidth >= 560.dp
            if (twoColumn) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ArchetypeCard(
                            emoji = archetype.emoji,
                            name = archetype.name,
                            desc = archetype.desc,
                            reducedMotion = reducedMotion,
                            modifier = Modifier.weight(1f)
                        )
                        OverviewCard(
                            completionRate = completionRate,
                            episodes = episodes,
                            genreDiversity = genreProfile.counts.size,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatusBreakdownCard(
                            statusCnt = statusCnt,
                            modifier = Modifier.weight(1f)
                        )
                        TopGenresCard(
                            topGenres = topGenres,
                            percentages = genreProfile.percentages,
                            barsRevealed = barsRevealed,
                            reducedMotion = reducedMotion,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ArchetypeCard(
                        emoji = archetype.emoji,
                        name = archetype.name,
                        desc = archetype.desc,
                        reducedMotion = reducedMotion,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OverviewCard(
                        completionRate = completionRate,
                        episodes = episodes,
                        genreDiversity = genreProfile.counts.size,
                        modifier = Modifier.fillMaxWidth()
                    )
                    StatusBreakdownCard(
                        statusCnt = statusCnt,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TopGenresCard(
                        topGenres = topGenres,
                        percentages = genreProfile.percentages,
                        barsRevealed = barsRevealed,
                        reducedMotion = reducedMotion,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        TopFiveAnimeCard(
            favAnime = favAnime,
            onFavoriteAnimeClick = onFavoriteAnimeClick
        )
    }
}

@Composable
private fun ArchetypeCard(
    emoji: String,
    name: String,
    desc: String,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val floatOffsetY: Float = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "archetypeFloat")
        val y by transition.animateFloat(
            initialValue = -3f,
            targetValue = 3f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1700, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "archetypeEmojiY"
        )
        y
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .border(
                1.dp,
                Brush.linearGradient(listOf(AccentViolet.copy(alpha = 0.55f), AccentPink.copy(alpha = 0.45f))),
                RoundedCornerShape(18.dp)
            )
            .testTag("profile_archetype_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            AccentViolet.copy(alpha = 0.14f),
                            AccentPink.copy(alpha = 0.08f)
                        )
                    )
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .offset(y = floatOffsetY.dp)
                    .clip(CircleShape)
                    .background(AccentViolet.copy(alpha = 0.18f))
                    .border(1.dp, AccentViolet.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(text = emoji, fontSize = 26.sp)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = AccentViolet,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "VIEWER ARCHETYPE",
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentViolet,
                        letterSpacing = 0.6.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun OverviewCard(
    completionRate: Int,
    episodes: Int,
    genreDiversity: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            .testTag("profile_overview_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Overview",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OverviewMetricBox(
                    value = "$completionRate%",
                    label = "Completion",
                    accent = EmeraldSuccess,
                    modifier = Modifier.weight(1f)
                )
                OverviewMetricBox(
                    value = episodes.coerceAtLeast(0).toString(),
                    label = "Episodes",
                    accent = AccentViolet,
                    modifier = Modifier.weight(1f)
                )
                OverviewMetricBox(
                    value = genreDiversity.coerceAtLeast(0).toString(),
                    label = "Genres",
                    accent = NeonCyan,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun OverviewMetricBox(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusBreakdownCard(
    statusCnt: Map<String, Long>,
    modifier: Modifier = Modifier
) {
    val total = remember(statusCnt) { ProfileAnalytics.totalTrackedCount(statusCnt) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            .testTag("profile_status_breakdown_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Status Breakdown",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$total tracked",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (total == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    WatchStatus.entries.forEach { st ->
                        val count = ProfileAnalytics.statusCount(statusCnt, st)
                        if (count > 0) {
                            Box(
                                modifier = Modifier
                                    .weight(count.toFloat())
                                    .fillMaxHeight()
                                    .background(watchStatusColor(st))
                            )
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WatchStatus.entries.forEach { st ->
                    val count = ProfileAnalytics.statusCount(statusCnt, st)
                    val color = watchStatusColor(st)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                        Text(
                            text = "${st.label} $count",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopGenresCard(
    topGenres: List<Map.Entry<String, Long>>,
    percentages: Map<String, Double>,
    barsRevealed: Boolean,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            .testTag("profile_top_genres_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Top Genres",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )

            if (topGenres.isEmpty()) {
                Text(
                    text = "Complete anime to build your genre profile.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                topGenres.forEachIndexed { index, (genre, _) ->
                    val pct = (percentages[genre] ?: 0.0).coerceIn(0.0, 100.0)
                    val targetFraction = (pct / 100.0).toFloat().coerceIn(0f, 1f)
                    val animatedFraction by animateFloatAsState(
                        targetValue = if (barsRevealed) targetFraction else 0f,
                        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 1000),
                        label = "genreBar_$index"
                    )
                    val barColor = when (index % 4) {
                        0 -> AccentViolet
                        1 -> AccentPink
                        2 -> NeonCyan
                        else -> MythicGold
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = genre,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${pct.roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = barColor
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedFraction)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(barColor)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopFiveAnimeCard(
    favAnime: List<FavoriteAnime>,
    onFavoriteAnimeClick: (AniListMedia) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MythicGold.copy(alpha = 0.42f), RoundedCornerShape(18.dp))
            .testTag("profile_top5_anime_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "⭐ Top 5 Anime",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MythicGold
                )
                Text(
                    text = "${favAnime.size} / 5",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (favAnime.isEmpty()) {
                Text(
                    text = "No favorites yet. Open an anime and tap “Add to Top 5”.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(favAnime.take(5), key = { it.id }) { fav ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .width(96.dp)
                                .border(1.dp, MythicGold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onFavoriteAnimeClick(
                                        AniListMedia(
                                            id = fav.id.toInt(),
                                            title = AniListTitle(english = fav.title),
                                            coverImage = AniListCoverImage(
                                                large = fav.poster,
                                                extraLarge = fav.poster
                                            )
                                        )
                                    )
                                }
                                .testTag("top5_anime_item_${fav.id}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.69f)
                            ) {
                                AsyncImage(
                                    model = fav.poster,
                                    contentDescription = fav.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, CosmicBg.copy(alpha = 0.92f))
                                            )
                                        )
                                )
                                Text(
                                    text = fav.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(7.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
