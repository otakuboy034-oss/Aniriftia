package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.network.AniListMedia
import com.example.domain.AnimeEpisodeUtils
import com.example.ui.theme.AccentPink
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.CosmicBg
import com.example.ui.theme.MythicGold
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class HeroSlideItem(
    val media: AniListMedia,
    val tag: String
)

@Composable
fun HomeHeroCarousel(
    slides: List<HeroSlideItem>,
    onAnimeClick: (AniListMedia) -> Unit,
    onBrowseAllClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val scope = rememberCoroutineScope()

    if (slides.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(236.dp)
                .clip(RoundedCornerShape(22.dp))
                .border(
                    1.dp,
                    Brush.horizontalGradient(
                        listOf(AccentViolet.copy(alpha = 0.55f), AccentPink.copy(alpha = 0.55f))
                    ),
                    RoundedCornerShape(22.dp)
                )
                .testTag("home_hero_card")
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_banner),
                contentDescription = "Aniriftia featured anime banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.18f), CosmicBg.copy(alpha = 0.95f))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp)
            ) {
                Surface(
                    color = AccentViolet.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "ANIRIFTIA SOCIAL",
                        style = MaterialTheme.typography.labelMedium,
                        color = AccentViolet,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Track Anime, Climb Ranks & Connect",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onBrowseAllClick,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 40.dp)
                ) {
                    Text("Browse All", color = Color.White)
                }
            }
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { slides.size })
    val isDragged by pagerState.interactionSource.collectIsDraggedAsState()

    LaunchedEffect(slides.size, reducedMotion, isDragged, pagerState.currentPage) {
        if (slides.size < 2 || reducedMotion || isDragged) return@LaunchedEffect
        delay(6500L)
        if (!pagerState.isScrollInProgress) {
            val next = (pagerState.currentPage + 1) % slides.size
            pagerState.animateScrollToPage(
                page = next,
                animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing)
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(248.dp)
            .clip(RoundedCornerShape(22.dp))
            .border(
                1.dp,
                Brush.horizontalGradient(
                    listOf(AccentViolet.copy(alpha = 0.55f), AccentPink.copy(alpha = 0.55f))
                ),
                RoundedCornerShape(22.dp)
            )
            .testTag("home_hero_card")
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val slide = slides[page]
            val media = slide.media
            val isCurrent = pagerState.currentPage == page
            val kenBurns = remember(media.id) { Animatable(if (reducedMotion) 1f else 1.08f) }

            LaunchedEffect(isCurrent, reducedMotion) {
                if (reducedMotion) {
                    kenBurns.snapTo(1f)
                } else if (isCurrent) {
                    kenBurns.snapTo(1.08f)
                    kenBurns.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 9000, easing = FastOutSlowInEasing)
                    )
                } else {
                    kenBurns.snapTo(1.04f)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onAnimeClick(media) }
            ) {
                AsyncImage(
                    model = media.bannerImage ?: media.coverImage?.extraLarge ?: media.coverImage?.large,
                    contentDescription = media.displayTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val s = kenBurns.value
                            scaleX = s
                            scaleY = s
                        }
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.16f),
                                0.42f to CosmicBg.copy(alpha = 0.52f),
                                1f to CosmicBg.copy(alpha = 0.96f)
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 14.dp)
                ) {
                    Surface(
                        color = AccentViolet.copy(alpha = 0.24f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = slide.tag,
                            style = MaterialTheme.typography.labelMedium,
                            color = AccentViolet,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = media.displayTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        media.averageScore?.let { sc ->
                            Text(
                                text = "★ ${String.format("%.1f", sc / 10.0)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MythicGold,
                                fontWeight = FontWeight.Bold
                            )
                            Text("•", color = Color.White.copy(alpha = 0.5f), style = MaterialTheme.typography.labelSmall)
                        }
                        Text(
                            text = media.seasonYear?.toString() ?: "—",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Text("•", color = Color.White.copy(alpha = 0.5f), style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = "${AnimeEpisodeUtils.formatEpisodeLabel(media.episodes, media.airedEpisodes)} episodes",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                    if (!media.description.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = media.cleanDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onAnimeClick(media) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentViolet,
                                contentColor = Color(0xFF0E091E)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("hero_view_details_${media.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("View Details", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = onBrowseAllClick,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("hero_browse_all")
                        ) {
                            Text("Browse All", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        if (slides.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 12.dp)
                    .background(CosmicBg.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                slides.forEachIndexed { idx, _ ->
                    val active = pagerState.currentPage == idx
                    val dotWidth by animateDpAsState(
                        targetValue = if (active) 22.dp else 7.dp,
                        animationSpec = tween(durationMillis = 250),
                        label = "heroDotWidth"
                    )
                    Box(
                        modifier = Modifier
                            .height(7.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(if (active) AccentViolet else Color.White.copy(alpha = 0.38f))
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(idx) }
                            }
                            .semantics { contentDescription = "Slide ${idx + 1}" }
                    )
                }
            }
        }
    }
}
