package com.example

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppScreen
import com.example.engine.NearbyP2pSyncEngine
import com.example.ui.components.PresetPatternMenuSheet
import com.example.ui.components.SosEmergencyOverlay
import com.example.ui.components.VisualizerShapeSheet
import com.example.ui.screens.CustomPatternLiveScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MicVisualizerScreen
import com.example.ui.screens.OptionsScreen
import com.example.ui.screens.PatternEditorScreen
import com.example.ui.screens.ShakeScreen
import com.example.ui.screens.SirenScreen
import com.example.ui.screens.SoundboardQuickSheet
import com.example.ui.screens.SoundboardScreen
import com.example.ui.screens.SyncLiveScreen
import com.example.ui.screens.SyncSetupScreen
import com.example.ui.screens.VisualizerScreen
import com.example.ui.theme.DiscoLightsTheme
import com.example.ui.viewmodel.DiscoViewModel
import com.example.ui.viewmodel.MicPermissionTarget
import com.example.ui.viewmodel.PendingNearbyAction

class MainActivity : ComponentActivity() {

    private val viewModel: DiscoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            window.attributes.layoutInDisplayCutoutMode =
                android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        setContent {
            DiscoLightsTheme {
                DiscoLightsApp(
                    activity = this,
                    viewModel = viewModel
                )
            }
        }
    }
}

@Composable
private fun DiscoLightsApp(
    activity: ComponentActivity,
    viewModel: DiscoViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val audioFrame by viewModel.audioFrame.collectAsStateWithLifecycle()
    val isPlayingMusic by viewModel.isPlayingMusic.collectAsStateWithLifecycle()
    val isMicActive by viewModel.isMicActive.collectAsStateWithLifecycle()
    val currentTrackTitle by viewModel.currentTrackTitle.collectAsStateWithLifecycle()
    val shakeState by viewModel.shakeState.collectAsStateWithLifecycle()
    val megaphoneState by viewModel.megaphoneState.collectAsStateWithLifecycle()
    val isPoliceAudioPlaying by viewModel.isPoliceAudioPlaying.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val sosState by viewModel.sosState.collectAsStateWithLifecycle()
    val flashlightStrobeState by viewModel.flashlightStrobeState.collectAsStateWithLifecycle()
    val soundboardState by viewModel.soundboardState.collectAsStateWithLifecycle()

    var pendingMicTarget by remember { mutableStateOf(MicPermissionTarget.BEAT_SYNC) }
    var pendingNearbyAction by remember { mutableStateOf(PendingNearbyAction.HOST) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onMicPermissionResult(granted, target = pendingMicTarget)
        pendingMicTarget = MicPermissionTarget.BEAT_SYNC
    }

    val nearbyPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.values.all { it }
        viewModel.onNearbyPermissionsResult(allGranted, pendingNearbyAction)
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        viewModel.onLocalAudioPicked(uri)
    }

    // Lifecycle cleanup so mic, camera torch, and sensors release properly
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> viewModel.onAppPaused()
                Lifecycle.Event.ON_RESUME -> viewModel.onAppResumed()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Automatic Mode-Specific Full Brightness, Wake Lock, Fullscreen & Orientation
    LaunchedEffect(
        uiState.isInActiveLightMode,
        sosState.isActive,
        uiState.options.lowBrightness,
        uiState.options.keepScreenAwake,
        uiState.options.hideNavButtons,
        uiState.options.rotateScreen
    ) {
        viewModel.hardwareController.applyWindowConfig(
            activity = activity,
            isActiveLightMode = uiState.isInActiveLightMode || sosState.isActive,
            lowBrightness = if (sosState.isActive) false else uiState.options.lowBrightness,
            keepScreenAwake = uiState.options.keepScreenAwake || sosState.isActive,
            hideNavButtons = uiState.options.hideNavButtons,
            rotateScreen = uiState.options.rotateScreen
        )
    }

    val requestMicForBeatSync: () -> Unit = {
        pendingMicTarget = MicPermissionTarget.BEAT_SYNC
        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    val requestMicForMegaphone: () -> Unit = {
        pendingMicTarget = MicPermissionTarget.MEGAPHONE
        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    val requestMicForVoice: () -> Unit = {
        pendingMicTarget = MicPermissionTarget.VOICE_COMMAND
        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    val toggleVoiceCommand: () -> Unit = {
        viewModel.toggleVoiceCommand(requestMicForVoice)
    }

    val launchLocalAudioPicker: () -> Unit = {
        audioPickerLauncher.launch(arrayOf("audio/*"))
    }

    val requestNearbyPermissions: (PendingNearbyAction) -> Unit = { action ->
        pendingNearbyAction = action
        nearbyPermissionLauncher.launch(NearbyP2pSyncEngine.requiredPermissions())
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (val screen = uiState.currentScreen) {
            AppScreen.Home -> {
                HomeScreen(
                    micMasterEnabled = uiState.options.enableMicButtonInAllModes,
                    activePreset = uiState.activePreset,
                    voiceState = voiceState,
                    toastMessage = uiState.toastMessage,
                    onSelectMode = viewModel::openMode,
                    onSelectPreset = { preset -> viewModel.selectPresetPattern(preset, keepMenuOpen = false) },
                    onOpenPresetMenu = viewModel::openPresetMenu,
                    onToggleVoiceCommand = toggleVoiceCommand,
                    onActivateSos = viewModel::activateSosEmergency
                )
            }

        AppScreen.MicVisualizer -> {
            MicVisualizerScreen(
                uiState = uiState,
                audioFrame = audioFrame,
                isPlayingMusic = isPlayingMusic,
                isMicActive = isMicActive,
                voiceState = voiceState,
                currentTrackTitle = currentTrackTitle,
                flashlightStrobeState = flashlightStrobeState,
                isSoundboardActive = soundboardState.activeEffects.isNotEmpty(),
                onAutoStartMicIfPermitted = viewModel::autoStartMicIfPermitted,
                onBack = viewModel::returnHome,
                onSwipeNextMode = { viewModel.swipeActiveMode(+1) },
                onSwipePreviousMode = { viewModel.swipeActiveMode(-1) },
                onOpenOptions = viewModel::openOptionsFromActiveMode,
                onToggleMic = { viewModel.toggleMicInMode(requestMicForBeatSync) },
                onUpdateMicInputSensitivity = { value ->
                    viewModel.updateMicInputSensitivity(value, resetControlsTimer = true)
                },
                onToggleVoiceCommand = toggleVoiceCommand,
                onToggleVibration = viewModel::toggleVibration,
                onCycleHapticPattern = viewModel::cycleHapticPattern,
                onToggleTorch = viewModel::toggleTorch,
                onAdjustSensitivity = viewModel::adjustSensitivity,
                onPrevTrack = viewModel::previousMusicTrack,
                onPlayPause = viewModel::togglePlayPauseMusic,
                onNextTrack = viewModel::nextMusicTrack,
                onPickLocalAudio = launchLocalAudioPicker,
                onToggleLock = viewModel::toggleScreenLock,
                onCenterTapped = viewModel::onVisualizerCenterTapped,
                onDismissColorModal = viewModel::dismissColorModal,
                onTogglePaletteColor = viewModel::togglePaletteColor,
                onSetUseAllShades = viewModel::setUseAllShades,
                onSetAlternateLeftRight = viewModel::setAlternateLeftRight,
                onActivateSos = viewModel::activateSosEmergency,
                onOpenSoundboard = viewModel::openSoundboardSheet,
                onSyncFlashlightFrequency = viewModel::syncVisualizerFlashlightFrequency
            )
        }

        is AppScreen.Visualizer -> {
            VisualizerScreen(
                mode = screen.mode,
                uiState = uiState,
                audioFrame = audioFrame,
                isPlayingMusic = isPlayingMusic,
                isMicActive = isMicActive,
                voiceState = voiceState,
                currentTrackTitle = currentTrackTitle,
                onBack = viewModel::returnHome,
                onSwipeNextMode = { viewModel.swipeActiveMode(+1) },
                onSwipePreviousMode = { viewModel.swipeActiveMode(-1) },
                onOpenOptions = viewModel::openOptionsFromActiveMode,
                onCycleSpecialFx = viewModel::cycleSpecialFxSubMode,
                onToggleMic = { viewModel.toggleMicInMode(requestMicForBeatSync) },
                onUpdateMicInputSensitivity = { value ->
                    viewModel.updateMicInputSensitivity(value, resetControlsTimer = true)
                },
                onToggleVoiceCommand = toggleVoiceCommand,
                onToggleVibration = viewModel::toggleVibration,
                onCycleHapticPattern = viewModel::cycleHapticPattern,
                onToggleTorch = viewModel::toggleTorch,
                onAdjustSensitivity = viewModel::adjustSensitivity,
                onPrevTrack = viewModel::previousMusicTrack,
                onPlayPause = viewModel::togglePlayPauseMusic,
                onNextTrack = viewModel::nextMusicTrack,
                onPickLocalAudio = launchLocalAudioPicker,
                onToggleLock = viewModel::toggleScreenLock,
                onCenterTapped = viewModel::onVisualizerCenterTapped,
                onDismissColorModal = viewModel::dismissColorModal,
                onTogglePaletteColor = viewModel::togglePaletteColor,
                onSetUseAllShades = viewModel::setUseAllShades,
                onSetAlternateLeftRight = viewModel::setAlternateLeftRight,
                onToggleStrobeMultiColor = viewModel::toggleStrobeMultiColor,
                onSetStrobeMultiColor = viewModel::setStrobeMultiColor,
                onToggleStrobeAutoBpmSync = { viewModel.toggleStrobeAutoBpmSync(requestMicForBeatSync) },
                onCycleStrobeBpmSubdivision = viewModel::cycleStrobeBpmSubdivision,
                onCycleDjLightScene = viewModel::cycleDjLightScene,
                onCyclePartyLightScene = viewModel::cyclePartyLightScene,
                onSelectPreset = { preset -> viewModel.selectPresetPattern(preset, keepMenuOpen = false) },
                onPreviousPreset = { viewModel.cyclePresetPattern(-1) },
                onNextPreset = { viewModel.cyclePresetPattern(+1) },
                onOpenPresetMenu = viewModel::openPresetMenu,
                onOpenShapeMenu = viewModel::openShapeMenu,
                onPreviousShape = { viewModel.cycleVisualizerShape(-1) },
                onNextShape = { viewModel.cycleVisualizerShape(+1) },
                onActivateSos = viewModel::activateSosEmergency,
                onVisualizerRhythmPulse = viewModel::onVisualizerRhythmPulse,
                flashlightStrobeState = flashlightStrobeState,
                onSyncFlashlightFrequency = viewModel::syncVisualizerFlashlightFrequency,
                isSoundboardActive = soundboardState.activeEffects.isNotEmpty(),
                onOpenSoundboard = viewModel::openSoundboardSheet
            )
        }

        AppScreen.Shake -> {
            ShakeScreen(
                uiState = uiState,
                shakeState = shakeState,
                isPlayingMusic = isPlayingMusic,
                isMicActive = isMicActive,
                micInputLevel = audioFrame.micInputLevel,
                voiceState = voiceState,
                currentTrackTitle = currentTrackTitle,
                onBack = viewModel::returnHome,
                onSwipeNextMode = { viewModel.swipeActiveMode(+1) },
                onSwipePreviousMode = { viewModel.swipeActiveMode(-1) },
                onOpenOptions = viewModel::openOptionsFromActiveMode,
                onSimulateShake = viewModel::simulateShake,
                onCalibrate = viewModel::calibrateShakeSensor,
                onToggleMic = { viewModel.toggleMicInMode(requestMicForBeatSync) },
                onUpdateMicInputSensitivity = { value ->
                    viewModel.updateMicInputSensitivity(value, resetControlsTimer = true)
                },
                onToggleVoiceCommand = toggleVoiceCommand,
                onToggleVibration = viewModel::toggleVibration,
                onCycleHapticPattern = viewModel::cycleHapticPattern,
                onToggleTorch = viewModel::toggleTorch,
                onAdjustSensitivity = viewModel::adjustSensitivity,
                onPrevTrack = viewModel::previousMusicTrack,
                onPlayPause = viewModel::togglePlayPauseMusic,
                onNextTrack = viewModel::nextMusicTrack,
                onPickLocalAudio = launchLocalAudioPicker,
                onToggleLock = viewModel::toggleScreenLock,
                onCenterTapped = viewModel::onVisualizerCenterTapped,
                onDismissColorModal = viewModel::dismissColorModal,
                onTogglePaletteColor = viewModel::togglePaletteColor,
                onSetUseAllShades = viewModel::setUseAllShades,
                onSetAlternateLeftRight = viewModel::setAlternateLeftRight,
                onActivateSos = viewModel::activateSosEmergency
            )
        }

        AppScreen.Siren -> {
            SirenScreen(
                uiState = uiState,
                megaphoneState = megaphoneState,
                isPoliceAudioPlaying = isPoliceAudioPlaying,
                isMicActive = isMicActive,
                voiceState = voiceState,
                onBack = viewModel::returnHome,
                onSwipeNextMode = { viewModel.swipeActiveMode(+1) },
                onSwipePreviousMode = { viewModel.swipeActiveMode(-1) },
                onSelectSubMode = viewModel::selectSirenSubMode,
                onTogglePoliceAudio = viewModel::togglePoliceSirenAudio,
                onToggleMegaphone = { viewModel.toggleMegaphone(requestMicForMegaphone) },
                onSetNoiseSuppression = viewModel::setMegaphoneNoiseSuppression,
                onSetAggressiveness = viewModel::setMegaphoneAggressiveness,
                onToggleTorch = viewModel::toggleTorch,
                onToggleMic = { viewModel.toggleMicInMode(requestMicForBeatSync) },
                onToggleVoiceCommand = toggleVoiceCommand,
                onSirenFlashTick = viewModel::triggerSirenHardwarePulse,
                onActivateSos = viewModel::activateSosEmergency
            )
        }

        AppScreen.SyncSetup -> {
            SyncSetupScreen(
                syncState = syncState,
                onBack = viewModel::returnHome,
                onSelectPattern = viewModel::selectSyncPattern,
                onSetPlayMusic = viewModel::setSyncPlayMusic,
                onSelectTab = viewModel::selectSyncTab,
                onRoomNameChange = viewModel::setSyncRoomName,
                onRoomCodeChange = viewModel::setSyncRoomCode,
                onRandomizeRoomCode = viewModel::randomizeSyncRoomCode,
                onSetLedSyncEnabled = viewModel::setSyncLedEnabled,
                onSelectLedMode = viewModel::selectSyncLedMode,
                onStartNearbyHost = {
                    viewModel.startNearbyHost { requestNearbyPermissions(PendingNearbyAction.HOST) }
                },
                onStartNearbyDiscover = {
                    viewModel.startNearbyDiscover { requestNearbyPermissions(PendingNearbyAction.DISCOVER) }
                },
                onConnectNearbyPeer = viewModel::connectToNearbyPeer,
                onStopNearbyP2p = viewModel::stopNearbyP2p,
                onStartSync = {
                    viewModel.startSyncShow { requestNearbyPermissions(PendingNearbyAction.START_SHOW) }
                }
            )
        }

        AppScreen.SyncLive -> {
            SyncLiveScreen(
                uiState = uiState,
                syncState = syncState,
                audioFrame = audioFrame,
                isPlayingMusic = isPlayingMusic,
                isMicActive = isMicActive,
                voiceState = voiceState,
                currentTrackTitle = currentTrackTitle,
                onStopToSetup = viewModel::stopSyncShowBackToSetup,
                onOpenOptions = viewModel::openOptionsFromActiveMode,
                onToggleMic = { viewModel.toggleMicInMode(requestMicForBeatSync) },
                onUpdateMicInputSensitivity = { value ->
                    viewModel.updateMicInputSensitivity(value, resetControlsTimer = true)
                },
                onToggleVoiceCommand = toggleVoiceCommand,
                onToggleVibration = viewModel::toggleVibration,
                onCycleHapticPattern = viewModel::cycleHapticPattern,
                onToggleTorch = viewModel::toggleTorch,
                onAdjustSensitivity = viewModel::adjustSensitivity,
                onPrevTrack = viewModel::previousMusicTrack,
                onPlayPause = viewModel::togglePlayPauseMusic,
                onNextTrack = viewModel::nextMusicTrack,
                onPickLocalAudio = launchLocalAudioPicker,
                onToggleLock = viewModel::toggleScreenLock,
                onNudgePhase = viewModel::nudgeSyncPhase,
                onCycleSyncPattern = viewModel::cycleSyncPatternLive,
                onCycleSyncLedMode = viewModel::cycleSyncLedModeLive,
                onTriggerFlashAll = viewModel::triggerPartyRoomFlashAll,
                onSyncStepHardwarePulse = viewModel::onSyncStepHardwarePulse,
                onSyncDropBurstHit = viewModel::onSyncDropBurstHit,
                onActivateSos = viewModel::activateSosEmergency
            )
        }

        AppScreen.PatternEditor -> {
            PatternEditorScreen(
                activity = activity,
                paletteTheme = uiState.options.colorPaletteTheme,
                largePalette = uiState.options.largePalette,
                onBack = viewModel::returnHome,
                onPlayPatternFullscreen = viewModel::openCustomPatternLive,
                onPadTouchHaptic = viewModel::triggerPadTouchHaptic
            )
        }

        is AppScreen.CustomPatternLive -> {
            CustomPatternLiveScreen(
                pattern = screen.pattern,
                lowBrightness = uiState.options.lowBrightness,
                torchEnabled = uiState.torchEnabled,
                vibrationEnabled = uiState.vibrationEnabled || uiState.options.vibrationEverywhere,
                onBack = viewModel::returnToPatternEditor,
                onToggleTorch = viewModel::toggleTorch,
                onToggleVibration = viewModel::toggleVibration,
                onPulseTriggered = viewModel::triggerCustomPatternHardwarePulse,
                onActivateSos = viewModel::activateSosEmergency
            )
        }

        AppScreen.Soundboard -> {
            SoundboardScreen(
                soundboardState = soundboardState,
                toastMessage = uiState.toastMessage,
                onBack = viewModel::returnHome,
                onTriggerEffect = { effect ->
                    viewModel.triggerSoundboardEffect(effect, forceLoopToggle = false)
                },
                onToggleLoopEffect = { effect ->
                    viewModel.triggerSoundboardEffect(effect, forceLoopToggle = true)
                },
                onStopAll = viewModel::stopAllSoundboardEffects,
                onSetMasterVolume = viewModel::setSoundboardVolume,
                onToggleLoopMode = viewModel::toggleSoundboardLoopMode,
                onToggleFlashSync = viewModel::toggleSoundboardFlashSync,
                onActivateSos = viewModel::activateSosEmergency
            )
        }

        AppScreen.Options -> {
            OptionsScreen(
                options = uiState.options,
                currentTrackTitle = currentTrackTitle,
                onBack = viewModel::navigateBackFromOptions,
                onSelectAudioInput = viewModel::updateAudioInputMode,
                onToggleMasterMic = viewModel::updateMasterMicButton,
                onUpdateMicInputSensitivity = { value ->
                    viewModel.updateMicInputSensitivity(value, resetControlsTimer = false)
                },
                onSelectMicEnvironmentPreset = viewModel::selectMicEnvironmentPreset,
                onUpdateBeatSensitivity = viewModel::updateBeatDetectionSensitivity,
                onUpdateBassTrebleBalance = viewModel::updateBassTrebleBalance,
                onToggleStrobeAutoBpmSync = viewModel::setStrobeAutoBpmSync,
                onSelectStrobeBpmSubdivision = viewModel::selectStrobeBpmSubdivision,
                onSelectVisualizerShape = { shape -> viewModel.selectVisualizerShape(shape, closeMenu = true) },
                onSelectColorPaletteTheme = viewModel::selectColorPaletteTheme,
                onToggleRhythmHaptics = { enabled -> viewModel.setRhythmHapticsEnabled(enabled) },
                onSelectHapticSyncMode = viewModel::selectHapticSyncMode,
                onSelectHapticPattern = viewModel::selectHapticPattern,
                onUpdateHapticStrength = viewModel::updateHapticStrength,
                onUpdateOption = viewModel::updateOption,
                onPickLocalAudio = launchLocalAudioPicker
            )
        }
        }

        // Translucent AMOLED Preset Light Pattern Selection Menu
        AnimatedVisibility(
            visible = uiState.showPresetMenu && !sosState.isActive,
            enter = fadeIn(animationSpec = tween(220)),
            exit = fadeOut(animationSpec = tween(220))
        ) {
            PresetPatternMenuSheet(
                activePreset = uiState.activePreset,
                onSelectPreset = { preset ->
                    viewModel.selectPresetPattern(preset, keepMenuOpen = false)
                },
                onDismiss = viewModel::dismissPresetMenu
            )
        }

        // Translucent AMOLED Visualizer Shape Selection Sheet
        if (uiState.showShapeMenu && !sosState.isActive) {
            VisualizerShapeSheet(
                activeShape = uiState.options.visualizerShape,
                onSelectShape = { shape ->
                    viewModel.selectVisualizerShape(shape, closeMenu = true)
                },
                onDismiss = viewModel::dismissShapeMenu
            )
        }

        // Translucent AMOLED Quick DJ Soundboard Sheet over live visualizers
        AnimatedVisibility(
            visible = uiState.showSoundboardSheet && !sosState.isActive,
            enter = fadeIn(animationSpec = tween(200)),
            exit = fadeOut(animationSpec = tween(200))
        ) {
            SoundboardQuickSheet(
                soundboardState = soundboardState,
                onTriggerEffect = { effect ->
                    viewModel.triggerSoundboardEffect(effect, forceLoopToggle = false)
                },
                onToggleLoopEffect = { effect ->
                    viewModel.triggerSoundboardEffect(effect, forceLoopToggle = true)
                },
                onStopAll = viewModel::stopAllSoundboardEffects,
                onOpenFullSoundboard = {
                    viewModel.dismissSoundboardSheet()
                    viewModel.openMode(com.example.data.DiscoMode.SOUNDBOARD)
                },
                onDismiss = viewModel::dismissSoundboardSheet
            )
        }

        // Full-screen Emergency SOS LED Strobe Override sitting above every visualizer
        if (sosState.isActive) {
            SosEmergencyOverlay(
                sosState = sosState,
                onStopSos = viewModel::stopSosEmergency,
                onToggleScreenBeacon = viewModel::toggleSosScreenBeacon
            )
        }
    }
}
