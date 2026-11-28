package rkr.simplekeyboard.inputmethod.latin.gboard

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter

/**
 * Ultra-lightweight custom emoji & shortcode dictionary importer.
 * Stores imported entries compactly in app files as TSV (`symbol\tkeywords`)
 * and streams inputs line-by-line so even 2GB RAM devices handle large packs safely.
 */
object EmojiDictionaryManager {
    private const val DIR_NAME = "dictionaries"
    private const val FILE_NAME = "custom_emojis.tsv"
    private const val MAX_IMPORTED_EMOJIS = 3000
    private const val MAX_JSON_BYTES = 1_500_000

    @Volatile
    private var cachedEntries: List<EmojiEntry>? = null

    private fun dictFile(context: Context): File {
        val dir = File(context.applicationContext.filesDir, DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, FILE_NAME)
    }

    fun getCustomEmojis(context: Context): List<EmojiEntry> {
        cachedEntries?.let { return it }
        synchronized(this) {
            cachedEntries?.let { return it }
            val file = dictFile(context)
            if (!file.exists()) {
                cachedEntries = emptyList()
                return emptyList()
            }
            val list = ArrayList<EmojiEntry>(64)
            try {
                BufferedReader(InputStreamReader(FileInputStream(file), Charsets.UTF_8), 8192).use { reader ->
                    var line: String? = reader.readLine()
                    while (line != null && list.size < MAX_IMPORTED_EMOJIS) {
                        val tabIdx = line.indexOf('\t')
                        if (tabIdx > 0) {
                            val symbol = line.substring(0, tabIdx).trim()
                            val kw = line.substring(tabIdx + 1).trim()
                            if (symbol.isNotEmpty()) {
                                list.add(EmojiEntry(symbol, kw))
                            }
                        } else {
                            val symbol = line.trim()
                            if (symbol.isNotEmpty()) {
                                list.add(EmojiEntry(symbol, ""))
                            }
                        }
                        line = reader.readLine()
                    }
                }
            } catch (_: Exception) {
            }
            cachedEntries = list
            return list
        }
    }

    fun getImportedCount(context: Context): Int = getCustomEmojis(context).size

    fun trimMemory() {
        cachedEntries = null
    }

    fun clear(context: Context) {
        synchronized(this) {
            val file = dictFile(context)
            if (file.exists()) file.delete()
            cachedEntries = emptyList()
        }
        EmojiRepository.invalidateIndex()
    }

    fun importFromUri(context: Context, uri: Uri): Int {
        val appContext = context.applicationContext
        val resolver = appContext.contentResolver
        val merged = LinkedHashMap<String, String>(256)
        // Preserve existing entries so users can layer packs cleanly
        for (existing in getCustomEmojis(appContext)) {
            merged[existing.symbol] = existing.keywords
        }

        resolver.openInputStream(uri)?.use { stream ->
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8), 16384).use { reader ->
                reader.mark(4096)
                var firstNonSpace = -1
                var readChar = reader.read()
                var checked = 0
                while (readChar != -1 && checked < 2048) {
                    val ch = readChar.toChar()
                    if (!ch.isWhitespace()) {
                        firstNonSpace = readChar
                        break
                    }
                    checked++
                    readChar = reader.read()
                }
                reader.reset()

                if (firstNonSpace == '{'.code || firstNonSpace == '['.code) {
                    parseJsonEmojiStream(reader, merged)
                } else {
                    parseLineEmojiStream(reader, merged)
                }
            }
        } ?: return 0

        val outList = ArrayList<EmojiEntry>(merged.size)
        for ((sym, kw) in merged) {
            if (outList.size >= MAX_IMPORTED_EMOJIS) break
            outList.add(EmojiEntry(sym, kw))
        }

        synchronized(this) {
            val file = dictFile(appContext)
            BufferedWriter(OutputStreamWriter(FileOutputStream(file), Charsets.UTF_8), 8192).use { writer ->
                for (entry in outList) {
                    writer.write(entry.symbol)
                    if (entry.keywords.isNotEmpty()) {
                        writer.write('\t'.code)
                        writer.write(entry.keywords)
                    }
                    writer.newLine()
                }
            }
            cachedEntries = outList
        }
        EmojiRepository.invalidateIndex()
        return outList.size
    }

    private fun parseJsonEmojiStream(reader: BufferedReader, out: LinkedHashMap<String, String>) {
        val sb = StringBuilder(4096)
        val buf = CharArray(4096)
        var n = reader.read(buf)
        while (n > 0 && sb.length < MAX_JSON_BYTES) {
            sb.append(buf, 0, n)
            n = reader.read(buf)
        }
        val raw = sb.toString().trim()
        if (raw.startsWith("[")) {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                if (out.size >= MAX_IMPORTED_EMOJIS) break
                when (val elem = arr.opt(i)) {
                    is String -> addEntry(out, elem, "")
                    is JSONObject -> {
                        val symbol = elem.optString("emoji")
                            .ifEmpty { elem.optString("char") }
                            .ifEmpty { elem.optString("symbol") }
                            .ifEmpty { elem.optString("glyph") }
                        val kwParts = mutableListOf<String>()
                        elem.optString("name").takeIf { it.isNotEmpty() }?.let { kwParts.add(it) }
                        elem.optString("shortcode").takeIf { it.isNotEmpty() }?.let { kwParts.add(it.trim(':')) }
                        val tagsAny = elem.opt("keywords") ?: elem.opt("tags")
                        if (tagsAny is String) {
                            kwParts.add(tagsAny)
                        } else if (tagsAny is JSONArray) {
                            for (j in 0 until tagsAny.length()) {
                                kwParts.add(tagsAny.optString(j))
                            }
                        }
                        if (symbol.isNotEmpty()) {
                            addEntry(out, symbol, kwParts.joinToString(" "))
                        }
                    }
                }
            }
        } else if (raw.startsWith("{")) {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext() && out.size < MAX_IMPORTED_EMOJIS) {
                val k = keys.next()
                val v = obj.opt(k)
                when (v) {
                    is String -> {
                        // Either {"fire": "🔥"} or {"🔥": "fire lit"}
                        if (looksLikeEmojiOrSymbol(v) && !looksLikeEmojiOrSymbol(k)) {
                            addEntry(out, v.trim(), k.trim(':'))
                        } else {
                            addEntry(out, k.trim(), v.trim())
                        }
                    }
                    is JSONArray -> {
                        val kw = buildString {
                            for (i in 0 until v.length()) {
                                if (i > 0) append(' ')
                                append(v.optString(i))
                            }
                        }
                        addEntry(out, k.trim(), kw)
                    }
                }
            }
        }
    }

    private fun parseLineEmojiStream(reader: BufferedReader, out: LinkedHashMap<String, String>) {
        var line = reader.readLine()
        while (line != null && out.size < MAX_IMPORTED_EMOJIS) {
            val trimmed = line.trim()
            if (trimmed.isNotEmpty() && !trimmed.startsWith("#") && !trimmed.startsWith("//")) {
                when {
                    trimmed.contains('\t') -> {
                        val parts = trimmed.split('\t')
                        val p0 = parts[0].trim()
                        val rest = parts.drop(1).joinToString(" ").trim()
                        assignEmojiAndKeywords(out, p0, rest)
                    }
                    trimmed.contains(',') -> {
                        val idx = trimmed.indexOf(',')
                        val p0 = trimmed.substring(0, idx).trim()
                        val rest = trimmed.substring(idx + 1).replace(',', ' ').trim()
                        assignEmojiAndKeywords(out, p0, rest)
                    }
                    trimmed.contains(' ') -> {
                        val idx = trimmed.indexOf(' ')
                        val p0 = trimmed.substring(0, idx).trim()
                        val rest = trimmed.substring(idx + 1).trim()
                        assignEmojiAndKeywords(out, p0, rest)
                    }
                    else -> {
                        addEntry(out, trimmed, "")
                    }
                }
            }
            line = reader.readLine()
        }
    }

    private fun assignEmojiAndKeywords(
        out: LinkedHashMap<String, String>,
        first: String,
        second: String
    ) {
        if (first.isEmpty()) return
        if (second.isEmpty()) {
            addEntry(out, first, "")
            return
        }
        // Handle `:shortcode: 🔥` vs `🔥 fire lit`
        if (!looksLikeEmojiOrSymbol(first) && looksLikeEmojiOrSymbol(second)) {
            addEntry(out, second, first.trim(':'))
        } else {
            addEntry(out, first, second.trim(':'))
        }
    }

    private fun addEntry(out: LinkedHashMap<String, String>, symbol: String, keywords: String) {
        val cleanSym = symbol.trim()
        if (cleanSym.isEmpty() || cleanSym.length > 32) return
        val cleanKw = keywords.lowercase().replace('\t', ' ').trim()
        val prev = out[cleanSym]
        if (prev.isNullOrEmpty()) {
            out[cleanSym] = cleanKw
        } else if (cleanKw.isNotEmpty() && !prev.contains(cleanKw)) {
            out[cleanSym] = "$prev $cleanKw"
        }
    }

    private fun looksLikeEmojiOrSymbol(token: String): Boolean {
        if (token.isEmpty()) return false
        val cp = token.codePointAt(0)
        return cp > 0x00FF || Character.getType(cp) == Character.OTHER_SYMBOL.toInt()
    }
}
