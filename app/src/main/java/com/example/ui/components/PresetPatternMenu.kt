package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalPolice
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PresetCategory
import com.example.data.PresetLightPattern
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

fun presetIconFor(preset: PresetLightPattern): ImageVector = when (preset) {
    PresetLightPattern.POLICE -> Icons.Rounded.LocalPolice
    PresetLightPattern.FIRE -> Icons.Rounded.LocalFireDepartment
    PresetLightPattern.SUNSET -> Icons.Rounded.WbTwilight
    PresetLightPattern.NEON_PULSE -> Icons.Rounded.AutoAwesome
    PresetLightPattern.AURORA -> Icons.Rounded.NightsStay
    PresetLightPattern.OCEAN_WAVE -> Icons.Rounded.Water
    PresetLightPattern.CYBER_STROBE -> Icons.Rounded.Bolt
    PresetLightPattern.CANDLELIGHT -> Icons.Rounded.WbSunny
}

/**
 * Compact horizontal Quick-Launch Preset strip placed on HomeScreen so users can jump straight
 * into 'Police', 'Fire', 'Sunset', 'Neon Pulse', and other curated light patterns in 1 tap.
 */
@Composable
fun HomePresetQuickStrip(
    activePreset: PresetLightPattern,
    onSelectPreset: (PresetLightPattern) -> Unit,
    onOpenFullMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_preset_strip"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.presets_strip_title).uppercase(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = NeonCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(SurfaceCard)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(24.dp))
                    .clickable(onClick = onOpenFullMenu)
                    .padding(horizontal = 14.dp)
                    .testTag("home_open_preset_menu_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.GridView,
                    contentDescription = stringResource(R.string.cd_open_preset_menu),
                    tint = NeonCyan,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.presets_all_button),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1
                )
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(PresetLightPattern.entries, key = { it.id }) { preset ->
                val isSelected = preset == activePreset
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            if (isSelected) preset.accentColor.copy(alpha = 0.22f)
                            else SurfaceCard
                        )
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = preset.accentColor.copy(alpha = if (isSelected) 0.95f else 0.45f),
                            shape = RoundedCornerShape(24.dp)
                        )
                        .clickable { onSelectPreset(preset) }
                        .padding(horizontal = 14.dp)
                        .testTag("home_preset_chip_${preset.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(preset.previewColors))
                            .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                    )
                    Text(
                        text = preset.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}

/**
 * Floating translucent liquid-glass quick-switch control bar shown at the top of Presets visualizer mode.
 * Allows instant prev/next cycling, 1-tap switching across quick chips, or opening the full Preset Selection Menu.
 */
@Composable
fun PresetQuickSwitchOverlay(
    activePreset: PresetLightPattern,
    visible: Boolean,
    onSelectPreset: (PresetLightPattern) -> Unit,
    onPreviousPreset: () -> Unit,
    onNextPreset: () -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animatedAccentColor by animateColorAsState(
        targetValue = activePreset.accentColor,
        animationSpec = tween(durationMillis = 460),
        label = "preset_pill_accent"
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .displayCutoutPadding()
            .padding(top = 66.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            // Primary Prev | Active Preset Menu Trigger | Next pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .padding(horizontal = 12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlass(shape = CircleShape)
                        .clickable(onClick = onPreviousPreset)
                        .testTag("preset_prev_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = stringResource(R.string.cd_prev_preset),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .height(48.dp)
                        .liquidGlass(
                            shape = RoundedCornerShape(24.dp),
                            activeTint = animatedAccentColor
                        )
                        .clickable(onClick = onOpenMenu)
                        .padding(horizontal = 16.dp)
                        .testTag("preset_menu_open_button")
                ) {
                    AnimatedContent(
                        targetState = activePreset,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(320)) togetherWith
                                fadeOut(animationSpec = tween(220))
                        },
                        modifier = Modifier.weight(1f, fill = false),
                        label = "preset_pill_content"
                    ) { preset ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = presetIconFor(preset),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = preset.displayName.uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.cd_open_preset_menu),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlass(shape = CircleShape)
                        .clickable(onClick = onNextPreset)
                        .testTag("preset_next_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = stringResource(R.string.cd_next_preset),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // 1-Tap Scrollable Quick-Switch Chips right over the live visualizer
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .testTag("live_preset_quick_chips")
            ) {
                items(PresetLightPattern.entries, key = { it.id }) { preset ->
                    val selected = preset == activePreset
                    val chipTint by animateColorAsState(
                        targetValue = if (selected) preset.accentColor else Color.Transparent,
                        animationSpec = tween(durationMillis = 360),
                        label = "preset_chip_tint_${preset.id}"
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .liquidGlass(
                                shape = RoundedCornerShape(24.dp),
                                activeTint = if (chipTint.alpha > 0.02f) chipTint else null
                            )
                            .clickable { onSelectPreset(preset) }
                            .padding(horizontal = 14.dp)
                            .testTag("live_preset_chip_${preset.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(preset.previewColors))
                                .border(1.dp, Color.White.copy(alpha = 0.75f), CircleShape)
                        )
                        Text(
                            text = preset.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full-featured Preset Light Patterns Selection Menu Modal.
 * Anchored as a translucent AMOLED glass bottom sheet so the selected light show stays
 * visibly glowing above the sheet as users rapidly switch between presets.
 */
@Composable
fun PresetPatternMenuSheet(
    activePreset: PresetLightPattern,
    onSelectPreset: (PresetLightPattern) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    var selectedCategory by remember { mutableStateOf(PresetCategory.ALL) }
    val filteredPresets = remember(selectedCategory) {
        if (selectedCategory == PresetCategory.ALL) {
            PresetLightPattern.entries
        } else {
            PresetLightPattern.entries.filter { it.category == selectedCategory }
        }
    }

    val sheetAccent by animateColorAsState(
        targetValue = activePreset.accentColor,
        animationSpec = tween(durationMillis = 420),
        label = "preset_sheet_accent"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .statusBarsPadding()
            .displayCutoutPadding()
            .testTag("preset_pattern_menu_sheet"),
        contentAlignment = Alignment.BottomCenter
    ) {
        val gridColumns = if (maxWidth >= 560.dp) 3 else 2
        val maxSheetHeight = (maxHeight * 0.88f).coerceAtLeast(240.dp)
        val gridMaxHeight = (maxHeight * 0.52f).coerceIn(140.dp, 420.dp)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .heightIn(max = maxSheetHeight)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(AmoledBlack.copy(alpha = 0.90f))
                .border(
                    width = 1.2.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            sheetAccent.copy(alpha = 0.72f),
                            HairlineBorder
                        )
                    ),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Drag handle bar
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.28f))
            )

            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.presets_menu_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.presets_menu_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("preset_menu_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_preset_menu),
                        tint = TextPrimary
                    )
                }
            }

            // Category Filter Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PresetCategory.entries.forEach { cat ->
                    val isCatSelected = selectedCategory == cat
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isCatSelected) NeonCyan.copy(alpha = 0.20f)
                                else SurfaceCard
                            )
                            .border(
                                width = if (isCatSelected) 1.4.dp else 1.dp,
                                color = if (isCatSelected) NeonCyan else HairlineBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 4.dp)
                            .testTag("preset_category_${cat.name.lowercase()}")
                    ) {
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isCatSelected) NeonCyan else TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Adaptive 2/3-Column Luminous Preset Cards Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = gridMaxHeight)
                    .testTag("preset_menu_grid")
            ) {
                items(filteredPresets, key = { it.id }) { preset ->
                    PresetSelectionCard(
                        preset = preset,
                        selected = preset == activePreset,
                        onClick = { onSelectPreset(preset) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PresetSelectionCard(
    preset: PresetLightPattern,
    selected: Boolean,
    onClick: () -> Unit
) {
    val cardShape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(
                if (selected) preset.accentColor.copy(alpha = 0.18f)
                else SurfaceCard
            )
            .border(
                width = if (selected) 1.8.dp else 1.dp,
                color = if (selected) preset.accentColor else HairlineBorder,
                shape = cardShape
            )
            .clickable(onClick = onClick)
            .padding(12.dp)
            .testTag("preset_card_${preset.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Vivid gradient preview strip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(Brush.horizontalGradient(preset.previewColors))
                .border(0.75.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(AmoledBlack.copy(alpha = 0.52f))
                ) {
                    Icon(
                        imageVector = presetIconFor(preset),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "${preset.displayName} active",
                        tint = Color.White,
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(AmoledBlack.copy(alpha = 0.55f))
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = preset.displayName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = if (selected) preset.accentColor else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = preset.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
