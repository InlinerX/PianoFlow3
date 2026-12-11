package de.pianoflow.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import de.pianoflow.data.Effect
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import kotlin.random.Random

private class Flake(val x: Float, val y: Float, val speed: Float, val size: Float, val phase: Float, val sway: Float)

/** Sanfter Schneefall über der ganzen App. Fängt keine Berührungen ab. */
@Composable
fun SnowOverlay(modifier: Modifier = Modifier, count: Int = 70) {
    val flakes = remember {
        List(count) {
            Flake(Random.nextFloat(), Random.nextFloat(), 0.04f + Random.nextFloat() * 0.07f, 1.5f + Random.nextFloat() * 3.0f,
                Random.nextFloat() * 6.28f, 0.01f + Random.nextFloat() * 0.025f)
        }
    }
    var nanos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) withFrameNanos { n -> if (last != 0L) nanos += n - last; last = n }
    }
    Canvas(modifier) {
        val sec = nanos / 1_000_000_000f
        for (f in flakes) {
            val fy = (f.y + sec * f.speed) % 1f
            val fx = (f.x + sin(sec * 0.8f + f.phase) * f.sway + 1f) % 1f
            val c = Offset(fx * size.width, fy * size.height)
            val r = f.size.dp.toPx()
            drawCircle(Color(0xFF9EC5EE).copy(alpha = 0.45f), r + 1.2f, c)   // zarter Rand, damit Schnee auch auf hellem Grund sichtbar ist
            drawCircle(Color.White.copy(alpha = 0.95f), r, c)
        }
    }
}


private class Bit(val x: Float, val y: Float, val speed: Float, val size: Float, val phase: Float, val sway: Float, val kind: Int)

@Composable
private fun rememberNanos(): State<Long> {
    val st = remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) withFrameNanos { n -> if (last != 0L) st.value += n - last; last = n }
    }
    return st
}

/** Effekt des gewählten Designs (Schnee, Eier, Herzen, Konfetti …). Fängt keine Berührungen ab. */
@Composable
fun EffectOverlay(effect: Effect, modifier: Modifier = Modifier) {
    when {
        effect == Effect.NONE -> {}
        effect == Effect.SNOW -> SnowOverlay(modifier)
        effect.confetti.isNotEmpty() -> ConfettiOverlay(effect.confetti.map { Color(it) }, modifier)
        else -> EmojiOverlay(effect.emojis, effect.rise, modifier)
    }
}

@Composable
private fun EmojiOverlay(emojis: List<String>, rise: Boolean, modifier: Modifier) {
    val bits = remember(emojis) {
        List(22) { Bit(Random.nextFloat(), Random.nextFloat(), 0.03f + Random.nextFloat() * 0.05f, 14f + Random.nextFloat() * 14f, Random.nextFloat() * 6.28f, 0.01f + Random.nextFloat() * 0.02f, Random.nextInt(emojis.size)) }
    }
    val t = rememberNanos()
    val paint = remember { android.graphics.Paint().apply { isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER; alpha = 215 } }
    Canvas(modifier) {
        val sec = t.value / 1_000_000_000f
        val nc = drawContext.canvas.nativeCanvas
        for (b in bits) {
            val p = (b.y + sec * b.speed) % 1f
            val fy = if (rise) 1f - p else p
            val fx = (b.x + sin(sec * 0.8f + b.phase) * b.sway + 1f) % 1f
            paint.textSize = b.size.dp.toPx()
            nc.drawText(emojis[b.kind], fx * size.width, fy * size.height, paint)
        }
    }
}

@Composable
private fun ConfettiOverlay(colors: List<Color>, modifier: Modifier) {
    val bits = remember(colors) {
        List(60) { Bit(Random.nextFloat(), Random.nextFloat(), 0.05f + Random.nextFloat() * 0.08f, 3f + Random.nextFloat() * 4f, Random.nextFloat() * 6.28f, 0.01f + Random.nextFloat() * 0.03f, Random.nextInt(colors.size)) }
    }
    val t = rememberNanos()
    Canvas(modifier) {
        val sec = t.value / 1_000_000_000f
        for (b in bits) {
            val fy = (b.y + sec * b.speed * 1.6f) % 1f
            val fx = (b.x + sin(sec * 1.2f + b.phase) * b.sway + 1f) % 1f
            val c = Offset(fx * size.width, fy * size.height)
            val w = b.size.dp.toPx()
            rotate(degrees = (sec * 120f * (b.phase - 3f) + b.phase * 57f) % 360f, pivot = c) {
                drawRect(colors[b.kind], Offset(c.x - w, c.y - w * 0.5f), Size(w * 2f, w))
            }
        }
    }
}
