package com.example.data

import androidx.compose.ui.graphics.Color

enum class SoundboardCategory(val label: String) {
    ALL("All"),
    HYPE("Hype"),
    SIRENS("Sirens"),
    CROWD("Crowd"),
    FX("Club FX")
}

enum class SoundboardEffect(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: SoundboardCategory,
    val accentColor: Color,
    val durationMs: Int,
    val hapticStrength: Float,
    val torchPulseMs: Long
) {
    AIR_HORN(
        id = "air_horn",
        title = "Air Horn",
        subtitle = "Stadium Blast",
        category = SoundboardCategory.HYPE,
        accentColor = Color(0xFFFF5500),
        durationMs = 1550,
        hapticStrength = 1.0f,
        torchPulseMs = 140L
    ),
    POLICE_SIREN(
        id = "police_siren",
        title = "Police Siren",
        subtitle = "Wail & Yelp",
        category = SoundboardCategory.SIRENS,
        accentColor = Color(0xFF2979FF),
        durationMs = 2400,
        hapticStrength = 0.85f,
        torchPulseMs = 120L
    ),
    CLAPPING(
        id = "clapping",
        title = "Clapping",
        subtitle = "Live Applause",
        category = SoundboardCategory.CROWD,
        accentColor = Color(0xFF00FFA3),
        durationMs = 2300,
        hapticStrength = 0.65f,
        torchPulseMs = 80L
    ),
    CROWD_CHEER(
        id = "crowd_cheer",
        title = "Crowd Cheer",
        subtitle = "Arena Roar",
        category = SoundboardCategory.CROWD,
        accentColor = Color(0xFFFFEA00),
        durationMs = 2500,
        hapticStrength = 0.78f,
        torchPulseMs = 100L
    ),
    BASS_DROP(
        id = "bass_drop",
        title = "Bass Drop",
        subtitle = "808 Sub Impact",
        category = SoundboardCategory.FX,
        accentColor = Color(0xFFFF1E8E),
        durationMs = 1850,
        hapticStrength = 1.0f,
        torchPulseMs = 150L
    ),
    LASER_ZAP(
        id = "laser_zap",
        title = "Laser Zap",
        subtitle = "Club Beam Pew",
        category = SoundboardCategory.FX,
        accentColor = Color(0xFF00F0FF),
        durationMs = 780,
        hapticStrength = 0.72f,
        torchPulseMs = 70L
    ),
    DJ_SCRATCH(
        id = "dj_scratch",
        title = "DJ Scratch",
        subtitle = "Vinyl Scrub",
        category = SoundboardCategory.HYPE,
        accentColor = Color(0xFFA855F7),
        durationMs = 1150,
        hapticStrength = 0.75f,
        torchPulseMs = 75L
    ),
    ALARM_KLAXON(
        id = "alarm_klaxon",
        title = "Alert Klaxon",
        subtitle = "Warning Horn",
        category = SoundboardCategory.SIRENS,
        accentColor = Color(0xFFFF1744),
        durationMs = 1900,
        hapticStrength = 0.95f,
        torchPulseMs = 130L
    ),
    PARTY_WHISTLE(
        id = "party_whistle",
        title = "Rave Whistle",
        subtitle = "Trill Blast",
        category = SoundboardCategory.HYPE,
        accentColor = Color(0xFFA6FF00),
        durationMs = 1250,
        hapticStrength = 0.68f,
        torchPulseMs = 85L
    ),
    DRUM_ROLL(
        id = "drum_roll",
        title = "Drum Roll",
        subtitle = "Build & Crash",
        category = SoundboardCategory.CROWD,
        accentColor = Color(0xFFFFB800),
        durationMs = 2150,
        hapticStrength = 0.90f,
        torchPulseMs = 120L
    )
}
