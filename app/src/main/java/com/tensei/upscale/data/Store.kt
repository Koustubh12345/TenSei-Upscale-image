package com.tensei.upscale.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

enum class SaveFormat(val label: String) { AUTO("Auto"), JPG("JPG"), PNG("PNG") }

data class Settings(
    val format: SaveFormat = SaveFormat.AUTO,
    val autoSave: Boolean = false,
    val haptics: Boolean = true,
    val theme: ThemeMode = ThemeMode.SYSTEM
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun load(): Settings {
        val d = Settings()
        return Settings(
            format = SaveFormat.values().firstOrNull { it.name == prefs.getString("format", null) } ?: d.format,
            autoSave = prefs.getBoolean("autoSave", d.autoSave),
            haptics = prefs.getBoolean("haptics", d.haptics),
            theme = ThemeMode.values().firstOrNull { it.name == prefs.getString("theme", null) } ?: d.theme
        )
    }

    fun save(s: Settings) {
        prefs.edit()
            .putString("format", s.format.name)
            .putString("theme", s.theme.name)
            .putBoolean("autoSave", s.autoSave)
            .putBoolean("haptics", s.haptics)
            .apply()
    }
}

data class HistoryItem(
    val id: Long,
    val fileName: String,
    val width: Int,
    val height: Int,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val label: String,
    val seconds: Int
)

class HistoryStore(private val context: Context) {
    private val root = File(context.filesDir, "history").apply { mkdirs() }
    private val index = File(root, "index.json")

    fun result(item: HistoryItem) = File(File(root, item.id.toString()), item.fileName)
    fun before(item: HistoryItem) = File(File(root, item.id.toString()), "before.jpg")

    fun list(): List<HistoryItem> = try {
        val array = JSONArray(index.readText())
        (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            HistoryItem(
                o.getLong("id"), o.getString("file"), o.getInt("w"), o.getInt("h"),
                o.getInt("sw"), o.getInt("sh"), o.getString("label"), o.getInt("seconds")
            )
        }.filter { result(it).exists() }
    } catch (e: Exception) {
        emptyList()
    }

    fun add(
        output: Bitmap, preview: Bitmap, png: Boolean,
        sourceWidth: Int, sourceHeight: Int, label: String, seconds: Int
    ): HistoryItem {
        val id = System.currentTimeMillis()
        val item = HistoryItem(
            id, "TenSei_$id." + if (png) "png" else "jpg",
            output.width, output.height, sourceWidth, sourceHeight, label, seconds
        )
        val folder = File(root, id.toString()).apply { mkdirs() }
        try {
            result(item).outputStream().use {
                val format = if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                check(output.compress(format, 97, it)) { "Could not write the picture" }
            }
            before(item).outputStream().use { preview.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        } catch (e: Exception) {
            folder.deleteRecursively()
            throw e
        }
        val all = listOf(item) + list()
        all.drop(LIMIT).forEach { File(root, it.id.toString()).deleteRecursively() }
        write(all.take(LIMIT))
        return item
    }

    fun delete(item: HistoryItem) {
        write(list().filter { it.id != item.id })
        File(root, item.id.toString()).deleteRecursively()
    }

    fun clear() {
        root.listFiles()?.forEach { it.deleteRecursively() }
    }

    private fun write(items: List<HistoryItem>) {
        val array = JSONArray()
        items.forEach {
            array.put(
                JSONObject().put("id", it.id).put("file", it.fileName)
                    .put("w", it.width).put("h", it.height)
                    .put("sw", it.sourceWidth).put("sh", it.sourceHeight)
                    .put("label", it.label).put("seconds", it.seconds)
            )
        }
        index.writeText(array.toString())
    }

    fun saveToGallery(item: HistoryItem): Boolean {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, item.fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, if (item.fileName.endsWith("png")) "image/png" else "image/jpeg")
            if (Build.VERSION.SDK_INT >= 29) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/TenSei")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = try {
            resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        } catch (e: Exception) {
            null
        } ?: return false
        return try {
            resolver.openOutputStream(uri)!!.use { out -> result(item).inputStream().use { it.copyTo(out) } }
            if (Build.VERSION.SDK_INT >= 29) {
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            true
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            false
        }
    }

    companion object { private const val LIMIT = 30 }
}
