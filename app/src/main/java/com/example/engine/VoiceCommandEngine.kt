package com.example.engine

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.example.data.DiscoMode
import com.example.data.PresetLightPattern
import com.example.data.SirenSubMode
import com.example.data.SoundboardEffect
import com.example.data.SpecialFxSubMode
import com.example.data.VisualizerShape
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

sealed interface VoiceCommandAction {
    data class OpenMode(val mode: DiscoMode) : VoiceCommandAction
    data class OpenPreset(val preset: PresetLightPattern) : VoiceCommandAction
    data class SetVisualizerShape(val shape: VisualizerShape) : VoiceCommandAction
    data class OpenSpecialFx(val subMode: SpecialFxSubMode) : VoiceCommandAction
    data class OpenSirenSubMode(val subMode: SirenSubMode) : VoiceCommandAction
    data object NextMode : VoiceCommandAction
    data object PreviousMode : VoiceCommandAction
    data object GoHome : VoiceCommandAction
    data class SetTorch(val enabled: Boolean?) : VoiceCommandAction
    data class SetMusicPlaying(val play: Boolean?) : VoiceCommandAction
    data class SetVibration(val enabled: Boolean?) : VoiceCommandAction
    data class SetSos(val enabled: Boolean?) : VoiceCommandAction
    data class PlaySoundEffect(val effect: SoundboardEffect) : VoiceCommandAction
}

data class VoiceRecognitionState(
    val isListening: Boolean = false,
    val partialTranscript: String = "",
    val voiceLevel: Float = 0f,
    val isSupported: Boolean = true
)

class VoiceCommandEngine(
    private val context: Context,
    private val onCommandRecognized: (rawTranscript: String, action: VoiceCommandAction?) -> Unit,
    private val onSessionFinished: (errorMessage: String?) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null

    private val _state = MutableStateFlow(
        VoiceRecognitionState(isSupported = SpeechRecognizer.isRecognitionAvailable(context))
    )
    val state: StateFlow<VoiceRecognitionState> = _state.asStateFlow()

    fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun startListening(): Boolean {
        if (!hasMicPermission()) return false
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _state.value = _state.value.copy(isSupported = false, isListening = false)
            onSessionFinished("Speech recognition unavailable on this device")
            return false
        }

        mainHandler.post {
            try {
                destroyInternal()
                val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
                speechRecognizer = recognizer
                recognizer.setRecognitionListener(createListener())

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                }

                _state.value = VoiceRecognitionState(
                    isListening = true,
                    partialTranscript = "",
                    voiceLevel = 0f,
                    isSupported = true
                )
                recognizer.startListening(intent)
            } catch (_: Exception) {
                _state.value = _state.value.copy(isListening = false, voiceLevel = 0f)
                onSessionFinished("Unable to start voice recognition")
            }
        }
        return true
    }

    fun stopListening() {
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
            } catch (_: Exception) {
            }
            _state.value = _state.value.copy(
                isListening = false,
                partialTranscript = "",
                voiceLevel = 0f
            )
        }
    }

    fun destroy() {
        mainHandler.post {
            destroyInternal()
            _state.value = _state.value.copy(
                isListening = false,
                partialTranscript = "",
                voiceLevel = 0f
            )
        }
    }

    private fun destroyInternal() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }

    private fun createListener(): RecognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _state.value = _state.value.copy(isListening = true)
        }

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            _state.value = _state.value.copy(voiceLevel = normalized)
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _state.value = _state.value.copy(voiceLevel = 0f)
        }

        override fun onError(error: Int) {
            _state.value = _state.value.copy(
                isListening = false,
                partialTranscript = "",
                voiceLevel = 0f
            )
            val msg = when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No voice command heard"
                SpeechRecognizer.ERROR_AUDIO -> "Microphone busy"
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech service network error"
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
                SpeechRecognizer.ERROR_CLIENT -> null
                else -> "Could not recognize command"
            }
            onSessionFinished(msg)
        }

        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            _state.value = _state.value.copy(
                isListening = false,
                partialTranscript = "",
                voiceLevel = 0f
            )

            if (matches.isEmpty()) {
                onSessionFinished("No voice command heard")
                return
            }

            // Pick the first candidate that maps to a valid command, or fallback to best transcript
            for (candidate in matches) {
                val parsed = parseVoiceCommand(candidate)
                if (parsed != null) {
                    onCommandRecognized(candidate, parsed)
                    onSessionFinished(null)
                    return
                }
            }
            onCommandRecognized(matches.first(), null)
            onSessionFinished(null)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
            if (partial.isNotBlank()) {
                _state.value = _state.value.copy(partialTranscript = partial)
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    companion object {
        /**
         * Parses natural voice commands such as "Hey Disco, enable Strobe",
         * "Switch to Disco Ball", "Turn on Police Siren", or "Next mode".
         */
        fun parseVoiceCommand(rawTranscript: String): VoiceCommandAction? {
            val normalized = rawTranscript
                .lowercase(Locale.US)
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()

            if (normalized.isBlank()) return null

            // Strip optional wake words & filler verbs
            val cleaned = normalized
                .removePrefix("hey disco ")
                .removePrefix("ok disco ")
                .removePrefix("okay disco ")
                .removePrefix("disco ")
                .replace(Regex("\\b(please|mode|lights|light|effect|effects)\\b"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()

            val text = cleaned.ifBlank { normalized }

            // Emergency SOS LED override (highest priority)
            if (text.contains("sos") || text.contains("s o s") || text.contains("mayday") || text.contains("distress")) {
                val desired = when {
                    text.contains("off") || text.contains("stop") || text.contains("cancel") || text.contains("disable") -> false
                    text.contains("on") || text.contains("start") || text.contains("enable") || text.contains("activate") -> true
                    else -> null
                }
                return VoiceCommandAction.SetSos(desired)
            }

            // Rear camera LED flashlight / torch control (checked before Strobe mode so "flashlight strobe" controls the LED)
            if (text.contains("flashlight") || text.contains("torch")) {
                val state = when {
                    text.contains("off") || text.contains("disable") || text.contains("stop") -> false
                    text.contains("on") || text.contains("enable") || text.contains("start") -> true
                    else -> null
                }
                return VoiceCommandAction.SetTorch(state)
            }

            // Direct Soundboard SFX triggers
            when {
                text.contains("air horn") || text.contains("airhorn") ->
                    return VoiceCommandAction.PlaySoundEffect(SoundboardEffect.AIR_HORN)

                text.contains("clapping") || text.contains("applause") || text.contains("clap") ->
                    return VoiceCommandAction.PlaySoundEffect(SoundboardEffect.CLAPPING)

                text.contains("crowd cheer") || text.contains("cheer") ->
                    return VoiceCommandAction.PlaySoundEffect(SoundboardEffect.CROWD_CHEER)

                text.contains("bass drop") ->
                    return VoiceCommandAction.PlaySoundEffect(SoundboardEffect.BASS_DROP)

                text.contains("laser zap") || text.contains("pew") ->
                    return VoiceCommandAction.PlaySoundEffect(SoundboardEffect.LASER_ZAP)

                text.contains("dj scratch") || text.contains("scratch") ->
                    return VoiceCommandAction.PlaySoundEffect(SoundboardEffect.DJ_SCRATCH)

                text.contains("klaxon") || text.contains("warning horn") ->
                    return VoiceCommandAction.PlaySoundEffect(SoundboardEffect.ALARM_KLAXON)

                text.contains("party whistle") || text.contains("rave whistle") || text.contains("whistle") ->
                    return VoiceCommandAction.PlaySoundEffect(SoundboardEffect.PARTY_WHISTLE)

                text.contains("drum roll") || text.contains("drumroll") ->
                    return VoiceCommandAction.PlaySoundEffect(SoundboardEffect.DRUM_ROLL)

                text.contains("soundboard") || text.contains("sound board") || text.contains("sfx") ->
                    return VoiceCommandAction.OpenMode(DiscoMode.SOUNDBOARD)
            }

            // Visualizer Shape switcher commands (checked before presets so "circle wave" / "mirror wave" match accurately)
            when {
                text.contains("circle wave") || text.contains("circular wave") ->
                    return VoiceCommandAction.SetVisualizerShape(VisualizerShape.CIRCLE_WAVE)

                text.contains("vertical bar") || text.contains("bars shape") ->
                    return VoiceCommandAction.SetVisualizerShape(VisualizerShape.VERTICAL_BARS)

                text.contains("particle burst") || text.contains("particles") ->
                    return VoiceCommandAction.SetVisualizerShape(VisualizerShape.PARTICLE_BURST)

                text.contains("mirror wave") || text.contains("waveform shape") ->
                    return VoiceCommandAction.SetVisualizerShape(VisualizerShape.MIRROR_WAVE)

                text.contains("prism ring") || text.contains("prism shape") || text.contains("hexagon") ->
                    return VoiceCommandAction.SetVisualizerShape(VisualizerShape.PRISM_RINGS)

                text.contains("default shape") || text.contains("mode default") || text.contains("reset shape") ->
                    return VoiceCommandAction.SetVisualizerShape(VisualizerShape.DEFAULT)
            }

            // Direct Special FX sub-modes (check before generic modes)
            when {
                text.contains("starfield") || text.contains("star field") || text.contains("stars") ->
                    return VoiceCommandAction.OpenSpecialFx(SpecialFxSubMode.STARFIELD)

                text.contains("fractal") || text.contains("tunnel") ->
                    return VoiceCommandAction.OpenSpecialFx(SpecialFxSubMode.FRACTAL_TUNNEL)

                (text.contains("disco ball") || text.contains("mirror ball")) &&
                    (text.contains("mono") || text.contains("silver") || text.contains("white")) ->
                    return VoiceCommandAction.OpenSpecialFx(SpecialFxSubMode.DISCO_BALL_MONO)

                text.contains("disco ball") || text.contains("mirror ball") ->
                    return VoiceCommandAction.OpenSpecialFx(SpecialFxSubMode.DISCO_BALL_COLOR)

                text.contains("laser") ->
                    return VoiceCommandAction.OpenSpecialFx(SpecialFxSubMode.LASERS)

                text.contains("firework") ->
                    return VoiceCommandAction.OpenSpecialFx(SpecialFxSubMode.FIREWORKS)
            }

            // Preset Light Patterns (check explicit preset names before Siren/generic modes)
            when {
                text.contains("police") && (text.contains("preset") || text.contains("scene")) ->
                    return VoiceCommandAction.OpenPreset(PresetLightPattern.POLICE)

                text.contains("fire") && (text.contains("preset") || text.contains("scene")) ->
                    return VoiceCommandAction.OpenPreset(PresetLightPattern.FIRE)

                text.contains("sunset") ->
                    return VoiceCommandAction.OpenPreset(PresetLightPattern.SUNSET)

                text.contains("neon pulse") || text.contains("neon") ->
                    return VoiceCommandAction.OpenPreset(PresetLightPattern.NEON_PULSE)

                text.contains("aurora") || text.contains("northern") ->
                    return VoiceCommandAction.OpenPreset(PresetLightPattern.AURORA)

                text.contains("ocean") || text.contains("wave") ->
                    return VoiceCommandAction.OpenPreset(PresetLightPattern.OCEAN_WAVE)

                text.contains("cyber strobe") || text.contains("cyber") ->
                    return VoiceCommandAction.OpenPreset(PresetLightPattern.CYBER_STROBE)

                text.contains("candle") ->
                    return VoiceCommandAction.OpenPreset(PresetLightPattern.CANDLELIGHT)

                text.contains("preset") || text.contains("presets") ->
                    return VoiceCommandAction.OpenMode(DiscoMode.PRESETS)
            }

            // Direct Siren sub-modes
            when {
                text.contains("police") ->
                    return VoiceCommandAction.OpenSirenSubMode(SirenSubMode.POLICE)

                text.contains("emergency") ->
                    return VoiceCommandAction.OpenSirenSubMode(SirenSubMode.EMERGENCY)

                text.contains("warning") || text.contains("hazard") ->
                    return VoiceCommandAction.OpenSirenSubMode(SirenSubMode.WARNING)

                text.contains("biohazard") || text.contains("bio hazard") ->
                    return VoiceCommandAction.OpenSirenSubMode(SirenSubMode.BIOHAZARD)

                text.contains("campfire") || text.contains("fire") ->
                    return VoiceCommandAction.OpenSirenSubMode(SirenSubMode.FIRE)

                text.contains("megaphone") || text.contains("mega phone") ->
                    return VoiceCommandAction.OpenSirenSubMode(SirenSubMode.MEGAPHONE)
            }

            // Core dashboard modes
            when {
                text.contains("mic shape") || text.contains("mic visualizer") || text.contains("music visualizer") ->
                    return VoiceCommandAction.OpenMode(DiscoMode.MIC_VISUALIZER)

                text.contains("pattern") || text.contains("editor") || text.contains("custom") ||
                    text.contains("record") ->
                    return VoiceCommandAction.OpenMode(DiscoMode.PATTERN_EDITOR)

                text.contains("party room") || text.contains("join room") || text.contains("create room") ->
                    return VoiceCommandAction.OpenMode(DiscoMode.SYNC)

                text.contains("party") || text.contains("confetti") || text.contains("crystal bulb") ||
                    text.contains("string") || text.contains("balloon") ->
                    return VoiceCommandAction.OpenMode(DiscoMode.PARTY_LIGHT)

                text.contains("dj") || text.contains("club rig") || text.contains("moving head") ||
                    text.contains("dual deck") || text.contains("turntable") || text.contains("stage") ->
                    return VoiceCommandAction.OpenMode(DiscoMode.DJ_LIGHT)

                text.contains("strobe") || text.contains("color flash") || text.contains("flash") && !text.contains("flashlight") ->
                    return VoiceCommandAction.OpenMode(DiscoMode.STROBE)

                text.contains("rainbow") ->
                    return VoiceCommandAction.OpenMode(DiscoMode.RAINBOW)

                text.contains("eclipse") || text.contains("pulse") ->
                    return VoiceCommandAction.OpenMode(DiscoMode.ECLIPSE)

                text.contains("special") || text.contains("fx") ->
                    return VoiceCommandAction.OpenMode(DiscoMode.SPECIAL_FX)

                text.contains("rave") || text.contains("beams") ->
                    return VoiceCommandAction.OpenMode(DiscoMode.RAVE)

                text.contains("spectrum") || text.contains("equalizer") ->
                    return VoiceCommandAction.OpenMode(DiscoMode.SPECTRUM)

                text.contains("grad") || text.contains("spiral") ->
                    return VoiceCommandAction.OpenMode(DiscoMode.GRAD)

                text.contains("tile") || text.contains("grid") || text.contains("cube") ->
                    return VoiceCommandAction.OpenMode(DiscoMode.TILES)

                text.contains("shake") ->
                    return VoiceCommandAction.OpenMode(DiscoMode.SHAKE)

                text.contains("sync") ->
                    return VoiceCommandAction.OpenMode(DiscoMode.SYNC)

                text.contains("siren") || text.contains("alarm") ->
                    return VoiceCommandAction.OpenMode(DiscoMode.SIREN)

                text.contains("option") || text.contains("setting") ->
                    return VoiceCommandAction.OpenMode(DiscoMode.OPTIONS)
            }

            // Quick utility commands
            when {
                text.contains("next") -> return VoiceCommandAction.NextMode
                text.contains("previous") || text.contains("prev") -> return VoiceCommandAction.PreviousMode
                text.contains("home") || text.contains("menu") -> return VoiceCommandAction.GoHome
                text.contains("vibration") || text.contains("vibrate") || text.contains("haptic") -> {
                    val state = when {
                        text.contains("off") || text.contains("disable") || text.contains("stop") -> false
                        text.contains("on") || text.contains("enable") || text.contains("start") -> true
                        else -> null
                    }
                    return VoiceCommandAction.SetVibration(state)
                }
                text.contains("music") || text.contains("play") || text.contains("pause") -> {
                    val play = when {
                        text.contains("pause") || text.contains("stop") || text.contains("off") -> false
                        text.contains("play") || text.contains("start") || text.contains("resume") -> true
                        else -> null
                    }
                    return VoiceCommandAction.SetMusicPlaying(play)
                }
            }

            return null
        }
    }
}
