package com.example.ui.components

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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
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
    val rank = RankSystem.getRank(level)
    val accent = rank.accentColor
    val horizontalPad = if (compact) 8.dp else 11.dp
    val verticalPad = if (compact) 4.dp else 6.dp
    val emblemSize = if (compact) 20.dp else 26.dp
    val fontSize = if (compact) 10.5.sp else 12.sp

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(
                    Brush.linearGradient(
                        listOf(accent.copy(alpha = 0.22f), accent.copy(alpha = 0.08f))
                    )
                )
                .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                .padding(horizontal = horizontalPad, vertical = verticalPad)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                RankEmblemIcon(level = level, size = emblemSize)
                Text(
                    text = if (compact) {
                        if (level == 0) "UNRANKED" else "${rank.name.uppercase()} • LV.$level"
                    } else {
                        if (level == 0) "UNRANKED • LV.0" else "${rank.name.uppercase()} • LV.$level"
                    },
                    color = accent,
                    fontSize = fontSize,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp,
                    maxLines = 1
                )
            }
        }

        if (prestige > 0) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.linearGradient(listOf(MythicGold.copy(alpha = 0.25f), AccentPink.copy(alpha = 0.2f)))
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

    val animatedProgress by androidx.compose.animation.core.animateFloatAsState(
        targetValue = progress.percent,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 850),
        label = "rankProgressFill"
    )
    val animatedAnime by androidx.compose.animation.core.animateIntAsState(
        targetValue = animeCount,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 800),
        label = "animeCountAnim"
    )
    val animatedEpisodes by androidx.compose.animation.core.animateIntAsState(
        targetValue = episodes,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 800),
        label = "episodesCountAnim"
    )
    val animatedReviews by androidx.compose.animation.core.animateIntAsState(
        targetValue = reviews,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 800),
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RankEmblemIcon(level = progress.level, size = 56.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = rank.name.uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = accent,
                            fontWeight = FontWeight.ExtraBold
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
                progress.level == 0 -> "Complete 1 anime to reach Level 1 (Newbie I)!"
                progress.maxed -> "${progress.remainingAnime} more completed anime for Prestige ${progress.prestige + 1}"
                else -> "${progress.remainingAnime} more completed anime for Level ${progress.nextLevel}" +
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
