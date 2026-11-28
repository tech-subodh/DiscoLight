package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AudioInputMode
import com.example.data.ColorPaletteTheme
import com.example.data.DiscoOptions
import com.example.data.HapticPattern
import com.example.data.HapticSyncMode
import com.example.data.StrobeBpmSubdivision
import com.example.data.VisualizerShape
import com.example.ui.components.VisualizerShapePreviewCanvas
import com.example.ui.components.visualizerShapeIcon
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonLime
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun OptionsScreen(
    options: DiscoOptions,
    currentTrackTitle: String,
    onBack: () -> Unit,
    onSelectAudioInput: (AudioInputMode) -> Unit,
    onToggleMasterMic: (Boolean) -> Unit,
    onUpdateMicInputSensitivity: (Int) -> Unit,
    onSelectMicEnvironmentPreset: (String, Int) -> Unit,
    onUpdateBeatSensitivity: (Int) -> Unit,
    onUpdateBassTrebleBalance: (Int) -> Unit,
    onToggleStrobeAutoBpmSync: (Boolean) -> Unit,
    onSelectStrobeBpmSubdivision: (StrobeBpmSubdivision) -> Unit,
    onSelectVisualizerShape: (VisualizerShape) -> Unit = {},
    onSelectColorPaletteTheme: (ColorPaletteTheme) -> Unit,
    onToggleRhythmHaptics: (Boolean) -> Unit,
    onSelectHapticSyncMode: (HapticSyncMode) -> Unit,
    onSelectHapticPattern: (HapticPattern) -> Unit,
    onUpdateHapticStrength: (Int, Boolean) -> Unit,
    onUpdateOption: ((DiscoOptions) -> DiscoOptions) -> Unit,
    onPickLocalAudio: () -> Unit
) {
    BackHandler { onBack() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
            .testTag("options_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("options_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.options_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Master Microphone Control Highlight Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(SurfaceCard)
                    .border(
                        1.4.dp,
                        if (options.enableMicButtonInAllModes) NeonMagenta.copy(alpha = 0.7f) else HairlineBorder,
                        RoundedCornerShape(20.dp)
                    )
                    .clickable { onToggleMasterMic(!options.enableMicButtonInAllModes) }
                    .padding(16.dp)
                    .testTag("option_master_mic_card"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = if (options.enableMicButtonInAllModes) NeonMagenta else TextSecondary,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.options_master_mic),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.options_master_mic_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = options.enableMicButtonInAllModes,
                    onCheckedChange = onToggleMasterMic,
                    modifier = Modifier.testTag("switch_master_mic_all_modes"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = AmoledBlack,
                        checkedTrackColor = NeonMagenta
                    )
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Dedicated Microphone Input Sensitivity Calibration Card (Loud Club <-> Quiet Room)
            MicInputSensitivityCard(
                micSensitivity = options.micInputSensitivity,
                onUpdateMicSensitivity = onUpdateMicInputSensitivity,
                onSelectEnvironmentPreset = onSelectMicEnvironmentPreset
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Audio Input Radio Group
            SectionHeader(title = stringResource(R.string.options_audio_input))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(SurfaceCard)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
                    .padding(vertical = 6.dp)
            ) {
                AudioInputOptionRow(
                    title = stringResource(R.string.options_audio_mic),
                    selected = options.audioInputMode == AudioInputMode.MICROPHONE,
                    onClick = { onSelectAudioInput(AudioInputMode.MICROPHONE) },
                    testTag = "radio_audio_mic"
                )
                HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))
                AudioInputOptionRow(
                    title = stringResource(R.string.options_audio_player),
                    selected = options.audioInputMode == AudioInputMode.MUSIC_PLAYER,
                    onClick = { onSelectAudioInput(AudioInputMode.MUSIC_PLAYER) },
                    testTag = "radio_audio_player"
                )
                HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))
                AudioInputOptionRow(
                    title = stringResource(R.string.options_audio_auto),
                    selected = options.audioInputMode == AudioInputMode.AUTO,
                    onClick = { onSelectAudioInput(AudioInputMode.AUTO) },
                    testTag = "radio_audio_auto"
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Local Audio File Picker Row (SAF zero-permission)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SurfaceCard)
                    .border(1.dp, NeonCyan.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                    .clickable(onClick = onPickLocalAudio)
                    .padding(16.dp)
                    .testTag("option_pick_local_music"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.AudioFile,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.options_pick_music),
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Active: $currentTrackTitle",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NeonCyan
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Global Beat Detection Sensitivity & Bass vs Treble Calibration
            SectionHeader(title = stringResource(R.string.options_beat_section))
            BeatSensitivityCalibrationCard(
                beatSensitivity = options.beatDetectionSensitivity,
                bassTrebleBalance = options.bassTrebleBalance,
                strobeAutoBpmSync = options.strobeAutoBpmSync,
                strobeBpmSubdivision = options.strobeBpmSubdivision,
                onUpdateBeatSensitivity = onUpdateBeatSensitivity,
                onUpdateBassTrebleBalance = onUpdateBassTrebleBalance,
                onToggleStrobeAutoBpmSync = onToggleStrobeAutoBpmSync,
                onSelectStrobeBpmSubdivision = onSelectStrobeBpmSubdivision
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Visualizer Shape Selector (Circle Wave, Vertical Bars, Particle Burst, etc.)
            SectionHeader(title = stringResource(R.string.options_shape_section))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(SurfaceCard)
                    .border(
                        1.dp,
                        options.visualizerShape.accentColor.copy(alpha = 0.45f),
                        RoundedCornerShape(20.dp)
                    )
                    .padding(14.dp)
                    .testTag("options_visualizer_shape_section"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = visualizerShapeIcon(options.visualizerShape),
                        contentDescription = null,
                        tint = options.visualizerShape.accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.options_shape_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }

                VisualizerShape.entries.chunked(2).forEach { rowShapes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowShapes.forEach { shape ->
                            val isSelected = options.visualizerShape == shape
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isSelected) shape.accentColor.copy(alpha = 0.14f)
                                        else AmoledBlack.copy(alpha = 0.55f)
                                    )
                                    .border(
                                        width = if (isSelected) 1.6.dp else 1.dp,
                                        color = if (isSelected) shape.accentColor else HairlineBorder,
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .clickable { onSelectVisualizerShape(shape) }
                                    .padding(10.dp)
                                    .testTag("options_shape_${shape.name.lowercase()}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(AmoledBlack)
                                        .border(0.75.dp, HairlineBorder, RoundedCornerShape(10.dp))
                                ) {
                                    VisualizerShapePreviewCanvas(
                                        shape = shape,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = shape.accentColor,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(16.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = shape.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) shape.accentColor else TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = shape.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (rowShapes.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Global Color Palette Theme Selector
            SectionHeader(title = stringResource(R.string.options_palette_section))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(SurfaceCard)
                    .border(
                        1.dp,
                        options.colorPaletteTheme.accentColor.copy(alpha = 0.45f),
                        RoundedCornerShape(20.dp)
                    )
                    .padding(14.dp)
                    .testTag("options_color_palette_section"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = options.colorPaletteTheme.accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.options_palette_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }

                ColorPaletteTheme.entries.forEach { theme ->
                    ColorPaletteThemeCard(
                        theme = theme,
                        selected = options.colorPaletteTheme == theme,
                        onClick = { onSelectColorPaletteTheme(theme) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Rhythm-Synced Haptic Feedback Section
            SectionHeader(title = stringResource(R.string.options_haptics_section))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(SurfaceCard)
                    .border(
                        width = if (options.rhythmHapticsEnabled) 1.5.dp else 1.dp,
                        color = if (options.rhythmHapticsEnabled) NeonLime.copy(alpha = 0.72f) else HairlineBorder,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .padding(vertical = 8.dp)
                    .testTag("options_rhythm_haptics_section")
            ) {
                // Master Rhythm-Synced Haptic Feedback Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleRhythmHaptics(!options.rhythmHapticsEnabled) }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("option_rhythm_haptics_toggle_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Vibration,
                        contentDescription = null,
                        tint = if (options.rhythmHapticsEnabled) NeonLime else TextSecondary,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.options_rhythm_haptics_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.options_rhythm_haptics_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = options.rhythmHapticsEnabled,
                        onCheckedChange = onToggleRhythmHaptics,
                        modifier = Modifier.testTag("switch_rhythm_haptics"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AmoledBlack,
                            checkedTrackColor = NeonLime,
                            uncheckedThumbColor = TextSecondary
                        )
                    )
                }

                OptionDivider()

                // Rhythm Sync Source 3-Way Selector (Auto / Strobe / Music)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.options_haptic_sync_source),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = options.hapticSyncMode.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (options.rhythmHapticsEnabled) NeonLime else TextSecondary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HapticSyncMode.entries.forEach { syncMode ->
                            val selected = options.hapticSyncMode == syncMode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) NeonLime.copy(alpha = 0.20f)
                                        else AmoledBlack.copy(alpha = 0.55f)
                                    )
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) NeonLime else HairlineBorder,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onSelectHapticSyncMode(syncMode) }
                                    .testTag("haptic_sync_${syncMode.shortLabel.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = syncMode.shortLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) NeonLime else TextPrimary
                                )
                            }
                        }
                    }

                    Text(
                        text = options.hapticSyncMode.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }

                OptionDivider()

                HapticPattern.entries.forEachIndexed { index, pattern ->
                    val selected = options.hapticPattern == pattern
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectHapticPattern(pattern) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("haptic_pattern_${pattern.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { onSelectHapticPattern(pattern) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = NeonLime,
                                unselectedColor = TextSecondary
                            )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pattern.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) NeonLime else TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = pattern.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Vibration,
                                contentDescription = null,
                                tint = NeonLime,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(20.dp)
                            )
                        }
                    }
                    if (index < HapticPattern.entries.lastIndex) {
                        OptionDivider()
                    }
                }

                OptionDivider()

                // Haptic Strength Slider (20–100%)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.options_haptic_strength),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "${options.hapticStrength}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = NeonLime
                        )
                    }
                    Slider(
                        value = options.hapticStrength.toFloat(),
                        onValueChange = { onUpdateHapticStrength(it.toInt(), false) },
                        onValueChangeFinished = {
                            onUpdateHapticStrength(options.hapticStrength, true)
                        },
                        valueRange = 20f..100f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("slider_haptic_strength"),
                        colors = SliderDefaults.colors(
                            thumbColor = NeonLime,
                            activeTrackColor = NeonLime,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                        )
                    )
                    Text(
                        text = stringResource(R.string.options_haptic_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Display & Controls Toggles
            SectionHeader(title = stringResource(R.string.options_display_controls))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(SurfaceCard)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
                    .padding(vertical = 4.dp)
            ) {
                OptionSwitchRow(
                    title = stringResource(R.string.options_low_brightness),
                    subtitle = stringResource(R.string.options_low_brightness_desc),
                    checked = options.lowBrightness,
                    onCheckedChange = { v -> onUpdateOption { it.copy(lowBrightness = v) } },
                    testTag = "switch_low_brightness"
                )
                OptionDivider()
                OptionSwitchRow(
                    title = stringResource(R.string.options_rotate_screen),
                    checked = options.rotateScreen,
                    onCheckedChange = { v -> onUpdateOption { it.copy(rotateScreen = v) } },
                    testTag = "switch_rotate_screen"
                )
                OptionDivider()
                OptionSwitchRow(
                    title = stringResource(R.string.options_hide_nav),
                    checked = options.hideNavButtons,
                    onCheckedChange = { v -> onUpdateOption { it.copy(hideNavButtons = v) } },
                    testTag = "switch_hide_nav"
                )
                OptionDivider()
                OptionSwitchRow(
                    title = stringResource(R.string.options_invisible_buttons),
                    subtitle = stringResource(R.string.options_invisible_buttons_desc),
                    checked = options.invisibleButtons,
                    onCheckedChange = { v -> onUpdateOption { it.copy(invisibleButtons = v) } },
                    testTag = "switch_invisible_buttons"
                )
                OptionDivider()
                OptionSwitchRow(
                    title = stringResource(R.string.options_screen_lock),
                    checked = options.screenLockButton,
                    onCheckedChange = { v -> onUpdateOption { it.copy(screenLockButton = v) } },
                    testTag = "switch_screen_lock_button"
                )
                OptionDivider()
                OptionSwitchRow(
                    title = stringResource(R.string.options_player_controls),
                    checked = options.playerControlButtons,
                    onCheckedChange = { v -> onUpdateOption { it.copy(playerControlButtons = v) } },
                    testTag = "switch_player_controls"
                )
                OptionDivider()
                OptionSwitchRow(
                    title = stringResource(R.string.options_keep_awake),
                    checked = options.keepScreenAwake,
                    onCheckedChange = { v -> onUpdateOption { it.copy(keepScreenAwake = v) } },
                    testTag = "switch_keep_awake"
                )
                OptionDivider()
                OptionSwitchRow(
                    title = stringResource(R.string.options_large_palette),
                    subtitle = stringResource(R.string.options_large_palette_desc),
                    checked = options.largePalette,
                    onCheckedChange = { v -> onUpdateOption { it.copy(largePalette = v) } },
                    testTag = "switch_large_palette"
                )
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}

@Composable
private fun MicInputSensitivityCard(
    micSensitivity: Int,
    onUpdateMicSensitivity: (Int) -> Unit,
    onSelectEnvironmentPreset: (String, Int) -> Unit
) {
    val loudLabel = stringResource(R.string.mic_env_loud)
    val normalLabel = stringResource(R.string.mic_env_normal)
    val quietLabel = stringResource(R.string.mic_env_quiet)
    val envLabel = when {
        micSensitivity <= 32 -> loudLabel
        micSensitivity <= 70 -> normalLabel
        else -> quietLabel
    }
    val norm = (micSensitivity.coerceIn(1, 100) - 1) / 99f
    val gainDb = (-11.0f + norm * 23.5f).roundToInt()
    val gainDbText = if (gainDb >= 0) "+${gainDb} dB" else "${gainDb} dB"
    val cdSlider = stringResource(R.string.cd_mic_sensitivity_slider)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceCard)
            .border(1.2.dp, NeonMagenta.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
            .padding(16.dp)
            .testTag("options_mic_sensitivity_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = NeonMagenta,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = stringResource(R.string.mic_sensitivity_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "$envLabel · $micSensitivity% ($gainDbText)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = NeonMagenta,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("options_mic_sensitivity_readout")
            )
        }

        Text(
            text = stringResource(R.string.mic_sensitivity_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )

        Column {
            Slider(
                value = micSensitivity.toFloat(),
                onValueChange = { onUpdateMicSensitivity(it.roundToInt()) },
                valueRange = 1f..100f,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "$cdSlider: $micSensitivity%" }
                    .testTag("slider_mic_input_sensitivity"),
                colors = SliderDefaults.colors(
                    thumbColor = NeonMagenta,
                    activeTrackColor = NeonMagenta,
                    inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.mic_scale_loud),
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan
                )
                Text(
                    text = stringResource(R.string.mic_scale_balanced),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = stringResource(R.string.mic_scale_quiet),
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonMagenta
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val envPresets = listOf(
                Triple("loud", loudLabel, 22),
                Triple("normal", normalLabel, 55),
                Triple("quiet", quietLabel, 86)
            )
            envPresets.forEach { (key, label, targetVal) ->
                val isMatch = kotlin.math.abs(micSensitivity - targetVal) <= 10
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isMatch) NeonMagenta.copy(alpha = 0.22f)
                            else AmoledBlack.copy(alpha = 0.55f)
                        )
                        .border(
                            width = if (isMatch) 1.5.dp else 1.dp,
                            color = if (isMatch) NeonMagenta else HairlineBorder,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelectEnvironmentPreset(label, targetVal) }
                        .testTag("mic_env_$key"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isMatch) NeonMagenta else TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = NeonCyan,
        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
    )
}

@Composable
private fun AudioInputOptionRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = NeonCyan,
                unselectedColor = TextSecondary
            )
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary
        )
    }
}

@Composable
private fun OptionSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = AmoledBlack,
                checkedTrackColor = NeonCyan,
                uncheckedThumbColor = TextSecondary
            )
        )
    }
}

@Composable
private fun ColorPaletteThemeCard(
    theme: ColorPaletteTheme,
    selected: Boolean,
    onClick: () -> Unit
) {
    val cardShape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(
                if (selected) theme.accentColor.copy(alpha = 0.14f)
                else AmoledBlack.copy(alpha = 0.55f)
            )
            .border(
                width = if (selected) 1.6.dp else 1.dp,
                color = if (selected) theme.accentColor else HairlineBorder,
                shape = cardShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("color_palette_${theme.name.lowercase()}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = theme.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) theme.accentColor else TextPrimary
                )
                Text(
                    text = theme.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            if (selected) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "${theme.displayName} selected",
                    tint = theme.accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Vivid glowing gradient bar + individual color swatch dots
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(Brush.horizontalGradient(theme.previewGradientColors))
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            theme.swatches.take(8).forEach { swatch ->
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(swatch.color)
                        .border(0.75.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                )
            }
        }
    }
}

@Composable
private fun BeatSensitivityCalibrationCard(
    beatSensitivity: Int,
    bassTrebleBalance: Int,
    strobeAutoBpmSync: Boolean,
    strobeBpmSubdivision: StrobeBpmSubdivision,
    onUpdateBeatSensitivity: (Int) -> Unit,
    onUpdateBassTrebleBalance: (Int) -> Unit,
    onToggleStrobeAutoBpmSync: (Boolean) -> Unit,
    onSelectStrobeBpmSubdivision: (StrobeBpmSubdivision) -> Unit
) {
    val aggressionLabel = when {
        beatSensitivity < 30 -> "Calm"
        beatSensitivity < 60 -> "Balanced"
        beatSensitivity < 85 -> "Punchy"
        else -> "Hyper"
    }
    val freqLabel = when {
        bassTrebleBalance <= 20 -> "Sub-Bass"
        bassTrebleBalance <= 42 -> "Bass Focus"
        bassTrebleBalance <= 58 -> "Full Range"
        bassTrebleBalance <= 80 -> "Treble Focus"
        else -> "Crisp Treble"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceCard)
            .border(1.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            .padding(16.dp)
            .testTag("options_beat_sensitivity_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = NeonCyan,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = stringResource(R.string.options_beat_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        // Slider 1: Global Peak Aggression (1..100%)
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.options_beat_aggression),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "$aggressionLabel · $beatSensitivity%",
                    style = MaterialTheme.typography.labelLarge,
                    color = NeonCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Slider(
                value = beatSensitivity.toFloat(),
                onValueChange = { onUpdateBeatSensitivity(it.toInt()) },
                valueRange = 1f..100f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("slider_beat_detection_sensitivity"),
                colors = SliderDefaults.colors(
                    thumbColor = NeonCyan,
                    activeTrackColor = NeonCyan,
                    inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "CALM",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = "AGGRESSIVE",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }

        HorizontalDivider(color = HairlineBorder)

        // Slider 2: Bass vs Treble Frequency Bias (0..100)
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.options_beat_freq_balance),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = freqLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = NeonMagenta,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Slider(
                value = bassTrebleBalance.toFloat(),
                onValueChange = { onUpdateBassTrebleBalance(it.toInt()) },
                valueRange = 0f..100f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("slider_bass_treble_balance"),
                colors = SliderDefaults.colors(
                    thumbColor = NeonMagenta,
                    activeTrackColor = NeonMagenta,
                    inactiveTrackColor = NeonCyan.copy(alpha = 0.28f)
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "BASS (KICK)",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan
                )
                Text(
                    text = "BALANCED",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = "TREBLE (HATS)",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonMagenta
                )
            }
        }

        // Quick 1-Tap Calibration Presets
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val presets = listOf(
                Triple("Bass Heavy", 68, 12),
                Triple("Balanced", 55, 50),
                Triple("Treble Crisp", 75, 88)
            )
            presets.forEach { (label, sens, bal) ->
                val isMatch = kotlin.math.abs(beatSensitivity - sens) <= 6 &&
                    kotlin.math.abs(bassTrebleBalance - bal) <= 8
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isMatch) NeonCyan.copy(alpha = 0.20f)
                            else AmoledBlack.copy(alpha = 0.55f)
                        )
                        .border(
                            width = if (isMatch) 1.4.dp else 1.dp,
                            color = if (isMatch) NeonCyan else HairlineBorder,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable {
                            onUpdateBeatSensitivity(sens)
                            onUpdateBassTrebleBalance(bal)
                        }
                        .testTag("preset_${label.lowercase().replace(" ", "_")}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isMatch) NeonCyan else TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        HorizontalDivider(color = HairlineBorder)

        // Ambient Mic BPM Auto-Sync Strobe Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clickable { onToggleStrobeAutoBpmSync(!strobeAutoBpmSync) }
                .padding(vertical = 4.dp)
                .testTag("option_strobe_auto_bpm_row"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.options_bpm_sync_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.options_bpm_sync_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Switch(
                checked = strobeAutoBpmSync,
                onCheckedChange = onToggleStrobeAutoBpmSync,
                modifier = Modifier.testTag("switch_strobe_auto_bpm_sync"),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = AmoledBlack,
                    checkedTrackColor = NeonCyan,
                    uncheckedThumbColor = TextSecondary
                )
            )
        }

        // Strobe BPM Subdivision Multiplier (1/2x, 1x, 2x, 4x)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.options_bpm_subdivision_label),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strobeBpmSubdivision.displayName,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (strobeAutoBpmSync) NeonCyan else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StrobeBpmSubdivision.entries.forEach { sub ->
                    val selected = strobeBpmSubdivision == sub
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (selected) NeonCyan.copy(alpha = 0.22f)
                                else AmoledBlack.copy(alpha = 0.55f)
                            )
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) NeonCyan else HairlineBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onSelectStrobeBpmSubdivision(sub) }
                            .testTag("bpm_subdivision_${sub.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = sub.shortLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (selected) NeonCyan else TextPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionDivider() {
    HorizontalDivider(
        color = HairlineBorder,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}
