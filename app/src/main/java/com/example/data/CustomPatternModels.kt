package com.example.data

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class PulseStyle(
    val displayName: String,
    val description: String
) {
    FLASH("Strobe Flash", "Sharp full-screen neon flash with instant snap"),
    PULSE("Radial Pulse", "Expanding concentric halo blooming from center"),
    WAVE("Smooth Wave", "Silky luminance swell with atmospheric glow"),
    SPARK("Burst Spark", "High-energy radial rays & starburst flash");

    companion object {
        fun fromName(raw: String?): PulseStyle {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FLASH
        }
    }
}

@Keep
@IgnoreExtraProperties
data class LightPulseEvent(
    val startMs: Long = 0L,
    val durationMs: Long = 240L,
    val colorArgb: Long = 0xFFFF1E8EL,
    val intensity: Double = 1.0,
    val style: String = PulseStyle.FLASH.name
) {
    fun resolveColor(): Color = Color(colorArgb.toInt())

    fun resolveStyle(): PulseStyle = PulseStyle.fromName(style)

    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "startMs" to startMs.coerceIn(0L, CustomLightPattern.MAX_DURATION_MS),
        "durationMs" to durationMs.coerceIn(
            CustomLightPattern.MIN_PULSE_DURATION_MS,
            CustomLightPattern.MAX_PULSE_DURATION_MS
        ),
        "colorArgb" to colorArgb,
        "intensity" to intensity.coerceIn(0.1, 1.0),
        "style" to PulseStyle.fromName(style).name
    )
}

@Keep
@IgnoreExtraProperties
data class CustomLightPattern(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val durationMs: Long = 4000L,
    val loopPlayback: Boolean = true,
    val tempoMultiplier: Double = 1.0,
    val pulses: List<LightPulseEvent> = emptyList(),
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val MAX_NAME_LENGTH = 60
        const val MIN_DURATION_MS = 500L
        const val MAX_DURATION_MS = 60_000L
        const val MIN_TEMPO = 0.25
        const val MAX_TEMPO = 3.0
        const val MAX_PULSES = 120
        const val MIN_PULSE_DURATION_MS = 30L
        const val MAX_PULSE_DURATION_MS = 15_000L
    }
}
