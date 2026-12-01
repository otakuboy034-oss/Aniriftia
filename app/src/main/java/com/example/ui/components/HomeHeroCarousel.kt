package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.draw.shadow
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
import com.example.ui.theme.CosmicBg
import com.example.ui.theme.CosmicOutline
import com.example.ui.theme.CosmicSurface
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueSoft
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
                .height(228.dp)
                .clip(RoundedCornerShape(24.dp))
                .border(
                    1.dp,
                    Brush.horizontalGradient(
                        listOf(ElectricBlue.copy(alpha = 0.55f), CosmicOutline)
                    ),
                    RoundedCornerShape(24.dp)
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
                        Brush.horizontalGradient(
                            listOf(CosmicBg.copy(alpha = 0.96f), CosmicSurface.copy(alpha = 0.72f))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(18.dp)
            ) {
                Surface(
                    color = ElectricBlue.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "ANIRIFTIA",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricBlueSoft,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Track Anime, Climb Ranks & Discover",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onBrowseAllClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricBlue,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text("Explore Anime", fontWeight = FontWeight.Bold)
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

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(232.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        listOf(CosmicSurface, CosmicBg)
                    )
                )
                .border(
                    1.dp,
                    Brush.horizontalGradient(
                        listOf(ElectricBlue.copy(alpha = 0.50f), CosmicOutline)
                    ),
                    RoundedCornerShape(24.dp)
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
                val kenBurns = remember(media.id) { Animatable(if (reducedMotion) 1f else 1.06f) }

                LaunchedEffect(isCurrent, reducedMotion) {
                    if (reducedMotion) {
                        kenBurns.snapTo(1f)
                    } else if (isCurrent) {
                        kenBurns.snapTo(1.06f)
                        kenBurns.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 9000, easing = FastOutSlowInEasing)
                        )
                    } else {
                        kenBurns.snapTo(1.03f)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { onAnimeClick(media) }
                ) {
                    AsyncImage(
                        model = media.bannerImage ?: media.coverImage?.extraLarge ?: media.coverImage?.large,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val s = kenBurns.value
                                scaleX = s
                                scaleY = s
                                alpha = 0.34f
                            }
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0f to CosmicBg.copy(alpha = 0.96f),
                                    0.55f to CosmicSurface.copy(alpha = 0.86f),
                                    1f to CosmicBg.copy(alpha = 0.72f)
                                )
                            )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                color = ElectricBlue.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = slide.tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricBlueSoft,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }

                            Spacer(Modifier.height(6.dp))

                            Text(
                                text = media.displayTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(Modifier.height(4.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                media.averageScore?.let { sc ->
                                    Text(
                                        text = "★ ${String.format("%.1f", sc / 10.0)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MythicGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text("•", color = Color.White.copy(alpha = 0.45f), style = MaterialTheme.typography.labelSmall)
                                }
                                Text(
                                    text = media.seasonYear?.toString() ?: "—",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                                Text("•", color = Color.White.copy(alpha = 0.45f), style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = "${AnimeEpisodeUtils.formatEpisodeLabel(media.episodes, media.airedEpisodes, media.nextEpisodeNumber)} ep",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricBlueSoft,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }

                            if (!media.description.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = media.cleanDescription,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.74f),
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
                                        containerColor = ElectricBlue,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .heightIn(min = 42.dp)
                                        .testTag("hero_view_details_${media.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "View Anime",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1
                                    )
                                }
                                OutlinedButton(
                                    onClick = onBrowseAllClick,
                                    border = BorderStroke(1.dp, CosmicOutline),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .heightIn(min = 42.dp)
                                        .testTag("hero_browse_all")
                                ) {
                                    Text(
                                        text = "Browse",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Right-hand spotlight character/poster artwork card
                        AsyncImage(
                            model = media.coverImage?.extraLarge ?: media.coverImage?.large,
                            contentDescription = media.displayTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(106.dp)
                                .height(162.dp)
                                .shadow(14.dp, RoundedCornerShape(16.dp))
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.5.dp, ElectricBlue.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                        )
                    }
                }
            }
        }

        // Slider dots underneath hero card
        if (slides.size > 1) {
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.testTag("hero_pagination_dots")
            ) {
                slides.forEachIndexed { idx, _ ->
                    val active = pagerState.currentPage == idx
                    val dotWidth by animateDpAsState(
                        targetValue = if (active) 24.dp else 7.dp,
                        animationSpec = tween(durationMillis = 250),
                        label = "heroDotWidth"
                    )
                    Box(
                        modifier = Modifier
                            .height(7.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(if (active) ElectricBlue else Color.White.copy(alpha = 0.28f))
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
