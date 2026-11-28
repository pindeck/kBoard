package rkr.simplekeyboard.inputmethod.latin.gboard

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import rkr.simplekeyboard.inputmethod.R

class ClipboardPanel(context: Context) : LinearLayout(context) {

    interface Listener {
        fun onClipPaste(item: ClipboardItem)
        fun onClosePanel()
    }

    var listener: Listener? = null

    private var themeColors: ImeThemeColors = ImeThemeColors.resolve(context)
    private val clipboardManager = ClipboardHistoryManager.getInstance(context)
    private val density = resources.displayMetrics.density

    private val headerTitle: TextView
    private val clearPinnedBtn: TextView
    private val clearUnpinnedBtn: TextView
    private val closeBtn: ImageButton
    private val listView: ListView
    private val abcButton: TextView
    private val adapter = ClipboardAdapter()

    init {
        orientation = VERTICAL
        setPadding(dp(10), dp(6), dp(10), dp(8))

        val headerRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), dp(6))
        }
        headerTitle = TextView(context).apply {
            text = context.getString(R.string.toolbar_clipboard)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        }
        clearPinnedBtn = TextView(context).apply {
            text = context.getString(R.string.clipboard_clear_pinned)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setOnClickListener {
                clipboardManager.clearPinned()
                refreshItems()
            }
        }
        clearUnpinnedBtn = TextView(context).apply {
            text = context.getString(R.string.clipboard_clear_unpinned)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setOnClickListener {
                clipboardManager.clearUnpinned()
                refreshItems()
            }
        }
        closeBtn = ImageButton(context).apply {
            setImageResource(R.drawable.ic_gboard_close)
            contentDescription = context.getString(R.string.ic_close_desc)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setOnClickListener { listener?.onClosePanel() }
        }
        headerRow.addView(headerTitle, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        headerRow.addView(clearPinnedBtn, LayoutParams(LayoutParams.WRAP_CONTENT, dp(34)).apply {
            marginEnd = dp(6)
        })
        headerRow.addView(clearUnpinnedBtn, LayoutParams(LayoutParams.WRAP_CONTENT, dp(34)).apply {
            marginEnd = dp(6)
        })
        headerRow.addView(closeBtn, LayoutParams(dp(38), dp(38)))
        addView(headerRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        listView = ListView(context).apply {
            divider = null
            dividerHeight = 0
            isVerticalScrollBarEnabled = true
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            adapter = this@ClipboardPanel.adapter
        }
        addView(listView, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))

        abcButton = TextView(context).apply {
            text = "ABC"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setOnClickListener { listener?.onClosePanel() }
        }
        addView(abcButton, LayoutParams(dp(72), dp(40)).apply {
            topMargin = dp(6)
        })

        applyTheme(themeColors)
        refreshItems()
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
        headerTitle.typeface = Typeface.create(colors.typeface, Typeface.BOLD)
        headerTitle.setTextColor(colors.textPrimary)
        clearPinnedBtn.typeface = colors.typeface
        clearPinnedBtn.setTextColor(colors.textPrimary)
        clearPinnedBtn.background = colors.pillRippleDrawable(colors.surfaceContainer, dp(16).toFloat())
        clearUnpinnedBtn.typeface = colors.typeface
        clearUnpinnedBtn.setTextColor(colors.textPrimary)
        clearUnpinnedBtn.background = colors.pillRippleDrawable(colors.surfaceContainer, dp(16).toFloat())
        closeBtn.setColorFilter(colors.textPrimary)
        closeBtn.background = colors.pillRippleDrawable(colors.surfaceContainer, dp(18).toFloat())
        abcButton.typeface = Typeface.create(colors.typeface, Typeface.BOLD)
        abcButton.setTextColor(colors.textPrimary)
        abcButton.background = colors.pillRippleDrawable(colors.functionalContainer, dp(18).toFloat())
        adapter.notifyDataSetChanged()
    }

    fun refreshItems() {
        val allItems = clipboardManager.getItems()
        val hasPinned = allItems.any { it.pinned }
        val hasUnpinned = allItems.any { !it.pinned }
        clearPinnedBtn.visibility = if (hasPinned) View.VISIBLE else View.GONE
        clearUnpinnedBtn.visibility = if (hasUnpinned) View.VISIBLE else View.GONE

        val rows = ArrayList<ClipboardRow>(allItems.size + 3)
        if (allItems.isEmpty()) {
            rows.add(ClipboardRow.Empty)
        } else {
            val pinned = allItems.filter { it.pinned }
            val recent = allItems.filter { !it.pinned }
            if (pinned.isNotEmpty()) {
                rows.add(ClipboardRow.Header(context.getString(R.string.clipboard_pinned)))
                pinned.forEach { rows.add(ClipboardRow.Item(it)) }
            }
            if (recent.isNotEmpty()) {
                rows.add(ClipboardRow.Header(context.getString(R.string.clipboard_recent)))
                recent.forEach { rows.add(ClipboardRow.Item(it)) }
            }
        }
        adapter.submitRows(rows)
    }

    fun releaseViews() {
        adapter.submitRows(emptyList())
    }

    private fun dp(value: Int): Int = (value * density).toInt()

    private sealed class ClipboardRow {
        object Empty : ClipboardRow()
        data class Header(val title: String) : ClipboardRow()
        data class Item(val item: ClipboardItem) : ClipboardRow()
    }

    private class ClipViewHolder(
        val container: LinearLayout,
        val card: LinearLayout,
        val textView: TextView,
        val pinBtn: ImageButton,
        val deleteBtn: ImageButton
    )

    private inner class ClipboardAdapter : BaseAdapter() {
        private var rows: List<ClipboardRow> = emptyList()

        fun submitRows(newRows: List<ClipboardRow>) {
            rows = newRows
            notifyDataSetChanged()
        }

        override fun getCount(): Int = rows.size

        override fun getItem(position: Int): ClipboardRow = rows[position]

        override fun getItemId(position: Int): Long = position.toLong()

        override fun getViewTypeCount(): Int = 3

        override fun getItemViewType(position: Int): Int = when (rows[position]) {
            is ClipboardRow.Empty -> TYPE_EMPTY
            is ClipboardRow.Header -> TYPE_HEADER
            is ClipboardRow.Item -> TYPE_ITEM
        }

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val c = themeColors
            return when (val row = rows[position]) {
                is ClipboardRow.Empty -> {
                    val tv = (convertView as? TextView) ?: TextView(context).apply {
                        gravity = Gravity.CENTER
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                        setPadding(dp(20), dp(28), dp(20), dp(28))
                        layoutParams = AbsListView.LayoutParams(
                            LayoutParams.MATCH_PARENT,
                            LayoutParams.WRAP_CONTENT
                        )
                    }
                    tv.text = context.getString(R.string.clipboard_empty)
                    tv.typeface = c.typeface
                    tv.setTextColor(c.textSecondary)
                    tv.background = c.pillRippleDrawable(c.surfaceContainer, dp(18).toFloat())
                    tv
                }
                is ClipboardRow.Header -> {
                    val tv = (convertView as? TextView) ?: TextView(context).apply {
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                        setPadding(dp(4), dp(6), dp(4), dp(4))
                        layoutParams = AbsListView.LayoutParams(
                            LayoutParams.MATCH_PARENT,
                            LayoutParams.WRAP_CONTENT
                        )
                    }
                    tv.text = row.title
                    tv.typeface = Typeface.create(c.typeface, Typeface.BOLD)
                    tv.setTextColor(c.accent)
                    tv
                }
                is ClipboardRow.Item -> {
                    val holder: ClipViewHolder
                    val view: View
                    if (convertView == null || convertView.tag !is ClipViewHolder) {
                        val container = LinearLayout(context).apply {
                            orientation = VERTICAL
                            setPadding(0, 0, 0, dp(6))
                            layoutParams = AbsListView.LayoutParams(
                                LayoutParams.MATCH_PARENT,
                                LayoutParams.WRAP_CONTENT
                            )
                        }
                        val card = LinearLayout(context).apply {
                            orientation = HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            setPadding(dp(12), dp(8), dp(6), dp(8))
                        }
                        val textView = TextView(context).apply {
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                            maxLines = 3
                            ellipsize = TextUtils.TruncateAt.END
                        }
                        val pinBtn = ImageButton(context).apply {
                            setImageResource(R.drawable.ic_gboard_pin)
                            contentDescription = context.getString(R.string.clipboard_pinned)
                            scaleType = ImageView.ScaleType.CENTER_INSIDE
                            setPadding(dp(8), dp(8), dp(8), dp(8))
                        }
                        val deleteBtn = ImageButton(context).apply {
                            setImageResource(R.drawable.ic_gboard_close)
                            contentDescription = context.getString(R.string.remove)
                            scaleType = ImageView.ScaleType.CENTER_INSIDE
                            setPadding(dp(8), dp(8), dp(8), dp(8))
                        }
                        card.addView(textView, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                            marginEnd = dp(6)
                        })
                        card.addView(pinBtn, LayoutParams(dp(40), dp(40)))
                        card.addView(deleteBtn, LayoutParams(dp(40), dp(40)))
                        container.addView(card, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
                        holder = ClipViewHolder(container, card, textView, pinBtn, deleteBtn)
                        container.tag = holder
                        view = container
                    } else {
                        holder = convertView.tag as ClipViewHolder
                        view = convertView
                    }

                    val item = row.item
                    holder.textView.text = item.text
                    holder.textView.typeface = c.typeface
                    holder.textView.setTextColor(c.textPrimary)
                    holder.card.background = c.pillRippleDrawable(
                        c.keySurface,
                        dp(16).toFloat(),
                        if (item.pinned) c.accent else c.divider,
                        if (item.pinned) dp(1) else 0
                    )
                    holder.card.setOnClickListener { listener?.onClipPaste(item) }
                    holder.pinBtn.setColorFilter(if (item.pinned) c.accent else c.textSecondary)
                    holder.pinBtn.background = c.pillRippleDrawable(
                        if (item.pinned) c.functionalContainer else Color.TRANSPARENT,
                        dp(18).toFloat()
                    )
                    holder.pinBtn.setOnClickListener {
                        clipboardManager.togglePin(item.id)
                        refreshItems()
                    }
                    holder.deleteBtn.setColorFilter(c.textSecondary)
                    holder.deleteBtn.background = c.pillRippleDrawable(Color.TRANSPARENT, dp(18).toFloat())
                    holder.deleteBtn.setOnClickListener {
                        clipboardManager.deleteItem(item.id)
                        refreshItems()
                    }
                    view
                }
            }
        }
    }

    companion object {
        private const val TYPE_EMPTY = 0
        private const val TYPE_HEADER = 1
        private const val TYPE_ITEM = 2
    }
}
