package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.example.domain.RankSystem
import com.example.domain.RankTier
import com.example.ui.theme.AccentPink
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.CosmicBg
import com.example.ui.theme.CosmicSurface
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MythicGold
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
fun WelcomeOverlay(
    displayName: String,
    isFirstTime: Boolean,
    onDismiss: () -> Unit
) {
    val cleanName = displayName.trim().ifBlank { "Otaku" }.take(24)
    var typedCount by remember(cleanName) { mutableIntStateOf(0) }
    val popScale = remember { Animatable(0.4f) }
    val ringScale = remember { Animatable(1f) }
    val ringAlpha = remember { Animatable(0.8f) }

    val cursorTransition = rememberInfiniteTransition(label = "cursor")
    val cursorAlpha by cursorTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursorAlpha"
    )

    LaunchedEffect(cleanName) {
        popScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    LaunchedEffect(cleanName) {
        ringScale.animateTo(2.2f, animationSpec = tween(1400, easing = FastOutSlowInEasing))
    }

    LaunchedEffect(cleanName) {
        ringAlpha.animateTo(0f, animationSpec = tween(1400, easing = FastOutSlowInEasing))
    }

    LaunchedEffect(cleanName) {
        delay(450)
        for (i in 1..cleanName.length) {
            typedCount = i
            delay(45)
        }
        delay(1300)
        onDismiss()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(90f)
            .background(CosmicBg.copy(alpha = 0.92f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .scale(ringScale.value)
                        .alpha(ringAlpha.value)
                        .border(2.dp, AccentViolet, RoundedCornerShape(22.dp))
                )
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .scale(popScale.value)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.linearGradient(listOf(AccentViolet, AccentPink))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color(0xFF0B0B12),
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            Text(
                text = if (isFirstTime) "Welcome to Aniriftia" else "Welcome back",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = cleanName.take(typedCount),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.8).sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(30.dp)
                        .alpha(cursorAlpha)
                        .background(AccentViolet, RoundedCornerShape(2.dp))
                )
            }
        }
    }
}

private data class ConfettiParticle(
    var x: Float,
    var y: Float,
    val vx: Float,
    var vy: Float,
    val size: Float,
    var rotation: Float,
    val color: Color
)

@Composable
fun RankChangeOverlay(
    fromLevel: Int,
    toLevel: Int,
    onDismiss: () -> Unit
) {
    val fromRank: RankTier? = remember(fromLevel) { RankSystem.getRank(fromLevel) }
    val toRank: RankTier = remember(toLevel) { RankSystem.getRank(toLevel) }
    val isRankUp = toLevel >= fromLevel

    val oldAlpha = remember { Animatable(1f) }
    val oldScale = remember { Animatable(1f) }
    val newAlpha = remember { Animatable(0f) }
    val newScale = remember { Animatable(0.3f) }
    val glowAlpha = remember { Animatable(0f) }
    val glowScale = remember { Animatable(0.3f) }
    var confettiTick by remember { mutableIntStateOf(0) }
    var confettiParticles by remember { mutableStateOf<List<ConfettiParticle>>(emptyList()) }

    LaunchedEffect(fromLevel, toLevel) {
        delay(450)
        oldAlpha.animateTo(0f, tween(550))
    }
    LaunchedEffect(fromLevel, toLevel) {
        delay(450)
        oldScale.animateTo(0.6f, tween(550))
    }

    LaunchedEffect(fromLevel, toLevel) {
        delay(950)
        newAlpha.animateTo(1f, tween(350))
    }
    LaunchedEffect(fromLevel, toLevel) {
        delay(950)
        newScale.animateTo(
            1.15f,
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
        )
    }

    LaunchedEffect(fromLevel, toLevel) {
        delay(950)
        glowAlpha.animateTo(0.75f, tween(450))
        glowAlpha.animateTo(0f, tween(900))
    }
    LaunchedEffect(fromLevel, toLevel) {
        delay(950)
        glowScale.animateTo(1.7f, tween(1350))
    }

    LaunchedEffect(fromLevel, toLevel) {
        if (isRankUp) {
            delay(1000)
            val colors = listOf(toRank.accentColor, AccentViolet, AccentPink, MythicGold)
            confettiParticles = List(75) {
                ConfettiParticle(
                    x = 0.5f,
                    y = 0.5f,
                    vx = (Random.nextFloat() - 0.5f) * 0.03f,
                    vy = -Random.nextFloat() * 0.025f - 0.005f,
                    size = 10f + Random.nextFloat() * 14f,
                    rotation = Random.nextFloat() * 360f,
                    color = colors[it % colors.size]
                )
            }
            for (tick in 1..110) {
                confettiParticles.forEach { p ->
                    p.vy += 0.00085f
                    p.x += p.vx
                    p.y += p.vy
                    p.rotation += 8f
                }
                confettiTick = tick
                delay(16)
            }
            confettiParticles = emptyList()
        }
    }

    LaunchedEffect(fromLevel, toLevel) {
        delay(4200)
        onDismiss()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(92f)
            .background(CosmicBg.copy(alpha = 0.92f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        if (confettiParticles.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val frameTrigger = confettiTick
                if (frameTrigger >= 0) {
                    confettiParticles.forEach { p ->
                        val px = p.x * size.width
                        val py = p.y * size.height
                        rotate(p.rotation, pivot = Offset(px, py)) {
                            drawRect(
                                color = p.color,
                                topLeft = Offset(px - p.size / 2f, py - p.size / 2f),
                                size = Size(p.size, p.size * 0.6f)
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (isRankUp) "RANK UP!" else "RANK CHANGED",
                style = MaterialTheme.typography.titleSmall,
                color = toRank.accentColor,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.4.sp
            )

            Spacer(Modifier.height(20.dp))

            Box(
                modifier = Modifier.size(220.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(200.dp)
                        .scale(glowScale.value)
                        .alpha(glowAlpha.value)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(toRank.accentColor, Color.Transparent)
                            )
                        )
                )

                if (fromRank != null) {
                    Column(
                        modifier = Modifier
                            .scale(oldScale.value)
                            .alpha(oldAlpha.value),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        RankEmblemIcon(level = fromLevel, size = 84.dp)
                        Spacer(Modifier.height(8.dp))
                        RankBadge(level = fromLevel, compact = false)
                    }
                }

                Column(
                    modifier = Modifier
                        .scale(newScale.value)
                        .alpha(newAlpha.value),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    RankEmblemIcon(level = toLevel, size = 96.dp)
                    Spacer(Modifier.height(10.dp))
                    RankBadge(level = toLevel, compact = false)
                }
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = "Tap anywhere to continue",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun LevelUpPillToast(
    level: Int?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(85f)
            .navigationBarsPadding()
            .padding(bottom = 86.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = level != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { -it / 2 } + fadeOut()
        ) {
            if (level != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Brush.linearGradient(listOf(AccentViolet, AccentPink)))
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Color(0xFF0B0B12),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Level $level",
                            color = Color(0xFF0B0B12),
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun UsernamePickerDialog(
    initialName: String,
    isFirstTime: Boolean,
    isSaving: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit = {},
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var nameInput by remember(initialName) { mutableStateOf(initialName.take(24)) }
    var localError by remember { mutableStateOf<String?>(null) }
    val shakeOffset = remember { Animatable(0f) }

    suspend fun triggerShake() {
        val offsets = listOf(-16f, 16f, -12f, 12f, -6f, 6f, 0f)
        for (px in offsets) {
            shakeOffset.animateTo(px, tween(45))
        }
    }

    LaunchedEffect(errorMessage) {
        if (!errorMessage.isNullOrBlank()) {
            triggerShake()
        }
    }

    var shakeSeq by remember { mutableIntStateOf(0) }
    LaunchedEffect(shakeSeq) {
        if (shakeSeq > 0) {
            triggerShake()
        }
    }

    fun submit() {
        val clean = RankSystem.normalizeDisplayName(nameInput)
        if (!RankSystem.isValidDisplayName(clean)) {
            localError = "Use 2–24 characters (letters, numbers, spaces, _ . -)"
            shakeSeq++
            return
        }
        localError = null
        onSave(clean)
    }

    val activeError = localError ?: errorMessage
    val isLocallyValid = RankSystem.isValidDisplayName(nameInput) && activeError == null

    Dialog(
        onDismissRequest = { if (!isFirstTime && !isSaving) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !isFirstTime && !isSaving,
            dismissOnClickOutside = !isFirstTime && !isSaving
        )
    ) {
        Surface(
            color = CosmicSurface,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .widthIn(max = 390.dp)
                .fillMaxWidth()
                .border(1.dp, AccentViolet.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (isFirstTime) "Choose your name" else "Change name",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "2–24 characters · letters, numbers, space _ . -",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = {
                        if (it.length <= 24) {
                            nameInput = it
                            localError = null
                            if (errorMessage != null) onClearError()
                        }
                    },
                    singleLine = true,
                    isError = activeError != null,
                    placeholder = { Text("Enter unique username") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = if (isLocallyValid) EmeraldSuccess else AccentViolet,
                        unfocusedBorderColor = if (isLocallyValid && isSaving) EmeraldSuccess else MaterialTheme.colorScheme.outline,
                        errorBorderColor = CrimsonDanger
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("username_picker_input")
                )

                if (activeError != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = activeError,
                        style = MaterialTheme.typography.labelSmall,
                        color = CrimsonDanger,
                        textAlign = TextAlign.Center
                    )
                } else if (isLocallyValid) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Handle: @${RankSystem.usernameKeyOf(nameInput)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldSuccess,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!isFirstTime) {
                        OutlinedButton(
                            onClick = onDismiss,
                            enabled = !isSaving,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("cancel_username_button")
                        ) {
                            Text("Cancel")
                        }
                    }
                    Button(
                        onClick = { submit() },
                        enabled = !isSaving,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentViolet,
                            contentColor = Color(0xFF0E091E)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_username_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF0E091E)
                            )
                        } else {
                            Text("Save", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
