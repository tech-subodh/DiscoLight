package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CustomLightPattern
import com.example.data.LightPulseEvent
import com.example.data.PulseStyle
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonMint
import com.example.ui.theme.NeonRed
import com.example.ui.theme.NeonYellow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Shared 60 FPS neon pulsation renderer used by both the Pattern Lab live preview pad
 * and the Fullscreen Custom Pattern Light Show.
 */
fun DrawScope.drawCustomPulseFrame(
    pulses: List<LightPulseEvent>,
    elapsedMs: Long,
    dimFactor: Float = 1f
) {
    if (size.width <= 1f || size.height <= 1f) return
    drawRect(color = AmoledBlack)

    val cx = size.width / 2f
    val cy = size.height / 2f
    val maxR = (size.maxDimension * 0.72f).coerceAtLeast(1f)

    for (pulse in pulses) {
        val localMs = elapsedMs - pulse.startMs
        if (localMs < 0L || localMs > pulse.durationMs) continue

        val dur = pulse.durationMs.coerceAtLeast(30L).toFloat()
        val progress = (localMs / dur).coerceIn(0f, 1f)
        val color = pulse.resolveColor()
        val baseIntensity = (pulse.intensity.toFloat() * dimFactor).coerceIn(0.05f, 1f)

        when (pulse.resolveStyle()) {
            PulseStyle.FLASH -> {
                // Sharp snap attack, crisp decay for peak strobe punch
                val env = (1f - progress * 0.65f).coerceIn(0f, 1f) * baseIntensity
                drawRect(color = color.copy(alpha = (env * 0.92f).coerceIn(0f, 1f)))
                val flashR = (maxR * (0.45f + progress * 0.55f)).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = (env * 0.85f).coerceIn(0f, 1f)),
                            color.copy(alpha = (env * 0.55f).coerceIn(0f, 1f)),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = flashR
                    ),
                    radius = flashR,
                    center = Offset(cx, cy)
                )
            }

            PulseStyle.PULSE -> {
                val env = sin(progress * PI.toFloat()).coerceIn(0f, 1f) * baseIntensity
                val ringRadius = (maxR * (0.14f + progress * 0.92f)).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            color.copy(alpha = (env * 0.72f).coerceIn(0f, 1f)),
                            color.copy(alpha = (env * 0.25f).coerceIn(0f, 1f)),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = ringRadius
                    ),
                    radius = ringRadius,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = Color.White.copy(alpha = (env * 0.9f).coerceIn(0f, 1f)),
                    radius = ringRadius * 0.78f,
                    center = Offset(cx, cy),
                    style = Stroke(width = (size.minDimension * 0.035f).coerceAtLeast(6f))
                )
                drawCircle(
                    color = color.copy(alpha = env.coerceIn(0f, 1f)),
                    radius = ringRadius * 0.92f,
                    center = Offset(cx, cy),
                    style = Stroke(width = (size.minDimension * 0.06f).coerceAtLeast(10f))
                )
            }

            PulseStyle.WAVE -> {
                val env = sin(progress * PI.toFloat()).coerceIn(0f, 1f) * baseIntensity
                val bandOffset = (progress - 0.5f) * size.height * 0.55f
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            color.copy(alpha = (env * 0.28f).coerceIn(0f, 1f)),
                            color.copy(alpha = (env * 0.95f).coerceIn(0f, 1f)),
                            Color.White.copy(alpha = (env * 0.52f).coerceIn(0f, 1f)),
                            color.copy(alpha = (env * 0.90f).coerceIn(0f, 1f)),
                            color.copy(alpha = (env * 0.20f).coerceIn(0f, 1f))
                        ),
                        startY = bandOffset,
                        endY = size.height + bandOffset
                    )
                )
            }

            PulseStyle.SPARK -> {
                val env = (1f - progress * 0.8f).coerceIn(0f, 1f) * baseIntensity
                val rayCount = 12
                val rot = progress * 0.9f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = env.coerceIn(0f, 1f)),
                            color.copy(alpha = (env * 0.75f).coerceIn(0f, 1f)),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = maxR * 0.65f
                    ),
                    radius = maxR * 0.65f,
                    center = Offset(cx, cy)
                )
                for (i in 0 until rayCount) {
                    val angle = rot + i * (2f * PI.toFloat() / rayCount)
                    val inner = maxR * 0.08f
                    val outer = maxR * (0.45f + progress * 0.62f)
                    val start = Offset(cx + cos(angle) * inner, cy + sin(angle) * inner)
                    val end = Offset(cx + cos(angle) * outer, cy + sin(angle) * outer)
                    drawLine(
                        color = color.copy(alpha = (env * 0.85f).coerceIn(0f, 1f)),
                        start = start,
                        end = end,
                        strokeWidth = (size.minDimension * 0.03f).coerceAtLeast(6f),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.White.copy(alpha = (env * 0.9f).coerceIn(0f, 1f)),
                        start = start,
                        end = end,
                        strokeWidth = (size.minDimension * 0.01f).coerceAtLeast(2.5f),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

/**
 * Renders live finger-touch feedback on the Pattern Lab recording pad.
 */
fun DrawScope.drawLiveTouchPulse(
    color: Color,
    style: PulseStyle,
    normalizedX: Float,
    normalizedY: Float,
    intensity: Float,
    holdSeconds: Float
) {
    if (size.width <= 1f || size.height <= 1f) return
    val tx = (normalizedX.coerceIn(0f, 1f)) * size.width
    val ty = (normalizedY.coerceIn(0f, 1f)) * size.height
    val maxR = (size.maxDimension * 0.78f).coerceAtLeast(1f)
    val pulseOsc = 0.82f + 0.18f * sin(holdSeconds * 10f)
    val power = (intensity * pulseOsc).coerceIn(0.2f, 1f)

    when (style) {
        PulseStyle.FLASH -> {
            drawRect(color = color.copy(alpha = (power * 0.82f).coerceIn(0f, 1f)))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = power),
                        color.copy(alpha = power * 0.65f),
                        Color.Transparent
                    ),
                    center = Offset(tx, ty),
                    radius = maxR * 0.52f
                ),
                radius = maxR * 0.52f,
                center = Offset(tx, ty)
            )
        }

        PulseStyle.PULSE -> {
            val ringExpand = ((holdSeconds * 1.8f) % 1f)
            val ringR = maxR * (0.18f + ringExpand * 0.65f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = power * 0.9f),
                        color.copy(alpha = power * 0.65f),
                        Color.Transparent
                    ),
                    center = Offset(tx, ty),
                    radius = maxR * 0.55f
                ),
                radius = maxR * 0.55f,
                center = Offset(tx, ty)
            )
            drawCircle(
                color = color.copy(alpha = (1f - ringExpand) * power),
                radius = ringR,
                center = Offset(tx, ty),
                style = Stroke(width = 12f)
            )
        }

        PulseStyle.WAVE -> {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        color.copy(alpha = power * 0.35f),
                        color.copy(alpha = power * 0.92f),
                        Color.White.copy(alpha = power * 0.55f),
                        color.copy(alpha = power * 0.85f),
                        color.copy(alpha = power * 0.25f)
                    )
                )
            )
        }

        PulseStyle.SPARK -> {
            val rays = 10
            val rot = holdSeconds * 2.2f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = power), color.copy(alpha = power * 0.7f), Color.Transparent),
                    center = Offset(tx, ty),
                    radius = maxR * 0.45f
                ),
                radius = maxR * 0.45f,
                center = Offset(tx, ty)
            )
            for (i in 0 until rays) {
                val a = rot + i * (2f * PI.toFloat() / rays)
                val end = Offset(tx + cos(a) * maxR * 0.58f, ty + sin(a) * maxR * 0.58f)
                drawLine(
                    color = color.copy(alpha = power * 0.9f),
                    start = Offset(tx, ty),
                    end = end,
                    strokeWidth = 8f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White.copy(alpha = power * 0.85f),
                    start = Offset(tx, ty),
                    end = end,
                    strokeWidth = 2.5f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
fun CustomPatternLiveScreen(
    pattern: CustomLightPattern,
    lowBrightness: Boolean,
    torchEnabled: Boolean,
    vibrationEnabled: Boolean,
    onBack: () -> Unit,
    onToggleTorch: () -> Unit,
    onToggleVibration: () -> Unit,
    onPulseTriggered: (Float) -> Unit,
    onActivateSos: () -> Unit = {}
) {
    BackHandler(onBack = onBack)

    var isPlaying by remember(pattern.id) { mutableStateOf(true) }
    var loopEnabled by remember(pattern.id) { mutableStateOf(pattern.loopPlayback) }
    var tempo by remember(pattern.id) {
        mutableFloatStateOf(
            pattern.tempoMultiplier.toFloat().coerceIn(
                CustomLightPattern.MIN_TEMPO.toFloat(),
                CustomLightPattern.MAX_TEMPO.toFloat()
            )
        )
    }
    var isLocked by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var elapsedMsDouble by remember(pattern.id) { mutableDoubleStateOf(0.0) }
    var lastTriggeredIndex by remember(pattern.id) { mutableStateOf(-1) }

    val sortedPulses = remember(pattern.pulses) { pattern.pulses.sortedBy { it.startMs } }
    val totalDurationMs = remember(pattern.durationMs, sortedPulses) {
        val lastEnd = sortedPulses.maxOfOrNull { it.startMs + it.durationMs } ?: 500L
        maxOf(pattern.durationMs, lastEnd).coerceAtLeast(CustomLightPattern.MIN_DURATION_MS)
    }

    val latestOnPulseTriggered by rememberUpdatedState(onPulseTriggered)

    LaunchedEffect(pattern.id, isPlaying, loopEnabled, tempo, totalDurationMs) {
        if (!isPlaying) return@LaunchedEffect
        var prevNanos = 0L
        while (isPlaying) {
            withFrameNanos { frameNanos ->
                if (prevNanos != 0L) {
                    val deltaMs = ((frameNanos - prevNanos) / 1_000_000.0).coerceIn(0.0, 100.0)
                    val prevElapsed = elapsedMsDouble
                    var nextElapsed = prevElapsed + deltaMs * tempo.toDouble()

                    if (nextElapsed >= totalDurationMs) {
                        if (loopEnabled) {
                            nextElapsed %= totalDurationMs
                            lastTriggeredIndex = -1
                        } else {
                            nextElapsed = totalDurationMs.toDouble()
                            isPlaying = false
                        }
                    }

                    // Detect newly entered pulse for hardware flashlight & haptic hit (never skips at 2.5x tempo)
                    val curMs = nextElapsed.toLong()
                    for (idx in sortedPulses.indices) {
                        val p = sortedPulses[idx]
                        if (idx > lastTriggeredIndex && curMs >= p.startMs) {
                            lastTriggeredIndex = idx
                            latestOnPulseTriggered(p.intensity.toFloat())
                            break
                        }
                    }

                    elapsedMsDouble = nextElapsed
                }
                prevNanos = frameNanos
            }
        }
    }

    val dimFactor = if (lowBrightness) 0.55f else 1.0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (!isLocked) {
                    controlsVisible = !controlsVisible
                }
            }
            .testTag("custom_pattern_live_canvas")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCustomPulseFrame(
                pulses = sortedPulses,
                elapsedMs = elapsedMsDouble.toLong(),
                dimFactor = dimFactor
            )
        }

        // Liquid-glass top header (no settings icon, pure translucency)
        AnimatedVisibility(
            visible = controlsVisible && !isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Surface(
                color = Color(0xFF0A0A14).copy(alpha = 0.28f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .statusBarsPadding()
                    .displayCutoutPadding()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("custom_live_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pattern.name.ifBlank { "Custom Pattern" },
                                color = TextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${sortedPulses.size} pulses · ${String.format(Locale.US, "%.2fx", tempo)}",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        PatternElapsedTimeBadge(
                            elapsedTenthsProvider = { (elapsedMsDouble / 100.0).toLong() }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = onActivateSos,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(NeonRed.copy(alpha = 0.28f))
                                .testTag("custom_live_sos_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sos,
                                contentDescription = stringResource(R.string.cd_sos_trigger),
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                    ) {
                        if (size.width <= 1f || size.height <= 1f) return@Canvas
                        val progress = (elapsedMsDouble.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
                        val barW = size.width * progress
                        if (barW > 0.5f) {
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(NeonCyan, NeonMagenta, NeonYellow),
                                    startX = 0f,
                                    endX = size.width
                                ),
                                size = androidx.compose.ui.geometry.Size(barW, size.height)
                            )
                        }
                    }
                }
            }
        }

        // Liquid-glass bottom playback control bar
        AnimatedVisibility(
            visible = controlsVisible && !isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            val playPauseButton: @Composable () -> Unit = {
                IconButton(
                    onClick = {
                        if (!isPlaying && elapsedMsDouble.toLong() >= totalDurationMs) {
                            elapsedMsDouble = 0.0
                            lastTriggeredIndex = -1
                        }
                        isPlaying = !isPlaying
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(NeonCyan.copy(alpha = 0.22f))
                        .testTag("custom_live_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = NeonCyan
                    )
                }
            }
            val restartButton: @Composable () -> Unit = {
                IconButton(
                    onClick = {
                        elapsedMsDouble = 0.0
                        lastTriggeredIndex = -1
                        isPlaying = true
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("custom_live_restart_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay,
                        contentDescription = stringResource(R.string.cd_pattern_restart),
                        tint = TextPrimary
                    )
                }
            }
            val loopButton: @Composable () -> Unit = {
                IconButton(
                    onClick = { loopEnabled = !loopEnabled },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("custom_live_loop_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Repeat,
                        contentDescription = stringResource(R.string.cd_pattern_loop),
                        tint = if (loopEnabled) NeonMint else TextSecondary
                    )
                }
            }
            val slowerButton: @Composable () -> Unit = {
                IconButton(
                    onClick = { tempo = (tempo - 0.25f).coerceAtLeast(0.5f) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("custom_live_slower_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = stringResource(R.string.cd_speed_down),
                        tint = TextPrimary
                    )
                }
            }
            val fasterButton: @Composable () -> Unit = {
                IconButton(
                    onClick = { tempo = (tempo + 0.25f).coerceAtMost(2.5f) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("custom_live_faster_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.cd_speed_up),
                        tint = TextPrimary
                    )
                }
            }
            val torchButton: @Composable () -> Unit = {
                IconButton(
                    onClick = onToggleTorch,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("custom_live_torch_button")
                ) {
                    Icon(
                        imageVector = if (torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                        contentDescription = stringResource(R.string.cd_torch_toggle),
                        tint = if (torchEnabled) NeonYellow else TextSecondary
                    )
                }
            }
            val vibeButton: @Composable () -> Unit = {
                IconButton(
                    onClick = onToggleVibration,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("custom_live_vibe_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Vibration,
                        contentDescription = stringResource(R.string.cd_vibe_toggle),
                        tint = if (vibrationEnabled) NeonMagenta else TextSecondary
                    )
                }
            }
            val lockButton: @Composable () -> Unit = {
                IconButton(
                    onClick = { isLocked = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("custom_live_lock_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = stringResource(R.string.cd_lock_screen),
                        tint = TextSecondary
                    )
                }
            }

            Surface(
                color = Color(0xFF0A0A14).copy(alpha = 0.28f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    if (maxWidth < 410.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                playPauseButton()
                                restartButton()
                                loopButton()
                                slowerButton()
                            }
                            Row(
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                fasterButton()
                                torchButton()
                                vibeButton()
                                lockButton()
                            }
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            playPauseButton()
                            restartButton()
                            loopButton()
                            slowerButton()
                            fasterButton()
                            torchButton()
                            vibeButton()
                            lockButton()
                        }
                    }
                }
            }
        }

        // Subtle unlock pill when screen-locked
        if (isLocked) {
            Surface(
                color = Color(0xFF0A0A14).copy(alpha = 0.28f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .displayCutoutPadding()
                    .padding(16.dp)
            ) {
                IconButton(
                    onClick = {
                        isLocked = false
                        controlsVisible = true
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("custom_live_unlock_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = stringResource(R.string.cd_lock_screen),
                        tint = NeonCyan
                    )
                }
            }
        }
    }
}

@Composable
private fun PatternElapsedTimeBadge(elapsedTenthsProvider: () -> Long) {
    val tenths by remember { derivedStateOf { elapsedTenthsProvider() } }
    Surface(
        color = NeonMint.copy(alpha = 0.18f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, NeonMint.copy(alpha = 0.45f))
    ) {
        Text(
            text = String.format(Locale.US, "%.1fs", tenths / 10.0),
            color = NeonMint,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
