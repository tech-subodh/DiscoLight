package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.ColorPaletteConfig
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun RandomColorsModal(
    config: ColorPaletteConfig,
    largePalette: Boolean,
    showStrobeMultiColorToggle: Boolean = false,
    strobeMultiColor: Boolean = true,
    onSetStrobeMultiColor: (Boolean) -> Unit = {},
    onToggleColor: (Int) -> Unit,
    onSetUseAllShades: (Boolean) -> Unit,
    onSetAlternateLeftRight: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val swatches = config.theme.catalog(largePalette)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            val gridColumns = if (maxWidth >= 500.dp) 3 else 2
            val maxDialogHeight = (maxHeight * 0.90f).coerceAtLeast(280.dp)
            val isCompactHeight = maxHeight < 480.dp

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .heightIn(max = maxDialogHeight)
                    .border(1.dp, config.theme.accentColor.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                    .testTag("random_colors_modal"),
                shape = RoundedCornerShape(24.dp),
                color = SurfaceDark.copy(alpha = 0.96f),
                tonalElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier.padding(if (isCompactHeight) 14.dp else 20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.colors_modal_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = config.theme.displayName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = config.theme.accentColor,
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 8.dp else 14.dp))

                    // Switch 1: Use all shades
                    ModalToggleRow(
                        label = stringResource(R.string.colors_use_all_shades),
                        checked = config.useAllShades,
                        onCheckedChange = onSetUseAllShades,
                        testTag = "switch_use_all_shades"
                    )

                    // Switch 2: Alternate colors (left, right)
                    ModalToggleRow(
                        label = stringResource(R.string.colors_alternate_lr),
                        checked = config.alternateLeftRight,
                        onCheckedChange = onSetAlternateLeftRight,
                        testTag = "switch_alternate_lr"
                    )

                    // Switch 3 (Strobe mode): Multi-color random flash
                    if (showStrobeMultiColorToggle) {
                        ModalToggleRow(
                            label = stringResource(R.string.colors_strobe_multicolor),
                            checked = strobeMultiColor,
                            onCheckedChange = onSetStrobeMultiColor,
                            testTag = "switch_strobe_multicolor"
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = if (isCompactHeight) 8.dp else 12.dp),
                        color = HairlineBorder
                    )

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(gridColumns),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(min = 110.dp, max = 380.dp)
                    ) {
                        items(swatches, key = { it.argb }) { swatch ->
                            val isEnabled = swatch.argb in config.enabledColors
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isEnabled) SurfaceCard else AmoledBlack.copy(alpha = 0.55f)
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (isEnabled) swatch.color.copy(alpha = 0.65f) else HairlineBorder,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onToggleColor(swatch.argb) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                    .testTag("swatch_${swatch.name.lowercase().replace(" ", "_")}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(swatch.color)
                                        .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = swatch.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isEnabled) TextPrimary else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Checkbox(
                                    checked = isEnabled,
                                    onCheckedChange = { onToggleColor(swatch.argb) },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = swatch.color,
                                        checkmarkColor = AmoledBlack,
                                        uncheckedColor = TextSecondary
                                    )
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 10.dp else 16.dp))

                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("colors_modal_ok_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonCyan,
                            contentColor = AmoledBlack
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.action_ok),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModalToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = AmoledBlack,
                checkedTrackColor = NeonMagenta,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SurfaceCard
            )
        )
    }
}
