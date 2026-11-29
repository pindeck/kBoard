package rkr.simplekeyboard.inputmethod.latin.settings.compose

import android.app.Application
import android.content.Context
import android.content.RestrictionsManager
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rkr.simplekeyboard.inputmethod.compat.PreferenceManagerCompat
import rkr.simplekeyboard.inputmethod.keyboard.KeyboardTheme
import rkr.simplekeyboard.inputmethod.latin.RichInputMethodManager
import rkr.simplekeyboard.inputmethod.latin.Subtype
import rkr.simplekeyboard.inputmethod.latin.common.LocaleUtils
import rkr.simplekeyboard.inputmethod.latin.gboard.ClipboardHistoryManager
import rkr.simplekeyboard.inputmethod.latin.gboard.EmojiDictionaryManager
import rkr.simplekeyboard.inputmethod.latin.gboard.WordDictionaryEngine
import rkr.simplekeyboard.inputmethod.latin.settings.Settings
import rkr.simplekeyboard.inputmethod.latin.utils.LocaleResourceUtils
import rkr.simplekeyboard.inputmethod.latin.utils.SubtypeLocaleUtils
import java.util.Locale
import java.util.TreeSet

data class EnabledLanguageItem(
    val locale: String,
    val displayName: String,
    val enabledLayouts: List<Subtype>,
    val allSubtypes: List<Subtype>,
    val importedWordCount: Int = 0
)

data class AvailableLanguageItem(
    val locale: String,
    val displayName: String
)

data class SettingsUiState(
    val isImeEnabled: Boolean = false,
    val isImeSelected: Boolean = false,
    val themeId: Int = KeyboardTheme.DEFAULT_THEME_ID,
    val customColorSupport: Boolean = true,
    val hasCustomColor: Boolean = false,
    val customColor: Int = 0,
    val keyShape: String = Settings.SHAPE_ROUNDED,
    val keyElevation: Boolean = true,
    val keyboardHeightPercent: Int = 100,
    val bottomOffsetDp: Int = 0,
    val oneHandedMode: Int = Settings.ONE_HANDED_OFF,
    val showToolbar: Boolean = true,
    val pinnedToolbarTools: Set<String> = setOf(
        Settings.TOOL_EMOJI,
        Settings.TOOL_CLIPBOARD,
        Settings.TOOL_TEXT_EDIT,
        Settings.TOOL_SETTINGS
    ),
    val clipboardHistoryEnabled: Boolean = true,
    val clipboardItemCount: Int = 0,
    val doubleSpacePeriod: Boolean = true,
    val showNumberRow: Boolean = true,
    val showSpecialChars: Boolean = true,
    val spaceSwipe: Boolean = true,
    val deleteSwipe: Boolean = true,
    val glideTyping: Boolean = true,
    val wordSuggestions: Boolean = true,
    val emojiSuggestions: Boolean = true,
    val autoSpaceSuggestion: Boolean = true,
    val multilingualTyping: Boolean = true,
    val activeDictLocale: String = "en_US",
    val activeDictDisplayName: String = "English (US)",
    val importedDictWordCount: Int = 0,
    val learnedWordCount: Int = 0,
    val importedEmojiCount: Int = 0,
    val isImportingDictionary: Boolean = false,
    val dictionaryStatusMessage: String? = null,
    val autoCap: Boolean = true,
    val showLanguageSwitchKey: Boolean = true,
    val enableImeSwitch: Boolean = false,
    val useOnScreen: Boolean = false,
    val vibrateOn: Boolean = true,
    val vibrateDurationMs: Int = -1,
    val soundOn: Boolean = false,
    val soundVolumePercent: Int = 50,
    val popupOn: Boolean = true,
    val longPressTimeoutMs: Int = 300,
    val enabledLanguages: List<EnabledLanguageItem> = emptyList(),
    val availableLanguages: List<AvailableLanguageItem> = emptyList(),
    val restrictedKeys: Set<String> = emptySet()
)

class SettingsViewModel(application: Application) : AndroidViewModel(application),
    SharedPreferences.OnSharedPreferenceChangeListener,
    ClipboardHistoryManager.Listener {

    private val appContext: Context = application.applicationContext
    private val prefs: SharedPreferences =
        PreferenceManagerCompat.getDeviceSharedPreferences(appContext)
    private val clipboardManager = ClipboardHistoryManager.getInstance(appContext)
    private val wordDictionary = WordDictionaryEngine.getInstance(appContext)
    private val richImm: RichInputMethodManager
        get() = RichInputMethodManager.getInstance()

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private var selectedDictLocaleOverride: String? = null
    private var statusMessage: String? = null
    private var importingDict: Boolean = false

    init {
        RichInputMethodManager.init(appContext)
        prefs.registerOnSharedPreferenceChangeListener(this)
        clipboardManager.addListener(this)
        refreshState()
    }

    override fun onCleared() {
        prefs.unregisterOnSharedPreferenceChangeListener(this)
        clipboardManager.removeListener(this)
        super.onCleared()
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        refreshState()
    }

    override fun onClipboardChanged() {
        refreshState()
    }

    fun refreshState() {
        val res = appContext.resources
        val restrictionsMgr =
            appContext.getSystemService(Context.RESTRICTIONS_SERVICE) as? RestrictionsManager
        val restricted = if (restrictionsMgr != null) {
            Settings.loadRestrictions(restrictionsMgr, prefs)
        } else {
            emptySet()
        }

        val imm = appContext.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val pkg = appContext.packageName
        val isEnabled = try {
            imm?.enabledInputMethodList?.any { it.packageName == pkg } ?: false
        } catch (_: Exception) {
            false
        }
        val isSelected = try {
            val defaultIme = android.provider.Settings.Secure.getString(
                appContext.contentResolver,
                android.provider.Settings.Secure.DEFAULT_INPUT_METHOD
            ) ?: ""
            defaultIme.startsWith("$pkg/")
        } catch (_: Exception) {
            false
        }

        val theme = KeyboardTheme.getKeyboardTheme(prefs)
        val enabledSubtypes = richImm.getEnabledSubtypes(false)
        val comparator = LocaleUtils.LocaleComparator()
        val usedLocales = TreeSet<Locale>(comparator)
        for (subtype in enabledSubtypes) {
            usedLocales.add(subtype.localeObject)
        }

        val enabledLangItems = usedLocales.map { locale ->
            val localeStr = LocaleUtils.getLocaleString(locale)
            val display = LocaleResourceUtils.getLocaleDisplayNameInSystemLocale(localeStr)
            val allForLocale = SubtypeLocaleUtils.getSubtypes(localeStr, res)
            val activeForLocale = allForLocale.filter { enabledSubtypes.contains(it) }
            val langStats = wordDictionary.getStats(localeStr)
            EnabledLanguageItem(
                locale = localeStr,
                displayName = display,
                enabledLayouts = activeForLocale,
                allSubtypes = allForLocale,
                importedWordCount = langStats.importedWordCount
            )
        }

        val unusedLocales = TreeSet<Locale>(comparator)
        for (localeStr in SubtypeLocaleUtils.getSupportedLocales()) {
            val locale = LocaleUtils.constructLocaleFromString(localeStr)
            if (!usedLocales.contains(locale)) {
                unusedLocales.add(locale)
            }
        }
        val availableLangItems = unusedLocales.map { locale ->
            val localeStr = LocaleUtils.getLocaleString(locale)
            AvailableLanguageItem(
                locale = localeStr,
                displayName = LocaleResourceUtils.getLocaleDisplayNameInSystemLocale(localeStr)
            )
        }

        val targetDictItem = enabledLangItems.firstOrNull { it.locale == selectedDictLocaleOverride }
            ?: enabledLangItems.firstOrNull()
        val activeDictLocale = targetDictItem?.locale
            ?: richImm.currentSubtype.locale
            ?: "en_US"
        val activeDictDisplay = targetDictItem?.displayName
            ?: LocaleResourceUtils.getLocaleDisplayNameInSystemLocale(activeDictLocale)
        val dictStats = wordDictionary.getStats(activeDictLocale)
        val importedEmojis = EmojiDictionaryManager.getImportedCount(appContext)

        _uiState.value = SettingsUiState(
            isImeEnabled = isEnabled,
            isImeSelected = isSelected,
            themeId = theme.mThemeId,
            customColorSupport = theme.mCustomColorSupport,
            hasCustomColor = Settings.hasCustomKeyboardColor(prefs),
            customColor = Settings.readKeyboardColor(prefs, appContext),
            keyShape = Settings.readKeyShape(prefs),
            keyElevation = Settings.readKeyElevation(prefs),
            keyboardHeightPercent = Math.round(Settings.readKeyboardHeight(prefs, 1.0f) * 100f),
            bottomOffsetDp = Settings.readBottomOffsetPortrait(prefs),
            oneHandedMode = Settings.readOneHandedMode(prefs),
            showToolbar = Settings.readShowToolbar(prefs),
            pinnedToolbarTools = Settings.readPinnedToolbarTools(prefs),
            clipboardHistoryEnabled = Settings.readClipboardHistoryEnabled(prefs),
            clipboardItemCount = clipboardManager.getItems().size,
            doubleSpacePeriod = Settings.readDoubleSpacePeriod(prefs),
            showNumberRow = Settings.readShowNumberRow(prefs),
            showSpecialChars = Settings.readShowSpecialChars(prefs),
            spaceSwipe = Settings.readSpaceSwipeEnabled(prefs),
            deleteSwipe = Settings.readDeleteSwipeEnabled(prefs),
            glideTyping = Settings.readGlideTypingEnabled(prefs),
            wordSuggestions = Settings.readWordSuggestionsEnabled(prefs),
            emojiSuggestions = Settings.readEmojiSuggestionsEnabled(prefs),
            autoSpaceSuggestion = Settings.readAutoSpaceSuggestion(prefs),
            multilingualTyping = Settings.readMultilingualTypingEnabled(prefs),
            activeDictLocale = activeDictLocale,
            activeDictDisplayName = activeDictDisplay,
            importedDictWordCount = dictStats.importedWordCount,
            learnedWordCount = dictStats.learnedWordCount,
            importedEmojiCount = importedEmojis,
            isImportingDictionary = importingDict,
            dictionaryStatusMessage = statusMessage,
            autoCap = prefs.getBoolean(Settings.PREF_AUTO_CAP, true),
            showLanguageSwitchKey = Settings.readShowLanguageSwitchKey(prefs),
            enableImeSwitch = Settings.readEnableImeSwitch(prefs),
            useOnScreen = Settings.readUseOnScreenKeyboard(prefs),
            vibrateOn = prefs.getBoolean(
                Settings.PREF_VIBRATE_ON,
                res.getBoolean(rkr.simplekeyboard.inputmethod.R.bool.config_default_vibration_enabled)
            ),
            vibrateDurationMs = Settings.readKeypressVibrationDuration(prefs),
            soundOn = Settings.readKeypressSoundEnabled(prefs, res),
            soundVolumePercent = Math.round(Settings.readKeypressSoundVolume(prefs) * 100f),
            popupOn = Settings.readKeyPreviewPopupEnabled(prefs, res),
            longPressTimeoutMs = Settings.readKeyLongpressTimeout(prefs, res),
            enabledLanguages = enabledLangItems,
            availableLanguages = availableLangItems,
            restrictedKeys = restricted
        )
    }

    fun selectDictionaryTargetLocale(locale: String) {
        selectedDictLocaleOverride = locale
        refreshState()
    }

    fun dismissDictionaryStatus() {
        statusMessage = null
        refreshState()
    }

    fun importLanguageDictionary(locale: String, uri: Uri) {
        if (importingDict) return
        importingDict = true
        statusMessage = null
        refreshState()
        viewModelScope.launch {
            val count = try {
                withContext(Dispatchers.IO) {
                    wordDictionary.importDictionaryFromUri(locale, uri)
                }
            } catch (_: Throwable) {
                -1
            } finally {
                importingDict = false
            }
            val display = LocaleResourceUtils.getLocaleDisplayNameInSystemLocale(locale)
            val msg = when {
                count < 0 -> "Could not read dictionary file"
                count == 0 -> "No valid words found in file"
                else -> "Imported $count words for $display"
            }
            statusMessage = msg
            selectedDictLocaleOverride = locale
            refreshState()
            Toast.makeText(appContext, msg, Toast.LENGTH_LONG).show()
        }
    }

    fun clearLanguageDictionary(locale: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                wordDictionary.clearImportedDictionary(locale)
            }
            val display = LocaleResourceUtils.getLocaleDisplayNameInSystemLocale(locale)
            statusMessage = "Cleared imported dictionary for $display"
            refreshState()
        }
    }

    fun clearLearnedWords() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                wordDictionary.clearLearnedWords()
            }
            statusMessage = "Cleared learned typing words"
            refreshState()
        }
    }

    fun importEmojiDictionary(uri: Uri) {
        if (importingDict) return
        importingDict = true
        statusMessage = null
        refreshState()
        viewModelScope.launch {
            val count = try {
                withContext(Dispatchers.IO) {
                    EmojiDictionaryManager.importFromUri(appContext, uri)
                }
            } catch (_: Throwable) {
                -1
            } finally {
                importingDict = false
            }
            val msg = when {
                count < 0 -> "Could not read emoji pack"
                count == 0 -> "No emoji entries found in file"
                else -> "Emoji dictionary ready ($count custom entries)"
            }
            statusMessage = msg
            refreshState()
            Toast.makeText(appContext, msg, Toast.LENGTH_LONG).show()
        }
    }

    fun clearEmojiDictionary() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                EmojiDictionaryManager.clear(appContext)
            }
            statusMessage = "Cleared custom emoji dictionary"
            refreshState()
        }
    }

    fun setThemeId(themeId: Int) {
        KeyboardTheme.saveKeyboardThemeId(themeId, prefs)
        refreshState()
    }

    fun setCustomColor(colorInt: Int) {
        prefs.edit().putInt(Settings.PREF_KEYBOARD_COLOR, colorInt).apply()
        refreshState()
    }

    fun clearCustomColor() {
        Settings.removeKeyboardColor(prefs)
        refreshState()
    }

    fun setKeyShape(shape: String) {
        prefs.edit().putString(Settings.PREF_KEY_SHAPE, shape).apply()
        refreshState()
    }

    fun setKeyElevation(enabled: Boolean) {
        prefs.edit().putBoolean(Settings.PREF_KEY_ELEVATION, enabled).apply()
        refreshState()
    }

    fun setKeyboardHeightPercent(percent: Int) {
        prefs.edit().putFloat(Settings.PREF_KEYBOARD_HEIGHT, percent / 100f).apply()
        refreshState()
    }

    fun resetKeyboardHeight() {
        prefs.edit().remove(Settings.PREF_KEYBOARD_HEIGHT).apply()
        refreshState()
    }

    fun setBottomOffsetDp(dp: Int) {
        prefs.edit().putInt(Settings.PREF_BOTTOM_OFFSET_PORTRAIT, dp).apply()
        refreshState()
    }

    fun resetBottomOffset() {
        prefs.edit().remove(Settings.PREF_BOTTOM_OFFSET_PORTRAIT).apply()
        refreshState()
    }

    fun setOneHandedMode(mode: Int) {
        Settings.writeOneHandedMode(prefs, mode)
        refreshState()
    }

    fun setBooleanPref(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
        refreshState()
    }

    fun setSoundVolumePercent(percent: Int) {
        prefs.edit().putFloat(Settings.PREF_KEYPRESS_SOUND_VOLUME, percent / 100f).apply()
        refreshState()
    }

    fun setVibrateDurationMs(ms: Int) {
        if (ms <= 0) {
            prefs.edit().remove(Settings.PREF_VIBRATE_DURATION).apply()
        } else {
            prefs.edit().putInt(Settings.PREF_VIBRATE_DURATION, ms).apply()
        }
        triggerPreviewVibration(ms)
        refreshState()
    }

    fun resetVibrateDuration() {
        prefs.edit().remove(Settings.PREF_VIBRATE_DURATION).apply()
        triggerPreviewVibration(-1)
        refreshState()
    }

    private fun triggerPreviewVibration(durationMs: Int) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator == null || !vibrator.hasVibrator()) return
            if (durationMs > 0) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(durationMs.toLong(), VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(durationMs.toLong())
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
            }
        } catch (_: Exception) {
        }
    }

    fun setLongPressTimeoutMs(ms: Int) {
        prefs.edit().putInt(Settings.PREF_KEY_LONGPRESS_TIMEOUT, ms).apply()
        refreshState()
    }

    fun resetLongPressTimeout() {
        prefs.edit().remove(Settings.PREF_KEY_LONGPRESS_TIMEOUT).apply()
        refreshState()
    }

    fun togglePinnedToolbarTool(toolId: String) {
        val current = Settings.readPinnedToolbarTools(prefs).toMutableSet()
        if (current.contains(toolId)) {
            current.remove(toolId)
        } else if (current.size < Settings.MAX_PINNED_TOOLBAR_TOOLS) {
            current.add(toolId)
        }
        Settings.writePinnedToolbarTools(prefs, current)
        refreshState()
    }

    fun clearClipboardHistory() {
        clipboardManager.clearAll()
        refreshState()
    }

    fun addLanguage(locale: String) {
        val subtype = SubtypeLocaleUtils.getDefaultSubtype(locale, appContext.resources)
        richImm.addSubtype(subtype)
        refreshState()
    }

    fun removeLanguage(locale: String) {
        if (_uiState.value.enabledLanguages.size <= 1) return
        val subtypes = richImm.getEnabledSubtypesForLocale(locale)
        for (st in subtypes) {
            richImm.removeSubtype(st)
        }
        refreshState()
    }

    fun toggleSubtype(subtype: Subtype, enable: Boolean) {
        if (enable) {
            richImm.addSubtype(subtype)
        } else {
            val totalEnabled = richImm.getEnabledSubtypes(false).size
            if (totalEnabled <= 1) return
            val forLocale = richImm.getEnabledSubtypesForLocale(subtype.locale)
            if (forLocale.size <= 1) return
            richImm.removeSubtype(subtype)
        }
        refreshState()
    }
}
