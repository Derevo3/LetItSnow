package com.example.letitsnow

import android.graphics.Canvas
import kotlin.math.*

internal fun rgb(value: Int) = value or (0xFF shl 24)

internal fun blendRgb(a: Int, b: Int, amount: Float): Int {
    fun channel(shift: Int): Int {
        val x = (a shr shift) and 255
        val y = (b shr shift) and 255
        return (x + (y - x) * amount).roundToInt().coerceIn(0, 255)
    }
    return (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
}

internal class FrostClock {
    private var start = -1L
    fun reset() { start = -1L }

    fun level(value: FrostOptions, now: Long): Int {
        if (!value.grow) {
            reset()
            return value.coverage
        }
        if (start < 0 || now < start) start = now
        val progress = (now - start) / (value.seconds * 1_000_000_000.0)
        return (progress.coerceIn(0.0, 1.0) * value.coverage).roundToInt()
    }
}

/** Each surface keeps only the active style. Geometry is rebuilt on resize, not on each frame. */
class SnowVignette {
    private var w = 0f
    private var h = 0f
    private var dp = 1f
    private var active: VignetteStyle? = null
    private val clock = FrostClock()
    private var frost: FrostLayer? = null
    private var lights: GarlandLayer? = null
    private var neon: NeonLayer? = null
    private var aurora: AuroraLayer? = null

    fun setSize(width: Float, height: Float, screenDensity: Float) {
        if (w == width && h == height && dp == screenDensity) return
        w = width
        h = height
        dp = screenDensity
        frost = null
        lights = null
        neon = null
        aurora = null
    }

    fun clear() {
        if (active == null) return
        active = null
        clock.reset()
        frost = null
        lights = null
        neon = null
        aurora = null
    }

    fun draw(canvas: Canvas, settings: SnowSettings, frameTimeNanos: Long) {
        if (w <= 0 || h <= 0 || dp <= 0) return
        val style = settings.vignetteStyle
        if (active != style) {
            clear()
            active = style
        }
        val options = settings.vignette
        // Keep phase precision even after weeks of uptime.
        val seconds = frameTimeNanos / 1e9
        when (style) {
            VignetteStyle.FROST_PATTERNS -> {
                val f = options.frost
                val level = clock.level(f, frameTimeNanos)
                if (f.opacity == 0) return
                val layer = frost ?: FrostLayer(w, h).also { frost = it }
                layer.draw(canvas, level, f.opacity, f.tint(settings.colorTheme))
            }
            VignetteStyle.CHRISTMAS_LIGHTS -> {
                val layer = lights ?: GarlandLayer(w, h, dp).also { lights = it }
                layer.draw(canvas, options.lights, seconds)
            }
            VignetteStyle.NEON -> {
                val layer = neon ?: NeonLayer(w, h, dp).also { neon = it }
                layer.draw(canvas, options.neon, seconds)
            }
            VignetteStyle.AURORA -> {
                val layer = aurora ?: AuroraLayer(w, h).also { aurora = it }
                layer.draw(canvas, options.aurora, seconds)
            }
        }
    }
}
