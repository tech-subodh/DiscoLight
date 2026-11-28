package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.safeDrawingPadding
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
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalPolice
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SirenSubMode
import com.example.engine.MegaphonePhase
import com.example.engine.MegaphoneState
import com.example.engine.VoiceRecognitionState
import com.example.ui.components.FloatingToastPill
import com.example.ui.components.VoiceListeningBanner
import com.example.ui.components.horizontalModeSwipe
import com.example.ui.components.liquidGlass
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonLime
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonOrange
import com.example.ui.theme.NeonRed
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DiscoUiState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun SirenScreen(
    uiState: DiscoUiState,
    megaphoneState: MegaphoneState,
    isPoliceAudioPlaying: Boolean,
    isMicActive: Boolean,
    voiceState: VoiceRecognitionState,
    onBack: () -> Unit,
    onSwipeNextMode: () -> Unit,
    onSwipePreviousMode: () -> Unit,
    onSelectSubMode: (SirenSubMode) -> Unit,
    onTogglePoliceAudio: () -> Unit,
    onToggleMegaphone: () -> Unit,
    onSetNoiseSuppression: (Boolean) -> Unit,
    onSetAggressiveness: (Int) -> Unit,
    onToggleTorch: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleVoiceCommand: () -> Unit,
    onSirenFlashTick: (Boolean) -> Unit,
    onActivateSos: () -> Unit = {}
) {
    BackHandler { onBack() }

    var timeSec by remember { mutableFloatStateOf(0f) }
    val subMode = uiState.sirenSubMode

    val latestMegaphoneState by androidx.compose.runtime.rememberUpdatedState(megaphoneState)
    val latestOnSirenFlashTick by androidx.compose.runtime.rememberUpdatedState(onSirenFlashTick)

    LaunchedEffect(subMode) {
        var lastNanos = 0L
        var lastFlashState = false
        while (true) {
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0.016f
                else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNanos = nanos
                timeSec += dt

                val flashOn = when (subMode) {
                    SirenSubMode.POLICE -> ((timeSec * 8f).toInt() % 2 == 0)
                    SirenSubMode.EMERGENCY -> ((timeSec * 10f).toInt() % 2 == 0)
                    SirenSubMode.WARNING -> ((timeSec * 4.5f).toInt() % 2 == 0)
                    SirenSubMode.BIOHAZARD -> sin(timeSec * 3.5f) > 0.35f
                    SirenSubMode.FIRE -> false
                    SirenSubMode.MEGAPHONE -> latestMegaphoneState.phase == MegaphonePhase.PLAYING_BACK
                }
                if (flashOn != lastFlashState) {
                    lastFlashState = flashOn
                    latestOnSirenFlashTick(flashOn)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .horizontalModeSwipe(
                enabled = !uiState.isScreenLocked && subMode != SirenSubMode.MEGAPHONE,
                onSwipeNext = onSwipeNextMode,
                onSwipePrevious = onSwipePreviousMode
            )
            .testTag("siren_screen")
    ) {
        // Full-Brightness Siren Visual Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            when (subMode) {
                SirenSubMode.POLICE -> {
                    val phase = (timeSec * 7.5f).toInt() % 4
                    val redHot = phase == 0 || phase == 1
                    val strobePulse = if (((timeSec * 15f).toInt() % 2) == 0) 1f else 0.72f
                    val halfH = size.height / 2f

                    // Top half RED beacon
                    drawRect(
                        color = if (redHot) Color(0xFFFF0026).copy(alpha = strobePulse)
                        else Color(0xFF1A0006),
                        topLeft = Offset.Zero,
                        size = Size(size.width, halfH)
                    )
                    // Bottom half BLUE beacon
                    drawRect(
                        color = if (!redHot) Color(0xFF0055FF).copy(alpha = strobePulse)
                        else Color(0xFF000A22),
                        topLeft = Offset(0f, halfH),
                        size = Size(size.width, halfH)
                    )
                    // Intense white beacon core glow
                    val glowCenter = Offset(size.width / 2f, if (redHot) halfH * 0.5f else halfH * 1.5f)
                    val glowR = (size.minDimension * 0.65f).coerceAtLeast(1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.85f), Color.Transparent),
                            center = glowCenter,
                            radius = glowR
                        ),
                        radius = glowR,
                        center = glowCenter
                    )
                }

                SirenSubMode.EMERGENCY -> {
                    val on = ((timeSec * 9.5f).toInt() % 2) == 0
                    val intense = if (on) 1f else 0.16f
                    drawRect(color = Color(0xFFFF001E).copy(alpha = intense))
                    if (on) {
                        val glowR = (size.maxDimension * 0.6f).coerceAtLeast(1f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White.copy(alpha = 0.75f), Color.Transparent),
                                center = center,
                                radius = glowR
                            ),
                            radius = glowR,
                            center = center
                        )
                    }
                }

                SirenSubMode.WARNING -> {
                    val pulse = 0.25f + 0.75f * abs(sin(timeSec * PI.toFloat() * 2.2f))
                    drawRect(color = Color(0xFFFFB300).copy(alpha = pulse))
                    // Hazard center beacon glow
                    val glowR = (size.minDimension * (0.4f + pulse * 0.4f)).coerceAtLeast(1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFFFF59D), Color(0xFFFF9100), Color.Transparent),
                            center = center,
                            radius = glowR
                        ),
                        radius = (size.minDimension * 0.8f).coerceAtLeast(1f),
                        center = center
                    )
                }

                SirenSubMode.BIOHAZARD -> {
                    val wave = 0.3f + 0.7f * (0.5f + 0.5f * sin(timeSec * 3.8f))
                    drawRect(color = Color(0xFF001404))
                    val bioR = (size.maxDimension * (0.48f + wave * 0.36f)).coerceAtLeast(1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFD4FF00).copy(alpha = wave),
                                Color(0xFF39FF14).copy(alpha = wave * 0.85f),
                                Color(0xFF00B82B).copy(alpha = wave * 0.35f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = bioR
                        ),
                        radius = (size.maxDimension * 0.9f).coerceAtLeast(1f),
                        center = center
                    )
                }

                SirenSubMode.FIRE -> {
                    val flicker1 = 0.5f + 0.5f * sin(timeSec * 11.3f)
                    val flicker2 = 0.5f + 0.5f * sin(timeSec * 17.7f + 1.3f)
                    val flicker3 = 0.5f + 0.5f * sin(timeSec * 7.1f + 2.6f)
                    val intensity = (0.55f + (flicker1 * 0.2f + flicker2 * 0.15f + flicker3 * 0.1f)).coerceIn(0.45f, 1f)

                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF1A0400),
                                Color(0xFFD52B00).copy(alpha = intensity * 0.85f),
                                Color(0xFFFF6D00).copy(alpha = intensity),
                                Color(0xFFFFD600).copy(alpha = intensity)
                            )
                        )
                    )
                    val flameOrigin = Offset(
                        size.width * (0.46f + 0.08f * sin(timeSec * 6f)),
                        size.height * 0.78f
                    )
                    val flameR = (size.maxDimension * (0.45f + flicker2 * 0.22f)).coerceAtLeast(1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFFF176).copy(alpha = intensity),
                                Color(0xFFFF6D00).copy(alpha = intensity * 0.8f),
                                Color.Transparent
                            ),
                            center = flameOrigin,
                            radius = flameR
                        ),
                        radius = (size.maxDimension * 0.72f).coerceAtLeast(1f),
                        center = flameOrigin
                    )
                }

                SirenSubMode.MEGAPHONE -> {
                    drawRect(color = AmoledBlack)
                    val lvl = megaphoneState.audioLevel
                    if (lvl > 0.02f) {
                        val auraCol = when (megaphoneState.phase) {
                            MegaphonePhase.PLAYING_BACK -> NeonLime
                            MegaphonePhase.CAPTURING -> NeonMagenta
                            else -> NeonCyan
                        }
                        val auraR = (size.maxDimension * (0.25f + lvl * 0.45f)).coerceAtLeast(1f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(auraCol.copy(alpha = 0.45f * lvl), Color.Transparent),
                                center = center,
                                radius = auraR
                            ),
                            radius = (size.maxDimension * 0.7f).coerceAtLeast(1f),
                            center = center
                        )
                    }
                }
            }
        }

        if (uiState.options.lowBrightness) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.58f))
            )
        }

        // Top Bar (Liquid Glass)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .liquidGlass(shape = RoundedCornerShape(24.dp))
                    .padding(end = 14.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("siren_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = Color.White
                    )
                }
                Text(
                    text = subMode.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                // Optional synthesized Police Siren audio button
                if (subMode == SirenSubMode.POLICE) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                activeTint = if (isPoliceAudioPlaying) NeonBlue else null
                            )
                            .clickable(onClick = onTogglePoliceAudio)
                            .testTag("police_siren_audio_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPoliceAudioPlaying) Icons.AutoMirrored.Rounded.VolumeUp
                            else Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = "Toggle Police Siren Audio",
                            tint = Color.White
                        )
                    }
                }

                // Conditional Master Mic button (when enabled in Options & not in Megaphone)
                if (uiState.options.enableMicButtonInAllModes && subMode != SirenSubMode.MEGAPHONE) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                activeTint = if (isMicActive) NeonMagenta else null
                            )
                            .clickable(onClick = onToggleMic)
                            .testTag("siren_mic_toggle_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isMicActive) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                            contentDescription = stringResource(R.string.cd_mic_toggle),
                            tint = if (isMicActive) NeonMagenta else Color.White
                        )
                    }
                }

                // Voice Command button (Liquid Glass)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            activeTint = if (voiceState.isListening) NeonCyan else null
                        )
                        .clickable(onClick = onToggleVoiceCommand)
                        .testTag("voice_command_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = stringResource(R.string.cd_voice_command),
                        tint = if (voiceState.isListening) NeonCyan else Color.White
                    )
                }

                // Emergency SOS LED override button
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            activeTint = NeonRed
                        )
                        .clickable(onClick = onActivateSos)
                        .testTag("siren_sos_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sos,
                        contentDescription = stringResource(R.string.cd_sos_trigger),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Torch toggle
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            activeTint = if (uiState.torchEnabled) NeonAmber else null
                        )
                        .clickable(onClick = onToggleTorch)
                        .testTag("siren_torch_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (uiState.torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                        contentDescription = stringResource(R.string.cd_torch_toggle),
                        tint = if (uiState.torchEnabled) NeonAmber else Color.White
                    )
                }
            }
        }

        VoiceListeningBanner(
            voiceState = voiceState,
            onStop = onToggleVoiceCommand,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(top = 68.dp, start = 16.dp, end = 16.dp)
        )

        // Megaphone Interactive Console when MEGAPHONE sub-mode is active
        if (subMode == SirenSubMode.MEGAPHONE) {
            MegaphoneConsoleCard(
                state = megaphoneState,
                onToggleMegaphone = onToggleMegaphone,
                onSetNoiseSuppression = onSetNoiseSuppression,
                onSetAggressiveness = onSetAggressiveness,
                modifier = Modifier
                    .align(Alignment.Center)
                    .safeDrawingPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 72.dp, bottom = 84.dp)
            )
        }

        FloatingToastPill(
            message = uiState.toastMessage,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(top = 74.dp, start = 16.dp, end = 16.dp)
        )

        // Dedicated Bottom Icon Bar to switch between all 6 Siren/Megaphone sub-modes
        SirenBottomModeBar(
            selected = subMode,
            onSelect = onSelectSubMode,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 10.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun MegaphoneConsoleCard(
    state: MegaphoneState,
    onToggleMegaphone: () -> Unit,
    onSetNoiseSuppression: (Boolean) -> Unit,
    onSetAggressiveness: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val phaseText = when (state.phase) {
        MegaphonePhase.OFF -> stringResource(R.string.megaphone_off)
        MegaphonePhase.LISTENING -> stringResource(R.string.megaphone_listening)
        MegaphonePhase.CAPTURING -> stringResource(R.string.megaphone_capturing)
        MegaphonePhase.PLAYING_BACK -> stringResource(R.string.megaphone_playing)
    }
    val phaseColor = when (state.phase) {
        MegaphonePhase.OFF -> TextSecondary
        MegaphonePhase.LISTENING -> NeonCyan
        MegaphonePhase.CAPTURING -> NeonMagenta
        MegaphonePhase.PLAYING_BACK -> NeonLime
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(SurfaceCard.copy(alpha = 0.94f))
            .border(1.2.dp, phaseColor.copy(alpha = 0.6f), RoundedCornerShape(26.dp))
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
            .testTag("megaphone_console"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.megaphone_title),
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.megaphone_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Big ON / OFF Toggle Button
        Button(
            onClick = onToggleMegaphone,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("megaphone_power_button"),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (state.isEnabled) NeonMagenta else NeonCyan,
                contentColor = AmoledBlack
            )
        ) {
            Icon(
                imageVector = Icons.Rounded.Campaign,
                contentDescription = null,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (state.isEnabled) "MEGAPHONE ON · TAP TO STOP" else "TURN MEGAPHONE ON",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Live status + Audio Level Indicator Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = phaseText,
                style = MaterialTheme.typography.labelLarge,
                color = phaseColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${(state.audioLevel * 100).toInt()}%",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { state.audioLevel.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(6.dp))
                .testTag("megaphone_audio_level_bar"),
            color = phaseColor,
            trackColor = Color.White.copy(alpha = 0.12f)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Additional Noise Suppression Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clickable { onSetNoiseSuppression(!state.noiseSuppressionEnabled) }
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.megaphone_noise_suppression),
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = state.noiseSuppressionEnabled,
                onCheckedChange = onSetNoiseSuppression,
                modifier = Modifier.testTag("megaphone_noise_suppression_switch"),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = AmoledBlack,
                    checkedTrackColor = NeonCyan
                )
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Aggressiveness Slider (0..100%)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.megaphone_aggressiveness),
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${state.aggressiveness}%",
                style = MaterialTheme.typography.labelLarge,
                color = NeonCyan
            )
        }
        Slider(
            value = state.aggressiveness.toFloat(),
            onValueChange = { onSetAggressiveness(it.toInt()) },
            valueRange = 0f..100f,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("megaphone_aggressiveness_slider"),
            colors = SliderDefaults.colors(
                thumbColor = NeonCyan,
                activeTrackColor = NeonCyan,
                inactiveTrackColor = Color.White.copy(alpha = 0.16f)
            )
        )
    }
}

@Composable
private fun SirenBottomModeBar(
    selected: SirenSubMode,
    onSelect: (SirenSubMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val items: List<Pair<SirenSubMode, ImageVector>> = listOf(
        SirenSubMode.POLICE to Icons.Rounded.LocalPolice,
        SirenSubMode.EMERGENCY to Icons.Rounded.Emergency,
        SirenSubMode.WARNING to Icons.Rounded.Warning,
        SirenSubMode.BIOHAZARD to Icons.Rounded.Science,
        SirenSubMode.FIRE to Icons.Rounded.LocalFireDepartment,
        SirenSubMode.MEGAPHONE to Icons.Rounded.Campaign
    )

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val needsHorizontalScroll = maxWidth < 330.dp
        val rowModifier = if (needsHorizontalScroll) {
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp, vertical = 4.dp)
        } else {
            Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(horizontal = 4.dp, vertical = 4.dp)
        }

        Row(
            modifier = rowModifier.testTag("siren_bottom_bar"),
            horizontalArrangement = if (needsHorizontalScroll) Arrangement.spacedBy(8.dp) else Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (mode, icon) ->
                val isSelected = mode == selected
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            activeTint = if (isSelected) mode.accent else null
                        )
                        .clickable { onSelect(mode) }
                        .testTag("siren_submode_${mode.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = mode.displayName,
                        tint = if (isSelected) mode.accent else Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}
