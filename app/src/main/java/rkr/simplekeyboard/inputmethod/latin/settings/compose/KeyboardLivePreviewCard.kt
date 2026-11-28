package rkr.simplekeyboard.inputmethod.latin.settings.compose

import android.content.Context
import android.view.ContextThemeWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import rkr.simplekeyboard.inputmethod.R
import rkr.simplekeyboard.inputmethod.keyboard.KeyboardTheme
import rkr.simplekeyboard.inputmethod.latin.settings.Settings
import rkr.simplekeyboard.inputmethod.latin.utils.ResourceUtils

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

@Composable
fun KeyboardLivePreviewCard(
    state: SettingsUiState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val palette = remember(
        state.themeId,
        state.hasCustomColor,
        state.customColor,
        isDark
    ) {
        resolveThemePreviewPalette(
            context = context,
            themeId = state.themeId,
            hasCustomColor = state.hasCustomColor,
            customColorInt = state.customColor,
            isSystemDark = isDark
        )
    }

    var typedSample by remember { mutableStateOf("Tap keys to preview") }
    val keyCorner: Dp = when (state.keyShape) {
        Settings.SHAPE_SQUIRCLE -> 5.dp
        Settings.SHAPE_PILL -> 18.dp
        else -> 9.dp
    }
    val keyFontFamily: FontFamily = FontFamily.SansSerif
    val showLip = state.keyElevation &&
        (state.themeId == KeyboardTheme.THEME_ID_M3E || state.themeId == KeyboardTheme.THEME_ID_M3E_BORDERLESS)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Live keyboard preview",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = typedSample,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = keyFontFamily),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.background)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(20.dp)
                    )
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AnimatedVisibility(visible = state.showToolbar) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(
                                Icons.Rounded.EmojiEmotions,
                                Icons.Rounded.ContentPaste,
                                Icons.Rounded.OpenWith,
                                Icons.Rounded.PhonelinkSetup,
                                Icons.Rounded.Settings
                            ).forEach { icon ->
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(palette.toolbarSurface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = palette.textPrimary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .height(26.dp)
                                    .clip(CircleShape)
                                    .background(if (state.showNumberRow) palette.keyAction else palette.toolbarSurface)
                                    .padding(horizontal = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "123",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = keyFontFamily,
                                    color = if (state.showNumberRow) palette.onAction else palette.textPrimary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.oneHandedMode == Settings.ONE_HANDED_RIGHT) {
                            MiniOneHandedGutter(palette = palette)
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AnimatedVisibility(visible = state.showNumberRow) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").forEach { d ->
                                        MiniKeyCap(
                                            label = d,
                                            hint = null,
                                            bg = palette.keyNormal,
                                            fg = palette.textPrimary,
                                            hintColor = palette.textSecondary,
                                            shadowColor = palette.shadowLip,
                                            showLip = showLip && palette.hasBorder,
                                            corner = keyCorner,
                                            fontFamily = keyFontFamily,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            typedSample = appendPreviewChar(typedSample, d)
                                        }
                                    }
                                }
                            }

                            val row1 = listOf("q" to "1", "w" to "2", "e" to "3", "r" to "4", "t" to "5", "y" to "6", "u" to "7", "i" to "8", "o" to "9", "p" to "0")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                row1.forEach { (ch, hint) ->
                                    MiniKeyCap(
                                        label = ch,
                                        hint = if (state.showSpecialChars && !state.showNumberRow) hint else null,
                                        bg = palette.keyNormal,
                                        fg = palette.textPrimary,
                                        hintColor = palette.textSecondary,
                                        shadowColor = palette.shadowLip,
                                        showLip = showLip && palette.hasBorder,
                                        corner = keyCorner,
                                        fontFamily = keyFontFamily,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        typedSample = appendPreviewChar(typedSample, ch)
                                    }
                                }
                            }

                            val row2 = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                row2.forEach { ch ->
                                    MiniKeyCap(
                                        label = ch,
                                        hint = null,
                                        bg = palette.keyNormal,
                                        fg = palette.textPrimary,
                                        hintColor = palette.textSecondary,
                                        shadowColor = palette.shadowLip,
                                        showLip = showLip && palette.hasBorder,
                                        corner = keyCorner,
                                        fontFamily = keyFontFamily,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        typedSample = appendPreviewChar(typedSample, ch)
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                MiniIconKeyCap(
                                    icon = Icons.Rounded.ArrowUpward,
                                    bg = palette.keyFunctional,
                                    fg = palette.textPrimary,
                                    shadowColor = palette.shadowLip,
                                    showLip = showLip,
                                    corner = keyCorner,
                                    modifier = Modifier.weight(1.4f)
                                ) {}
                                listOf("z", "x", "c", "v", "b", "n", "m").forEach { ch ->
                                    MiniKeyCap(
                                        label = ch,
                                        hint = null,
                                        bg = palette.keyNormal,
                                        fg = palette.textPrimary,
                                        hintColor = palette.textSecondary,
                                        shadowColor = palette.shadowLip,
                                        showLip = showLip && palette.hasBorder,
                                        corner = keyCorner,
                                        fontFamily = keyFontFamily,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        typedSample = appendPreviewChar(typedSample, ch)
                                    }
                                }
                                MiniIconKeyCap(
                                    icon = Icons.AutoMirrored.Rounded.Backspace,
                                    bg = palette.keyFunctional,
                                    fg = palette.textPrimary,
                                    shadowColor = palette.shadowLip,
                                    showLip = showLip,
                                    corner = keyCorner,
                                    modifier = Modifier.weight(1.4f)
                                ) {
                                    typedSample = if (typedSample == "Tap keys to preview" || typedSample.length <= 1) {
                                        "Tap keys to preview"
                                    } else {
                                        typedSample.dropLast(1)
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                MiniKeyCap(
                                    label = "?123",
                                    hint = null,
                                    bg = palette.keyFunctional,
                                    fg = palette.textPrimary,
                                    hintColor = palette.textSecondary,
                                    shadowColor = palette.shadowLip,
                                    showLip = showLip,
                                    corner = keyCorner,
                                    fontFamily = keyFontFamily,
                                    textSizeSp = 10f,
                                    modifier = Modifier.weight(1.4f)
                                ) {}
                                MiniKeyCap(
                                    label = ",",
                                    hint = null,
                                    bg = palette.keyNormal,
                                    fg = palette.textPrimary,
                                    hintColor = palette.textSecondary,
                                    shadowColor = palette.shadowLip,
                                    showLip = showLip && palette.hasBorder,
                                    corner = keyCorner,
                                    fontFamily = keyFontFamily,
                                    modifier = Modifier.weight(0.9f)
                                ) {
                                    typedSample = appendPreviewChar(typedSample, ",")
                                }
                                MiniKeyCap(
                                    label = state.enabledLanguages.firstOrNull()?.displayName ?: "English",
                                    hint = null,
                                    bg = if (palette.borderless) palette.keyFunctional else palette.keyNormal,
                                    fg = palette.textSecondary,
                                    hintColor = palette.textSecondary,
                                    shadowColor = palette.shadowLip,
                                    showLip = showLip,
                                    corner = 18.dp,
                                    fontFamily = keyFontFamily,
                                    textSizeSp = 10f,
                                    modifier = Modifier.weight(4.2f)
                                ) {
                                    typedSample = appendPreviewChar(typedSample, " ")
                                }
                                MiniKeyCap(
                                    label = ".",
                                    hint = null,
                                    bg = palette.keyNormal,
                                    fg = palette.textPrimary,
                                    hintColor = palette.textSecondary,
                                    shadowColor = palette.shadowLip,
                                    showLip = showLip && palette.hasBorder,
                                    corner = keyCorner,
                                    fontFamily = keyFontFamily,
                                    modifier = Modifier.weight(0.9f)
                                ) {
                                    typedSample = appendPreviewChar(typedSample, ".")
                                }
                                MiniIconKeyCap(
                                    icon = Icons.AutoMirrored.Rounded.KeyboardReturn,
                                    bg = palette.keyAction,
                                    fg = palette.onAction,
                                    shadowColor = palette.shadowLip,
                                    showLip = showLip,
                                    corner = 18.dp,
                                    modifier = Modifier.weight(1.5f)
                                ) {
                                    typedSample = "Tap keys to preview"
                                }
                            }
                        }

                        if (state.oneHandedMode == Settings.ONE_HANDED_LEFT) {
                            MiniOneHandedGutter(palette = palette)
                        }
                    }
                }
            }
        }
    }
}

private fun appendPreviewChar(current: String, ch: String): String {
    val base = if (current == "Tap keys to preview") "" else current
    val next = base + ch
    return if (next.length > 22) next.takeLast(22) else next
}

@Composable
private fun MiniOneHandedGutter(palette: PreviewPalette) {
    Column(
        modifier = Modifier.width(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(palette.toolbarSurface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = null,
                tint = palette.textPrimary,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

@Composable
private fun MiniKeyCap(
    label: String,
    hint: String?,
    bg: Color,
    fg: Color,
    hintColor: Color,
    shadowColor: Color,
    showLip: Boolean,
    corner: Dp,
    fontFamily: FontFamily,
    modifier: Modifier = Modifier,
    textSizeSp: Float = 13f,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .height(31.dp)
            .clip(shape)
            .background(if (showLip && bg != Color.Transparent) shadowColor else Color.Transparent)
            .padding(bottom = if (showLip && bg != Color.Transparent) 1.5.dp else 0.dp)
            .clip(shape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (hint != null) {
            Text(
                text = hint,
                fontSize = 7.5.sp,
                fontFamily = fontFamily,
                color = hintColor,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 3.dp, top = 1.dp)
            )
        }
        Text(
            text = label,
            fontSize = textSizeSp.sp,
            fontFamily = fontFamily,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
private fun MiniIconKeyCap(
    icon: ImageVector,
    bg: Color,
    fg: Color,
    shadowColor: Color,
    showLip: Boolean,
    corner: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .height(31.dp)
            .clip(shape)
            .background(if (showLip && bg != Color.Transparent) shadowColor else Color.Transparent)
            .padding(bottom = if (showLip && bg != Color.Transparent) 1.5.dp else 0.dp)
            .clip(shape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(14.dp)
        )
    }
}
