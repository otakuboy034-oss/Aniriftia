package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CosmicOutline
import com.example.ui.theme.CosmicSurface
import com.example.ui.theme.CosmicSurface2

@Composable
fun rememberShimmerBrush(reducedMotion: Boolean = rememberReducedMotion()): Brush {
    if (reducedMotion) {
        return Brush.linearGradient(
            colors = listOf(CosmicSurface, CosmicSurface2, CosmicSurface)
        )
    }
    val transition = rememberInfiniteTransition(label = "catalogShimmer")
    val progress by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerOffset"
    )
    return Brush.linearGradient(
        colors = listOf(
            CosmicSurface,
            CosmicSurface2.copy(alpha = 0.95f),
            CosmicSurface
        ),
        start = Offset(progress, 0f),
        end = Offset(progress + 340f, 340f)
    )
}

@Composable
fun ShimmerPosterCard(
    brush: Brush,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .aspectRatio(0.70f)
            .clip(RoundedCornerShape(16.dp))
            .background(brush)
            .border(1.dp, CosmicOutline.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
    )
}

@Composable
fun ShimmerPosterRow(
    modifier: Modifier = Modifier,
    count: Int = 6
) {
    val brush = rememberShimmerBrush()
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 0.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = false
    ) {
        items(count) {
            ShimmerPosterCard(
                brush = brush,
                modifier = Modifier.width(142.dp)
            )
        }
    }
}
