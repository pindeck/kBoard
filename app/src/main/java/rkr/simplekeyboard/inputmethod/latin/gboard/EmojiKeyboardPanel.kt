package rkr.simplekeyboard.inputmethod.latin.gboard

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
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
    private val density = resources.displayMetrics.density

    private val emojiListView: ListView
    private val emojiAdapter = EmojiGridAdapter()
    private val bottomBar: LinearLayout
    private val abcButton: TextView
    private val categoryTabsRow: LinearLayout
    private val backspaceButton: ImageButton

    private val tileClickListener = OnClickListener { view ->
        val symbol = view.tag as? String ?: return@OnClickListener
        EmojiRepository.recordRecentEmoji(context, symbol)
        listener?.onEmojiSelected(symbol)
    }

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

        emojiListView = ListView(context).apply {
            divider = null
            dividerHeight = 0
            isVerticalScrollBarEnabled = true
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            adapter = emojiAdapter
        }
        addView(emojiListView, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))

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
        rebuildCategoryTabs()
        emojiAdapter.notifyDataSetChanged()
    }

    fun refreshContent() {
        rebuildCategoryTabs()
        rebuildEmojiRows()
    }

    private fun rebuildCategoryTabs() {
        categoryTabsRow.removeAllViews()
        val c = themeColors
        val tabs = mutableListOf(Triple("recent", "🕒", "Recent"))
        EmojiRepository.getCategories(context).forEach { cat ->
            tabs.add(Triple(cat.id, cat.icon, cat.label))
        }
        for ((id, icon, label) in tabs) {
            val active = selectedCategoryId == id
            val tabView = TextView(context).apply {
                text = icon
                contentDescription = label
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (id == "kaomoji") 11f else 17f)
                setTextColor(if (active) c.onAccent else c.textPrimary)
                background = c.pillRippleDrawable(
                    if (active) c.accent else Color.TRANSPARENT,
                    dp(16).toFloat()
                )
                setOnClickListener {
                    if (selectedCategoryId != id) {
                        selectedCategoryId = id
                        emojiListView.setSelection(0)
                        refreshContent()
                    }
                }
            }
            val lp = LayoutParams(dp(42), dp(36)).apply {
                marginEnd = dp(2)
            }
            categoryTabsRow.addView(tabView, lp)
        }
    }

    private fun rebuildEmojiRows() {
        val entries: List<EmojiEntry> = if (selectedCategoryId == "recent") {
            EmojiRepository.getRecentEmojis(context)
        } else {
            EmojiRepository.getCategories(context).firstOrNull { it.id == selectedCategoryId }?.items
                ?: emptyList()
        }

        if (entries.isEmpty()) {
            emojiAdapter.submitRows(listOf(EmojiRow.Empty))
            return
        }

        val isKaomoji = selectedCategoryId == "kaomoji"
        val cols = if (isKaomoji) KAOMOJI_COLS else EMOJI_COLS
        val rows = ArrayList<EmojiRow>((entries.size + cols - 1) / cols)
        var i = 0
        while (i < entries.size) {
            val end = minOf(i + cols, entries.size)
            val slice = ArrayList<String>(end - i)
            for (k in i until end) {
                slice.add(entries[k].symbol)
            }
            rows.add(if (isKaomoji) EmojiRow.Kaomoji(slice) else EmojiRow.Emoji(slice))
            i = end
        }
        emojiAdapter.submitRows(rows)
    }

    fun releaseViews() {
        emojiAdapter.submitRows(emptyList())
        categoryTabsRow.removeAllViews()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        repeatHandler.removeCallbacks(backspaceRepeater)
        releaseViews()
    }

    private fun dp(value: Int): Int = (value * density).toInt()

    private sealed class EmojiRow {
        object Empty : EmojiRow()
        data class Emoji(val symbols: List<String>) : EmojiRow()
        data class Kaomoji(val symbols: List<String>) : EmojiRow()
    }

    private class RowViewHolder(
        val rowView: LinearLayout,
        val tiles: Array<TextView>
    )

    private inner class EmojiGridAdapter : BaseAdapter() {
        private var rows: List<EmojiRow> = emptyList()

        fun submitRows(newRows: List<EmojiRow>) {
            rows = newRows
            notifyDataSetChanged()
        }

        override fun getCount(): Int = rows.size

        override fun getItem(position: Int): EmojiRow = rows[position]

        override fun getItemId(position: Int): Long = position.toLong()

        override fun getViewTypeCount(): Int = 3

        override fun getItemViewType(position: Int): Int = when (rows[position]) {
            is EmojiRow.Empty -> TYPE_EMPTY
            is EmojiRow.Emoji -> TYPE_EMOJI
            is EmojiRow.Kaomoji -> TYPE_KAOMOJI
        }

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val c = themeColors
            return when (val row = rows[position]) {
                is EmojiRow.Empty -> {
                    val tv = (convertView as? TextView) ?: TextView(context).apply {
                        text = context.getString(R.string.emoji_no_results)
                        gravity = Gravity.CENTER
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                        setPadding(dp(16), dp(32), dp(16), dp(32))
                        layoutParams = AbsListView.LayoutParams(
                            LayoutParams.MATCH_PARENT,
                            LayoutParams.WRAP_CONTENT
                        )
                    }
                    tv.typeface = c.typeface
                    tv.setTextColor(c.textSecondary)
                    tv
                }
                is EmojiRow.Emoji -> bindGridRow(
                    convertView = convertView,
                    symbols = row.symbols,
                    cols = EMOJI_COLS,
                    rowHeight = dp(46),
                    textSizeSp = 24f,
                    isKaomoji = false
                )
                is EmojiRow.Kaomoji -> bindGridRow(
                    convertView = convertView,
                    symbols = row.symbols,
                    cols = KAOMOJI_COLS,
                    rowHeight = dp(48),
                    textSizeSp = 14f,
                    isKaomoji = true
                )
            }
        }

        private fun bindGridRow(
            convertView: View?,
            symbols: List<String>,
            cols: Int,
            rowHeight: Int,
            textSizeSp: Float,
            isKaomoji: Boolean
        ): View {
            val c = themeColors
            val holder: RowViewHolder
            val view: View
            if (convertView == null || convertView.tag !is RowViewHolder) {
                val container = LinearLayout(context).apply {
                    orientation = HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(2), 0, dp(2), dp(4))
                    layoutParams = AbsListView.LayoutParams(
                        LayoutParams.MATCH_PARENT,
                        rowHeight + dp(4)
                    )
                }
                val radius = dp(12).toFloat()
                val tiles = Array(cols) {
                    val tv = TextView(context).apply {
                        gravity = Gravity.CENTER
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
                        setTextColor(c.textPrimary)
                        background = c.pillRippleDrawable(
                            if (isKaomoji) c.keySurface else Color.TRANSPARENT,
                            radius
                        )
                        setOnClickListener(tileClickListener)
                    }
                    val lp = LayoutParams(0, rowHeight, 1f).apply {
                        marginStart = dp(2)
                        marginEnd = dp(2)
                    }
                    container.addView(tv, lp)
                    tv
                }
                holder = RowViewHolder(container, tiles)
                container.tag = holder
                view = container
            } else {
                holder = convertView.tag as RowViewHolder
                view = convertView
            }

            val radius = dp(12).toFloat()
            for (i in 0 until cols) {
                val tile = holder.tiles[i]
                if (i < symbols.size) {
                    val sym = symbols[i]
                    tile.visibility = View.VISIBLE
                    tile.tag = sym
                    tile.text = sym
                    tile.setTextColor(c.textPrimary)
                    if (isKaomoji) {
                        tile.background = c.pillRippleDrawable(c.keySurface, radius)
                    }
                } else {
                    tile.visibility = View.INVISIBLE
                    tile.tag = null
                    tile.text = ""
                }
            }
            return view
        }
    }

    companion object {
        private const val EMOJI_COLS = 7
        private const val KAOMOJI_COLS = 2
        private const val TYPE_EMPTY = 0
        private const val TYPE_EMOJI = 1
        private const val TYPE_KAOMOJI = 2
    }
}
