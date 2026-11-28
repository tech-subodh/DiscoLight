package com.example.ui.viewmodel

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CustomLightPattern
import com.example.data.CustomPatternRepository
import com.example.data.LightPulseEvent
import com.example.data.OperationType
import com.example.data.PulseStyle
import com.example.data.handleFirestoreError
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface PatternsUiState {
    data object Loading : PatternsUiState
    data class Success(val patterns: List<CustomLightPattern>) : PatternsUiState
    data class Error(val message: String) : PatternsUiState
}

data class PatternEditorUiState(
    val editingPatternId: String? = null,
    val patternName: String = "",
    val selectedColorArgb: Long = 0xFFFF1E8EL,
    val selectedStyle: PulseStyle = PulseStyle.FLASH,
    val loopPlayback: Boolean = true,
    val tempoMultiplier: Float = 1.0f,
    val isRecording: Boolean = false,
    val recordingElapsedMs: Long = 0L,
    val recordedDurationMs: Long = 4000L,
    val recordedPulses: List<LightPulseEvent> = emptyList(),
    val isPadPressed: Boolean = false,
    val activeTouchX: Float = 0.5f,
    val activeTouchY: Float = 0.5f,
    val activeTouchIntensity: Float = 0.9f,
    val activePulseStartMs: Long? = null,
    val isPreviewing: Boolean = false,
    val previewElapsedMs: Long = 0L,
    val isSaving: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class CustomPatternViewModel(
    private val repository: CustomPatternRepository,
    private val currentUserId: String
) : ViewModel() {

    val patternsState: StateFlow<PatternsUiState> = repository.observePatterns(currentUserId)
        .map<List<CustomLightPattern>, PatternsUiState> { PatternsUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (error is CancellationException && firestoreError == null) {
                throw error
            }
            val rootError = firestoreError ?: error
            handleFirestoreError(
                rootError,
                OperationType.LIST,
                "users/$currentUserId/custom_patterns"
            )
            emit(
                PatternsUiState.Error(
                    rootError.localizedMessage ?: "Unable to sync saved light patterns."
                )
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = PatternsUiState.Loading
        )

    private val _editorState = MutableStateFlow(PatternEditorUiState())
    val editorState: StateFlow<PatternEditorUiState> = _editorState.asStateFlow()

    private var recordStartRealtimeMs: Long = 0L
    private var activePulseStartElapsedMs: Long? = null
    private var activePulsePeakIntensity: Double = 0.9
    private var activePulseColorArgb: Long = 0xFFFF1E8EL
    private var activePulseStyle: PulseStyle = PulseStyle.FLASH

    private var timerJob: Job? = null
    private var previewJob: Job? = null
    private var statusJob: Job? = null

    fun updatePatternName(value: String) {
        val trimmed = value.take(CustomLightPattern.MAX_NAME_LENGTH)
        _editorState.update { it.copy(patternName = trimmed, errorMessage = null) }
    }

    fun selectColor(colorArgb: Long) {
        _editorState.update { it.copy(selectedColorArgb = colorArgb) }
    }

    fun selectStyle(style: PulseStyle) {
        _editorState.update { it.copy(selectedStyle = style) }
    }

    fun setLoopPlayback(loop: Boolean) {
        _editorState.update { it.copy(loopPlayback = loop) }
    }

    fun setTempoMultiplier(tempo: Float) {
        val clamped = tempo.coerceIn(
            CustomLightPattern.MIN_TEMPO.toFloat(),
            CustomLightPattern.MAX_TEMPO.toFloat()
        )
        _editorState.update { it.copy(tempoMultiplier = clamped) }
    }

    fun toggleRecording() {
        if (_editorState.value.isRecording) {
            stopRecording()
        } else {
            startRecording()
        }
    }

    fun startRecording() {
        stopPreview()
        timerJob?.cancel()
        activePulseStartElapsedMs = null
        recordStartRealtimeMs = SystemClock.elapsedRealtime()

        _editorState.update {
            it.copy(
                isRecording = true,
                recordingElapsedMs = 0L,
                recordedPulses = emptyList(),
                recordedDurationMs = 1000L,
                activePulseStartMs = null,
                isPadPressed = false,
                errorMessage = null
            )
        }
        showStatus("Recording live · Tap or hold the screen pad")

        timerJob = viewModelScope.launch {
            while (isActive && _editorState.value.isRecording) {
                val elapsed = (SystemClock.elapsedRealtime() - recordStartRealtimeMs)
                    .coerceAtLeast(0L)
                if (elapsed >= CustomLightPattern.MAX_DURATION_MS) {
                    _editorState.update { it.copy(recordingElapsedMs = CustomLightPattern.MAX_DURATION_MS) }
                    stopRecording()
                    break
                }
                _editorState.update { it.copy(recordingElapsedMs = elapsed) }
                delay(16L)
            }
        }
    }

    fun stopRecording() {
        if (!_editorState.value.isRecording) return
        timerJob?.cancel()
        val elapsed = (SystemClock.elapsedRealtime() - recordStartRealtimeMs)
            .coerceIn(CustomLightPattern.MIN_DURATION_MS, CustomLightPattern.MAX_DURATION_MS)

        commitActivePulseIfAny(elapsed)

        val pulses = _editorState.value.recordedPulses
        val lastEnd = pulses.maxOfOrNull { it.startMs + it.durationMs } ?: elapsed
        val finalDuration = maxOf(elapsed, lastEnd + 200L)
            .coerceIn(CustomLightPattern.MIN_DURATION_MS, CustomLightPattern.MAX_DURATION_MS)

        _editorState.update {
            it.copy(
                isRecording = false,
                isPadPressed = false,
                activePulseStartMs = null,
                recordingElapsedMs = finalDuration,
                recordedDurationMs = finalDuration
            )
        }
        if (pulses.isNotEmpty()) {
            showStatus("Captured ${pulses.size} pulse${if (pulses.size == 1) "" else "s"} (${formatSeconds(finalDuration)})")
        } else {
            showStatus("Recording stopped · No pulses captured")
        }
    }

    fun onPadTouchDown(normalizedX: Float, normalizedY: Float) {
        val intensity = normalizedYToIntensity(normalizedY)
        val state = _editorState.value

        if (state.isRecording) {
            if (state.recordedPulses.size >= CustomLightPattern.MAX_PULSES) {
                showStatus("Reached ${CustomLightPattern.MAX_PULSES} pulse limit")
                return
            }
            val nowElapsed = (SystemClock.elapsedRealtime() - recordStartRealtimeMs)
                .coerceIn(0L, CustomLightPattern.MAX_DURATION_MS)
            activePulseStartElapsedMs = nowElapsed
            activePulsePeakIntensity = intensity.toDouble()
            activePulseColorArgb = state.selectedColorArgb
            activePulseStyle = state.selectedStyle

            _editorState.update {
                it.copy(
                    isPadPressed = true,
                    activeTouchX = normalizedX.coerceIn(0f, 1f),
                    activeTouchY = normalizedY.coerceIn(0f, 1f),
                    activeTouchIntensity = intensity,
                    activePulseStartMs = nowElapsed,
                    recordingElapsedMs = nowElapsed
                )
            }
        } else {
            // Live audition feedback on the luminous pad when not recording
            _editorState.update {
                it.copy(
                    isPadPressed = true,
                    activeTouchX = normalizedX.coerceIn(0f, 1f),
                    activeTouchY = normalizedY.coerceIn(0f, 1f),
                    activeTouchIntensity = intensity
                )
            }
        }
    }

    fun onPadTouchMove(normalizedX: Float, normalizedY: Float) {
        val intensity = normalizedYToIntensity(normalizedY)
        if (_editorState.value.isRecording && activePulseStartElapsedMs != null) {
            activePulsePeakIntensity = maxOf(activePulsePeakIntensity, intensity.toDouble())
        }
        _editorState.update {
            it.copy(
                activeTouchX = normalizedX.coerceIn(0f, 1f),
                activeTouchY = normalizedY.coerceIn(0f, 1f),
                activeTouchIntensity = intensity
            )
        }
    }

    fun onPadTouchUp() {
        val state = _editorState.value
        if (state.isRecording && activePulseStartElapsedMs != null) {
            val nowElapsed = (SystemClock.elapsedRealtime() - recordStartRealtimeMs)
                .coerceIn(0L, CustomLightPattern.MAX_DURATION_MS)
            commitActivePulseIfAny(nowElapsed)
        }
        _editorState.update {
            it.copy(
                isPadPressed = false,
                activePulseStartMs = null
            )
        }
    }

    private fun commitActivePulseIfAny(endElapsedMs: Long) {
        val startMs = activePulseStartElapsedMs ?: return
        activePulseStartElapsedMs = null

        val durationMs = (endElapsedMs - startMs).coerceIn(
            CustomLightPattern.MIN_PULSE_DURATION_MS,
            CustomLightPattern.MAX_PULSE_DURATION_MS
        )
        val event = LightPulseEvent(
            startMs = startMs.coerceIn(0L, CustomLightPattern.MAX_DURATION_MS),
            durationMs = durationMs,
            colorArgb = activePulseColorArgb,
            intensity = activePulsePeakIntensity.coerceIn(0.1, 1.0),
            style = activePulseStyle.name
        )

        _editorState.update { state ->
            val updated = (state.recordedPulses + event).take(CustomLightPattern.MAX_PULSES)
            val endMark = maxOf(state.recordedDurationMs, event.startMs + event.durationMs + 150L)
                .coerceIn(CustomLightPattern.MIN_DURATION_MS, CustomLightPattern.MAX_DURATION_MS)
            state.copy(
                recordedPulses = updated,
                recordedDurationMs = endMark,
                errorMessage = null
            )
        }
    }

    fun undoLastPulse() {
        if (_editorState.value.isRecording) return
        _editorState.update { state ->
            if (state.recordedPulses.isEmpty()) return@update state
            val remaining = state.recordedPulses.dropLast(1)
            val newDuration = if (remaining.isEmpty()) {
                4000L
            } else {
                (remaining.maxOf { it.startMs + it.durationMs } + 200L)
                    .coerceIn(CustomLightPattern.MIN_DURATION_MS, CustomLightPattern.MAX_DURATION_MS)
            }
            state.copy(
                recordedPulses = remaining,
                recordedDurationMs = newDuration
            )
        }
    }

    fun clearRecordedPulses() {
        stopRecording()
        stopPreview()
        _editorState.update {
            it.copy(
                recordedPulses = emptyList(),
                recordedDurationMs = 4000L,
                recordingElapsedMs = 0L,
                previewElapsedMs = 0L,
                errorMessage = null
            )
        }
        showStatus("Timeline cleared")
    }

    fun togglePreview() {
        val state = _editorState.value
        if (state.isRecording) {
            stopRecording()
        }
        if (state.isPreviewing) {
            stopPreview()
        } else {
            startPreview()
        }
    }

    private fun startPreview() {
        val state = _editorState.value
        if (state.recordedPulses.isEmpty()) {
            _editorState.update { it.copy(errorMessage = "Record at least one pulse to preview.") }
            return
        }
        previewJob?.cancel()
        _editorState.update { it.copy(isPreviewing = true, previewElapsedMs = 0L, errorMessage = null) }

        previewJob = viewModelScope.launch {
            var lastTick = SystemClock.elapsedRealtime()
            var cursorMs = 0.0
            while (isActive && _editorState.value.isPreviewing) {
                val now = SystemClock.elapsedRealtime()
                val dt = (now - lastTick).coerceIn(0L, 100L)
                lastTick = now

                val current = _editorState.value
                val duration = current.recordedDurationMs.coerceAtLeast(CustomLightPattern.MIN_DURATION_MS)
                cursorMs += dt * current.tempoMultiplier.toDouble()

                if (cursorMs >= duration) {
                    if (current.loopPlayback) {
                        cursorMs %= duration
                    } else {
                        _editorState.update { it.copy(isPreviewing = false, previewElapsedMs = 0L) }
                        break
                    }
                }
                _editorState.update { it.copy(previewElapsedMs = cursorMs.toLong()) }
                delay(16L)
            }
        }
    }

    fun stopPreview() {
        previewJob?.cancel()
        _editorState.update { it.copy(isPreviewing = false, previewElapsedMs = 0L) }
    }

    fun loadPatternForEdit(pattern: CustomLightPattern) {
        stopRecording()
        stopPreview()
        val firstColor = pattern.pulses.firstOrNull()?.colorArgb ?: _editorState.value.selectedColorArgb
        val firstStyle = pattern.pulses.firstOrNull()?.resolveStyle() ?: PulseStyle.FLASH
        _editorState.update {
            it.copy(
                editingPatternId = pattern.id.takeIf { id -> id.isNotBlank() },
                patternName = pattern.name,
                selectedColorArgb = firstColor,
                selectedStyle = firstStyle,
                loopPlayback = pattern.loopPlayback,
                tempoMultiplier = pattern.tempoMultiplier.toFloat().coerceIn(
                    CustomLightPattern.MIN_TEMPO.toFloat(),
                    CustomLightPattern.MAX_TEMPO.toFloat()
                ),
                recordedDurationMs = pattern.durationMs.coerceIn(
                    CustomLightPattern.MIN_DURATION_MS,
                    CustomLightPattern.MAX_DURATION_MS
                ),
                recordedPulses = pattern.pulses,
                recordingElapsedMs = 0L,
                previewElapsedMs = 0L,
                errorMessage = null
            )
        }
        showStatus("Editing \"${pattern.name}\"")
    }

    fun startNewPattern() {
        stopRecording()
        stopPreview()
        _editorState.update {
            PatternEditorUiState(
                selectedColorArgb = it.selectedColorArgb,
                selectedStyle = it.selectedStyle
            )
        }
        showStatus("Ready for a new light pattern")
    }

    fun savePattern(onSaved: (CustomLightPattern) -> Unit = {}) {
        if (_editorState.value.isRecording) {
            stopRecording()
        }
        val state = _editorState.value
        val cleanName = state.patternName.trim().ifBlank {
            "Pulse Pattern ${(state.recordedPulses.size).coerceAtLeast(1)}"
        }.take(CustomLightPattern.MAX_NAME_LENGTH)

        if (state.recordedPulses.isEmpty()) {
            _editorState.update { it.copy(errorMessage = "Tap Record and touch the pad to capture at least one light pulse.") }
            return
        }

        _editorState.update { it.copy(isSaving = true, patternName = cleanName, errorMessage = null) }

        viewModelScope.launch {
            val editingId = state.editingPatternId
            val result: Result<String> = if (editingId != null) {
                repository.updatePattern(
                    patternId = editingId,
                    name = cleanName,
                    durationMs = state.recordedDurationMs,
                    loopPlayback = state.loopPlayback,
                    tempoMultiplier = state.tempoMultiplier.toDouble(),
                    pulses = state.recordedPulses
                ).map { editingId }
            } else {
                repository.createPattern(
                    name = cleanName,
                    durationMs = state.recordedDurationMs,
                    loopPlayback = state.loopPlayback,
                    tempoMultiplier = state.tempoMultiplier.toDouble(),
                    pulses = state.recordedPulses
                )
            }

            result.onSuccess { savedId ->
                _editorState.update {
                    it.copy(
                        isSaving = false,
                        editingPatternId = savedId,
                        errorMessage = null
                    )
                }
                showStatus(if (editingId != null) "Updated \"$cleanName\"" else "Saved \"$cleanName\" to cloud")
                onSaved(
                    CustomLightPattern(
                        id = savedId,
                        userId = currentUserId,
                        name = cleanName,
                        durationMs = state.recordedDurationMs,
                        loopPlayback = state.loopPlayback,
                        tempoMultiplier = state.tempoMultiplier.toDouble(),
                        pulses = state.recordedPulses
                    )
                )
            }.onFailure { err ->
                _editorState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = err.localizedMessage ?: "Failed to save pattern."
                    )
                }
            }
        }
    }

    fun deletePattern(pattern: CustomLightPattern) {
        if (pattern.id.isBlank()) return
        viewModelScope.launch {
            repository.deletePattern(pattern.id)
                .onSuccess {
                    if (_editorState.value.editingPatternId == pattern.id) {
                        _editorState.update { it.copy(editingPatternId = null) }
                    }
                    showStatus("Deleted \"${pattern.name}\"")
                }
                .onFailure { err ->
                    _editorState.update {
                        it.copy(errorMessage = err.localizedMessage ?: "Failed to delete pattern.")
                    }
                }
        }
    }

    fun clearMessages() {
        _editorState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    private fun showStatus(msg: String) {
        statusJob?.cancel()
        _editorState.update { it.copy(statusMessage = msg) }
        statusJob = viewModelScope.launch {
            delay(2600L)
            _editorState.update { it.copy(statusMessage = null) }
        }
    }

    private fun normalizedYToIntensity(normalizedY: Float): Float {
        // Top of pad = 1.0 peak luminance, bottom = 0.25 subtle pulse
        return (1f - normalizedY.coerceIn(0f, 1f) * 0.75f).coerceIn(0.25f, 1.0f)
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        previewJob?.cancel()
        statusJob?.cancel()
    }

    companion object {
        fun formatSeconds(ms: Long): String {
            val sec = ms / 1000.0
            return String.format(java.util.Locale.US, "%.1fs", sec)
        }
    }
}
