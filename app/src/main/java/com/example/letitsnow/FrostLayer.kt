package com.example.letitsnow

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.*
import kotlin.random.Random

internal class FrostLayer(width: Float, height: Float) {
    private val scale = minOf(1f, 1080f / min(width, height), 2160f / max(width, height))
    private val w = (width * scale).roundToInt().coerceAtLeast(1)
    private val h = (height * scale).roundToInt().coerceAtLeast(1)
    private val target = RectF(0f, 0f, width, height)
    private val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8)
    private val surface = Canvas(bitmap)
    private val mask = Paint(Paint.FILTER_BITMAP_FLAG)
    private val pattern = FrostPattern(w, h)
    private val brushes = Array(3) { i ->
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = -1
            strokeWidth = min(w, h) * floatArrayOf(.005f, .0013f, .00085f)[i]
            alpha = intArrayOf(14, 95, 205)[i]
            strokeCap = Paint.Cap.ROUND
        }
    }
    private var drawn = -1

    fun draw(canvas: Canvas, level: Int, opacity: Int, tint: Int) {
        if (level < drawn) {
            bitmap.eraseColor(0)
            drawn = -1
        }
        while (drawn < level) {
            pattern.steps[++drawn].forEachIndexed { index, lines ->
                if (lines.count > 0) surface.drawLines(lines.data, 0, lines.count, brushes[index])
            }
        }
        mask.color = rgb(tint)
        mask.alpha = opacity * 255 / 100
        canvas.drawBitmap(bitmap, null, target, mask)
    }
}

/** Batch the same crystal geometry by growth step and brush. */
internal class FrostPattern(private val w: Int, private val h: Int) {
    private val short = min(w, h).toFloat()
    val steps = Array(101) { Array(3) { Strokes() } }

    class Strokes {
        var data = FloatArray(64)
            private set
        var count = 0
            private set

        fun line(x: Float, y: Float, u: Float, v: Float) {
            if (count == data.size) data = data.copyOf(data.size * 2)
            data[count++] = x
            data[count++] = y
            data[count++] = u
            data[count++] = v
        }
    }

    init {
        repeat(4) { buildEdge(it) }
    }

    private fun buildEdge(side: Int) {
        val length = (if (side % 2 == 0) w else h).toFloat()
        val rng = Random(9317 + side)
        val count = (length / short * 52).roundToInt().coerceIn(1, 220)

        fun emit(step: Int, layer: Int, u: Float, v: Float, x: Float, y: Float) {
            val lines = steps[step.coerceIn(0, 100)][layer]
            when (side) {
                0 -> lines.line(u, v, x, y)
                1 -> lines.line(w - v, u, w - y, x)
                2 -> lines.line(w - u, h - v, w - x, h - y)
                else -> lines.line(v, h - u, y, h - x)
            }
        }

        repeat(count) { i ->
            val root = (i + rng.nextFloat()) * length / count
            val corner = (1f - min(root, length - root) / (short * .24f)).coerceIn(0f, 1f)
            val extent = short * (.055f + rng.nextFloat() * .11f + corner * .088f)
            val lean = (rng.nextFloat() - .5f) * 1.55f
            val bend = (rng.nextFloat() - .5f) * 1.45f
            val birth = (15 + rng.nextFloat() * 28 - 68 * corner).roundToInt()
            var u = root
            var v = 0f
            for (j in 1..17) {
                val t = j / 17f
                val step = birth + ((100 - birth) * t).roundToInt() - 6
                val angle = lean + bend * t
                val x = u + sin(angle) * extent / 17
                val y = v + cos(angle) * extent / 17
                emit(step, 0, u, v, x, y)
                emit(step, 2, u, v, x, y)
                for (sign in -1..1 step 2) {
                    val a = angle + sign * (.43f + rng.nextFloat() * .49f)
                    val span = extent * (1f - t) * (.11f + rng.nextFloat() * .29f)
                    val dx = sin(a) * span
                    val dy = cos(a) * span
                    emit(step + 2, 0, x, y, x + dx, y + dy)
                    emit(step + 2, 1, x, y, x + dx, y + dy)
                    repeat(4) { k ->
                        val f = (k + rng.nextFloat()) / 4
                        val sx = x + f * dx
                        val sy = y + f * dy
                        val tip = a + sign * (if (k % 2 == 0) .62f else -.5f)
                        val dist = span * (1 - f) * .42f
                        emit(step + k + 3, if (rng.nextBoolean()) 1 else 2,
                            sx, sy, sx + sin(tip) * dist, sy + cos(tip) * dist)
                    }
                }
                u = x
                v = y
            }
        }
        repeat(count * 61) {
            val u = length * rng.nextFloat()
            val d = rng.nextFloat()
            val v = short * .038f * d * d
            emit((d * 70).toInt() - 24, rng.nextInt(3), u, v, u + .35f, v + .4f)
        }
    }
}
