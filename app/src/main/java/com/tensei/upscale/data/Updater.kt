package com.tensei.upscale.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONObject

data class Update(val version: String, val notes: String, val url: String, val size: Long)

object Updater {
    private const val LATEST = "https://api.github.com/repos/Koustubh12345/TenSei-Upscale-image/releases/latest"

    fun isNewer(candidate: String, current: String): Boolean {
        fun parts(v: String) = v.trim().removePrefix("v").split('.', '-').map { it.toIntOrNull() ?: 0 }
        val a = parts(candidate)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 20_000
        setRequestProperty("Accept", "application/vnd.github+json")
        setRequestProperty("User-Agent", "TenSei-Upscale")
    }

    fun check(current: String): Update? {
        val connection = open(LATEST)
        try {
            check(connection.responseCode == 200) { "Server answered ${connection.responseCode}" }
            val release = JSONObject(connection.inputStream.bufferedReader().readText())
            val tag = release.getString("tag_name")
            if (!isNewer(tag, current)) return null
            val assets = release.getJSONArray("assets")
            val apks = (0 until assets.length()).map { assets.getJSONObject(it) }
                .filter { it.getString("name").endsWith(".apk") }
            val asset = Build.SUPPORTED_ABIS.firstNotNullOfOrNull { abi ->
                apks.firstOrNull { it.getString("name").contains(abi) }
            } ?: apks.firstOrNull { !it.getString("name").contains("arm") } ?: return null
            val url = asset.getString("browser_download_url")
            if (!url.startsWith("https://github.com/Koustubh12345/")) return null
            return Update(tag.removePrefix("v"), release.optString("body").trim(), url, asset.getLong("size"))
        } finally {
            connection.disconnect()
        }
    }

    suspend fun download(context: Context, update: Update, onProgress: (Float) -> Unit): File {
        val folder = File(context.cacheDir, "update").apply { mkdirs() }
        val partial = File(folder, "download.part")
        val target = File(folder, "TenSei-${update.version}.apk")
        if (target.length() == update.size) return target
        val connection = open(update.url)
        try {
            check(connection.responseCode == 200) { "Download failed" }
            connection.inputStream.use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        total += read
                        onProgress((total.toFloat() / update.size).coerceIn(0f, 1f))
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
        check(partial.length() == update.size) { "Download was incomplete" }
        check(partial.renameTo(target)) { "Could not keep the download" }
        return target
    }

    fun install(context: Context, apk: File): Boolean {
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return true
    }
}
