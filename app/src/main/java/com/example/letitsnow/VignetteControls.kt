package com.example.letitsnow

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private val textColor = Color(0xFFE2E8F0)
private val accent = Color(0xFF93C5FD)

@Composable
private fun Choices(title: Int, labels: List<Int>, index: Int, select: (Int) -> Unit) {
    Text(stringResource(title), color = textColor, fontWeight = FontWeight.SemiBold)
    labels.chunked(2).forEachIndexed { row, items ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEachIndexed { column, label ->
                val id = row * 2 + column
                val active = id == index
                val shape = RoundedCornerShape(12.dp)
                Box(
                    Modifier.weight(1f).heightIn(min = 48.dp).clip(shape)
                        .background(if (active) Color(0xFF2454AC) else Color(0xFF14213C))
                        .border(1.dp, if (active) accent else Color(0xFF263657), shape)
                        .clickable { select(id) }.padding(8.dp),
                    contentAlignment = Alignment.Center
                ) { Text(stringResource(label), color = Color.White, fontSize = 14.sp) }
            }
            if (items.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun Adjust(
    title: Int, value: Int, range: IntRange = 0..100, unit: String = "%",
    finish: () -> Unit = {}, change: (Int) -> Unit
) {
    val name = stringResource(title)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), color = textColor)
            Text("$value$unit", color = accent)
        }
        Slider(
            value = value.toFloat(), onValueChange = { change(it.roundToInt()) },
            modifier = Modifier.semantics { contentDescription = name },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            onValueChangeFinished = finish,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent,
                inactiveTrackColor = Color(0xFF384A66))
        )
    }
}

@Composable
private fun Toggle(title: Int, enabled: Boolean, change: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(title), Modifier.weight(1f), color = textColor)
        Switch(checked = enabled, onCheckedChange = change)
    }
}

@Composable
private fun Swatch(title: String, value: Int, change: (Int) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF14213C))
            .clickable { editing = true }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(28.dp).background(Color(rgb(value)), CircleShape).border(1.dp, textColor, CircleShape))
        Text(title, Modifier.weight(1f), color = textColor)
        Text("#%06X".format(value), color = accent, fontSize = 14.sp)
    }
    if (editing) {
        var color by remember(value) { mutableIntStateOf(value) }
        AlertDialog(
            onDismissRequest = { editing = false },
            containerColor = Color(0xFF0B132B),
            title = { Text(stringResource(R.string.vg_edit), color = textColor) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Box(Modifier.fillMaxWidth().height(54.dp).background(Color(rgb(color)), RoundedCornerShape(12.dp)))
                    Spacer(Modifier.height(12.dp))
                    listOf(R.string.vg_red, R.string.vg_green, R.string.vg_blue).forEachIndexed { i, label ->
                        val shift = 16 - i * 8
                        Adjust(label, (color shr shift) and 255, 0..255, "") {
                            color = (color and (255 shl shift).inv()) or (it shl shift)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { editing = false; change(color) }) {
                    Text(stringResource(android.R.string.ok), color = accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { editing = false }) {
                    Text(stringResource(android.R.string.cancel), color = textColor)
                }
            }
        )
    }
}

@Composable
internal fun VignetteControls(
    style: VignetteStyle, options: VignetteOptions, enabled: Boolean,
    selectStyle: (VignetteStyle) -> Unit, change: (VignetteOptions) -> Unit,
    save: (VignetteOptions) -> Unit, finish: () -> Unit, preview: () -> Unit
) {
    Choices(R.string.settings_vignette_style_label, VignetteStyle.entries.map { it.titleRes }, style.ordinal) {
        selectStyle(VignetteStyle.entries[it])
    }
    Text(stringResource(style.descriptionRes), color = Color(0xFFADBDD6), fontSize = 13.sp)
    if (enabled) {
        OutlinedButton(onClick = preview, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.vg_preview), color = accent)
        }
    }
    key(style) {
        when (style) {
            VignetteStyle.FROST_PATTERNS -> {
                val f = options.frost
                Adjust(R.string.vg_coverage, f.coverage, finish = finish) { change(options.copy(frost = f.copy(coverage = it))) }
                Adjust(R.string.vg_opacity, f.opacity, finish = finish) { change(options.copy(frost = f.copy(opacity = it))) }
                Toggle(R.string.vg_sync, f.sync) { save(options.copy(frost = f.copy(sync = it))) }
                if (!f.sync) Swatch(stringResource(R.string.vg_frost_color), f.color) {
                    save(options.copy(frost = f.copy(color = it)))
                }
                Toggle(R.string.vg_grow, f.grow) { save(options.copy(frost = f.copy(grow = it))) }
                if (f.grow) Adjust(R.string.vg_seconds, f.seconds, 5..300, "", finish) {
                    change(options.copy(frost = f.copy(seconds = it)))
                }
            }
            VignetteStyle.CHRISTMAS_LIGHTS -> {
                val l = options.lights
                fun set(v: LightOptions) = save(options.copy(lights = v))
                Choices(R.string.vg_palette, listOf(R.string.vg_warm, R.string.vg_cool, R.string.vg_gold,
                    R.string.vg_classic, R.string.vg_multi, R.string.vg_custom), l.palette.ordinal) {
                    set(l.copy(palette = LightPalette.entries[it]))
                }
                if (l.palette == LightPalette.CUSTOM) {
                    l.custom.forEachIndexed { i, color ->
                        Swatch(stringResource(R.string.vg_color, i + 1), color) { newColor ->
                            set(l.copy(custom = l.custom.toMutableList().apply { this[i] = newColor }))
                        }
                    }
                    Row(Modifier.fillMaxWidth()) {
                        if (l.custom.size < 5) TextButton(onClick = { set(l.copy(custom = l.custom + 0xFFF1C4)) }) {
                            Text(stringResource(R.string.vg_add), color = accent)
                        }
                        if (l.custom.size > 1) TextButton(onClick = { set(l.copy(custom = l.custom.dropLast(1))) }) {
                            Text(stringResource(R.string.vg_remove), color = accent)
                        }
                    }
                }
                Choices(R.string.vg_motion, listOf(R.string.vg_still, R.string.vg_twinkle, R.string.vg_chase,
                    R.string.vg_random, R.string.vg_alternate), l.motion.ordinal) { set(l.copy(motion = LightMotion.entries[it])) }
                if (l.motion != LightMotion.STILL) Adjust(R.string.vg_speed, l.speed, 1..100, finish = finish) {
                    change(options.copy(lights = l.copy(speed = it)))
                }
                Adjust(R.string.vg_density, l.density, finish = finish) { change(options.copy(lights = l.copy(density = it))) }
                Adjust(R.string.vg_size, l.size, finish = finish) { change(options.copy(lights = l.copy(size = it))) }
                Adjust(R.string.vg_brightness, l.brightness, finish = finish) { change(options.copy(lights = l.copy(brightness = it))) }
            }
            VignetteStyle.NEON -> {
                val n = options.neon
                fun set(v: NeonOptions) = save(options.copy(neon = v))
                fun edit(v: NeonOptions) = change(options.copy(neon = v))
                Choices(R.string.vg_palette, listOf(R.string.vg_single, R.string.vg_dual, R.string.vg_rainbow),
                    n.palette.ordinal) { set(n.copy(palette = NeonPalette.entries[it])) }
                if (n.palette != NeonPalette.RAINBOW) Swatch(stringResource(R.string.vg_color, 1), n.first) {
                    set(n.copy(first = it))
                }
                if (n.palette == NeonPalette.DUAL) Swatch(stringResource(R.string.vg_color, 2), n.second) {
                    set(n.copy(second = it))
                }
                Choices(R.string.vg_motion, listOf(R.string.vg_still, R.string.vg_pulse, R.string.vg_rotate,
                    R.string.vg_flow), n.motion.ordinal) { set(n.copy(motion = NeonMotion.entries[it])) }
                if (n.motion == NeonMotion.ROTATE || n.motion == NeonMotion.FLOW)
                    Toggle(R.string.vg_reverse, n.reverse) { set(n.copy(reverse = it)) }
                if (n.motion != NeonMotion.STILL)
                    Adjust(R.string.vg_speed, n.speed, 1..100, finish = finish) { edit(n.copy(speed = it)) }
                Adjust(R.string.vg_brightness, n.brightness, finish = finish) { edit(n.copy(brightness = it)) }
                Adjust(R.string.vg_thickness, n.thickness, 1..8, " dp", finish) { edit(n.copy(thickness = it)) }
                Adjust(R.string.vg_glow, n.glow, 0..32, " dp", finish) { edit(n.copy(glow = it)) }
                Adjust(R.string.vg_radius, n.radius, 0..64, " dp", finish) { edit(n.copy(radius = it)) }
                Adjust(R.string.vg_inset, n.inset, 0..36, " dp", finish) { edit(n.copy(inset = it)) }
            }
            VignetteStyle.AURORA -> {
                val a = options.aurora
                Swatch(stringResource(R.string.vg_color, 1), a.first) { save(options.copy(aurora = a.copy(first = it))) }
                Swatch(stringResource(R.string.vg_color, 2), a.second) { save(options.copy(aurora = a.copy(second = it))) }
                Adjust(R.string.vg_height, a.height, 8..45, finish = finish) { change(options.copy(aurora = a.copy(height = it))) }
                Adjust(R.string.vg_opacity, a.opacity, finish = finish) { change(options.copy(aurora = a.copy(opacity = it))) }
                Adjust(R.string.vg_speed, a.speed, 1..100, finish = finish) { change(options.copy(aurora = a.copy(speed = it))) }
            }
        }
        TextButton(onClick = { save(options.reset(style)) }) {
            Text(stringResource(R.string.vg_reset), color = accent)
        }
    }
}
