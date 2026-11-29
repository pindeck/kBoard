package rkr.simplekeyboard.inputmethod.latin.settings.compose

import android.content.Context
import android.view.ContextThemeWrapper
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import rkr.simplekeyboard.inputmethod.R
import rkr.simplekeyboard.inputmethod.keyboard.KeyboardTheme
import rkr.simplekeyboard.inputmethod.latin.utils.ResourceUtils
import kotlin.math.roundToInt

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 8.dp, top = 8.dp, bottom = 6.dp)
    )
}

@Composable
fun ExpressiveSettingsGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(vertical = 4.dp), content = content)
    }
}

@Composable
fun ExpressiveDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 18.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    )
}

@Composable
fun ExpressiveSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = if (checked && enabled) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked && enabled) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

@Composable
fun ExpressiveActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    trailingBadge: String? = null,
    enabled: Boolean = true,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (!trailingBadge.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = trailingBadge,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}

@Composable
fun ExpressiveSliderRow(
    icon: ImageVector,
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    enabled: Boolean = true,
    onValueChangeFinished: (Float) -> Unit,
    onResetDefault: (() -> Unit)? = null
) {
    var localValue by remember(value) { mutableFloatStateOf(value) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = valueLabel,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            if (onResetDefault != null) {
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(enabled = enabled, onClick = onResetDefault)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = stringResource(R.string.button_default),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Slider(
            value = localValue.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = { localValue = it },
            onValueChangeFinished = { onValueChangeFinished(localValue) },
            valueRange = valueRange,
            steps = steps,
            enabled = enabled
        )
    }
}

@Composable
fun <T> SegmentedPillSelector(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                options.forEach { (key, label) ->
                    val active = key == selected
                    val bg by animateColorAsState(
                        targetValue = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                        label = "segBg"
                    )
                    val fg by animateColorAsState(
                        targetValue = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        label = "segFg"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(50))
                            .background(bg)
                            .clickable { onSelect(key) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private data class ThemeOption(
    val id: Int,
    val titleRes: Int,
    val subtitle: String
)

private val THEME_OPTIONS = listOf(
    ThemeOption(KeyboardTheme.THEME_ID_M3E, R.string.keyboard_theme_m3e, "Dynamic pill"),
    ThemeOption(KeyboardTheme.THEME_ID_M3E_BORDERLESS, R.string.keyboard_theme_m3e_borderless, "Clean air"),
    ThemeOption(KeyboardTheme.THEME_ID_SYSTEM, R.string.keyboard_theme_system, "Classic borderless"),
    ThemeOption(KeyboardTheme.THEME_ID_SYSTEM_BORDER, R.string.keyboard_theme_system_border, "Classic bordered"),
    ThemeOption(KeyboardTheme.THEME_ID_LIGHT, R.string.keyboard_theme_light, "Light flat"),
    ThemeOption(KeyboardTheme.THEME_ID_DARK, R.string.keyboard_theme_dark, "Dark flat"),
    ThemeOption(KeyboardTheme.THEME_ID_LIGHT_BORDER, R.string.keyboard_theme_light_border, "Light keys"),
    ThemeOption(KeyboardTheme.THEME_ID_DARK_BORDER, R.string.keyboard_theme_dark_border, "Dark keys")
)

@Composable
fun ThemeCarousel(
    selectedThemeId: Int,
    hasCustomColor: Boolean,
    customColor: Int,
    onSelectTheme: (Int) -> Unit
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()

    LazyRow(
        contentPadding = PaddingValues(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(THEME_OPTIONS, key = { it.id }) { item ->
            val selected = item.id == selectedThemeId
            val palette = remember(item.id, hasCustomColor, customColor, isDark) {
                resolveThemePreviewPalette(context, item.id, hasCustomColor, customColor, isDark)
            }
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                modifier = Modifier
                    .width(142.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        },
                        shape = RoundedCornerShape(22.dp)
                    )
                    .clickable { onSelectTheme(item.id) }
                    .testTag("theme_card_${item.id}")
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.background)
                            .padding(8.dp)
                    ) {
                        Column(
                            modifier = Modifier.align(Alignment.BottomCenter),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                repeat(4) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(14.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(
                                                if (palette.borderless) palette.textPrimary.copy(alpha = 0.12f)
                                                else palette.keyNormal
                                            )
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(14.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(palette.keyFunctional)
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(2f)
                                        .height(14.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(
                                            if (palette.borderless) palette.keyFunctional else palette.keyNormal
                                        )
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(14.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(palette.keyAction)
                                )
                            }
                        }

                        if (selected) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(22.dp)
                                    .align(Alignment.TopEnd)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(item.titleRes),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private val PRESET_KEYBOARD_COLORS = listOf(
    Color(0xFFEFF1F8),
    Color(0xFFDFEBFF),
    Color(0xFFE5F2EC),
    Color(0xFFF9E9F4),
    Color(0xFFF6EFE2),
    Color(0xFF13151C),
    Color(0xFF192231),
    Color(0xFF1A2521),
    Color(0xFF281D2B),
    Color(0xFF000000)
)

@Composable
fun CustomColorPickerCard(
    enabled: Boolean,
    hasCustomColor: Boolean,
    customColor: Int,
    onSelectColor: (Int) -> Unit,
    onResetDefault: () -> Unit
) {
    var showHexDialog by remember { mutableStateOf(false) }

    ExpressiveSettingsGroup {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.keyboard_color),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                    )
                    Text(
                        text = if (!enabled) {
                            "Follows Android wallpaper automatically on System themes"
                        } else if (hasCustomColor) {
                            "Custom tint active"
                        } else {
                            "Using theme dynamic palette"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (enabled && hasCustomColor) {
                    TextButton(onClick = onResetDefault) {
                        Text(stringResource(R.string.button_default))
                    }
                }
            }

            if (enabled) {
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(PRESET_KEYBOARD_COLORS) { swatch ->
                        val argb = swatch.toArgb()
                        val selected = hasCustomColor && customColor == argb
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape
                                )
                                .clickable { onSelectColor(argb) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                val checkTint = if (swatch.red * 0.299f + swatch.green * 0.587f + swatch.blue * 0.114f > 0.5f) {
                                    Color.Black
                                } else {
                                    Color.White
                                }
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = checkTint,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    item {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .clickable { showHexDialog = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = stringResource(R.string.keyboard_color),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showHexDialog) {
        RgbColorPickerDialog(
            initialColor = customColor,
            onDismiss = { showHexDialog = false },
            onConfirm = { chosen ->
                onSelectColor(chosen)
                showHexDialog = false
            }
        )
    }
}

@Composable
private fun RgbColorPickerDialog(
    initialColor: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var r by remember { mutableFloatStateOf(android.graphics.Color.red(initialColor).toFloat()) }
    var g by remember { mutableFloatStateOf(android.graphics.Color.green(initialColor).toFloat()) }
    var b by remember { mutableFloatStateOf(android.graphics.Color.blue(initialColor).toFloat()) }
    val previewColor = Color(r.roundToInt(), g.roundToInt(), b.roundToInt())
    val hexText = remember(r, g, b) {
        String.format("#%02X%02X%02X", r.roundToInt(), g.roundToInt(), b.roundToInt())
    }
    var hexInput by remember(hexText) { mutableStateOf(hexText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.keyboard_color)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(previewColor)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                )
                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        hexInput = raw
                        val clean = raw.trim()
                        if (clean.matches(Regex("^#[0-9A-Fa-f]{6}$"))) {
                            try {
                                val parsed = android.graphics.Color.parseColor(clean)
                                r = android.graphics.Color.red(parsed).toFloat()
                                g = android.graphics.Color.green(parsed).toFloat()
                                b = android.graphics.Color.blue(parsed).toFloat()
                            } catch (_: Exception) {
                            }
                        }
                    },
                    label = { Text("Hex") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Red: ${r.roundToInt()}", style = MaterialTheme.typography.labelMedium)
                Slider(value = r, onValueChange = { r = it }, valueRange = 0f..255f)
                Text("Green: ${g.roundToInt()}", style = MaterialTheme.typography.labelMedium)
                Slider(value = g, onValueChange = { g = it }, valueRange = 0f..255f)
                Text("Blue: ${b.roundToInt()}", style = MaterialTheme.typography.labelMedium)
                Slider(value = b, onValueChange = { b = it }, valueRange = 0f..255f)
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(previewColor.toArgb()) }) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        }
    )
}

data class PreviewPalette(
    val background: Color,
    val toolbarSurface: Color,
    val keyNormal: Color,
    val keyFunctional: Color,
    val keyAction: Color,
    val onAction: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val shadowLip: Color,
    val borderless: Boolean,
    val hasBorder: Boolean
)

fun resolveThemePreviewPalette(
    context: Context,
    themeId: Int,
    hasCustomColor: Boolean,
    customColorInt: Int,
    isSystemDark: Boolean
): PreviewPalette {
    val styleRes = when (themeId) {
        KeyboardTheme.THEME_ID_M3E -> R.style.KeyboardTheme_M3E
        KeyboardTheme.THEME_ID_M3E_BORDERLESS -> R.style.KeyboardTheme_M3E_Borderless
        KeyboardTheme.THEME_ID_SYSTEM -> R.style.KeyboardTheme_LXX_System
        KeyboardTheme.THEME_ID_SYSTEM_BORDER -> R.style.KeyboardTheme_LXX_System_Border
        KeyboardTheme.THEME_ID_DARK, KeyboardTheme.THEME_ID_DARK_BORDER -> R.style.KeyboardTheme_LXX_Dark
        else -> R.style.KeyboardTheme_LXX_Light
    }
    val themedCtx = ContextThemeWrapper(context, styleRes)

    val defaultBgInt = when (themeId) {
        KeyboardTheme.THEME_ID_M3E, KeyboardTheme.THEME_ID_M3E_BORDERLESS ->
            ContextCompat.getColor(themedCtx, R.color.background_m3e)
        KeyboardTheme.THEME_ID_SYSTEM, KeyboardTheme.THEME_ID_SYSTEM_BORDER ->
            ContextCompat.getColor(themedCtx, R.color.background_lxx_system)
        KeyboardTheme.THEME_ID_DARK, KeyboardTheme.THEME_ID_DARK_BORDER ->
            ContextCompat.getColor(themedCtx, R.color.background_lxx_dark)
        else -> ContextCompat.getColor(themedCtx, R.color.background_lxx_light)
    }

    val supportsCustom = themeId != KeyboardTheme.THEME_ID_SYSTEM &&
        themeId != KeyboardTheme.THEME_ID_SYSTEM_BORDER
    val bgInt = if (supportsCustom && hasCustomColor) customColorInt else defaultBgInt
    val isDark = if (supportsCustom && hasCustomColor) {
        !ResourceUtils.isBrightColor(bgInt)
    } else if (themeId == KeyboardTheme.THEME_ID_DARK || themeId == KeyboardTheme.THEME_ID_DARK_BORDER) {
        true
    } else if (themeId == KeyboardTheme.THEME_ID_LIGHT || themeId == KeyboardTheme.THEME_ID_LIGHT_BORDER) {
        false
    } else {
        isSystemDark
    }

    val isM3e = themeId == KeyboardTheme.THEME_ID_M3E || themeId == KeyboardTheme.THEME_ID_M3E_BORDERLESS
    val borderless = themeId == KeyboardTheme.THEME_ID_M3E_BORDERLESS ||
        themeId == KeyboardTheme.THEME_ID_SYSTEM ||
        themeId == KeyboardTheme.THEME_ID_LIGHT ||
        themeId == KeyboardTheme.THEME_ID_DARK

    val textPrimary = if (supportsCustom && hasCustomColor) {
        if (isDark) Color(0xFFECEEF8) else Color(0xFF1A1C24)
    } else if (isM3e) {
        Color(ContextCompat.getColor(themedCtx, R.color.key_text_color_m3e))
    } else if (themeId == KeyboardTheme.THEME_ID_SYSTEM || themeId == KeyboardTheme.THEME_ID_SYSTEM_BORDER) {
        Color(ContextCompat.getColor(themedCtx, R.color.key_text_color_lxx_system))
    } else if (isDark) {
        Color(ContextCompat.getColor(themedCtx, R.color.key_text_color_lxx_dark))
    } else {
        Color(ContextCompat.getColor(themedCtx, R.color.key_text_color_lxx_light))
    }

    val keyNormal = if (borderless) {
        Color.Transparent
    } else if (supportsCustom && hasCustomColor) {
        Color(ColorUtils.blendARGB(bgInt, if (isDark) android.graphics.Color.WHITE else android.graphics.Color.BLACK, if (isDark) 0.14f else 0.08f))
    } else if (isM3e) {
        Color(ContextCompat.getColor(themedCtx, R.color.key_background_normal_m3e))
    } else if (themeId == KeyboardTheme.THEME_ID_SYSTEM_BORDER) {
        Color(ContextCompat.getColor(themedCtx, R.color.key_background_normal_lxx_system))
    } else if (isDark) {
        Color(0xFF3A464D)
    } else {
        Color(0xFFFFFFFF)
    }

    val keyFunctional = if (supportsCustom && hasCustomColor) {
        Color(ColorUtils.blendARGB(bgInt, Color(0xFF3B5BA9).toArgb(), 0.24f))
    } else if (isM3e) {
        Color(ContextCompat.getColor(themedCtx, R.color.key_functional_normal_m3e))
    } else if (borderless) {
        Color.Transparent
    } else {
        keyNormal
    }

    val keyAction = if (isM3e) {
        Color(ContextCompat.getColor(themedCtx, R.color.key_action_normal_m3e))
    } else {
        keyFunctional
    }
    val onAction = if (isM3e) {
        Color(ContextCompat.getColor(themedCtx, R.color.key_action_icon_color_m3e))
    } else {
        textPrimary
    }

    val toolbarSurface = if (isM3e && !(supportsCustom && hasCustomColor)) {
        Color(ContextCompat.getColor(themedCtx, R.color.background_secondary_m3e))
    } else {
        Color(ColorUtils.blendARGB(bgInt, if (isDark) android.graphics.Color.WHITE else android.graphics.Color.BLACK, if (isDark) 0.09f else 0.06f))
    }

    val shadowLip = if (isM3e) {
        Color(ContextCompat.getColor(themedCtx, R.color.key_elevation_shadow_m3e))
    } else {
        Color(ContextCompat.getColor(themedCtx, R.color.key_elevation_shadow_lxx))
    }

    return PreviewPalette(
        background = Color(bgInt),
        toolbarSurface = toolbarSurface,
        keyNormal = keyNormal,
        keyFunctional = keyFunctional,
        keyAction = keyAction,
        onAction = onAction,
        textPrimary = textPrimary,
        textSecondary = textPrimary.copy(alpha = 0.6f),
        shadowLip = shadowLip,
        borderless = borderless,
        hasBorder = !borderless
    )
}
