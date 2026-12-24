package com.example.letitsnow

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

enum class LightPalette { WARM, COOL, GOLD, CLASSIC, MULTI, CUSTOM }
enum class LightMotion { STILL, TWINKLE, CHASE, RANDOM, ALTERNATE }
enum class NeonPalette { SINGLE, DUAL, RAINBOW }
enum class NeonMotion { STILL, PULSE, ROTATE, FLOW }

data class FrostOptions(
    val coverage: Int = 30,
    val opacity: Int = 80,
    val color: Int = 0xD5EEFF,
    val sync: Boolean = false,
    val grow: Boolean = false,
    val seconds: Int = 60
) {
    fun tint(theme: SnowColorTheme): Int = if (!sync) color else when (theme) {
        SnowColorTheme.WHITE -> 0xDBF1FF
        SnowColorTheme.SCARLET -> 0xFF8080
        SnowColorTheme.PINK -> 0xFFA0D2
        SnowColorTheme.BLACK -> 0x64748B
    }
}

data class LightOptions(
    val palette: LightPalette = LightPalette.CLASSIC,
    val custom: List<Int> = listOf(0xFF3020, 0xFFD044, 0x32DF85),
    val motion: LightMotion = LightMotion.TWINKLE,
    val density: Int = 72,
    val size: Int = 50,
    val brightness: Int = 90,
    val speed: Int = 45
) {
    fun colors(): List<Int> = when (palette) {
        LightPalette.WARM -> listOf(0xFFDC9C, 0xFFF4CD, 0xFFC06A)
        LightPalette.COOL -> listOf(0xB0DFFF, 0xFAFFFF, 0x7CB7FF)
        LightPalette.GOLD -> listOf(0xFF9D18, 0xFFDB53, 0xFFB524)
        LightPalette.CLASSIC -> listOf(0xFFBB44, 0xFF3920, 0xFFDE80, 0x43CD70, 0xFFAA28)
        LightPalette.MULTI -> listOf(0xFF3425, 0x40DE8A, 0xFFC53A, 0x438AFF, 0xFF63AC)
        LightPalette.CUSTOM -> custom
    }
}

data class NeonOptions(
    val palette: NeonPalette = NeonPalette.DUAL,
    val first: Int = 0x00E5FF,
    val second: Int = 0xCD32FF,
    val motion: NeonMotion = NeonMotion.ROTATE,
    val reverse: Boolean = false,
    val speed: Int = 32,
    val brightness: Int = 85,
    val thickness: Int = 2,
    val glow: Int = 13,
    val radius: Int = 21,
    val inset: Int = 4
)

data class AuroraOptions(
    val height: Int = 22,
    val opacity: Int = 72,
    val speed: Int = 28,
    val first: Int = 0x33F7BD,
    val second: Int = 0x917AFF
)

data class VignetteOptions(
    val frost: FrostOptions = FrostOptions(),
    val lights: LightOptions = LightOptions(),
    val neon: NeonOptions = NeonOptions(),
    val aurora: AuroraOptions = AuroraOptions()
)

// Persist enum names, never UI positions. Colors are always 24-bit RGB.
internal object VignettePreferences {
    private const val RGB = 0xFFFFFF
    private val custom = stringPreferencesKey("lights_custom")
    private val sync = booleanPreferencesKey("frost_sync")
    private val grow = booleanPreferencesKey("frost_grow")
    private val reverse = booleanPreferencesKey("neon_reverse")
    private val lightPalette = stringPreferencesKey("lights_palette")
    private val lightMotion = stringPreferencesKey("lights_motion")
    private val neonPalette = stringPreferencesKey("neon_palette")
    private val neonMotion = stringPreferencesKey("neon_motion")

    fun read(p: Preferences, oldSize: VignetteSize): VignetteOptions {
        val values = p.asMap()
        fun number(name: String, fallback: Int, lo: Int = 0, hi: Int = 100) =
            (values[intPreferencesKey(name)] as? Int)?.coerceIn(lo, hi) ?: fallback
        fun <T : Enum<T>> option(key: Preferences.Key<String>, choices: List<T>, fallback: T) =
            choices.firstOrNull { it.name == values[key] } ?: fallback
        val f = FrostOptions()
        val l = LightOptions()
        val n = NeonOptions()
        val a = AuroraOptions()
        val colors = (values[custom] as? String)?.split(',')?.mapNotNull {
            it.toIntOrNull()?.takeIf { rgb -> rgb in 0..RGB }
        }?.take(5)?.ifEmpty { null } ?: l.custom
        return VignetteOptions(
            f.copy(
                coverage = number("frost_coverage", if (oldSize == VignetteSize.MEDIUM) 75 else f.coverage),
                opacity = number("frost_opacity", f.opacity),
                color = number("frost_color", f.color, 0, RGB),
                sync = values[sync] as? Boolean ?: f.sync,
                grow = values[grow] as? Boolean ?: f.grow,
                seconds = number("frost_seconds", f.seconds, 5, 300)
            ),
            l.copy(
                palette = option(lightPalette, LightPalette.entries, l.palette),
                custom = colors, motion = option(lightMotion, LightMotion.entries, l.motion),
                density = number("lights_density", l.density), size = number("lights_size", l.size),
                brightness = number("lights_brightness", l.brightness), speed = number("lights_speed", l.speed, 1)
            ),
            n.copy(
                palette = option(neonPalette, NeonPalette.entries, n.palette),
                first = number("neon_first", n.first, 0, RGB), second = number("neon_second", n.second, 0, RGB),
                motion = option(neonMotion, NeonMotion.entries, n.motion),
                reverse = values[reverse] as? Boolean ?: n.reverse,
                speed = number("neon_speed", n.speed, 1), brightness = number("neon_brightness", n.brightness),
                thickness = number("neon_thickness", n.thickness, 1, 8), glow = number("neon_glow", n.glow, 0, 32),
                radius = number("neon_radius", n.radius, 0, 64), inset = number("neon_inset", n.inset, 0, 36)
            ),
            a.copy(
                height = number("aurora_height", a.height, 8, 45),
                opacity = number("aurora_opacity", a.opacity), speed = number("aurora_speed", a.speed, 1),
                first = number("aurora_first", a.first, 0, RGB), second = number("aurora_second", a.second, 0, RGB)
            )
        )
    }

    fun write(p: MutablePreferences, v: VignetteOptions) {
        fun put(key: String, value: Int) { p[intPreferencesKey(key)] = value }
        with(v.frost) {
            put("frost_coverage", coverage)
            put("frost_opacity", opacity)
            put("frost_color", color)
            p[VignettePreferences.sync] = sync
            p[VignettePreferences.grow] = grow
            put("frost_seconds", seconds)
        }
        with(v.lights) {
            p[lightPalette] = palette.name
            p[lightMotion] = motion.name
            p[VignettePreferences.custom] = custom.joinToString(",")
            put("lights_density", density)
            put("lights_size", size)
            put("lights_brightness", brightness)
            put("lights_speed", speed)
        }
        with(v.neon) {
            p[neonPalette] = palette.name
            p[neonMotion] = motion.name
            p[VignettePreferences.reverse] = reverse
            put("neon_first", first)
            put("neon_second", second)
            put("neon_speed", speed)
            put("neon_brightness", brightness)
            put("neon_thickness", thickness)
            put("neon_glow", glow)
            put("neon_radius", radius)
            put("neon_inset", inset)
        }
        with(v.aurora) {
            put("aurora_height", height)
            put("aurora_opacity", opacity)
            put("aurora_speed", speed)
            put("aurora_first", first)
            put("aurora_second", second)
        }
    }
}

internal fun VignetteOptions.reset(style: VignetteStyle): VignetteOptions = when (style) {
    VignetteStyle.FROST_PATTERNS -> copy(frost = FrostOptions())
    VignetteStyle.CHRISTMAS_LIGHTS -> copy(lights = LightOptions())
    VignetteStyle.NEON -> copy(neon = NeonOptions())
    VignetteStyle.AURORA -> copy(aurora = AuroraOptions())
}
