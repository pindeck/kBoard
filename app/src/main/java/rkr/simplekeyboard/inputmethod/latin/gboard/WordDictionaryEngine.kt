package rkr.simplekeyboard.inputmethod.latin.gboard

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.FilterInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.Executors
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream
import kotlin.math.abs

data class DictionaryStats(
    val languageCode: String,
    val importedWordCount: Int,
    val learnedWordCount: Int
)

/**
 * Memory-frugal, zero-Trie word dictionary & suggestion engine tuned for 2GB RAM phones.
 * Stores active vocabulary as sorted parallel String[] + Int[] arrays (~1MB for 20k words)
 * and loads only the currently active base language into memory.
 */
class WordDictionaryEngine private constructor(private val appContext: Context) {

    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val isLowRamDevice: Boolean by lazy {
        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        (am?.isLowRamDevice == true) || (Runtime.getRuntime().maxMemory() <= 268_435_456L)
    }

    private val maxWordsInRam: Int
        get() = if (isLowRamDevice) 9_000 else 16_000

    private class LoadedDict(
        val key: String,
        val locale: Locale,
        val words: Array<String>,
        val foldedWords: Array<String>,
        val freqs: IntArray,
        val buckets: HashMap<Char, IntRange>,
        val foldedExactIndex: HashMap<String, Int>
    )

    @Volatile
    private var activeDict: LoadedDict? = null

    @Volatile
    private var requestedPrimaryLang: String = "en"

    @Volatile
    private var requestedLocale: Locale = Locale.ENGLISH

    @Volatile
    private var requestedSecondaryLangs: List<String> = emptyList()

    @Volatile
    private var requestedKey: String = "en"

    private val learnedLock = Any()
    private val learnedWords = LinkedHashMap<String, Int>(64, 0.75f, true)
    private var learnedLoaded = false

    private fun dictDir(): File {
        val dir = File(appContext.filesDir, "dictionaries")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun importedFile(lang: String): File = File(dictDir(), "lang_${normalizeLang(lang)}.tsv")
    private fun learnedFile(): File = File(dictDir(), "user_learned.tsv")

    @JvmOverloads
    fun ensureLoaded(locale: Locale?, secondaryLocales: List<Locale> = emptyList()) {
        val safeLocale = locale ?: Locale.ENGLISH
        val primaryLang = normalizeLang(safeLocale.language.ifEmpty { "en" })
        val secLangs = secondaryLocales
            .asSequence()
            .map { normalizeLang(it.language) }
            .filter { it.isNotEmpty() && it != primaryLang }
            .distinct()
            .take(3)
            .toList()
        val key = buildLangKey(primaryLang, secLangs)
        requestedPrimaryLang = primaryLang
        requestedLocale = safeLocale
        requestedSecondaryLangs = secLangs
        requestedKey = key
        val current = activeDict
        if (current != null && current.key == key) return
        ioExecutor.execute {
            if (requestedKey != key && activeDict?.key == requestedKey) return@execute
            loadForLanguagesSync(primaryLang, safeLocale, secLangs, key)
        }
    }

    fun reloadCurrentLanguage() {
        val primary = requestedPrimaryLang
        val locale = requestedLocale
        val sec = requestedSecondaryLangs
        val key = requestedKey
        ioExecutor.execute {
            loadForLanguagesSync(primary, locale, sec, key)
        }
    }

    private fun buildLangKey(primary: String, secondary: List<String>): String {
        return if (secondary.isEmpty()) primary else "$primary|${secondary.joinToString(",")}"
    }

    private fun loadLanguageSource(
        combined: HashMap<String, Int>,
        lang: String,
        scalePercent: Int,
        maxImportedRead: Int
    ) {
        val coreWords = CORE_WORD_MAP[lang]
        if (coreWords != null) {
            val core = coreWords.split(' ')
            var rank = core.size
            for (w in core) {
                if (w.isNotEmpty()) {
                    val weight = ((100 + rank * 2) * scalePercent) / 100
                    val prev = combined[w] ?: 0
                    if (weight > prev) combined[w] = weight
                    rank--
                }
            }
        }

        val file = importedFile(lang)
        if (file.exists()) {
            try {
                BufferedReader(InputStreamReader(FileInputStream(file), Charsets.UTF_8), 8192).use { br ->
                    var line = br.readLine()
                    var count = 0
                    while (line != null && count < maxImportedRead) {
                        val tab = line.indexOf('\t')
                        if (tab > 0) {
                            val word = line.substring(0, tab)
                            val rawFreq = line.substring(tab + 1).toIntOrNull() ?: 50
                            val freq = (rawFreq * scalePercent) / 100
                            val prev = combined[word] ?: 0
                            if (freq > prev) combined[word] = freq
                            count++
                        } else if (line.isNotEmpty()) {
                            val freq = (50 * scalePercent) / 100
                            val prev = combined[line] ?: 0
                            if (freq > prev) combined[line] = freq
                            count++
                        }
                        line = br.readLine()
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun loadForLanguagesSync(
        primaryLang: String,
        primaryLocale: Locale,
        secondaryLangs: List<String>,
        key: String
    ) {
        ensureLearnedLoaded()
        val combined = HashMap<String, Int>(2048)

        loadLanguageSource(combined, primaryLang, 100, maxWordsInRam)
        if (secondaryLangs.isNotEmpty()) {
            val secCap = maxOf(1500, maxWordsInRam / (secondaryLangs.size + 2))
            for (secLang in secondaryLangs) {
                loadLanguageSource(combined, secLang, 72, secCap)
            }
        }

        // Merge user's recently learned words
        synchronized(learnedLock) {
            for ((w, f) in learnedWords) {
                val prev = combined[w] ?: 0
                combined[w] = maxOf(prev, f + 150)
            }
        }

        // Sort lexicographically for binary search prefix lookup & char bucketing
        val entries = combined.entries.toMutableList()
        if (entries.size > maxWordsInRam) {
            entries.sortByDescending { it.value }
            entries.subList(maxWordsInRam, entries.size).clear()
        }
        entries.sortBy { it.key }

        val words = Array(entries.size) { entries[it].key }
        val foldedWords = Array(entries.size) { idx ->
            val w = words[idx]
            val f = foldAccents(w)
            if (f == w) w else f
        }
        val freqs = IntArray(entries.size) { entries[it].value }
        val buckets = HashMap<Char, IntRange>(48)
        val foldedExactIndex = HashMap<String, Int>(256)
        var i = 0
        while (i < words.size) {
            val c = words[i][0]
            val start = i
            while (i < words.size && words[i][0] == c) {
                val fw = foldedWords[i]
                if (fw !== words[i]) {
                    val prevIdx = foldedExactIndex[fw]
                    if (prevIdx == null || freqs[i] > freqs[prevIdx]) {
                        foldedExactIndex[fw] = i
                    }
                }
                i++
            }
            buckets[c] = start until i
        }

        activeDict = LoadedDict(key, primaryLocale, words, foldedWords, freqs, buckets, foldedExactIndex)
    }

    fun getStats(localeTag: String): DictionaryStats {
        ensureLearnedLoaded()
        val lang = normalizeLang(localeTag)
        val file = importedFile(lang)
        var importedCount = 0
        if (file.exists()) {
            try {
                BufferedReader(InputStreamReader(FileInputStream(file), Charsets.UTF_8), 8192).use { br ->
                    while (br.readLine() != null) importedCount++
                }
            } catch (_: Exception) {
            }
        }
        val learnedCount = synchronized(learnedLock) { learnedWords.size }
        return DictionaryStats(lang, importedCount, learnedCount)
    }

    fun clearImportedDictionary(localeTag: String) {
        val lang = normalizeLang(localeTag)
        val file = importedFile(lang)
        if (file.exists()) file.delete()
        if (requestedPrimaryLang == lang || lang in requestedSecondaryLangs) {
            reloadCurrentLanguage()
        }
    }

    fun clearLearnedWords() {
        synchronized(learnedLock) {
            learnedWords.clear()
            val f = learnedFile()
            if (f.exists()) f.delete()
        }
        reloadCurrentLanguage()
    }

    fun learnWord(rawWord: String) {
        val w = rawWord.trim()
        if (w.length < 2 || w.length > 32) return
        if (!w.all { isValidWordChar(it) }) return
        val lower = w.lowercase(requestedLocale)
        ioExecutor.execute {
            ensureLearnedLoaded()
            synchronized(learnedLock) {
                val prev = learnedWords[lower] ?: 0
                learnedWords[lower] = minOf(prev + 10, 5000)
                while (learnedWords.size > MAX_LEARNED_WORDS) {
                    val firstKey = learnedWords.keys.firstOrNull() ?: break
                    learnedWords.remove(firstKey)
                }
                persistLearnedLocked()
            }
            if (activeDict?.words?.binarySearch(lower)?.let { it < 0 } != false) {
                loadForLanguagesSync(
                    requestedPrimaryLang,
                    requestedLocale,
                    requestedSecondaryLangs,
                    requestedKey
                )
            }
        }
    }

    fun importDictionaryFromUri(localeTag: String, uri: Uri): Int {
        val lang = normalizeLang(localeTag)
        val parsed = HashMap<String, Int>(2048)

        // Merge into existing imported words for this language
        val existingFile = importedFile(lang)
        if (existingFile.exists()) {
            try {
                BufferedReader(InputStreamReader(FileInputStream(existingFile), Charsets.UTF_8), 8192).use { br ->
                    var line = br.readLine()
                    while (line != null) {
                        val tab = line.indexOf('\t')
                        if (tab > 0) {
                            val w = line.substring(0, tab)
                            val f = line.substring(tab + 1).toIntOrNull() ?: 50
                            parsed[w] = maxOf(parsed[w] ?: 0, f)
                        }
                        line = br.readLine()
                    }
                }
            } catch (_: Exception) {
            }
        }

        val cap = maxWordsInRam
        appContext.contentResolver.openInputStream(uri)?.use { stream ->
            parseDictionaryStream(stream, parsed, cap + 4_000)
        } ?: return 0

        if (parsed.isEmpty()) return 0

        val sortedByFreq = parsed.entries
            .sortedByDescending { it.value }
            .take(cap)

        BufferedWriter(OutputStreamWriter(FileOutputStream(existingFile), Charsets.UTF_8), 8192).use { bw ->
            for (entry in sortedByFreq) {
                bw.write(entry.key)
                bw.write('\t'.code)
                bw.write(entry.value.toString())
                bw.newLine()
            }
        }

        if (requestedPrimaryLang == lang || lang in requestedSecondaryLangs) {
            loadForLanguagesSync(
                requestedPrimaryLang,
                requestedLocale,
                requestedSecondaryLangs,
                requestedKey
            )
        }
        return sortedByFreq.size
    }

    private fun parseDictionaryStream(
        rawStream: InputStream,
        out: HashMap<String, Int>,
        maxRead: Int,
        depth: Int = 0
    ) {
        if (depth > 2 || out.size >= maxRead) return
        val bis = BufferedInputStream(rawStream, 16384)
        bis.mark(64)
        val header = ByteArray(16)
        val readCount = bis.read(header)
        if (readCount <= 0) return
        bis.reset()

        val b0 = header[0].toInt() and 0xFF
        val b1 = if (readCount > 1) header[1].toInt() and 0xFF else 0
        val b2 = if (readCount > 2) header[2].toInt() and 0xFF else 0
        val b3 = if (readCount > 3) header[3].toInt() and 0xFF else 0

        // GZIP compressed .dict / .txt / .json
        if (b0 == 0x1F && b1 == 0x8B) {
            try {
                GZIPInputStream(bis, 16384).use { gzis ->
                    parseDictionaryStream(gzis, out, maxRead, depth + 1)
                }
            } catch (_: Exception) {
            }
            return
        }

        // ZIP archive containing .dict / .txt / .tsv / .json
        if (b0 == 0x50 && b1 == 0x4B && (b2 == 0x03 || b2 == 0x05 || b2 == 0x07)) {
            try {
                ZipInputStream(bis).use { zis ->
                    var entry = zis.nextEntry
                    var processed = 0
                    while (entry != null && processed < 8 && out.size < maxRead) {
                        if (!entry.isDirectory) {
                            val name = entry.name.lowercase(Locale.ROOT)
                            val supported = name.endsWith(".dict") || name.endsWith(".txt")
                                || name.endsWith(".tsv") || name.endsWith(".csv")
                                || name.endsWith(".json") || !name.contains('.')
                            if (supported) {
                                parseDictionaryStream(NonClosingInputStream(zis), out, maxRead, depth + 1)
                                processed++
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } catch (_: Exception) {
            }
            return
        }

        // AOSP compiled binary .dict magic (0x9BC13AFE)
        if (readCount >= 4 && b0 == 0x9B && b1 == 0xC1 && b2 == 0x3A && b3 == 0xFE) {
            parseAospBinaryDictionary(bis, out, maxRead)
            return
        }

        // Reject unrecognized binary files before reading as text
        bis.mark(512)
        val probe = ByteArray(512)
        val probeRead = bis.read(probe)
        bis.reset()
        if (probeRead > 0 && looksLikeBinaryData(probe, probeRead)) {
            return
        }

        // Plain text / combined AOSP text .dict / TSV / CSV / JSON
        BufferedReader(InputStreamReader(bis, Charsets.UTF_8), 16384).use { reader ->
            reader.mark(4096)
            var firstChar = -1
            var c = reader.read()
            var scanned = 0
            while (c != -1 && scanned < 2048) {
                if (!c.toChar().isWhitespace()) {
                    firstChar = c
                    break
                }
                scanned++
                c = reader.read()
            }
            reader.reset()

            if (firstChar == '{'.code || firstChar == '['.code) {
                parseJsonDictionary(reader, out, maxRead)
            } else {
                parseTextDictionary(reader, out, maxRead)
            }
        }
    }

    private class NonClosingInputStream(input: InputStream) : FilterInputStream(input) {
        override fun close() {
            // Keep underlying archive stream open for subsequent entries
        }
    }

    private fun looksLikeBinaryData(buf: ByteArray, len: Int): Boolean {
        var suspicious = 0
        for (i in 0 until len) {
            val b = buf[i].toInt() and 0xFF
            if (b == 0) return true
            if (b < 0x09 || (b in 0x0E..0x1F)) suspicious++
        }
        return suspicious * 8 > len
    }

    private class BinaryParseState(
        val deadlineMs: Long,
        val visitedOffsets: HashSet<Int> = HashSet(2048),
        var steps: Int = 0
    ) {
        fun canContinue(): Boolean {
            if (steps >= MAX_BINARY_STEPS) return false
            if ((steps and 0xFF) == 0 && SystemClock.elapsedRealtime() > deadlineMs) return false
            return true
        }
    }

    /**
     * Bounded reader for AOSP LatinIME binary `.dict` (v2/v3/v4, magic 0x9BC13AFE).
     * Traverses PtNodeArrays strictly within buffer bounds with cycle and step budgets.
     */
    private fun parseAospBinaryDictionary(
        stream: InputStream,
        out: HashMap<String, Int>,
        maxRead: Int
    ) {
        val baos = ByteArrayOutputStream(32768)
        val tmp = ByteArray(16384)
        var n = stream.read(tmp)
        while (n > 0 && baos.size() < MAX_BINARY_DICT_BYTES) {
            baos.write(tmp, 0, n)
            n = stream.read(tmp)
        }
        val buf = baos.toByteArray()
        if (buf.size < 16) return

        val magic = readBeInt(buf, 0)
        if (magic != AOSP_BINARY_MAGIC) return
        val version = readBeUnsignedShort(buf, 4)
        val hdrSize = readBeInt(buf, 8)
        val rootOffset: Int = if (hdrSize in 12 until buf.size) {
            hdrSize
        } else {
            var pos = 8
            while (pos + 2 < buf.size) {
                val b = buf[pos].toInt() and 0xFF
                pos++
                if (b == 0) break
            }
            pos.coerceAtMost(buf.size)
        }

        if (rootOffset >= buf.size) return
        val wordBuf = CharArray(36)
        val state = BinaryParseState(deadlineMs = SystemClock.elapsedRealtime() + MAX_IMPORT_PARSE_MS)
        traverseAospPtNodeArray(buf, rootOffset, version, wordBuf, 0, out, maxRead, depth = 0, state = state)
    }

    private fun traverseAospPtNodeArray(
        buf: ByteArray,
        offset: Int,
        version: Int,
        wordBuf: CharArray,
        wordLen: Int,
        out: HashMap<String, Int>,
        maxRead: Int,
        depth: Int,
        state: BinaryParseState
    ) {
        if (depth > 28 || offset <= 0 || offset >= buf.size || out.size >= maxRead) return
        if (!state.canContinue()) return
        if (!state.visitedOffsets.add(offset)) return
        var pos = offset

        val b0 = buf[pos++].toInt() and 0xFF
        val count: Int = if ((b0 and 0x80) != 0) {
            if (pos >= buf.size) return
            ((b0 and 0x7F) shl 8) or (buf[pos++].toInt() and 0xFF)
        } else {
            b0
        }
        if (count <= 0 || count > 1024) return

        for (nodeIdx in 0 until count) {
            if (pos >= buf.size || out.size >= maxRead || !state.canContinue()) return
            state.steps++
            val flags = buf[pos++].toInt() and 0xFF

            val childrenAddrType = (flags ushr 6) and 0x03
            val hasMultipleChars = (flags and 0x20) != 0
            val isTerminal = (flags and 0x10) != 0
            val hasShortcuts = (flags and 0x08) != 0
            val hasBigrams = (flags and 0x04) != 0
            val isNotAWord = (flags and 0x02) != 0

            val childrenByteLen = when (childrenAddrType) {
                1 -> 1
                2 -> 2
                3 -> 3
                else -> 0
            }
            if (pos + childrenByteLen > buf.size) return
            val addrFieldPos = pos
            var childrenOffset = -1
            if (childrenByteLen > 0) {
                var rel = 0
                for (k in 0 until childrenByteLen) {
                    rel = (rel shl 8) or (buf[pos++].toInt() and 0xFF)
                }
                if (childrenByteLen == 3 && (rel and 0x800000) != 0) {
                    rel -= 0x1000000
                }
                if (rel > 0) {
                    childrenOffset = if (version >= 3) addrFieldPos + rel else rel
                }
            }

            // Read node characters (AOSP encodes high-bit chars in 2 bytes)
            var newWordLen = wordLen
            if (hasMultipleChars) {
                var guard = 0
                while (pos < buf.size && guard < 32) {
                    val ch = readAospChar(buf, pos)
                    pos += ch.second
                    if (ch.first == 0x1F || ch.first == 0) break
                    if (newWordLen < wordBuf.size) {
                        wordBuf[newWordLen++] = ch.first.toChar()
                    }
                    guard++
                }
            } else if (pos < buf.size) {
                val ch = readAospChar(buf, pos)
                pos += ch.second
                if (ch.first > 0x1F && newWordLen < wordBuf.size) {
                    wordBuf[newWordLen++] = ch.first.toChar()
                }
            }

            if (isTerminal) {
                if (pos >= buf.size) return
                val rawFreq = buf[pos++].toInt() and 0xFF
                if (!isNotAWord && newWordLen in 1..32) {
                    val word = String(wordBuf, 0, newWordLen)
                    putWord(out, word, rawFreq.coerceAtLeast(10))
                }
            }

            if (hasShortcuts && pos + 2 <= buf.size) {
                val scSize = readBeUnsignedShort(buf, pos)
                if (scSize in 2..512 && pos + scSize <= buf.size) {
                    pos += scSize
                }
            }
            if (hasBigrams) {
                var bgGuard = 0
                while (pos < buf.size && bgGuard < 64) {
                    val attrFlags = buf[pos++].toInt() and 0xFF
                    val addrSize = when ((attrFlags ushr 4) and 0x03) {
                        1 -> 1
                        2 -> 2
                        3 -> 3
                        else -> 0
                    }
                    pos += addrSize
                    if ((attrFlags and 0x80) == 0) break
                    bgGuard++
                }
            }

            if (childrenOffset in 1 until buf.size && newWordLen <= 32) {
                traverseAospPtNodeArray(
                    buf = buf,
                    offset = childrenOffset,
                    version = version,
                    wordBuf = wordBuf,
                    wordLen = newWordLen,
                    out = out,
                    maxRead = maxRead,
                    depth = depth + 1,
                    state = state
                )
            }
        }
    }

    private fun readAospChar(buf: ByteArray, pos: Int): Pair<Int, Int> {
        if (pos >= buf.size) return 0 to 1
        val b0 = buf[pos].toInt() and 0xFF
        if (b0 < 0x80) return b0 to 1
        if (pos + 1 >= buf.size) return 0 to 1
        val b1 = buf[pos + 1].toInt() and 0xFF
        val codeUnit = ((b0 and 0x7F) shl 8) or b1
        return codeUnit to 2
    }

    private fun readBeInt(buf: ByteArray, pos: Int): Int {
        if (pos + 4 > buf.size) return 0
        return ((buf[pos].toInt() and 0xFF) shl 24) or
            ((buf[pos + 1].toInt() and 0xFF) shl 16) or
            ((buf[pos + 2].toInt() and 0xFF) shl 8) or
            (buf[pos + 3].toInt() and 0xFF)
    }

    private fun readBeUnsignedShort(buf: ByteArray, pos: Int): Int {
        if (pos + 2 > buf.size) return 0
        return ((buf[pos].toInt() and 0xFF) shl 8) or (buf[pos + 1].toInt() and 0xFF)
    }

    private fun parseJsonDictionary(
        reader: BufferedReader,
        out: HashMap<String, Int>,
        maxRead: Int
    ) {
        val sb = StringBuilder(4096)
        val buf = CharArray(4096)
        var n = reader.read(buf)
        while (n > 0 && sb.length < 2_000_000) {
            sb.append(buf, 0, n)
            n = reader.read(buf)
        }
        val raw = sb.toString().trim()
        if (raw.startsWith("[")) {
            val arr = JSONArray(raw)
            var fallbackRank = arr.length()
            for (i in 0 until arr.length()) {
                if (out.size >= maxRead) break
                when (val item = arr.opt(i)) {
                    is String -> putWord(out, item, 50 + fallbackRank)
                    is JSONObject -> {
                        val word = item.optString("word").ifEmpty { item.optString("text") }
                        val freq = item.optInt("freq", item.optInt("frequency", 100))
                        if (word.isNotEmpty()) putWord(out, word, freq)
                    }
                }
                fallbackRank--
            }
        } else if (raw.startsWith("{")) {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext() && out.size < maxRead) {
                val k = keys.next()
                val freq = obj.optInt(k, 100)
                putWord(out, k, freq)
            }
        }
    }

    private fun parseTextDictionary(
        reader: BufferedReader,
        out: HashMap<String, Int>,
        maxRead: Int
    ) {
        val deadlineMs = SystemClock.elapsedRealtime() + MAX_IMPORT_PARSE_MS
        var line = reader.readLine()
        var lineCount = 0
        var rankWeight = 5000
        while (line != null && out.size < maxRead && lineCount < MAX_TEXT_LINES) {
            if ((lineCount and 0x3FF) == 0 && SystemClock.elapsedRealtime() > deadlineMs) break
            lineCount++

            val len = line.length
            var start = 0
            while (start < len && line[start] <= ' ') start++
            if (start < len) {
                val first = line[start]
                val isMeta = first == '#' ||
                    (first == '/' && start + 1 < len && line[start + 1] == '/') ||
                    line.regionMatches(start, "bigram=", 0, 7, ignoreCase = false) ||
                    line.regionMatches(start, "shortcut=", 0, 9, ignoreCase = false) ||
                    line.regionMatches(start, "dictionary=", 0, 11, ignoreCase = false) ||
                    line.regionMatches(start, "locale=", 0, 7, ignoreCase = false)

                if (!isMeta) {
                    if (line.regionMatches(start, "word=", 0, 5, ignoreCase = false)) {
                        if (!line.contains("not_a_word=true")) {
                            val wordStart = start + 5
                            val commaIdx = line.indexOf(',', wordStart)
                            val word = if (commaIdx >= 0) line.substring(wordStart, commaIdx) else line.substring(wordStart)
                            var freq = 100
                            val fIdx = line.indexOf("f=", wordStart)
                            if (fIdx >= 0) {
                                val fValStart = fIdx + 2
                                val fComma = line.indexOf(',', fValStart)
                                val fStr = if (fComma >= 0) line.substring(fValStart, fComma) else line.substring(fValStart)
                                freq = fStr.toIntOrNull() ?: 100
                            }
                            putWord(out, word, freq)
                        }
                    } else {
                        val trimmed = if (start == 0 && line[len - 1] > ' ') line else line.trim()
                        val tabIdx = trimmed.indexOf('\t')
                        if (tabIdx > 0) {
                            val col0 = trimmed.substring(0, tabIdx)
                            val secondTab = trimmed.indexOf('\t', tabIdx + 1)
                            val col1 = if (secondTab > 0) {
                                trimmed.substring(tabIdx + 1, secondTab).trim()
                            } else {
                                trimmed.substring(tabIdx + 1).trim()
                            }
                            val freqMaybe = col1.toIntOrNull()
                            if (freqMaybe != null) {
                                putWord(out, col0, freqMaybe)
                            } else {
                                putWord(out, col1, 300)
                                putWord(out, col0, 150)
                            }
                        } else {
                            val commaIdx = trimmed.indexOf(',')
                            if (commaIdx > 0) {
                                val w = trimmed.substring(0, commaIdx)
                                val f = trimmed.substring(commaIdx + 1).trim().toIntOrNull() ?: maxOf(20, rankWeight)
                                putWord(out, w, f)
                            } else {
                                val spaceIdx = trimmed.indexOf(' ')
                                if (spaceIdx > 0) {
                                    val w = trimmed.substring(0, spaceIdx)
                                    val f = trimmed.substring(spaceIdx + 1).trim().toIntOrNull() ?: maxOf(20, rankWeight)
                                    putWord(out, w, f)
                                } else {
                                    putWord(out, trimmed, maxOf(20, rankWeight))
                                }
                            }
                        }
                    }
                    if (rankWeight > 20) rankWeight--
                }
            }
            line = reader.readLine()
        }
    }

    private fun putWord(out: HashMap<String, Int>, raw: String, freq: Int) {
        val clean = raw.trim().lowercase(Locale.ROOT)
        if (clean.length !in 1..32) return
        if (!clean.all { isValidWordChar(it) }) return
        val safeFreq = freq.coerceIn(1, 100_000)
        val prev = out[clean] ?: 0
        if (safeFreq > prev) out[clean] = safeFreq
    }

    fun suggestForPrefix(
        rawPrefix: String,
        maxCount: Int = 3,
        includeEmoji: Boolean = true
    ): List<String> {
        if (rawPrefix.isEmpty()) return emptyList()
        val dict = getOrLoadDict() ?: return emptyList()
        val words = dict.words
        if (words.isEmpty()) return emptyList()

        val lower = rawPrefix.lowercase(dict.locale)
        val foldedLower = foldAccents(lower)
        val freqs = dict.freqs
        val bestWords = ArrayList<Pair<String, Int>>(8)

        // Binary search exact + prefix range
        var lo = 0
        var hi = words.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (words[mid] < lower) lo = mid + 1 else hi = mid
        }

        val hasExactMatch = (lo < words.size && words[lo] == lower) ||
            dict.foldedExactIndex.containsKey(foldedLower)

        val foldedExactIdx = dict.foldedExactIndex[foldedLower]
        if (foldedExactIdx != null && words[foldedExactIdx] != lower) {
            insertTopMatch(bestWords, words[foldedExactIdx], freqs[foldedExactIdx] + 4200, maxCount + 2)
        }

        val prefixEnd = lower + '\uffff'
        var idx = lo
        var scanned = 0
        while (idx < words.size && words[idx] < prefixEnd && scanned < 250) {
            val candidate = words[idx]
            var score = freqs[idx]
            if (candidate == lower) score += 5000
            else if (candidate.length <= lower.length + 3) score += 450
            insertTopMatch(bestWords, candidate, score, maxCount + 2)
            idx++
            scanned++
        }

        // Whenever the typed token isn't a valid exact word, always surface spelling corrections
        // ahead of unrelated prefix extensions (e.g. "helo" -> "hello", "teh" -> "the").
        if (!hasExactMatch && foldedLower.length >= 2) {
            collectCorrections(dict, foldedLower, allowDist2 = foldedLower.length >= 4, bestWords, maxCount + 2)
        }

        val styled = ArrayList<String>(maxCount)
        for ((w, _) in bestWords) {
            if (styled.size >= maxCount) break
            val cased = applyCasePattern(w, rawPrefix, dict.locale)
            if (!styled.contains(cased)) styled.add(cased)
        }

        // Surface matching emoji suggestion alongside word candidates
        if (includeEmoji && rawPrefix.length >= 2) {
            val emojiMatches = EmojiRepository.findSuggestionsForWord(appContext, foldedLower, 1)
            val emoji = emojiMatches.firstOrNull()
            if (emoji != null && !styled.contains(emoji)) {
                if (styled.size >= maxCount && maxCount >= 3) {
                    styled[maxCount - 1] = emoji
                } else {
                    styled.add(emoji)
                }
            }
        }

        return styled
    }

    /**
     * Returns true if the word (or its base form / hyphenated components) exists in the active
     * dictionary or learned words, or if dictionary data is not yet available.
     */
    fun isKnownWord(rawWord: String): Boolean {
        val trimmed = rawWord.trim()
        if (trimmed.length < 2) return true
        val dict = activeDict ?: return true
        if (dict.words.isEmpty()) return true

        val lower = trimmed.lowercase(dict.locale)
        if (containsExactWord(dict, lower)) return true

        // Handle possessives/contractions like "john's" -> check stem before apostrophe
        val aposIdx = lower.indexOf('\'')
        if (aposIdx > 1) {
            val stem = lower.substring(0, aposIdx)
            if (containsExactWord(dict, stem)) return true
        }

        // Handle hyphenated compound words like "well-known"
        if (lower.contains('-')) {
            val parts = lower.split('-')
            if (parts.isNotEmpty() && parts.all { it.length <= 1 || containsExactWord(dict, it) }) {
                return true
            }
        }
        return false
    }

    /**
     * Computes spelling correction suggestions (edit distance 1..2 with transposition support)
     * preserving the input word's casing pattern.
     */
    fun getCorrectionSuggestions(rawWord: String, maxCount: Int = 4): List<String> {
        val trimmed = rawWord.trim()
        if (trimmed.length < 2 || maxCount <= 0) return emptyList()
        val dict = getOrLoadDict() ?: return emptyList()
        if (dict.words.isEmpty()) return emptyList()

        val lower = trimmed.lowercase(dict.locale)
        val foldedLower = foldAccents(lower)
        val bestWords = ArrayList<Pair<String, Int>>(maxCount + 2)

        val foldedExactIdx = dict.foldedExactIndex[foldedLower]
        if (foldedExactIdx != null) {
            val candidate = dict.words[foldedExactIdx]
            if (candidate != lower) {
                insertTopMatch(bestWords, candidate, dict.freqs[foldedExactIdx] + 4500, maxCount)
            }
        }

        collectCorrections(dict, foldedLower, allowDist2 = foldedLower.length >= 4, bestWords, maxCount)

        val result = ArrayList<String>(maxCount)
        for ((w, _) in bestWords) {
            if (result.size >= maxCount) break
            if (w == lower) continue
            val cased = applyCasePattern(w, rawWord, dict.locale)
            if (!result.contains(cased) && !cased.equals(rawWord, ignoreCase = false)) {
                result.add(cased)
            }
        }
        return result
    }

    private fun getOrLoadDict(): LoadedDict? {
        return activeDict ?: run {
            loadForLanguagesSync(
                requestedPrimaryLang,
                requestedLocale,
                requestedSecondaryLangs,
                requestedKey
            )
            activeDict
        }
    }

    private fun containsExactWord(dict: LoadedDict, lower: String): Boolean {
        if (dict.words.binarySearch(lower) >= 0) return true
        val folded = foldAccents(lower)
        return dict.foldedExactIndex.containsKey(folded)
    }

    private fun collectCorrections(
        dict: LoadedDict,
        foldedLower: String,
        allowDist2: Boolean,
        out: MutableList<Pair<String, Int>>,
        limit: Int
    ) {
        val len = foldedLower.length
        val queryMask = asciiCharMask(foldedLower)
        val words = dict.words
        val foldedWords = dict.foldedWords
        val freqs = dict.freqs

        fun scanBucket(firstChar: Char, isPrimaryBucket: Boolean) {
            val range = dict.buckets[firstChar] ?: return
            for (i in range) {
                val fw = foldedWords[i]
                val lenDiff = abs(fw.length - len)
                val maxAllowed = if (allowDist2 && isPrimaryBucket) 2 else 1
                if (lenDiff > maxAllowed) continue

                val candidateMask = asciiCharMask(fw)
                if (Integer.bitCount(queryMask xor candidateMask) > maxAllowed * 2 + 1) continue

                val dist = damerauDistanceAtMost(foldedLower, fw, maxAllowed)
                if (dist == 1) {
                    val bonus = if (fw.length == len) 2800 else 2550
                    insertTopMatch(out, words[i], freqs[i] + bonus, limit)
                } else if (dist == 2 && allowDist2) {
                    insertTopMatch(out, words[i], freqs[i] + 900, limit)
                }
            }
        }

        scanBucket(foldedLower[0], isPrimaryBucket = true)
        if (len >= 2 && foldedLower[1] != foldedLower[0]) {
            // Catches transposed/wrong first letter such as "teh" -> "the", "ehllo" -> "hello"
            scanBucket(foldedLower[1], isPrimaryBucket = false)
        }
    }

    fun interface GlideCandidateConsumer {
        fun onCandidate(word: String, freq: Int)
    }

    fun forEachGlideCandidate(
        firstChar: Char,
        lastChars: CharArray,
        lastCharCount: Int,
        minLen: Int,
        maxLen: Int,
        consumer: GlideCandidateConsumer
    ) {
        val dict = activeDict ?: return
        val range = dict.buckets[firstChar] ?: return
        val words = dict.words
        val freqs = dict.freqs
        for (i in range) {
            val w = words[i]
            val len = w.length
            if (len < minLen || len > maxLen) continue
            val last = w[len - 1]
            var matchLast = false
            for (k in 0 until lastCharCount) {
                if (lastChars[k] == last) {
                    matchLast = true
                    break
                }
            }
            if (matchLast) {
                consumer.onCandidate(w, freqs[i])
            }
        }
    }

    fun hasActiveDict(): Boolean = activeDict != null

    fun ensureActiveLoadedSync() {
        if (activeDict == null) {
            loadForLanguagesSync(
                requestedPrimaryLang,
                requestedLocale,
                requestedSecondaryLangs,
                requestedKey
            )
        }
    }

    fun trimMemory(level: Int) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            activeDict = null
            synchronized(learnedLock) {
                learnedWords.clear()
                learnedLoaded = false
            }
        }
    }

    private fun ensureLearnedLoaded() {
        synchronized(learnedLock) {
            if (learnedLoaded) return
            learnedLoaded = true
            val f = learnedFile()
            if (!f.exists()) return
            try {
                BufferedReader(InputStreamReader(FileInputStream(f), Charsets.UTF_8), 4096).use { br ->
                    var line = br.readLine()
                    while (line != null && learnedWords.size < MAX_LEARNED_WORDS) {
                        val tab = line.indexOf('\t')
                        if (tab > 0) {
                            val w = line.substring(0, tab)
                            val freq = line.substring(tab + 1).toIntOrNull() ?: 20
                            learnedWords[w] = freq
                        }
                        line = br.readLine()
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun persistLearnedLocked() {
        try {
            BufferedWriter(OutputStreamWriter(FileOutputStream(learnedFile()), Charsets.UTF_8), 4096).use { bw ->
                for ((w, f) in learnedWords) {
                    bw.write(w)
                    bw.write('\t'.code)
                    bw.write(f.toString())
                    bw.newLine()
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun insertTopMatch(
        list: MutableList<Pair<String, Int>>,
        word: String,
        score: Int,
        limit: Int
    ) {
        if (list.any { it.first == word }) return
        var pos = list.size
        for (i in list.indices) {
            if (score > list[i].second) {
                pos = i
                break
            }
        }
        if (pos < limit) {
            list.add(pos, word to score)
            if (list.size > limit) list.removeAt(list.lastIndex)
        }
    }

    private fun damerauDistanceAtMost(a: String, b: String, maxDist: Int): Int {
        if (maxDist <= 1) {
            return if (isEditDistanceAtMostOne(a, b)) 1 else maxDist + 1
        }
        val la = a.length
        val lb = b.length
        if (abs(la - lb) > maxDist) return maxDist + 1
        if (la <= 1 || lb <= 1) {
            return if (isEditDistanceAtMostOne(a, b)) 1 else maxDist + 1
        }

        var prevPrev = IntArray(lb + 1)
        var prev = IntArray(lb + 1) { it }
        var curr = IntArray(lb + 1)
        val inf = maxDist + 2

        for (i in 1..la) {
            curr[0] = i
            val from = maxOf(1, i - maxDist)
            val to = minOf(lb, i + maxDist)
            if (from > 1) curr[from - 1] = inf
            var rowMin = curr[0]
            val ai = a[i - 1]
            for (j in from..to) {
                val bj = b[j - 1]
                val cost = if (ai == bj) 0 else 1
                var best = minOf(
                    minOf(prev[j] + 1, curr[j - 1] + 1),
                    prev[j - 1] + cost
                )
                if (i > 1 && j > 1 && ai == b[j - 2] && a[i - 2] == bj) {
                    val trans = prevPrev[j - 2] + 1
                    if (trans < best) best = trans
                }
                curr[j] = best
                if (best < rowMin) rowMin = best
            }
            if (to < lb) curr[to + 1] = inf
            if (rowMin > maxDist) return maxDist + 1
            val tmp = prevPrev
            prevPrev = prev
            prev = curr
            curr = tmp
        }
        val dist = prev[lb]
        return if (dist <= maxDist) dist else maxDist + 1
    }

    private fun asciiCharMask(s: String): Int {
        var mask = 0
        for (i in s.indices) {
            val c = s[i]
            if (c in 'a'..'z') {
                mask = mask or (1 shl (c - 'a'))
            }
        }
        return mask
    }

    private fun foldAccents(s: String): String {
        var allAscii = true
        for (i in s.indices) {
            if (s[i].code >= 128) {
                allAscii = false
                break
            }
        }
        if (allAscii) return s
        val nfd = Normalizer.normalize(s, Normalizer.Form.NFD)
        val sb = StringBuilder(nfd.length)
        for (i in nfd.indices) {
            val ch = nfd[i]
            val type = Character.getType(ch)
            if (type != Character.NON_SPACING_MARK.toInt() &&
                type != Character.COMBINING_SPACING_MARK.toInt()
            ) {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun isEditDistanceAtMostOne(a: String, b: String): Boolean {
        val la = a.length
        val lb = b.length
        if (abs(la - lb) > 1) return false
        var i = 0
        var j = 0
        var edits = 0
        while (i < la && j < lb) {
            if (a[i] == b[j]) {
                i++
                j++
            } else {
                // Check adjacent transposition (e.g. "hte" -> "the", "helo" -> "help")
                if (i + 1 < la && j + 1 < lb && a[i] == b[j + 1] && a[i + 1] == b[j]) {
                    edits++
                    i += 2
                    j += 2
                } else {
                    edits++
                    if (la > lb) i++
                    else if (lb > la) j++
                    else {
                        i++
                        j++
                    }
                }
                if (edits > 1) return false
            }
        }
        if (i < la || j < lb) edits++
        return edits <= 1
    }

    companion object {
        private const val MAX_LEARNED_WORDS = 400
        private const val MAX_BINARY_DICT_BYTES = 4 * 1024 * 1024
        private const val MAX_BINARY_STEPS = 80_000
        private const val MAX_TEXT_LINES = 250_000
        private const val MAX_IMPORT_PARSE_MS = 2_500L
        private const val AOSP_BINARY_MAGIC = -0x643EC502 // 0x9BC13AFE signed int

        @Volatile
        private var instance: WordDictionaryEngine? = null

        fun getInstance(context: Context): WordDictionaryEngine {
            return instance ?: synchronized(this) {
                instance ?: WordDictionaryEngine(context.applicationContext).also {
                    instance = it
                }
            }
        }

        fun normalizeLang(localeTag: String): String {
            val clean = localeTag.trim().lowercase(Locale.ROOT)
            if (clean.isEmpty()) return "en"
            val sep = clean.indexOfAny(charArrayOf('_', '-'))
            val base = if (sep > 0) clean.substring(0, sep) else clean
            return when (base) {
                "in" -> "id" // Android Java legacy code for Indonesian
                "iw" -> "he" // Android Java legacy code for Hebrew
                "ji" -> "yi" // Android Java legacy code for Yiddish
                "no" -> "nb" // Norwegian fallback
                else -> base
            }
        }

        private fun isValidWordChar(c: Char): Boolean {
            if (c.isLetter() || c == '\'' || c == '-') return true
            val type = Character.getType(c)
            return type == Character.NON_SPACING_MARK.toInt()
                || type == Character.COMBINING_SPACING_MARK.toInt()
        }

        fun applyCasePattern(word: String, pattern: String, locale: Locale = Locale.ROOT): String {
            if (pattern.isEmpty() || word.isEmpty()) return word
            val allUpper = pattern.length >= 2 && pattern.all { !it.isLetter() || it.isUpperCase() }
            if (allUpper) return word.uppercase(locale)
            if (pattern[0].isUpperCase()) {
                return word.replaceFirstChar { it.titlecase(locale) }
            }
            return word
        }

        // Compact high-frequency English core vocabulary (~850 everyday words) so suggestions and
        // swipe typing work immediately without bundling megabytes of binary dictionaries.
        private const val CORE_EN_WORDS =
            "the be to of and a in that have i it for not on with he as you do at this but his by from " +
            "they we say her she or an will my one all would there their what so up out if about who " +
            "get which go me when make can like time no just him know take people into year your good " +
            "some could them see other than then now look only come its over think also back after use " +
            "two how our work first well way even new want because any these give day most us are is was " +
            "were been has had did does doing made got came went took saw knew thought found told asked " +
            "felt tried left called kept let put seem help talk turn start show hear play run move live " +
            "believe hold bring happen write provide sit stand lose pay meet include continue set learn " +
            "change lead understand watch follow stop create speak read allow add spend grow open walk " +
            "win offer remember love consider appear buy wait serve die send expect build stay fall cut " +
            "reach kill remain suggest raise pass sell require report decide pull thank thanks please " +
            "hello hi hey bye okay ok yes yeah sure maybe sorry welcome awesome great nice cool amazing " +
            "happy sad angry tired hungry excited bored busy ready late early today tomorrow yesterday " +
            "tonight morning afternoon evening night week month year hour minute second soon later always " +
            "never often sometimes usually already still yet again very really quite pretty too much many " +
            "more most less least few little big small large long short high low fast slow quick hard easy " +
            "hot cold warm cool dark light bright clean dirty quiet loud true false right wrong real " +
            "best better worse worst same different next last every each both another such own same " +
            "here there where why how what when which whom whose whatever whenever wherever whoever " +
            "home house room door window table chair bed kitchen bathroom office school class book page " +
            "paper pen phone laptop screen keyboard mouse app message email text chat call video photo " +
            "picture camera music song game movie film food water coffee tea bread rice meat fish fruit " +
            "apple banana pizza burger cake chocolate milk drink eat sleep wake dream smile laugh cry " +
            "friend friends family mom dad mother father brother sister son daughter baby child kids " +
            "man woman men women boy girl guy person team group world country city town street road car " +
            "bus train plane bike walk drive travel trip vacation hotel map weather sun rain snow wind " +
            "fire star moon sky tree flower dog cat bird money price cost bank card cash pay buy shop " +
            "store order deliver check test checkup update version download upload install delete save " +
            "edit copy paste undo redo select clear search find share send reply forward confirm cancel " +
            "agree awesome awesome brilliant careful celebrate congrats congratulations definitely " +
            "everything everyone everywhere nothing nobody nowhere something someone somewhere anything " +
            "anyone anywhere probably possibly actually basically literally seriously honestly totally " +
            "completely especially finally suddenly recently currently usually normally immediately " +
            "together alone around between among through during before while since until against without " +
            "within across behind beside near above below inside outside forward backward toward towards " +
            "about above across after against along among around at before behind below beneath beside " +
            "between beyond by despite down during except for from in inside into like near of off on " +
            "onto out outside over past since through throughout till to toward under until up upon " +
            "with within without i'm you're he's she's it's we're they're don't doesn't didn't can't " +
            "couldn't won't wouldn't shouldn't isn't aren't wasn't weren't haven't hasn't hadn't i've " +
            "you've we've they've i'll you'll he'll she'll we'll they'll i'd you'd he'd she'd we'd " +
            "they'd what's that's there's here's who's let's able accept access account across act " +
            "action active actual add address admit adopt adult advance advice advise affair affect " +
            "afford afraid after again age agency agent agree ahead aid aim air alarm album alert alike " +
            "alive allow almost alone along already also alter although always amazing among amount " +
            "analyze ancient anger angle angry animal ankle announce annual another answer anxious any " +
            "anybody anymore anyone anything anyway anywhere apart apologize appeal appear apple apply " +
            "appoint approach approve area argue arise arm army around arrange arrest arrive art article " +
            "artist aside ask asleep aspect assess asset assign assist assume assure attach attack " +
            "attempt attend attention attitude attract author auto available average avoid award aware " +
            "away awful baby back background bad bag bake balance ball ban band bank bar bare barely " +
            "barrel base basic basis basket bat bath battery battle beach bean bear beat beautiful " +
            "beauty became because become bed bedroom beer before begin behavior behind belief believe " +
            "bell belong below belt bench bend beneath benefit beside besides best bet better between " +
            "beyond bicycle bid big bike bill billion bind bird birth bit bite black blade blame blank " +
            "blind block blood blow blue board boat body boil bold bomb bond bone bonus book boom boot " +
            "border bore born borrow boss both bother bottle bottom bound bowl box boy brain branch " +
            "brand brave bread break breakfast breath breathe brick bridge brief bright brilliant bring " +
            "broad broke broken brother brown brush budget build building bullet bunch burden burn burst " +
            "bury bus bush business busy but butter button buy buyer by cabin cable cake calculate call " +
            "calm camera camp campaign campus can cancel cancer candidate candle candy cap capable " +
            "capacity capital captain capture car carbon card care career careful carefully carrier carry " +
            "case cash cast cat catch category cause ceiling celebrate cell center central century " +
            "ceremony certain certainly chain chair challenge champion chance change channel chapter " +
            "character charge charity chart chase cheap check cheek cheese chef chemical chest chicken " +
            "chief child childhood chip chocolate choice choose church cigarette circle circumstance " +
            "citizen city civil claim class classic classroom clean clear clearly client climate climb " +
            "clinic clock close closely closer clothes cloud club clue coach coal coast coat code coffee " +
            "coin cold collapse collar collect college color column combine come comfort command comment " +
            "commercial commission commit committee common communicate community company compare compete " +
            "competition complain complete completely complex component compose computer concentrate " +
            "concept concern concert conclude condition conduct conference confidence confident confirm " +
            "conflict confront confuse connect connection conscious consequence consider consist consistent " +
            "constant construct consult consume consumer contact contain container content contest context " +
            "continue contract contrast contribute control controversial convention conversation convert " +
            "convince cook cookie cool cooperate cope copy core corn corner corporate correct cost cotton " +
            "couch could council count counter country county couple courage course court cousin cover " +
            "cow crack craft crash crazy cream create creation creative creature credit crew crime " +
            "criminal crisis criteria critic critical criticism criticize crop cross crowd crucial cruel " +
            "cruise crush cry crystal cultural culture cup curious current currently curtain curve custom " +
            "customer cut cute cycle dad daily damage dance danger dangerous dare dark darkness data " +
            "database date daughter dawn day dead deal dealer dear death debate debt decade decide " +
            "decision deck declare decline decrease deep deeply defeat defend defense deficit define " +
            "definitely definition degree delay deliver delivery demand democracy democrat demonstrate " +
            "deny department depend dependent depending deposit depress depth derive describe description " +
            "desert deserve design designer desire desk desperate despite destroy destruction detail " +
            "detailed detect determine develop developing development device devote dialogue diamond diary " +
            "dictate dictionary die diet differ difference different differently difficult difficulty dig " +
            "digital dimension dining dinner direct direction directly director dirt dirty disagree " +
            "disappear disaster discipline discourse discover discovery discuss discussion disease dish " +
            "disk dismiss display dispute distance distant distinct distribute distribution district " +
            "disturb diverse diversity divide division divorce do doctor document dog dollar domestic " +
            "dominant dominate donate double doubt down downtown dozen draft drag drama dramatic " +
            "dramatically draw drawer drawing dream dress drink drive driver drop drug dry due during " +
            "dust duty each eager ear early earn earth ease easily east eastern easy eat economic " +
            "economics economy edge edition editor educate education educational effect effective " +
            "effectively efficiency efficient effort egg eight either elaborate elbow elder elect " +
            "election electric electricity electronic element elementary eliminate else elsewhere email " +
            "embarrass embrace emerge emergency emotion emotional emphasis emphasize employ employee " +
            "employer employment empty enable encounter encourage end enemy energy enforce engage engine " +
            "engineer engineering enhance enjoy enormous enough ensure enter enterprise entertainment " +
            "enthusiasm entire entirely entitle entrance entry environment environmental episode equal " +
            "equally equation equip equipment equivalent era error escape especially essay essential " +
            "essentially establish establishment estate estimate etc ethics ethnic europe european " +
            "evaluate evaluation even evening event eventually ever every everybody everyday everyone " +
            "everything everywhere evidence evil exact exactly exam examine example exceed excellent " +
            "except exception exchange excite excited exciting exclude excuse execute executive exercise " +
            "exhibit exhibition exist existence existing expand expansion expect expectation expense " +
            "expensive experience experiment expert explain explanation explode explore explosion expose " +
            "exposure express expression extend extension extensive extent external extra extraordinary " +
            "extreme extremely eye fabric face facility fact factor factory faculty fade fail failure " +
            "fair fairly faith fall false familiar family famous fan fancy fantastic far farm farmer " +
            "fashion fast fat fate father fault favor favorite fear feature federal fee feed feel " +
            "feeling fellow female fence festival fetch fever few fiber fiction field fifteen fifth " +
            "fifty fight fighter figure file fill film final finally finance financial find finding fine " +
            "finger finish fire firm first fish fishing fit fitness five fix flag flame flash flat " +
            "flavor flee flesh flight float flood floor flow flower fluid fly focus fold folk follow " +
            "following food foot football for force foreign forest forever forget forgive fork form " +
            "formal format formation former formula forth fortune forward found foundation founder four " +
            "fourth frame framework free freedom freeze french frequency frequent frequently fresh " +
            "friend friendly friendship from front fruit frustrate fuel full fully fun function fund " +
            "fundamental funding funeral funny furniture furthermore future gain galaxy gallery game " +
            "gang gap garage garden garlic gas gate gather gauge gaze gear gender gene general " +
            "generally generate generation generous gentle gently genuine gesture get ghost giant gift " +
            "gifted girl girlfriend give given glad glance glass global glove go goal god gold golden " +
            "golf good government governor grab grace grade gradually graduate grain grand grandfather " +
            "grandmother grant grass grateful grave gray great greatest greatly green greet grocery " +
            "ground group grow growth guarantee guard guess guest guide guideline guilt guilty guitar " +
            "gun guy habit habitat hair half hall hand handful handle hang happen happy hard hardly " +
            "harm hat hate have he head headline headquarters health healthy hear hearing heart heat " +
            "heaven heavily heavy heel height helicopter hell hello help helpful hence her herb here " +
            "heritage hero herself hey hi hide high highlight highly highway hill him himself hip hire " +
            "his historian historic historical history hit hold hole holiday holy home homeless honest " +
            "honey honor hook hope horizon horror horse hospital host hot hotel hour house household " +
            "housing how however huge human humor hundred hungry hunt hunter hurry hurt husband " +
            "hypothesis ice icon idea ideal identify identity ie if ignore ill illegal illness " +
            "illustrate image imagination imagine immediate immediately immigrant immigration impact " +
            "implement implication imply importance important impose impossible impress impression " +
            "impressive improve improvement in incentive incident include including income incorporate " +
            "increase increased increasing increasingly incredible indeed independence independent index " +
            "indicate indication individual industrial industry infant infection inflation influence " +
            "inform information ingredient initial initially initiative injure injury inner innocent " +
            "input inquiry insect insert inside insight insist inspire install instance instead " +
            "institution institutional instruction instructor instrument insurance intellectual " +
            "intelligence intelligent intend intense intensity intention interaction interest interested " +
            "interesting internal international internet interpret interpretation intervention interview " +
            "into introduce introduction invade invasion invest investigate investigation investigator " +
            "investment investor invite involve involved involvement iron island issue it item its " +
            "itself jacket jail jam jar jaw jazz jeans jet jewel job join joint joke journal journey " +
            "joy judge judgment juice jump junior jury just justice justify keep key kick kid kill " +
            "killer killing kind king kingdom kiss kitchen knee knife knock know knowledge lab label " +
            "labor laboratory lack ladder lady lake lamp land landing landscape language lap large " +
            "largely last late later latest latter laugh launch law lawn lawsuit lawyer lay layer lead " +
            "leader leadership leading leaf league lean learn learning least leather leave lecture " +
            "left leg legacy legal legend legislation legitimate lemon length less lesson let letter " +
            "level liberal library license lid lie life lifestyle lifetime lift light like likely limit " +
            "limitation limited line link lion lip liquid list listen listener literally literary " +
            "literature little live living load loan local locate location lock logic logical lone " +
            "long look loop loose lose loss lost lot lots loud love lovely lover low lower loyal luck " +
            "lucky lunch lung machine mad magazine magic mail main mainly maintain maintenance major " +
            "majority make maker makeup male mall man manage management manager manner manufacturer " +
            "manufacturing many map margin mark market marketing marriage married marry mask mass " +
            "massive master match mate material math matter maximum may maybe mayor me meal mean " +
            "meaning meanwhile measure measurement meat mechanism media medical medication medicine " +
            "medium meet meeting member membership memory mental mention menu mere merely mess message " +
            "metal meter method mexican middle might military milk million mind mine mineral minimal " +
            "minimum minister minor minority minute miracle mirror miss missile mission mistake mix " +
            "mixture mode model moderate modern modest modify mom moment money monitor month mood moon " +
            "moral more moreover morning mortgage most mostly mother motion motivate motivation motor " +
            "mount mountain mouse mouth move movement movie mr mrs ms much multiple murder muscle museum " +
            "music musical musician must mutual my myself mystery myth nail naked name narrative narrow " +
            "nation national native natural naturally nature near nearby nearly neat necessarily " +
            "necessary neck need negative negotiate neighbor neighborhood neither nerve nervous net " +
            "network never nevertheless new newly news newspaper next nice night nine no nobody nod " +
            "noise nominate nomination none nonetheless noon nor normal normally north northern nose " +
            "not note nothing notice notion novel now nowhere nuclear number numerous nurse nut " +
            "object objective obligation observation observe observer obtain obvious obviously occasion " +
            "occasionally occupation occupy occur ocean odd odds of off offend offense offensive offer " +
            "office officer official often oh oil ok okay old olympic on once one ongoing onion online " +
            "only onto open opening operate operating operation operator opinion opponent opportunity " +
            "oppose opposite opposition option or orange orbit order ordinary organic organization " +
            "organize orientation origin original originally other others otherwise ought our ourselves " +
            "out outcome outside oven over overall overcome overlook owe own owner pace pack package " +
            "page pain painful paint painter painting pair pale palm pan panel panic pant paper parent " +
            "park parking part participant participate participation particular particularly partly " +
            "partner partnership party pass passage passenger passion past pat patch path patient " +
            "pattern pause pay payment peace peak peer penalty people pepper per perceive percentage " +
            "perception perfect perfectly perform performance perhaps period permanent permission permit " +
            "person personal personality personally personnel perspective persuade pet phase phenomenon " +
            "philosophy phone photo photograph photographer phrase physical physically physician piano " +
            "pick picture pie piece pig pile pill pilot pin pine pink pipe pitch place plan plane " +
            "planet planning plant plastic plate platform play player please pleasure plenty plot plus " +
            "pocket poem poet poetry point pole police policy political politically politician politics " +
            "poll pollution pool poor pop popular population porch port portion portrait portray pose " +
            "position positive possess possibility possible possibly post pot potato potential " +
            "potentially pound pour poverty powder power powerful practical practice pray prayer " +
            "precisely predict prefer preference pregnancy pregnant preparation prepare prescription " +
            "presence present presentation preserve president presidential press pressure pretend " +
            "pretty prevent previous previously price pride priest primarily primary prime principal " +
            "principle print prior priority prison prisoner privacy private probably problem procedure " +
            "proceed process produce producer product production profession professional professor " +
            "profile profit program progress project prominent promise promote prompt proof proper " +
            "properly property proportion proposal propose proposed prosecutor prospect protect " +
            "protection protein protest proud prove provide provider province provision psychological " +
            "psychologist psychology public publication publicly publish publisher pull punishment " +
            "purchase pure purpose pursue push put qualify quality quarter quarterback question quick " +
            "quickly quiet quietly quit quite quote race racial radical radio rail rain raise range " +
            "rank rapid rapidly rare rarely rate rather rating ratio raw reach react reaction read " +
            "reader reading ready real reality realize really reason reasonable recall receive recent " +
            "recently recipe recognition recognize recommend recommendation record recording recover " +
            "recovery recruit red reduce reduction refer reference reflect reflection reform refugee " +
            "refuse regard regarding regardless regime region regional register regular regularly " +
            "regulate regulation reinforce reject relate relation relationship relative relatively " +
            "relax release relevant relief religion religious rely remain remaining remark remarkable " +
            "remember remind remote remove repeat repeatedly replace reply report reporter represent " +
            "representation representative republican reputation request require requirement research " +
            "researcher resemble reservation resident resist resistance resolution resolve resort " +
            "resource respect respond respondent response responsibility responsible rest restaurant " +
            "restore restriction result retain retire retirement return reveal revenue review " +
            "revolution rhythm rice rich rid ride rifle right ring rise risk river road rock role " +
            "roll romantic roof room root rope rose rough roughly round route routine row rub rubber " +
            "ruin rule run running rural rush russian sacred sad safe safety sail sake salad salary " +
            "sale sales salt same sample sanction sand sandwich satellite satisfaction satisfy sauce " +
            "save saving say scale scandal scared scenario scene schedule scheme scholar scholarship " +
            "school science scientific scientist scope score scream screen script sea search season " +
            "seat second secret secretary section sector secure security see seed seek seem segment " +
            "seize select selection self sell senate senator send senior sense sensitive sentence " +
            "separate sequence series serious seriously serve service session set setting settle " +
            "settlement seven several severe sex sexual shade shadow shake shall shape share sharp " +
            "she sheet shelf shell shelter shift shine ship shirt shit shock shoe shoot shooting shop " +
            "shopping shore short shortly shot should shoulder shout show shower shrug shut sick side " +
            "sigh sight sign signal significance significant significantly silence silent silk silly " +
            "silver similar similarly simple simply sin since sing singer single sink sir sister sit " +
            "site situation six size ski skill skin sky slave sleep slice slide slight slightly slip " +
            "slow slowly small smart smell smile smoke smooth snap snow so soap soccer social society " +
            "soft software soil solar soldier solid solution solve some somebody somehow someone " +
            "something sometimes somewhat somewhere son song soon sophisticated sorry sort soul sound " +
            "soup source south southern space spanish speak speaker special specialist species specific " +
            "specifically speech speed spend spending spin spirit spiritual split spoke spokesman sport " +
            "spot spread spring square squeeze stability stable staff stage stair stake stand standard " +
            "standing star stare start state statement station statistics status stay steady steal steam " +
            "steel steep steer stem step stick stiff still stir stock stomach stone stop storage store " +
            "storm story straight strange stranger strategic strategy stream street strength strengthen " +
            "stress stretch strike string strip stroke strong strongly structure struggle student " +
            "studio study stuff stupid style subject submit subsequent substance substantial succeed " +
            "success successful successfully such sudden suddenly sue suffer sufficient sugar suggest " +
            "suggestion suicide suit summer summit sun super supply support supporter suppose supposed " +
            "supreme sure surely surface surgery surprise surprised surprising surprisingly surround " +
            "survey survival survive survivor suspect sustain swear sweep sweet swim swing switch " +
            "symbol symptom system table tablespoon tactic tail take tale talent talk tall tank tap " +
            "tape target task taste tax taxi tea teach teacher teaching team tear teaspoon technical " +
            "technique technology teen teenager telephone telescope television tell temperature temporary " +
            "ten tend tendency tennis tent term terms terrible territory terror terrorism terrorist test " +
            "testify testimony testing text than thank thanks that the theater their them theme " +
            "themselves then theory therapy there therefore these they thick thin thing think thinking " +
            "third thirty this those though thought thousand threat threaten three throat through " +
            "throughout throw thus ticket tie tight time tiny tip tire tired tissue title to tobacco " +
            "today toe together tomato tomorrow tone tongue tonight too tool tooth top topic toss " +
            "total totally touch tough tour tourist tournament toward towards tower town toy trace " +
            "track trade tradition traditional traffic tragedy trail train training transfer transform " +
            "transformation transition translate transportation trap trash travel treat treatment " +
            "treaty tree tremendous trend trial tribe trick trip troop trouble truck true truly trust " +
            "truth try tube tunnel turn tv twelve twenty twice twin two type typical typically ugly " +
            "ultimate ultimately unable uncle under undergo understand understanding unfortunately " +
            "uniform union unique unit united universal universe university unknown unless unlike " +
            "unlikely until unusual up upon upper urban urge us use used useful user usual usually " +
            "utility vacation valley valuable value variable variation variety various vary vast " +
            "vegetable vehicle venture version versus very vessel veteran via victim victory video " +
            "view viewer village violate violation violence violent virtually virtue virus visible " +
            "vision visit visitor visual vital voice volume volunteer vote voter vs vulnerable wage " +
            "wait wake walk wall wander want war warm warn warning wash waste watch water wave way we " +
            "weak wealth wealthy weapon wear weather wedding week weekend weekly weigh weight welcome " +
            "welfare well west western wet what whatever wheel when whenever where whereas whether " +
            "which while whisper white who whoever whole whom whose why wide widely widespread wife " +
            "wild will willing win wind window wine wing winner winter wipe wire wisdom wise wish with " +
            "withdraw within without witness woman wonder wonderful wood wooden word work worker " +
            "working works workshop world worried worry worth would wound wrap write writer writing " +
            "wrong yard yeah year yell yellow yes yesterday yet yield you young your yours yourself " +
            "youth zone"

        private const val CORE_ES_WORDS =
            "de la que el en y a los se del las por un para con no una su al lo como más pero sus le ya " +
            "o este sí porque esta entre cuando muy sin sobre también me hasta hay donde quien desde todo " +
            "nos durante todos uno les ni contra otros ese eso ante ellos e esto mí antes algunos qué unos " +
            "yo otro otras otra él tanto esa estos mucho quienes nada muchos cual poco ella estar estas " +
            "hola gracias buenos días buenas tardes noches adiós por favor perdón disculpa bien mal sí claro " +
            "casa trabajo tiempo vida día año mundo hombre mujer niño amigo familia agua comida café pan " +
            "tiempo ahora hoy mañana ayer siempre nunca aquí allí luego después antes bien mejor peor " +
            "hacer decir ir ver dar saber querer llegar pasar deber poner parecer quedar creer hablar " +
            "llevar dejar seguir encontrar llamar venir pensar salir volver tomar conocer vivir sentir " +
            "tener hacer poder ser estar haber ir ver dar saber querer llegar pasar deber poner"

        private const val CORE_FR_WORDS =
            "de la le et les des en un du une que est pour qui dans ce il pas sur plus par avec ne se " +
            "son au tout mais ou comme on nous vous ils elle cette bien faire dire aller voir savoir " +
            "pouvoir vouloir falloir devoir venir prendre donner trouver parler mettre aimer passer croire " +
            "bonjour merci salut oui non pardon désolé d'accord matin soir nuit aujourd'hui demain hier " +
            "toujours jamais maintenant bientôt maison travail ami famille temps jour année vie monde eau " +
            "pain café repas téléphone message photo musique livre ville rue voiture train avion bon " +
            "grand petit nouveau beau très beaucoup trop peu encore déjà ici là pourquoi comment quand"

        private const val CORE_DE_WORDS =
            "der die und in den von zu das mit sich des auf für ist im dem nicht ein eine als auch es " +
            "an werden aus er hat dass sie nach wird bei einer um am sind noch wie einem über einen so " +
            "zum war haben nur oder aber vor zur bis mehr durch man sein wurde sei pro ihr ihre alle " +
            "hallo danke bitte ja nein entschuldigung guten morgen tag abend nacht heute morgen gestern " +
            "immer nie jetzt bald gleich gut schlecht groß klein neu alt viel wenig sehr schon wieder " +
            "haus arbeit freund familie zeit jahr welt wasser essen kaffee brot handy nachricht foto " +
            "machen sagen gehen sehen kommen geben wissen wollen müssen können sollen dürfen mögen"

        private const val CORE_ID_WORDS =
            "yang di dan itu dengan untuk tidak ini dari dalam akan pada juga saya kamu kita mereka " +
            "dia ada bisa dapat harus mau ingin sudah belum lagi masih sangat paling lebih kurang banyak " +
            "sedikit semua beberapa setiap atau tetapi karena jika kalau agar supaya sehingga ketika saat " +
            "halo hai terima kasih maaf permisi tolong ya tidak oke baik buruk besar kecil baru lama " +
            "pagi siang sore malam hari minggu bulan tahun sekarang nanti besok kemarin selalu pernah " +
            "rumah kerja sekolah teman keluarga makan minum air kopi nasi roti jalan mobil motor pesan " +
            "buat lihat dengar tahu pikir rasa ambil beri datang pergi pulang tidur bangun baca tulis"

        private const val CORE_MS_WORDS =
            "yang dan di ke dari untuk dengan pada adalah ini itu tidak ada akan telah sudah masih lagi " +
            "juga saya awak kamu kita mereka dia boleh mahu hendak mesti perlu sangat paling lebih kurang " +
            "semua setiap atau tetapi kerana jika bila apabila semasa selepas sebelum antara tentang " +
            "hai helo terima kasih maaf tolong ya tidak baik elok besar kecil baru lama pagi petang malam " +
            "hari minggu bulan tahun sekarang nanti esok semalam selalu pernah rumah kerja sekolah kawan " +
            "keluarga makan minum air kopi nasi jalan kereta mesej gambar buat lihat dengar tahu ambil"

        private const val CORE_PT_WORDS =
            "de a o que e do da em um para é com não uma os no se na por mais as dos como mas foi ao " +
            "ele das tem à seu sua ou ser quando muito há nos já está eu também só pelo pela até isso " +
            "olá obrigado obrigada bom dia boa tarde noite tchau sim não desculpa por favor tudo bem " +
            "casa trabalho tempo vida dia ano mundo amigo família água comida café pão hoje amanhã ontem " +
            "sempre nunca agora depois antes grande pequeno novo bom melhor fazer dizer ir ver dar saber"

        private const val CORE_IT_WORDS =
            "di e il la che in a un per è non una sono con si mi ti lo li le ma come più da al del " +
            "dei delle degli nel nella su sul sulla tra fra questo questa quello quella tutto tutti " +
            "ciao grazie prego scusa buongiorno buonasera buonanotte arrivederci sì no va bene ottimo " +
            "casa lavoro tempo vita giorno anno mondo amico famiglia acqua cibo caffè pane oggi domani " +
            "ieri sempre nunca mai adesso prima dopo grande piccolo nuovo buono fare dire andare vedere"

        private const val CORE_NL_WORDS =
            "de en van ik te dat die in een hij het niet zijn is was op aan met als voor had er maar " +
            "om hem dan zou of wat mijn men dit zo door over ze zich bij ook tot je mij uit der daar " +
            "hallo dank je bedankt alsjeblieft sorry goedemorgen goedemiddag goedenavond tot ziens ja nee " +
            "huis werk tijd leven dag jaar wereld vriend familie water eten koffie brood vandaag morgen " +
            "gisteren altijd nooit nu straks later groot klein nieuw goed beter maken zeggen gaan zien"

        private const val CORE_TR_WORDS =
            "bir ve bu da de için ile ne o ben sen biz siz onlar var yok çok daha en ama fakat veya " +
            "gibi kadar için göre sonra önce şimdi hemen yarın dün bugün her hiç bazen hep evet hayır " +
            "merhaba selam teşekkürler sağ ol lütfen özür dilerim günaydın iyi akşamlar iyi geceler " +
            "ev iş zaman hayat gün yıl dünya arkadaş aile su yemek kahve ekmek telefon mesaj fotoğraf " +
            "yapmak söylemek gitmek gelmek görmek bilmek istemek almak vermek sevmek güzel iyi büyük küçük"

        private const val CORE_PL_WORDS =
            "i w na z do nie się o to że jest jak co za od po ale czy już tak tylko jeszcze bardzo " +
            "cześć dzień dobry dobry wieczór dobranoc dziękuję proszę przepraszam tak nie dobrze źle " +
            "dom praca czas życie dzień rok świat przyjaciel rodzina woda jedzenie kawa chleb dzisiaj " +
            "jutro wczoraj zawsze nigdy teraz potem wcześniej duży mały nowy dobry zrobić powiedzieć iść"

        private const val CORE_VI_WORDS =
            "và là của có không được cho trong với này đó một những các đã đang sẽ rất quá lắm " +
            "xin chào cảm ơn xin lỗi làm ơn vâng dạ không tốt xấu lớn nhỏ mới cũ hôm nay ngày mai " +
            "hôm qua luôn không bao giờ bây giờ sau trước nhà việc làm bạn gia đình nước ăn uống cà phê"

        private const val CORE_RU_WORDS =
            "и в не на я что тот быть с а весь это как она по но они к у ты из мы за вы так же от " +
            "привет здравствуйте спасибо пожалуйста извините хорошо плохо да нет сегодня завтра вчера " +
            "всегда никогда сейчас потом дом работа время жизнь день год мир друг семья вода еда кофе"

        private const val CORE_AR_WORDS =
            "في من على إلى أن هذا هذه مع لا ما هو هي نحن هم كان عن أو ثم كل بعض غير بين عند منذ " +
            "مرحبا أهلا شكرا عفوا من فضلك نعم لا جيد ممتاز اليوم غدا أمس دائما أبدا الآن بعد قبل " +
            "بيت عمل وقت حياة يوم سنة عالم صديق عائلة ماء طعام قهوة هاتف رسالة"

        private const val CORE_HI_WORDS =
            "है हैं में की के को का से और पर यह वह नहीं एक भी तो ही कि जो आप हम मैं तुम वे था थी थे " +
            "नमस्ते धन्यवाद कृपया माफ कीजिए हाँ नहीं अच्छा ठीक बहुत आज कल अभी हमेशा कभी घर काम समय " +
            "दिन साल दुनिया दोस्त परिवार पानी खाना चाय फोन संदेश"

        private val CORE_WORD_MAP: Map<String, String> = mapOf(
            "en" to CORE_EN_WORDS,
            "es" to CORE_ES_WORDS,
            "fr" to CORE_FR_WORDS,
            "de" to CORE_DE_WORDS,
            "id" to CORE_ID_WORDS,
            "ms" to CORE_MS_WORDS,
            "pt" to CORE_PT_WORDS,
            "it" to CORE_IT_WORDS,
            "nl" to CORE_NL_WORDS,
            "tr" to CORE_TR_WORDS,
            "pl" to CORE_PL_WORDS,
            "vi" to CORE_VI_WORDS,
            "ru" to CORE_RU_WORDS,
            "ar" to CORE_AR_WORDS,
            "hi" to CORE_HI_WORDS
        )
    }
}
