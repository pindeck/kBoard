package rkr.simplekeyboard.inputmethod.latin.gboard

import android.content.Context
import android.graphics.Typeface
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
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
    private val clearUnpinnedBtn: TextView
    private val closeBtn: ImageButton
    private val listContainer: LinearLayout
    private val abcButton: TextView

    init {
        orientation = VERTICAL
        setPadding(dp(10), dp(6), dp(10), dp(8))

        // Top header row
        val headerRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), dp(6))
        }
        headerTitle = TextView(context).apply {
            text = context.getString(R.string.toolbar_clipboard)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        }
        clearUnpinnedBtn = TextView(context).apply {
            text = context.getString(R.string.clipboard_clear_unpinned)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(6), dp(12), dp(6))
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
        headerRow.addView(clearUnpinnedBtn, LayoutParams(LayoutParams.WRAP_CONTENT, dp(34)).apply {
            marginEnd = dp(6)
        })
        headerRow.addView(closeBtn, LayoutParams(dp(38), dp(38)))
        addView(headerRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        // Scrollable clip cards
        listContainer = LinearLayout(context).apply {
            orientation = VERTICAL
        }
        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = true
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            addView(listContainer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))

        // Bottom ABC pill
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
        clearUnpinnedBtn.typeface = colors.typeface
        clearUnpinnedBtn.setTextColor(colors.textPrimary)
        clearUnpinnedBtn.background = colors.pillRippleDrawable(colors.surfaceContainer, dp(16).toFloat())
        closeBtn.setColorFilter(colors.textPrimary)
        closeBtn.background = colors.pillRippleDrawable(colors.surfaceContainer, dp(18).toFloat())
        abcButton.typeface = Typeface.create(colors.typeface, Typeface.BOLD)
        abcButton.setTextColor(colors.textPrimary)
        abcButton.background = colors.pillRippleDrawable(colors.functionalContainer, dp(18).toFloat())
        refreshItems()
    }

    fun refreshItems() {
        listContainer.removeAllViews()
        val c = themeColors
        val allItems = clipboardManager.getItems()
        clearUnpinnedBtn.visibility = if (allItems.any { !it.pinned }) View.VISIBLE else View.GONE

        if (allItems.isEmpty()) {
            val emptyCard = TextView(context).apply {
                text = context.getString(R.string.clipboard_empty)
                gravity = Gravity.CENTER
                typeface = c.typeface
                setTextColor(c.textSecondary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                setPadding(dp(20), dp(28), dp(20), dp(28))
                background = c.pillRippleDrawable(c.surfaceContainer, dp(18).toFloat())
            }
            listContainer.addView(
                emptyCard,
                LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(8)
                }
            )
            return
        }

        val pinned = allItems.filter { it.pinned }
        val recent = allItems.filter { !it.pinned }

        if (pinned.isNotEmpty()) {
            addSectionLabel(context.getString(R.string.clipboard_pinned))
            pinned.forEach { addClipCard(it) }
        }
        if (recent.isNotEmpty()) {
            addSectionLabel(context.getString(R.string.clipboard_recent))
            recent.forEach { addClipCard(it) }
        }
    }

    private fun addSectionLabel(title: String) {
        val c = themeColors
        val tv = TextView(context).apply {
            text = title
            typeface = Typeface.create(c.typeface, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTextColor(c.accent)
            setPadding(dp(4), dp(6), dp(4), dp(4))
        }
        listContainer.addView(tv, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    private fun addClipCard(item: ClipboardItem) {
        val c = themeColors
        val card = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(6), dp(8))
            background = c.pillRippleDrawable(
                c.keySurface,
                dp(16).toFloat(),
                if (item.pinned) c.accent else c.divider,
                if (item.pinned) dp(1) else 0
            )
            setOnClickListener { listener?.onClipPaste(item) }
        }

        val textView = TextView(context).apply {
            text = item.text
            typeface = c.typeface
            setTextColor(c.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            maxLines = 3
            ellipsize = TextUtils.TruncateAt.END
        }

        val pinBtn = ImageButton(context).apply {
            setImageResource(R.drawable.ic_gboard_pin)
            contentDescription = context.getString(R.string.clipboard_pinned)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setColorFilter(if (item.pinned) c.accent else c.textSecondary)
            background = c.pillRippleDrawable(
                if (item.pinned) c.functionalContainer else android.graphics.Color.TRANSPARENT,
                dp(18).toFloat()
            )
            setOnClickListener {
                clipboardManager.togglePin(item.id)
                refreshItems()
            }
        }

        val deleteBtn = ImageButton(context).apply {
            setImageResource(R.drawable.ic_gboard_close)
            contentDescription = context.getString(R.string.remove)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setColorFilter(c.textSecondary)
            background = c.pillRippleDrawable(android.graphics.Color.TRANSPARENT, dp(18).toFloat())
            setOnClickListener {
                clipboardManager.deleteItem(item.id)
                refreshItems()
            }
        }

        card.addView(textView, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = dp(6)
        })
        card.addView(pinBtn, LayoutParams(dp(40), dp(40)))
        card.addView(deleteBtn, LayoutParams(dp(40), dp(40)))

        listContainer.addView(
            card,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(6)
            }
        )
    }

    private fun dp(value: Int): Int = (value * density).toInt()
}
