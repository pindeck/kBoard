package rkr.simplekeyboard.inputmethod.latin.gboard

import android.content.Context
import android.graphics.Typeface
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import rkr.simplekeyboard.inputmethod.R

enum class ImePanelMode {
    KEYBOARD,
    EMOJI,
    CLIPBOARD,
    TEXT_EDIT
}

class KeyboardToolbarView(context: Context) : LinearLayout(context) {

    interface Listener {
        fun onPanelToggle(mode: ImePanelMode)
        fun onToggleOneHanded()
        fun onToggleNumberRow()
        fun onOpenSettings()
        fun onQuickPaste(item: ClipboardItem)
        fun onDismissQuickPaste()
        fun onSuggestionSelected(index: Int, suggestion: String)
    }

    var listener: Listener? = null

    private var themeColors: ImeThemeColors = ImeThemeColors.resolve(context)
    private var activeMode: ImePanelMode = ImePanelMode.KEYBOARD
    private var oneHandedActive: Boolean = false
    private var numberRowActive: Boolean = false
    private var collapsed: Boolean = false
    private var showToolsOverride: Boolean = false
    private var quickPasteItem: ClipboardItem? = null
    private var suggestions: List<String> = emptyList()
    private var isGlideSuggestions: Boolean = false

    private val density = resources.displayMetrics.density
    private val collapseBtn: ImageButton
    private val actionsScroll: HorizontalScrollView
    private val actionsRow: LinearLayout

    private val suggestionsRow: LinearLayout
    private val suggestionSlots: Array<TextView>

    private val emojiBtn: ImageButton
    private val clipboardBtn: ImageButton
    private val textEditBtn: ImageButton
    private val oneHandedBtn: ImageButton
    private val numberRowBtn: TextView
    private val settingsBtn: ImageButton

    private val quickPasteChip: LinearLayout
    private val quickPasteIcon: ImageView
    private val quickPasteText: TextView
    private val quickPasteDismiss: ImageButton

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val hPad = dp(8)
        val vPad = dp(4)
        setPadding(hPad, vPad, hPad, vPad)
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(48))

        collapseBtn = createIconButton(
            R.drawable.ic_gboard_chevron_left,
            context.getString(R.string.toolbar_toggle_expand)
        ) {
            if (suggestions.isNotEmpty() && activeMode == ImePanelMode.KEYBOARD) {
                showToolsOverride = !showToolsOverride
                collapsed = false
            } else {
                collapsed = !collapsed
            }
            applyStateVisuals()
        }
        addView(collapseBtn, LayoutParams(dp(44), dp(40)))

        suggestionsRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
        }
        suggestionSlots = Array(3) { index ->
            TextView(context).apply {
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setPadding(dp(10), 0, dp(10), 0)
                setOnClickListener {
                    val textValue = suggestions.getOrNull(index) ?: return@setOnClickListener
                    listener?.onSuggestionSelected(index, textValue)
                }
            }
        }
        for (i in suggestionSlots.indices) {
            val lp = LayoutParams(0, dp(36), 1f).apply {
                marginStart = dp(3)
                marginEnd = dp(3)
            }
            suggestionsRow.addView(suggestionSlots[i], lp)
        }
        addView(suggestionsRow, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))

        quickPasteChip = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), 0, dp(4), 0)
            visibility = View.GONE
            setOnClickListener {
                quickPasteItem?.let { listener?.onQuickPaste(it) }
            }
        }
        quickPasteIcon = ImageView(context).apply {
            setImageResource(R.drawable.ic_gboard_clipboard)
            layoutParams = LayoutParams(dp(16), dp(16))
        }
        quickPasteText = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(6), 0, dp(4), 0)
        }
        quickPasteDismiss = ImageButton(context).apply {
            setImageResource(R.drawable.ic_gboard_close)
            contentDescription = context.getString(R.string.ic_close_desc)
            background = null
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(6), dp(6), dp(6), dp(6))
            layoutParams = LayoutParams(dp(28), dp(28))
            setOnClickListener { listener?.onDismissQuickPaste() }
        }
        quickPasteChip.addView(quickPasteIcon)
        quickPasteChip.addView(quickPasteText, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        quickPasteChip.addView(quickPasteDismiss)
        val chipLp = LayoutParams(0, dp(36), 1f).apply {
            marginStart = dp(4)
            marginEnd = dp(4)
        }
        addView(quickPasteChip, chipLp)

        actionsRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        emojiBtn = createIconButton(
            R.drawable.ic_gboard_emoji,
            context.getString(R.string.toolbar_emoji)
        ) {
            listener?.onPanelToggle(ImePanelMode.EMOJI)
        }
        clipboardBtn = createIconButton(
            R.drawable.ic_gboard_clipboard,
            context.getString(R.string.toolbar_clipboard)
        ) {
            listener?.onPanelToggle(ImePanelMode.CLIPBOARD)
        }
        textEditBtn = createIconButton(
            R.drawable.ic_gboard_text_edit,
            context.getString(R.string.toolbar_text_edit)
        ) {
            listener?.onPanelToggle(ImePanelMode.TEXT_EDIT)
        }
        oneHandedBtn = createIconButton(
            R.drawable.ic_gboard_one_handed,
            context.getString(R.string.toolbar_one_handed)
        ) {
            listener?.onToggleOneHanded()
        }
        numberRowBtn = TextView(context).apply {
            text = "123"
            contentDescription = context.getString(R.string.toolbar_number_row)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create(themeColors.typeface, Typeface.BOLD)
            setOnClickListener { listener?.onToggleNumberRow() }
        }
        settingsBtn = createIconButton(
            R.drawable.sym_keyboard_settings,
            context.getString(R.string.toolbar_settings)
        ) {
            listener?.onOpenSettings()
        }

        val btnLp = LayoutParams(dp(46), dp(38)).apply {
            marginStart = dp(3)
            marginEnd = dp(3)
        }
        actionsRow.addView(emojiBtn, btnLp)
        actionsRow.addView(clipboardBtn, btnLp)
        actionsRow.addView(textEditBtn, btnLp)
        actionsRow.addView(oneHandedBtn, btnLp)
        actionsRow.addView(numberRowBtn, btnLp)
        actionsRow.addView(settingsBtn, btnLp)

        actionsScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(actionsRow, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        }
        addView(actionsScroll, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))

        applyTheme(themeColors)
    }

    private fun createIconButton(
        iconRes: Int,
        desc: String,
        onClick: () -> Unit
    ): ImageButton {
        return ImageButton(context).apply {
            setImageResource(iconRes)
            contentDescription = desc
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setOnClickListener { onClick() }
        }
    }

    fun applyTheme(colors: ImeThemeColors) {
        themeColors = colors
        setBackgroundColor(colors.background)
        quickPasteText.typeface = colors.typeface
        numberRowBtn.typeface = Typeface.create(colors.typeface, Typeface.BOLD)
        for (slot in suggestionSlots) {
            slot.typeface = colors.typeface
        }
        applyStateVisuals()
    }

    fun updateState(
        mode: ImePanelMode,
        oneHanded: Boolean,
        numberRow: Boolean,
        quickPaste: ClipboardItem?
    ) {
        activeMode = mode
        oneHandedActive = oneHanded
        numberRowActive = numberRow
        quickPasteItem = quickPaste
        if (mode != ImePanelMode.KEYBOARD) {
            showToolsOverride = false
        }
        applyStateVisuals()
    }

    fun setSuggestions(list: List<String>, isGlide: Boolean) {
        if (suggestions == list && isGlideSuggestions == isGlide) return
        suggestions = list
        isGlideSuggestions = isGlide
        if (list.isNotEmpty()) {
            showToolsOverride = false
        } else {
            showToolsOverride = false
        }
        applyStateVisuals()
    }

    private fun applyStateVisuals() {
        val c = themeColors
        val radius = dp(18).toFloat()

        val showingSuggestions = suggestions.isNotEmpty() &&
            activeMode == ImePanelMode.KEYBOARD &&
            !showToolsOverride

        collapseBtn.setImageResource(
            if (showingSuggestions || collapsed) {
                R.drawable.ic_gboard_chevron_right
            } else {
                R.drawable.ic_gboard_chevron_left
            }
        )
        collapseBtn.setColorFilter(c.textPrimary)
        collapseBtn.background = c.pillRippleDrawable(c.surfaceContainer, radius)

        if (showingSuggestions) {
            suggestionsRow.visibility = View.VISIBLE
            quickPasteChip.visibility = View.GONE
            actionsScroll.visibility = View.GONE

            for (i in suggestionSlots.indices) {
                val slot = suggestionSlots[i]
                val candidate = suggestions.getOrNull(i)
                if (candidate == null) {
                    slot.visibility = View.INVISIBLE
                    slot.text = ""
                } else {
                    slot.visibility = View.VISIBLE
                    slot.text = candidate
                    val isPrimary = i == 0
                    slot.typeface = if (isPrimary) {
                        Typeface.create(c.typeface, Typeface.BOLD)
                    } else {
                        c.typeface
                    }
                    slot.setTextColor(if (isPrimary && isGlideSuggestions) c.accent else c.textPrimary)
                    slot.background = c.pillRippleDrawable(
                        if (isPrimary) c.functionalContainer else c.surfaceContainer,
                        radius
                    )
                }
            }
            return
        }

        suggestionsRow.visibility = View.GONE

        val showQuickPaste = quickPasteItem != null && activeMode == ImePanelMode.KEYBOARD
        if (showQuickPaste) {
            quickPasteChip.visibility = View.VISIBLE
            quickPasteChip.background = c.pillRippleDrawable(c.functionalContainer, radius)
            quickPasteIcon.setColorFilter(c.accent)
            quickPasteText.setTextColor(c.textPrimary)
            quickPasteText.text = quickPasteItem?.text?.replace('\n', ' ')
            quickPasteDismiss.setColorFilter(c.textSecondary)
        } else {
            quickPasteChip.visibility = View.GONE
        }

        actionsScroll.visibility = if (collapsed && !showQuickPaste) View.GONE else View.VISIBLE
        if (showQuickPaste) {
            (actionsScroll.layoutParams as LayoutParams).weight = 0f
            (actionsScroll.layoutParams as LayoutParams).width = LayoutParams.WRAP_CONTENT
            oneHandedBtn.visibility = View.GONE
            numberRowBtn.visibility = View.GONE
        } else {
            (actionsScroll.layoutParams as LayoutParams).weight = 1f
            (actionsScroll.layoutParams as LayoutParams).width = 0
            oneHandedBtn.visibility = View.VISIBLE
            numberRowBtn.visibility = View.VISIBLE
        }
        actionsScroll.requestLayout()

        styleToolIcon(emojiBtn, activeMode == ImePanelMode.EMOJI)
        styleToolIcon(clipboardBtn, activeMode == ImePanelMode.CLIPBOARD)
        styleToolIcon(textEditBtn, activeMode == ImePanelMode.TEXT_EDIT)
        styleToolIcon(oneHandedBtn, oneHandedActive)
        styleToolIcon(settingsBtn, false)

        numberRowBtn.background = c.pillRippleDrawable(
            if (numberRowActive) c.accent else c.surfaceContainer,
            radius
        )
        numberRowBtn.setTextColor(if (numberRowActive) c.onAccent else c.textPrimary)
    }

    private fun styleToolIcon(button: ImageButton, active: Boolean) {
        val c = themeColors
        val radius = dp(18).toFloat()
        if (active) {
            button.background = c.pillRippleDrawable(c.accent, radius)
            button.setColorFilter(c.onAccent)
        } else {
            button.background = c.pillRippleDrawable(c.surfaceContainer, radius)
            button.setColorFilter(c.textPrimary)
        }
    }

    private fun dp(value: Int): Int = (value * density).toInt()
}
