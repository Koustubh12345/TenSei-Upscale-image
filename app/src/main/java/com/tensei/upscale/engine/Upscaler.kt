package com.tensei.upscale.engine

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

class Output(val bitmap: Bitmap, val summary: String)

object Upscaler {
    private const val TILE = 128
    private const val PAD = 12
    private const val MODEL_SCALE = 2
    private const val MODEL = "tenseinet_x2.onnx"
    private const val SMALL_SIDE = 900
    private const val CORRECTION = 0.5f
    private const val CORRECTION_PASSES = 2
    private const val MAX_INPUT_PIXELS = 16_000_000

    fun load(context: Context, uri: Uri, maxPixels: Int = MAX_INPUT_PIXELS): Bitmap {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= 28) {
            val source = ImageDecoder.createSource(resolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val pixels = info.size.width.toLong() * info.size.height
                if (pixels > maxPixels) {
                    val f = sqrt(maxPixels.toDouble() / pixels)
                    decoder.setTargetSize(
                        max(1, (info.size.width * f).toInt()),
                        max(1, (info.size.height * f).toInt())
                    )
                }
            }.let { if (it.config == Bitmap.Config.ARGB_8888) it else it.copy(Bitmap.Config.ARGB_8888, false) }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val options = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inSampleSize = 1
            while (bounds.outWidth.toLong() * bounds.outHeight / (inSampleSize * inSampleSize) > maxPixels) {
                inSampleSize *= 2
            }
        }
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: error("This file is not a readable picture")
        val orientation = resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)
        } ?: 1
        val matrix = Matrix()
        when (orientation) {
            2 -> matrix.setScale(-1f, 1f)
            3 -> matrix.setRotate(180f)
            4 -> matrix.setScale(1f, -1f)
            5 -> { matrix.setRotate(90f); matrix.postScale(-1f, 1f) }
            6 -> matrix.setRotate(90f)
            7 -> { matrix.setRotate(-90f); matrix.postScale(-1f, 1f) }
            8 -> matrix.setRotate(-90f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun maxOutputPixels(context: Context): Long {
        val info = ActivityManager.MemoryInfo()
        (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
        return (info.availMem / 16).coerceIn(8_000_000L, 40_000_000L)
    }

    fun outputSize(context: Context, width: Int, height: Int): Pair<Int, Int> {
        val scale = if (max(width, height) <= SMALL_SIDE) 4 else 2
        val wanted = width.toLong() * height * scale * scale
        val fit = min(1.0, sqrt(maxOutputPixels(context).toDouble() / wanted))
        val effective = max(1.0, scale * fit)
        return (width * effective).roundToInt() to (height * effective).roundToInt()
    }

    suspend fun upscale(
        context: Context,
        source: Bitmap,
        onStart: (width: Int, height: Int) -> Unit = { _, _ -> },
        onTile: (piece: Bitmap, place: Rect) -> Unit = { _, _ -> },
        onProgress: (done: Int, total: Int) -> Unit
    ): Output {
        val env = OrtEnvironment.getEnvironment()
        val modelBytes = context.assets.open(MODEL).use { it.readBytes() }
        val (outW, outH) = outputSize(context, source.width, source.height)
        val sx = outW.toDouble() / source.width
        val sy = outH.toDouble() / source.height
        val passes = if (sx > 2.5) 2 else 1
        val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val smooth = Paint(Paint.FILTER_BITMAP_FLAG)

        val thumbScale = min(1f, 256f / max(source.width, source.height))
        val thumb = Bitmap.createScaledBitmap(
            source,
            max(1, (source.width * thumbScale).toInt()),
            max(1, (source.height * thumbScale).toInt()),
            true
        )
        val grade = AutoGrade(IntArray(thumb.width * thumb.height).also {
            thumb.getPixels(it, 0, thumb.width, 0, 0, thumb.width, thumb.height)
        }, thumb.width)

        val columns = (source.width + TILE - 1) / TILE
        val rows = (source.height + TILE - 1) / TILE
        val total = columns * rows
        var done = 0
        onStart(outW, outH)
        onProgress(0, total)

        OrtSession.SessionOptions().use { sessionOptions ->
            sessionOptions.setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(1, 4))
            env.createSession(modelBytes, sessionOptions).use { session ->
                for (row in 0 until rows) for (column in 0 until columns) {
                    coroutineContext.ensureActive()
                    val x = column * TILE
                    val y = row * TILE
                    val coreW = min(TILE, source.width - x)
                    val coreH = min(TILE, source.height - y)
                    val x0 = max(0, x - PAD)
                    val y0 = max(0, y - PAD)
                    val inW = min(source.width, x + coreW + PAD) - x0
                    val inH = min(source.height, y + coreH + PAD) - y0

                    var tile = Bitmap.createBitmap(source, x0, y0, inW, inH)
                    repeat(passes) { tile = runTile(env, session, tile) }
                    val zoom = 1 shl passes
                    var core = Bitmap.createBitmap(tile, (x - x0) * zoom, (y - y0) * zoom, coreW * zoom, coreH * zoom)

                    val dst = Rect(
                        (x * sx).roundToInt(), (y * sy).roundToInt(),
                        ((x + coreW) * sx).roundToInt(), ((y + coreH) * sy).roundToInt()
                    )
                    while (core.width >= dst.width() * 2 && core.height >= dst.height() * 2) {
                        core = Bitmap.createScaledBitmap(core, core.width / 2, core.height / 2, true)
                    }
                    val piece = Bitmap.createBitmap(dst.width(), dst.height(), Bitmap.Config.ARGB_8888)
                    Canvas(piece).drawBitmap(core, null, Rect(0, 0, piece.width, piece.height), smooth)

                    val pixels = IntArray(piece.width * piece.height)
                    piece.getPixels(pixels, 0, piece.width, 0, 0, piece.width, piece.height)
                    grade.apply(pixels)
                    if (source.hasAlpha()) {
                        applyAlpha(source, Rect(x, y, x + coreW, y + coreH), pixels, piece.width, piece.height)
                    }
                    piece.setPixels(pixels, 0, piece.width, 0, 0, piece.width, piece.height)
                    canvas.drawBitmap(piece, null, dst, null)
                    onTile(piece, dst)

                    done++
                    onProgress(done, total)
                }
            }
        }
        output.setHasAlpha(source.hasAlpha())
        return Output(output, grade.summary)
    }

    private fun runTile(env: OrtEnvironment, session: OrtSession, tile: Bitmap): Bitmap {
        val width = tile.width
        val height = tile.height
        val size = width * height
        val pixels = IntArray(size)
        tile.getPixels(pixels, 0, width, 0, 0, width, height)
        val input: FloatBuffer = ByteBuffer.allocateDirect(size * 3 * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
        for (i in 0 until size) {
            val p = pixels[i]
            input.put(i, ((p shr 16) and 255) / 255f)
            input.put(size + i, ((p shr 8) and 255) / 255f)
            input.put(2 * size + i, (p and 255) / 255f)
        }
        val shape = longArrayOf(1, 3, height.toLong(), width.toLong())
        OnnxTensor.createTensor(env, input, shape).use { tensor ->
            session.run(mapOf("input" to tensor)).use { result ->
                val buffer = (result[0] as OnnxTensor).floatBuffer
                val wide = width * MODEL_SCALE
                val plane = size * MODEL_SCALE * MODEL_SCALE
                val out = FloatArray(plane * 3)
                buffer.get(out)
                for (channel in 0..2) keepTrueToSource(input, channel * size, out, channel * plane, width, height)
                val argb = IntArray(plane)
                for (at in 0 until plane) {
                    val r = (out[at] * 255f + 0.5f).toInt().coerceIn(0, 255)
                    val g = (out[plane + at] * 255f + 0.5f).toInt().coerceIn(0, 255)
                    val b = (out[2 * plane + at] * 255f + 0.5f).toInt().coerceIn(0, 255)
                    argb[at] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
                return Bitmap.createBitmap(argb, wide, height * MODEL_SCALE, Bitmap.Config.ARGB_8888)
            }
        }
    }

    private fun keepTrueToSource(
        input: FloatBuffer, inputAt: Int, out: FloatArray, outAt: Int, width: Int, height: Int
    ) {
        val wide = width * MODEL_SCALE
        val tall = height * MODEL_SCALE
        val error = FloatArray(width * height)
        repeat(CORRECTION_PASSES) {
            for (y in 0 until height) for (x in 0 until width) {
                val top = outAt + y * 2 * wide + x * 2
                val mean = (out[top] + out[top + 1] + out[top + wide] + out[top + wide + 1]) * 0.25f
                error[y * width + x] = input.get(inputAt + y * width + x) - mean
            }
            for (y in 0 until tall) {
                val row = y / 2
                val nextRow = (if (y % 2 == 0) row - 1 else row + 1).coerceIn(0, height - 1)
                for (x in 0 until wide) {
                    val column = x / 2
                    val next = (if (x % 2 == 0) column - 1 else column + 1).coerceIn(0, width - 1)
                    val near = error[row * width + column] * 0.75f + error[row * width + next] * 0.25f
                    val far = error[nextRow * width + column] * 0.75f + error[nextRow * width + next] * 0.25f
                    out[outAt + y * wide + x] += CORRECTION * (near * 0.75f + far * 0.25f)
                }
            }
        }
    }

    private fun applyAlpha(source: Bitmap, area: Rect, pixels: IntArray, width: Int, height: Int) {
        val part = Bitmap.createBitmap(source, area.left, area.top, area.width(), area.height())
        val scaled = Bitmap.createScaledBitmap(part, width, height, true)
        val alpha = IntArray(width * height)
        scaled.getPixels(alpha, 0, width, 0, 0, width, height)
        for (i in pixels.indices) {
            pixels[i] = (pixels[i] and 0x00FFFFFF) or (alpha[i] and 0xFF000000.toInt())
        }
    }
}
