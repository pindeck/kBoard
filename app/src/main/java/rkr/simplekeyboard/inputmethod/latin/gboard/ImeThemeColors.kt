package rkr.simplekeyboard.inputmethod.latin.gboard

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.ContextThemeWrapper
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import rkr.simplekeyboard.inputmethod.R
import rkr.simplekeyboard.inputmethod.compat.PreferenceManagerCompat
import rkr.simplekeyboard.inputmethod.keyboard.KeyboardTheme
import rkr.simplekeyboard.inputmethod.latin.settings.Settings
import rkr.simplekeyboard.inputmethod.latin.utils.ResourceUtils

data class ImeThemeColors(
    val background: Int,
    val surfaceContainer: Int,
    val keySurface: Int,
    val functionalContainer: Int,
    val accent: Int,
    val onAccent: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val divider: Int,
    val isDark: Boolean,
    val typeface: Typeface
) {
    fun pillRippleDrawable(
        fillColor: Int,
        cornerRadiusPx: Float,
        strokeColor: Int = Color.TRANSPARENT,
        strokeWidthPx: Int = 0
    ): RippleDrawable {
        val bgShape = GradientDrawable().apply {
            this.shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerRadiusPx
            setColor(fillColor)
            if (strokeWidthPx > 0 && strokeColor != Color.TRANSPARENT) {
                setStroke(strokeWidthPx, strokeColor)
            }
        }
        val maskShape = GradientDrawable().apply {
            this.shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerRadiusPx
            setColor(Color.WHITE)
        }
        val rippleColor = ColorUtils.setAlphaComponent(if (isDark) Color.WHITE else Color.BLACK, 36)
        return RippleDrawable(ColorStateList.valueOf(rippleColor), bgShape, maskShape)
    }

    companion object {
        fun resolve(context: Context): ImeThemeColors {
            val prefs = PreferenceManagerCompat.getDeviceSharedPreferences(context)
            val theme = Settings.getKeyboardTheme(context)
            val hasCustom = theme.mCustomColorSupport && Settings.hasCustomKeyboardColor(prefs)
            val customBg = Settings.readKeyboardColor(prefs, context)
            val themedCtx = ContextThemeWrapper(context, theme.mStyleId)

            val defaultBg = when (theme.mThemeId) {
                KeyboardTheme.THEME_ID_M3E, KeyboardTheme.THEME_ID_M3E_BORDERLESS ->
                    ContextCompat.getColor(themedCtx, R.color.background_m3e)
                KeyboardTheme.THEME_ID_SYSTEM, KeyboardTheme.THEME_ID_SYSTEM_BORDER ->
                    ContextCompat.getColor(themedCtx, R.color.background_lxx_system)
                KeyboardTheme.THEME_ID_DARK, KeyboardTheme.THEME_ID_DARK_BORDER ->
                    ContextCompat.getColor(themedCtx, R.color.background_lxx_dark)
                else -> ContextCompat.getColor(themedCtx, R.color.background_lxx_light)
            }

            val bg = if (hasCustom) customBg else defaultBg
            val isDark = !ResourceUtils.isBrightColor(bg)

            val isM3e = theme.mThemeId == KeyboardTheme.THEME_ID_M3E ||
                theme.mThemeId == KeyboardTheme.THEME_ID_M3E_BORDERLESS

            val textPrimary = if (hasCustom) {
                if (isDark) Color.parseColor("#ECEEF8") else Color.parseColor("#1A1C24")
            } else if (isM3e) {
                ContextCompat.getColor(themedCtx, R.color.key_text_color_m3e)
            } else if (theme.mThemeId == KeyboardTheme.THEME_ID_SYSTEM || theme.mThemeId == KeyboardTheme.THEME_ID_SYSTEM_BORDER) {
                ContextCompat.getColor(themedCtx, R.color.key_text_color_lxx_system)
            } else if (isDark) {
                ContextCompat.getColor(themedCtx, R.color.key_text_color_lxx_dark)
            } else {
                ContextCompat.getColor(themedCtx, R.color.key_text_color_lxx_light)
            }

            val textSecondary = ColorUtils.setAlphaComponent(textPrimary, 170)

            val accent = if (isM3e) {
                ContextCompat.getColor(themedCtx, R.color.key_action_normal_m3e)
            } else {
                ContextCompat.getColor(themedCtx, R.color.key_action_normal_m3e)
            }
            val onAccent = if (isM3e) {
                ContextCompat.getColor(themedCtx, R.color.key_action_icon_color_m3e)
            } else {
                ContextCompat.getColor(themedCtx, R.color.key_action_icon_color_m3e)
            }

            val keySurface = if (hasCustom) {
                ColorUtils.blendARGB(bg, if (isDark) Color.WHITE else Color.BLACK, if (isDark) 0.14f else 0.08f)
            } else if (isM3e) {
                ContextCompat.getColor(themedCtx, R.color.key_background_normal_m3e)
            } else {
                ColorUtils.blendARGB(bg, if (isDark) Color.WHITE else Color.BLACK, if (isDark) 0.12f else 0.07f)
            }

            val surfaceContainer = if (hasCustom) {
                ColorUtils.blendARGB(bg, if (isDark) Color.WHITE else Color.BLACK, if (isDark) 0.08f else 0.05f)
            } else if (isM3e) {
                ContextCompat.getColor(themedCtx, R.color.background_secondary_m3e)
            } else {
                ColorUtils.blendARGB(bg, if (isDark) Color.WHITE else Color.BLACK, if (isDark) 0.08f else 0.05f)
            }

            val functionalContainer = if (hasCustom) {
                ColorUtils.blendARGB(bg, accent, 0.22f)
            } else if (isM3e) {
                ContextCompat.getColor(themedCtx, R.color.key_functional_normal_m3e)
            } else {
                ColorUtils.blendARGB(bg, accent, 0.20f)
            }

            val divider = ColorUtils.setAlphaComponent(textPrimary, 28)

            val typeface = Typeface.DEFAULT

            return ImeThemeColors(
                background = bg,
                surfaceContainer = surfaceContainer,
                keySurface = keySurface,
                functionalContainer = functionalContainer,
                accent = accent,
                onAccent = onAccent,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                divider = divider,
                isDark = isDark,
                typeface = typeface
            )
        }
    }
}
