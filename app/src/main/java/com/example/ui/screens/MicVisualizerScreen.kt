package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AudioAnalysisFrame
import com.example.engine.FlashlightStrobeState
import com.example.engine.VoiceRecognitionState
import com.example.ui.components.DynamicShapePreset
import com.example.ui.components.FloatingToastPill
import com.example.ui.components.MicReactiveMusicVisualizer
import com.example.ui.components.RandomColorsModal
import com.example.ui.components.UniversalBottomControlBar
import com.example.ui.components.VisualizerTopOverlay
import com.example.ui.components.VoiceListeningBanner
import com.example.ui.components.horizontalModeSwipe
import com.example.ui.components.liquidGlass
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonLime
import com.example.ui.theme.NeonMagenta
import com.example.ui.viewmodel.DiscoUiState
import kotlin.math.roundToInt

/**
 * Full-screen 60 FPS Microphone-Reactive Dynamic Shapes Visualizer screen.
 * Embeds [MicReactiveMusicVisualizer] edge-to-edge with live mic permission handling,
 * dynamic shape preset switching, 3-band telemetry, and hardware torch/haptics sync.
 */
@Composable
fun MicVisualizerScreen(
    uiState: DiscoUiState,
    audioFrame: AudioAnalysisFrame,
    isPlayingMusic: Boolean,
    isMicActive: Boolean,
    voiceState: VoiceRecognitionState,
    currentTrackTitle: String,
    flashlightStrobeState: FlashlightStrobeState,
    isSoundboardActive: Boolean,
    onAutoStartMicIfPermitted: () -> Unit,
    onBack: () -> Unit,
    onSwipeNextMode: () -> Unit,
    onSwipePreviousMode: () -> Unit,
    onOpenOptions: () -> Unit,
    onToggleMic: () -> Unit,
    onUpdateMicInputSensitivity: (Int) -> Unit,
    onToggleVoiceCommand: () -> Unit,
    onToggleVibration: () -> Unit,
    onCycleHapticPattern: () -> Unit,
    onToggleTorch: () -> Unit,
    onAdjustSensitivity: (Int) -> Unit,
    onPrevTrack: () -> Unit,
    onPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPickLocalAudio: () -> Unit,
    onToggleLock: () -> Unit,
    onCenterTapped: () -> Unit,
    onDismissColorModal: () -> Unit,
    onTogglePaletteColor: (Int) -> Unit,
    onSetUseAllShades: (Boolean) -> Unit,
    onSetAlternateLeftRight: (Boolean) -> Unit,
    onActivateSos: () -> Unit,
    onOpenSoundboard: () -> Unit,
    onSyncFlashlightFrequency: (frequencyHz: Float, intensity: Float, sourceLabel: String) -> Unit
) {
    BackHandler {
        if (uiState.showColorModal) {
            onDismissColorModal()
        } else if (!uiState.isScreenLocked) {
            onBack()
        }
    }

    var activePreset by rememberSaveable { mutableStateOf(DynamicShapePreset.ORBIT_GEOMETRY) }
    var measuredFps by remember { mutableIntStateOf(60) }

    val activeColors = remember(uiState.paletteConfig, uiState.options.largePalette) {
        uiState.paletteConfig.resolveActiveColors(uiState.options.largePalette)
    }
    val speedFactor = (0.35f + (uiState.sensitivity / 100f) * 1.65f)
    val latestSyncFlashlight by rememberUpdatedState(onSyncFlashlightFrequency)
    val latestTorchEnabled by rememberUpdatedState(uiState.torchEnabled)
    val latestSpeedFactor by rememberUpdatedState(speedFactor)

    // Automatically engage live microphone input on entry when RECORD_AUDIO is already granted
    LaunchedEffect(Unit) {
        onAutoStartMicIfPermitted()
    }

    // Keep rear camera LED flashlight strobe synced to visualizer energy when torch is enabled
    LaunchedEffect(uiState.torchEnabled) {
        if (!uiState.torchEnabled) {
            latestSyncFlashlight(0f, 0f, "OFF")
        } else {
            val initHz = (1.8f + latestSpeedFactor * 2.6f).coerceIn(1.2f, 9.5f)
            latestSyncFlashlight(initHz, 0.9f, "MIC SHAPES")
        }
    }

    val controlsVisible = uiState.areControlsVisible && !uiState.isScreenLocked

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .horizontalModeSwipe(
                enabled = !uiState.isScreenLocked &&
                    !uiState.showColorModal &&
                    !uiState.showPresetMenu &&
                    !uiState.showShapeMenu &&
                    !uiState.showSoundboardSheet,
                onSwipeNext = onSwipeNextMode,
                onSwipePrevious = onSwipePreviousMode
            )
            .pointerInput(uiState.isScreenLocked, uiState.areControlsVisible) {
                detectTapGestures(onTap = { onCenterTapped() })
            }
    ) {
        // 1. Reusable 60 FPS Microphone-Reactive Dynamic Shapes Canvas Component
        MicReactiveMusicVisualizer(
            audioFrame = audioFrame,
            isMicActive = isMicActive,
            paletteColors = activeColors,
            shapePreset = activePreset,
            speedFactor = speedFactor,
            modifier = Modifier.fillMaxSize(),
            onFrameTelemetry = { fps, energy, beatHit ->
                measuredFps = fps
                if (latestTorchEnabled) {
                    val dynamicHz = (1.6f + latestSpeedFactor * 2.4f + energy * 4.2f + if (beatHit) 1.4f else 0f)
                        .coerceIn(1.2f, 10.5f)
                    latestSyncFlashlight(
                        dynamicHz,
                        maxOf(energy, if (beatHit) 1f else 0.6f),
                        if (isMicActive) "MIC SHAPES" else "SHAPES"
                    )
                }
            }
        )

        // 2. Top Safe-Area Overlay + Live Mic Telemetry / Enable Mic CTA
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            VisualizerTopOverlay(
                modeLabel = stringResource(R.string.mic_visualizer_title),
                sourceBadge = audioFrame.source,
                showControls = uiState.areControlsVisible,
                showLockButton = uiState.options.screenLockButton,
                isLocked = uiState.isScreenLocked,
                onBack = onBack,
                onToggleLock = onToggleLock,
                isVoiceListening = voiceState.isListening,
                onToggleVoiceCommand = onToggleVoiceCommand,
                onActivateSos = onActivateSos,
                isSoundboardActive = isSoundboardActive,
                onOpenSoundboard = onOpenSoundboard
            )

            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                MicLiveStatusPill(
                    isMicActive = isMicActive,
                    measuredFps = measuredFps,
                    audioFrame = audioFrame,
                    onToggleMic = onToggleMic,
                    modifier = Modifier
                        .displayCutoutPadding()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
        }

        // 3. Bottom Safe-Area Controls: Dynamic Shape Preset Strip + Universal Bottom Control Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                DynamicShapePresetStrip(
                    activePreset = activePreset,
                    onSelectPreset = { activePreset = it },
                    modifier = Modifier
                        .displayCutoutPadding()
                        .padding(horizontal = 14.dp)
                        .widthIn(max = 600.dp)
                )
            }

            UniversalBottomControlBar(
                isVisible = controlsVisible,
                isSpecialFxMode = false,
                showMicButton = uiState.options.enableMicButtonInAllModes,
                isMicActive = isMicActive,
                micInputSensitivity = uiState.options.micInputSensitivity,
                micInputLevel = audioFrame.micInputLevel,
                isVibrationOn = uiState.vibrationEnabled || uiState.options.rhythmHapticsEnabled,
                isTorchOn = uiState.torchEnabled,
                sensitivity = uiState.sensitivity,
                showPlayerControls = uiState.options.playerControlButtons,
                isPlayingMusic = isPlayingMusic,
                currentTrackTitle = currentTrackTitle,
                onLeftAction = onOpenOptions,
                onToggleMic = onToggleMic,
                onUpdateMicInputSensitivity = onUpdateMicInputSensitivity,
                onToggleVibration = onToggleVibration,
                onCycleHapticPattern = onCycleHapticPattern,
                onToggleTorch = onToggleTorch,
                onActivateSos = onActivateSos,
                onDecreaseSensitivity = { onAdjustSensitivity(-10) },
                onIncreaseSensitivity = { onAdjustSensitivity(+10) },
                onPrevTrack = onPrevTrack,
                onPlayPause = onPlayPause,
                onNextTrack = onNextTrack,
                onPickLocalAudio = onPickLocalAudio,
                flashlightStrobeState = flashlightStrobeState
            )
        }

        // 4. Voice Command Listening Banner
        VoiceListeningBanner(
            voiceState = voiceState,
            onStop = onToggleVoiceCommand,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(top = 112.dp, start = 16.dp, end = 16.dp)
        )

        // 5. Floating Toast Pill
        uiState.toastMessage?.let { toast ->
            FloatingToastPill(
                message = toast,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
            )
        }

        // 6. Color Palette Customization Modal (opened by tapping the visualizer canvas)
        if (uiState.showColorModal) {
            RandomColorsModal(
                config = uiState.paletteConfig,
                largePalette = uiState.options.largePalette,
                onToggleColor = onTogglePaletteColor,
                onSetUseAllShades = onSetUseAllShades,
                onSetAlternateLeftRight = onSetAlternateLeftRight,
                onDismiss = onDismissColorModal
            )
        }
    }
}

@Composable
private fun MicLiveStatusPill(
    isMicActive: Boolean,
    measuredFps: Int,
    audioFrame: AudioAnalysisFrame,
    onToggleMic: () -> Unit,
    modifier: Modifier = Modifier
) {
    val toggleCd = if (isMicActive) {
        stringResource(R.string.cd_mic_visualizer_live_badge)
    } else {
        stringResource(R.string.cd_mic_visualizer_enable_mic)
    }

    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .liquidGlass(
                shape = RoundedCornerShape(24.dp),
                activeTint = if (isMicActive) NeonCyan else NeonMagenta
            )
            .clickable(onClick = onToggleMic)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag("mic_visualizer_status_pill")
            .semantics { contentDescription = toggleCd },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(if (isMicActive) NeonLime else NeonMagenta)
        )

        Icon(
            imageVector = if (isMicActive) Icons.Rounded.Mic else Icons.Rounded.MicOff,
            contentDescription = null,
            tint = if (isMicActive) NeonCyan else Color.White,
            modifier = Modifier.size(18.dp)
        )

        if (isMicActive) {
            val bpmLabel = if (audioFrame.detectedBpm >= 45f) {
                " · ${audioFrame.detectedBpm.roundToInt()} BPM"
            } else {
                ""
            }
            Text(
                text = stringResource(R.string.mic_visualizer_live_fps, measuredFps) + bpmLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Live 3-band Bass / Mid / High mini reactivity meter
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.height(18.dp)
            ) {
                MiniBandBar(level = audioFrame.bass, color = NeonMagenta)
                MiniBandBar(level = audioFrame.mid, color = NeonCyan)
                MiniBandBar(level = audioFrame.high, color = NeonAmber)
            }
        } else {
            Text(
                text = stringResource(R.string.mic_visualizer_enable_cta),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MiniBandBar(
    level: Float,
    color: Color
) {
    val clamped = level.coerceIn(0.16f, 1f)
    Box(
        modifier = Modifier
            .width(4.dp)
            .fillMaxHeight(clamped)
            .clip(RoundedCornerShape(2.dp))
            .background(color)
    )
}

@Composable
private fun DynamicShapePresetStrip(
    activePreset: DynamicShapePreset,
    onSelectPreset: (DynamicShapePreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DynamicShapePreset.entries.forEach { preset ->
            val selected = preset == activePreset
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .liquidGlass(
                        shape = RoundedCornerShape(24.dp),
                        activeTint = if (selected) NeonCyan else null
                    )
                    .border(
                        width = if (selected) 1.5.dp else 0.dp,
                        color = if (selected) NeonCyan.copy(alpha = 0.85f) else Color.Transparent,
                        shape = RoundedCornerShape(24.dp)
                    )
                    .clickable { onSelectPreset(preset) }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("dynamic_shape_chip_${preset.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (selected) Icons.Rounded.AutoAwesome else Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = if (selected) NeonCyan else Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = preset.shortLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) Color.White else Color.White.copy(alpha = 0.84f),
                    maxLines = 1
                )
            }
        }
    }
}
