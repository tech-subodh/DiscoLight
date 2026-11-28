package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppScreen
import com.example.data.AudioAnalysisFrame
import com.example.data.AudioInputMode
import com.example.data.ColorPaletteConfig
import com.example.data.ColorPaletteTheme
import com.example.data.CustomLightPattern
import com.example.data.DiscoMode
import com.example.data.DiscoOptions
import com.example.data.DjLightScene
import com.example.data.HapticPattern
import com.example.data.HapticSyncMode
import com.example.data.OptionsRepository
import com.example.data.PartyLightScene
import com.example.data.PresetLightPattern
import com.example.data.SirenSubMode
import com.example.data.SoundboardEffect
import com.example.data.SpecialFxSubMode
import com.example.data.StrobeBpmSubdivision
import com.example.data.SyncLedMode
import com.example.data.SyncMethodTab
import com.example.data.SyncPattern
import com.example.data.VisualizerShape
import com.example.engine.AudioSyncEngine
import com.example.engine.FlashlightStrobeState
import com.example.engine.HardwareController
import com.example.engine.MegaphoneState
import com.example.engine.NearbyRole
import com.example.engine.ShakeDetector
import com.example.engine.ShakeState
import com.example.engine.SirenAndMegaphoneEngine
import com.example.engine.SosStrobeState
import com.example.engine.SoundboardEngine
import com.example.engine.SoundboardState
import com.example.engine.SyncNetworkEngine
import com.example.engine.SyncSessionState
import com.example.engine.VoiceCommandAction
import com.example.engine.VoiceCommandEngine
import com.example.engine.VoiceRecognitionState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MicPermissionTarget {
    BEAT_SYNC,
    MEGAPHONE,
    VOICE_COMMAND
}

enum class PendingNearbyAction {
    HOST,
    DISCOVER,
    START_SHOW
}

data class DiscoUiState(
    val currentScreen: AppScreen = AppScreen.Home,
    val returnToScreenFromOptions: AppScreen = AppScreen.Home,
    val options: DiscoOptions = DiscoOptions(),
    val sensitivity: Int = 50,
    val specialFxSubMode: SpecialFxSubMode = SpecialFxSubMode.STARFIELD,
    val djLightScene: DjLightScene = DjLightScene.CLUB_RIG,
    val partyLightScene: PartyLightScene = PartyLightScene.CRYSTAL_BULB,
    val activePreset: PresetLightPattern = PresetLightPattern.NEON_PULSE,
    val sirenSubMode: SirenSubMode = SirenSubMode.POLICE,
    val paletteConfig: ColorPaletteConfig = ColorPaletteConfig(),
    val torchEnabled: Boolean = false,
    val vibrationEnabled: Boolean = false,
    val isScreenLocked: Boolean = false,
    val areControlsVisible: Boolean = true,
    val showColorModal: Boolean = false,
    val showPresetMenu: Boolean = false,
    val showShapeMenu: Boolean = false,
    val showSoundboardSheet: Boolean = false,
    val toastMessage: String? = null,
    val shakeFlashTriggerId: Long = 0L,
    val shakeFlashIntensity: Float = 0f
) {
    val isInActiveLightMode: Boolean
        get() = when (currentScreen) {
            AppScreen.MicVisualizer,
            is AppScreen.Visualizer,
            AppScreen.Shake,
            AppScreen.SyncLive,
            AppScreen.Siren,
            is AppScreen.CustomPatternLive -> true

            AppScreen.Home,
            AppScreen.SyncSetup,
            AppScreen.PatternEditor,
            AppScreen.Soundboard,
            AppScreen.Options -> false
        }
}

class DiscoViewModel(application: Application) : AndroidViewModel(application) {

    private val optionsRepository = OptionsRepository(application)
    val hardwareController = HardwareController(application)
    val audioEngine = AudioSyncEngine(application, viewModelScope)
    val sirenEngine = SirenAndMegaphoneEngine(application, viewModelScope)
    val soundboardEngine = SoundboardEngine(viewModelScope)
    val syncEngine = SyncNetworkEngine(
        context = application,
        scope = viewModelScope,
        onRemoteLiveStateChanged = ::onRemoteSyncLiveChanged
    )

    private val _uiState = MutableStateFlow(DiscoUiState())
    val uiState: StateFlow<DiscoUiState> = _uiState.asStateFlow()

    val audioFrame: StateFlow<AudioAnalysisFrame> = audioEngine.analysisFlow
    val isPlayingMusic: StateFlow<Boolean> = audioEngine.isPlayingMusic
    val isMicActive: StateFlow<Boolean> = audioEngine.isMicActive
    val currentTrackTitle: StateFlow<String> = audioEngine.currentTrackTitle
    val megaphoneState: StateFlow<MegaphoneState> = sirenEngine.megaphoneState
    val isPoliceAudioPlaying: StateFlow<Boolean> = sirenEngine.isPoliceAudioPlaying
    val syncState: StateFlow<SyncSessionState> = syncEngine.state
    val sosState: StateFlow<SosStrobeState> = hardwareController.sosState
    val flashlightStrobeState: StateFlow<FlashlightStrobeState> = hardwareController.flashlightStrobeState
    val soundboardState: StateFlow<SoundboardState> = soundboardEngine.state

    val shakeDetector = ShakeDetector(application) { intensity ->
        onShakeBurst(intensity)
    }
    val shakeState: StateFlow<ShakeState> = shakeDetector.state

    private val voiceCommandEngine = VoiceCommandEngine(
        context = application,
        onCommandRecognized = ::handleVoiceCommand,
        onSessionFinished = ::onVoiceSessionFinished
    )
    val voiceState: StateFlow<VoiceRecognitionState> = voiceCommandEngine.state

    private var toastJob: Job? = null
    private var autoHideJob: Job? = null
    private var lastHandledBeatCount: Long = -1L
    private var restoreMicAfterVoice: Boolean = false

    init {
        soundboardEngine.preloadAllEffects()
        viewModelScope.launch {
            optionsRepository.optionsFlow.collectLatest { opts ->
                _uiState.update { state ->
                    val theme = opts.colorPaletteTheme
                    val updatedPalette = when {
                        state.paletteConfig.theme != theme -> {
                            state.paletteConfig.copy(
                                theme = theme,
                                enabledColors = theme.catalog(opts.largePalette).map { it.argb }.toSet()
                            )
                        }

                        opts.largePalette && !state.options.largePalette -> {
                            val allIds = theme.catalog(largePalette = true).map { it.argb }.toSet()
                            if (state.paletteConfig.enabledColors.size == theme.swatches.size) {
                                state.paletteConfig.copy(enabledColors = allIds)
                            } else state.paletteConfig
                        }

                        else -> state.paletteConfig
                    }

                    state.copy(
                        options = opts,
                        vibrationEnabled = opts.rhythmHapticsEnabled,
                        paletteConfig = updatedPalette
                    )
                }

                // Master Microphone Control rule: when OFF in Options, immediately stop mic stream
                if (!opts.enableMicButtonInAllModes && opts.audioInputMode != AudioInputMode.MICROPHONE) {
                    audioEngine.forceStopMicrophone()
                }
                audioEngine.setAudioInputMode(opts.audioInputMode, opts.enableMicButtonInAllModes)
                audioEngine.setBeatCalibration(
                    sensitivityPercent = opts.beatDetectionSensitivity,
                    bassTreblePercent = opts.bassTrebleBalance
                )
                audioEngine.setMicInputSensitivity(opts.micInputSensitivity)
            }
        }

        viewModelScope.launch {
            optionsRepository.sensitivityFlow.collectLatest { sens ->
                _uiState.update { it.copy(sensitivity = sens) }
                audioEngine.setSensitivity(sens)
                shakeDetector.setSensitivity(sens)
                syncEngine.updateSensitivityTempo(sens)
            }
        }

        // React to live audio beats for hardware Flashlight strobe & Beat-Synced Haptic Patterns
        viewModelScope.launch {
            audioEngine.analysisFlow.collect { frame ->
                if (hardwareController.isSosActive) return@collect
                val state = _uiState.value
                if (!state.isInActiveLightMode) return@collect
                if (state.currentScreen == AppScreen.Shake ||
                    state.currentScreen == AppScreen.Siren ||
                    state.currentScreen == AppScreen.SyncLive ||
                    state.currentScreen is AppScreen.CustomPatternLive
                ) return@collect

                if (frame.isBeat && frame.beatCount != lastHandledBeatCount) {
                    lastHandledBeatCount = frame.beatCount
                    // Continuous frequency-synchronized FlashlightStrobeHelper owns rear LED strobing on Visualizer screens
                    if (state.torchEnabled && state.currentScreen !is AppScreen.Visualizer) {
                        val pulseMs = (42L + (frame.beatIntensity * 38L).toLong())
                        hardwareController.pulseTorch(viewModelScope, pulseMs)
                    }
                    val hapticsOn = state.vibrationEnabled || state.options.rhythmHapticsEnabled
                    if (hapticsOn) {
                        val inStrobe = (state.currentScreen as? AppScreen.Visualizer)?.mode == DiscoMode.STROBE
                        val syncMode = state.options.hapticSyncMode
                        val useBeatSync = syncMode == HapticSyncMode.MUSIC_BEAT ||
                            (syncMode == HapticSyncMode.AUTO_RHYTHM && !inStrobe)
                        if (useBeatSync) {
                            hardwareController.triggerBeatHaptic(
                                frame = frame,
                                pattern = state.options.hapticPattern,
                                strengthPercent = state.options.hapticStrength
                            )
                        }
                    }
                }
            }
        }
    }

    fun openMode(mode: DiscoMode) {
        val target: AppScreen = when (mode) {
            DiscoMode.MIC_VISUALIZER -> AppScreen.MicVisualizer
            DiscoMode.SHAKE -> AppScreen.Shake
            DiscoMode.SYNC -> AppScreen.SyncSetup
            DiscoMode.SIREN -> AppScreen.Siren
            DiscoMode.PATTERN_EDITOR -> AppScreen.PatternEditor
            DiscoMode.SOUNDBOARD -> {
                soundboardEngine.preloadAllEffects()
                AppScreen.Soundboard
            }
            DiscoMode.OPTIONS -> AppScreen.Options
            else -> AppScreen.Visualizer(mode)
        }
        navigateTo(target, fromOptionsReturn = AppScreen.Home)
    }

    fun openCustomPatternLive(pattern: CustomLightPattern) {
        navigateTo(AppScreen.CustomPatternLive(pattern), fromOptionsReturn = AppScreen.PatternEditor)
    }

    fun returnToPatternEditor() {
        navigateTo(AppScreen.PatternEditor, fromOptionsReturn = AppScreen.Home)
    }

    fun triggerPadTouchHaptic(intensity: Float) {
        val amp = (65 + (intensity.coerceIn(0.1f, 1f) * 165f).toInt()).coerceIn(60, 230)
        hardwareController.vibratePulse(durationMs = 16L, amplitude = amp)
    }

    fun triggerCustomPatternHardwarePulse(intensity: Float) {
        if (hardwareController.isSosActive) return
        val state = _uiState.value
        if (state.currentScreen !is AppScreen.CustomPatternLive) return
        val clamped = intensity.coerceIn(0.1f, 1f)
        if (state.torchEnabled && hardwareController.hasHardwareFlash) {
            val pulseMs = (40L + (clamped * 45L).toLong())
            hardwareController.pulseTorch(viewModelScope, pulseMs)
        }
        if (state.vibrationEnabled || state.options.rhythmHapticsEnabled) {
            val strengthScale = state.options.hapticStrength / 100f
            val amp = (55 + (clamped * 190f * strengthScale).toInt()).coerceIn(40, 255)
            hardwareController.vibratePulse(durationMs = 24L, amplitude = amp)
        }
    }

    fun onVisualizerRhythmPulse(
        flashIndex: Long,
        intensity: Float,
        speedFactor: Float,
        isStrobeMode: Boolean
    ) {
        if (hardwareController.isSosActive) return
        val state = _uiState.value
        if (!state.isInActiveLightMode) return

        val hapticsOn = state.vibrationEnabled || state.options.rhythmHapticsEnabled
        if (!hapticsOn) return

        val syncMode = state.options.hapticSyncMode
        val useVisualRhythm = syncMode == HapticSyncMode.STROBE_FLASH ||
            (syncMode == HapticSyncMode.AUTO_RHYTHM && isStrobeMode)
        if (useVisualRhythm) {
            hardwareController.triggerStrobeRhythmHaptic(
                flashIndex = flashIndex,
                intensity = intensity,
                speedFactor = speedFactor,
                pattern = state.options.hapticPattern,
                strengthPercent = state.options.hapticStrength
            )
        }
    }

    /**
     * Synchronizes the rear camera LED hardware strobe oscillator with the active visualizer's
     * real-time frequency and energy intensity.
     */
    fun syncVisualizerFlashlightFrequency(
        frequencyHz: Float,
        intensity: Float,
        sourceLabel: String
    ) {
        if (hardwareController.isSosActive) return
        val state = _uiState.value
        val shouldStrobe = state.torchEnabled &&
            (state.currentScreen is AppScreen.Visualizer || state.currentScreen == AppScreen.MicVisualizer) &&
            hardwareController.hasHardwareFlash

        if (shouldStrobe && frequencyHz > 0f) {
            if (!hardwareController.isFlashlightFrequencyStrobeRunning) {
                hardwareController.startFlashlightFrequencyStrobe(
                    scope = viewModelScope,
                    frequencyHz = frequencyHz,
                    intensity = intensity,
                    syncSourceLabel = sourceLabel
                )
            } else {
                hardwareController.updateFlashlightFrequency(
                    frequencyHz = frequencyHz,
                    intensity = intensity,
                    syncSourceLabel = sourceLabel
                )
            }
        } else if (hardwareController.isFlashlightFrequencyStrobeRunning) {
            hardwareController.stopFlashlightFrequencyStrobe()
        }
    }

    fun openOptionsFromActiveMode() {
        val current = _uiState.value.currentScreen
        navigateTo(AppScreen.Options, fromOptionsReturn = current)
    }

    fun navigateBackFromOptions() {
        val backTarget = _uiState.value.returnToScreenFromOptions
        navigateTo(backTarget, fromOptionsReturn = AppScreen.Home)
    }

    fun returnHome() {
        cleanupActiveHardware(stopMusic = true)
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.Home,
                isScreenLocked = false,
                areControlsVisible = true,
                showColorModal = false,
                showPresetMenu = false,
                showShapeMenu = false,
                showSoundboardSheet = false
            )
        }
    }

    private fun navigateTo(screen: AppScreen, fromOptionsReturn: AppScreen) {
        val prev = _uiState.value.currentScreen
        if (prev == AppScreen.Shake && screen != AppScreen.Shake) {
            shakeDetector.stop()
        }
        if (prev == AppScreen.Siren && screen != AppScreen.Siren) {
            sirenEngine.stopAll()
        }
        if ((prev == AppScreen.SyncLive || prev == AppScreen.SyncSetup) &&
            screen != AppScreen.SyncLive && screen != AppScreen.SyncSetup
        ) {
            syncEngine.stopSyncSession()
        }

        val enteringLightMode = when (screen) {
            AppScreen.MicVisualizer,
            is AppScreen.Visualizer,
            AppScreen.Shake,
            AppScreen.SyncLive,
            AppScreen.Siren,
            is AppScreen.CustomPatternLive -> true
            else -> false
        }

        if (screen !is AppScreen.Visualizer && screen != AppScreen.MicVisualizer) {
            hardwareController.stopFlashlightFrequencyStrobe()
        }

        if (enteringLightMode) {
            audioEngine.startEngine()
            if (screen == AppScreen.Shake) {
                shakeDetector.start()
            }
        } else {
            hardwareController.forceTorchOff()
            if (screen == AppScreen.Home) {
                audioEngine.stopEngine(keepMusicPlaying = false)
            } else {
                audioEngine.forceStopMicrophone()
            }
        }

        _uiState.update {
            it.copy(
                currentScreen = screen,
                returnToScreenFromOptions = if (screen == AppScreen.Options) fromOptionsReturn else AppScreen.Home,
                isScreenLocked = false,
                areControlsVisible = true,
                showColorModal = false,
                showPresetMenu = false,
                showShapeMenu = false,
                showSoundboardSheet = false
            )
        }

        if (enteringLightMode) {
            scheduleAutoHideIfEnabled()
            if (screen is AppScreen.Visualizer && screen.mode == DiscoMode.SPECIAL_FX) {
                showToast(_uiState.value.specialFxSubMode.displayName)
            } else if (screen is AppScreen.Visualizer && screen.mode == DiscoMode.DJ_LIGHT) {
                showToast("DJ Light · ${_uiState.value.djLightScene.displayName}")
            } else if (screen is AppScreen.Visualizer && screen.mode == DiscoMode.PARTY_LIGHT) {
                showToast("Party Light · ${_uiState.value.partyLightScene.displayName}")
            } else if (screen is AppScreen.Visualizer && screen.mode == DiscoMode.PRESETS) {
                showToast("Preset · ${_uiState.value.activePreset.displayName}")
            }
        }
    }

    fun onAppPaused() {
        val state = _uiState.value
        voiceCommandEngine.stopListening()
        restoreMicAfterVoice = false
        soundboardEngine.stopAll()
        hardwareController.stopSosEmergency()
        hardwareController.forceTorchOff()
        hardwareController.cancelVibration()
        shakeDetector.stop()
        if (!state.options.keepScreenAwake) {
            audioEngine.stopEngine(keepMusicPlaying = false)
            sirenEngine.stopAll()
        } else {
            // Always release mic streams cleanly when backgrounded unless megaphone/mic explicitly active
            audioEngine.forceStopMicrophone()
            sirenEngine.stopMegaphone()
        }
    }

    fun onAppResumed() {
        val state = _uiState.value
        if (state.isInActiveLightMode) {
            audioEngine.startEngine()
            if (state.currentScreen == AppScreen.Shake) {
                shakeDetector.start()
            }
        }
    }

    private fun cleanupActiveHardware(stopMusic: Boolean) {
        soundboardEngine.stopAll()
        hardwareController.stopSosEmergency()
        hardwareController.forceTorchOff()
        hardwareController.cancelVibration()
        shakeDetector.stop()
        sirenEngine.stopAll()
        syncEngine.stopSyncSession()
        audioEngine.stopEngine(keepMusicPlaying = !stopMusic)
    }

    // --- Horizontal Swipe Light-Mode Cycling ---
    private val swipeableLightModes: List<DiscoMode> = listOf(
        DiscoMode.MIC_VISUALIZER,
        DiscoMode.STROBE,
        DiscoMode.PRESETS,
        DiscoMode.DJ_LIGHT,
        DiscoMode.PARTY_LIGHT,
        DiscoMode.RAINBOW,
        DiscoMode.ECLIPSE,
        DiscoMode.SPECIAL_FX,
        DiscoMode.RAVE,
        DiscoMode.SPECTRUM,
        DiscoMode.GRAD,
        DiscoMode.TILES,
        DiscoMode.SHAKE,
        DiscoMode.SIREN
    )

    fun swipeActiveMode(step: Int) {
        val state = _uiState.value
        if (state.isScreenLocked || state.showColorModal || state.showPresetMenu || state.showShapeMenu || state.showSoundboardSheet) return

        val currentMode: DiscoMode = when (val s = state.currentScreen) {
            AppScreen.MicVisualizer -> DiscoMode.MIC_VISUALIZER
            is AppScreen.Visualizer -> s.mode
            AppScreen.Shake -> DiscoMode.SHAKE
            AppScreen.Siren -> DiscoMode.SIREN
            else -> return
        }
        val currentIdx = swipeableLightModes.indexOf(currentMode)
        if (currentIdx < 0) return

        val size = swipeableLightModes.size
        val targetIdx = ((currentIdx + step) % size + size) % size
        val targetMode = swipeableLightModes[targetIdx]

        openMode(targetMode)
        hardwareController.vibratePulse(durationMs = 16L, amplitude = 95)

        val label = when (targetMode) {
            DiscoMode.SPECIAL_FX -> "‹  ${_uiState.value.specialFxSubMode.displayName}  ›"
            DiscoMode.PRESETS -> "‹  Preset · ${_uiState.value.activePreset.displayName}  ›"
            else -> "‹  ${targetMode.title}  ›"
        }
        showToast(label)
    }

    // --- Curated Preset Light Patterns & Selection Menu ---
    fun selectPresetPattern(preset: PresetLightPattern, keepMenuOpen: Boolean = false) {
        val alreadyInPresets = (_uiState.value.currentScreen as? AppScreen.Visualizer)?.mode == DiscoMode.PRESETS
        if (!alreadyInPresets) {
            navigateTo(AppScreen.Visualizer(DiscoMode.PRESETS), fromOptionsReturn = AppScreen.Home)
        }
        _uiState.update {
            it.copy(
                activePreset = preset,
                showColorModal = false,
                showPresetMenu = keepMenuOpen,
                showShapeMenu = false,
                showSoundboardSheet = false,
                areControlsVisible = true
            )
        }
        hardwareController.vibratePulse(durationMs = 14L, amplitude = 100)
        showToast("Preset: ${preset.displayName}")
        if (keepMenuOpen) {
            autoHideJob?.cancel()
        } else {
            resetControlsVisibility()
        }
    }

    fun cyclePresetPattern(step: Int) {
        val current = _uiState.value.activePreset
        val target = if (step >= 0) current.next() else current.previous()
        selectPresetPattern(target, keepMenuOpen = false)
    }

    fun openPresetMenu() {
        autoHideJob?.cancel()
        _uiState.update {
            it.copy(
                showColorModal = false,
                showPresetMenu = true,
                showShapeMenu = false,
                showSoundboardSheet = false,
                areControlsVisible = true
            )
        }
    }

    fun dismissPresetMenu() {
        _uiState.update { it.copy(showPresetMenu = false) }
        scheduleAutoHideIfEnabled()
    }

    // --- Special FX & DJ Light Scene Cycling ---
    fun cycleSpecialFxSubMode() {
        val next = _uiState.value.specialFxSubMode.next()
        _uiState.update { it.copy(specialFxSubMode = next) }
        showToast(next.displayName)
        resetControlsVisibility()
    }

    fun cycleDjLightScene() {
        val next = _uiState.value.djLightScene.next()
        _uiState.update { it.copy(djLightScene = next) }
        hardwareController.vibratePulse(durationMs = 16L, amplitude = 105)
        showToast("DJ Scene: ${next.displayName}")
        resetControlsVisibility()
    }

    fun cyclePartyLightScene() {
        val next = _uiState.value.partyLightScene.next()
        _uiState.update { it.copy(partyLightScene = next) }
        hardwareController.vibratePulse(durationMs = 16L, amplitude = 105)
        showToast("Party Scene: ${next.displayName}")
        resetControlsVisibility()
    }

    fun autoStartMicIfPermitted() {
        if (!audioEngine.isMicActive.value && audioEngine.hasMicPermission()) {
            audioEngine.setMicOverride(true)
        }
    }

    // --- Universal Bottom Bar Actions ---
    fun toggleMicInMode(onPermissionRequired: () -> Unit) {
        val opts = _uiState.value.options
        if (!opts.enableMicButtonInAllModes) return

        if (audioEngine.isMicActive.value) {
            audioEngine.setMicOverride(false)
            showToast("Mic Beat Sync OFF")
        } else {
            if (!audioEngine.hasMicPermission()) {
                onPermissionRequired()
            } else {
                audioEngine.setMicOverride(true)
                showToast("Live Mic Beat Sync ON")
            }
        }
        resetControlsVisibility()
    }

    fun onMicPermissionResult(granted: Boolean, target: MicPermissionTarget) {
        if (granted) {
            when (target) {
                MicPermissionTarget.MEGAPHONE -> {
                    sirenEngine.startMegaphone()
                    showToast("Megaphone ON")
                }

                MicPermissionTarget.BEAT_SYNC -> {
                    audioEngine.setMicOverride(true)
                    showToast("Live Mic Beat Sync ON")
                }

                MicPermissionTarget.VOICE_COMMAND -> {
                    startVoiceListeningInternal()
                }
            }
        } else {
            showToast("Microphone permission required")
        }
    }

    // --- Voice Command Recognition ---
    fun toggleVoiceCommand(onPermissionRequired: () -> Unit) {
        if (voiceCommandEngine.state.value.isListening) {
            voiceCommandEngine.stopListening()
            restoreMicIfNeeded()
            scheduleAutoHideIfEnabled()
            return
        }
        if (!voiceCommandEngine.hasMicPermission()) {
            onPermissionRequired()
            return
        }
        startVoiceListeningInternal()
    }

    private fun startVoiceListeningInternal() {
        autoHideJob?.cancel()
        _uiState.update { it.copy(areControlsVisible = true) }

        // Pause any AudioRecord stream so SpeechRecognizer gets exclusive microphone access
        restoreMicAfterVoice = audioEngine.isMicActive.value
        audioEngine.forceStopMicrophone()
        sirenEngine.stopMegaphone()

        val started = voiceCommandEngine.startListening()
        if (started) {
            hardwareController.vibratePulse(durationMs = 14L, amplitude = 95)
        } else {
            restoreMicIfNeeded()
        }
    }

    private fun handleVoiceCommand(rawTranscript: String, action: VoiceCommandAction?) {
        if (action == null) {
            showToast("Heard \"$rawTranscript\" · Try \"Enable Strobe\"")
            return
        }

        hardwareController.vibratePulse(durationMs = 22L, amplitude = 140)
        when (action) {
            is VoiceCommandAction.OpenMode -> {
                openMode(action.mode)
                showToast("Voice: ${action.mode.title}")
            }

            is VoiceCommandAction.OpenPreset -> {
                selectPresetPattern(action.preset, keepMenuOpen = false)
                showToast("Voice: ${action.preset.displayName} Preset")
            }

            is VoiceCommandAction.SetVisualizerShape -> {
                selectVisualizerShape(action.shape, closeMenu = true)
                if (!_uiState.value.isInActiveLightMode) {
                    openMode(DiscoMode.SPECTRUM)
                }
                showToast("Voice Shape: ${action.shape.displayName}")
            }

            is VoiceCommandAction.OpenSpecialFx -> {
                _uiState.update { it.copy(specialFxSubMode = action.subMode) }
                openMode(DiscoMode.SPECIAL_FX)
                showToast("Voice: ${action.subMode.displayName}")
            }

            is VoiceCommandAction.OpenSirenSubMode -> {
                openMode(DiscoMode.SIREN)
                selectSirenSubMode(action.subMode)
                showToast("Voice: ${action.subMode.displayName}")
            }

            VoiceCommandAction.NextMode -> {
                if (_uiState.value.isInActiveLightMode) {
                    swipeActiveMode(+1)
                } else {
                    openMode(DiscoMode.STROBE)
                    showToast("Voice: ${DiscoMode.STROBE.title}")
                }
            }

            VoiceCommandAction.PreviousMode -> {
                if (_uiState.value.isInActiveLightMode) {
                    swipeActiveMode(-1)
                } else {
                    openMode(DiscoMode.SIREN)
                    showToast("Voice: ${DiscoMode.SIREN.title}")
                }
            }

            VoiceCommandAction.GoHome -> {
                returnHome()
                showToast("Voice: Home Menu")
            }

            is VoiceCommandAction.SetTorch -> {
                val desired = action.enabled ?: !_uiState.value.torchEnabled
                if (desired != _uiState.value.torchEnabled) {
                    toggleTorch()
                } else {
                    showToast("Flashlight already ${if (desired) "ON" else "OFF"}")
                }
            }

            is VoiceCommandAction.SetVibration -> {
                val desired = action.enabled ?: !_uiState.value.vibrationEnabled
                if (desired != _uiState.value.vibrationEnabled) {
                    toggleVibration()
                } else {
                    showToast("Beat Haptics already ${if (desired) "ON" else "OFF"}")
                }
            }

            is VoiceCommandAction.SetMusicPlaying -> {
                val playing = audioEngine.isPlayingMusic.value
                val desired = action.play ?: !playing
                if (desired != playing) {
                    togglePlayPauseMusic()
                } else {
                    showToast(if (desired) "Music already playing" else "Music already paused")
                }
            }

            is VoiceCommandAction.SetSos -> {
                val desired = action.enabled ?: !hardwareController.isSosActive
                if (desired) {
                    activateSosEmergency()
                } else {
                    stopSosEmergency()
                }
            }

            is VoiceCommandAction.PlaySoundEffect -> {
                triggerSoundboardEffect(action.effect, forceLoopToggle = false)
                showToast("SFX: ${action.effect.title}")
            }
        }
    }

    private fun onVoiceSessionFinished(errorMessage: String?) {
        if (errorMessage != null) {
            showToast(errorMessage)
        }
        restoreMicIfNeeded()
        scheduleAutoHideIfEnabled()
    }

    private fun restoreMicIfNeeded() {
        if (!restoreMicAfterVoice) return
        restoreMicAfterVoice = false
        val state = _uiState.value
        val inMegaphone = state.currentScreen == AppScreen.Siren &&
            state.sirenSubMode == SirenSubMode.MEGAPHONE
        if (state.isInActiveLightMode && !inMegaphone && state.options.enableMicButtonInAllModes) {
            audioEngine.setMicOverride(true)
        }
    }

    fun toggleVibration() {
        val state = _uiState.value
        val currentlyOn = state.vibrationEnabled || state.options.rhythmHapticsEnabled
        setRhythmHapticsEnabled(!currentlyOn, showFeedbackToast = true)
        resetControlsVisibility()
    }

    fun setRhythmHapticsEnabled(enabled: Boolean, showFeedbackToast: Boolean = false) {
        val state = _uiState.value
        _uiState.update {
            it.copy(
                vibrationEnabled = enabled,
                options = it.options.copy(
                    rhythmHapticsEnabled = enabled,
                    vibrationEverywhere = enabled
                )
            )
        }
        viewModelScope.launch {
            optionsRepository.updateOptions {
                it.copy(
                    rhythmHapticsEnabled = enabled,
                    vibrationEverywhere = enabled
                )
            }
        }
        if (enabled) {
            hardwareController.playHapticPatternPreview(
                pattern = state.options.hapticPattern,
                strengthPercent = state.options.hapticStrength
            )
            if (showFeedbackToast) {
                showToast("Rhythm Haptics ON · ${state.options.hapticSyncMode.shortLabel} · ${state.options.hapticPattern.displayName}")
            }
        } else {
            hardwareController.cancelVibration()
            if (showFeedbackToast) {
                showToast("Rhythm Haptics OFF")
            }
        }
    }

    fun selectHapticSyncMode(syncMode: HapticSyncMode) {
        val state = _uiState.value
        _uiState.update {
            it.copy(
                options = it.options.copy(hapticSyncMode = syncMode)
            )
        }
        if (state.vibrationEnabled || state.options.rhythmHapticsEnabled) {
            hardwareController.playHapticPatternPreview(
                pattern = state.options.hapticPattern,
                strengthPercent = state.options.hapticStrength
            )
        }
        viewModelScope.launch {
            optionsRepository.updateOptions { it.copy(hapticSyncMode = syncMode) }
        }
    }

    fun cycleHapticPattern() {
        val state = _uiState.value
        val nextPattern = state.options.hapticPattern.next()
        _uiState.update {
            it.copy(
                vibrationEnabled = true,
                options = it.options.copy(
                    rhythmHapticsEnabled = true,
                    vibrationEverywhere = true,
                    hapticPattern = nextPattern
                )
            )
        }
        hardwareController.playHapticPatternPreview(
            pattern = nextPattern,
            strengthPercent = state.options.hapticStrength
        )
        viewModelScope.launch {
            optionsRepository.updateOptions {
                it.copy(
                    rhythmHapticsEnabled = true,
                    vibrationEverywhere = true,
                    hapticPattern = nextPattern
                )
            }
        }
        showToast("Haptic Pattern: ${nextPattern.displayName}")
        resetControlsVisibility()
    }

    fun selectHapticPattern(pattern: HapticPattern) {
        val strength = _uiState.value.options.hapticStrength
        hardwareController.playHapticPatternPreview(pattern, strength)
        viewModelScope.launch {
            optionsRepository.updateOptions { it.copy(hapticPattern = pattern) }
        }
    }

    fun updateHapticStrength(strength: Int, preview: Boolean = false) {
        val clamped = strength.coerceIn(20, 100)
        if (preview) {
            hardwareController.playHapticPatternPreview(
                pattern = _uiState.value.options.hapticPattern,
                strengthPercent = clamped
            )
        }
        viewModelScope.launch {
            optionsRepository.updateOptions { it.copy(hapticStrength = clamped) }
        }
    }

    fun toggleTorch() {
        val state = _uiState.value
        if (state.currentScreen == AppScreen.SyncLive) {
            val nextLed = !syncEngine.state.value.ledSyncEnabled
            if (nextLed && !hardwareController.hasHardwareFlash) {
                showToast("Camera flash not available on this device")
                return
            }
            syncEngine.setLedSyncEnabled(nextLed)
            if (!nextLed) {
                hardwareController.forceTorchOff()
                showToast("Party Room LED Sync OFF")
            } else {
                hardwareController.pulseTorch(viewModelScope, 60L)
                showToast("Party Room LED Sync ON · ${syncEngine.state.value.syncLedMode.shortLabel}")
            }
            resetControlsVisibility()
            return
        }

        val next = !state.torchEnabled
        if (next && !hardwareController.hasHardwareFlash) {
            showToast("Camera flash not available on this device")
            _uiState.update { it.copy(torchEnabled = false) }
            return
        }
        _uiState.update { it.copy(torchEnabled = next) }
        if (!next) {
            hardwareController.forceTorchOff()
            showToast("Rear LED Strobe OFF")
        } else if (state.currentScreen is AppScreen.Visualizer || state.currentScreen == AppScreen.MicVisualizer) {
            val speedFactor = 0.35f + (state.sensitivity / 100f) * 1.65f
            val initialHz = (1.5f + speedFactor * 2.8f).coerceIn(1.2f, 10.0f)
            val label = when (val s = state.currentScreen) {
                is AppScreen.Visualizer -> s.mode.title.uppercase()
                else -> "MIC SHAPES"
            }
            hardwareController.startFlashlightFrequencyStrobe(
                scope = viewModelScope,
                frequencyHz = initialHz,
                intensity = 1f,
                syncSourceLabel = label
            )
            showToast("Rear LED Strobe ON · Synced to Visualizer")
        } else {
            hardwareController.pulseTorch(viewModelScope, 65L)
            showToast("Flashlight Strobe ON")
        }
        resetControlsVisibility()
    }

    fun adjustSensitivity(delta: Int) {
        val updated = (_uiState.value.sensitivity + delta).coerceIn(1, 100)
        _uiState.update { it.copy(sensitivity = updated) }
        audioEngine.setSensitivity(updated)
        shakeDetector.setSensitivity(updated)
        syncEngine.updateSensitivityTempo(updated)
        viewModelScope.launch {
            optionsRepository.saveSensitivity(updated)
        }
        resetControlsVisibility()
    }

    fun togglePlayPauseMusic() {
        audioEngine.togglePlayPause()
        val label = if (audioEngine.isPlayingMusic.value) {
            "Playing: ${audioEngine.currentTrackTitle.value}"
        } else {
            "Music Paused · Auto Mode"
        }
        showToast(label)
        resetControlsVisibility()
    }

    fun nextMusicTrack() {
        audioEngine.nextTrack()
        showToast(audioEngine.currentTrackTitle.value)
        resetControlsVisibility()
    }

    fun previousMusicTrack() {
        audioEngine.previousTrack()
        showToast(audioEngine.currentTrackTitle.value)
        resetControlsVisibility()
    }

    fun onLocalAudioPicked(uri: Uri?) {
        if (uri == null) return
        val name = resolveDisplayName(uri) ?: "Local Audio Track"
        audioEngine.selectLocalAudio(uri, name)
        audioEngine.playMusic()
        showToast("Loaded: $name")
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return try {
            getApplication<Application>().contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)?.substringBeforeLast('.')
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    // --- Screen Lock & Invisible Buttons ---
    fun toggleScreenLock() {
        val next = !_uiState.value.isScreenLocked
        _uiState.update {
            it.copy(
                isScreenLocked = next,
                showColorModal = false,
                showPresetMenu = false,
                showShapeMenu = false,
                showSoundboardSheet = false,
                areControlsVisible = !next
            )
        }
        if (next) {
            showToast("Screen Locked")
        } else {
            showToast("Screen Unlocked")
            scheduleAutoHideIfEnabled()
        }
    }

    fun openShapeMenu() {
        if (_uiState.value.isScreenLocked) return
        _uiState.update {
            it.copy(
                showShapeMenu = true,
                showColorModal = false,
                showPresetMenu = false,
                showSoundboardSheet = false,
                areControlsVisible = true
            )
        }
        autoHideJob?.cancel()
    }

    fun dismissShapeMenu() {
        _uiState.update { it.copy(showShapeMenu = false) }
        scheduleAutoHideIfEnabled()
    }

    fun openSoundboardSheet() {
        if (_uiState.value.isScreenLocked) return
        soundboardEngine.preloadAllEffects()
        autoHideJob?.cancel()
        _uiState.update {
            it.copy(
                showSoundboardSheet = true,
                showColorModal = false,
                showPresetMenu = false,
                showShapeMenu = false,
                areControlsVisible = true
            )
        }
    }

    fun dismissSoundboardSheet() {
        _uiState.update { it.copy(showSoundboardSheet = false) }
        scheduleAutoHideIfEnabled()
    }

    fun selectVisualizerShape(shape: VisualizerShape, closeMenu: Boolean = true) {
        _uiState.update { state ->
            state.copy(
                options = state.options.copy(visualizerShape = shape),
                showShapeMenu = if (closeMenu) false else state.showShapeMenu
            )
        }
        viewModelScope.launch {
            optionsRepository.updateOptions { it.copy(visualizerShape = shape) }
        }
        hardwareController.vibratePulse(durationMs = 14L, amplitude = 95)
        showToast("Shape: ${shape.displayName}")
        resetControlsVisibility()
    }

    fun cycleVisualizerShape(delta: Int) {
        val current = _uiState.value.options.visualizerShape
        val next = if (delta >= 0) current.next() else current.previous()
        selectVisualizerShape(next, closeMenu = false)
    }

    fun onVisualizerCenterTapped() {
        val state = _uiState.value
        if (state.isScreenLocked) {
            showToast("Tap Lock icon to unlock")
            return
        }
        if (state.options.invisibleButtons && !state.areControlsVisible) {
            resetControlsVisibility()
            return
        }
        if ((state.currentScreen as? AppScreen.Visualizer)?.mode == DiscoMode.PRESETS) {
            openPresetMenu()
            return
        }
        autoHideJob?.cancel()
        _uiState.update {
            it.copy(
                showColorModal = true,
                showPresetMenu = false,
                showShapeMenu = false,
                showSoundboardSheet = false,
                areControlsVisible = true
            )
        }
    }

    fun dismissColorModal() {
        _uiState.update { it.copy(showColorModal = false) }
        scheduleAutoHideIfEnabled()
    }

    fun resetControlsVisibility() {
        _uiState.update { it.copy(areControlsVisible = true) }
        scheduleAutoHideIfEnabled()
    }

    private fun scheduleAutoHideIfEnabled() {
        autoHideJob?.cancel()
        val state = _uiState.value
        if (state.options.invisibleButtons &&
            state.isInActiveLightMode &&
            !state.showColorModal &&
            !state.showPresetMenu &&
            !state.showShapeMenu &&
            !state.showSoundboardSheet
        ) {
            autoHideJob = viewModelScope.launch {
                delay(3500L)
                _uiState.update { it.copy(areControlsVisible = false) }
            }
        }
    }

    // --- Random Colors Modal ---
    fun togglePaletteColor(argb: Int) {
        _uiState.update { state ->
            val current = state.paletteConfig.enabledColors
            val updated = if (argb in current) {
                if (current.size > 1) current - argb else current
            } else {
                current + argb
            }
            state.copy(paletteConfig = state.paletteConfig.copy(enabledColors = updated))
        }
    }

    fun setUseAllShades(enabled: Boolean) {
        _uiState.update {
            it.copy(paletteConfig = it.paletteConfig.copy(useAllShades = enabled))
        }
    }

    fun setAlternateLeftRight(enabled: Boolean) {
        _uiState.update {
            it.copy(paletteConfig = it.paletteConfig.copy(alternateLeftRight = enabled))
        }
    }

    // --- SHAKE Mode ---
    private fun onShakeBurst(intensity: Float) {
        if (hardwareController.isSosActive) return
        val state = _uiState.value
        if (state.currentScreen != AppScreen.Shake) return
        _uiState.update {
            it.copy(
                shakeFlashTriggerId = it.shakeFlashTriggerId + 1L,
                shakeFlashIntensity = intensity
            )
        }
        // Instant camera flashlight strobe + shockwave haptic burst on shake
        if (hardwareController.hasHardwareFlash) {
            hardwareController.pulseTorch(viewModelScope, 85L)
        }
        hardwareController.triggerShakeImpactHaptic(
            intensity = intensity,
            strengthPercent = state.options.hapticStrength
        )
    }

    fun simulateShake() {
        shakeDetector.triggerSimulatedShake()
    }

    fun calibrateShakeSensor() {
        shakeDetector.calibrate()
        showToast("Motion sensor calibrated")
    }

    // --- SIREN & MEGAPHONE Mode ---
    fun selectSirenSubMode(subMode: SirenSubMode) {
        val prev = _uiState.value.sirenSubMode
        if (prev == SirenSubMode.POLICE && subMode != SirenSubMode.POLICE) {
            sirenEngine.stopPoliceSirenAudio()
        }
        if (prev == SirenSubMode.MEGAPHONE && subMode != SirenSubMode.MEGAPHONE) {
            sirenEngine.stopMegaphone()
        }
        _uiState.update { it.copy(sirenSubMode = subMode) }
        showToast(subMode.displayName)
    }

    fun togglePoliceSirenAudio() {
        sirenEngine.togglePoliceSirenAudio()
    }

    fun toggleMegaphone(onPermissionRequired: () -> Unit) {
        if (sirenEngine.megaphoneState.value.isEnabled) {
            sirenEngine.stopMegaphone()
            showToast("Megaphone OFF")
        } else {
            // Stop visualizer mic so megaphone owns AudioRecord cleanly
            audioEngine.forceStopMicrophone()
            if (!sirenEngine.hasMicPermission()) {
                onPermissionRequired()
            } else {
                sirenEngine.startMegaphone()
                showToast("Megaphone ON")
            }
        }
    }

    fun setMegaphoneNoiseSuppression(enabled: Boolean) {
        sirenEngine.setNoiseSuppression(enabled)
    }

    fun setMegaphoneAggressiveness(value: Int) {
        sirenEngine.setAggressiveness(value)
    }

    fun triggerSirenHardwarePulse(on: Boolean) {
        if (hardwareController.isSosActive) return
        val state = _uiState.value
        if (state.currentScreen != AppScreen.Siren) return
        if (state.torchEnabled && hardwareController.hasHardwareFlash) {
            hardwareController.setTorch(on)
        }
        if (on && (state.vibrationEnabled || state.options.vibrationEverywhere)) {
            hardwareController.vibratePulse(22L, 140)
        }
    }

    // --- SYNC / Party Room Mode & Nearby P2P Discovery ---
    fun selectSyncPattern(pattern: SyncPattern) = syncEngine.selectPattern(pattern)
    fun setSyncRoomName(name: String) = syncEngine.setRoomName(name)
    fun setSyncLedEnabled(enabled: Boolean) {
        syncEngine.setLedSyncEnabled(enabled)
        if (!enabled) hardwareController.forceTorchOff()
    }
    fun selectSyncLedMode(mode: SyncLedMode) {
        syncEngine.selectLedMode(mode)
        if (mode == SyncLedMode.OFF) hardwareController.forceTorchOff()
        hardwareController.vibratePulse(durationMs = 14L, amplitude = 95)
    }
    fun cycleSyncLedModeLive() {
        val next = syncEngine.cycleLedModeLive()
        if (next == SyncLedMode.OFF) hardwareController.forceTorchOff()
        hardwareController.vibratePulse(durationMs = 14L, amplitude = 100)
        showToast("Party LED: ${next.displayName}")
        resetControlsVisibility()
    }
    fun triggerPartyRoomFlashAll() {
        syncEngine.triggerPartyRoomFlashAll()
        showToast("FLASH ALL · ${syncEngine.state.value.connectedPeers} Device(s)")
        resetControlsVisibility()
    }
    fun onSyncStepHardwarePulse(step: Long, ledMode: SyncLedMode, ledEnabled: Boolean) {
        if (hardwareController.isSosActive) return
        val state = _uiState.value
        if (state.currentScreen != AppScreen.SyncLive) return

        if (ledEnabled && ledMode != SyncLedMode.OFF && hardwareController.hasHardwareFlash) {
            when (ledMode) {
                SyncLedMode.BEAT_PULSE -> hardwareController.pulseTorch(viewModelScope, 58L)
                SyncLedMode.STROBE_LOCK -> hardwareController.setTorch(step % 2L == 0L)
                SyncLedMode.DOUBLE_FLASH -> {
                    if (step % 2L == 0L) {
                        hardwareController.pulseDoubleTorch(viewModelScope)
                    }
                }
                SyncLedMode.OFF -> hardwareController.forceTorchOff()
            }
        } else {
            hardwareController.forceTorchOff()
        }

        if (state.vibrationEnabled || state.options.rhythmHapticsEnabled) {
            hardwareController.triggerStrobeRhythmHaptic(
                flashIndex = step,
                intensity = 0.85f,
                speedFactor = (0.35f + (state.sensitivity / 100f) * 1.65f),
                pattern = state.options.hapticPattern,
                strengthPercent = state.options.hapticStrength
            )
        }
    }
    fun onSyncDropBurstHit() {
        if (hardwareController.isSosActive) return
        if (_uiState.value.currentScreen != AppScreen.SyncLive) return
        if (syncEngine.state.value.ledSyncEnabled && hardwareController.hasHardwareFlash) {
            hardwareController.pulseTorch(viewModelScope, 130L)
        }
        hardwareController.triggerShakeImpactHaptic(
            intensity = 1f,
            strengthPercent = _uiState.value.options.hapticStrength
        )
    }
    fun setSyncPlayMusic(enabled: Boolean) = syncEngine.setPlayMusicOnStart(enabled)
    fun selectSyncTab(tab: SyncMethodTab) = syncEngine.selectMethodTab(tab)
    fun setSyncRoomCode(code: String) = syncEngine.setRoomCode(code)
    fun randomizeSyncRoomCode() = syncEngine.randomizeRoomCode()
    fun nudgeSyncPhase(deltaMs: Long) = syncEngine.nudgePhase(deltaMs)

    fun cycleSyncPatternLive() {
        syncEngine.cyclePatternLive()
        showToast("Sync Pattern: ${syncEngine.state.value.selectedPattern.displayName}")
        resetControlsVisibility()
    }

    fun startNearbyHost(onPermissionsRequired: () -> Unit) {
        if (!syncEngine.hasNearbyPermissions()) {
            onPermissionsRequired()
            return
        }
        syncEngine.startNearbyHosting()
        hardwareController.vibratePulse(durationMs = 18L, amplitude = 110)
    }

    fun startNearbyDiscover(onPermissionsRequired: () -> Unit) {
        if (!syncEngine.hasNearbyPermissions()) {
            onPermissionsRequired()
            return
        }
        syncEngine.startNearbyDiscovery()
        hardwareController.vibratePulse(durationMs = 18L, amplitude = 110)
    }

    fun connectToNearbyPeer(endpointId: String) {
        syncEngine.connectToNearbyPeer(endpointId)
        hardwareController.vibratePulse(durationMs = 18L, amplitude = 120)
    }

    fun stopNearbyP2p() {
        syncEngine.stopNearbyP2p()
        showToast("Nearby P2P disconnected")
    }

    fun onNearbyPermissionsResult(granted: Boolean, pendingAction: PendingNearbyAction) {
        if (!granted) {
            showToast("Nearby Bluetooth & Wi-Fi permissions are required for P2P Sync")
            return
        }
        when (pendingAction) {
            PendingNearbyAction.HOST -> syncEngine.startNearbyHosting()
            PendingNearbyAction.DISCOVER -> syncEngine.startNearbyDiscovery()
            PendingNearbyAction.START_SHOW -> startSyncShowInternal()
        }
    }

    private fun onRemoteSyncLiveChanged(shouldBeLive: Boolean) {
        viewModelScope.launch {
            val current = _uiState.value.currentScreen
            if (shouldBeLive && current == AppScreen.SyncSetup) {
                if (syncEngine.state.value.playMusicOnStart) {
                    audioEngine.playMusic()
                }
                navigateTo(AppScreen.SyncLive, fromOptionsReturn = AppScreen.Home)
                showToast("Synced with Host · Show Live!")
            } else if (!shouldBeLive && current == AppScreen.SyncLive &&
                syncEngine.state.value.nearbyRole == NearbyRole.JOIN
            ) {
                hardwareController.forceTorchOff()
                _uiState.update { it.copy(currentScreen = AppScreen.SyncSetup) }
                showToast("Host returned to Sync setup")
            }
        }
    }

    fun startSyncShow(onNearbyPermissionsRequired: () -> Unit) {
        val s = syncEngine.state.value
        if (s.methodTab == SyncMethodTab.NEARBY &&
            s.nearbyRole == NearbyRole.IDLE &&
            !syncEngine.hasNearbyPermissions()
        ) {
            onNearbyPermissionsRequired()
            return
        }
        startSyncShowInternal()
    }

    private fun startSyncShowInternal() {
        val shouldPlayMusic = syncEngine.state.value.playMusicOnStart
        syncEngine.startSyncSession {
            if (shouldPlayMusic) {
                audioEngine.playMusic()
            }
            navigateTo(AppScreen.SyncLive, fromOptionsReturn = AppScreen.Home)
        }
    }

    fun stopSyncShowBackToSetup() {
        syncEngine.stopLiveShowKeepNearby()
        hardwareController.forceTorchOff()
        _uiState.update { it.copy(currentScreen = AppScreen.SyncSetup) }
    }

    // --- Options Updates ---
    fun updateAudioInputMode(mode: AudioInputMode) {
        viewModelScope.launch {
            optionsRepository.updateOptions { it.copy(audioInputMode = mode) }
        }
    }

    fun updateMasterMicButton(enabled: Boolean) {
        if (!enabled) {
            audioEngine.forceStopMicrophone()
        }
        viewModelScope.launch {
            optionsRepository.updateOptions { it.copy(enableMicButtonInAllModes = enabled) }
        }
    }

    fun selectColorPaletteTheme(theme: ColorPaletteTheme) {
        val largePalette = _uiState.value.options.largePalette
        val fullColorIds = theme.catalog(largePalette).map { it.argb }.toSet()
        _uiState.update { state ->
            state.copy(
                options = state.options.copy(colorPaletteTheme = theme),
                paletteConfig = state.paletteConfig.copy(
                    theme = theme,
                    enabledColors = fullColorIds
                )
            )
        }
        hardwareController.vibratePulse(durationMs = 16L, amplitude = 100)
        viewModelScope.launch {
            optionsRepository.updateOptions { it.copy(colorPaletteTheme = theme) }
        }
        showToast("Color Palette: ${theme.displayName}")
    }

    fun updateBeatDetectionSensitivity(value: Int) {
        val clamped = value.coerceIn(1, 100)
        _uiState.update { state ->
            state.copy(options = state.options.copy(beatDetectionSensitivity = clamped))
        }
        audioEngine.setBeatCalibration(
            sensitivityPercent = clamped,
            bassTreblePercent = _uiState.value.options.bassTrebleBalance
        )
        viewModelScope.launch {
            optionsRepository.updateOptions { it.copy(beatDetectionSensitivity = clamped) }
        }
    }

    fun updateMicInputSensitivity(value: Int, resetControlsTimer: Boolean = false) {
        val clamped = value.coerceIn(1, 100)
        _uiState.update { state ->
            state.copy(options = state.options.copy(micInputSensitivity = clamped))
        }
        audioEngine.setMicInputSensitivity(clamped)
        viewModelScope.launch {
            optionsRepository.updateOptions { it.copy(micInputSensitivity = clamped) }
        }
        if (resetControlsTimer) {
            resetControlsVisibility()
        }
    }

    fun selectMicEnvironmentPreset(label: String, value: Int) {
        updateMicInputSensitivity(value, resetControlsTimer = false)
        hardwareController.vibratePulse(durationMs = 14L, amplitude = 95)
        showToast("Mic Sensitivity: $label ($value%)")
    }

    fun updateBassTrebleBalance(value: Int) {
        val clamped = value.coerceIn(0, 100)
        _uiState.update { state ->
            state.copy(options = state.options.copy(bassTrebleBalance = clamped))
        }
        audioEngine.setBeatCalibration(
            sensitivityPercent = _uiState.value.options.beatDetectionSensitivity,
            bassTreblePercent = clamped
        )
        viewModelScope.launch {
            optionsRepository.updateOptions { it.copy(bassTrebleBalance = clamped) }
        }
    }

    fun toggleStrobeMultiColor() {
        setStrobeMultiColor(!_uiState.value.options.strobeMultiColor)
    }

    fun setStrobeMultiColor(enabled: Boolean) {
        _uiState.update { state ->
            state.copy(options = state.options.copy(strobeMultiColor = enabled))
        }
        hardwareController.vibratePulse(durationMs = 14L, amplitude = 95)
        viewModelScope.launch {
            optionsRepository.updateOptions { it.copy(strobeMultiColor = enabled) }
        }
        showToast(
            if (enabled) "Strobe: Multi-Color Random Flash"
            else "Strobe: Single-Color Flash"
        )
        resetControlsVisibility()
    }

    fun toggleStrobeAutoBpmSync(onMicPermissionRequired: () -> Unit) {
        val state = _uiState.value
        val currentlyAutoSync = state.options.strobeAutoBpmSync
        val micRunning = audioEngine.isMicActive.value

        if (!currentlyAutoSync || !micRunning) {
            _uiState.update { s ->
                s.copy(
                    options = s.options.copy(
                        strobeAutoBpmSync = true,
                        enableMicButtonInAllModes = true
                    )
                )
            }
            viewModelScope.launch {
                optionsRepository.updateOptions {
                    it.copy(
                        strobeAutoBpmSync = true,
                        enableMicButtonInAllModes = true
                    )
                }
            }
            hardwareController.vibratePulse(durationMs = 16L, amplitude = 110)

            if (!audioEngine.hasMicPermission()) {
                onMicPermissionRequired()
            } else {
                audioEngine.setMicOverride(true)
                showToast("Mic Auto-BPM Sync ON · Listening…")
            }
        } else {
            _uiState.update { s ->
                s.copy(options = s.options.copy(strobeAutoBpmSync = false))
            }
            viewModelScope.launch {
                optionsRepository.updateOptions { it.copy(strobeAutoBpmSync = false) }
            }
            hardwareController.vibratePulse(durationMs = 14L, amplitude = 90)
            showToast("Mic Auto-BPM Sync OFF · Manual Speed")
        }
        resetControlsVisibility()
    }

    fun setStrobeAutoBpmSync(enabled: Boolean) {
        _uiState.update { s ->
            s.copy(options = s.options.copy(strobeAutoBpmSync = enabled))
        }
        viewModelScope.launch {
            optionsRepository.updateOptions { it.copy(strobeAutoBpmSync = enabled) }
        }
    }

    fun selectStrobeBpmSubdivision(subdivision: StrobeBpmSubdivision) {
        _uiState.update { s ->
            s.copy(options = s.options.copy(strobeBpmSubdivision = subdivision))
        }
        hardwareController.vibratePulse(durationMs = 14L, amplitude = 95)
        viewModelScope.launch {
            optionsRepository.updateOptions { it.copy(strobeBpmSubdivision = subdivision) }
        }
    }

    fun cycleStrobeBpmSubdivision() {
        val next = _uiState.value.options.strobeBpmSubdivision.next()
        selectStrobeBpmSubdivision(next)
        showToast("Strobe BPM Rate: ${next.shortLabel} (${next.displayName})")
        resetControlsVisibility()
    }

    // --- High-Intensity DJ Soundboard ---
    fun triggerSoundboardEffect(effect: SoundboardEffect, forceLoopToggle: Boolean = false) {
        if (hardwareController.isSosActive) return
        val started = soundboardEngine.triggerEffect(effect, forceLoopToggle = forceLoopToggle)
        val strengthScale = _uiState.value.options.hapticStrength / 100f
        if (started) {
            val amp = (90 + (effect.hapticStrength * 155f * strengthScale).toInt()).coerceIn(70, 255)
            hardwareController.vibratePulse(durationMs = 28L, amplitude = amp)
            if (soundboardEngine.state.value.flashSyncEnabled &&
                hardwareController.hasHardwareFlash &&
                !hardwareController.isFlashlightFrequencyStrobeRunning
            ) {
                hardwareController.pulseTorch(viewModelScope, effect.torchPulseMs)
            }
            if (forceLoopToggle || soundboardEngine.state.value.loopModeEnabled) {
                showToast("Looping: ${effect.title}")
            }
        } else {
            hardwareController.vibratePulse(durationMs = 14L, amplitude = 85)
            showToast("Stopped: ${effect.title}")
        }
    }

    fun stopAllSoundboardEffects() {
        soundboardEngine.stopAll()
        hardwareController.vibratePulse(durationMs = 16L, amplitude = 100)
        showToast("Soundboard Stopped")
    }

    fun setSoundboardVolume(volume: Float) {
        soundboardEngine.setMasterVolume(volume)
    }

    fun toggleSoundboardLoopMode() {
        val next = !soundboardEngine.state.value.loopModeEnabled
        soundboardEngine.setLoopModeEnabled(next)
        hardwareController.vibratePulse(durationMs = 14L, amplitude = 95)
        showToast(if (next) "Soundboard Loop Mode ON" else "Soundboard 1-Shot Mode")
    }

    fun toggleSoundboardFlashSync() {
        val next = !soundboardEngine.state.value.flashSyncEnabled
        soundboardEngine.setFlashSyncEnabled(next)
        hardwareController.vibratePulse(durationMs = 14L, amplitude = 95)
        showToast(if (next) "SFX Flash & LED Sync ON" else "SFX Flash & LED Sync OFF")
    }

    // --- Emergency SOS LED Flashlight Override ---
    fun activateSosEmergency() {
        if (hardwareController.isSosActive) return
        voiceCommandEngine.stopListening()
        sirenEngine.stopAll()
        soundboardEngine.stopAll()
        _uiState.update {
            it.copy(
                showColorModal = false,
                showPresetMenu = false,
                showShapeMenu = false,
                showSoundboardSheet = false
            )
        }
        hardwareController.startSosEmergency(
            scope = viewModelScope,
            screenBeaconEnabled = true,
            shouldVibrateOnPulse = {
                val s = _uiState.value
                s.vibrationEnabled || s.options.rhythmHapticsEnabled
            }
        )
    }

    fun stopSosEmergency() {
        if (!hardwareController.isSosActive) return
        hardwareController.stopSosEmergency()
        hardwareController.vibratePulse(durationMs = 18L, amplitude = 115)
        showToast("SOS Emergency Stopped · Resumed")
        resetControlsVisibility()
    }

    fun toggleSosScreenBeacon() {
        val next = !hardwareController.sosState.value.screenBeaconEnabled
        hardwareController.setSosScreenBeacon(next)
        hardwareController.vibratePulse(durationMs = 14L, amplitude = 95)
    }

    fun updateOption(transform: (DiscoOptions) -> DiscoOptions) {
        viewModelScope.launch {
            optionsRepository.updateOptions(transform)
        }
    }

    fun showToast(message: String) {
        toastJob?.cancel()
        _uiState.update { it.copy(toastMessage = message) }
        toastJob = viewModelScope.launch {
            delay(2000L)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceCommandEngine.destroy()
        soundboardEngine.release()
        cleanupActiveHardware(stopMusic = true)
        hardwareController.release()
        audioEngine.release()
    }
}
