package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.HighlightOff
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.SosStrobeState
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonRed
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Full-screen high-contrast Emergency SOS override overlay.
 * Completely overrides any active visualizer canvas underneath and flashes in exact 1:1 sync
 * with the International Morse Code (··· --- ···) LED flashlight signal.
 */
@Composable
fun SosEmergencyOverlay(
    sosState: SosStrobeState,
    onStopSos: () -> Unit,
    onToggleScreenBeacon: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onStopSos)

    val beaconFlashVisible = sosState.isLightOn && sosState.screenBeaconEnabled
    val activeRedGlow by animateColorAsState(
        targetValue = if (sosState.isLightOn) NeonRed else NeonRed.copy(alpha = 0.35f),
        animationSpec = tween(durationMillis = 65),
        label = "sos_red_glow"
    )

    val stopDescription = stringResource(R.string.cd_sos_stop)
    val beaconToggleDescription = stringResource(R.string.cd_sos_screen_beacon)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AmoledBlack)
            // Intercept all touch events so underlying visualizer cannot receive taps or swipes
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .testTag("sos_emergency_overlay")
    ) {
        // Synchronized Emergency Strobe Canvas (pure AMOLED black when OFF or in LED-Only mode)
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            drawRect(color = AmoledBlack)
            if (beaconFlashVisible) {
                drawRect(color = NeonRed.copy(alpha = 0.88f))
                val flashR = (size.maxDimension * 0.72f).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.94f),
                            NeonRed.copy(alpha = 0.82f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = flashR
                    ),
                    radius = flashR,
                    center = center
                )
            } else if (sosState.isLightOn && !sosState.screenBeaconEnabled) {
                // Subtle low-power edge indicator in LED-Only mode so user knows LED is transmitting
                val edgeR = (size.minDimension * 0.42f).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            NeonRed.copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = edgeR
                    ),
                    radius = edgeR,
                    center = center
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            val isLandscapeTwoPane = maxWidth >= 560.dp && maxHeight < 500.dp
            val isCompactHeight = maxHeight < 580.dp
            val letterFontSize = if (isCompactHeight) 38.sp else 54.sp
            val sosBadgeSize = if (isCompactHeight) 52.dp else 72.dp
            val sosIconSize = if (isCompactHeight) 30.dp else 40.dp

            val statusHeader: @Composable () -> Unit = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.widthIn(max = 520.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(AmoledBlack.copy(alpha = 0.78f))
                            .border(1.4.dp, activeRedGlow, RoundedCornerShape(22.dp))
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (sosState.isLightOn) Color.White else NeonRed)
                        )
                        Text(
                            text = stringResource(R.string.sos_override_badge),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            letterSpacing = 1.2.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(SurfaceCard.copy(alpha = 0.84f))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = if (sosState.hasHardwareFlash) Icons.Rounded.FlashlightOn else Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = if (sosState.hasHardwareFlash) NeonAmber else NeonRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (sosState.hasHardwareFlash) {
                                "${stringResource(R.string.sos_led_active)} · CYCLE #${sosState.cycleCount.coerceAtLeast(1)}"
                            } else {
                                "${stringResource(R.string.sos_screen_only)} · CYCLE #${sosState.cycleCount.coerceAtLeast(1)}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            val morseCard: @Composable (Modifier) -> Unit = { cardModifier ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 10.dp else 18.dp),
                    modifier = cardModifier
                        .widthIn(max = 520.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(AmoledBlack.copy(alpha = if (beaconFlashVisible) 0.56f else 0.82f))
                        .border(
                            width = if (sosState.isLightOn) 2.dp else 1.2.dp,
                            color = if (sosState.isLightOn) Color.White else NeonRed.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(28.dp)
                        )
                        .padding(
                            horizontal = 20.dp,
                            vertical = if (isCompactHeight) 16.dp else 28.dp
                        )
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(sosBadgeSize)
                            .clip(CircleShape)
                            .background(if (sosState.isLightOn) NeonRed else NeonRed.copy(alpha = 0.18f))
                            .border(2.dp, if (sosState.isLightOn) Color.White else NeonRed, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sos,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(sosIconSize)
                        )
                    }

                    // S · O · S Letter Indicator Row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 16.dp else 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val activeGroup = when (sosState.activeSymbolIndex) {
                            in 0..2 -> 0
                            in 3..5 -> 1
                            in 6..8 -> 2
                            else -> -1
                        }
                        listOf("S", "O", "S").forEachIndexed { groupIdx, letter ->
                            val isGroupHot = sosState.isLightOn && activeGroup == groupIdx
                            Text(
                                text = letter,
                                fontSize = letterFontSize,
                                fontWeight = FontWeight.Black,
                                color = when {
                                    isGroupHot -> Color.White
                                    activeGroup == groupIdx -> NeonRed
                                    else -> TextPrimary.copy(alpha = 0.32f)
                                }
                            )
                        }
                    }

                    // Live 9-Element International Morse Code Strip (···  ---  ···)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MorseGroupStrip(
                            indices = 0..2,
                            isDash = false,
                            activeIndex = sosState.activeSymbolIndex,
                            isLightOn = sosState.isLightOn
                        )
                        MorseGroupStrip(
                            indices = 3..5,
                            isDash = true,
                            activeIndex = sosState.activeSymbolIndex,
                            isLightOn = sosState.isLightOn
                        )
                        MorseGroupStrip(
                            indices = 6..8,
                            isDash = false,
                            activeIndex = sosState.activeSymbolIndex,
                            isLightOn = sosState.isLightOn
                        )
                    }

                    Text(
                        text = stringResource(R.string.sos_suspended_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            val actionControls: @Composable (Modifier) -> Unit = { controlsModifier ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = controlsModifier.widthIn(max = 460.dp)
                ) {
                    // Screen Beacon vs LED-Only Power Saver Toggle
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(SurfaceCard.copy(alpha = 0.88f))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(24.dp))
                            .clickable(onClick = onToggleScreenBeacon)
                            .semantics { contentDescription = beaconToggleDescription }
                            .testTag("sos_screen_beacon_toggle")
                            .padding(horizontal = 16.dp)
                    ) {
                        Icon(
                            imageVector = if (sosState.screenBeaconEnabled) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            tint = if (sosState.screenBeaconEnabled) NeonAmber else TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (sosState.screenBeaconEnabled) {
                                stringResource(R.string.sos_screen_beacon_on)
                            } else {
                                stringResource(R.string.sos_led_only_mode)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Primary High-Contrast STOP SOS Button
                    Button(
                        onClick = onStopSos,
                        shape = RoundedCornerShape(28.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = AmoledBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .semantics { contentDescription = stopDescription }
                            .testTag("sos_stop_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HighlightOff,
                            contentDescription = null,
                            tint = NeonRed,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.sos_stop_resume),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = AmoledBlack,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (isLandscapeTwoPane) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    morseCard(Modifier.weight(1.1f))
                    Column(
                        modifier = Modifier.weight(0.9f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        statusHeader()
                        actionControls(Modifier.fillMaxWidth())
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .defaultMinSize(minHeight = maxHeight),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    statusHeader()
                    Spacer(modifier = Modifier.height(12.dp))
                    morseCard(Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(12.dp))
                    actionControls(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun MorseGroupStrip(
    indices: IntRange,
    isDash: Boolean,
    activeIndex: Int,
    isLightOn: Boolean
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (idx in indices) {
            val isCurrentLit = isLightOn && activeIndex == idx
            val isPassed = activeIndex > idx
            val fillColor = when {
                isCurrentLit -> Color.White
                isPassed -> NeonRed.copy(alpha = 0.75f)
                else -> Color.White.copy(alpha = 0.22f)
            }
            Box(
                modifier = Modifier
                    .width(if (isDash) 26.dp else 11.dp)
                    .height(11.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(fillColor)
                    .then(
                        if (isCurrentLit) {
                            Modifier.border(1.5.dp, NeonRed, RoundedCornerShape(6.dp))
                        } else {
                            Modifier
                        }
                    )
            )
        }
    }
}
