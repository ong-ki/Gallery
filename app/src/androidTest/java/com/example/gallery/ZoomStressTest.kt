package com.example.gallery

import android.content.Intent
import android.graphics.Point
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiSelector
import androidx.test.uiautomator.Until
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pinch/pan stress on whatever photo the viewer currently shows (open it first).
 * Arg "photos" = number of pages to stress (swipes to the next one in between).
 */
@RunWith(AndroidJUnit4::class)
class ZoomStressTest {
    @Test
    fun stress() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val d = UiDevice.getInstance(inst)
        val photos = InstrumentationRegistry.getArguments().getString("photos")?.toInt() ?: 1
        val rotate = InstrumentationRegistry.getArguments().getString("rotate") == "1"
        // Launch app -> Gallery tab -> first photo (coords for the 1280x2772 test phone).
        inst.context.startActivity(
            inst.context.packageManager.getLaunchIntentForPackage("com.example.gallery")!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        d.wait(Until.hasObject(By.pkg("com.example.gallery").depth(0)), 5000)
        Thread.sleep(2500)
        val tabX = InstrumentationRegistry.getArguments().getString("tile")?.toInt() ?: 243
        d.click(447, 2472); Thread.sleep(1500)
        d.click(tabX, 970); Thread.sleep(2000)
        val w = d.displayWidth; val h = d.displayHeight
        val cx = w / 2; val cy = h / 2
        fun pinch(from: Int, to: Int, steps: Int) {
            d.findObject(UiSelector().packageName("com.example.gallery")).performTwoPointerGesture(
                Point(cx - from, cy - from), Point(cx + from, cy + from),
                Point(cx - to, cy - to), Point(cx + to, cy + to), steps,
            )
        }
        repeat(photos) { p ->
            repeat(3) {
                pinch(60, w / 2 - 20, 12); pinch(60, w / 2 - 20, 12)     // zoom in to max
                repeat(4) {                                             // fast pans
                    d.swipe(w / 6, h / 4, w * 5 / 6, h * 3 / 4, 4)
                    d.swipe(w * 5 / 6, h * 3 / 4, w / 6, h / 5, 4)
                    d.swipe(w - 40, cy, 40, cy, 3)
                }
                pinch(w / 2 - 20, 20, 10)                               // pinch far below 1x
                pinch(80, w / 3, 6); pinch(w / 3, 40, 5)
            }
            if (rotate) {
                pinch(60, w / 2 - 20, 12)
                d.setOrientationLandscape(); Thread.sleep(1500)
                d.swipe(d.displayWidth - 50, d.displayHeight / 2, 50, d.displayHeight / 2, 4)
                pinch(60, 300, 8); pinch(300, 20, 8)
                d.setOrientationNatural(); Thread.sleep(1500)
                d.unfreezeRotation()
            }
            if (p < photos - 1) {
                pinch(w / 2 - 20, 20, 6)
                Thread.sleep(400)
                d.swipe(w - 60, cy, 60, cy, 8)
                Thread.sleep(1200)
            }
        }
        // App must still be in the foreground.
        check(d.wait(Until.hasObject(By.pkg("com.example.gallery")), 3000)) { "Gallery not in foreground (crashed?)" }
    }
}
