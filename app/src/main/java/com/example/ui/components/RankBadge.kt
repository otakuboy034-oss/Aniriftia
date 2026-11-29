package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.RankSystem
import com.example.ui.theme.AccentPink
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.MythicGold

@Composable
fun RankEmblemIcon(
    level: Int,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val rank = RankSystem.getRank(level)
    val resId = rank.drawableRes
    if (resId != null) {
        Image(
            painter = painterResource(id = resId),
            contentDescription = "${rank.name} rank emblem",
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size)
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
                .background(rank.accentColor.copy(alpha = 0.14f))
                .border(1.dp, rank.accentColor.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = rank.name,
                tint = rank.accentColor,
                modifier = Modifier.size(size * 0.58f)
            )
        }
    }
}

@Composable
fun RankBadge(
    level: Int,
    prestige: Int = 0,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val safeLevel = level.coerceIn(1, RankSystem.MAX_LEVEL)
    val rank = RankSystem.getRank(safeLevel)
    val accent = rank.accentColor
    val horizontalPad = if (compact) 8.dp else 11.dp
    val verticalPad = if (compact) 4.dp else 6.dp
    val emblemSize = if (compact) 20.dp else 26.dp
    val fontSize = if (compact) 10.5.sp else 12.sp
    val maxPillWidth = if (compact) 185.dp else 235.dp

    val reducedMotion = rememberReducedMotion()
    val badgeScale = remember(rank.id, compact) { Animatable(if (reducedMotion) 1f else 0.72f) }
    val badgeAlpha = remember(rank.id, compact) { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(rank.id, compact, reducedMotion) {
        if (reducedMotion) {
            badgeScale.snapTo(1f)
            badgeAlpha.snapTo(1f)
        } else {
            badgeAlpha.animateTo(1f, tween(220))
        }
    }
    LaunchedEffect(rank.id, compact, reducedMotion) {
        if (!reducedMotion) {
            badgeScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.62f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    val pulseAlpha: Float
    val shimmerOffset: Float
    if (rank.isElite && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "eliteBadgeFX")
        val animatedPulse by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.9f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "elitePulse"
        )
        val animatedShimmer by transition.animateFloat(
            initialValue = -120f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "otakuGodShimmer"
        )
        pulseAlpha = animatedPulse
        shimmerOffset = animatedShimmer
    } else {
        pulseAlpha = 0.5f
        shimmerOffset = 0f
    }

    val backgroundBrush = if (rank.isOtakuGod) {
        Brush.linearGradient(
            colors = listOf(
                MythicGold.copy(alpha = 0.24f),
                AccentPink.copy(alpha = 0.22f),
                MythicGold.copy(alpha = 0.34f)
            ),
            start = Offset(shimmerOffset, 0f),
            end = Offset(shimmerOffset + 140f, 80f)
        )
    } else {
        Brush.linearGradient(
            listOf(
                accent.copy(alpha = if (rank.isElite) 0.26f else 0.22f),
                accent.copy(alpha = 0.08f)
            )
        )
    }

    val borderBrush = if (rank.isOtakuGod) {
        Brush.linearGradient(
            colors = listOf(
                MythicGold.copy(alpha = pulseAlpha),
                AccentPink.copy(alpha = 0.85f),
                MythicGold.copy(alpha = pulseAlpha)
            ),
            start = Offset(shimmerOffset, 0f),
            end = Offset(shimmerOffset + 160f, 40f)
        )
    } else {
        Brush.linearGradient(
            listOf(accent.copy(alpha = pulseAlpha), accent.copy(alpha = pulseAlpha))
        )
    }

    val auraModifier = if (rank.isElite) {
        Modifier.shadow(
            elevation = if (rank.isOtakuGod) 8.dp else 5.dp,
            shape = RoundedCornerShape(999.dp),
            ambientColor = accent,
            spotColor = accent
        )
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .scale(badgeScale.value)
            .alpha(badgeAlpha.value),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = auraModifier
                .widthIn(max = maxPillWidth)
                .clip(RoundedCornerShape(999.dp))
                .background(backgroundBrush)
                .border(1.dp, borderBrush, RoundedCornerShape(999.dp))
                .padding(horizontal = horizontalPad, vertical = verticalPad)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                RankEmblemIcon(level = safeLevel, size = emblemSize)
                Text(
                    text = "${rank.name.uppercase()} • LV.$safeLevel",
                    color = accent,
                    fontSize = fontSize,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (prestige > 0) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(MythicGold.copy(alpha = 0.25f), AccentPink.copy(alpha = 0.2f))
                        )
                    )
                    .border(1.dp, MythicGold.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "PRESTIGE $prestige",
                    color = MythicGold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun RankProgressCard(
    animeCount: Int,
    episodes: Int,
    reviews: Int,
    modifier: Modifier = Modifier
) {
    val progress = RankSystem.progress(animeCount)
    val rank = RankSystem.getRank(progress.level)
    val nextTier = RankSystem.nextRank(progress.level)
    val accent = rank.accentColor

    val reducedMotion = rememberReducedMotion()
    var statsAppeared by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(Unit) {
        statsAppeared = true
    }

    val animatedProgress by animateFloatAsState(
        targetValue = if (statsAppeared) progress.percent else 0f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 850),
        label = "rankProgressFill"
    )
    val animatedAnime by animateIntAsState(
        targetValue = if (statsAppeared) animeCount else 0,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 800),
        label = "animeCountAnim"
    )
    val animatedEpisodes by animateIntAsState(
        targetValue = if (statsAppeared) episodes else 0,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 800),
        label = "episodesCountAnim"
    )
    val animatedReviews by animateIntAsState(
        targetValue = if (statsAppeared) reviews else 0,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 800),
        label = "reviewsCountAnim"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(20.dp)),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 4.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    RankEmblemIcon(level = progress.level, size = 56.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = rank.name.uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = accent,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Level ${progress.level} / ${RankSystem.MAX_LEVEL}" +
                                if (progress.prestige > 0) " • Prestige ${progress.prestige}" else "",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (progress.prestige > 0) {
                    RankBadge(level = progress.level, prestige = progress.prestige, compact = true)
                }
            }

            Spacer(Modifier.height(14.dp))

            val hintText = when {
                progress.maxed -> "MAX LEVEL — Otaku God"
                progress.level >= RankSystem.MAX_LEVEL && progress.prestige > 0 ->
                    "PRESTIGE ${progress.prestige} • ${progress.remainingAnime} more anime for Prestige ${progress.prestige + 1}"
                progress.level >= RankSystem.MAX_LEVEL ->
                    "${progress.remainingAnime} more completed anime for Prestige 1"
                else ->
                    "${progress.remainingAnime} more completed anime for Level ${progress.nextLevel}" +
                        (nextTier?.let { " • Next tier: ${it.name}" } ?: "")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = hintText,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${(animatedProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent
                )
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = accent,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round
            )

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatPill("COMPLETED", animatedAnime.toString(), accent, Modifier.weight(1f))
                StatPill("EPISODES", animatedEpisodes.toString(), AccentViolet, Modifier.weight(1f))
                StatPill("REVIEWS", animatedReviews.toString(), AccentPink, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
