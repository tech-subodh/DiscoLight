package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.discoDataStore: DataStore<Preferences> by preferencesDataStore(name = "disco_lights_prefs")

class OptionsRepository(private val context: Context) {

    private object Keys {
        val AUDIO_INPUT_MODE = stringPreferencesKey("audio_input_mode")
        val ENABLE_MIC_BUTTON = booleanPreferencesKey("enable_mic_button_in_all_modes")
        val LOW_BRIGHTNESS = booleanPreferencesKey("low_brightness")
        val ROTATE_SCREEN = booleanPreferencesKey("rotate_screen")
        val HIDE_NAV_BUTTONS = booleanPreferencesKey("hide_nav_buttons")
        val INVISIBLE_BUTTONS = booleanPreferencesKey("invisible_buttons")
        val SCREEN_LOCK_BUTTON = booleanPreferencesKey("screen_lock_button")
        val PLAYER_CONTROL_BUTTONS = booleanPreferencesKey("player_control_buttons")
        val KEEP_SCREEN_AWAKE = booleanPreferencesKey("keep_screen_awake")
        val VIBRATION_EVERYWHERE = booleanPreferencesKey("vibration_everywhere")
        val RHYTHM_HAPTICS_ENABLED = booleanPreferencesKey("rhythm_haptics_enabled")
        val HAPTIC_SYNC_MODE = stringPreferencesKey("haptic_sync_mode")
        val HAPTIC_PATTERN = stringPreferencesKey("haptic_pattern")
        val HAPTIC_STRENGTH = intPreferencesKey("haptic_strength")
        val BEAT_DETECTION_SENSITIVITY = intPreferencesKey("beat_detection_sensitivity")
        val MIC_INPUT_SENSITIVITY = intPreferencesKey("mic_input_sensitivity")
        val BASS_TREBLE_BALANCE = intPreferencesKey("bass_treble_balance")
        val COLOR_PALETTE_THEME = stringPreferencesKey("color_palette_theme")
        val STROBE_MULTI_COLOR = booleanPreferencesKey("strobe_multi_color")
        val STROBE_AUTO_BPM_SYNC = booleanPreferencesKey("strobe_auto_bpm_sync")
        val STROBE_BPM_SUBDIVISION = stringPreferencesKey("strobe_bpm_subdivision")
        val VISUALIZER_SHAPE = stringPreferencesKey("visualizer_shape")
        val LARGE_PALETTE = booleanPreferencesKey("large_palette")
        val SENSITIVITY = intPreferencesKey("sensitivity")
    }

    private val safePreferencesFlow: Flow<Preferences> = context.discoDataStore.data.catch { err ->
        if (err is IOException) {
            emit(emptyPreferences())
        } else {
            throw err
        }
    }

    val optionsFlow: Flow<DiscoOptions> = safePreferencesFlow.map { prefs ->
        val inputName = prefs[Keys.AUDIO_INPUT_MODE]
        val parsedInput = AudioInputMode.entries.firstOrNull { it.name == inputName }
            ?: AudioInputMode.MUSIC_PLAYER
        val patternName = prefs[Keys.HAPTIC_PATTERN]
        val parsedPattern = HapticPattern.entries.firstOrNull { it.name == patternName }
            ?: HapticPattern.CLUB_GROOVE
        val syncModeName = prefs[Keys.HAPTIC_SYNC_MODE]
        val parsedSyncMode = HapticSyncMode.entries.firstOrNull { it.name == syncModeName }
            ?: HapticSyncMode.AUTO_RHYTHM
        val paletteThemeName = prefs[Keys.COLOR_PALETTE_THEME]
        val parsedPaletteTheme = ColorPaletteTheme.entries.firstOrNull { it.name == paletteThemeName }
            ?: ColorPaletteTheme.NEON_DISCO
        val bpmSubdivisionName = prefs[Keys.STROBE_BPM_SUBDIVISION]
        val parsedBpmSubdivision = StrobeBpmSubdivision.entries.firstOrNull { it.name == bpmSubdivisionName }
            ?: StrobeBpmSubdivision.ONE_X
        val shapeName = prefs[Keys.VISUALIZER_SHAPE]
        val parsedShape = VisualizerShape.entries.firstOrNull { it.name == shapeName }
            ?: VisualizerShape.DEFAULT
        val rhythmHaptics = prefs[Keys.RHYTHM_HAPTICS_ENABLED]
            ?: prefs[Keys.VIBRATION_EVERYWHERE]
            ?: false
        DiscoOptions(
            audioInputMode = parsedInput,
            enableMicButtonInAllModes = prefs[Keys.ENABLE_MIC_BUTTON] ?: true,
            lowBrightness = prefs[Keys.LOW_BRIGHTNESS] ?: false,
            rotateScreen = prefs[Keys.ROTATE_SCREEN] ?: true,
            hideNavButtons = prefs[Keys.HIDE_NAV_BUTTONS] ?: true,
            invisibleButtons = prefs[Keys.INVISIBLE_BUTTONS] ?: false,
            screenLockButton = prefs[Keys.SCREEN_LOCK_BUTTON] ?: true,
            playerControlButtons = prefs[Keys.PLAYER_CONTROL_BUTTONS] ?: true,
            keepScreenAwake = prefs[Keys.KEEP_SCREEN_AWAKE] ?: true,
            vibrationEverywhere = rhythmHaptics,
            rhythmHapticsEnabled = rhythmHaptics,
            hapticSyncMode = parsedSyncMode,
            hapticPattern = parsedPattern,
            hapticStrength = (prefs[Keys.HAPTIC_STRENGTH] ?: 80).coerceIn(20, 100),
            beatDetectionSensitivity = (prefs[Keys.BEAT_DETECTION_SENSITIVITY] ?: 55).coerceIn(1, 100),
            micInputSensitivity = (prefs[Keys.MIC_INPUT_SENSITIVITY] ?: 55).coerceIn(1, 100),
            bassTrebleBalance = (prefs[Keys.BASS_TREBLE_BALANCE] ?: 25).coerceIn(0, 100),
            colorPaletteTheme = parsedPaletteTheme,
            strobeMultiColor = prefs[Keys.STROBE_MULTI_COLOR] ?: true,
            strobeAutoBpmSync = prefs[Keys.STROBE_AUTO_BPM_SYNC] ?: true,
            strobeBpmSubdivision = parsedBpmSubdivision,
            visualizerShape = parsedShape,
            largePalette = prefs[Keys.LARGE_PALETTE] ?: false
        )
    }

    val sensitivityFlow: Flow<Int> = safePreferencesFlow.map { prefs ->
        (prefs[Keys.SENSITIVITY] ?: 50).coerceIn(1, 100)
    }

    suspend fun updateOptions(transform: (DiscoOptions) -> DiscoOptions) {
        context.discoDataStore.edit { prefs ->
            val currentInput = AudioInputMode.entries.firstOrNull {
                it.name == prefs[Keys.AUDIO_INPUT_MODE]
            } ?: AudioInputMode.MUSIC_PLAYER
            val currentPattern = HapticPattern.entries.firstOrNull {
                it.name == prefs[Keys.HAPTIC_PATTERN]
            } ?: HapticPattern.CLUB_GROOVE
            val currentSyncMode = HapticSyncMode.entries.firstOrNull {
                it.name == prefs[Keys.HAPTIC_SYNC_MODE]
            } ?: HapticSyncMode.AUTO_RHYTHM
            val currentPaletteTheme = ColorPaletteTheme.entries.firstOrNull {
                it.name == prefs[Keys.COLOR_PALETTE_THEME]
            } ?: ColorPaletteTheme.NEON_DISCO
            val currentBpmSubdivision = StrobeBpmSubdivision.entries.firstOrNull {
                it.name == prefs[Keys.STROBE_BPM_SUBDIVISION]
            } ?: StrobeBpmSubdivision.ONE_X
            val currentShape = VisualizerShape.entries.firstOrNull {
                it.name == prefs[Keys.VISUALIZER_SHAPE]
            } ?: VisualizerShape.DEFAULT
            val currentRhythmHaptics = prefs[Keys.RHYTHM_HAPTICS_ENABLED]
                ?: prefs[Keys.VIBRATION_EVERYWHERE]
                ?: false
            val current = DiscoOptions(
                audioInputMode = currentInput,
                enableMicButtonInAllModes = prefs[Keys.ENABLE_MIC_BUTTON] ?: true,
                lowBrightness = prefs[Keys.LOW_BRIGHTNESS] ?: false,
                rotateScreen = prefs[Keys.ROTATE_SCREEN] ?: true,
                hideNavButtons = prefs[Keys.HIDE_NAV_BUTTONS] ?: true,
                invisibleButtons = prefs[Keys.INVISIBLE_BUTTONS] ?: false,
                screenLockButton = prefs[Keys.SCREEN_LOCK_BUTTON] ?: true,
                playerControlButtons = prefs[Keys.PLAYER_CONTROL_BUTTONS] ?: true,
                keepScreenAwake = prefs[Keys.KEEP_SCREEN_AWAKE] ?: true,
                vibrationEverywhere = currentRhythmHaptics,
                rhythmHapticsEnabled = currentRhythmHaptics,
                hapticSyncMode = currentSyncMode,
                hapticPattern = currentPattern,
                hapticStrength = (prefs[Keys.HAPTIC_STRENGTH] ?: 80).coerceIn(20, 100),
                beatDetectionSensitivity = (prefs[Keys.BEAT_DETECTION_SENSITIVITY] ?: 55).coerceIn(1, 100),
                micInputSensitivity = (prefs[Keys.MIC_INPUT_SENSITIVITY] ?: 55).coerceIn(1, 100),
                bassTrebleBalance = (prefs[Keys.BASS_TREBLE_BALANCE] ?: 25).coerceIn(0, 100),
                colorPaletteTheme = currentPaletteTheme,
                strobeMultiColor = prefs[Keys.STROBE_MULTI_COLOR] ?: true,
                strobeAutoBpmSync = prefs[Keys.STROBE_AUTO_BPM_SYNC] ?: true,
                strobeBpmSubdivision = currentBpmSubdivision,
                visualizerShape = currentShape,
                largePalette = prefs[Keys.LARGE_PALETTE] ?: false
            )
            val updated = transform(current)
            prefs[Keys.AUDIO_INPUT_MODE] = updated.audioInputMode.name
            prefs[Keys.ENABLE_MIC_BUTTON] = updated.enableMicButtonInAllModes
            prefs[Keys.LOW_BRIGHTNESS] = updated.lowBrightness
            prefs[Keys.ROTATE_SCREEN] = updated.rotateScreen
            prefs[Keys.HIDE_NAV_BUTTONS] = updated.hideNavButtons
            prefs[Keys.INVISIBLE_BUTTONS] = updated.invisibleButtons
            prefs[Keys.SCREEN_LOCK_BUTTON] = updated.screenLockButton
            prefs[Keys.PLAYER_CONTROL_BUTTONS] = updated.playerControlButtons
            prefs[Keys.KEEP_SCREEN_AWAKE] = updated.keepScreenAwake
            prefs[Keys.VIBRATION_EVERYWHERE] = updated.rhythmHapticsEnabled
            prefs[Keys.RHYTHM_HAPTICS_ENABLED] = updated.rhythmHapticsEnabled
            prefs[Keys.HAPTIC_SYNC_MODE] = updated.hapticSyncMode.name
            prefs[Keys.HAPTIC_PATTERN] = updated.hapticPattern.name
            prefs[Keys.HAPTIC_STRENGTH] = updated.hapticStrength.coerceIn(20, 100)
            prefs[Keys.BEAT_DETECTION_SENSITIVITY] = updated.beatDetectionSensitivity.coerceIn(1, 100)
            prefs[Keys.MIC_INPUT_SENSITIVITY] = updated.micInputSensitivity.coerceIn(1, 100)
            prefs[Keys.BASS_TREBLE_BALANCE] = updated.bassTrebleBalance.coerceIn(0, 100)
            prefs[Keys.COLOR_PALETTE_THEME] = updated.colorPaletteTheme.name
            prefs[Keys.STROBE_MULTI_COLOR] = updated.strobeMultiColor
            prefs[Keys.STROBE_AUTO_BPM_SYNC] = updated.strobeAutoBpmSync
            prefs[Keys.STROBE_BPM_SUBDIVISION] = updated.strobeBpmSubdivision.name
            prefs[Keys.VISUALIZER_SHAPE] = updated.visualizerShape.name
            prefs[Keys.LARGE_PALETTE] = updated.largePalette
        }
    }

    suspend fun saveSensitivity(value: Int) {
        context.discoDataStore.edit { prefs ->
            prefs[Keys.SENSITIVITY] = value.coerceIn(1, 100)
        }
    }
}
