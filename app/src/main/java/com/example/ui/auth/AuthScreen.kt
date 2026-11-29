package com.example.ui.auth

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.ui.components.rememberReducedMotion
import com.example.ui.theme.AccentPink
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.CosmicBg
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

private val SparkPalette = listOf(
    Color(0xFF67E8F9), // Cyan
    Color(0xFFF472B6), // Pink
    Color(0xFFFBBF24), // Gold
    Color(0xFFA78BFA)  // Violet
)

private data class LoginParticle(
    var x: Float,
    var y: Float,
    var speedY: Float,
    var swayAmp: Float,
    var swayFreq: Float,
    var phase: Float,
    var sizePx: Float,
    var alpha: Float,
    var rotation: Float,
    var rotSpeed: Float,
    val isFeather: Boolean,
    val color: Color
)

private fun circularRevealShape(progress: Float): Shape = GenericShape { size, _ ->
    val p = progress.coerceIn(0f, 1f)
    val cx = size.width * 0.5f
    val cy = size.height * 0.65f
    val maxRadius = hypot(maxOf(cx, size.width - cx), maxOf(cy, size.height - cy)) * 1.06f
    val r = maxRadius * p
    addOval(Rect(cx - r, cy - r, cx + r, cy + r))
}

@Composable
fun AuthScreen(onAuthSuccess: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var isAttemptingAuto by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val reducedMotion = rememberReducedMotion()
    val revealAnim = remember { Animatable(if (reducedMotion) 1f else 0.02f) }
    var showContent by remember { mutableStateOf(reducedMotion) }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            revealAnim.snapTo(1f)
            showContent = true
        } else {
            launch {
                revealAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 1400, easing = FastOutSlowInEasing)
                )
            }
            delay(220)
            showContent = true
        }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isAttemptingAuto = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                isAttemptingAuto = false
            },
            scope = scope
        )
    }

    val infiniteTransition = rememberInfiniteTransition(label = "loginHeroFX")
    val kenBurnsScale by infiniteTransition.animateFloat(
        initialValue = 1.03f,
        targetValue = 1.10f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 22_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "kenBurnsScale"
    )
    val kenBurnsDriftY by infiniteTransition.animateFloat(
        initialValue = -10f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 22_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "kenBurnsDriftY"
    )
    val lightSweepCycle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6_200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "lightSweepCycle"
    )
    val ctaGlowPulse by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ctaGlowPulse"
    )
    val ctaSheenProgress by infiniteTransition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ctaSheenProgress"
    )

    fun triggerGoogleSignIn() {
        errorMessage = null
        isLoading = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isLoading = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                errorMessage = msg
            },
            scope = scope,
            onAuthCancelled = {
                isLoading = false
            }
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicBg)
    ) {
        val isWide = maxWidth >= 600.dp

        if (!isWide) {
            // Phone layout: Edge-to-edge full-screen hero art + bottom cosmic scrim CTA
            Box(modifier = Modifier.fillMaxSize()) {
                LoginArtSurface(
                    revealProgress = revealAnim.value,
                    kenBurnsScale = if (reducedMotion) 1f else kenBurnsScale,
                    kenBurnsDriftY = if (reducedMotion) 0f else kenBurnsDriftY,
                    lightSweepCycle = if (reducedMotion) 1f else lightSweepCycle,
                    reducedMotion = reducedMotion,
                    modifier = Modifier.fillMaxSize()
                )

                // Dark bottom cosmic scrim so the mascot wings stay bright above and text/CTA pop below
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.42f to CosmicBg.copy(alpha = 0.14f),
                                0.64f to CosmicBg.copy(alpha = 0.78f),
                                0.84f to CosmicBg.copy(alpha = 0.96f),
                                1.0f to CosmicBg
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showContent,
                        enter = fadeIn(tween(500)) + slideInVertically(tween(500)) { it / 6 }
                    ) {
                        LoginBrandAndCta(
                            centered = true,
                            isLoading = isLoading,
                            isAttemptingAuto = isAttemptingAuto,
                            errorMessage = errorMessage,
                            ctaGlowPulse = if (reducedMotion) 0.4f else ctaGlowPulse,
                            ctaSheenProgress = if (reducedMotion) -1f else ctaSheenProgress,
                            onSignInClick = ::triggerGoogleSignIn
                        )
                    }
                }
            }
        } else {
            // Tablet / Desktop wide layout: blurred art backdrop + split hero card with 3D perspective tilt
            val density = LocalDensity.current.density
            val tiltX = remember { Animatable(0f) }
            val tiltY = remember { Animatable(0f) }

            Box(modifier = Modifier.fillMaxSize()) {
                Image(
                    painter = painterResource(id = R.drawable.login_art),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(28.dp) else Modifier)
                        .alpha(0.32f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    CosmicBg.copy(alpha = 0.68f),
                                    CosmicBg.copy(alpha = 0.94f)
                                )
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .widthIn(max = 1040.dp)
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 40.dp, vertical = 32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(40.dp)
                ) {
                    Box(
                        modifier = Modifier.weight(1.05f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showContent,
                            enter = fadeIn(tween(500)) + slideInVertically(tween(500)) { it / 8 }
                        ) {
                            LoginBrandAndCta(
                                centered = false,
                                isLoading = isLoading,
                                isAttemptingAuto = isAttemptingAuto,
                                errorMessage = errorMessage,
                                ctaGlowPulse = if (reducedMotion) 0.4f else ctaGlowPulse,
                                ctaSheenProgress = if (reducedMotion) -1f else ctaSheenProgress,
                                onSignInClick = ::triggerGoogleSignIn
                            )
                        }
                    }

                    Box(
                        modifier = Modifier.weight(0.95f),
                        contentAlignment = Alignment.Center
                    ) {
                        val cardModifier = Modifier
                            .fillMaxHeight(0.88f)
                            .aspectRatio(941f / 1672f)
                            .graphicsLayer {
                                if (!reducedMotion) {
                                    rotationX = tiltX.value
                                    rotationY = tiltY.value
                                    cameraDistance = 14f * density
                                }
                            }
                            .pointerInput(reducedMotion) {
                                if (reducedMotion) return@pointerInput
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val pos = event.changes.firstOrNull()?.position
                                        when (event.type) {
                                            PointerEventType.Move, PointerEventType.Press -> {
                                                if (pos != null && size.width > 0 && size.height > 0) {
                                                    val nx = ((pos.x / size.width) - 0.5f).coerceIn(-0.5f, 0.5f)
                                                    val ny = ((pos.y / size.height) - 0.5f).coerceIn(-0.5f, 0.5f)
                                                    scope.launch {
                                                        tiltY.snapTo(nx * 14f)
                                                        tiltX.snapTo(-ny * 14f)
                                                    }
                                                }
                                            }
                                            PointerEventType.Exit, PointerEventType.Release -> {
                                                scope.launch {
                                                    tiltX.animateTo(0f, spring(stiffness = Spring.StiffnessLow))
                                                }
                                                scope.launch {
                                                    tiltY.animateTo(0f, spring(stiffness = Spring.StiffnessLow))
                                                }
                                            }
                                            else -> Unit
                                        }
                                    }
                                }
                            }
                            .shadow(28.dp, RoundedCornerShape(26.dp), ambientColor = AccentViolet, spotColor = AccentPink)
                            .clip(RoundedCornerShape(26.dp))
                            .border(
                                1.5.dp,
                                Brush.linearGradient(listOf(AccentViolet.copy(alpha = 0.65f), AccentPink.copy(alpha = 0.55f))),
                                RoundedCornerShape(26.dp)
                            )

                        LoginArtSurface(
                            revealProgress = revealAnim.value,
                            kenBurnsScale = if (reducedMotion) 1f else kenBurnsScale,
                            kenBurnsDriftY = if (reducedMotion) 0f else kenBurnsDriftY,
                            lightSweepCycle = if (reducedMotion) 1f else lightSweepCycle,
                            reducedMotion = reducedMotion,
                            modifier = cardModifier
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginArtSurface(
    revealProgress: Float,
    kenBurnsScale: Float,
    kenBurnsDriftY: Float,
    lightSweepCycle: Float,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val revealClip = remember(revealProgress) {
        if (revealProgress >= 0.999f) null else circularRevealShape(revealProgress)
    }

    Box(
        modifier = modifier.then(
            if (revealClip != null) Modifier.clip(revealClip) else Modifier
        )
    ) {
        Image(
            painter = painterResource(id = R.drawable.login_art),
            contentDescription = stringResource(R.string.cd_auth_hero),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = kenBurnsScale
                    scaleY = kenBurnsScale
                    translationY = kenBurnsDriftY
                }
        )

        // Periodic diagonal light sweep (~6s cycle, active in the first ~26% of the cycle)
        if (!reducedMotion && lightSweepCycle in 0f..0.28f) {
            val sweepPos = (lightSweepCycle / 0.28f) * 2.2f - 0.6f
            Canvas(modifier = Modifier.fillMaxSize()) {
                val startX = size.width * sweepPos
                val bandWidth = size.width * 0.45f
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.16f),
                            Color(0xFF67E8F9).copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        start = Offset(startX - bandWidth, 0f),
                        end = Offset(startX + bandWidth, size.height)
                    )
                )
            }
        }

        // Feathers (40% falling & swaying) + glowing rising sparks (60%)
        if (!reducedMotion) {
            LoginFeathersAndSparksCanvas(modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun LoginFeathersAndSparksCanvas(modifier: Modifier = Modifier) {
    var frameTick by remember { mutableIntStateOf(0) }
    val particles = remember {
        List(32) { index ->
            val isFeather = index % 5 < 2 // ~40% feathers, ~60% sparks
            LoginParticle(
                x = Random.nextFloat(),
                y = Random.nextFloat(),
                speedY = if (isFeather) (0.045f + Random.nextFloat() * 0.045f) else -(0.06f + Random.nextFloat() * 0.08f),
                swayAmp = if (isFeather) (0.025f + Random.nextFloat() * 0.03f) else (0.010f + Random.nextFloat() * 0.015f),
                swayFreq = 1.2f + Random.nextFloat() * 1.8f,
                phase = Random.nextFloat() * (2f * PI.toFloat()),
                sizePx = if (isFeather) (10f + Random.nextFloat() * 9f) else (3.5f + Random.nextFloat() * 4.5f),
                alpha = if (isFeather) (0.45f + Random.nextFloat() * 0.35f) else (0.55f + Random.nextFloat() * 0.4f),
                rotation = Random.nextFloat() * 360f,
                rotSpeed = if (isFeather) ((Random.nextFloat() - 0.5f) * 38f) else 0f,
                isFeather = isFeather,
                color = if (isFeather) Color.White else SparkPalette[index % SparkPalette.size]
            )
        }
    }

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        var elapsed = 0f
        while (true) {
            withFrameNanos { now ->
                if (lastNanos == 0L) {
                    lastNanos = now
                    return@withFrameNanos
                }
                val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = now
                elapsed += dt

                for (p in particles) {
                    p.y += p.speedY * dt
                    p.x += sin(elapsed * p.swayFreq + p.phase) * p.swayAmp * dt
                    p.rotation = (p.rotation + p.rotSpeed * dt) % 360f

                    if (p.isFeather && p.y > 1.08f) {
                        p.y = -0.08f
                        p.x = Random.nextFloat()
                    } else if (!p.isFeather && p.y < -0.08f) {
                        p.y = 1.06f
                        p.x = Random.nextFloat()
                    }
                    if (p.x < -0.05f) p.x = 1.05f
                    if (p.x > 1.05f) p.x = -0.05f
                }
                frameTick++
            }
        }
    }

    Canvas(modifier = modifier) {
        val tickRead = frameTick
        if (tickRead < 0) return@Canvas

        for (p in particles) {
            val px = p.x * size.width
            val py = p.y * size.height
            if (p.isFeather) {
                val len = p.sizePx * 1.4f
                val halfW = p.sizePx * 0.36f
                rotate(degrees = p.rotation, pivot = Offset(px, py)) {
                    val path = Path().apply {
                        moveTo(px, py - len)
                        quadraticBezierTo(px + halfW * 1.6f, py - len * 0.25f, px, py + len)
                        quadraticBezierTo(px - halfW * 1.6f, py - len * 0.25f, px, py - len)
                        close()
                    }
                    drawPath(path = path, color = Color.White.copy(alpha = p.alpha * 0.85f))
                    drawLine(
                        color = Color(0xFFE0F2FE).copy(alpha = p.alpha * 0.95f),
                        start = Offset(px, py - len * 0.9f),
                        end = Offset(px, py + len * 0.9f),
                        strokeWidth = 1.4f
                    )
                }
            } else {
                val twinkle = 0.7f + 0.3f * sin((p.y * 8f + p.phase).toDouble()).toFloat()
                val glowAlpha = (p.alpha * twinkle).coerceIn(0f, 1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            p.color.copy(alpha = glowAlpha * 0.75f),
                            p.color.copy(alpha = glowAlpha * 0.18f),
                            Color.Transparent
                        ),
                        center = Offset(px, py),
                        radius = p.sizePx * 3.2f
                    ),
                    radius = p.sizePx * 3.2f,
                    center = Offset(px, py)
                )
                drawCircle(
                    color = Color.White.copy(alpha = glowAlpha),
                    radius = p.sizePx * 0.55f,
                    center = Offset(px, py)
                )
            }
        }
    }
}

@Composable
private fun LoginBrandAndCta(
    centered: Boolean,
    isLoading: Boolean,
    isAttemptingAuto: Boolean,
    errorMessage: String?,
    ctaGlowPulse: Float,
    ctaSheenProgress: Float,
    onSignInClick: () -> Unit
) {
    val alignment = if (centered) Alignment.CenterHorizontally else Alignment.Start
    val textAlign = if (centered) TextAlign.Center else TextAlign.Start

    Column(
        modifier = Modifier.widthIn(max = 460.dp),
        horizontalAlignment = alignment
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (centered) Arrangement.Center else Arrangement.Start
        ) {
            Surface(
                color = Color.White.copy(alpha = 0.95f),
                shape = CircleShape,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .size(46.dp)
                    .border(
                        1.5.dp,
                        Brush.linearGradient(listOf(Color(0xFF67E8F9), AccentPink)),
                        CircleShape
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.aniriftia_icon_fg),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(3.dp)
                        .clip(CircleShape)
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.8).sp
                ),
                color = Color.White
            )
        }

        Spacer(Modifier.height(12.dp))

        Text(
            text = "The global social platform for anime fans. Track, review and connect with otaku worldwide.",
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.86f),
            textAlign = textAlign
        )

        Spacer(Modifier.height(22.dp))

        if (errorMessage != null) {
            Surface(
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Button(
            onClick = onSignInClick,
            enabled = !isLoading && !isAttemptingAuto,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                contentColor = Color(0xFF0E091E),
                disabledContainerColor = AccentViolet.copy(alpha = 0.45f),
                disabledContentColor = Color(0xFF0E091E)
            ),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .height(54.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = RoundedCornerShape(16.dp),
                    ambientColor = AccentViolet.copy(alpha = ctaGlowPulse),
                    spotColor = AccentPink.copy(alpha = ctaGlowPulse)
                )
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(AccentViolet, AccentPink)
                    )
                )
                .drawWithContent {
                    drawContent()
                    if (ctaSheenProgress in 0f..1.2f && !isLoading && !isAttemptingAuto) {
                        val sheenX = size.width * ctaSheenProgress
                        val sheenW = size.width * 0.28f
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.34f),
                                    Color.Transparent
                                ),
                                start = Offset(sheenX - sheenW, 0f),
                                end = Offset(sheenX + sheenW, size.height)
                            ),
                            topLeft = Offset.Zero,
                            size = Size(size.width, size.height)
                        )
                    }
                }
                .testTag("google_sign_in_button")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 20.dp)
            ) {
                if (isLoading || isAttemptingAuto) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color(0xFF0E091E),
                        strokeWidth = 2.4.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (isAttemptingAuto) "Checking session..." else "Signing in...",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Text(
                        text = "Continue with Google",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = "Sign in to start your journey",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.72f),
            textAlign = textAlign
        )
    }
}
