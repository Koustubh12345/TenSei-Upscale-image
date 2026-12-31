package com.tensei.upscale

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.tensei.upscale.data.Update
import com.tensei.upscale.data.Updater
import com.tensei.upscale.engine.AutoGrade
import com.tensei.upscale.engine.Upscaler
import com.tensei.upscale.ui.AppRoot
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h873dp-420dpi")
class AppTest {
    @get:Rule val compose = createComposeRule()
    private val app: Application get() = ApplicationProvider.getApplicationContext()

    private fun picture(width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(40, 60, 110))
        val paint = Paint().apply { color = Color.rgb(240, 180, 60) }
        canvas.drawCircle(width / 2f, height / 2f, width / 4f, paint)
        return bitmap
    }

    @Test fun gradeKeepsBlackWhiteAndAlpha() {
        val pixels = intArrayOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0x80808080.toInt())
        val out = pixels.copyOf()
        AutoGrade(pixels.copyOf(), 3).apply(out)
        assertEquals(pixels[0], out[0])
        assertEquals(pixels[1], out[1])
        assertEquals(0x80, out[2] ushr 24)
    }

    @Test fun upscaleProducesTheRightSizeAndPicture() = runBlocking {
        for ((width, height, scale) in listOf(Triple(150, 140, 4), Triple(960, 200, 2))) {
            val source = picture(width, height)
            var last = 0 to 0
            val out = Upscaler.upscale(app, source) { d, t -> last = d to t }.bitmap
            assertEquals(width * scale, out.width)
            assertEquals(height * scale, out.height)
            assertEquals(last.first, last.second)
            for ((x, y) in listOf(5 to 5, out.width / 2 to out.height / 2, out.width - 6 to out.height - 6)) {
                val a = out.getPixel(x, y)
                val b = source.getPixel(x / scale, y / scale)
                assertTrue("$width at $x,$y", abs(Color.red(a) - Color.red(b)) < 40)
                assertTrue("$width at $x,$y", abs(Color.blue(a) - Color.blue(b)) < 40)
            }
        }
    }

    @Test fun updaterComparesVersions() {
        assertTrue(Updater.isNewer("v4.0", "1.1"))
        assertTrue(Updater.isNewer("4.10", "4.9"))
        assertTrue(Updater.isNewer("4.0.1", "4.0"))
        assertTrue(!Updater.isNewer("v4.0", "4.0"))
        assertTrue(!Updater.isNewer("v1.1", "4.0"))
    }

    @Test fun screenshots() {
        val vm = AppViewModel(app)
        compose.mainClock.autoAdvance = false
        compose.setContent { AppRoot(vm) }
        fun shot(name: String) {
            compose.mainClock.advanceTimeBy(2500)
            compose.onRoot().captureRoboImage("build/shots/$name.png")
        }
        shot("1-home")
        vm.preview = picture(600, 800)
        shot("2-photo")
        vm.preview = picture(500, 1100)
        shot("2b-tall")
        vm.preview = picture(600, 800)
        vm.live = picture(600, 800)
        vm.progress = Progress(7, 20, 24)
        shot("3-working")
        vm.progress = null
        vm.live = null
        vm.result = vm.historyStore.add(picture(1200, 1600), picture(600, 800), false, 600, 800, "Photo · contrast, color", 3)
        vm.history = vm.historyStore.list()
        shot("4-result")
        vm.open(vm.result!!)
        shot("7-viewer")
        vm.back()
        vm.screen = Screen.HISTORY
        shot("5-history")
        vm.screen = Screen.SETTINGS
        shot("6-settings")
        compose.onNodeWithText("Developer").performScrollTo().performClick()
        compose.mainClock.advanceTimeBy(1000)
        compose.onNodeWithText("Koustubh Gaikwad").performScrollTo()
        shot("8-developer")
        vm.screen = Screen.HOME
        vm.result = null
        vm.preview = null
        vm.update = Update("4.1", "Sharper results and fixes.", "https://github.com/Koustubh12345/", 8_400_000)
        shot("9-update")
        vm.update = null
        vm.notice = "Saved to Pictures/TenSei"
        compose.mainClock.advanceTimeBy(600)
        compose.onRoot().captureRoboImage("build/shots/10-notice.png")
    }
}
