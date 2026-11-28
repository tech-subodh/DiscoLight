package com.example.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

enum class DiscoMode(
    val id: String,
    val title: String,
    val subtitle: String,
    val accentColor: Color,
    val isLightShowMode: Boolean
) {
    MIC_VISUALIZER("mic_visualizer", "Mic Shapes", "60 FPS Live", Color(0xFF00F0FF), true),
    STROBE("strobe", "Strobe", "Color Flash", Color(0xFFFF1E8E), true),
    PRESETS("presets", "Presets", "Quick Scenes", Color(0xFFFF6B35), true),
    SOUNDBOARD("soundboard", "Soundboard", "DJ SFX Pads", Color(0xFFFFB800), false),
    DJ_LIGHT("dj_light", "DJ Light", "Club Rig", Color(0xFFFF2EE6), true),
    PARTY_LIGHT("party_light", "Party Light", "Party Bulb", Color(0xFFFF9E00), true),
    PATTERN_EDITOR("pattern_editor", "Pattern Lab", "Custom Editor", Color(0xFF00FFA3), false),
    RAINBOW("rainbow", "Rainbow", "Gradient", Color(0xFF00F0FF), true),
    ECLIPSE("eclipse", "Eclipse", "Pulse", Color(0xFFA855F7), true),
    SPECIAL_FX("special_fx", "Special FX", "Starfield", Color(0xFFFFEA00), true),
    RAVE("rave", "RAVE", "Radial Beams", Color(0xFF00FFA3), true),
    SPECTRUM("spectrum", "SPECTRUM", "Equalizer", Color(0xFF2979FF), true),
    GRAD("grad", "GRAD", "Spiral", Color(0xFFFF6D00), true),
    TILES("tiles", "TILES", "3D Grid", Color(0xFFA6FF00), true),
    SHAKE("shake", "SHAKE", "Motion Flash", Color(0xFFFF2442), true),
    SYNC("sync", "Party Room", "Nearby LED Sync", Color(0xFF00E5FF), false),
    SIREN("siren", "SIREN", "Alarm & Mic", Color(0xFFFF3D00), true),
    OPTIONS("options", "OPTIONS", "Settings", Color(0xFFB388FF), false)
}

enum class SpecialFxSubMode(val displayName: String) {
    STARFIELD("Starfield"),
    FRACTAL_TUNNEL("Fractal Tunnel"),
    DISCO_BALL_COLOR("Disco Ball · Colorful"),
    DISCO_BALL_MONO("Disco Ball · Monochrome"),
    LASERS("Lasers"),
    FIREWORKS("Fireworks");

    fun next(): SpecialFxSubMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class DjLightScene(val displayName: String) {
    CLUB_RIG("Club Rig"),
    MOVING_HEADS("Moving Heads"),
    DUAL_DECKS("Dual Decks"),
    STROBE_WASH("Strobe Wash");

    fun next(): DjLightScene {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class PartyLightScene(val displayName: String) {
    CRYSTAL_BULB("Crystal Bulb"),
    CONFETTI_POP("Confetti Pop"),
    STRING_LIGHTS("String Lights"),
    GLOW_BALLOONS("Glow Orbs");

    fun next(): PartyLightScene {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class SirenSubMode(val displayName: String, val accent: Color) {
    POLICE("Police Siren", Color(0xFF2979FF)),
    EMERGENCY("Emergency Strobe", Color(0xFFFF1744)),
    WARNING("Warning / Hazard", Color(0xFFFFC400)),
    BIOHAZARD("Biohazard", Color(0xFF76FF03)),
    FIRE("Fire / Campfire", Color(0xFFFF6D00)),
    MEGAPHONE("Megaphone", Color(0xFF00F0FF))
}

enum class PresetCategory(val label: String) {
    ALL("All"),
    DYNAMIC("Dynamic"),
    WARM("Warm"),
    NEON("Neon")
}

enum class PresetLightPattern(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val category: PresetCategory,
    val accentColor: Color,
    val previewColors: List<Color>
) {
    POLICE(
        id = "police",
        displayName = "Police",
        subtitle = "Crimson & cobalt patrol flash",
        category = PresetCategory.DYNAMIC,
        accentColor = Color(0xFF2979FF),
        previewColors = listOf(Color(0xFFFF0026), Color(0xFFFFFFFF), Color(0xFF0055FF))
    ),
    FIRE(
        id = "fire",
        displayName = "Fire",
        subtitle = "Roaring flames & rising embers",
        category = PresetCategory.WARM,
        accentColor = Color(0xFFFF6D00),
        previewColors = listOf(Color(0xFFD50000), Color(0xFFFF6D00), Color(0xFFFFEA00))
    ),
    SUNSET(
        id = "sunset",
        displayName = "Sunset",
        subtitle = "Coral, magenta & golden horizon",
        category = PresetCategory.WARM,
        accentColor = Color(0xFFFF4D6D),
        previewColors = listOf(Color(0xFF7B2CBF), Color(0xFFFF0099), Color(0xFFFF6B35), Color(0xFFFFD166))
    ),
    NEON_PULSE(
        id = "neon_pulse",
        displayName = "Neon Pulse",
        subtitle = "Electric cyan & magenta waves",
        category = PresetCategory.NEON,
        accentColor = Color(0xFF00F0FF),
        previewColors = listOf(Color(0xFF00F0FF), Color(0xFFA855F7), Color(0xFFFF1E8E))
    ),
    AURORA(
        id = "aurora",
        displayName = "Aurora",
        subtitle = "Flowing polar emerald & violet",
        category = PresetCategory.NEON,
        accentColor = Color(0xFF00FFA3),
        previewColors = listOf(Color(0xFF00FF87), Color(0xFF00E5FF), Color(0xFF8C00FF))
    ),
    OCEAN_WAVE(
        id = "ocean_wave",
        displayName = "Ocean Wave",
        subtitle = "Bioluminescent cobalt & aqua",
        category = PresetCategory.NEON,
        accentColor = Color(0xFF00B8FF),
        previewColors = listOf(Color(0xFF0033CC), Color(0xFF00B8FF), Color(0xFF00FFC8))
    ),
    CYBER_STROBE(
        id = "cyber_strobe",
        displayName = "Cyber Strobe",
        subtitle = "High-voltage acid & cyber bursts",
        category = PresetCategory.DYNAMIC,
        accentColor = Color(0xFFFFEA00),
        previewColors = listOf(Color(0xFFFFEA00), Color(0xFF00F0FF), Color(0xFFFF00AA))
    ),
    CANDLELIGHT(
        id = "candlelight",
        displayName = "Candlelight",
        subtitle = "Intimate warm amber flutter",
        category = PresetCategory.WARM,
        accentColor = Color(0xFFFFB703),
        previewColors = listOf(Color(0xFFE85D04), Color(0xFFFFB703), Color(0xFFFFF3B0))
    );

    fun next(): PresetLightPattern {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    fun previous(): PresetLightPattern {
        val all = entries
        return all[(ordinal - 1 + all.size) % all.size]
    }
}

enum class SyncPattern(val displayName: String, val previewColors: List<Color>) {
    RAINBOW_BLOCKS(
        "Rainbow Blocks",
        listOf(
            Color(0xFFFF1744),
            Color(0xFFFF9100),
            Color(0xFFFFEA00),
            Color(0xFF00E676),
            Color(0xFF00E5FF),
            Color(0xFFD500F9)
        )
    ),
    SMOOTH_GRADIENT(
        "Smooth Gradient",
        listOf(
            Color(0xFF00F0FF),
            Color(0xFF7C4DFF),
            Color(0xFFFF1E8E),
            Color(0xFFFFEA00)
        )
    ),
    WARM_TO_COOL(
        "Warm to Cool",
        listOf(
            Color(0xFFFF2442),
            Color(0xFFFF6D00),
            Color(0xFFFFD600),
            Color(0xFF00E5FF),
            Color(0xFF2979FF)
        )
    ),
    WHITE_STROBE(
        "White Strobe",
        listOf(
            Color(0xFFFFFFFF),
            Color(0xFF1A1A28),
            Color(0xFFFFFFFF),
            Color(0xFF1A1A28),
            Color(0xFFFFFFFF)
        )
    ),
    NEON_PARTY(
        "Neon Party",
        listOf(
            Color(0xFFFF0099),
            Color(0xFF00F0FF),
            Color(0xFFA855F7),
            Color(0xFF00FFA3),
            Color(0xFFFFEA00)
        )
    )
}

enum class SyncLedMode(
    val shortLabel: String,
    val displayName: String,
    val description: String
) {
    BEAT_PULSE(
        shortLabel = "Beat LED",
        displayName = "Beat LED Pulse",
        description = "Fires a crisp LED flash in unison on every synced light beat"
    ),
    STROBE_LOCK(
        shortLabel = "Strobe LED",
        displayName = "Alternating LED Strobe",
        description = "Locks camera LED on/off in alternating high-energy strobe rhythm"
    ),
    DOUBLE_FLASH(
        shortLabel = "Double LED",
        displayName = "Double-Tap Club Flash",
        description = "Triggers a punchy double LED burst on every second synced beat"
    ),
    OFF(
        shortLabel = "Screen Only",
        displayName = "Screen Only (LED Off)",
        description = "Synchronizes screen colors without camera LED flashlight"
    );

    fun next(): SyncLedMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class SyncMethodTab(val displayName: String) {
    NEARBY("Nearby"),
    WIFI("Wi-Fi"),
    MANUAL("Manual"),
    SIGNAL("Signal")
}

enum class AudioInputMode(val displayName: String) {
    MICROPHONE("Always use the microphone"),
    MUSIC_PLAYER("Music player only"),
    AUTO("Always On")
}

enum class ActiveAudioSource(val shortLabel: String) {
    MICROPHONE("MIC"),
    LOCAL_MUSIC("MUSIC"),
    DEMO_SYNTH("SYNTH"),
    AUTO("AUTO")
}

data class DemoTrack(
    val id: Int,
    val title: String,
    val bpm: Int,
    val style: String
)

val BUILT_IN_DEMO_TRACKS = listOf(
    DemoTrack(0, "Neon Pulse", 128, "Electro House"),
    DemoTrack(1, "Cyber Rave", 136, "Acid Techno"),
    DemoTrack(2, "Midnight Bass", 122, "Deep Club")
)

data class SwatchColor(
    val name: String,
    val color: Color
) {
    val argb: Int get() = color.toArgb()
}

val STANDARD_PALETTE: List<SwatchColor> = listOf(
    SwatchColor("Crimson Red", Color(0xFFFF0033)),
    SwatchColor("Electric Cyan", Color(0xFF00F0FF)),
    SwatchColor("Hot Magenta", Color(0xFFFF00AA)),
    SwatchColor("Acid Lime", Color(0xFF76FF03)),
    SwatchColor("Laser Yellow", Color(0xFFFFEA00)),
    SwatchColor("Cobalt Blue", Color(0xFF0055FF)),
    SwatchColor("Solar Orange", Color(0xFFFF5500)),
    SwatchColor("Ultra Violet", Color(0xFF9D00FF)),
    SwatchColor("Neon Mint", Color(0xFF00FF9D)),
    SwatchColor("Pure White", Color(0xFFFFFFFF)),
    SwatchColor("Deep Rose", Color(0xFFFF2A6D)),
    SwatchColor("Sky Pulse", Color(0xFF00B8FF))
)

val LARGE_PALETTE_EXTRA: List<SwatchColor> = listOf(
    SwatchColor("Coral Glow", Color(0xFFFF4D4D)),
    SwatchColor("Gold Flash", Color(0xFFFFC400)),
    SwatchColor("Chartreuse", Color(0xFFC6FF00)),
    SwatchColor("Emerald Beam", Color(0xFF00E676)),
    SwatchColor("Aqua Wave", Color(0xFF18FFFF)),
    SwatchColor("Indigo Laser", Color(0xFF536DFE)),
    SwatchColor("Orchid Neon", Color(0xFFE040FB)),
    SwatchColor("Fuchsia Beam", Color(0xFFFF4081)),
    SwatchColor("Tangerine", Color(0xFFFF9100)),
    SwatchColor("Ice Blue", Color(0xFF80D8FF)),
    SwatchColor("Lavender Glow", Color(0xFFB388FF)),
    SwatchColor("Ruby Flash", Color(0xFFD50000))
)

enum class ColorPaletteTheme(
    val displayName: String,
    val description: String,
    val accentColor: Color,
    val swatches: List<SwatchColor>,
    val extraSwatches: List<SwatchColor>
) {
    NEON_DISCO(
        displayName = "Neon Disco",
        description = "Full-spectrum high-energy club classics",
        accentColor = Color(0xFF00F0FF),
        swatches = STANDARD_PALETTE,
        extraSwatches = LARGE_PALETTE_EXTRA
    ),
    CYBERPUNK(
        displayName = "Cyberpunk",
        description = "Electric magenta, cyber cyan, acid yellow & synth violet",
        accentColor = Color(0xFFFF00AA),
        swatches = listOf(
            SwatchColor("Cyber Magenta", Color(0xFFFF00AA)),
            SwatchColor("Hyper Cyan", Color(0xFF00F6FF)),
            SwatchColor("Synth Purple", Color(0xFF9D00FF)),
            SwatchColor("Neon Yellow", Color(0xFFFFEA00)),
            SwatchColor("Hot Pink", Color(0xFFFF2A85)),
            SwatchColor("Electric Blue", Color(0xFF0066FF)),
            SwatchColor("Plasma Violet", Color(0xFFC800FF)),
            SwatchColor("Laser White", Color(0xFFF5F7FF))
        ),
        extraSwatches = listOf(
            SwatchColor("Acid Lime", Color(0xFF9EFF00)),
            SwatchColor("Neon Rose", Color(0xFFFF1E56)),
            SwatchColor("Deep Indigo", Color(0xFF4B00FF)),
            SwatchColor("Ice Cyan", Color(0xFF70FFFF))
        )
    ),
    OCEAN(
        displayName = "Ocean",
        description = "Deep cobalt, bioluminescent aqua & glacial cyan waves",
        accentColor = Color(0xFF00B8FF),
        swatches = listOf(
            SwatchColor("Electric Cyan", Color(0xFF00F0FF)),
            SwatchColor("Deep Cobalt", Color(0xFF0055FF)),
            SwatchColor("Bio Aqua", Color(0xFF00FFC8)),
            SwatchColor("Ocean Blue", Color(0xFF0099FF)),
            SwatchColor("Arctic Ice", Color(0xFF80F4FF)),
            SwatchColor("Seafoam Pulse", Color(0xFF00E5A0)),
            SwatchColor("Abyss Sapphire", Color(0xFF1A3CFF)),
            SwatchColor("Surf White", Color(0xFFE0FCFF))
        ),
        extraSwatches = listOf(
            SwatchColor("Lagoon Teal", Color(0xFF00BFA5)),
            SwatchColor("Sky Flash", Color(0xFF40C4FF)),
            SwatchColor("Midnight Blue", Color(0xFF2962FF)),
            SwatchColor("Mint Foam", Color(0xFF64FFDA))
        )
    ),
    FIRE(
        displayName = "Fire",
        description = "Molten crimson, blazing orange, amber & white-hot sparks",
        accentColor = Color(0xFFFF5500),
        swatches = listOf(
            SwatchColor("Crimson Blaze", Color(0xFFFF0026)),
            SwatchColor("Molten Orange", Color(0xFFFF5500)),
            SwatchColor("Solar Amber", Color(0xFFFF9500)),
            SwatchColor("Laser Yellow", Color(0xFFFFEA00)),
            SwatchColor("Magma Red", Color(0xFFD50000)),
            SwatchColor("Flame Gold", Color(0xFFFFC400)),
            SwatchColor("Ember Coral", Color(0xFFFF3D3D)),
            SwatchColor("White Spark", Color(0xFFFFF5CC))
        ),
        extraSwatches = listOf(
            SwatchColor("Volcanic Rose", Color(0xFFFF1744)),
            SwatchColor("Tangerine", Color(0xFFFF6D00)),
            SwatchColor("Sunburst", Color(0xFFFFD740)),
            SwatchColor("Scorch Scarlet", Color(0xFFFF2A00))
        )
    ),
    AURORA(
        displayName = "Aurora",
        description = "Northern lights emerald, neon mint & polar ultraviolet",
        accentColor = Color(0xFF00FF9D),
        swatches = listOf(
            SwatchColor("Aurora Green", Color(0xFF00FF7B)),
            SwatchColor("Neon Mint", Color(0xFF00FFD5)),
            SwatchColor("Polar Cyan", Color(0xFF00D4FF)),
            SwatchColor("Ultra Violet", Color(0xFF8C00FF)),
            SwatchColor("Orchid Glow", Color(0xFFE040FB)),
            SwatchColor("Emerald Beam", Color(0xFF39FF14)),
            SwatchColor("Boreal Blue", Color(0xFF3D5AFE)),
            SwatchColor("Starlight", Color(0xFFE8FFF8))
        ),
        extraSwatches = listOf(
            SwatchColor("Spring Lime", Color(0xFF76FF03)),
            SwatchColor("Mystic Lilac", Color(0xFFB388FF)),
            SwatchColor("Glacier Teal", Color(0xFF18FFFF)),
            SwatchColor("Prism Pink", Color(0xFFFF4081))
        )
    ),
    SUNSET(
        displayName = "Sunset",
        description = "Tropical coral, hot magenta, golden horizon & dusk violet",
        accentColor = Color(0xFFFF4081),
        swatches = listOf(
            SwatchColor("Sunset Coral", Color(0xFFFF4D6D)),
            SwatchColor("Hot Magenta", Color(0xFFFF0099)),
            SwatchColor("Horizon Gold", Color(0xFFFFB703)),
            SwatchColor("Tangerine Glow", Color(0xFFFF6B35)),
            SwatchColor("Dusk Violet", Color(0xFF7B2CBF)),
            SwatchColor("Peach Neon", Color(0xFFFF8FA3)),
            SwatchColor("Ruby Pulse", Color(0xFFE63946)),
            SwatchColor("Amber Light", Color(0xFFFFD166))
        ),
        extraSwatches = listOf(
            SwatchColor("Berry Flash", Color(0xFFC9184A)),
            SwatchColor("Plum Neon", Color(0xFF9D4EDD)),
            SwatchColor("Mango Flame", Color(0xFFFF9F1C)),
            SwatchColor("Warm Ivory", Color(0xFFFFF1E6))
        )
    );

    fun catalog(largePalette: Boolean): List<SwatchColor> =
        if (largePalette) swatches + extraSwatches else swatches

    val previewGradientColors: List<Color>
        get() = swatches.take(6).map { it.color }
}

data class ColorPaletteConfig(
    val theme: ColorPaletteTheme = ColorPaletteTheme.NEON_DISCO,
    val enabledColors: Set<Int> = ColorPaletteTheme.NEON_DISCO.swatches.map { it.argb }.toSet(),
    val useAllShades: Boolean = true,
    val alternateLeftRight: Boolean = false
) {
    fun resolveActiveColors(largePalette: Boolean): List<Color> {
        val catalog = theme.catalog(largePalette)
        val selected = catalog.filter { it.argb in enabledColors }.map { it.color }
        return selected.ifEmpty { catalog.map { it.color } }
    }
}

enum class HapticPattern(
    val displayName: String,
    val description: String
) {
    CLUB_GROOVE("Club Groove", "4/4 bar accents: heavy downbeat & crisp snare hits"),
    KICK_THUMP("Kick Thump", "Deep sub-bass kick punch synced to every beat"),
    DOUBLE_PULSE("Double Pulse", "Rhythmic club heartbeat double-thump"),
    BASS_RIPPLE("Bass Ripple", "Crescendo wave modulated by live bass & mid energy"),
    CRISP_STROBE("Crisp Strobe", "Ultra-tight staccato taps matching rapid flashes");

    fun next(): HapticPattern {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class HapticSyncMode(
    val shortLabel: String,
    val displayName: String,
    val description: String
) {
    AUTO_RHYTHM(
        shortLabel = "Auto",
        displayName = "Auto (Strobe & Music)",
        description = "Locks to strobe flashes in Strobe mode and live audio beats in music visualizers"
    ),
    STROBE_FLASH(
        shortLabel = "Strobe",
        displayName = "Strobe Flash Rhythm",
        description = "Crisp tactile pulses synced directly to the visual strobe & speed tempo"
    ),
    MUSIC_BEAT(
        shortLabel = "Music",
        displayName = "Music Visualizer Beats",
        description = "Sculpted bass, mid, and treble waveforms driven by live music peaks"
    )
}

enum class StrobeBpmSubdivision(
    val shortLabel: String,
    val displayName: String,
    val multiplier: Float
) {
    HALF("½×", "Half-Beat", 0.5f),
    ONE_X("1×", "On-Beat", 1.0f),
    TWO_X("2×", "Double-Time", 2.0f),
    FOUR_X("4×", "Hyper Strobe", 4.0f);

    fun next(): StrobeBpmSubdivision {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class VisualizerShape(
    val displayName: String,
    val shortLabel: String,
    val description: String,
    val accentColor: Color
) {
    DEFAULT(
        displayName = "Mode Default",
        shortLabel = "Default",
        description = "Original screen geometry for each light mode",
        accentColor = Color(0xFF00F0FF)
    ),
    CIRCLE_WAVE(
        displayName = "Circle Wave",
        shortLabel = "Circle Wave",
        description = "Concentric audio-reactive radial waves & glowing harmonic rings",
        accentColor = Color(0xFF00F0FF)
    ),
    VERTICAL_BARS(
        displayName = "Vertical Bars",
        shortLabel = "Vertical Bars",
        description = "High-luminance mirrored neon equalizer pillars with peak caps",
        accentColor = Color(0xFFFF1E8E)
    ),
    PARTICLE_BURST(
        displayName = "Particle Burst",
        shortLabel = "Particle Burst",
        description = "Explosive beat-driven neon particle bursts & luminous shockwaves",
        accentColor = Color(0xFFFFB800)
    ),
    MIRROR_WAVE(
        displayName = "Mirror Wave",
        shortLabel = "Mirror Wave",
        description = "Dual-axis glowing oscilloscope waveform ribbon with bass halo",
        accentColor = Color(0xFFA6FF00)
    ),
    PRISM_RINGS(
        displayName = "Prism Rings",
        shortLabel = "Prism Rings",
        description = "Rotating multi-layered geometric polygons pulsing on every beat",
        accentColor = Color(0xFFA855F7)
    );

    fun next(): VisualizerShape {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    fun previous(): VisualizerShape {
        val all = entries
        return all[(ordinal - 1 + all.size) % all.size]
    }
}

data class DiscoOptions(
    val audioInputMode: AudioInputMode = AudioInputMode.MUSIC_PLAYER,
    val enableMicButtonInAllModes: Boolean = true,
    val lowBrightness: Boolean = false,
    val rotateScreen: Boolean = true,
    val hideNavButtons: Boolean = true,
    val invisibleButtons: Boolean = false,
    val screenLockButton: Boolean = true,
    val playerControlButtons: Boolean = true,
    val keepScreenAwake: Boolean = true,
    val vibrationEverywhere: Boolean = false,
    val rhythmHapticsEnabled: Boolean = false,
    val hapticSyncMode: HapticSyncMode = HapticSyncMode.AUTO_RHYTHM,
    val hapticPattern: HapticPattern = HapticPattern.CLUB_GROOVE,
    val hapticStrength: Int = 80,
    val beatDetectionSensitivity: Int = 55,
    val micInputSensitivity: Int = 55,
    val bassTrebleBalance: Int = 25,
    val colorPaletteTheme: ColorPaletteTheme = ColorPaletteTheme.NEON_DISCO,
    val strobeMultiColor: Boolean = true,
    val strobeAutoBpmSync: Boolean = true,
    val strobeBpmSubdivision: StrobeBpmSubdivision = StrobeBpmSubdivision.ONE_X,
    val visualizerShape: VisualizerShape = VisualizerShape.DEFAULT,
    val largePalette: Boolean = false
)

data class AudioAnalysisFrame(
    val bass: Float = 0f,
    val mid: Float = 0f,
    val high: Float = 0f,
    val energy: Float = 0f,
    val isBeat: Boolean = false,
    val beatIntensity: Float = 0f,
    val beatCount: Long = 0L,
    val bands: FloatArray = FloatArray(24),
    val source: ActiveAudioSource = ActiveAudioSource.AUTO,
    val detectedBpm: Float = 0f,
    val bpmConfidence: Float = 0f,
    val isBpmLocked: Boolean = false,
    val micInputLevel: Float = 0f
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AudioAnalysisFrame) return false
        return bass == other.bass &&
            mid == other.mid &&
            high == other.high &&
            energy == other.energy &&
            isBeat == other.isBeat &&
            beatIntensity == other.beatIntensity &&
            beatCount == other.beatCount &&
            source == other.source &&
            detectedBpm == other.detectedBpm &&
            bpmConfidence == other.bpmConfidence &&
            isBpmLocked == other.isBpmLocked &&
            micInputLevel == other.micInputLevel &&
            bands.contentEquals(other.bands)
    }

    override fun hashCode(): Int {
        var result = bass.hashCode()
        result = 31 * result + mid.hashCode()
        result = 31 * result + high.hashCode()
        result = 31 * result + energy.hashCode()
        result = 31 * result + isBeat.hashCode()
        result = 31 * result + beatIntensity.hashCode()
        result = 31 * result + beatCount.hashCode()
        result = 31 * result + bands.contentHashCode()
        result = 31 * result + source.hashCode()
        result = 31 * result + detectedBpm.hashCode()
        result = 31 * result + bpmConfidence.hashCode()
        result = 31 * result + isBpmLocked.hashCode()
        result = 31 * result + micInputLevel.hashCode()
        return result
    }
}

sealed interface AppScreen {
    data object Home : AppScreen
    data object MicVisualizer : AppScreen
    data class Visualizer(val mode: DiscoMode) : AppScreen
    data object Shake : AppScreen
    data object SyncSetup : AppScreen
    data object SyncLive : AppScreen
    data object Siren : AppScreen
    data object PatternEditor : AppScreen
    data class CustomPatternLive(val pattern: CustomLightPattern) : AppScreen
    data object Soundboard : AppScreen
    data object Options : AppScreen
}
