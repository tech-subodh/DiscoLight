package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Sports
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SoundboardCategory
import com.example.data.SoundboardEffect
import com.example.engine.SoundboardState
import com.example.ui.components.FloatingToastPill
import com.example.ui.components.liquidGlass
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonRed
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun SoundboardScreen(
    soundboardState: SoundboardState,
    toastMessage: String?,
    onBack: () -> Unit,
    onTriggerEffect: (SoundboardEffect) -> Unit,
    onToggleLoopEffect: (SoundboardEffect) -> Unit,
    onStopAll: () -> Unit,
    onSetMasterVolume: (Float) -> Unit,
    onToggleLoopMode: () -> Unit,
    onToggleFlashSync: () -> Unit,
    onActivateSos: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedCategory by remember { mutableStateOf(SoundboardCategory.ALL) }
    val filteredEffects = remember(selectedCategory) {
        if (selectedCategory == SoundboardCategory.ALL) {
            SoundboardEffect.entries
        } else {
            SoundboardEffect.entries.filter { it.category == selectedCategory }
        }
    }

    val flashBurst = remember { Animatable(0f) }
    LaunchedEffect(soundboardState.triggerNonce) {
        if (soundboardState.triggerNonce > 0L && soundboardState.flashSyncEnabled) {
            flashBurst.snapTo(1f)
            flashBurst.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
            )
        }
    }

    val activeAccent = soundboardState.lastTriggeredEffect?.accentColor ?: NeonAmber

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .drawBehind {
                if (size.width <= 1f || size.height <= 1f) return@drawBehind
                val burst = flashBurst.value
                val level = soundboardState.masterLevel
                val glowAlpha = (0.08f + level * 0.16f + burst * 0.24f).coerceIn(0f, 0.45f)
                val radius = (size.maxDimension * 0.72f).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            activeAccent.copy(alpha = glowAlpha),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.18f),
                        radius = radius
                    ),
                    radius = radius,
                    center = Offset(size.width * 0.5f, size.height * 0.18f)
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
            .testTag("soundboard_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        val columns = when {
            maxWidth >= 840.dp -> 4
            maxWidth >= 580.dp -> 3
            else -> 2
        }
        val isCompactHeight = maxHeight < 500.dp
        val padAspectRatio = if (isCompactHeight) 1.50f else 1.16f

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 960.dp)
        ) {
            // Top Studio Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(SurfaceCard)
                            .testTag("soundboard_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = TextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.soundboard_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.soundboard_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = activeAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // 1-Tap SOS Emergency Override pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(NeonRed.copy(alpha = 0.20f))
                        .border(1.3.dp, NeonRed.copy(alpha = 0.85f), RoundedCornerShape(24.dp))
                        .clickable(onClick = onActivateSos)
                        .padding(horizontal = 12.dp)
                        .testTag("soundboard_sos_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sos,
                        contentDescription = stringResource(R.string.cd_sos_trigger),
                        tint = NeonRed,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.sos_button_label),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary
                    )
                }
            }

            // Live Reactive Speaker Output VU / Spectrum Banner (hidden in tight landscape to keep pads roomy)
            if (!isCompactHeight) {
                SoundboardOutputBanner(
                    soundboardState = soundboardState,
                    accentColor = activeAccent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))
            }

            // Category Filter Strip (48dp touch targets)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SoundboardCategory.entries.forEach { cat ->
                    val selected = cat == selectedCategory
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                if (selected) activeAccent.copy(alpha = 0.24f) else SurfaceCard
                            )
                            .border(
                                width = if (selected) 1.4.dp else 1.dp,
                                color = if (selected) activeAccent else Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(24.dp)
                            )
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 16.dp)
                            .testTag("soundboard_cat_${cat.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (selected) TextPrimary else TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (isCompactHeight) 6.dp else 10.dp))

            // High-Intensity Neon Drum / SFX Pad Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("soundboard_pad_grid")
            ) {
                items(filteredEffects, key = { it.id }) { effect ->
                    val isPlaying = effect in soundboardState.activeEffects
                    val isLooping = effect in soundboardState.loopingEffects
                    val progress = soundboardState.effectProgress[effect] ?: 0f

                    SoundboardPadCard(
                        effect = effect,
                        isPlaying = isPlaying,
                        isLooping = isLooping,
                        progress = progress,
                        triggerNonce = if (soundboardState.lastTriggeredEffect == effect) {
                            soundboardState.triggerNonce
                        } else 0L,
                        aspectRatio = padAspectRatio,
                        onTap = { onTriggerEffect(effect) },
                        onLongPress = { onToggleLoopEffect(effect) }
                    )
                }
            }

            // Bottom Studio Control Deck
            SoundboardStudioDeck(
                soundboardState = soundboardState,
                accentColor = activeAccent,
                onSetMasterVolume = onSetMasterVolume,
                onToggleLoopMode = onToggleLoopMode,
                onToggleFlashSync = onToggleFlashSync,
                onStopAll = onStopAll,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }

        FloatingToastPill(
            message = toastMessage,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 148.dp, start = 16.dp, end = 16.dp)
        )
    }
}

@Composable
private fun SoundboardOutputBanner(
    soundboardState: SoundboardState,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val activeCount = soundboardState.activeEffects.size
    val statusText = when {
        activeCount > 1 -> "${activeCount} SFX LAYERED LIVE"
        activeCount == 1 -> soundboardState.activeEffects.first().title.uppercase()
        !soundboardState.isReady -> stringResource(R.string.soundboard_loading)
        else -> stringResource(R.string.soundboard_tap_hint)
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF0E0E1A))
            .border(
                width = 1.dp,
                color = accentColor.copy(alpha = if (activeCount > 0) 0.75f else 0.25f),
                shape = RoundedCornerShape(18.dp)
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = if (activeCount > 0) 0.28f else 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Speaker,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (activeCount > 0) TextPrimary else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            // 18-bar zero-allocation reactive speaker output meter
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp)
            ) {
                if (size.width <= 1f || size.height <= 1f) return@Canvas
                val barCount = 18
                val gap = 4.dp.toPx()
                val barW = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)
                val level = soundboardState.masterLevel
                val phase = (soundboardState.triggerNonce % 100L).toFloat() * 0.7f
                for (i in 0 until barCount) {
                    val norm = i.toFloat() / (barCount - 1)
                    val envelope = sin(norm * PI).toFloat().coerceIn(0.25f, 1f)
                    val ripple = 0.68f + 0.32f * sin(norm * 8f + phase + level * 9f).toFloat()
                    val hFrac = (0.14f + level * 0.86f * envelope * ripple).coerceIn(0.14f, 1f)
                    val barH = size.height * hFrac
                    val x = i * (barW + gap)
                    val y = (size.height - barH) * 0.5f
                    val col = if (level > 0.03f) {
                        accentColor.copy(alpha = 0.45f + hFrac * 0.55f)
                    } else {
                        Color.White.copy(alpha = 0.14f)
                    }
                    drawRoundRect(
                        color = col,
                        topLeft = Offset(x, y),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW * 0.5f, barW * 0.5f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SoundboardPadCard(
    effect: SoundboardEffect,
    isPlaying: Boolean,
    isLooping: Boolean,
    progress: Float,
    triggerNonce: Long,
    aspectRatio: Float = 1.16f,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val cardShape = RoundedCornerShape(22.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val shockwave = remember { Animatable(0f) }
    LaunchedEffect(triggerNonce) {
        if (triggerNonce > 0L) {
            shockwave.snapTo(0f)
            shockwave.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
            )
        }
    }

    val pressScale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.93f
            isPlaying -> 1.02f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pad_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(cardShape)
            .background(
                Brush.verticalGradient(
                    colors = if (isPlaying) {
                        listOf(
                            effect.accentColor.copy(alpha = 0.34f),
                            Color(0xFF0A0A14)
                        )
                    } else {
                        listOf(
                            Color(0xFF141423),
                            Color(0xFF07070F)
                        )
                    }
                )
            )
            .drawBehind {
                if (size.width <= 1f || size.height <= 1f) return@drawBehind
                val cx = size.width * 0.5f
                val cy = size.height * 0.44f
                val spotRadius = (size.maxDimension * 0.65f).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            effect.accentColor.copy(alpha = if (isPlaying) 0.45f else 0.16f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = spotRadius
                    ),
                    radius = spotRadius,
                    center = Offset(cx, cy)
                )

                // Expanding shockwave ring on every trigger hit
                val wave = shockwave.value
                if (wave in 0.01f..0.99f) {
                    val ringR = (size.minDimension * (0.16f + wave * 0.58f)).coerceAtLeast(1f)
                    drawCircle(
                        color = effect.accentColor.copy(alpha = (1f - wave) * 0.85f),
                        radius = ringR,
                        center = Offset(cx, cy),
                        style = Stroke(width = (1f - wave) * 10f + 2f)
                    )
                }

                // Bottom edge live playback progress bar
                if (isPlaying && progress > 0f) {
                    val barY = size.height - 4.dp.toPx()
                    drawLine(
                        color = effect.accentColor,
                        start = Offset(0f, barY),
                        end = Offset(size.width * progress.coerceIn(0f, 1f), barY),
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
            .border(
                width = if (isPlaying || isPressed) 2.dp else 1.1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        effect.accentColor.copy(alpha = if (isPlaying) 1f else 0.68f),
                        effect.accentColor.copy(alpha = if (isPlaying) 0.45f else 0.18f)
                    )
                ),
                shape = cardShape
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(color = effect.accentColor),
                onClick = onTap,
                onLongClick = onLongPress
            )
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag("soundboard_pad_${effect.id}")
    ) {
        // Loop indicator pill in top-right when pad is latched
        if (isLooping) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(10.dp))
                    .background(effect.accentColor.copy(alpha = 0.28f))
                    .border(1.dp, effect.accentColor, RoundedCornerShape(10.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Loop,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = "LOOP",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }
        } else if (isPlaying) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(effect.accentColor)
            )
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(effect.accentColor.copy(alpha = if (isPlaying) 0.32f else 0.16f))
                    .border(
                        width = 1.2.dp,
                        color = effect.accentColor.copy(alpha = if (isPlaying) 0.95f else 0.45f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = iconForSoundEffect(effect),
                    contentDescription = effect.title,
                    tint = if (isPlaying) Color.White else effect.accentColor,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = effect.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = effect.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (isPlaying) effect.accentColor else TextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SoundboardStudioDeck(
    soundboardState: SoundboardState,
    accentColor: Color,
    onSetMasterVolume: (Float) -> Unit,
    onToggleLoopMode: () -> Unit,
    onToggleFlashSync: () -> Unit,
    onStopAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF0E0E1A))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Master Speaker Volume Slider
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = stringResource(R.string.cd_soundboard_volume),
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
            Slider(
                value = soundboardState.masterVolume,
                onValueChange = onSetMasterVolume,
                valueRange = 0.1f..1.0f,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = accentColor,
                    inactiveTrackColor = Color.White.copy(alpha = 0.18f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("soundboard_volume_slider")
            )
            Text(
                text = "${(soundboardState.masterVolume * 100f).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                modifier = Modifier.width(38.dp),
                textAlign = TextAlign.End
            )
        }

        // Action pills: Flash Sync, Loop Mode, and STOP ALL
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DeckToggleButton(
                label = if (soundboardState.flashSyncEnabled) "FLASH ON" else "FLASH OFF",
                icon = Icons.Rounded.FlashOn,
                active = soundboardState.flashSyncEnabled,
                activeColor = NeonCyan,
                onClick = onToggleFlashSync,
                modifier = Modifier
                    .weight(1f)
                    .testTag("soundboard_flash_toggle")
            )
            DeckToggleButton(
                label = if (soundboardState.loopModeEnabled) "LOOP ON" else "1-SHOT",
                icon = Icons.Rounded.Loop,
                active = soundboardState.loopModeEnabled,
                activeColor = NeonMagenta,
                onClick = onToggleLoopMode,
                modifier = Modifier
                    .weight(1f)
                    .testTag("soundboard_loop_toggle")
            )
            val hasPlaying = soundboardState.activeEffects.isNotEmpty()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1.05f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (hasPlaying) NeonRed.copy(alpha = 0.30f) else Color(0xFF1A1420)
                    )
                    .border(
                        width = if (hasPlaying) 1.5.dp else 1.dp,
                        color = if (hasPlaying) NeonRed else NeonRed.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable(onClick = onStopAll)
                    .padding(horizontal = 8.dp)
                    .testTag("soundboard_stop_all")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = stringResource(R.string.cd_soundboard_stop_all),
                    tint = if (hasPlaying) Color.White else NeonRed,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.soundboard_stop_all),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (hasPlaying) Color.White else NeonRed,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun DeckToggleButton(
    label: String,
    icon: ImageVector,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) activeColor.copy(alpha = 0.22f) else SurfaceCard)
            .border(
                width = if (active) 1.3.dp else 1.dp,
                color = if (active) activeColor else Color.White.copy(alpha = 0.16f),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) activeColor else TextSecondary,
            modifier = Modifier.size(17.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (active) TextPrimary else TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Translucent AMOLED quick-trigger DJ Soundboard overlay sheet that floats above any live
 * light visualizer so users can fire Air Horn, Police Siren, Clapping, etc., without leaving the show.
 */
@Composable
fun SoundboardQuickSheet(
    soundboardState: SoundboardState,
    onTriggerEffect: (SoundboardEffect) -> Unit,
    onToggleLoopEffect: (SoundboardEffect) -> Unit,
    onStopAll: () -> Unit,
    onOpenFullSoundboard: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .statusBarsPadding()
            .displayCutoutPadding(),
        contentAlignment = Alignment.BottomCenter
    ) {
        val quickColumns = if (maxWidth < 350.dp) 2 else 3
        val isCompactHeight = maxHeight < 480.dp
        val maxSheetHeight = (maxHeight * 0.88f).coerceAtLeast(240.dp)
        val gridMaxHeight = (maxHeight * 0.48f).coerceIn(150.dp, 260.dp)
        val padTileHeight = if (isCompactHeight) 78.dp else 98.dp

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .heightIn(max = maxSheetHeight)
                .padding(horizontal = 12.dp, vertical = 14.dp)
                .navigationBarsPadding()
                .liquidGlass(shape = RoundedCornerShape(26.dp), activeTint = NeonAmber)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(16.dp)
                .testTag("soundboard_quick_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.soundboard_quick_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.soundboard_quick_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedVisibility(
                        visible = soundboardState.activeEffects.isNotEmpty(),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(NeonRed.copy(alpha = 0.28f))
                                .border(1.dp, NeonRed, RoundedCornerShape(24.dp))
                                .clickable(onClick = onStopAll)
                                .padding(horizontal = 12.dp)
                                .testTag("soundboard_quick_stop_all"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "STOP",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(NeonAmber.copy(alpha = 0.22f))
                            .border(1.dp, NeonAmber.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                            .clickable(onClick = onOpenFullSoundboard)
                            .padding(horizontal = 12.dp)
                            .testTag("soundboard_open_full"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "FULL DECK",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = TextPrimary,
                            maxLines = 1
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .testTag("soundboard_quick_close")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close_soundboard),
                            tint = TextPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val quickPads = remember {
                listOf(
                    SoundboardEffect.AIR_HORN,
                    SoundboardEffect.POLICE_SIREN,
                    SoundboardEffect.CLAPPING,
                    SoundboardEffect.CROWD_CHEER,
                    SoundboardEffect.BASS_DROP,
                    SoundboardEffect.LASER_ZAP
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(quickColumns),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = gridMaxHeight)
            ) {
                items(quickPads, key = { it.id }) { effect ->
                    val isPlaying = effect in soundboardState.activeEffects
                    val isLooping = effect in soundboardState.loopingEffects
                    QuickSoundPadTile(
                        effect = effect,
                        isPlaying = isPlaying,
                        isLooping = isLooping,
                        tileHeight = padTileHeight,
                        onTap = { onTriggerEffect(effect) },
                        onLongPress = { onToggleLoopEffect(effect) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickSoundPadTile(
    effect: SoundboardEffect,
    isPlaying: Boolean,
    isLooping: Boolean,
    tileHeight: androidx.compose.ui.unit.Dp = 98.dp,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(tileHeight)
            .clip(shape)
            .background(
                if (isPlaying) effect.accentColor.copy(alpha = 0.34f) else Color(0xCC10101D)
            )
            .border(
                width = if (isPlaying) 1.6.dp else 1.dp,
                color = effect.accentColor.copy(alpha = if (isPlaying) 1f else 0.55f),
                shape = shape
            )
            .combinedClickable(
                onClick = onTap,
                onLongClick = onLongPress
            )
            .padding(8.dp)
            .testTag("soundboard_quick_pad_${effect.id}"),
        contentAlignment = Alignment.Center
    ) {
        if (isLooping) {
            Icon(
                imageVector = Icons.Rounded.Loop,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(14.dp)
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = iconForSoundEffect(effect),
                contentDescription = effect.title,
                tint = if (isPlaying) Color.White else effect.accentColor,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = effect.title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun iconForSoundEffect(effect: SoundboardEffect): ImageVector = when (effect) {
    SoundboardEffect.AIR_HORN -> Icons.Rounded.Campaign
    SoundboardEffect.POLICE_SIREN -> Icons.Rounded.NotificationsActive
    SoundboardEffect.CLAPPING -> Icons.Rounded.PanTool
    SoundboardEffect.CROWD_CHEER -> Icons.Rounded.Celebration
    SoundboardEffect.BASS_DROP -> Icons.Rounded.GraphicEq
    SoundboardEffect.LASER_ZAP -> Icons.Rounded.Bolt
    SoundboardEffect.DJ_SCRATCH -> Icons.Rounded.Album
    SoundboardEffect.ALARM_KLAXON -> Icons.Rounded.WarningAmber
    SoundboardEffect.PARTY_WHISTLE -> Icons.Rounded.Sports
    SoundboardEffect.DRUM_ROLL -> Icons.Rounded.Speaker
}
