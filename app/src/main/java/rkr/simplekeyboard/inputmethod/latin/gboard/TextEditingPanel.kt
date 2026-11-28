package rkr.simplekeyboard.inputmethod.latin.gboard

import android.content.Context
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import rkr.simplekeyboard.inputmethod.R

class TextEditingPanel(context: Context) : LinearLayout(context) {

    interface Listener {
        fun onMoveCursor(keyEventCode: Int, selecting: Boolean)
        fun onMoveLineEdge(toStart: Boolean, selecting: Boolean)
        fun onSelectAll()
        fun onCut()
        fun onCopy()
        fun onPaste()
        fun onBackspace()
        fun onForwardDelete()
        fun onClosePanel()
    }

    var listener: Listener? = null

    private var themeColors: ImeThemeColors = ImeThemeColors.resolve(context)
    private var selectingMode: Boolean = false
    private val density = resources.displayMetrics.density

    private val leftBtn: ImageButton
    private val rightBtn: ImageButton
    private val upBtn: ImageButton
    private val downBtn: ImageButton
    private val homeBtn: TextView
    private val endBtn: TextView

    private val selectToggleBtn: TextView
    private val selectAllBtn: LinearLayout
    private val copyBtn: LinearLayout
    private val cutBtn: LinearLayout
    private val pasteBtn: LinearLayout
    private val backspaceBtn: ImageButton
    private val forwardDelBtn: ImageButton
    private val abcBtn: TextView

    private val repeatHandler = Handler(Looper.getMainLooper())
    private var activeRepeatRunnable: Runnable? = null

    init {
        orientation = VERTICAL
        setPadding(dp(10), dp(8), dp(10), dp(10))

        val bodyRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        // Left D-Pad Cluster
        val dpadColumn = LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER
        }
        val dpadTop = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
        }
        upBtn = createRepeatableArrow(R.drawable.ic_gboard_chevron_up, "Cursor up") {
            listener?.onMoveCursor(KeyEvent.KEYCODE_DPAD_UP, selectingMode)
        }
        dpadTop.addView(upBtn, LayoutParams(dp(58), dp(48)))

        val dpadMid = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
        }
        leftBtn = createRepeatableArrow(R.drawable.ic_gboard_chevron_left, "Cursor left") {
            listener?.onMoveCursor(KeyEvent.KEYCODE_DPAD_LEFT, selectingMode)
        }
        rightBtn = createRepeatableArrow(R.drawable.ic_gboard_chevron_right, "Cursor right") {
            listener?.onMoveCursor(KeyEvent.KEYCODE_DPAD_RIGHT, selectingMode)
        }
        dpadMid.addView(leftBtn, LayoutParams(dp(58), dp(52)).apply { marginEnd = dp(10) })
        dpadMid.addView(rightBtn, LayoutParams(dp(58), dp(52)).apply { marginStart = dp(10) })

        val dpadBot = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
        }
        downBtn = createRepeatableArrow(R.drawable.ic_gboard_chevron_down, "Cursor down") {
            listener?.onMoveCursor(KeyEvent.KEYCODE_DPAD_DOWN, selectingMode)
        }
        dpadBot.addView(downBtn, LayoutParams(dp(58), dp(48)))

        val edgeRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
        }
        homeBtn = TextView(context).apply {
            text = "⇤"
            contentDescription = context.getString(R.string.text_edit_home)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setOnClickListener { listener?.onMoveLineEdge(true, selectingMode) }
        }
        endBtn = TextView(context).apply {
            text = "⇥"
            contentDescription = context.getString(R.string.text_edit_end)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setOnClickListener { listener?.onMoveLineEdge(false, selectingMode) }
        }
        edgeRow.addView(homeBtn, LayoutParams(dp(64), dp(42)).apply { marginEnd = dp(8) })
        edgeRow.addView(endBtn, LayoutParams(dp(64), dp(42)))

        dpadColumn.addView(dpadTop, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        dpadColumn.addView(dpadMid, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(4)
            bottomMargin = dp(4)
        })
        dpadColumn.addView(dpadBot, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        dpadColumn.addView(edgeRow, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(8)
        })

        // Right Actions Cluster
        val actionsColumn = LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), 0, 0, 0)
        }

        val row1 = LinearLayout(context).apply {
            orientation = HORIZONTAL
        }
        selectToggleBtn = TextView(context).apply {
            text = context.getString(R.string.text_edit_select)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setOnClickListener {
                selectingMode = !selectingMode
                applySelectVisual()
            }
        }
        selectAllBtn = createActionTile(
            R.drawable.ic_gboard_select_all,
            context.getString(R.string.text_edit_select_all)
        ) { listener?.onSelectAll() }

        row1.addView(selectToggleBtn, LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(6) })
        row1.addView(selectAllBtn, LayoutParams(0, dp(48), 1f))

        val row2 = LinearLayout(context).apply {
            orientation = HORIZONTAL
        }
        copyBtn = createActionTile(
            R.drawable.ic_gboard_copy,
            context.getString(R.string.text_edit_copy)
        ) { listener?.onCopy() }
        cutBtn = createActionTile(
            R.drawable.ic_gboard_cut,
            context.getString(R.string.text_edit_cut)
        ) { listener?.onCut() }
        pasteBtn = createActionTile(
            R.drawable.sym_keyboard_paste,
            context.getString(R.string.text_edit_paste)
        ) { listener?.onPaste() }

        row2.addView(copyBtn, LayoutParams(0, dp(52), 1f).apply { marginEnd = dp(6) })
        row2.addView(cutBtn, LayoutParams(0, dp(52), 1f).apply { marginEnd = dp(6) })
        row2.addView(pasteBtn, LayoutParams(0, dp(52), 1f))

        val row3 = LinearLayout(context).apply {
            orientation = HORIZONTAL
        }
        backspaceBtn = createRepeatableArrow(
            R.drawable.sym_keyboard_delete,
            context.getString(R.string.spoken_description_delete)
        ) { listener?.onBackspace() }
        forwardDelBtn = createRepeatableArrow(
            R.drawable.ic_gboard_backspace_forward,
            context.getString(R.string.spoken_description_forward_delete)
        ) { listener?.onForwardDelete() }
        abcBtn = TextView(context).apply {
            text = "ABC"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setOnClickListener { listener?.onClosePanel() }
        }
        row3.addView(abcBtn, LayoutParams(0, dp(46), 1f).apply { marginEnd = dp(6) })
        row3.addView(backspaceBtn, LayoutParams(0, dp(46), 1f).apply { marginEnd = dp(6) })
        row3.addView(forwardDelBtn, LayoutParams(0, dp(46), 1f))

        actionsColumn.addView(row1, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(8)
        })
        actionsColumn.addView(row2, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(8)
        })
        actionsColumn.addView(row3, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        bodyRow.addView(dpadColumn, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        bodyRow.addView(actionsColumn, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        addView(bodyRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        applyTheme(themeColors)
    }

    private fun createRepeatableArrow(
        iconRes: Int,
        desc: String,
        action: () -> Unit
    ): ImageButton {
        return ImageButton(context).apply {
            setImageResource(iconRes)
            contentDescription = desc
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(10), dp(10), dp(10), dp(10))
            setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.isPressed = true
                        stopRepeat()
                        action()
                        val runnable = object : Runnable {
                            override fun run() {
                                action()
                                repeatHandler.postDelayed(this, 60L)
                            }
                        }
                        activeRepeatRunnable = runnable
                        repeatHandler.postDelayed(runnable, 350L)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.isPressed = false
                        stopRepeat()
                        true
                    }
                    else -> false
                }
            }
        }
    }

    private fun createActionTile(
        iconRes: Int,
        label: String,
        onClick: () -> Unit
    ): LinearLayout {
        return LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER
            contentDescription = label
            setPadding(dp(4), dp(4), dp(4), dp(4))
            val icon = ImageView(context).apply {
                setImageResource(iconRes)
                layoutParams = LayoutParams(dp(18), dp(18))
            }
            val tv = TextView(context).apply {
                text = label
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                maxLines = 1
                gravity = Gravity.CENTER
            }
            addView(icon)
            addView(tv, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(2)
            })
            setOnClickListener { onClick() }
        }
    }

    private fun stopRepeat() {
        activeRepeatRunnable?.let { repeatHandler.removeCallbacks(it) }
        activeRepeatRunnable = null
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
        val radius = dp(16).toFloat()

        listOf(leftBtn, rightBtn, upBtn, downBtn).forEach { btn ->
            btn.background = colors.pillRippleDrawable(colors.keySurface, radius)
            btn.setColorFilter(colors.textPrimary)
        }
        listOf(homeBtn, endBtn).forEach { btn ->
            btn.typeface = Typeface.create(colors.typeface, Typeface.BOLD)
            btn.setTextColor(colors.textPrimary)
            btn.background = colors.pillRippleDrawable(colors.functionalContainer, radius)
        }
        listOf(selectAllBtn, copyBtn, cutBtn, pasteBtn).forEach { tile ->
            tile.background = colors.pillRippleDrawable(colors.keySurface, radius)
            val icon = tile.getChildAt(0) as? ImageView
            val tv = tile.getChildAt(1) as? TextView
            icon?.setColorFilter(colors.textPrimary)
            tv?.typeface = colors.typeface
            tv?.setTextColor(colors.textPrimary)
        }
        backspaceBtn.background = colors.pillRippleDrawable(colors.functionalContainer, radius)
        backspaceBtn.setColorFilter(colors.textPrimary)
        forwardDelBtn.background = colors.pillRippleDrawable(colors.functionalContainer, radius)
        forwardDelBtn.setColorFilter(colors.textPrimary)
        abcBtn.typeface = Typeface.create(colors.typeface, Typeface.BOLD)
        abcBtn.setTextColor(colors.textPrimary)
        abcBtn.background = colors.pillRippleDrawable(colors.functionalContainer, radius)

        applySelectVisual()
    }

    private fun applySelectVisual() {
        val c = themeColors
        val radius = dp(16).toFloat()
        selectToggleBtn.typeface = Typeface.create(c.typeface, Typeface.BOLD)
        if (selectingMode) {
            selectToggleBtn.background = c.pillRippleDrawable(c.accent, radius)
            selectToggleBtn.setTextColor(c.onAccent)
        } else {
            selectToggleBtn.background = c.pillRippleDrawable(c.functionalContainer, radius)
            selectToggleBtn.setTextColor(c.textPrimary)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stopRepeat()
    }

    private fun dp(value: Int): Int = (value * density).toInt()
}
