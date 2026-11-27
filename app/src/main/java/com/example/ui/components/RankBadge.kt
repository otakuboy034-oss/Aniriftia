package com.example.ui.components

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.RankSystem
import com.example.domain.RankTier

private fun tierIcon(tier: String): ImageVector = when (tier) {
    "Warrior" -> Icons.Rounded.Shield
    "Elite" -> Icons.Rounded.MilitaryTech
    "Master" -> Icons.Rounded.AutoAwesome
    "Grandmaster" -> Icons.Rounded.Star
    "Epic" -> Icons.Rounded.Diamond
    "Legend" -> Icons.Rounded.LocalFireDepartment
    "Mythic" -> Icons.Rounded.WorkspacePremium
    else -> Icons.Rounded.EmojiEvents
}

@Composable
fun RankBadge(
    level: Int,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val rank = RankSystem.getRank(level)
    RankBadgeFromTier(rank = rank, level = level, modifier = modifier, compact = compact)
}

@Composable
fun RankBadgeFromTier(
    rank: RankTier,
    level: Int,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val accent = rank.accentColor
    val horizontalPad = if (compact) 8.dp else 12.dp
    val verticalPad = if (compact) 4.dp else 6.dp
    val iconSize = if (compact) 14.dp else 18.dp
    val fontSize = if (compact) 10.sp else 12.sp

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.24f), accent.copy(alpha = 0.10f))
                )
            )
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            .padding(horizontal = horizontalPad, vertical = verticalPad)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = tierIcon(rank.tier),
                contentDescription = rank.label,
                tint = accent,
                modifier = Modifier.size(iconSize)
            )
            Text(
                text = if (compact) rank.label.uppercase() else "${rank.label.uppercase()} • LV.$level",
                color = accent,
                fontSize = fontSize,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.4.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
fun RankProgressCard(
    level: Int,
    animeCount: Int,
    episodes: Int,
    reviews: Int,
    modifier: Modifier = Modifier
) {
    val current = RankSystem.getRank(level)
    val nextProgress = RankSystem.nextRank(level)
    val accent = current.accentColor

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
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(accent.copy(alpha = 0.35f), accent.copy(alpha = 0.08f))
                                )
                            )
                            .border(1.5.dp, accent, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = tierIcon(current.tier),
                            contentDescription = current.label,
                            tint = accent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = current.label.uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = accent,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Level $level / 1000",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                RankBadge(level = level, compact = true)
            }

            Spacer(Modifier.height(14.dp))

            if (nextProgress != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Next: ${nextProgress.nextRank.label}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${nextProgress.levelsRemaining} levels to go",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { nextProgress.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round
                )
            } else {
                Text(
                    text = "MAX TIER ACHIEVED • MYTHICAL GLORY",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent
                )
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatPill("ANIME", animeCount.toString(), accent, Modifier.weight(1f))
                StatPill("EPISODES", episodes.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                StatPill("REVIEWS", reviews.toString(), MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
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
