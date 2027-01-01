package com.tensei.upscale

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tensei.upscale.data.HistoryItem
import com.tensei.upscale.data.HistoryStore
import com.tensei.upscale.data.SaveFormat
import com.tensei.upscale.data.Settings
import com.tensei.upscale.data.SettingsStore
import com.tensei.upscale.data.Update
import com.tensei.upscale.data.Updater
import java.io.File
import com.tensei.upscale.engine.Upscaler
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen { HOME, HISTORY, SETTINGS, VIEWER }

data class Progress(val done: Int, val total: Int, val secondsLeft: Int?) {
    val fraction get() = if (total == 0) 0f else done.toFloat() / total
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val settingsStore = SettingsStore(app)
    val historyStore = HistoryStore(app)

    var screen by mutableStateOf(Screen.HOME)
    var settings by mutableStateOf(settingsStore.load())
        private set
    var history by mutableStateOf(historyStore.list())
    var preview by mutableStateOf<Bitmap?>(null)
    var progress by mutableStateOf<Progress?>(null)
    var live by mutableStateOf<Bitmap?>(null)
    var result by mutableStateOf<HistoryItem?>(null)
    var viewing by mutableStateOf<HistoryItem?>(null)
    private var viewerReturn = Screen.HOME
    private var source: Uri? = null
    private var job: Job? = null

    val busy get() = progress != null

    fun update(new: Settings) {
        settings = new
        settingsStore.save(new)
    }

    var notice by mutableStateOf<String?>(null)
    var update by mutableStateOf<Update?>(null)
    var downloading by mutableStateOf<Float?>(null)
        private set
    var downloaded by mutableStateOf<File?>(null)
        private set
    private var downloadJob: Job? = null

    private fun toast(message: String) {
        notice = message
    }

    fun checkForUpdate(manual: Boolean = false) {
        viewModelScope.launch {
            try {
                val found = withContext(Dispatchers.IO) { Updater.check(BuildConfig.VERSION_NAME) }
                if (found != null) update = found
                else if (manual) toast("You have the latest version")
            } catch (e: Exception) {
                if (manual) toast("Could not check for updates")
            }
        }
    }

    fun installUpdate() {
        val info = update ?: return
        downloadJob = viewModelScope.launch {
            try {
                val file = downloaded ?: withContext(Dispatchers.IO) {
                    downloading = 0f
                    Updater.download(getApplication(), info) { downloading = it }
                }
                downloaded = file
                downloading = null
                Updater.install(getApplication(), file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast("Update failed. Check your internet and try again.")
            } finally {
                downloading = null
            }
        }
    }

    fun dismissUpdate() {
        downloadJob?.cancel()
        downloading = null
        downloaded = null
        update = null
    }

    private fun previewOf(bitmap: Bitmap): Bitmap {
        val f = min(1f, 2048f / max(bitmap.width, bitmap.height))
        return if (f == 1f) bitmap else Bitmap.createScaledBitmap(
            bitmap, max(1, (bitmap.width * f).toInt()), max(1, (bitmap.height * f).toInt()), true
        )
    }

    fun pick(uri: Uri) {
        if (busy) return
        viewModelScope.launch {
            try {
                val bitmap = withContext(Dispatchers.IO) { previewOf(Upscaler.load(getApplication(), uri)) }
                source = uri
                result = null
                preview = bitmap
            } catch (e: Exception) {
                toast("Could not open that picture")
            } catch (e: OutOfMemoryError) {
                toast("That picture is too large for this phone")
            }
        }
    }

    fun removePhoto() {
        if (busy) return
        source = null
        preview = null
        result = null
    }

    fun enhance() {
        val uri = source ?: return toast("Choose a photo first")
        if (busy) return
        val s = settings
        result = null
        progress = Progress(0, 0, null)
        val context = getApplication<Application>()
        val picture = preview
        ProgressService.start(context, picture)
        var notifiedAt = 0L
        job = viewModelScope.launch {
            try {
                val item = withContext(Dispatchers.Default) {
                    val app = getApplication<Application>()
                    val started = SystemClock.elapsedRealtime()
                    val input = Upscaler.load(app, uri)
                    val small = previewOf(input)
                    var firstTileAt = 0L
                    val board = small.copy(Bitmap.Config.ARGB_8888, true)
                    val canvas = Canvas(board).apply { drawColor(0x73000000) }
                    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
                    var scaleX = 1f
                    var scaleY = 1f
                    var shownAt = 0L
                    live = board.copy(Bitmap.Config.ARGB_8888, false)
                    val enhanced = Upscaler.upscale(
                        app, input,
                        onStart = { width, height ->
                            scaleX = board.width.toFloat() / width
                            scaleY = board.height.toFloat() / height
                        },
                        onTile = { piece: Bitmap, place: Rect ->
                            canvas.drawBitmap(piece, null, RectF(
                                place.left * scaleX, place.top * scaleY,
                                place.right * scaleX, place.bottom * scaleY
                            ), paint)
                            val now = SystemClock.elapsedRealtime()
                            if (now - shownAt > 160) {
                                shownAt = now
                                live = board.copy(Bitmap.Config.ARGB_8888, false)
                            }
                        }
                    ) { done, total ->
                        val now = SystemClock.elapsedRealtime()
                        if (done == 0) firstTileAt = now
                        val left = if (done < 2) null
                        else ((now - firstTileAt) * (total - done) / done / 1000).toInt()
                        progress = Progress(done, total, left)
                        if (now - notifiedAt > 900) {
                            notifiedAt = now
                            ProgressService.update(context, live ?: picture, done * 100 / max(1, total), left)
                        }
                    }
                    val output = enhanced.bitmap
                    val png = s.format == SaveFormat.PNG || (s.format == SaveFormat.AUTO && output.hasAlpha())
                    val seconds = ((SystemClock.elapsedRealtime() - started) / 1000).toInt()
                    historyStore.add(
                        output, small, png, input.width, input.height,
                        enhanced.summary, seconds
                    ).also { output.recycle() }
                }
                history = historyStore.list()
                result = item
                if (s.autoSave) save(item)
                val done = withContext(Dispatchers.IO) {
                    BitmapFactory.decodeFile(
                        historyStore.result(item).path,
                        BitmapFactory.Options().apply { inSampleSize = max(1, max(item.width, item.height) / 640) }
                    )
                }
                ProgressService.finished(context, done, "${item.width}\u00d7${item.height} in ${item.seconds}s")
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                toast("Not enough memory. Try a smaller picture.")
            } catch (e: Throwable) {
                toast("Failed: ${e.message ?: "unknown error"}")
            } finally {
                ProgressService.stop(context)
                progress = null
                live = null
            }
        }
    }

    fun cancel() {
        job?.cancel()
    }

    override fun onCleared() {
        ProgressService.stop(getApplication())
    }

    fun save(item: HistoryItem) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { historyStore.saveToGallery(item) }
            toast(if (ok) "Saved to Pictures/TenSei" else "Could not save")
        }
    }

    fun open(item: HistoryItem) {
        viewerReturn = screen
        viewing = item
        screen = Screen.VIEWER
    }

    fun back() {
        screen = if (screen == Screen.VIEWER) viewerReturn else Screen.HOME
    }

    fun delete(item: HistoryItem) {
        historyStore.delete(item)
        history = historyStore.list()
        if (result?.id == item.id) result = null
    }

    fun clearHistory() {
        historyStore.clear()
        history = emptyList()
        result = null
    }
}
