package rkr.simplekeyboard.inputmethod.latin.gboard

import android.content.ComponentCallbacks2
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import rkr.simplekeyboard.inputmethod.R
import rkr.simplekeyboard.inputmethod.compat.PreferenceManagerCompat
import rkr.simplekeyboard.inputmethod.latin.LatinIME
import rkr.simplekeyboard.inputmethod.latin.common.Constants
import rkr.simplekeyboard.inputmethod.latin.settings.Settings
import rkr.simplekeyboard.inputmethod.latin.settings.SettingsValues
import rkr.simplekeyboard.inputmethod.latin.utils.ResourceUtils

class GboardImeController(
    private val latinIme: LatinIME,
    private val imeContainer: View
) : ClipboardHistoryManager.Listener {

    private val context: Context = imeContainer.context
    private val prefs = PreferenceManagerCompat.getDeviceSharedPreferences(context)
    private val clipboardManager = ClipboardHistoryManager.getInstance(context)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val toolbarSlot: FrameLayout = imeContainer.findViewById(R.id.toolbar_slot)
    private val keyboardRow: LinearLayout = imeContainer.findViewById(R.id.keyboard_row)
    private val leftGutterSlot: FrameLayout = imeContainer.findViewById(R.id.left_gutter_slot)
    private val rightGutterSlot: FrameLayout = imeContainer.findViewById(R.id.right_gutter_slot)
    private val panelSlot: FrameLayout = imeContainer.findViewById(R.id.panel_slot)

    private val toolbarView = KeyboardToolbarView(context)
    private val leftGutter = OneHandedGutterView(context)
    private val rightGutter = OneHandedGutterView(context)

    // Lazy-initialized heavy panels so 2GB RAM devices never allocate Emoji/Clipboard/Edit views unless opened
    private var emojiPanelRef: EmojiKeyboardPanel? = null
    private var clipboardPanelRef: ClipboardPanel? = null
    private var textEditPanelRef: TextEditingPanel? = null

    private var activeMode: ImePanelMode = ImePanelMode.KEYBOARD
    private var currentSettings: SettingsValues? = null

    init {
        toolbarSlot.addView(
            toolbarView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        leftGutterSlot.addView(
            leftGutter,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        rightGutterSlot.addView(
            rightGutter,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        setupListeners()
        imeContainer.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                clipboardManager.addListener(this@GboardImeController)
                refreshToolbarAndActivePanel()
            }

            override fun onViewDetachedFromWindow(v: View) {
                clipboardManager.removeListener(this@GboardImeController)
            }
        })
        if (imeContainer.isAttachedToWindow) {
            clipboardManager.addListener(this)
        }
        applyTheme()
    }

    private fun getOrCreateEmojiPanel(): EmojiKeyboardPanel {
        emojiPanelRef?.let { return it }
        return EmojiKeyboardPanel(context).apply {
            applyTheme(ImeThemeColors.resolve(context))
            listener = object : EmojiKeyboardPanel.Listener {
                override fun onEmojiSelected(emoji: String) {
                    latinIme.performHapticClick()
                    latinIme.commitGboardText(emoji)
                    refreshContent()
                }

                override fun onBackspace() {
                    latinIme.performHapticClick()
                    latinIme.onCodeInput(Constants.CODE_DELETE, 0, 0, false)
                }

                override fun onClosePanel() {
                    latinIme.performHapticClick()
                    setPanelMode(ImePanelMode.KEYBOARD)
                }
            }
            emojiPanelRef = this
        }
    }

    private fun getOrCreateClipboardPanel(): ClipboardPanel {
        clipboardPanelRef?.let { return it }
        return ClipboardPanel(context).apply {
            applyTheme(ImeThemeColors.resolve(context))
            listener = object : ClipboardPanel.Listener {
                override fun onClipPaste(item: ClipboardItem) {
                    latinIme.performHapticClick()
                    latinIme.commitGboardText(item.text)
                    clipboardManager.markTextPasted(item.text)
                    refreshToolbarAndActivePanel()
                }

                override fun onClosePanel() {
                    latinIme.performHapticClick()
                    setPanelMode(ImePanelMode.KEYBOARD)
                }
            }
            clipboardPanelRef = this
        }
    }

    private fun getOrCreateTextEditPanel(): TextEditingPanel {
        textEditPanelRef?.let { return it }
        return TextEditingPanel(context).apply {
            applyTheme(ImeThemeColors.resolve(context))
            listener = object : TextEditingPanel.Listener {
                override fun onMoveCursor(keyEventCode: Int, selecting: Boolean) {
                    latinIme.performHapticTick()
                    latinIme.moveCursor(keyEventCode, selecting)
                }

                override fun onMoveLineEdge(toStart: Boolean, selecting: Boolean) {
                    latinIme.performHapticTick()
                    latinIme.moveToLineEdge(toStart, selecting)
                }

                override fun onSelectAll() {
                    latinIme.performHapticClick()
                    latinIme.selectAllText()
                }

                override fun onCut() {
                    latinIme.performHapticClick()
                    latinIme.cutSelectedText()
                }

                override fun onCopy() {
                    latinIme.performHapticClick()
                    latinIme.copySelectedText()
                }

                override fun onPaste() {
                    latinIme.performHapticClick()
                    latinIme.pasteFromClipboard()
                    clipboardManager.markTextPasted(null)
                    refreshToolbarAndActivePanel()
                }

                override fun onBackspace() {
                    latinIme.performHapticClick()
                    latinIme.onCodeInput(Constants.CODE_DELETE, 0, 0, false)
                }

                override fun onForwardDelete() {
                    latinIme.performHapticClick()
                    latinIme.forwardDeleteText()
                }

                override fun onClosePanel() {
                    latinIme.performHapticClick()
                    setPanelMode(ImePanelMode.KEYBOARD)
                }
            }
            textEditPanelRef = this
        }
    }

    private fun setupListeners() {
        toolbarView.listener = object : KeyboardToolbarView.Listener {
            override fun onPanelToggle(mode: ImePanelMode) {
                latinIme.performHapticClick()
                if (activeMode == mode) {
                    setPanelMode(ImePanelMode.KEYBOARD)
                } else {
                    setPanelMode(mode)
                }
            }

            override fun onToggleOneHanded() {
                latinIme.performHapticClick()
                val current = Settings.readOneHandedMode(prefs)
                val next = if (current == Settings.ONE_HANDED_OFF) {
                    Settings.ONE_HANDED_RIGHT
                } else {
                    Settings.ONE_HANDED_OFF
                }
                Settings.writeOneHandedMode(prefs, next)
                latinIme.reloadKeyboardForSettingsChange()
            }

            override fun onToggleNumberRow() {
                latinIme.performHapticClick()
                val current = Settings.readShowNumberRow(prefs)
                prefs.edit().putBoolean(Settings.PREF_SHOW_NUMBER_ROW, !current).apply()
                latinIme.reloadKeyboardForSettingsChange()
            }

            override fun onSwitchLanguage() {
                latinIme.performHapticClick()
                val switched = rkr.simplekeyboard.inputmethod.latin.RichInputMethodManager
                    .getInstance()
                    .hasMultipleEnabledSubtypes()
                if (switched) {
                    latinIme.switchToNextSubtype()
                } else {
                    latinIme.launchSettings()
                }
            }

            override fun onOpenSettings() {
                latinIme.performHapticClick()
                latinIme.launchSettings()
            }

            override fun onQuickPaste(item: ClipboardItem) {
                latinIme.performHapticClick()
                latinIme.commitGboardText(item.text)
                clipboardManager.markTextPasted(item.text)
                refreshToolbarAndActivePanel()
            }

            override fun onDismissQuickPaste() {
                latinIme.performHapticClick()
                clipboardManager.dismissQuickPaste()
                refreshToolbarAndActivePanel()
            }

            override fun onSuggestionSelected(index: Int, suggestion: String) {
                latinIme.performHapticClick()
                latinIme.onSuggestionSelected(index, suggestion)
            }

            override fun onTogglePinTool(toolId: String) {
                latinIme.performHapticClick()
                val updated = Settings.readPinnedToolbarTools(prefs).toMutableSet()
                if (updated.contains(toolId)) {
                    updated.remove(toolId)
                } else if (updated.size < Settings.MAX_PINNED_TOOLBAR_TOOLS) {
                    updated.add(toolId)
                }
                Settings.writePinnedToolbarTools(prefs, updated)
                refreshToolbarAndActivePanel()
            }
        }

        val gutterListener = object : OneHandedGutterView.Listener {
            override fun onExpandFullWidth() {
                latinIme.performHapticClick()
                Settings.writeOneHandedMode(prefs, Settings.ONE_HANDED_OFF)
                latinIme.reloadKeyboardForSettingsChange()
            }

            override fun onFlipSide() {
                latinIme.performHapticClick()
                val current = Settings.readOneHandedMode(prefs)
                val next = if (current == Settings.ONE_HANDED_LEFT) {
                    Settings.ONE_HANDED_RIGHT
                } else {
                    Settings.ONE_HANDED_LEFT
                }
                Settings.writeOneHandedMode(prefs, next)
                latinIme.reloadKeyboardForSettingsChange()
            }

            override fun onOpenSettings() {
                latinIme.performHapticClick()
                latinIme.launchSettings()
            }
        }
        leftGutter.listener = gutterListener
        rightGutter.listener = gutterListener
    }

    fun applyTheme() {
        val colors = ImeThemeColors.resolve(context)
        imeContainer.setBackgroundColor(colors.background)
        toolbarView.applyTheme(colors)
        emojiPanelRef?.applyTheme(colors)
        clipboardPanelRef?.applyTheme(colors)
        textEditPanelRef?.applyTheme(colors)
        leftGutter.applyTheme(colors)
        rightGutter.applyTheme(colors)
    }

    fun syncState(settingsValues: SettingsValues) {
        currentSettings = settingsValues
        applyTheme()

        toolbarSlot.visibility = if (settingsValues.mShowToolbar) View.VISIBLE else View.GONE
        if (!settingsValues.mShowToolbar && activeMode != ImePanelMode.KEYBOARD) {
            setPanelMode(ImePanelMode.KEYBOARD)
        }

        when (settingsValues.mOneHandedMode) {
            Settings.ONE_HANDED_LEFT -> {
                leftGutterSlot.visibility = View.GONE
                rightGutterSlot.visibility = View.VISIBLE
            }
            Settings.ONE_HANDED_RIGHT -> {
                leftGutterSlot.visibility = View.VISIBLE
                rightGutterSlot.visibility = View.GONE
            }
            else -> {
                leftGutterSlot.visibility = View.GONE
                rightGutterSlot.visibility = View.GONE
            }
        }

        refreshToolbarAndActivePanel()
    }

    fun updateSuggestions(suggestions: List<String>, isGlide: Boolean) {
        toolbarView.setSuggestions(suggestions, isGlide)
    }

    fun resetToKeyboard() {
        if (activeMode != ImePanelMode.KEYBOARD) {
            setPanelMode(ImePanelMode.KEYBOARD)
        }
    }

    fun setPanelMode(mode: ImePanelMode) {
        activeMode = mode
        if (mode == ImePanelMode.KEYBOARD) {
            panelSlot.visibility = View.GONE
            panelSlot.removeAllViews()
            emojiPanelRef?.releaseViews()
            keyboardRow.visibility = View.VISIBLE
        } else {
            val panelHeight = resolvePanelHeight()
            val panelView: View = when (mode) {
                ImePanelMode.EMOJI -> {
                    getOrCreateEmojiPanel().apply {
                        setPanelHeight(panelHeight)
                        refreshContent()
                    }
                }
                ImePanelMode.CLIPBOARD -> {
                    clipboardManager.refreshFromSystemClipboard()
                    getOrCreateClipboardPanel().apply {
                        setPanelHeight(panelHeight)
                        refreshItems()
                    }
                }
                ImePanelMode.TEXT_EDIT -> {
                    getOrCreateTextEditPanel().apply {
                        setPanelHeight(panelHeight)
                    }
                }
                ImePanelMode.KEYBOARD -> keyboardRow
            }
            panelSlot.removeAllViews()
            (panelView.parent as? ViewGroup)?.removeView(panelView)
            panelSlot.addView(
                panelView,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    panelHeight
                )
            )
            keyboardRow.visibility = View.GONE
            panelSlot.visibility = View.VISIBLE
        }
        refreshToolbarAndActivePanel()
    }

    fun trimMemory(level: Int) {
        toolbarView.setSuggestions(emptyList(), false)
        if (activeMode != ImePanelMode.KEYBOARD) {
            setPanelMode(ImePanelMode.KEYBOARD)
        }
        emojiPanelRef?.releaseViews()
        clipboardPanelRef?.releaseViews()
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            emojiPanelRef = null
            clipboardPanelRef = null
            textEditPanelRef = null
        }
    }

    private fun resolvePanelHeight(): Int {
        val measured = keyboardRow.height
        if (measured > 0) return measured
        val settings = currentSettings ?: Settings.getInstance().current
        return if (settings != null) {
            ResourceUtils.getKeyboardHeight(context.resources, settings)
        } else {
            (250 * context.resources.displayMetrics.density).toInt()
        }
    }

    private fun refreshToolbarAndActivePanel() {
        val settings = currentSettings ?: Settings.getInstance().current
        val oneHanded = (settings?.mOneHandedMode ?: Settings.readOneHandedMode(prefs)) != Settings.ONE_HANDED_OFF
        val numberRow = settings?.mShowNumberRow ?: Settings.readShowNumberRow(prefs)
        val pinnedTools = Settings.readPinnedToolbarTools(prefs)
        val quickPaste = clipboardManager.getQuickPasteItem()
        val langCode = WordDictionaryEngine.normalizeLang(
            latinIme.currentLayoutLocale?.language ?: "en"
        ).uppercase()
        toolbarView.updateState(activeMode, oneHanded, numberRow, quickPaste, pinnedTools, langCode)
        if (activeMode == ImePanelMode.CLIPBOARD) {
            clipboardPanelRef?.refreshItems()
        }
    }

    override fun onClipboardChanged() {
        mainHandler.post {
            refreshToolbarAndActivePanel()
        }
    }

    companion object {
        const val ONE_HANDED_GUTTER_DP = 56
    }
}
