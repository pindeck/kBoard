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
import rkr.simplekeyboard.inputmethod.latin.settings.Settings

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
        fun onSwitchLanguage()
        fun onOpenSettings()
        fun onQuickPaste(item: ClipboardItem)
        fun onDismissQuickPaste()
        fun onSuggestionSelected(index: Int, suggestion: String)
        fun onTogglePinTool(toolId: String)
    }

    var listener: Listener? = null

    private var themeColors: ImeThemeColors = ImeThemeColors.resolve(context)
    private var activeMode: ImePanelMode = ImePanelMode.KEYBOARD
    private var oneHandedActive: Boolean = false
    private var numberRowActive: Boolean = false
    private var languageCode: String = "EN"
    private var showAllTools: Boolean = false
    private var showToolsOverride: Boolean = false
    private var quickPasteItem: ClipboardItem? = null
    private var pinnedToolIds: Set<String> = setOf(
        Settings.TOOL_EMOJI,
        Settings.TOOL_CLIPBOARD,
        Settings.TOOL_TEXT_EDIT,
        Settings.TOOL_SETTINGS
    )
    private var suggestions: List<String> = emptyList()
    private var isGlideSuggestions: Boolean = false

    private val density = resources.displayMetrics.density
    private val actionsScroll: HorizontalScrollView
    private val actionsRow: LinearLayout

    private val suggestionsRow: LinearLayout
    private val suggestionSlots: Array<TextView>

    private val emojiBtn: ImageButton
    private val clipboardBtn: ImageButton
    private val textEditBtn: ImageButton
    private val oneHandedBtn: ImageButton
    private val numberRowBtn: TextView
    private val languageBtn: TextView
    private val settingsBtn: ImageButton
    private val moreToolsBtn: TextView

    private val quickPasteChip: LinearLayout
    private val quickPasteIcon: ImageView
    private val quickPasteText: TextView
    private val quickPasteDismiss: ImageButton

    private val orderedToolEntries: List<Pair<String, View>>

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val hPad = dp(8)
        val vPad = dp(4)
        setPadding(hPad, vPad, hPad, vPad)
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(48))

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
            contentDescription = context.getString(R.string.toolbar_dismiss_paste)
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
            marginStart = dp(2)
            marginEnd = dp(6)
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
        }.apply {
            setOnLongClickListener {
                listener?.onTogglePinTool(Settings.TOOL_EMOJI)
                true
            }
        }
        clipboardBtn = createIconButton(
            R.drawable.ic_gboard_clipboard,
            context.getString(R.string.toolbar_clipboard)
        ) {
            listener?.onPanelToggle(ImePanelMode.CLIPBOARD)
        }.apply {
            setOnLongClickListener {
                listener?.onTogglePinTool(Settings.TOOL_CLIPBOARD)
                true
            }
        }
        textEditBtn = createIconButton(
            R.drawable.ic_gboard_text_edit,
            context.getString(R.string.toolbar_text_edit)
        ) {
            listener?.onPanelToggle(ImePanelMode.TEXT_EDIT)
        }.apply {
            setOnLongClickListener {
                listener?.onTogglePinTool(Settings.TOOL_TEXT_EDIT)
                true
            }
        }
        oneHandedBtn = createIconButton(
            R.drawable.ic_gboard_one_handed,
            context.getString(R.string.toolbar_one_handed)
        ) {
            listener?.onToggleOneHanded()
        }.apply {
            setOnLongClickListener {
                listener?.onTogglePinTool(Settings.TOOL_ONE_HANDED)
                true
            }
        }
        numberRowBtn = TextView(context).apply {
            text = "123"
            contentDescription = context.getString(R.string.toolbar_number_row)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create(themeColors.typeface, Typeface.BOLD)
            setOnClickListener { listener?.onToggleNumberRow() }
            setOnLongClickListener {
                listener?.onTogglePinTool(Settings.TOOL_NUMBER_ROW)
                true
            }
        }
        languageBtn = TextView(context).apply {
            text = languageCode
            contentDescription = context.getString(R.string.toolbar_language)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create(themeColors.typeface, Typeface.BOLD)
            setOnClickListener { listener?.onSwitchLanguage() }
            setOnLongClickListener {
                listener?.onTogglePinTool(Settings.TOOL_LANGUAGE)
                true
            }
        }
        settingsBtn = createIconButton(
            R.drawable.sym_keyboard_settings,
            context.getString(R.string.toolbar_settings)
        ) {
            listener?.onOpenSettings()
        }.apply {
            setOnLongClickListener {
                listener?.onTogglePinTool(Settings.TOOL_SETTINGS)
                true
            }
        }

        orderedToolEntries = listOf(
            Settings.TOOL_EMOJI to emojiBtn,
            Settings.TOOL_CLIPBOARD to clipboardBtn,
            Settings.TOOL_TEXT_EDIT to textEditBtn,
            Settings.TOOL_ONE_HANDED to oneHandedBtn,
            Settings.TOOL_NUMBER_ROW to numberRowBtn,
            Settings.TOOL_LANGUAGE to languageBtn,
            Settings.TOOL_SETTINGS to settingsBtn
        )
        for ((_, btn) in orderedToolEntries) {
            actionsRow.addView(btn, LayoutParams(dp(44), dp(38)))
        }

        actionsScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            isFillViewport = true
            addView(actionsRow, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        }
        addView(actionsScroll, LayoutParams(0, LayoutParams.MATCH_PARENT, 4f))

        moreToolsBtn = TextView(context).apply {
            text = "•••"
            contentDescription = context.getString(R.string.toolbar_more_tools)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.create(themeColors.typeface, Typeface.BOLD)
            setOnClickListener {
                if (suggestions.isNotEmpty() && activeMode == ImePanelMode.KEYBOARD) {
                    if (!showToolsOverride) {
                        showToolsOverride = true
                        showAllTools = false
                    } else if (!showAllTools) {
                        showAllTools = true
                    } else {
                        showAllTools = false
                        showToolsOverride = false
                    }
                } else {
                    showAllTools = !showAllTools
                }
                applyStateVisuals()
            }
        }
        addView(moreToolsBtn, LayoutParams(dp(44), dp(38)).apply {
            marginStart = dp(4)
        })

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
        languageBtn.typeface = Typeface.create(colors.typeface, Typeface.BOLD)
        moreToolsBtn.typeface = Typeface.create(colors.typeface, Typeface.BOLD)
        for (slot in suggestionSlots) {
            slot.typeface = colors.typeface
        }
        applyStateVisuals()
    }

    fun updateState(
        mode: ImePanelMode,
        oneHanded: Boolean,
        numberRow: Boolean,
        quickPaste: ClipboardItem?,
        pinnedTools: Set<String> = pinnedToolIds,
        langCode: String = languageCode
    ) {
        activeMode = mode
        oneHandedActive = oneHanded
        numberRowActive = numberRow
        languageCode = langCode.ifBlank { "EN" }.uppercase()
        quickPasteItem = quickPaste
        pinnedToolIds = pinnedTools.take(Settings.MAX_PINNED_TOOLBAR_TOOLS).toSet()
        if (mode != ImePanelMode.KEYBOARD) {
            showToolsOverride = false
        }
        applyStateVisuals()
    }

    fun setSuggestions(list: List<String>, isGlide: Boolean) {
        if (suggestions == list && isGlideSuggestions == isGlide) return
        suggestions = list
        isGlideSuggestions = isGlide
        showToolsOverride = false
        applyStateVisuals()
    }

    private fun isActiveTool(toolId: String): Boolean {
        return when (toolId) {
            Settings.TOOL_EMOJI -> activeMode == ImePanelMode.EMOJI
            Settings.TOOL_CLIPBOARD -> activeMode == ImePanelMode.CLIPBOARD
            Settings.TOOL_TEXT_EDIT -> activeMode == ImePanelMode.TEXT_EDIT
            Settings.TOOL_ONE_HANDED -> oneHandedActive
            else -> false
        }
    }

    private fun computeVisibleToolIds(showQuickPaste: Boolean): Set<String> {
        if (showAllTools) {
            return orderedToolEntries.map { it.first }.toSet()
        }
        val selected = LinkedHashSet<String>(Settings.MAX_PINNED_TOOLBAR_TOOLS)
        // Always ensure active panel tool is visible when open
        for ((id, _) in orderedToolEntries) {
            if (isActiveTool(id) && selected.size < Settings.MAX_PINNED_TOOLBAR_TOOLS) {
                selected.add(id)
            }
        }
        // Add pinned tools in display order up to 4 max (leaving slot 5 for •••)
        val maxPinnedShown = if (showQuickPaste) 2 else Settings.MAX_PINNED_TOOLBAR_TOOLS
        for ((id, _) in orderedToolEntries) {
            if (selected.size >= maxPinnedShown) break
            if (id in pinnedToolIds) {
                selected.add(id)
            }
        }
        return selected
    }

    private fun applyStateVisuals() {
        val c = themeColors
        val radius = dp(18).toFloat()

        val showingSuggestions = suggestions.isNotEmpty() &&
            activeMode == ImePanelMode.KEYBOARD &&
            !showToolsOverride

        // Always keep ••• as the last slot on the toolbar
        moreToolsBtn.visibility = View.VISIBLE
        moreToolsBtn.text = "•••"
        moreToolsBtn.background = c.pillRippleDrawable(
            if (showAllTools && !showingSuggestions) c.functionalContainer else c.surfaceContainer,
            radius
        )
        moreToolsBtn.setTextColor(
            if (showAllTools && !showingSuggestions) c.accent else c.textPrimary
        )

        if (showingSuggestions) {
            suggestionsRow.visibility = View.VISIBLE
            quickPasteChip.visibility = View.GONE
            actionsScroll.visibility = View.GONE

            (moreToolsBtn.layoutParams as LayoutParams).apply {
                width = dp(44)
                height = dp(38)
                weight = 0f
                marginStart = dp(4)
                marginEnd = 0
            }
            moreToolsBtn.requestLayout()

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

        val showQuickPaste = quickPasteItem != null &&
            activeMode == ImePanelMode.KEYBOARD &&
            !showAllTools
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

        val visibleIds = computeVisibleToolIds(showQuickPaste)
        var visibleCount = 0
        for ((id, btn) in orderedToolEntries) {
            val isVisible = id in visibleIds
            btn.visibility = if (isVisible) View.VISIBLE else View.GONE
            if (isVisible) visibleCount++
        }

        val evenlySpacedPinned = !showAllTools && !showQuickPaste && visibleCount > 0
        actionsScroll.visibility = if (visibleCount > 0) View.VISIBLE else View.GONE
        actionsScroll.isFillViewport = evenlySpacedPinned

        val scrollLp = actionsScroll.layoutParams as LayoutParams
        val moreLp = moreToolsBtn.layoutParams as LayoutParams

        if (evenlySpacedPinned) {
            scrollLp.width = 0
            scrollLp.weight = visibleCount.toFloat()
            moreLp.width = 0
            moreLp.weight = 1f
            moreLp.marginStart = dp(4)
            moreLp.marginEnd = dp(2)
        } else if (showQuickPaste) {
            scrollLp.width = LayoutParams.WRAP_CONTENT
            scrollLp.weight = 0f
            moreLp.width = dp(42)
            moreLp.weight = 0f
            moreLp.marginStart = dp(4)
            moreLp.marginEnd = 0
        } else if (visibleCount == 0) {
            scrollLp.width = 0
            scrollLp.weight = 1f
            moreLp.width = dp(48)
            moreLp.weight = 0f
            moreLp.marginStart = dp(4)
            moreLp.marginEnd = 0
        } else {
            // showAllTools expanded horizontal strip with ••• anchored last
            scrollLp.width = 0
            scrollLp.weight = 1f
            moreLp.width = dp(46)
            moreLp.weight = 0f
            moreLp.marginStart = dp(6)
            moreLp.marginEnd = 0
        }
        actionsScroll.layoutParams = scrollLp
        moreToolsBtn.layoutParams = moreLp

        for ((id, btn) in orderedToolEntries) {
            if (btn.visibility != View.VISIBLE) continue
            val lp = btn.layoutParams as LayoutParams
            if (evenlySpacedPinned) {
                lp.width = 0
                lp.height = dp(38)
                lp.weight = 1f
                lp.marginStart = dp(4)
                lp.marginEnd = dp(4)
            } else {
                lp.width = if (showQuickPaste) dp(40) else dp(46)
                lp.height = dp(38)
                lp.weight = 0f
                lp.marginStart = dp(3)
                lp.marginEnd = dp(3)
            }
            btn.layoutParams = lp
        }
        actionsRow.requestLayout()
        moreToolsBtn.requestLayout()

        languageBtn.text = languageCode

        styleToolIcon(emojiBtn, activeMode == ImePanelMode.EMOJI, Settings.TOOL_EMOJI in pinnedToolIds)
        styleToolIcon(clipboardBtn, activeMode == ImePanelMode.CLIPBOARD, Settings.TOOL_CLIPBOARD in pinnedToolIds)
        styleToolIcon(textEditBtn, activeMode == ImePanelMode.TEXT_EDIT, Settings.TOOL_TEXT_EDIT in pinnedToolIds)
        styleToolIcon(oneHandedBtn, oneHandedActive, Settings.TOOL_ONE_HANDED in pinnedToolIds)
        styleToolIcon(settingsBtn, false, Settings.TOOL_SETTINGS in pinnedToolIds)

        styleToolText(numberRowBtn, numberRowActive, Settings.TOOL_NUMBER_ROW in pinnedToolIds)
        styleToolText(languageBtn, false, Settings.TOOL_LANGUAGE in pinnedToolIds)
    }

    private fun styleToolIcon(button: ImageButton, active: Boolean, pinned: Boolean) {
        val c = themeColors
        val radius = dp(18).toFloat()
        val strokeColor = if (showAllTools && pinned && !active) c.accent else 0
        val strokeWidth = if (strokeColor != 0) dp(1) else 0
        if (active) {
            button.background = c.pillRippleDrawable(c.accent, radius)
            button.setColorFilter(c.onAccent)
        } else {
            button.background = c.pillRippleDrawable(c.surfaceContainer, radius, strokeColor, strokeWidth)
            button.setColorFilter(c.textPrimary)
        }
    }

    private fun styleToolText(button: TextView, active: Boolean, pinned: Boolean) {
        val c = themeColors
        val radius = dp(18).toFloat()
        val strokeColor = if (showAllTools && pinned && !active) c.accent else 0
        val strokeWidth = if (strokeColor != 0) dp(1) else 0
        button.background = c.pillRippleDrawable(
            if (active) c.accent else c.surfaceContainer,
            radius,
            strokeColor,
            strokeWidth
        )
        button.setTextColor(if (active) c.onAccent else c.textPrimary)
    }

    private fun dp(value: Int): Int = (value * density).toInt()
}
