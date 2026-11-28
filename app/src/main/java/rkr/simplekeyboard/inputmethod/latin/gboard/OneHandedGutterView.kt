package rkr.simplekeyboard.inputmethod.latin.gboard

import android.content.Context
import android.util.TypedValue
import android.view.Gravity
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import rkr.simplekeyboard.inputmethod.R

class OneHandedGutterView(context: Context) : LinearLayout(context) {

    interface Listener {
        fun onExpandFullWidth()
        fun onFlipSide()
        fun onOpenSettings()
    }

    var listener: Listener? = null

    private var themeColors: ImeThemeColors = ImeThemeColors.resolve(context)
    private val density = resources.displayMetrics.density

    private val expandBtn: ImageButton
    private val flipBtn: ImageButton
    private val settingsBtn: ImageButton

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER
        setPadding(dp(6), dp(8), dp(6), dp(8))

        expandBtn = createButton(
            R.drawable.ic_gboard_expand,
            context.getString(R.string.one_handed_expand)
        ) { listener?.onExpandFullWidth() }

        flipBtn = createButton(
            R.drawable.ic_gboard_swap_horiz,
            context.getString(R.string.one_handed_flip)
        ) { listener?.onFlipSide() }

        settingsBtn = createButton(
            R.drawable.sym_keyboard_settings,
            context.getString(R.string.toolbar_settings)
        ) { listener?.onOpenSettings() }

        val lp = LayoutParams(dp(48), dp(48)).apply {
            topMargin = dp(6)
            bottomMargin = dp(6)
        }
        addView(expandBtn, lp)
        addView(flipBtn, lp)
        addView(settingsBtn, lp)

        applyTheme(themeColors)
    }

    private fun createButton(
        iconRes: Int,
        desc: String,
        onClick: () -> Unit
    ): ImageButton {
        return ImageButton(context).apply {
            setImageResource(iconRes)
            contentDescription = desc
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(11), dp(11), dp(11), dp(11))
            setOnClickListener { onClick() }
        }
    }

    fun applyTheme(colors: ImeThemeColors) {
        themeColors = colors
        setBackgroundColor(colors.background)
        val radius = dp(24).toFloat()
        listOf(expandBtn, flipBtn, settingsBtn).forEach { btn ->
            btn.background = colors.pillRippleDrawable(colors.surfaceContainer, radius)
            btn.setColorFilter(colors.textPrimary)
        }
    }

    private fun dp(value: Int): Int = (value * density).toInt()
}
