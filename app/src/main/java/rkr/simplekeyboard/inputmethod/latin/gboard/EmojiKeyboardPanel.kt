package rkr.simplekeyboard.inputmethod.latin.gboard

import android.content.Context
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import rkr.simplekeyboard.inputmethod.R

class EmojiKeyboardPanel(context: Context) : LinearLayout(context) {

    interface Listener {
        fun onEmojiSelected(emoji: String)
        fun onBackspace()
        fun onClosePanel()
    }

    var listener: Listener? = null

    private var themeColors: ImeThemeColors = ImeThemeColors.resolve(context)
    private var selectedCategoryId: String = "recent"
    private var selectedTagKeyword: String = ""
    private val density = resources.displayMetrics.density

    private val filterChipsRow: LinearLayout
    private val emojiScroll: ScrollView
    private val emojiGridContainer: LinearLayout
    private val bottomBar: LinearLayout
    private val abcButton: TextView
    private val categoryTabsRow: LinearLayout
    private val backspaceButton: ImageButton

    private val repeatHandler = Handler(Looper.getMainLooper())
    private val backspaceRepeater = object : Runnable {
        override fun run() {
            listener?.onBackspace()
            repeatHandler.postDelayed(this, 60L)
        }
    }

    init {
        orientation = VERTICAL
        setPadding(dp(6), dp(4), dp(6), dp(6))

        // Quick keyword filter pills (Happy, Love, Hands, Fire, Food, Kaomoji)
        filterChipsRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(2), dp(4), dp(4))
        }
        val filterScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(filterChipsRow, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        }
        addView(filterScroll, LayoutParams(LayoutParams.MATCH_PARENT, dp(38)))

        // Scrollable emoji grid
        emojiGridContainer = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(2), dp(2), dp(2), dp(4))
        }
        emojiScroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = true
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            addView(emojiGridContainer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
        addView(emojiScroll, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))

        // Bottom navigation bar: [ABC] [categories...] [⌫]
        bottomBar = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(4), dp(4), 0)
        }
        abcButton = TextView(context).apply {
            text = "ABC"
            contentDescription = context.getString(R.string.nav_typing)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setOnClickListener { listener?.onClosePanel() }
        }
        bottomBar.addView(abcButton, LayoutParams(dp(56), dp(42)))

        categoryTabsRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val tabsScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(categoryTabsRow, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        }
        val tabsLp = LayoutParams(0, dp(42), 1f).apply {
            marginStart = dp(4)
            marginEnd = dp(4)
        }
        bottomBar.addView(tabsScroll, tabsLp)

        backspaceButton = ImageButton(context).apply {
            setImageResource(R.drawable.sym_keyboard_delete)
            contentDescription = context.getString(R.string.spoken_description_delete)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(10), dp(10), dp(10), dp(10))
            setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.isPressed = true
                        listener?.onBackspace()
                        repeatHandler.removeCallbacks(backspaceRepeater)
                        repeatHandler.postDelayed(backspaceRepeater, 380L)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.isPressed = false
                        repeatHandler.removeCallbacks(backspaceRepeater)
                        true
                    }
                    else -> false
                }
            }
        }
        bottomBar.addView(backspaceButton, LayoutParams(dp(54), dp(42)))

        addView(bottomBar, LayoutParams(LayoutParams.MATCH_PARENT, dp(48)))

        applyTheme(themeColors)
        refreshContent()
    }

    fun setPanelHeight(heightPx: Int) {
        if (heightPx <= 0) return
        val lp = layoutParams ?: LayoutParams(LayoutParams.MATCH_PARENT, heightPx)
        lp.height = heightPx
        layoutParams = lp
    }

    fun applyTheme(colors: ImeThemeColors) {
        themeColors = colors
        setBackgroundColor(colors.background)
        abcButton.typeface = Typeface.create(colors.typeface, Typeface.BOLD)
        abcButton.background = colors.pillRippleDrawable(colors.functionalContainer, dp(18).toFloat())
        abcButton.setTextColor(colors.textPrimary)
        backspaceButton.background = colors.pillRippleDrawable(colors.functionalContainer, dp(18).toFloat())
        backspaceButton.setColorFilter(colors.textPrimary)
        rebuildFilterChips()
        rebuildCategoryTabs()
        rebuildEmojiGrid()
    }

    fun refreshContent() {
        rebuildFilterChips()
        rebuildCategoryTabs()
        rebuildEmojiGrid()
    }

    private fun rebuildFilterChips() {
        filterChipsRow.removeAllViews()
        val c = themeColors
        for ((label, keyword) in EmojiRepository.quickFilterTags) {
            val active = selectedTagKeyword == keyword && (keyword.isNotEmpty() || selectedCategoryId != "recent")
            val isAll = keyword.isEmpty() && selectedTagKeyword.isEmpty()
            val highlighted = (keyword.isNotEmpty() && selectedTagKeyword == keyword) || isAll
            val chip = TextView(context).apply {
                text = label
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = if (highlighted) Typeface.create(c.typeface, Typeface.BOLD) else c.typeface
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(4), dp(12), dp(4))
                setTextColor(if (highlighted) c.onAccent else c.textPrimary)
                background = c.pillRippleDrawable(
                    if (highlighted) c.accent else c.surfaceContainer,
                    dp(16).toFloat()
                )
                setOnClickListener {
                    selectedTagKeyword = keyword
                    if (keyword == "kaomoji") {
                        selectedCategoryId = "kaomoji"
                        selectedTagKeyword = ""
                    }
                    emojiScroll.scrollTo(0, 0)
                    refreshContent()
                }
            }
            val lp = LayoutParams(LayoutParams.WRAP_CONTENT, dp(30)).apply {
                marginEnd = dp(6)
            }
            filterChipsRow.addView(chip, lp)
        }
    }

    private fun rebuildCategoryTabs() {
        categoryTabsRow.removeAllViews()
        val c = themeColors
        val tabs = mutableListOf(Triple("recent", "🕒", "Recent"))
        EmojiRepository.getCategories(context).forEach { cat ->
            tabs.add(Triple(cat.id, cat.icon, cat.label))
        }
        for ((id, icon, label) in tabs) {
            val active = selectedTagKeyword.isEmpty() && selectedCategoryId == id
            val tabView = TextView(context).apply {
                text = icon
                contentDescription = label
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (id == "kaomoji") 11f else 17f)
                setTextColor(if (active) c.onAccent else c.textPrimary)
                background = c.pillRippleDrawable(
                    if (active) c.accent else android.graphics.Color.TRANSPARENT,
                    dp(16).toFloat()
                )
                setOnClickListener {
                    selectedTagKeyword = ""
                    selectedCategoryId = id
                    emojiScroll.scrollTo(0, 0)
                    refreshContent()
                }
            }
            val lp = LayoutParams(dp(42), dp(36)).apply {
                marginEnd = dp(2)
            }
            categoryTabsRow.addView(tabView, lp)
        }
    }

    private fun rebuildEmojiGrid() {
        emojiGridContainer.removeAllViews()
        val c = themeColors
        val entries: List<EmojiEntry> = if (selectedTagKeyword.isNotEmpty()) {
            EmojiRepository.filterByKeyword(context, selectedTagKeyword)
        } else if (selectedCategoryId == "recent") {
            EmojiRepository.getRecentEmojis(context)
        } else {
            EmojiRepository.getCategories(context).firstOrNull { it.id == selectedCategoryId }?.items ?: emptyList()
        }

        if (entries.isEmpty()) {
            val emptyView = TextView(context).apply {
                text = context.getString(R.string.emoji_no_results)
                gravity = Gravity.CENTER
                typeface = c.typeface
                setTextColor(c.textSecondary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setPadding(dp(16), dp(32), dp(16), dp(32))
            }
            emojiGridContainer.addView(emptyView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            return
        }

        val isKaomoji = selectedCategoryId == "kaomoji" || selectedTagKeyword == "kaomoji"
        val columns = if (isKaomoji) 2 else 7
        val rowHeight = if (isKaomoji) dp(48) else dp(46)
        val radius = dp(12).toFloat()

        var index = 0
        while (index < entries.size) {
            val row = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            for (col in 0 until columns) {
                val lp = LayoutParams(0, rowHeight, 1f).apply {
                    marginStart = dp(2)
                    marginEnd = dp(2)
                }
                if (index < entries.size) {
                    val entry = entries[index++]
                    val tile = TextView(context).apply {
                        text = entry.symbol
                        gravity = Gravity.CENTER
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isKaomoji) 14f else 24f)
                        setTextColor(c.textPrimary)
                        background = c.pillRippleDrawable(
                            if (isKaomoji) c.keySurface else android.graphics.Color.TRANSPARENT,
                            radius
                        )
                        setOnClickListener {
                            EmojiRepository.recordRecentEmoji(context, entry.symbol)
                            listener?.onEmojiSelected(entry.symbol)
                        }
                    }
                    row.addView(tile, lp)
                } else {
                    row.addView(View(context), lp)
                }
            }
            val rowLp = LayoutParams(LayoutParams.MATCH_PARENT, rowHeight).apply {
                bottomMargin = dp(4)
            }
            emojiGridContainer.addView(row, rowLp)
        }
    }

    fun releaseViews() {
        emojiGridContainer.removeAllViews()
        filterChipsRow.removeAllViews()
        categoryTabsRow.removeAllViews()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        repeatHandler.removeCallbacks(backspaceRepeater)
        emojiGridContainer.removeAllViews()
    }

    private fun dp(value: Int): Int = (value * density).toInt()
}
