package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DiscoMode
import com.example.data.PresetLightPattern
import com.example.engine.VoiceRecognitionState
import com.example.ui.components.FloatingToastPill
import com.example.ui.components.HomePresetQuickStrip
import com.example.ui.components.NeonModeIcon
import com.example.ui.components.VoiceListeningBanner
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.DiscoLightsTheme
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonRed
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    micMasterEnabled: Boolean,
    activePreset: PresetLightPattern = PresetLightPattern.NEON_PULSE,
    voiceState: VoiceRecognitionState = VoiceRecognitionState(),
    toastMessage: String? = null,
    onSelectMode: (DiscoMode) -> Unit,
    onSelectPreset: (PresetLightPattern) -> Unit = {},
    onOpenPresetMenu: () -> Unit = {},
    onToggleVoiceCommand: () -> Unit = {},
    onActivateSos: () -> Unit = {}
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
            .testTag("home_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        // Strictly 2-column grid on handhelds; expands cleanly on medium/expanded screens & landscape
        val columns = when {
            maxWidth >= 840.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }
        val isCompactWidth = maxWidth < 380.dp
        val isCompactHeight = maxHeight < 500.dp
        val horizontalPadding = if (isCompactWidth) 12.dp else 16.dp
        val pillHorizontalPad = if (isCompactWidth) 10.dp else 12.dp
        val cardAspectRatio = if (isCompactHeight) 1.38f else 1.20f

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 960.dp)
                .padding(horizontal = horizontalPadding)
        ) {
            Spacer(modifier = Modifier.height(if (isCompactHeight) 6.dp else 12.dp))

            // Sleek dark AMOLED neon header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name).uppercase(),
                        style = if (isCompactWidth) {
                            MaterialTheme.typography.headlineSmall
                        } else {
                            MaterialTheme.typography.headlineMedium
                        },
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (micMasterEnabled) NeonMagenta else NeonCyan)
                        )
                        Text(
                            text = if (micMasterEnabled) "MIC READY" else stringResource(R.string.home_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (micMasterEnabled) NeonMagenta else NeonCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(if (isCompactWidth) 6.dp else 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 1-Tap Emergency SOS LED Flashlight Override pill (48dp touch target)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(NeonRed.copy(alpha = 0.20f))
                            .border(
                                width = 1.4.dp,
                                color = NeonRed.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(24.dp)
                            )
                            .clickable(onClick = onActivateSos)
                            .padding(horizontal = pillHorizontalPad)
                            .testTag("home_sos_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sos,
                            contentDescription = stringResource(R.string.cd_sos_trigger),
                            tint = NeonRed,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.sos_button_label),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = TextPrimary,
                            maxLines = 1
                        )
                    }

                    // Interactive Voice Command trigger pill (48dp minimum touch height)
                    val voiceAccent = if (voiceState.isListening) NeonMagenta else NeonCyan
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                if (voiceState.isListening) NeonMagenta.copy(alpha = 0.24f) else SurfaceCard
                            )
                            .border(
                                width = if (voiceState.isListening) 1.5.dp else 1.dp,
                                color = voiceAccent.copy(alpha = if (voiceState.isListening) 0.9f else 0.55f),
                                shape = RoundedCornerShape(24.dp)
                            )
                            .clickable(onClick = onToggleVoiceCommand)
                            .padding(horizontal = pillHorizontalPad)
                            .testTag("home_voice_command_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = stringResource(R.string.cd_voice_command),
                            tint = voiceAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (voiceState.isListening) "LISTENING" else "VOICE",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            if (voiceState.isListening) {
                Spacer(modifier = Modifier.height(8.dp))
                VoiceListeningBanner(
                    voiceState = voiceState,
                    onStop = onToggleVoiceCommand,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(if (isCompactHeight) 8.dp else 12.dp))

            HomePresetQuickStrip(
                activePreset = activePreset,
                onSelectPreset = onSelectPreset,
                onOpenFullMenu = onOpenPresetMenu
            )

            Spacer(modifier = Modifier.height(if (isCompactHeight) 8.dp else 12.dp))

            // Adaptive Neon Grid for all modes
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(top = 4.dp, bottom = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("home_mode_grid")
            ) {
                items(DiscoMode.entries, key = { it.id }) { mode ->
                    NeonModeCard(
                        mode = mode,
                        aspectRatio = cardAspectRatio,
                        onClick = { onSelectMode(mode) }
                    )
                }
            }
        }

        FloatingToastPill(
            message = toastMessage,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp, start = 16.dp, end = 16.dp)
        )
    }
}

@Composable
private fun NeonModeCard(
    mode: DiscoMode,
    aspectRatio: Float = 1.20f,
    onClick: () -> Unit
) {
    val cardShape = RoundedCornerShape(22.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "card_press_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(cardShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF12121F),
                        Color(0xFF07070E)
                    )
                )
            )
            .drawBehind {
                if (size.width <= 1f || size.height <= 1f) return@drawBehind
                val spotRadius = (size.maxDimension * 0.62f).coerceAtLeast(1f)
                // Soft AMOLED neon ambient spotlight radiating behind each mode icon
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            mode.accentColor.copy(alpha = if (isPressed) 0.34f else 0.18f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.38f),
                        radius = spotRadius
                    ),
                    radius = spotRadius,
                    center = Offset(size.width * 0.5f, size.height * 0.38f)
                )
            }
            .border(
                width = if (isPressed) 1.6.dp else 1.15.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        mode.accentColor.copy(alpha = if (isPressed) 0.95f else 0.65f),
                        mode.accentColor.copy(alpha = 0.16f)
                    )
                ),
                shape = cardShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = mode.accentColor),
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 14.dp)
            .testTag("mode_card_${mode.id}"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            NeonModeIcon(
                mode = mode,
                size = 58.dp
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = mode.title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = mode.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun HomeScreenPreview() {
    DiscoLightsTheme {
        HomeScreen(
            micMasterEnabled = true,
            onSelectMode = {}
        )
    }
}
