package com.example.ui.components

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BlurCircular
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hexagon
import androidx.compose.material.icons.rounded.Interests
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.VisualizerShape
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

fun visualizerShapeIcon(shape: VisualizerShape): ImageVector = when (shape) {
    VisualizerShape.DEFAULT -> Icons.Rounded.Interests
    VisualizerShape.CIRCLE_WAVE -> Icons.Rounded.BlurCircular
    VisualizerShape.VERTICAL_BARS -> Icons.Rounded.BarChart
    VisualizerShape.PARTICLE_BURST -> Icons.Rounded.AutoAwesome
    VisualizerShape.MIRROR_WAVE -> Icons.Rounded.GraphicEq
    VisualizerShape.PRISM_RINGS -> Icons.Rounded.Hexagon
}

/**
 * Compact floating translucent liquid-glass quick switcher bar shown in live visualizer modes.
 * Tap center to open the full shape selector sheet, or tap ‹ / › to switch shapes immediately.
 */
@Composable
fun VisualizerShapeQuickBar(
    activeShape: VisualizerShape,
    onOpenMenu: () -> Unit,
    onPreviousShape: () -> Unit,
    onNextShape: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCustomShape = activeShape != VisualizerShape.DEFAULT
    val cdOpen = stringResource(R.string.cd_open_shape_menu)
    val cdPrev = stringResource(R.string.cd_prev_shape)
    val cdNext = stringResource(R.string.cd_next_shape)

    Row(
        modifier = modifier
            .height(48.dp)
            .liquidGlass(
                shape = RoundedCornerShape(24.dp),
                activeTint = if (isCustomShape) activeShape.accentColor else null
            )
            .testTag("visualizer_shape_quick_bar"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onPreviousShape)
                .semantics { contentDescription = cdPrev }
                .testTag("shape_prev_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.ChevronLeft,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }

        Row(
            modifier = Modifier
                .weight(1f, fill = false)
                .height(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenMenu)
                .semantics { contentDescription = "$cdOpen: ${activeShape.displayName}" }
                .padding(horizontal = 10.dp)
                .testTag("shape_picker_trigger"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = visualizerShapeIcon(activeShape),
                contentDescription = null,
                tint = if (isCustomShape) activeShape.accentColor else NeonCyan,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "${stringResource(R.string.visualizer_shape_label)} · ${activeShape.shortLabel.uppercase()}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
        }

        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onNextShape)
                .semantics { contentDescription = cdNext }
                .testTag("shape_next_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/**
 * Translucent AMOLED liquid-glass modal selector for switching visualizer shapes live.
 */
@Composable
fun VisualizerShapeSheet(
    activeShape: VisualizerShape,
    onSelectShape: (VisualizerShape) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 16.dp)
            .testTag("visualizer_shape_sheet"),
        contentAlignment = Alignment.Center
    ) {
        val gridColumns = if (maxWidth >= 560.dp) 3 else 2
        val maxSheetHeight = (maxHeight * 0.92f).coerceAtLeast(260.dp)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .heightIn(max = maxSheetHeight)
                .clip(RoundedCornerShape(26.dp))
                .background(SurfaceCard.copy(alpha = 0.96f))
                .border(1.2.dp, activeShape.accentColor.copy(alpha = 0.55f), RoundedCornerShape(26.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.visualizer_shape_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.visualizer_shape_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("close_shape_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_shape_menu),
                        tint = TextPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val rows = VisualizerShape.entries.chunked(gridColumns)
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { shape ->
                            val isSelected = shape == activeShape
                            VisualizerShapeCard(
                                shape = shape,
                                selected = isSelected,
                                onClick = { onSelectShape(shape) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(gridColumns - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VisualizerShapeCard(
    shape: VisualizerShape,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) shape.accentColor.copy(alpha = 0.14f) else SurfaceDark)
            .border(
                width = if (selected) 1.8.dp else 1.dp,
                color = if (selected) shape.accentColor else HairlineBorder,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(12.dp)
            .testTag("shape_option_${shape.name.lowercase()}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(AmoledBlack)
                .border(0.75.dp, HairlineBorder, RoundedCornerShape(12.dp))
        ) {
            VisualizerShapePreviewCanvas(
                shape = shape,
                modifier = Modifier.fillMaxSize()
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = shape.accentColor,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = shape.displayName,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (selected) shape.accentColor else TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = shape.description,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Custom Canvas graphic previewing each selectable VisualizerShape on AMOLED black.
 */
@Composable
fun VisualizerShapePreviewCanvas(
    shape: VisualizerShape,
    modifier: Modifier = Modifier
) {
    val accent = shape.accentColor
    Canvas(modifier = modifier) {
        if (size.width <= 1f || size.height <= 1f) return@Canvas
        drawRect(color = Color.Black)
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val minDim = min(size.width, size.height)

        when (shape) {
            VisualizerShape.DEFAULT -> {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF00F0FF).copy(alpha = 0.55f),
                            Color(0xFFFF1E8E).copy(alpha = 0.35f),
                            Color.Black
                        ),
                        center = Offset(cx, cy),
                        radius = (size.maxDimension * 0.58f).coerceAtLeast(1f)
                    )
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.8f),
                    radius = minDim * 0.16f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.5f)
                )
                for (i in 0 until 8) {
                    val a = (i / 8f) * (2f * PI.toFloat())
                    drawLine(
                        color = accent.copy(alpha = 0.8f),
                        start = Offset(cx + cos(a) * minDim * 0.22f, cy + sin(a) * minDim * 0.22f),
                        end = Offset(cx + cos(a) * minDim * 0.42f, cy + sin(a) * minDim * 0.42f),
                        strokeWidth = 2.5f,
                        cap = StrokeCap.Round
                    )
                }
            }

            VisualizerShape.CIRCLE_WAVE -> {
                drawCircle(
                    color = accent.copy(alpha = 0.22f),
                    radius = minDim * 0.44f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2f)
                )
                val wavePath = Path()
                val pts = 36
                for (i in 0..pts) {
                    val a = (i.toFloat() / pts) * (2f * PI.toFloat())
                    val r = minDim * (0.30f + 0.08f * sin(a * 6f))
                    val px = cx + cos(a) * r
                    val py = cy + sin(a) * r
                    if (i == 0) wavePath.moveTo(px, py) else wavePath.lineTo(px, py)
                }
                wavePath.close()
                drawPath(
                    path = wavePath,
                    color = accent.copy(alpha = 0.35f),
                    style = Stroke(width = 7f, join = StrokeJoin.Round)
                )
                drawPath(
                    path = wavePath,
                    color = accent,
                    style = Stroke(width = 2.6f, join = StrokeJoin.Round)
                )
                drawCircle(
                    color = Color.White,
                    radius = minDim * 0.08f,
                    center = Offset(cx, cy)
                )
            }

            VisualizerShape.VERTICAL_BARS -> {
                val heights = floatArrayOf(0.28f, 0.56f, 0.85f, 0.48f, 0.94f, 0.68f, 0.88f, 0.42f, 0.62f, 0.30f)
                val pad = size.width * 0.12f
                val slot = (size.width - pad * 2f) / heights.size
                val bw = (slot * 0.62f).coerceAtLeast(3f)
                heights.forEachIndexed { idx, h ->
                    val halfH = size.height * 0.40f * h
                    val left = pad + idx * slot + (slot - bw) * 0.5f
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White, accent, Color(0xFF00F0FF)),
                            startY = cy - halfH,
                            endY = cy + halfH
                        ),
                        topLeft = Offset(left, cy - halfH),
                        size = Size(bw, halfH * 2f),
                        cornerRadius = CornerRadius(bw * 0.5f, bw * 0.5f)
                    )
                }
            }

            VisualizerShape.PARTICLE_BURST -> {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, accent.copy(alpha = 0.7f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = (minDim * 0.42f).coerceAtLeast(1f)
                    ),
                    radius = minDim * 0.42f,
                    center = Offset(cx, cy)
                )
                val rays = 14
                for (i in 0 until rays) {
                    val a = (i.toFloat() / rays) * (2f * PI.toFloat()) + 0.2f
                    val dist = minDim * (0.22f + (i % 3) * 0.12f)
                    val px = cx + cos(a) * dist
                    val py = cy + sin(a) * dist
                    drawLine(
                        color = accent.copy(alpha = 0.65f),
                        start = Offset(cx + cos(a) * minDim * 0.08f, cy + sin(a) * minDim * 0.08f),
                        end = Offset(px, py),
                        strokeWidth = 2f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = if (i % 2 == 0) Color.White else accent,
                        radius = if (i % 3 == 0) 3.4f else 2.2f,
                        center = Offset(px, py)
                    )
                }
            }

            VisualizerShape.MIRROR_WAVE -> {
                val up = Path()
                val down = Path()
                val steps = 28
                for (i in 0..steps) {
                    val t = i.toFloat() / steps
                    val x = size.width * (0.08f + t * 0.84f)
                    val env = sin(t * PI.toFloat())
                    val amp = size.height * 0.34f * env * (0.45f + 0.55f * kotlin.math.abs(sin(t * 10f)))
                    if (i == 0) {
                        up.moveTo(x, cy - amp)
                        down.moveTo(x, cy + amp)
                    } else {
                        up.lineTo(x, cy - amp)
                        down.lineTo(x, cy + amp)
                    }
                }
                drawPath(path = up, color = accent, style = Stroke(width = 3f, cap = StrokeCap.Round))
                drawPath(path = down, color = accent.copy(alpha = 0.78f), style = Stroke(width = 3f, cap = StrokeCap.Round))
                drawLine(
                    color = Color.White.copy(alpha = 0.4f),
                    start = Offset(size.width * 0.08f, cy),
                    end = Offset(size.width * 0.92f, cy),
                    strokeWidth = 1.4f
                )
            }

            VisualizerShape.PRISM_RINGS -> {
                val scales = floatArrayOf(0.18f, 0.31f, 0.44f)
                scales.forEachIndexed { idx, sc ->
                    val r = minDim * sc
                    val rot = idx * 0.25f
                    val poly = Path()
                    for (s in 0 until 6) {
                        val a = rot + (s / 6f) * (2f * PI.toFloat())
                        val vx = cx + cos(a) * r
                        val vy = cy + sin(a) * r
                        if (s == 0) poly.moveTo(vx, vy) else poly.lineTo(vx, vy)
                    }
                    poly.close()
                    drawPath(
                        path = poly,
                        color = if (idx == 1) Color.White else accent.copy(alpha = 0.9f - idx * 0.15f),
                        style = Stroke(width = 2.4f, join = StrokeJoin.Round)
                    )
                }
            }
        }
    }
}
