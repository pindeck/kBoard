package rkr.simplekeyboard.inputmethod.latin.gboard

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import org.json.JSONArray
import org.json.JSONObject
import rkr.simplekeyboard.inputmethod.compat.PreferenceManagerCompat
import rkr.simplekeyboard.inputmethod.latin.settings.Settings
import java.util.UUID
import java.util.concurrent.CopyOnWriteArraySet

data class ClipboardItem(
    val id: String,
    val text: String,
    val timestamp: Long,
    val pinned: Boolean
)

class ClipboardHistoryManager private constructor(private val appContext: Context) {

    interface Listener {
        fun onClipboardChanged()
    }

    private val prefs = PreferenceManagerCompat.getDeviceSharedPreferences(appContext)
    private val clipboardManager =
        appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    private val listeners = CopyOnWriteArraySet<Listener>()
    private val items = mutableListOf<ClipboardItem>()
    private var lastCapturedText: String? = null
    private var quickPasteItem: ClipboardItem? = null
    private var quickPasteTimestamp: Long = 0L

    @Volatile
    var isPasswordFieldActive: Boolean = false

    private val primaryClipListener = ClipboardManager.OnPrimaryClipChangedListener {
        captureCurrentPrimaryClip()
    }

    init {
        loadFromPrefs()
        clipboardManager?.addPrimaryClipChangedListener(primaryClipListener)
    }

    fun addListener(listener: Listener) {
        listeners.add(listener)
    }

    fun removeListener(listener: Listener) {
        listeners.remove(listener)
    }

    fun isEnabled(): Boolean = Settings.readClipboardHistoryEnabled(prefs)

    fun refreshFromSystemClipboard() {
        captureCurrentPrimaryClip()
    }

    private fun captureCurrentPrimaryClip() {
        if (!isEnabled() || isPasswordFieldActive) return
        val cm = clipboardManager ?: return
        val clip = try {
            cm.primaryClip
        } catch (_: SecurityException) {
            null
        } ?: return

        if (clip.itemCount == 0) return
        if (isSensitiveClip(clip.description)) return

        val rawText = clip.getItemAt(0)?.coerceToText(appContext)?.toString()?.trimEnd()
        if (rawText.isNullOrBlank()) return
        if (rawText.length > MAX_CLIP_LENGTH) return

        synchronized(items) {
            if (rawText == lastCapturedText) {
                return
            }
            lastCapturedText = rawText
            prefs.edit().putString(PREF_LAST_CAPTURED_CLIP, rawText).apply()
            val existingIndex = items.indexOfFirst { it.text == rawText }
            val wasPinned = if (existingIndex >= 0) items.removeAt(existingIndex).pinned else false
            val newItem = ClipboardItem(
                id = UUID.randomUUID().toString(),
                text = rawText,
                timestamp = System.currentTimeMillis(),
                pinned = wasPinned
            )
            items.add(0, newItem)
            trimUnpinnedLocked()
            saveToPrefsLocked()
            quickPasteItem = newItem
            quickPasteTimestamp = System.currentTimeMillis()
        }
        notifyListeners()
    }

    private fun isSensitiveClip(description: ClipDescription?): Boolean {
        if (description == null) return false
        val extras: PersistableBundle = description.extras ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            extras.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false)
        } else {
            extras.getBoolean("android.content.extra.IS_SENSITIVE", false)
        }
    }

    fun getQuickPasteItem(): ClipboardItem? {
        if (!isEnabled()) return null
        val item = quickPasteItem ?: return null
        if (System.currentTimeMillis() - quickPasteTimestamp > QUICK_PASTE_TTL_MS) {
            quickPasteItem = null
            return null
        }
        return item
    }

    fun dismissQuickPaste() {
        synchronized(items) {
            val text = quickPasteItem?.text
            if (text != null) {
                lastCapturedText = text
                prefs.edit().putString(PREF_LAST_CAPTURED_CLIP, text).apply()
            }
            quickPasteItem = null
        }
        notifyListeners()
    }

    fun markTextPasted(text: String?) {
        val normalized = text?.trimEnd()
        var changed = false
        synchronized(items) {
            if (!normalized.isNullOrBlank()) {
                lastCapturedText = normalized
                prefs.edit().putString(PREF_LAST_CAPTURED_CLIP, normalized).apply()
            } else if (quickPasteItem != null) {
                val qpText = quickPasteItem?.text
                if (qpText != null) {
                    lastCapturedText = qpText
                    prefs.edit().putString(PREF_LAST_CAPTURED_CLIP, qpText).apply()
                }
            }
            if (quickPasteItem != null) {
                quickPasteItem = null
                changed = true
            }
        }
        if (changed) {
            notifyListeners()
        }
    }

    fun getItems(): List<ClipboardItem> {
        synchronized(items) {
            val pinned = items.filter { it.pinned }
            val recent = items.filter { !it.pinned }
            return pinned + recent
        }
    }

    fun togglePin(id: String) {
        synchronized(items) {
            val index = items.indexOfFirst { it.id == id }
            if (index >= 0) {
                val old = items[index]
                items[index] = old.copy(pinned = !old.pinned)
                saveToPrefsLocked()
            }
        }
        notifyListeners()
    }

    fun deleteItem(id: String) {
        synchronized(items) {
            items.removeAll { it.id == id }
            val qp = quickPasteItem
            if (qp?.id == id) {
                lastCapturedText = qp.text
                prefs.edit().putString(PREF_LAST_CAPTURED_CLIP, qp.text).apply()
                quickPasteItem = null
            }
            saveToPrefsLocked()
        }
        notifyListeners()
    }

    fun clearUnpinned() {
        synchronized(items) {
            items.removeAll { !it.pinned }
            val qp = quickPasteItem
            if (qp != null && !qp.pinned) {
                lastCapturedText = qp.text
                prefs.edit().putString(PREF_LAST_CAPTURED_CLIP, qp.text).apply()
                quickPasteItem = null
            }
            saveToPrefsLocked()
        }
        notifyListeners()
    }

    fun clearPinned() {
        synchronized(items) {
            items.removeAll { it.pinned }
            val qp = quickPasteItem
            if (qp != null && qp.pinned) {
                lastCapturedText = qp.text
                prefs.edit().putString(PREF_LAST_CAPTURED_CLIP, qp.text).apply()
                quickPasteItem = null
            }
            saveToPrefsLocked()
        }
        notifyListeners()
    }

    fun clearAll() {
        synchronized(items) {
            val qp = quickPasteItem
            if (qp != null) {
                lastCapturedText = qp.text
                prefs.edit().putString(PREF_LAST_CAPTURED_CLIP, qp.text).apply()
            }
            items.clear()
            quickPasteItem = null
            saveToPrefsLocked()
        }
        notifyListeners()
    }

    private fun trimUnpinnedLocked() {
        val unpinnedCount = items.count { !it.pinned }
        if (unpinnedCount <= MAX_UNPINNED_ITEMS) return
        var toRemove = unpinnedCount - MAX_UNPINNED_ITEMS
        val iterator = items.listIterator(items.size)
        while (iterator.hasPrevious() && toRemove > 0) {
            val item = iterator.previous()
            if (!item.pinned) {
                iterator.remove()
                toRemove--
            }
        }
    }

    private fun loadFromPrefs() {
        lastCapturedText = prefs.getString(PREF_LAST_CAPTURED_CLIP, null)
        val raw = prefs.getString(PREF_CLIPBOARD_JSON, null) ?: return
        try {
            val array = JSONArray(raw)
            synchronized(items) {
                items.clear()
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val text = obj.optString("text", "")
                    if (text.isNotEmpty()) {
                        items.add(
                            ClipboardItem(
                                id = obj.optString("id", UUID.randomUUID().toString()),
                                text = text,
                                timestamp = obj.optLong("ts", System.currentTimeMillis()),
                                pinned = obj.optBoolean("pinned", false)
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun saveToPrefsLocked() {
        val array = JSONArray()
        for (item in items) {
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("text", item.text)
            obj.put("ts", item.timestamp)
            obj.put("pinned", item.pinned)
            array.put(obj)
        }
        prefs.edit().putString(PREF_CLIPBOARD_JSON, array.toString()).apply()
    }

    fun trimMemory() {
        quickPasteItem = null
    }

    private fun notifyListeners() {
        for (listener in listeners) {
            listener.onClipboardChanged()
        }
    }

    companion object {
        private const val PREF_CLIPBOARD_JSON = "pref_clipboard_history_json_v1"
        private const val PREF_LAST_CAPTURED_CLIP = "pref_last_captured_clip_v1"
        private const val MAX_UNPINNED_ITEMS = 20
        private const val MAX_CLIP_LENGTH = 2000
        private const val QUICK_PASTE_TTL_MS = 120_000L

        @Volatile
        private var instance: ClipboardHistoryManager? = null

        fun getInstance(context: Context): ClipboardHistoryManager {
            return instance ?: synchronized(this) {
                instance ?: ClipboardHistoryManager(context.applicationContext).also {
                    instance = it
                }
            }
        }
    }
}
