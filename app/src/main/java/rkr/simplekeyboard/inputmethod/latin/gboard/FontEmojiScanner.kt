package rkr.simplekeyboard.inputmethod.latin.gboard

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.fonts.SystemFonts
import android.os.Build
import androidx.core.graphics.PaintCompat
import java.io.File
import java.io.RandomAccessFile

/**
 * Memory-frugal SFNT (`cmap` + `GSUB`) parser that discovers emojis directly from the
 * active emoji font files installed on the device instead of relying on OS Unicode tables.
 * Uses RandomAccessFile with strict bounds checks so large color emoji fonts never bloat RAM.
 */
object FontEmojiScanner {

    private const val TAG_CMAP = 0x636D6170 // 'cmap'
    private const val TAG_GSUB = 0x47535542 // 'GSUB'
    private const val TAG_TTCF = 0x74746366 // 'ttcf'

    private const val MAX_FONT_FILES = 3
    private const val MAX_GSUB_LOOKUPS = 512
    private const val MAX_LIGATURES_PER_SET = 2048
    private const val MAX_DISCOVERED_SYMBOLS = 4500

    private val FALLBACK_FONT_PATHS = arrayOf(
        "/system/fonts/NotoColorEmoji.ttf",
        "/system/fonts/NotoColorEmojiFlags.ttf",
        "/product/fonts/NotoColorEmoji.ttf",
        "/system_ext/fonts/NotoColorEmoji.ttf",
        "/vendor/fonts/NotoColorEmoji.ttf",
        "/data/system/theme/fonts/NotoColorEmoji.ttf"
    )

    private data class FontSymbols(
        val singles: LinkedHashSet<Int>,
        val sequences: LinkedHashSet<String>
    )

    fun buildFontAwareCategories(baseCategories: List<EmojiCategory>): List<EmojiCategory> {
        val paint = Paint().apply {
            typeface = Typeface.DEFAULT
        }
        val fontFiles = findEmojiFontFiles()
        val fontDiscovered = collectSymbolsFromFonts(fontFiles)

        val seenKeys = HashSet<String>(2048)
        val resultCategories = ArrayList<EmojiCategory>(baseCategories.size)
        val bucketLists = HashMap<String, MutableList<EmojiEntry>>(baseCategories.size)

        for (cat in baseCategories) {
            if (cat.id == "kaomoji") {
                resultCategories.add(cat)
                continue
            }
            val list = ArrayList<EmojiEntry>(cat.items.size)
            for (entry in cat.items) {
                if (isGlyphSupported(paint, entry.symbol, fontDiscovered)) {
                    val key = dedupeKey(entry.symbol)
                    if (seenKeys.add(key)) {
                        list.add(entry)
                    }
                }
            }
            bucketLists[cat.id] = list
            resultCategories.add(cat.copy(items = list))
        }

        // Append newly discovered emojis from the active emoji font (e.g., newer Unicode/Magisk font)
        if (fontDiscovered != null) {
            for (cp in fontDiscovered.singles) {
                if (!isSingleDisplayableEmoji(cp)) continue
                val sym = String(Character.toChars(cp))
                val key = dedupeKey(sym)
                if (seenKeys.contains(key)) continue
                val renderable = resolveRenderableSymbol(paint, sym) ?: continue
                if (seenKeys.add(dedupeKey(renderable))) {
                    val catId = classifyCodePoint(cp)
                    bucketLists[catId]?.add(EmojiEntry(renderable, ""))
                }
            }

            for (seq in fontDiscovered.sequences) {
                val key = dedupeKey(seq)
                if (seenKeys.contains(key)) continue
                if (!PaintCompat.hasGlyph(paint, seq)) continue
                if (seenKeys.add(key)) {
                    val firstCp = seq.codePointAt(0)
                    val catId = classifySequence(seq, firstCp)
                    bucketLists[catId]?.add(EmojiEntry(seq, ""))
                }
            }
        }

        return resultCategories.filter { it.items.isNotEmpty() }
    }

    private fun isGlyphSupported(
        paint: Paint,
        symbol: String,
        fontSymbols: FontSymbols?
    ): Boolean {
        if (PaintCompat.hasGlyph(paint, symbol)) return true
        if (fontSymbols != null) {
            val cps = symbol.codePoints().toArray()
            if (cps.size == 1 && fontSymbols.singles.contains(cps[0])) return true
            val bare = stripVariationSelectors(symbol)
            if (bare != symbol && PaintCompat.hasGlyph(paint, bare)) return true
            if (fontSymbols.sequences.contains(symbol) || fontSymbols.sequences.contains(bare)) {
                return true
            }
        }
        return false
    }

    private fun resolveRenderableSymbol(paint: Paint, sym: String): String? {
        if (PaintCompat.hasGlyph(paint, sym)) return sym
        val withVs = "$sym\uFE0F"
        if (PaintCompat.hasGlyph(paint, withVs)) return withVs
        return null
    }

    private fun dedupeKey(symbol: String): String = stripVariationSelectors(symbol)

    private fun stripVariationSelectors(s: String): String {
        if (s.indexOf('\uFE0F') < 0 && s.indexOf('\uFE0E') < 0) return s
        val sb = StringBuilder(s.length)
        for (ch in s) {
            if (ch != '\uFE0F' && ch != '\uFE0E') sb.append(ch)
        }
        return sb.toString()
    }

    private fun findEmojiFontFiles(): List<File> {
        val candidates = LinkedHashMap<String, File>(6)

        fun addCandidate(f: File?) {
            if (f == null || !f.isFile || !f.canRead() || f.length() < 1024L) return
            val path = try {
                f.canonicalPath
            } catch (_: Exception) {
                f.absolutePath
            }
            candidates.putIfAbsent(path, f)
        }

        // Android 12+ updatable emoji font directory (Google Play System Updates)
        val dataFontsDir = File("/data/fonts/files")
        if (dataFontsDir.isDirectory) {
            dataFontsDir.listFiles()
                ?.filter {
                    val n = it.name.lowercase()
                    it.isFile && n.contains("emoji") && (n.endsWith(".ttf") || n.endsWith(".otf") || n.endsWith(".ttc"))
                }
                ?.sortedByDescending { it.lastModified() }
                ?.forEach { addCandidate(it) }
        }

        // SystemFonts API (API 29+) reflects the active system/updatable/Magisk font files
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                for (font in SystemFonts.getAvailableFonts()) {
                    val file = font.file ?: continue
                    val name = file.name.lowercase()
                    if (name.contains("emoji")) {
                        addCandidate(file)
                    }
                }
            } catch (_: Throwable) {
            }
        }

        for (path in FALLBACK_FONT_PATHS) {
            addCandidate(File(path))
        }

        return candidates.values.take(MAX_FONT_FILES)
    }

    private fun collectSymbolsFromFonts(files: List<File>): FontSymbols? {
        if (files.isEmpty()) return null
        val singles = LinkedHashSet<Int>(2048)
        val sequences = LinkedHashSet<String>(1536)
        var parsedAny = false

        for (file in files) {
            try {
                parseFontFile(file, singles, sequences)
                parsedAny = true
            } catch (_: Throwable) {
            }
        }
        return if (parsedAny) FontSymbols(singles, sequences) else null
    }

    private fun parseFontFile(
        file: File,
        outSingles: MutableSet<Int>,
        outSequences: MutableSet<String>
    ) {
        RandomAccessFile(file, "r").use { raf ->
            val fileLen = raf.length()
            if (fileLen < 12L) return

            raf.seek(0L)
            val tagOrVersion = raf.readInt()
            val sfntOffset: Long = if (tagOrVersion == TAG_TTCF) {
                // TrueType Collection header: tag(4), version(4), numFonts(4), offset[0](4)
                if (fileLen < 16L) return
                raf.seek(8L)
                val numFonts = raf.readInt()
                if (numFonts <= 0) return
                readUnsignedInt(raf)
            } else {
                0L
            }

            if (sfntOffset + 12L > fileLen) return
            raf.seek(sfntOffset + 4L)
            val numTables = raf.readUnsignedShort().coerceAtMost(128)
            val dirStart = sfntOffset + 12L
            if (dirStart + numTables * 16L > fileLen) return

            var cmapOffset = -1L
            var cmapLen = 0L
            var gsubOffset = -1L
            var gsubLen = 0L

            raf.seek(dirStart)
            for (i in 0 until numTables) {
                val tag = raf.readInt()
                raf.readInt() // checksum
                val offset = readUnsignedInt(raf)
                val length = readUnsignedInt(raf)
                if (offset + length <= fileLen) {
                    if (tag == TAG_CMAP) {
                        cmapOffset = offset
                        cmapLen = length
                    } else if (tag == TAG_GSUB) {
                        gsubOffset = offset
                        gsubLen = length
                    }
                }
            }

            if (cmapOffset < 0L || cmapLen < 4L) return

            val gidToCodePoint = HashMap<Int, Int>(2048)
            parseCmap(raf, cmapOffset, cmapOffset + cmapLen, gidToCodePoint, outSingles)

            if (gsubOffset >= 0L && gsubLen >= 10L && gidToCodePoint.isNotEmpty()) {
                parseGsubLigatures(
                    raf = raf,
                    gsubOffset = gsubOffset,
                    gsubEnd = gsubOffset + gsubLen,
                    gidToCodePoint = gidToCodePoint,
                    outSequences = outSequences
                )
            }
        }
    }

    private fun parseCmap(
        raf: RandomAccessFile,
        cmapStart: Long,
        cmapEnd: Long,
        gidToCodePoint: HashMap<Int, Int>,
        outSingles: MutableSet<Int>
    ) {
        raf.seek(cmapStart + 2L)
        val numSubtables = raf.readUnsignedShort().coerceAtMost(64)
        var bestSubtableOffset = -1L
        var bestPriority = -1

        for (i in 0 until numSubtables) {
            if (raf.filePointer + 8L > cmapEnd) break
            val platformId = raf.readUnsignedShort()
            val encodingId = raf.readUnsignedShort()
            val relOffset = readUnsignedInt(raf)
            val subOffset = cmapStart + relOffset
            if (subOffset + 4L > cmapEnd) continue

            val priority = when {
                platformId == 3 && encodingId == 10 -> 4
                platformId == 0 && (encodingId == 4 || encodingId == 3) -> 3
                platformId == 3 && encodingId == 1 -> 2
                platformId == 0 -> 1
                else -> 0
            }
            if (priority > bestPriority) {
                val savedPos = raf.filePointer
                raf.seek(subOffset)
                val format = raf.readUnsignedShort()
                raf.seek(savedPos)
                if (format == 12 || format == 4) {
                    bestPriority = priority
                    bestSubtableOffset = subOffset
                }
            }
        }

        if (bestSubtableOffset < 0L) return
        raf.seek(bestSubtableOffset)
        val format = raf.readUnsignedShort()
        if (format == 12) {
            parseCmapFormat12(raf, bestSubtableOffset, cmapEnd, gidToCodePoint, outSingles)
        } else if (format == 4) {
            parseCmapFormat4(raf, bestSubtableOffset, cmapEnd, gidToCodePoint, outSingles)
        }
    }

    private fun parseCmapFormat12(
        raf: RandomAccessFile,
        subStart: Long,
        cmapEnd: Long,
        gidToCodePoint: HashMap<Int, Int>,
        outSingles: MutableSet<Int>
    ) {
        if (subStart + 16L > cmapEnd) return
        raf.seek(subStart + 12L)
        val numGroups = readUnsignedInt(raf).coerceAtMost(32768L).toInt()
        for (i in 0 until numGroups) {
            if (raf.filePointer + 12L > cmapEnd) break
            val startCp = readUnsignedInt(raf).toInt()
            val endCp = readUnsignedInt(raf).toInt()
            val startGid = readUnsignedInt(raf).toInt()
            val count = (endCp - startCp + 1).coerceAtMost(4096)
            for (k in 0 until count) {
                val cp = startCp + k
                val gid = startGid + k
                recordCmapMapping(cp, gid, gidToCodePoint, outSingles)
            }
        }
    }

    private fun parseCmapFormat4(
        raf: RandomAccessFile,
        subStart: Long,
        cmapEnd: Long,
        gidToCodePoint: HashMap<Int, Int>,
        outSingles: MutableSet<Int>
    ) {
        if (subStart + 14L > cmapEnd) return
        raf.seek(subStart + 6L)
        val segCountX2 = raf.readUnsignedShort()
        val segCount = (segCountX2 / 2).coerceAtMost(4096)
        val endCountPos = subStart + 14L
        val startCountPos = endCountPos + segCount * 2L + 2L
        val idDeltaPos = startCountPos + segCount * 2L
        val idRangeOffsetPos = idDeltaPos + segCount * 2L
        if (idRangeOffsetPos + segCount * 2L > cmapEnd) return

        val endCodes = IntArray(segCount)
        val startCodes = IntArray(segCount)
        val idDeltas = IntArray(segCount)
        val idRangeOffsets = IntArray(segCount)

        raf.seek(endCountPos)
        for (i in 0 until segCount) endCodes[i] = raf.readUnsignedShort()
        raf.seek(startCountPos)
        for (i in 0 until segCount) startCodes[i] = raf.readUnsignedShort()
        raf.seek(idDeltaPos)
        for (i in 0 until segCount) idDeltas[i] = raf.readShort().toInt()
        raf.seek(idRangeOffsetPos)
        for (i in 0 until segCount) idRangeOffsets[i] = raf.readUnsignedShort()

        for (i in 0 until segCount) {
            val start = startCodes[i]
            val end = endCodes[i]
            if (start == 0xFFFF && end == 0xFFFF) continue
            val count = (end - start + 1).coerceAtMost(2048)
            for (k in 0 until count) {
                val cp = start + k
                val gid = if (idRangeOffsets[i] == 0) {
                    (cp + idDeltas[i]) and 0xFFFF
                } else {
                    val glyphAddr = idRangeOffsetPos + i * 2L + idRangeOffsets[i] + (cp - start) * 2L
                    if (glyphAddr + 2L <= cmapEnd) {
                        raf.seek(glyphAddr)
                        val rawGid = raf.readUnsignedShort()
                        if (rawGid == 0) 0 else (rawGid + idDeltas[i]) and 0xFFFF
                    } else 0
                }
                if (gid != 0) {
                    recordCmapMapping(cp, gid, gidToCodePoint, outSingles)
                }
            }
        }
    }

    private fun recordCmapMapping(
        cp: Int,
        gid: Int,
        gidToCodePoint: HashMap<Int, Int>,
        outSingles: MutableSet<Int>
    ) {
        if (cp < 0 || cp > 0x10FFFF || gid <= 0) return
        if (!gidToCodePoint.containsKey(gid)) {
            gidToCodePoint[gid] = cp
        }
        if (isSingleDisplayableEmoji(cp) && outSingles.size < MAX_DISCOVERED_SYMBOLS) {
            outSingles.add(cp)
        }
    }

    private fun parseGsubLigatures(
        raf: RandomAccessFile,
        gsubOffset: Long,
        gsubEnd: Long,
        gidToCodePoint: HashMap<Int, Int>,
        outSequences: MutableSet<String>
    ) {
        if (gsubOffset + 10L > gsubEnd) return
        raf.seek(gsubOffset + 8L)
        val lookupListRel = raf.readUnsignedShort()
        val lookupListOffset = gsubOffset + lookupListRel
        if (lookupListOffset + 2L > gsubEnd) return

        raf.seek(lookupListOffset)
        val lookupCount = raf.readUnsignedShort().coerceAtMost(MAX_GSUB_LOOKUPS)
        if (lookupListOffset + 2L + lookupCount * 2L > gsubEnd) return

        val lookupOffsets = LongArray(lookupCount)
        for (i in 0 until lookupCount) {
            lookupOffsets[i] = lookupListOffset + raf.readUnsignedShort()
        }

        for (lookupOffset in lookupOffsets) {
            if (outSequences.size >= MAX_DISCOVERED_SYMBOLS) break
            if (lookupOffset + 6L > gsubEnd) continue
            raf.seek(lookupOffset)
            val lookupType = raf.readUnsignedShort()
            raf.readUnsignedShort() // lookupFlag
            val subTableCount = raf.readUnsignedShort().coerceAtMost(128)
            if (lookupType != 4 && lookupType != 7) continue
            if (lookupOffset + 6L + subTableCount * 2L > gsubEnd) continue

            val subTableOffsets = LongArray(subTableCount)
            for (s in 0 until subTableCount) {
                subTableOffsets[s] = lookupOffset + raf.readUnsignedShort()
            }

            for (rawSubOffset in subTableOffsets) {
                if (outSequences.size >= MAX_DISCOVERED_SYMBOLS) break
                val subOffset = if (lookupType == 7) {
                    if (rawSubOffset + 8L > gsubEnd) continue
                    raf.seek(rawSubOffset)
                    val extFormat = raf.readUnsignedShort()
                    val extType = raf.readUnsignedShort()
                    val extRel = readUnsignedInt(raf)
                    if (extFormat != 1 || extType != 4) continue
                    rawSubOffset + extRel
                } else {
                    rawSubOffset
                }

                parseLigatureSubstFormat1(raf, subOffset, gsubEnd, gidToCodePoint, outSequences)
            }
        }
    }

    private fun parseLigatureSubstFormat1(
        raf: RandomAccessFile,
        subOffset: Long,
        gsubEnd: Long,
        gidToCodePoint: HashMap<Int, Int>,
        outSequences: MutableSet<String>
    ) {
        if (subOffset + 6L > gsubEnd) return
        raf.seek(subOffset)
        val substFormat = raf.readUnsignedShort()
        if (substFormat != 1) return
        val coverageRel = raf.readUnsignedShort()
        val ligSetCount = raf.readUnsignedShort().coerceAtMost(4096)
        if (subOffset + 6L + ligSetCount * 2L > gsubEnd) return

        val ligSetOffsets = LongArray(ligSetCount)
        for (i in 0 until ligSetCount) {
            ligSetOffsets[i] = subOffset + raf.readUnsignedShort()
        }

        val coverageGlyphs = readCoverageGlyphs(raf, subOffset + coverageRel, gsubEnd) ?: return
        val count = minOf(coverageGlyphs.size, ligSetOffsets.size)

        for (i in 0 until count) {
            if (outSequences.size >= MAX_DISCOVERED_SYMBOLS) break
            val firstCp = gidToCodePoint[coverageGlyphs[i]] ?: continue
            val ligSetOffset = ligSetOffsets[i]
            if (ligSetOffset + 2L > gsubEnd) continue

            raf.seek(ligSetOffset)
            val ligCount = raf.readUnsignedShort().coerceAtMost(MAX_LIGATURES_PER_SET)
            if (ligSetOffset + 2L + ligCount * 2L > gsubEnd) continue

            val ligOffsets = LongArray(ligCount)
            for (j in 0 until ligCount) {
                ligOffsets[j] = ligSetOffset + raf.readUnsignedShort()
            }

            for (ligOffset in ligOffsets) {
                if (outSequences.size >= MAX_DISCOVERED_SYMBOLS) break
                if (ligOffset + 4L > gsubEnd) continue
                raf.seek(ligOffset)
                raf.readUnsignedShort() // ligatureGlyph
                val componentCount = raf.readUnsignedShort()
                if (componentCount < 2 || componentCount > 12) continue
                if (ligOffset + 4L + (componentCount - 1) * 2L > gsubEnd) continue

                val cps = IntArray(componentCount)
                cps[0] = firstCp
                var valid = true
                for (c in 1 until componentCount) {
                    val compGid = raf.readUnsignedShort()
                    val compCp = gidToCodePoint[compGid]
                    if (compCp == null) {
                        valid = false
                        break
                    }
                    cps[c] = compCp
                }
                if (!valid) continue

                if (isDesiredEmojiSequence(cps)) {
                    val sb = StringBuilder(cps.size * 2)
                    for (cp in cps) sb.appendCodePoint(cp)
                    outSequences.add(sb.toString())
                }
            }
        }
    }

    private fun readCoverageGlyphs(
        raf: RandomAccessFile,
        covOffset: Long,
        gsubEnd: Long
    ): IntArray? {
        if (covOffset + 4L > gsubEnd) return null
        raf.seek(covOffset)
        val format = raf.readUnsignedShort()
        if (format == 1) {
            val glyphCount = raf.readUnsignedShort().coerceAtMost(8192)
            if (covOffset + 4L + glyphCount * 2L > gsubEnd) return null
            val out = IntArray(glyphCount)
            for (i in 0 until glyphCount) {
                out[i] = raf.readUnsignedShort()
            }
            return out
        } else if (format == 2) {
            val rangeCount = raf.readUnsignedShort().coerceAtMost(4096)
            if (covOffset + 4L + rangeCount * 6L > gsubEnd) return null
            val out = ArrayList<Int>(rangeCount * 2)
            for (i in 0 until rangeCount) {
                val startGid = raf.readUnsignedShort()
                val endGid = raf.readUnsignedShort()
                raf.readUnsignedShort() // startCoverageIndex
                var g = startGid
                while (g <= endGid && out.size < 8192) {
                    out.add(g)
                    g++
                }
            }
            return out.toIntArray()
        }
        return null
    }

    private fun readUnsignedInt(raf: RandomAccessFile): Long {
        return raf.readInt().toLong() and 0xFFFFFFFFL
    }

    private fun isSingleDisplayableEmoji(cp: Int): Boolean {
        if (cp in 0x1F3FB..0x1F3FF) return false // skin tone modifiers alone
        if (cp in 0x1F1E6..0x1F1FF) return false // regional indicators alone
        if (cp == 0xFE0F || cp == 0xFE0E || cp == 0x200D || cp == 0x20E3) return false
        if (cp in 0xE0020..0xE007F) return false // tag characters
        return when (cp) {
            in 0x1F300..0x1FAFF -> true
            in 0x2600..0x27BF -> true
            in 0x231A..0x23FA -> true
            in 0x2B05..0x2B55 -> true
            0x203C, 0x2049, 0x2122, 0x2139,
            in 0x2194..0x21AA,
            0x24C2, 0x25AA, 0x25AB, 0x25B6, 0x25C0,
            in 0x25FB..0x25FE,
            0x2934, 0x2935, 0x3030, 0x303D, 0x3297, 0x3299 -> true
            else -> false
        }
    }

    private fun isDesiredEmojiSequence(cps: IntArray): Boolean {
        var hasSkinTone = false
        var hasRegional = 0
        var hasZwj = false
        var hasKeycap = false
        var hasTag = false
        var nonModifierCount = 0

        for (cp in cps) {
            when {
                cp in 0x1F3FB..0x1F3FF -> hasSkinTone = true
                cp in 0x1F1E6..0x1F1FF -> hasRegional++
                cp == 0x200D -> hasZwj = true
                cp == 0x20E3 -> hasKeycap = true
                cp in 0xE0020..0xE007F -> hasTag = true
                cp == 0xFE0F || cp == 0xFE0E -> Unit
                else -> nonModifierCount++
            }
        }
        // Skip thousands of skin-tone duplicates to keep the picker crisp and fast
        if (hasSkinTone) return false
        if (hasRegional == 2 && cps.size == 2) return true
        if (hasKeycap && (cps[0] in '0'.code..'9'.code || cps[0] == '#'.code || cps[0] == '*'.code)) {
            return true
        }
        if (hasTag && cps[0] == 0x1F3F4) return true
        if (hasZwj && nonModifierCount >= 2) return true
        // Single emoji + FE0F
        if (cps.size == 2 && (cps[1] == 0xFE0F || cps[1] == 0xFE0E) && isSingleDisplayableEmoji(cps[0])) {
            return true
        }
        return false
    }

    private fun classifySequence(seq: String, firstCp: Int): String {
        if (firstCp in 0x1F1E6..0x1F1FF || firstCp == 0x1F3F3 || firstCp == 0x1F3F4) return "flags"
        if (seq.contains('\u20E3')) return "symbols"
        return classifyCodePoint(firstCp)
    }

    private fun classifyCodePoint(cp: Int): String {
        return when (cp) {
            in 0x1F1E6..0x1F1FF, 0x1F3F3, 0x1F3F4 -> "flags"
            in 0x1F600..0x1F644, in 0x1F910..0x1F92F, in 0x1F970..0x1F97A,
            in 0x1FAE0..0x1FAEF, in 0x1F479..0x1F480, 0x1F9D0 -> "smileys"
            in 0x1F440..0x1F450, 0x1F4AA, 0x1F57A, in 0x1F590..0x1F596,
            in 0x1F64B..0x1F64F, in 0x1F90C..0x1F90F, in 0x1F918..0x1F91F,
            in 0x1F9B4..0x1F9BF, in 0x1FAF0..0x1FAFF -> "gestures"
            in 0x1F466..0x1F478, in 0x1F481..0x1F487, 0x1F574, 0x1F575,
            in 0x1F645..0x1F64E, 0x1F6A3, in 0x1F6B4..0x1F6B6, 0x1F926,
            in 0x1F930..0x1F93E, in 0x1F9B8..0x1F9DF, in 0x1FAC0..0x1FACF -> "people"
            in 0x1F493..0x1F49F, 0x2763, 0x2764, in 0x1FA75..0x1FA77,
            0x1F90D, 0x1F90E, 0x1F5A4 -> "hearts"
            in 0x1F400..0x1F43F, in 0x1F980..0x1F9AE, in 0x1FAB0..0x1FABF,
            in 0x1F330..0x1F343, in 0x1F300..0x1F32C,
            in 0x2600..0x2604, in 0x26C4..0x26C8 -> "animals"
            in 0x1F344..0x1F37F, in 0x1F950..0x1F96F, in 0x1F9C0..0x1F9CB,
            in 0x1FAD0..0x1FADF -> "food"
            in 0x1F380..0x1F3DF, 0x26BD, 0x26BE, 0x26F3,
            in 0x1F93A..0x1F94F, in 0x1FA80..0x1FA8F -> "activities"
            in 0x1F680..0x1F6FF, in 0x1F3D4..0x1F3F2, in 0x1F5FA..0x1F5FF,
            0x1F9F3, 0x2708, in 0x26F0..0x26FA -> "travel"
            in 0x1F4BB..0x1F567, in 0x1F56F..0x1F58F, in 0x1F9EA..0x1F9FF,
            in 0x1FA70..0x1FA74, in 0x1FA78..0x1FA7C, in 0x1FA90..0x1FAAF -> "objects"
            else -> "symbols"
        }
    }
}
