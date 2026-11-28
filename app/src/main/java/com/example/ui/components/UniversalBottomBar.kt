package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoubleArrow
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.example.R
import com.example.data.ActiveAudioSource
import com.example.data.VisualizerShape
import com.example.engine.FlashlightStrobeState
import com.example.engine.VoiceRecognitionState
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonLime
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonRed
import com.example.ui.theme.TextPrimary
import java.util.Locale

/**
 * Lightweight 20–30% translucent liquid glass surface so edge-to-edge lights glow right through.
 */
fun Modifier.liquidGlass(
    shape: Shape,
    activeTint: Color? = null
): Modifier {
    val fillBrush = if (activeTint != null) {
        Brush.verticalGradient(
            colors = listOf(
                activeTint.copy(alpha = 0.34f),
                activeTint.copy(alpha = 0.22f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.20f),
                Color.Black.copy(alpha = 0.26f)
            )
        )
    }

    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            (activeTint ?: Color.White).copy(alpha = if (activeTint != null) 0.78f else 0.48f),
            Color.White.copy(alpha = 0.14f)
        )
    )

    return this
        .clip(shape)
        .background(Color.Black.copy(alpha = 0.22f))
        .background(fillBrush)
        .border(width = 1.dp, brush = borderBrush, shape = shape)
}

/**
 * Detects deliberate horizontal left/right swipes to cycle active light modes smoothly
 * without interfering with center taps or locked screens.
 */
fun Modifier.horizontalModeSwipe(
    enabled: Boolean,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit
): Modifier {
    if (!enabled) return this
    return this.pointerInput(enabled, onSwipeNext, onSwipePrevious) {
        val thresholdPx = 72.dp.toPx()
        var totalDrag = 0f
        var triggered = false
        detectHorizontalDragGestures(
            onDragStart = {
                totalDrag = 0f
                triggered = false
            },
            onDragCancel = {
                totalDrag = 0f
                triggered = false
            },
            onDragEnd = {
                if (!triggered) {
                    if (totalDrag <= -thresholdPx) {
                        onSwipeNext()
                    } else if (totalDrag >= thresholdPx) {
                        onSwipePrevious()
                    }
                }
                totalDrag = 0f
                triggered = false
            },
            onHorizontalDrag = { _, dragAmount ->
                totalDrag += dragAmount
                if (!triggered && totalDrag <= -thresholdPx * 1.45f) {
                    triggered = true
                    onSwipeNext()
                } else if (!triggered && totalDrag >= thresholdPx * 1.45f) {
                    triggered = true
                    onSwipePrevious()
                }
            }
        )
    }
}

@Composable
fun VisualizerTopOverlay(
    modeLabel: String,
    sourceBadge: ActiveAudioSource,
    showControls: Boolean,
    showLockButton: Boolean,
    isLocked: Boolean,
    onBack: () -> Unit,
    onToggleLock: () -> Unit,
    isVoiceListening: Boolean = false,
    onToggleVoiceCommand: (() -> Unit)? = null,
    onActivateSos: (() -> Unit)? = null,
    isSoundboardActive: Boolean = false,
    onOpenSoundboard: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .displayCutoutPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f, fill = false)) {
            androidx.compose.animation.AnimatedVisibility(
                visible = showControls && !isLocked,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .liquidGlass(shape = RoundedCornerShape(24.dp))
                        .padding(end = 12.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("visualizer_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = Color.White
                        )
                    }
                    Text(
                        text = modeLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                when (sourceBadge) {
                                    ActiveAudioSource.MICROPHONE -> NeonMagenta.copy(alpha = 0.26f)
                                    ActiveAudioSource.LOCAL_MUSIC,
                                    ActiveAudioSource.DEMO_SYNTH -> NeonCyan.copy(alpha = 0.26f)
                                    ActiveAudioSource.AUTO -> Color.White.copy(alpha = 0.18f)
                                }
                            )
                            .border(
                                0.75.dp,
                                Color.White.copy(alpha = 0.28f),
                                RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = sourceBadge.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onActivateSos != null) {
                AnimatedVisibility(
                    visible = showControls && !isLocked,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                activeTint = NeonRed
                            )
                            .clickable(onClick = onActivateSos)
                            .testTag("visualizer_sos_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sos,
                            contentDescription = stringResource(R.string.cd_sos_trigger),
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            if (onOpenSoundboard != null) {
                AnimatedVisibility(
                    visible = showControls && !isLocked,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                activeTint = if (isSoundboardActive) NeonAmber else null
                            )
                            .clickable(onClick = onOpenSoundboard)
                            .testTag("visualizer_soundboard_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Campaign,
                            contentDescription = stringResource(R.string.cd_open_soundboard),
                            tint = if (isSoundboardActive) Color.White else NeonAmber,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }
            }

            if (onToggleVoiceCommand != null) {
                AnimatedVisibility(
                    visible = (showControls && !isLocked) || isVoiceListening,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                activeTint = if (isVoiceListening) NeonCyan else null
                            )
                            .clickable(onClick = onToggleVoiceCommand)
                            .testTag("voice_command_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = stringResource(R.string.cd_voice_command),
                            tint = if (isVoiceListening) NeonCyan else Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            if (showLockButton) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            activeTint = if (isLocked) NeonAmber else null
                        )
                        .clickable(onClick = onToggleLock)
                        .testTag("screen_lock_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        contentDescription = stringResource(R.string.cd_lock_screen),
                        tint = if (isLocked) NeonAmber else Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun UniversalBottomControlBar(
    isVisible: Boolean,
    isSpecialFxMode: Boolean,
    showMicButton: Boolean,
    isMicActive: Boolean,
    micInputSensitivity: Int = 55,
    micInputLevel: Float = 0f,
    isVibrationOn: Boolean,
    isTorchOn: Boolean,
    sensitivity: Int,
    showPlayerControls: Boolean,
    isPlayingMusic: Boolean,
    currentTrackTitle: String,
    onLeftAction: () -> Unit,
    onToggleMic: () -> Unit,
    onUpdateMicInputSensitivity: (Int) -> Unit = {},
    onToggleVibration: () -> Unit,
    onCycleHapticPattern: () -> Unit = {},
    onToggleTorch: () -> Unit,
    onActivateSos: (() -> Unit)? = null,
    onDecreaseSensitivity: () -> Unit,
    onIncreaseSensitivity: () -> Unit,
    onPrevTrack: () -> Unit,
    onPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPickLocalAudio: () -> Unit,
    activeShape: VisualizerShape? = null,
    onOpenShapeMenu: (() -> Unit)? = null,
    onPreviousShape: (() -> Unit)? = null,
    onNextShape: (() -> Unit)? = null,
    flashlightStrobeState: FlashlightStrobeState? = null,
    modifier: Modifier = Modifier
) {
    var micSliderCollapsed by remember { mutableStateOf(false) }
    var micSliderManualOpen by remember { mutableStateOf(false) }

    LaunchedEffect(isMicActive) {
        if (isMicActive) {
            micSliderCollapsed = false
        } else {
            micSliderManualOpen = false
        }
    }

    val showMicSensitivitySlider = showMicButton &&
        ((isMicActive && !micSliderCollapsed) || micSliderManualOpen)

    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .displayCutoutPadding()
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        // Completely transparent outer layout — centered & capped on tablets so lights glow edge-to-edge
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .testTag("universal_bottom_bar"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Floating Liquid-Glass Microphone Input Sensitivity Slider (auto-opens when Mic is live; long-press Mic to toggle anytime)
                AnimatedVisibility(
                    visible = showMicSensitivitySlider,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    LiveMicSensitivitySliderPill(
                        micSensitivity = micInputSensitivity,
                        micInputLevel = micInputLevel,
                        isMicActive = isMicActive,
                        onUpdateMicSensitivity = onUpdateMicInputSensitivity
                    )
                }

                // Floating Liquid-Glass Rear Camera LED Hardware Strobe Frequency Pill
                AnimatedVisibility(
                    visible = flashlightStrobeState?.isStrobeRunning == true,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    if (flashlightStrobeState != null) {
                        FlashlightStrobeStatusPill(
                            strobeState = flashlightStrobeState,
                            onToggleOff = onToggleTorch
                        )
                    }
                }

                // Floating Liquid-Glass Visualizer Shape Switcher Pill (Circle Wave, Vertical Bars, Particle Burst, etc.)
                if (activeShape != null && onOpenShapeMenu != null && onPreviousShape != null && onNextShape != null) {
                    VisualizerShapeQuickBar(
                        activeShape = activeShape,
                        onOpenMenu = onOpenShapeMenu,
                        onPreviousShape = onPreviousShape,
                        onNextShape = onNextShape
                    )
                }

                // Row 1: Individual floating translucent liquid-glass control circles & speed pill
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val itemCount = 3 + (if (isSpecialFxMode) 1 else 0) + (if (showMicButton) 1 else 0)
                    val needsScroll = maxWidth < (if (itemCount >= 5) 360.dp else 310.dp)
                    Row(
                        modifier = if (needsScroll) {
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        } else {
                            Modifier.fillMaxWidth()
                        },
                        horizontalArrangement = if (needsScroll) {
                            Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                        } else {
                            Arrangement.SpaceEvenly
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                // Special FX next-effect button ONLY in Special FX mode (Settings gear removed from active light modes)
                if (isSpecialFxMode) {
                    FloatingGlassButton(
                        active = true,
                        activeColor = NeonCyan,
                        onClick = onLeftAction,
                        testTag = "next_fx_button"
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DoubleArrow,
                            contentDescription = stringResource(R.string.cd_next_fx),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Flashlight / Torch Toggle (Tap: ON/OFF, Long-Press: Emergency SOS Override)
                FloatingGlassButton(
                    active = isTorchOn,
                    activeColor = NeonAmber,
                    onClick = onToggleTorch,
                    onLongClick = onActivateSos,
                    testTag = "bottom_torch_button"
                ) {
                    Icon(
                        imageVector = if (isTorchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                        contentDescription = stringResource(R.string.cd_torch_toggle),
                        tint = if (isTorchOn) NeonAmber else Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // Vibration Toggle (Tap: ON/OFF, Long-Press: cycle beat haptic pattern live)
                FloatingGlassButton(
                    active = isVibrationOn,
                    activeColor = NeonLime,
                    onClick = onToggleVibration,
                    onLongClick = onCycleHapticPattern,
                    testTag = "bottom_vibration_button"
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Vibration,
                        contentDescription = stringResource(R.string.cd_vibe_toggle),
                        tint = if (isVibrationOn) NeonLime else Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // Conditional Master Mic Button (Tap: Mic ON/OFF, Long-Press: toggle live Mic Gain slider)
                if (showMicButton) {
                    FloatingGlassButton(
                        active = isMicActive,
                        activeColor = NeonMagenta,
                        onClick = onToggleMic,
                        onLongClick = {
                            if (isMicActive) {
                                micSliderCollapsed = !micSliderCollapsed
                            } else {
                                micSliderManualOpen = !micSliderManualOpen
                            }
                        },
                        testTag = "bottom_mic_toggle_button"
                    ) {
                        Icon(
                            imageVector = if (isMicActive) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                            contentDescription = stringResource(R.string.cd_mic_toggle),
                            tint = if (isMicActive) NeonMagenta else Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Speed / Sensitivity floating liquid-glass pill (- | 50 | +)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.liquidGlass(shape = RoundedCornerShape(24.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDecreaseSensitivity)
                            .testTag("speed_minus_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = stringResource(R.string.cd_speed_down),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = sensitivity.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .testTag("speed_value_label")
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onIncreaseSensitivity)
                            .testTag("speed_plus_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.cd_speed_up),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    }
                }
            }

            // Row 2: Floating translucent liquid-glass Music Player pill
            if (showPlayerControls) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(shape = RoundedCornerShape(26.dp))
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onPickLocalAudio,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("pick_local_audio_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AudioFile,
                            contentDescription = stringResource(R.string.cd_upload_audio),
                            tint = NeonCyan,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    Text(
                        text = currentTrackTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onPrevTrack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("media_prev_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = stringResource(R.string.cd_prev_track),
                                tint = Color.White
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .liquidGlass(
                                    shape = CircleShape,
                                    activeTint = if (isPlayingMusic) NeonCyan else null
                                )
                                .clickable(onClick = onPlayPause)
                                .testTag("media_play_pause_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlayingMusic) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.cd_play_pause),
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = onNextTrack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("media_next_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = stringResource(R.string.cd_next_track),
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun LiveMicSensitivitySliderPill(
    micSensitivity: Int,
    micInputLevel: Float,
    isMicActive: Boolean,
    onUpdateMicSensitivity: (Int) -> Unit
) {
    val envLabel = when {
        micSensitivity <= 32 -> stringResource(R.string.mic_env_loud)
        micSensitivity <= 70 -> stringResource(R.string.mic_env_normal)
        else -> stringResource(R.string.mic_env_quiet)
    }
    val norm = (micSensitivity.coerceIn(1, 100) - 1) / 99f
    val gainDb = (-11.0f + norm * 23.5f).roundToInt()
    val gainDbText = if (gainDb >= 0) "+${gainDb}dB" else "${gainDb}dB"
    val animatedLevel by animateFloatAsState(
        targetValue = if (isMicActive) micInputLevel.coerceIn(0.03f, 1f) else 0f,
        animationSpec = tween(durationMillis = 70),
        label = "live_mic_vu_level"
    )
    val cdSlider = stringResource(R.string.cd_mic_sensitivity_slider)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = RoundedCornerShape(22.dp),
                activeTint = if (isMicActive) NeonMagenta else null
            )
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag("live_mic_sensitivity_card"),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f, fill = false),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = if (isMicActive) NeonMagenta else NeonCyan,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.mic_sensitivity_short),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            (if (isMicActive) NeonMagenta else NeonCyan).copy(alpha = 0.24f)
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = envLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = "$micSensitivity% · $gainDbText",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (isMicActive) NeonMagenta else NeonCyan,
                maxLines = 1,
                modifier = Modifier.testTag("live_mic_sensitivity_value")
            )
        }

        // Live calibrated acoustic VU meter bar when mic is actively listening
        if (isMicActive) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 3.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.14f))
                    .testTag("live_mic_vu_meter")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedLevel)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(NeonCyan, NeonLime, NeonMagenta)
                            )
                        )
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "LOUD",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.78f)
            )
            Slider(
                value = micSensitivity.toFloat(),
                onValueChange = { onUpdateMicSensitivity(it.roundToInt()) },
                valueRange = 1f..100f,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "$cdSlider: $micSensitivity%" }
                    .testTag("live_mic_sensitivity_slider"),
                colors = SliderDefaults.colors(
                    thumbColor = if (isMicActive) NeonMagenta else NeonCyan,
                    activeTrackColor = if (isMicActive) NeonMagenta else NeonCyan,
                    inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                )
            )
            Text(
                text = "QUIET",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.78f)
            )
        }
    }
}

@Composable
private fun FlashlightStrobeStatusPill(
    strobeState: FlashlightStrobeState,
    onToggleOff: () -> Unit
) {
    val freqFormatted = String.format(Locale.US, "%.1f", strobeState.frequencyHz)
    val prefix = stringResource(R.string.flashlight_strobe_prefix)
    val cdBadge = stringResource(R.string.cd_flashlight_strobe_badge)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .height(48.dp)
            .liquidGlass(
                shape = RoundedCornerShape(24.dp),
                activeTint = NeonAmber
            )
            .clickable(onClick = onToggleOff)
            .padding(horizontal = 14.dp)
            .semantics {
                contentDescription = "$cdBadge: $freqFormatted Hz ${strobeState.syncSourceLabel}"
            }
            .testTag("flashlight_strobe_freq_badge")
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(if (strobeState.isLedLit) Color.White else NeonAmber.copy(alpha = 0.45f))
                .border(1.dp, NeonAmber, CircleShape)
        )
        Icon(
            imageVector = Icons.Rounded.FlashlightOn,
            contentDescription = null,
            tint = if (strobeState.isLedLit) Color.White else NeonAmber,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = "$prefix · ${freqFormatted} Hz · ${strobeState.syncSourceLabel}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FloatingGlassButton(
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    testTag: String,
    content: @Composable () -> Unit
) {
    val clickMod = if (onLongClick != null) {
        Modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick
        )
    } else {
        Modifier.clickable(onClick = onClick)
    }
    Box(
        modifier = Modifier
            .size(48.dp)
            .liquidGlass(
                shape = CircleShape,
                activeTint = if (active) activeColor else null
            )
            .then(clickMod)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
fun FloatingToastPill(
    message: String?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        if (message != null) {
            Box(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .liquidGlass(shape = RoundedCornerShape(24.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .testTag("mode_toast_pill")
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun VoiceListeningBanner(
    voiceState: VoiceRecognitionState,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "voice_pulse")
    val idlePulse by pulseTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "voice_dot_pulse"
    )

    AnimatedVisibility(
        visible = voiceState.isListening,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val dynamicScale = (idlePulse + voiceState.voiceLevel * 0.45f).coerceIn(0.85f, 1.65f)
        Row(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .liquidGlass(
                    shape = RoundedCornerShape(26.dp),
                    activeTint = NeonCyan
                )
                .clickable(onClick = onStop)
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                .testTag("voice_listening_banner"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .scale(dynamicScale)
                    .clip(CircleShape)
                    .background(NeonCyan.copy(alpha = 0.28f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(16.dp)
                )
            }

            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = "LISTENING · VOICE COMMAND",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = voiceState.partialTranscript.ifBlank { stringResource(R.string.voice_hint) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onStop,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("voice_stop_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Stop listening",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
