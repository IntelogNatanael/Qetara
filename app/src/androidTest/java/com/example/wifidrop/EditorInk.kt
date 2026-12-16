package com.example.wifidrop

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.annotation.RequiresApi
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Compose may report pre-scroll character positions for a multiline editor. Compare the final
 * line against the same short line rendered by the actual editor on the same device and theme.
 * Only the fixture's window is sampled. Never read the keyboard or save the bitmap.
 */
internal class EditorInk private constructor(
    private val width: Int,
    private val height: Int,
    private val ink: BooleanArray
) {
    private val marks = ink.indices.filter { ink[it] }
    val inkHeight = if (marks.isEmpty()) 0 else marks.last() / width - marks.first() / width + 1

    fun containsLine(reference: EditorInk): Boolean {
        if (width != reference.width || reference.marks.isEmpty() || height < reference.inkHeight) return false
        val first = reference.marks.first() / width
        // X is fixed at the start of a new line. Vertical scrolling moves its baseline.
        for (top in 0..height - reference.inkHeight) {
            val shift = (top - first) * width
            var misses = 0
            val tolerance = reference.marks.size / 20
            for (pixel in reference.marks) {
                if (!ink[pixel + shift] && ++misses > tolerance) break
            }
            if (misses <= tolerance) return true
        }
        return false
    }

    companion object {
        @RequiresApi(Build.VERSION_CODES.O)
        fun read(activity: Activity, boundsInWindow: Rect, foreground: Int): EditorInk {
            val bitmap = Bitmap.createBitmap(boundsInWindow.width(), boundsInWindow.height(), Bitmap.Config.ARGB_8888)
            val ready = CountDownLatch(1)
            var result = PixelCopy.ERROR_UNKNOWN
            PixelCopy.request(activity.window, boundsInWindow, bitmap, {
                result = it
                ready.countDown()
            }, Handler(Looper.getMainLooper()))
            check(ready.await(4, TimeUnit.SECONDS)) { "The app window did not respond" }
            try {
                check(result == PixelCopy.SUCCESS) { "Could not sample the editor ($result)" }
                val pixels = IntArray(bitmap.width * bitmap.height)
                bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                val ink = BooleanArray(pixels.size) { i ->
                    val pixel = pixels[i]
                    abs(Color.red(pixel) - Color.red(foreground)) +
                        abs(Color.green(pixel) - Color.green(foreground)) +
                        abs(Color.blue(pixel) - Color.blue(foreground)) < 60
                }
                return EditorInk(bitmap.width, bitmap.height, ink)
            } finally {
                bitmap.recycle()
            }
        }
    }
}
