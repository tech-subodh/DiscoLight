package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActiveAudioSource
import com.example.data.AudioAnalysisFrame
import com.example.data.DiscoMode
import com.example.data.PresetLightPattern
import com.example.data.SpecialFxSubMode
import com.example.data.VisualizerShape
import com.example.ui.canvas.DjLightState
import com.example.ui.canvas.PartyLightState
import com.example.ui.canvas.SpecialFxState
import com.example.ui.canvas.StrobeFlashState
import com.example.ui.canvas.VisualizerShapeState
import com.example.ui.canvas.blendPresetPaletteColors
import com.example.ui.canvas.drawDiscoBallFx
import com.example.ui.canvas.drawDjLightMode
import com.example.ui.canvas.drawEclipsePulseMode
import com.example.ui.canvas.drawFireworksFx
import com.example.ui.canvas.drawFractalTunnelFx
import com.example.ui.canvas.drawGradSpiralMode
import com.example.ui.canvas.drawLasersFx
import com.example.ui.canvas.drawPartyLightMode
import com.example.ui.canvas.drawPresetLightPattern
import com.example.ui.canvas.drawRainbowGradientMode
import com.example.ui.canvas.drawRaveMode
import com.example.ui.canvas.drawSpectrumMode
import com.example.ui.canvas.drawStarfieldFx
import com.example.ui.canvas.drawStrobeMode
import com.example.ui.canvas.drawTilesMode
import com.example.ui.canvas.drawVisualizerShape
import com.example.engine.FlashlightStrobeState
import com.example.engine.VoiceRecognitionState
import com.example.ui.components.FloatingToastPill
import com.example.ui.components.PresetQuickSwitchOverlay
import com.example.ui.components.RandomColorsModal
import com.example.ui.components.UniversalBottomControlBar
import com.example.ui.components.VisualizerTopOverlay
import com.example.ui.components.VoiceListeningBanner
import com.example.ui.components.horizontalModeSwipe
import com.example.ui.components.liquidGlass
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonLime
import com.example.ui.theme.NeonMagenta
import com.example.ui.viewmodel.DiscoUiState
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun VisualizerScreen(
    mode: DiscoMode,
    uiState: DiscoUiState,
    audioFrame: AudioAnalysisFrame,
    isPlayingMusic: Boolean,
    isMicActive: Boolean,
    voiceState: VoiceRecognitionState,
    currentTrackTitle: String,
    onBack: () -> Unit,
    onSwipeNextMode: () -> Unit,
    onSwipePreviousMode: () -> Unit,
    onOpenOptions: () -> Unit,
    onCycleSpecialFx: () -> Unit,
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
    onToggleStrobeMultiColor: () -> Unit = {},
    onSetStrobeMultiColor: (Boolean) -> Unit = {},
    onToggleStrobeAutoBpmSync: () -> Unit = {},
    onCycleStrobeBpmSubdivision: () -> Unit = {},
    onCycleDjLightScene: () -> Unit = {},
    onCyclePartyLightScene: () -> Unit = {},
    onSelectPreset: (PresetLightPattern) -> Unit = {},
    onPreviousPreset: () -> Unit = {},
    onNextPreset: () -> Unit = {},
    onOpenPresetMenu: () -> Unit = {},
    onOpenShapeMenu: () -> Unit = {},
    onPreviousShape: () -> Unit = {},
    onNextShape: () -> Unit = {},
    onActivateSos: () -> Unit = {},
    onVisualizerRhythmPulse: (flashIndex: Long, intensity: Float, speedFactor: Float, isStrobeMode: Boolean) -> Unit = { _, _, _, _ -> },
    flashlightStrobeState: FlashlightStrobeState = FlashlightStrobeState(),
    onSyncFlashlightFrequency: (frequencyHz: Float, intensity: Float, sourceLabel: String) -> Unit = { _, _, _ -> },
    isSoundboardActive: Boolean = false,
    onOpenSoundboard: () -> Unit = {}
) {
    BackHandler {
        if (uiState.showColorModal) {
            onDismissColorModal()
        } else if (!uiState.isScreenLocked) {
            onBack()
        }
    }

    var timeSec by remember { mutableFloatStateOf(0f) }
    var canvasSize by remember { mutableFloatStateOf(1080f) }
    var viewportSize by remember { androidx.compose.runtime.mutableStateOf(IntSize(1080, 1920)) }
    val spectrumPeaks = remember { FloatArray(24) }
    val specialFxState = remember { SpecialFxState() }
    val strobeState = remember { StrobeFlashState() }
    val djLightState = remember { DjLightState() }
    val partyLightState = remember { PartyLightState() }
    val shapeState = remember { VisualizerShapeState() }

    // Smooth 520ms cross-fade state when switching between PresetLightPatterns
    var outgoingPreset by remember { androidx.compose.runtime.mutableStateOf<PresetLightPattern?>(null) }
    var displayedPreset by remember { androidx.compose.runtime.mutableStateOf(uiState.activePreset) }
    val presetCrossfade = remember { Animatable(1f) }

    LaunchedEffect(uiState.activePreset, mode) {
        if (mode != DiscoMode.PRESETS) {
            outgoingPreset = null
            displayedPreset = uiState.activePreset
            presetCrossfade.snapTo(1f)
            return@LaunchedEffect
        }
        if (uiState.activePreset != displayedPreset) {
            outgoingPreset = displayedPreset
            displayedPreset = uiState.activePreset
            presetCrossfade.snapTo(0f)
            presetCrossfade.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
            )
            outgoingPreset = null
        }
    }

    val activeColors = remember(uiState.paletteConfig, uiState.options.largePalette) {
        uiState.paletteConfig.resolveActiveColors(uiState.options.largePalette)
    }

    val speedFactor = (0.35f + (uiState.sensitivity / 100f) * 1.65f)

    val latestAudioFrame by androidx.compose.runtime.rememberUpdatedState(audioFrame)
    val latestSpeedFactor by androidx.compose.runtime.rememberUpdatedState(speedFactor)
    val latestActiveColors by androidx.compose.runtime.rememberUpdatedState(activeColors)
    val latestPaletteConfig by androidx.compose.runtime.rememberUpdatedState(uiState.paletteConfig)
    val latestStrobeMultiColor by androidx.compose.runtime.rememberUpdatedState(uiState.options.strobeMultiColor)
    val latestStrobeAutoBpmSync by androidx.compose.runtime.rememberUpdatedState(uiState.options.strobeAutoBpmSync)
    val latestStrobeBpmSubdivision by androidx.compose.runtime.rememberUpdatedState(uiState.options.strobeBpmSubdivision)
    val latestPartyLightScene by androidx.compose.runtime.rememberUpdatedState(uiState.partyLightScene)
    val latestVisualizerShape by androidx.compose.runtime.rememberUpdatedState(uiState.options.visualizerShape)
    val latestActivePreset by androidx.compose.runtime.rememberUpdatedState(displayedPreset)
    val latestOutgoingPreset by androidx.compose.runtime.rememberUpdatedState(outgoingPreset)
    val latestTorchEnabled by androidx.compose.runtime.rememberUpdatedState(uiState.torchEnabled)
    val latestOnVisualizerRhythmPulse by androidx.compose.runtime.rememberUpdatedState(onVisualizerRhythmPulse)
    val latestOnSyncFlashlightFrequency by androidx.compose.runtime.rememberUpdatedState(onSyncFlashlightFrequency)

    LaunchedEffect(uiState.torchEnabled, mode) {
        if (!uiState.torchEnabled) {
            latestOnSyncFlashlightFrequency(0f, 0f, "OFF")
        } else {
            val initHz = if (mode == DiscoMode.STROBE && strobeState.activeFlashHz > 0f) {
                strobeState.activeFlashHz
            } else {
                (1.5f + latestSpeedFactor * 2.8f).coerceIn(1.2f, 9.5f)
            }
            val initSource = if (mode == DiscoMode.STROBE && strobeState.isBpmSynced) {
                "BPM LOCK"
            } else {
                mode.title.uppercase()
            }
            latestOnSyncFlashlightFrequency(initHz, 0.9f, initSource)
        }
    }

    // True 60 FPS frame-locked animation loop
    LaunchedEffect(mode, uiState.specialFxSubMode) {
        var lastNanos = 0L
        var lastFlashlightSyncNanos = 0L
        var visualPulsePhase = 0f
        var visualPulseCount = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) 0.016f
                else ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNanos = frameNanos
                timeSec += dt

                val curFrame = latestAudioFrame
                val curSpeed = latestSpeedFactor
                val curColors = latestActiveColors
                val curPalette = latestPaletteConfig

                val liveFlashlightHz: Float
                val liveFlashlightIntensity: Float
                val liveFlashlightSource: String

                if (mode == DiscoMode.STROBE) {
                    val flashed = strobeState.update(
                        dt = dt,
                        frame = curFrame,
                        colors = curColors,
                        multiColor = latestStrobeMultiColor,
                        speedFactor = curSpeed,
                        autoBpmSync = latestStrobeAutoBpmSync,
                        bpmMultiplier = latestStrobeBpmSubdivision.multiplier
                    )
                    if (flashed) {
                        latestOnVisualizerRhythmPulse(
                            strobeState.flashCount,
                            maxOf(curFrame.beatIntensity, 0.78f),
                            curSpeed,
                            true
                        )
                    }
                    liveFlashlightHz = strobeState.activeFlashHz
                    liveFlashlightIntensity = maxOf(curFrame.beatIntensity, curFrame.energy, 0.72f)
                    liveFlashlightSource = if (strobeState.isBpmSynced) "BPM LOCK" else "STROBE"
                } else {
                    // Maintain visual-tempo pulse clock when user selects Strobe Rhythm sync in non-strobe modes
                    val visualHz = (1.5f + curSpeed * 2.8f).coerceIn(1.6f, 7.5f)
                    visualPulsePhase += dt * visualHz
                    if (visualPulsePhase >= 1f) {
                        visualPulsePhase -= visualPulsePhase.toInt().toFloat()
                        visualPulseCount++
                        latestOnVisualizerRhythmPulse(
                            visualPulseCount,
                            maxOf(curFrame.energy, 0.65f),
                            curSpeed,
                            false
                        )
                    }
                    if (curFrame.isBpmLocked && curFrame.detectedBpm >= 55f) {
                        liveFlashlightHz = ((curFrame.detectedBpm / 60f) * (0.55f + curSpeed * 0.45f))
                            .coerceIn(0.8f, 10.0f)
                        liveFlashlightSource = "BPM SYNC"
                    } else {
                        liveFlashlightHz = (visualHz + curFrame.energy * 1.4f).coerceIn(1.2f, 9.5f)
                        liveFlashlightSource = mode.title.uppercase()
                    }
                    liveFlashlightIntensity = (0.55f + curFrame.energy * 0.45f).coerceIn(0.55f, 1.0f)
                }

                // Feed real-time visualizer frequency into rear-camera FlashlightStrobeHelper (~12 Hz control loop)
                if (latestTorchEnabled && (frameNanos - lastFlashlightSyncNanos >= 80_000_000L)) {
                    lastFlashlightSyncNanos = frameNanos
                    latestOnSyncFlashlightFrequency(
                        liveFlashlightHz,
                        liveFlashlightIntensity,
                        liveFlashlightSource
                    )
                }

                if (mode == DiscoMode.DJ_LIGHT) {
                    djLightState.update(
                        dt = dt,
                        canvasMaxDim = canvasSize,
                        frame = curFrame,
                        colors = curColors,
                        speedFactor = curSpeed
                    )
                }

                if (mode == DiscoMode.PARTY_LIGHT) {
                    partyLightState.update(
                        dt = dt,
                        scene = latestPartyLightScene,
                        width = viewportSize.width.toFloat(),
                        height = viewportSize.height.toFloat(),
                        frame = curFrame,
                        colors = curColors,
                        speedFactor = curSpeed
                    )
                }

                if (mode == DiscoMode.SPECIAL_FX) {
                    when (uiState.specialFxSubMode) {
                        SpecialFxSubMode.STARFIELD ->
                            specialFxState.updateStarfield(dt, curSpeed, curFrame.bass)

                        SpecialFxSubMode.DISCO_BALL_COLOR ->
                            specialFxState.updateDiscoRings(
                                dt,
                                canvasSize,
                                curFrame,
                                curColors,
                                monochrome = false
                            )

                        SpecialFxSubMode.DISCO_BALL_MONO ->
                            specialFxState.updateDiscoRings(
                                dt,
                                canvasSize,
                                curFrame,
                                curColors,
                                monochrome = true
                            )

                        SpecialFxSubMode.FIREWORKS ->
                            specialFxState.updateFireworks(
                                dt,
                                viewportSize.width.toFloat(),
                                viewportSize.height.toFloat(),
                                curFrame,
                                curColors,
                                curPalette
                            )

                        else -> Unit
                    }
                }

                val curShape = latestVisualizerShape
                if (curShape != VisualizerShape.DEFAULT) {
                    val shapeColors = when {
                        mode == DiscoMode.PRESETS -> blendPresetPaletteColors(
                            fromPreset = latestOutgoingPreset,
                            toPreset = latestActivePreset,
                            progress = presetCrossfade.value
                        )
                        mode == DiscoMode.STROBE && !latestStrobeMultiColor -> listOf(strobeState.primaryColor)
                        else -> curColors
                    }
                    shapeState.update(
                        dt = dt,
                        shape = curShape,
                        width = viewportSize.width.toFloat(),
                        height = viewportSize.height.toFloat(),
                        frame = curFrame,
                        colors = shapeColors,
                        speedFactor = curSpeed,
                        flashBoost = if (mode == DiscoMode.STROBE) strobeState.flashEnergy else 0f
                    )
                }
            }
        }
    }

    val activeShape = uiState.options.visualizerShape
    val isCrossfadingPresets by remember(mode, activeShape) {
        derivedStateOf {
            mode == DiscoMode.PRESETS &&
                activeShape == VisualizerShape.DEFAULT &&
                outgoingPreset != null &&
                presetCrossfade.value < 0.999f
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { sz ->
                viewportSize = sz
                canvasSize = maxOf(sz.width, sz.height).toFloat()
            }
            .pointerInput(uiState.isScreenLocked, uiState.areControlsVisible) {
                detectTapGestures(onTap = { onCenterTapped() })
            }
            .horizontalModeSwipe(
                enabled = !uiState.isScreenLocked &&
                    !uiState.showColorModal &&
                    !uiState.showPresetMenu &&
                    !uiState.showShapeMenu,
                onSwipeNext = onSwipeNextMode,
                onSwipePrevious = onSwipePreviousMode
            )
            .testTag("visualizer_screen_${mode.id}")
    ) {
        // Outgoing Preset Canvas Layer (kept live underneath at full opacity so incoming layer blends with zero dark dip)
        val fromPreset = outgoingPreset
        if (isCrossfadingPresets && fromPreset != null) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("preset_crossfade_outgoing_canvas")
            ) {
                if (size.width <= 1f || size.height <= 1f) return@Canvas
                drawPresetLightPattern(
                    preset = fromPreset,
                    timeSec = timeSec,
                    frame = audioFrame,
                    speedFactor = speedFactor
                )
            }
        }

        // Primary 60 FPS Peak-Luminance Canvas (cross-fades smoothly from 0f -> 1f when switching presets)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (isCrossfadingPresets) presetCrossfade.value else 1f
                }
        ) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            // Read frame clock unconditionally so particle/starfield modes always invalidate at 60 FPS
            val currentTimeSec = timeSec
            if (activeShape != VisualizerShape.DEFAULT) {
                val shapeRenderColors = when {
                    mode == DiscoMode.PRESETS -> blendPresetPaletteColors(
                        fromPreset = outgoingPreset,
                        toPreset = displayedPreset,
                        progress = presetCrossfade.value
                    )
                    mode == DiscoMode.STROBE && !uiState.options.strobeMultiColor -> listOf(strobeState.primaryColor)
                    else -> activeColors
                }
                drawVisualizerShape(
                    shape = activeShape,
                    timeSec = currentTimeSec,
                    state = shapeState,
                    frame = audioFrame,
                    colors = shapeRenderColors,
                    paletteConfig = uiState.paletteConfig,
                    speedFactor = speedFactor,
                    flashBoost = if (mode == DiscoMode.STROBE) strobeState.flashEnergy else 0f
                )
            } else when (mode) {
                DiscoMode.STROBE -> drawStrobeMode(
                    timeSec = timeSec,
                    frame = audioFrame,
                    colors = activeColors,
                    paletteConfig = uiState.paletteConfig,
                    speedFactor = speedFactor,
                    strobeState = strobeState,
                    multiColor = uiState.options.strobeMultiColor
                )

                DiscoMode.PRESETS -> drawPresetLightPattern(
                    preset = displayedPreset,
                    timeSec = timeSec,
                    frame = audioFrame,
                    speedFactor = speedFactor
                )

                DiscoMode.DJ_LIGHT -> drawDjLightMode(
                    timeSec = timeSec,
                    scene = uiState.djLightScene,
                    state = djLightState,
                    frame = audioFrame,
                    colors = activeColors,
                    paletteConfig = uiState.paletteConfig,
                    speedFactor = speedFactor
                )

                DiscoMode.PARTY_LIGHT -> drawPartyLightMode(
                    timeSec = timeSec,
                    scene = uiState.partyLightScene,
                    state = partyLightState,
                    frame = audioFrame,
                    colors = activeColors,
                    paletteConfig = uiState.paletteConfig,
                    speedFactor = speedFactor
                )

                DiscoMode.RAINBOW -> drawRainbowGradientMode(
                    timeSec = timeSec,
                    frame = audioFrame,
                    colors = activeColors,
                    paletteConfig = uiState.paletteConfig,
                    speedFactor = speedFactor
                )

                DiscoMode.ECLIPSE -> drawEclipsePulseMode(
                    timeSec = timeSec,
                    frame = audioFrame,
                    colors = activeColors,
                    paletteConfig = uiState.paletteConfig,
                    speedFactor = speedFactor
                )

                DiscoMode.RAVE -> drawRaveMode(
                    timeSec = timeSec,
                    frame = audioFrame,
                    colors = activeColors,
                    paletteConfig = uiState.paletteConfig,
                    speedFactor = speedFactor
                )

                DiscoMode.SPECTRUM -> drawSpectrumMode(
                    timeSec = timeSec,
                    frame = audioFrame,
                    colors = activeColors,
                    paletteConfig = uiState.paletteConfig,
                    peaks = spectrumPeaks
                )

                DiscoMode.GRAD -> drawGradSpiralMode(
                    timeSec = timeSec,
                    frame = audioFrame,
                    colors = activeColors,
                    paletteConfig = uiState.paletteConfig,
                    speedFactor = speedFactor
                )

                DiscoMode.TILES -> drawTilesMode(
                    timeSec = timeSec,
                    frame = audioFrame,
                    colors = activeColors,
                    paletteConfig = uiState.paletteConfig,
                    speedFactor = speedFactor
                )

                DiscoMode.SPECIAL_FX -> when (uiState.specialFxSubMode) {
                    SpecialFxSubMode.STARFIELD -> drawStarfieldFx(
                        state = specialFxState,
                        frame = audioFrame,
                        colors = activeColors,
                        paletteConfig = uiState.paletteConfig
                    )

                    SpecialFxSubMode.FRACTAL_TUNNEL -> drawFractalTunnelFx(
                        timeSec = timeSec,
                        frame = audioFrame,
                        colors = activeColors,
                        paletteConfig = uiState.paletteConfig,
                        speedFactor = speedFactor
                    )

                    SpecialFxSubMode.DISCO_BALL_COLOR -> drawDiscoBallFx(
                        timeSec = timeSec,
                        state = specialFxState,
                        frame = audioFrame,
                        colors = activeColors,
                        monochrome = false,
                        speedFactor = speedFactor
                    )

                    SpecialFxSubMode.DISCO_BALL_MONO -> drawDiscoBallFx(
                        timeSec = timeSec,
                        state = specialFxState,
                        frame = audioFrame,
                        colors = activeColors,
                        monochrome = true,
                        speedFactor = speedFactor
                    )

                    SpecialFxSubMode.LASERS -> drawLasersFx(
                        timeSec = timeSec,
                        frame = audioFrame,
                        colors = activeColors,
                        paletteConfig = uiState.paletteConfig,
                        speedFactor = speedFactor
                    )

                    SpecialFxSubMode.FIREWORKS -> drawFireworksFx(
                        state = specialFxState,
                        frame = audioFrame
                    )
                }

                else -> drawStrobeMode(timeSec, audioFrame, activeColors, uiState.paletteConfig, speedFactor)
            }
        }

        // Opt-in dimming overlay ONLY when user explicitly turns ON "Low brightness" in Options
        if (uiState.options.lowBrightness) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.58f))
            )
        }

        val headerTitle = when (mode) {
            DiscoMode.PRESETS -> "PRESET · ${uiState.activePreset.displayName}"
            DiscoMode.SPECIAL_FX -> uiState.specialFxSubMode.displayName
            DiscoMode.DJ_LIGHT -> "DJ · ${uiState.djLightScene.displayName}"
            DiscoMode.PARTY_LIGHT -> "PARTY · ${uiState.partyLightScene.displayName}"
            else -> mode.title
        }

        VisualizerTopOverlay(
            modeLabel = headerTitle,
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
            onOpenSoundboard = onOpenSoundboard,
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

        // Floating Liquid-Glass Strobe Controls: Multi-Color + Live Mic Auto-BPM Sync
        if (mode == DiscoMode.STROBE) {
            val isMulti = uiState.options.strobeMultiColor
            val autoBpmSync = uiState.options.strobeAutoBpmSync
            val subdivision = uiState.options.strobeBpmSubdivision
            val micLocked = autoBpmSync &&
                isMicActive &&
                audioFrame.source == ActiveAudioSource.MICROPHONE &&
                audioFrame.isBpmLocked &&
                audioFrame.detectedBpm >= 55f
            val bpmText = when {
                !autoBpmSync -> "BPM SYNC OFF"
                !isMicActive -> "MIC BPM · TAP TO SYNC"
                micLocked -> {
                    val bpmInt = audioFrame.detectedBpm.roundToInt()
                    val hz = ((audioFrame.detectedBpm / 60f) * subdivision.multiplier).coerceIn(0.6f, 14.0f)
                    "$bpmInt BPM · ${String.format(Locale.US, "%.1f", hz)}Hz"
                }
                else -> "MIC BPM · LISTENING…"
            }
            val bpmTint = when {
                micLocked -> NeonCyan
                autoBpmSync && isMicActive -> NeonLime
                else -> null
            }
            val cdBpmSync = stringResource(R.string.cd_strobe_bpm_sync)
            val cdBpmMultiplier = stringResource(R.string.cd_strobe_bpm_multiplier)

            AnimatedVisibility(
                visible = uiState.areControlsVisible && !uiState.isScreenLocked && !voiceState.isListening,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(top = 66.dp, start = 12.dp, end = 12.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.widthIn(max = 520.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .liquidGlass(
                                shape = RoundedCornerShape(24.dp),
                                activeTint = if (isMulti) NeonMagenta else null
                            )
                            .clickable(onClick = onToggleStrobeMultiColor)
                            .padding(horizontal = 16.dp)
                            .testTag("strobe_multicolor_toggle")
                    ) {
                        if (isMulti) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(activeColors.firstOrNull() ?: Color.White)
                                    .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                            )
                        }
                        Text(
                            text = if (isMulti) stringResource(R.string.strobe_multicolor_pill)
                            else stringResource(R.string.strobe_singlecolor_pill),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .height(48.dp)
                                .liquidGlass(
                                    shape = RoundedCornerShape(24.dp),
                                    activeTint = bpmTint
                                )
                                .clickable(onClick = onToggleStrobeAutoBpmSync)
                                .padding(horizontal = 14.dp)
                                .semantics { contentDescription = "$cdBpmSync: $bpmText" }
                                .testTag("strobe_bpm_sync_pill")
                        ) {
                            Icon(
                                imageVector = when {
                                    micLocked -> Icons.Rounded.GraphicEq
                                    autoBpmSync -> Icons.Rounded.Mic
                                    else -> Icons.Rounded.MicOff
                                },
                                contentDescription = null,
                                tint = when {
                                    micLocked -> NeonCyan
                                    autoBpmSync && isMicActive -> NeonLime
                                    else -> Color.White.copy(alpha = 0.85f)
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            if (micLocked) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (audioFrame.isBeat) Color.White else NeonCyan
                                        )
                                )
                            }
                            Text(
                                text = bpmText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (autoBpmSync) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .height(48.dp)
                                    .liquidGlass(
                                        shape = RoundedCornerShape(24.dp),
                                        activeTint = if (micLocked) NeonCyan else null
                                    )
                                    .clickable(onClick = onCycleStrobeBpmSubdivision)
                                    .padding(horizontal = 16.dp)
                                    .semantics {
                                        contentDescription = "$cdBpmMultiplier: ${subdivision.displayName}"
                                    }
                                    .testTag("strobe_bpm_subdivision_button")
                            ) {
                                Text(
                                    text = subdivision.shortLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (micLocked) NeonCyan else Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating Liquid-Glass DJ Rig Scene Selector Pill
        if (mode == DiscoMode.DJ_LIGHT) {
            AnimatedVisibility(
                visible = uiState.areControlsVisible && !uiState.isScreenLocked && !voiceState.isListening,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(top = 66.dp, start = 12.dp, end = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .liquidGlass(
                            shape = RoundedCornerShape(24.dp),
                            activeTint = DiscoMode.DJ_LIGHT.accentColor
                        )
                        .clickable(onClick = onCycleDjLightScene)
                        .padding(horizontal = 16.dp)
                        .testTag("dj_light_scene_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Album,
                        contentDescription = stringResource(R.string.dj_light_scene_hint),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "SCENE: ${uiState.djLightScene.displayName.uppercase()} ›",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Floating Liquid-Glass Party Light Scene Selector Pill
        if (mode == DiscoMode.PARTY_LIGHT) {
            AnimatedVisibility(
                visible = uiState.areControlsVisible && !uiState.isScreenLocked && !voiceState.isListening,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(top = 66.dp, start = 12.dp, end = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .liquidGlass(
                            shape = RoundedCornerShape(24.dp),
                            activeTint = DiscoMode.PARTY_LIGHT.accentColor
                        )
                        .clickable(onClick = onCyclePartyLightScene)
                        .padding(horizontal = 16.dp)
                        .testTag("party_light_scene_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Celebration,
                        contentDescription = stringResource(R.string.party_light_scene_hint),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "PARTY: ${uiState.partyLightScene.displayName.uppercase()} ›",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Floating Liquid-Glass Preset Quick-Switch Bar & Menu Trigger
        if (mode == DiscoMode.PRESETS) {
            PresetQuickSwitchOverlay(
                activePreset = uiState.activePreset,
                visible = uiState.areControlsVisible && !uiState.isScreenLocked && !voiceState.isListening,
                onSelectPreset = onSelectPreset,
                onPreviousPreset = onPreviousPreset,
                onNextPreset = onNextPreset,
                onOpenMenu = onOpenPresetMenu,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }

        FloatingToastPill(
            message = uiState.toastMessage,
            modifier = Modifier
                .align(Alignment.Center)
                .displayCutoutPadding()
                .padding(bottom = 80.dp, start = 16.dp, end = 16.dp)
        )

        UniversalBottomControlBar(
            isVisible = uiState.areControlsVisible && !uiState.isScreenLocked,
            isSpecialFxMode = mode == DiscoMode.SPECIAL_FX,
            showMicButton = uiState.options.enableMicButtonInAllModes,
            isMicActive = isMicActive,
            micInputSensitivity = uiState.options.micInputSensitivity,
            micInputLevel = audioFrame.micInputLevel,
            isVibrationOn = uiState.vibrationEnabled || uiState.options.vibrationEverywhere,
            isTorchOn = uiState.torchEnabled,
            sensitivity = uiState.sensitivity,
            showPlayerControls = uiState.options.playerControlButtons,
            isPlayingMusic = isPlayingMusic,
            currentTrackTitle = currentTrackTitle,
            onLeftAction = {
                if (mode == DiscoMode.SPECIAL_FX) onCycleSpecialFx() else onOpenOptions()
            },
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
            activeShape = activeShape,
            onOpenShapeMenu = onOpenShapeMenu,
            onPreviousShape = onPreviousShape,
            onNextShape = onNextShape,
            flashlightStrobeState = flashlightStrobeState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        if (uiState.showColorModal) {
            RandomColorsModal(
                config = uiState.paletteConfig,
                largePalette = uiState.options.largePalette,
                showStrobeMultiColorToggle = mode == DiscoMode.STROBE,
                strobeMultiColor = uiState.options.strobeMultiColor,
                onSetStrobeMultiColor = onSetStrobeMultiColor,
                onToggleColor = onTogglePaletteColor,
                onSetUseAllShades = onSetUseAllShades,
                onSetAlternateLeftRight = onSetAlternateLeftRight,
                onDismiss = onDismissColorModal
            )
        }
    }
}
