package rkr.simplekeyboard.inputmethod.latin.gboard

import rkr.simplekeyboard.inputmethod.keyboard.Key
import rkr.simplekeyboard.inputmethod.keyboard.Keyboard
import kotlin.math.hypot
import kotlin.math.min

/**
 * Low-memory, zero-allocation-per-frame geometric swipe/glide typing decoder.
 * Matches a finger trajectory across key centers using resampled path distance +
 * ordered letter waypoint alignment weighted by word frequency.
 */
class GlideTypingDecoder {

    private var cachedKeyboardRef: Keyboard? = null
    private var keyChars = CharArray(0)
    private var keyCenterX = FloatArray(0)
    private var keyCenterY = FloatArray(0)
    private var keyCount = 0
    private var keyRadius = 48f
    private val asciiIndex = IntArray(128) { -1 }

    // Pre-allocated scratch buffers so decoding never allocates arrays on touch-up
    private val sampleX = FloatArray(SAMPLE_COUNT)
    private val sampleY = FloatArray(SAMPLE_COUNT)
    private val wordPtsX = FloatArray(MAX_WORD_LEN)
    private val wordPtsY = FloatArray(MAX_WORD_LEN)
    private val idealX = FloatArray(SAMPLE_COUNT)
    private val idealY = FloatArray(SAMPLE_COUNT)

    private val startChars = CharArray(3)
    private val startDists = FloatArray(3)
    private val endChars = CharArray(3)
    private val endDists = FloatArray(3)

    private val topWords = arrayOfNulls<String>(3)
    private val topScores = FloatArray(3)

    fun updateKeyboard(keyboard: Keyboard?) {
        if (keyboard == null || keyboard === cachedKeyboardRef) return
        cachedKeyboardRef = keyboard
        asciiIndex.fill(-1)
        val keys = keyboard.sortedKeys
        if (keyChars.size < keys.size) {
            keyChars = CharArray(keys.size)
            keyCenterX = FloatArray(keys.size)
            keyCenterY = FloatArray(keys.size)
        }
        var count = 0
        for (key: Key in keys) {
            val code = key.code
            if (code > 0 && Character.isLetter(code)) {
                val lower = Character.toLowerCase(code).toChar()
                keyChars[count] = lower
                keyCenterX[count] = key.x + key.width * 0.5f
                keyCenterY[count] = key.y + key.height * 0.5f
                if (lower.code < 128 && asciiIndex[lower.code] == -1) {
                    asciiIndex[lower.code] = count
                }
                count++
            }
        }
        keyCount = count
        keyRadius = maxOf(24f, keyboard.mMostCommonKeyWidth.toFloat())
    }

    fun hasLetterKeyAt(x: Float, y: Float): Boolean {
        for (i in 0 until keyCount) {
            val dx = x - keyCenterX[i]
            val dy = y - keyCenterY[i]
            if (dx * dx + dy * dy <= keyRadius * keyRadius) return true
        }
        return false
    }

    fun decode(
        trailX: FloatArray,
        trailY: FloatArray,
        pointCount: Int,
        dictionary: WordDictionaryEngine,
        capitalizeFirst: Boolean,
        allCaps: Boolean
    ): List<String> {
        if (pointCount < 2 || keyCount == 0) return emptyList()
        dictionary.ensureActiveLoadedSync()

        // Resample swipe trajectory into SAMPLE_COUNT evenly spaced points
        if (!resamplePath(trailX, trailY, pointCount, sampleX, sampleY, SAMPLE_COUNT)) {
            return emptyList()
        }

        val startCount = findNearestKeys(sampleX[0], sampleY[0], startChars, startDists, 2)
        val endCount = findNearestKeys(sampleX[SAMPLE_COUNT - 1], sampleY[SAMPLE_COUNT - 1], endChars, endDists, 3)
        if (startCount == 0 || endCount == 0) return emptyList()

        // Estimate max word length roughly from path length / keyRadius
        val totalLen = computePathLength(trailX, trailY, pointCount)
        if (totalLen < keyRadius * 0.65f) return emptyList()

        topWords[0] = null
        topWords[1] = null
        topWords[2] = null
        topScores[0] = Float.MAX_VALUE
        topScores[1] = Float.MAX_VALUE
        topScores[2] = Float.MAX_VALUE

        val invNorm = 1f / (keyRadius * keyRadius)

        for (sIdx in 0 until startCount) {
            val firstChar = startChars[sIdx]
            val startPenalty = startDists[sIdx] * invNorm * 0.9f
            dictionary.forEachGlideCandidate(
                firstChar = firstChar,
                lastChars = endChars,
                lastCharCount = endCount,
                minLen = 2,
                maxLen = MAX_WORD_LEN
            ) { word, freq ->
                val score = scoreCandidate(word, freq, startPenalty, invNorm)
                if (score < topScores[2]) {
                    insertTop(word, score)
                }
            }
        }

        val results = ArrayList<String>(3)
        for (i in 0 until 3) {
            val w = topWords[i] ?: continue
            val formatted = when {
                allCaps -> w.uppercase()
                capitalizeFirst -> w.replaceFirstChar { it.titlecase() }
                else -> w
            }
            if (!results.contains(formatted)) {
                results.add(formatted)
            }
        }
        return results
    }

    private fun scoreCandidate(
        word: String,
        freq: Int,
        startPenalty: Float,
        invNorm: Float
    ): Float {
        var ptCount = 0
        var prevChar = '\u0000'
        for (i in 0 until word.length) {
            val ch = word[i]
            if (ch == '\'' || ch == '-') continue
            if (ch == prevChar) continue // double letters don't add extra path corners
            prevChar = ch
            val kIdx = lookupKeyIndex(ch)
            if (kIdx < 0) return Float.MAX_VALUE
            wordPtsX[ptCount] = keyCenterX[kIdx]
            wordPtsY[ptCount] = keyCenterY[kIdx]
            ptCount++
        }
        if (ptCount < 2) return Float.MAX_VALUE

        // End key distance penalty
        val endDx = wordPtsX[ptCount - 1] - sampleX[SAMPLE_COUNT - 1]
        val endDy = wordPtsY[ptCount - 1] - sampleY[SAMPLE_COUNT - 1]
        val endPenalty = (endDx * endDx + endDy * endDy) * invNorm * 0.9f

        // Shape distance along resampled polyline
        resamplePath(wordPtsX, wordPtsY, ptCount, idealX, idealY, SAMPLE_COUNT)
        var shapeSum = 0f
        for (i in 0 until SAMPLE_COUNT) {
            val dx = sampleX[i] - idealX[i]
            val dy = sampleY[i] - idealY[i]
            shapeSum += (dx * dx + dy * dy) * invNorm
        }
        val shapeMean = shapeSum / SAMPLE_COUNT

        // Ordered waypoint check: verify each interior letter has a close pass along the trail
        var waypointPenalty = 0f
        var searchStart = 0
        for (wIdx in 1 until ptCount - 1) {
            val wx = wordPtsX[wIdx]
            val wy = wordPtsY[wIdx]
            var bestD2 = Float.MAX_VALUE
            var bestPos = searchStart
            for (p in searchStart until SAMPLE_COUNT) {
                val dx = sampleX[p] - wx
                val dy = sampleY[p] - wy
                val d2 = dx * dx + dy * dy
                if (d2 < bestD2) {
                    bestD2 = d2
                    bestPos = p
                }
            }
            searchStart = bestPos
            waypointPenalty += (bestD2 * invNorm)
        }
        waypointPenalty /= maxOf(1, ptCount - 2)

        // Frequency bonus (higher freq lowers distance score)
        val freqBonus = min(1.2f, kotlin.math.ln(1f + freq.toFloat()) * 0.08f)

        return shapeMean * 0.55f + waypointPenalty * 0.45f + startPenalty + endPenalty - freqBonus
    }

    private fun lookupKeyIndex(ch: Char): Int {
        val code = ch.code
        if (code < 128) return asciiIndex[code]
        for (i in 0 until keyCount) {
            if (keyChars[i] == ch) return i
        }
        return -1
    }

    private fun findNearestKeys(
        x: Float,
        y: Float,
        outChars: CharArray,
        outDists: FloatArray,
        maxResults: Int
    ): Int {
        outDists.fill(Float.MAX_VALUE)
        var count = 0
        for (i in 0 until keyCount) {
            val dx = x - keyCenterX[i]
            val dy = y - keyCenterY[i]
            val d2 = dx * dx + dy * dy
            var insertAt = -1
            for (k in 0 until maxResults) {
                if (d2 < outDists[k]) {
                    insertAt = k
                    break
                }
            }
            if (insertAt >= 0) {
                for (shift in maxResults - 1 downTo insertAt + 1) {
                    outDists[shift] = outDists[shift - 1]
                    outChars[shift] = outChars[shift - 1]
                }
                outDists[insertAt] = d2
                outChars[insertAt] = keyChars[i]
                if (count < maxResults) count++
            }
        }
        return count
    }

    private fun insertTop(word: String, score: Float) {
        for (i in 0 until 3) {
            if (topWords[i] == word) {
                if (score < topScores[i]) topScores[i] = score
                return
            }
        }
        var pos = -1
        for (i in 0 until 3) {
            if (score < topScores[i]) {
                pos = i
                break
            }
        }
        if (pos < 0) return
        for (shift in 2 downTo pos + 1) {
            topScores[shift] = topScores[shift - 1]
            topWords[shift] = topWords[shift - 1]
        }
        topScores[pos] = score
        topWords[pos] = word
    }

    private fun computePathLength(xs: FloatArray, ys: FloatArray, count: Int): Float {
        var total = 0f
        for (i in 1 until count) {
            total += hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1])
        }
        return total
    }

    private fun resamplePath(
        srcX: FloatArray,
        srcY: FloatArray,
        srcCount: Int,
        dstX: FloatArray,
        dstY: FloatArray,
        dstCount: Int
    ): Boolean {
        if (srcCount < 2) return false
        val totalLen = computePathLength(srcX, srcY, srcCount)
        if (totalLen <= 1f) {
            for (i in 0 until dstCount) {
                dstX[i] = srcX[0]
                dstY[i] = srcY[0]
            }
            return true
        }
        val step = totalLen / (dstCount - 1)
        dstX[0] = srcX[0]
        dstY[0] = srcY[0]
        var dstIdx = 1
        var accum = 0f
        var prevX = srcX[0]
        var prevY = srcY[0]
        var i = 1
        while (i < srcCount && dstIdx < dstCount) {
            val curX = srcX[i]
            val curY = srcY[i]
            val seg = hypot(curX - prevX, curY - prevY)
            if (accum + seg >= step) {
                val t = (step - accum) / seg
                val nx = prevX + t * (curX - prevX)
                val ny = prevY + t * (curY - prevY)
                dstX[dstIdx] = nx
                dstY[dstIdx] = ny
                dstIdx++
                prevX = nx
                prevY = ny
                accum = 0f
            } else {
                accum += seg
                prevX = curX
                prevY = curY
                i++
            }
        }
        while (dstIdx < dstCount) {
            dstX[dstIdx] = srcX[srcCount - 1]
            dstY[dstIdx] = srcY[srcCount - 1]
            dstIdx++
        }
        return true
    }

    companion object {
        private const val SAMPLE_COUNT = 20
        private const val MAX_WORD_LEN = 20
    }
}
