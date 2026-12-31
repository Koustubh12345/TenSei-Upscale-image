package com.tensei.upscale.engine

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class AutoGrade(thumbnail: IntArray, width: Int) {
    val isArt: Boolean
    val summary: String
    private val curves = Array(3) { FloatArray(256) }
    private val vibrance: Float

    init {
        val histogram = IntArray(256)
        var count = 0
        var flat = 0
        var compared = 0
        var saturationSum = 0f
        var neutral = 0
        val cast = FloatArray(3)
        for (i in thumbnail.indices) {
            val p = thumbnail[i]
            if ((p ushr 24) < 128) continue
            val r = (p shr 16) and 255
            val g = (p shr 8) and 255
            val b = p and 255
            val l = (r * 299 + g * 587 + b * 114) / 1000
            histogram[l]++
            count++
            val saturation = (max(r, max(g, b)) - min(r, min(g, b))) / 255f
            saturationSum += saturation
            if (saturation < 0.2f && l in 40..215) {
                neutral++
                cast[0] += r; cast[1] += g; cast[2] += b
            }
            if (i % width != 0) {
                val q = thumbnail[i - 1]
                val difference = abs(r - ((q shr 16) and 255)) + abs(g - ((q shr 8) and 255)) + abs(b - (q and 255))
                compared++
                if (difference <= 6) flat++
            }
        }
        isArt = compared > 0 && flat.toFloat() / compared > 0.6f

        val low = percentile(histogram, count, 0.005f)
        val high = percentile(histogram, count, 0.995f)
        val middle = percentile(histogram, count, 0.5f)
        val spread = percentile(histogram, count, 0.95f) - percentile(histogram, count, 0.05f)
        val meanSaturation = if (count == 0) 0f else saturationSum / count

        val black = min(low, 20) * 0.7f
        val white = 255f - (255 - max(high, 235)) * 0.7f
        val gamma = if (high < 175 && middle < 90) 0.82f else 1f
        val contrast = if (isArt) 0.08f else if (spread < 140) 0.22f else 0.08f
        vibrance = when {
            meanSaturation < 0.03f -> 0f
            meanSaturation < 0.2f -> 0.22f
            meanSaturation < 0.45f -> 0.12f
            else -> 0.04f
        }

        val balance = FloatArray(3) { 1f }
        var balanced = false
        if (!isArt && neutral > count / 8) {
            val grey = (cast[0] + cast[1] + cast[2]) / (3f * neutral)
            for (c in 0..2) {
                val mean = cast[c] / neutral
                val target = (mean + (grey - mean).coerceIn(-10f, 10f) * 0.5f) / 255f
                balance[c] = ln(target) / ln(mean / 255f)
                if (abs(grey - mean) > 4f) balanced = true
            }
        }

        var dark = 0
        var bright = 0
        for (i in 0..40) dark += histogram[i]
        for (i in 240..255) bright += histogram[i]
        val lift = if (!isArt && count > 0 && dark > count / 4 && high < 235) 0.10f else 0f
        val rolloff = if (count > 0 && bright > count / 14) 0.12f else 0f

        val tone = if (!isArt && meanSaturation >= 0.03f) 0.012f else 0f

        for (i in 0..255) {
            var v = ((i - black) / (white - black)).coerceIn(0f, 1f).pow(gamma)
            val s = v * v * (3f - 2f * v)
            v += (s - v) * contrast
            v += lift * v * (1f - v) * (1f - v) * 3f
            v -= rolloff * v * v * v * (1f - v)
            val split = tone * (v - 0.5f) * 4f * v * (1f - v)
            val tint = floatArrayOf(split, split * 0.2f, -split)
            for (c in 0..2) curves[c][i] = (v.pow(balance[c]) + tint[c]).coerceIn(0f, 1f) * 255f
        }

        val applied = buildList {
            if (gamma < 1f || lift > 0f) add("exposure")
            if (rolloff > 0f) add("highlights")
            if (balanced) add("white balance")
            if (black > 3f || white < 250f || contrast > 0.1f) add("contrast")
            if (vibrance > 0.1f) add("color")
        }
        summary = (if (isArt) "Art" else "Photo") + " · " +
            (if (applied.isEmpty()) "light touch" else applied.joinToString(", "))
    }

    fun apply(pixels: IntArray) {
        for (i in pixels.indices) {
            val p = pixels[i]
            var r = curves[0][(p shr 16) and 255]
            var g = curves[1][(p shr 8) and 255]
            var b = curves[2][p and 255]
            if (vibrance > 0f) {
                val l = 0.299f * r + 0.587f * g + 0.114f * b
                val saturation = (max(r, max(g, b)) - min(r, min(g, b))) / 255f
                val skin = r > g && g > b && r - b in 15f..130f && g - b < (r - b) * 0.8f
                val boost = 1f + vibrance * (1f - saturation) * (if (skin) 0.3f else 1f)
                r = l + (r - l) * boost
                g = l + (g - l) * boost
                b = l + (b - l) * boost
            }
            pixels[i] = (p and 0xFF000000.toInt()) or (clamp(r) shl 16) or (clamp(g) shl 8) or clamp(b)
        }
    }

    private fun clamp(v: Float) = (v + 0.5f).toInt().coerceIn(0, 255)

    private fun percentile(histogram: IntArray, count: Int, fraction: Float): Int {
        var seen = 0
        for (i in 0..255) {
            seen += histogram[i]
            if (seen > count * fraction) return i
        }
        return 255
    }
}
