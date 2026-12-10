package dev.ahmedmohamed.hayaitts.tts

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Experimental offline WSOLA-style tempo adjustment for mono PCM. */
internal object NovelTempo {
    fun adjust(input: FloatArray, sampleRate: Int, speed: Float): FloatArray {
        if (input.isEmpty() || abs(speed - 1f) < 0.001f || sampleRate <= 0) return input
        val rate = speed.coerceIn(0.5f, 2f)
        val target = (input.size / rate).roundToInt().coerceAtLeast(1)
        val window = (sampleRate / 25).coerceAtLeast(8)
        val hop = window / 2
        val search = (sampleRate / 100).coerceAtLeast(1)
        if (input.size <= window || target <= window) return input
        val out = FloatArray(target)
        input.copyInto(out, endIndex = window)
        var pos = hop
        while (pos < target) {
            // Anchor the final window at the end of the source to preserve the tail.
            val expected = (pos * rate).roundToInt().coerceIn(0, input.size - window)
            val last = pos + window >= target
            val count = minOf(window, target - pos)
            val overlap = minOf(hop, count)
            var best = if (last) input.size - count else expected
            if (!last) {
                var bestScore = -Double.MAX_VALUE
                val low = (expected - search).coerceAtLeast(0)
                val high = (expected + search).coerceAtMost(input.size - window)
                for (candidate in low..high step 4) {
                    var dot = 0.0
                    var aa = 0.0
                    var bb = 0.0
                    for (i in 0 until overlap step 4) {
                        val a = out[pos + i].toDouble()
                        val b = input[candidate + i].toDouble()
                        dot += a * b
                        aa += a * a
                        bb += b * b
                    }
                    val score = dot / sqrt(aa * bb + 1e-12) -
                        0.001 * abs(candidate - expected) / search
                    if (score > bestScore) {
                        bestScore = score
                        best = candidate
                    }
                }
            }
            for (i in 0 until count) {
                val x = input[best + i]
                val w = if (i < overlap) (i + 1f) / overlap else 1f
                out[pos + i] = out[pos + i] * (1f - w) + x * w
            }
            if (last) break
            pos += hop
        }
        return out
    }
}
