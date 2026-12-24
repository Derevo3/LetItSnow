package com.example.letitsnow

import android.graphics.*
import kotlin.math.*

/** Render only the upper band at reduced resolution and reuse it between 15 Hz updates. */
internal class AuroraLayer(private val w: Float, private val h: Float) {
    private val cols = w.roundToInt().coerceIn(2, 384)
    private val rows = (h * .45f * cols / w).roundToInt().coerceIn(32, 384)
    private val band = Bitmap.createBitmap(cols, rows, Bitmap.Config.ARGB_8888)
    private val pixels = IntArray(cols * rows)
    private val target = RectF()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private var tick = -1L
    private var cached: AuroraOptions? = null

    fun draw(canvas: Canvas, o: AuroraOptions, seconds: Double) {
        if (o.opacity == 0) return
        val frame = (seconds * 15).toLong()
        val prev = cached
        if (frame != tick || prev?.first != o.first || prev.second != o.second || prev.speed != o.speed) {
            tick = frame
            cached = o
            update(o, frame / 15.0 * (.05 + o.speed * .011))
        }
        paint.alpha = o.opacity * 255 / 100
        target.set(0f, 0f, w, h * o.height / 100f)
        canvas.drawBitmap(band, null, target, paint)
    }

    private fun update(o: AuroraOptions, t: Double) {
        for (x in 0 until cols) {
            val u = x.toDouble() / cols
            val fold = sin(9 * u + t) + .28 * sin(26 * u - 1.3 * t) + .08 * sin(71 * u + t)
            val y0 = .54 + .15 * fold + .07 * cos(4 * u - t)
            val y1 = .36 + .12 * sin(12 * u - .7 * t) + .05 * fold
            val ray = (.77 + .13 * sin(94 * u + 4 * fold) + .10 * cos(219 * u - t)).toFloat()
            val color = blendRgb(o.first, o.second, (.5 + .5 * sin(6 * u - t * .6)).toFloat())
            for (y in 0 until rows) {
                val v = y.toFloat() / rows
                val d = (v - y0).toFloat()
                val e = (v - y1).toFloat()
                val a = (if (d > 0) 1 - 16 * d else 1 + 2.4f * d).coerceAtLeast(0f)
                val b = (if (e > 0) 1 - 11 * e else 1 + 3 * e).coerceAtLeast(0f)
                val intensity = (.76f * a * a + .37f * b * b) * ray * min(1f, (1 - v) * 8)
                pixels[y * cols + x] = ((intensity * 255).toInt().coerceIn(0, 255) shl 24) or color
            }
        }
        band.setPixels(pixels, 0, cols, 0, 0, cols, rows)
    }
}
