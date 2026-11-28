package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActiveAudioSource
import com.example.engine.ShakeState
import com.example.engine.VoiceRecognitionState
import com.example.ui.components.FloatingToastPill
import com.example.ui.components.RandomColorsModal
import com.example.ui.components.UniversalBottomControlBar
import com.example.ui.components.VisualizerTopOverlay
import com.example.ui.components.VoiceListeningBanner
import com.example.ui.components.horizontalModeSwipe
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonRed
import com.example.ui.theme.NeonYellow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DiscoUiState

@Composable
fun ShakeScreen(
    uiState: DiscoUiState,
    shakeState: ShakeState,
    isPlayingMusic: Boolean,
    isMicActive: Boolean,
    micInputLevel: Float = 0f,
    voiceState: VoiceRecognitionState,
    currentTrackTitle: String,
    onBack: () -> Unit,
    onSwipeNextMode: () -> Unit,
    onSwipePreviousMode: () -> Unit,
    onOpenOptions: () -> Unit,
    onSimulateShake: () -> Unit,
    onCalibrate: () -> Unit,
    onToggleMic: () -> Unit,
    onUpdateMicInputSensitivity: (Int) -> Unit = {},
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
    onActivateSos: () -> Unit = {}
) {
    BackHandler {
        if (uiState.showColorModal) onDismissColorModal()
        else if (!uiState.isScreenLocked) onBack()
    }

    val activeColors = remember(uiState.paletteConfig, uiState.options.largePalette) {
        uiState.paletteConfig.resolveActiveColors(uiState.options.largePalette)
    }

    var flashEnergy by remember { mutableFloatStateOf(0f) }
    var ringExpansion by remember { mutableFloatStateOf(1f) }
    var colorIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(uiState.shakeFlashTriggerId) {
        if (uiState.shakeFlashTriggerId > 0L) {
            flashEnergy = 1f
            ringExpansion = 0f
            colorIndex = (colorIndex + 1) % activeColors.size.coerceAtLeast(1)
        }
    }

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0.016f
                else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNanos = nanos
                if (flashEnergy > 0f) {
                    flashEnergy = (flashEnergy - dt * 2.4f).coerceAtLeast(0f)
                }
                if (ringExpansion < 1f) {
                    ringExpansion = (ringExpansion + dt * 2.6f).coerceAtMost(1f)
                }
            }
        }
    }

    val burstColor = activeColors[colorIndex % activeColors.size.coerceAtLeast(1)]
    val isFlashing by remember { derivedStateOf { flashEnergy > 0.2f } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(uiState.isScreenLocked) {
                detectTapGestures(onTap = { onCenterTapped() })
            }
            .horizontalModeSwipe(
                enabled = !uiState.isScreenLocked && !uiState.showColorModal,
                onSwipeNext = onSwipeNextMode,
                onSwipePrevious = onSwipePreviousMode
            )
            .testTag("shake_screen")
    ) {
        // Full-brightness reactive shake flash Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            if (flashEnergy > 0.01f) {
                val bg = lerp(burstColor, Color.White, (flashEnergy * 0.55f).coerceIn(0f, 0.7f))
                drawRect(color = bg.copy(alpha = flashEnergy))
            }
            if (ringExpansion < 0.99f) {
                val maxR = size.maxDimension * 0.75f
                val r = maxR * ringExpansion
                val alpha = (1f - ringExpansion)
                drawCircle(
                    color = Color.White.copy(alpha = alpha * 0.9f),
                    radius = r,
                    center = center,
                    style = Stroke(width = 24f * alpha + 4f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(burstColor.copy(alpha = alpha * 0.65f), Color.Transparent),
                        center = center,
                        radius = r.coerceAtLeast(2f)
                    ),
                    radius = r,
                    center = center
                )
            }
        }

        if (uiState.options.lowBrightness) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.58f))
            )
        }

        VisualizerTopOverlay(
            modeLabel = "SHAKE MODE",
            sourceBadge = ActiveAudioSource.AUTO,
            showControls = uiState.areControlsVisible,
            showLockButton = uiState.options.screenLockButton,
            isLocked = uiState.isScreenLocked,
            onBack = onBack,
            onToggleLock = onToggleLock,
            isVoiceListening = voiceState.isListening,
            onToggleVoiceCommand = onToggleVoiceCommand,
            onActivateSos = onActivateSos,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        VoiceListeningBanner(
            voiceState = voiceState,
            onStop = onToggleVoiceCommand,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(top = 68.dp, start = 16.dp, end = 16.dp)
        )

        // Center interactive SHAKE HUD card (constrained & scrollable so it never overlaps top/bottom bars)
        if (!uiState.isScreenLocked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(
                        top = 68.dp,
                        bottom = if (uiState.areControlsVisible) 144.dp else 20.dp,
                        start = 20.dp,
                        end = 20.dp
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(AmoledBlack.copy(alpha = 0.72f))
                        .border(
                            1.2.dp,
                            if (isFlashing) Color.White else NeonRed.copy(alpha = 0.6f),
                            RoundedCornerShape(28.dp)
                        )
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Vibration,
                        contentDescription = null,
                        tint = if (isFlashing) Color.White else NeonRed,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.shake_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.shake_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Real-time G-Force Accelerometer Meter
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (shakeState.sensorAvailable) "ACCELEROMETER ACTIVE" else "SIMULATION READY",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "SHAKES: ${shakeState.shakeCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonYellow,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (shakeState.currentGForce / 3f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = NeonRed,
                        trackColor = Color.White.copy(alpha = 0.14f)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Primary fallback trigger: Tap to Simulate Shake
                    Button(
                        onClick = onSimulateShake,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("simulate_shake_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonRed,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.shake_simulate),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = onCalibrate,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("calibrate_shake_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sensors,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.shake_calibrate),
                            style = MaterialTheme.typography.labelLarge,
                            color = NeonCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        FloatingToastPill(
            message = uiState.toastMessage,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(top = 68.dp, start = 16.dp, end = 16.dp)
        )

        UniversalBottomControlBar(
            isVisible = uiState.areControlsVisible && !uiState.isScreenLocked,
            isSpecialFxMode = false,
            showMicButton = uiState.options.enableMicButtonInAllModes,
            isMicActive = isMicActive,
            micInputSensitivity = uiState.options.micInputSensitivity,
            micInputLevel = micInputLevel,
            isVibrationOn = uiState.vibrationEnabled || uiState.options.vibrationEverywhere,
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
            onDecreaseSensitivity = { onAdjustSensitivity(-5) },
            onIncreaseSensitivity = { onAdjustSensitivity(+5) },
            onPrevTrack = onPrevTrack,
            onPlayPause = onPlayPause,
            onNextTrack = onNextTrack,
            onPickLocalAudio = onPickLocalAudio,
            modifier = Modifier.align(Alignment.BottomCenter)
        )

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
