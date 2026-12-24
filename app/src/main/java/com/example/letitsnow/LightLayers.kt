package com.example.letitsnow

import android.graphics.*
import kotlin.math.*
import kotlin.random.Random

internal class GarlandLayer(private val w: Float, private val h: Float, private val dp: Float) {
    private val wire = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val bulb = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cables = Array(2) { Path() }
    private class Lamp(val order: Int, val x: Float, val y: Float, val phase: Float, val scale: Float)
    private val lamps = ArrayList<Lamp>()
    private var colors = emptyList<Int>()
    private var halos = emptyList<Shader>()
    private var cached: LightOptions? = null

    private fun layout(density: Int) {
        lamps.clear()
        val rnd = Random(2027)
        val inset = min(9f * dp, min(w, h) * .06f)
        val track = Path().apply {
            addRoundRect(inset, inset, w - inset, h - inset, 2 * inset, 2 * inset, Path.Direction.CW)
        }
        val path = PathMeasure(track, true)
        val count = (path.length / (dp * (38f - density * .25f))).roundToInt().coerceIn(12, 320)
        val pos = FloatArray(2)
        val tan = FloatArray(2)
        for ((index, cable) in cables.withIndex()) {
            cable.rewind()
            for (i in 0..count * 6) {
                val progress = i / (count * 6f)
                path.getPosTan(progress * path.length, pos, tan)
                val angle = progress * 2 * Math.PI
                val d = (sin(angle * (count / 5) + index * 2.6) * .29 +
                    sin(angle * (count / 11) + index) * .14).toFloat() * inset
                val x = pos[0] - tan[1] * d
                val y = pos[1] + tan[0] * d
                if (i == 0) cable.moveTo(x, y) else cable.lineTo(x, y)
                if (i % 6 == 3 && (i / 6) % 2 == index) {
                    lamps.add(Lamp(i / 6, x, y, rnd.nextFloat() * 6.28f, .79f + rnd.nextFloat() * .38f))
                }
            }
            cable.close()
        }
        lamps.sortBy { it.order }
    }

    fun draw(canvas: Canvas, value: LightOptions, seconds: Double) {
        if (value.brightness == 0) return
        if (cached?.density != value.density) layout(value.density)
        if (cached?.palette != value.palette || cached?.custom != value.custom) {
            colors = value.colors()
            halos = colors.map {
                RadialGradient(0f, 0f, 1f, intArrayOf(rgb(it), it or 0x66000000, it),
                    floatArrayOf(0f, .28f, 1f), Shader.TileMode.CLAMP)
            }
        }
        cached = value
        val alpha = value.brightness * 255 / 100
        for (cable in cables) {
            wire.strokeWidth = dp * 1.35f
            wire.color = 0xFF2C2018.toInt()
            wire.alpha = alpha
            canvas.drawPath(cable, wire)
            wire.strokeWidth = dp * .54f
            wire.color = 0xFFB58146.toInt()
            wire.alpha = alpha
            canvas.drawPath(cable, wire)
        }
        val t = seconds * (.32 + value.speed * .058)
        for (i in lamps.indices) {
            val lamp = lamps[i]
            val power = when (value.motion) {
                LightMotion.STILL -> 1.0
                LightMotion.TWINKLE -> .70 + .30 * sin(t + lamp.phase)
                LightMotion.CHASE -> .22 + .78 * (.5 + .5 * sin(t * 2 - i * .43)).pow(3)
                LightMotion.RANDOM -> .2 + .8 * (.5 + .5 * sin(t * (1 + lamp.phase * .16) + lamp.phase * 4)).pow(2)
                LightMotion.ALTERNATE -> .57 + .43 * cos(t + (i % 2) * Math.PI)
            }
            val ci = (i + if (value.motion == LightMotion.ALTERNATE) (t / Math.PI).toInt() else 0) % colors.size
            val r = dp * (1.25f + value.size * .032f) * lamp.scale
            val save = canvas.save()
            canvas.translate(lamp.x, lamp.y)
            canvas.scale(r, r)
            bulb.shader = halos[ci]
            bulb.alpha = (power * alpha).toInt()
            val halo = canvas.save()
            canvas.scale(4.8f, 4.8f)
            canvas.drawCircle(0f, 0f, 1f, bulb)
            canvas.restoreToCount(halo)
            bulb.shader = null
            bulb.color = rgb(colors[ci])
            bulb.alpha = ((.32 + .68 * power) * alpha).toInt()
            canvas.drawCircle(0f, 0f, 1f, bulb)
            bulb.color = Color.WHITE
            bulb.alpha = (power * alpha).toInt()
            canvas.drawCircle(-.15f, -.19f, .52f, bulb)
            canvas.restoreToCount(save)
        }
    }
}

internal class NeonLayer(private val w: Float, private val h: Float, private val dp: Float) {
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val bounds = RectF()
    private val matrix = Matrix()
    private var gradient: SweepGradient? = null
    private var cached: NeonOptions? = null

    private fun shader(o: NeonOptions): SweepGradient {
        val first = rgb(o.first)
        val second = rgb(o.second)
        val colors = when (o.palette) {
            NeonPalette.SINGLE -> intArrayOf(first, first, first)
            NeonPalette.DUAL -> intArrayOf(first, second, first)
            NeonPalette.RAINBOW -> intArrayOf(0xFF3068, 0xFF9227, 0xFFF13A, 0x28FF88, 0x2ADFFF,
                0x465FFF, 0xC332FF, 0xFF3068).map(::rgb).toIntArray()
        }
        // A moving highlight is visible even on a single-color strip.
        if (o.motion == NeonMotion.ROTATE || o.motion == NeonMotion.FLOW) {
            val segments = 96
            val samples = IntArray(segments + 1) { i ->
                val pos = i.toFloat() / segments * (colors.size - 1)
                val idx = pos.toInt().coerceAtMost(colors.size - 2)
                val base = blendRgb(colors[idx], colors[idx + 1], pos - idx)
                val phase = i * 2 * Math.PI / segments
                val amount = if (o.motion == NeonMotion.ROTATE)
                    (.5 + .5 * cos(phase)).pow(24) else (.5 + .5 * cos(3 * phase)).pow(2)
                rgb(blendRgb(base, 0xFFFFFF, (.78 * amount).toFloat()))
            }
            return SweepGradient(w / 2, h / 2, samples, null)
        }
        return SweepGradient(w / 2, h / 2, colors, null)
    }

    fun draw(canvas: Canvas, o: NeonOptions, seconds: Double) {
        if (o.brightness == 0) return
        val prev = cached
        if (prev == null || prev.palette != o.palette || prev.first != o.first ||
            prev.second != o.second || prev.motion != o.motion) {
            gradient = shader(o)
            stroke.shader = gradient
        }
        cached = o
        val turn = seconds * (.025 + o.speed * .0038) * (if (o.reverse) -1 else 1)
        if (o.motion == NeonMotion.ROTATE || o.motion == NeonMotion.FLOW) {
            matrix.setRotate(((turn % 1) * 360).toFloat(), w / 2, h / 2)
            gradient?.setLocalMatrix(matrix)
        }
        val intensity = if (o.motion == NeonMotion.PULSE) .65 + .35 * cos(turn * Math.PI * 4) else 1.0
        val alpha = (intensity * o.brightness * 2.55).roundToInt()
        val thick = o.thickness * dp
        val pad = min(min(w, h) * .45f, o.inset * dp + thick / 2)
        bounds.set(pad, pad, w - pad, h - pad)
        val radius = min(o.radius * dp, min(bounds.width(), bounds.height()) / 2)
        if (o.glow > 0) for (i in 8 downTo 1) {
            stroke.strokeWidth = thick + dp * o.glow * i / 4f
            stroke.alpha = (alpha * (9 - i) / 62f).roundToInt()
            canvas.drawRoundRect(bounds, radius, radius, stroke)
        }
        stroke.alpha = alpha
        stroke.strokeWidth = thick
        canvas.drawRoundRect(bounds, radius, radius, stroke)
    }
}
