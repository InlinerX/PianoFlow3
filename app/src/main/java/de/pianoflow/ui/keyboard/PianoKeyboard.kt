package de.pianoflow.ui.keyboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput

private val BLACK = setOf(1, 3, 6, 8, 10)
private val SELECTED = Color(0xFFFF9800)
val KeyPlayingColor = Color(0xFF2E9E5B)   // Ton klingt gerade (grün)
val KeyDueColor = Color(0xFFFFB74D)       // Ton ist als Nächstes dran (orange)
val KeyWrongColor = Color(0xFFD32F2F)     // falscher Ton (rot)

/**
 * Zeichnet Tasten; Antippen löst onKey(midi) aus.
 * Farben (Vorrang von oben): wrong rot · playing grün · highlighted blau (richtig gespielt) · due orange (dran) · selected.
 * Jede Taste trägt klein ihren Notennamen (C-Tasten mit Oktavzahl, z. B. C4).
 */
@Composable
fun PianoKeyboard(modifier: Modifier = Modifier, first: Int = 48, last: Int = 83,
                  highlighted: Set<Int> = emptySet(), highlightColor: Color = Color(0xFF2F5BEA),
                  playing: Set<Int> = emptySet(), due: Set<Int> = emptySet(), wrong: Set<Int> = emptySet(),
                  labels: Boolean = true, selected: Int? = null,
                  onKey: (Int) -> Unit) {
    val paint = remember { android.graphics.Paint().apply { isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER; isFakeBoldText = true } }
    val whites = (first..last).filter { it % 12 !in BLACK }
    fun layout(w: Float, h: Float): List<Triple<Int, Rect, Boolean>> {
        val kw = w / whites.size
        val out = ArrayList<Triple<Int, Rect, Boolean>>()
        whites.forEachIndexed { i, m -> out += Triple(m, Rect(i * kw, 0f, (i + 1) * kw, h), false) }
        (first..last).filter { it % 12 in BLACK }.forEach { m ->
            val i = whites.indexOfLast { it < m }
            val cx = (i + 1) * kw
            out += Triple(m, Rect(cx - kw * 0.3f, 0f, cx + kw * 0.3f, h * 0.62f), true)
        }
        return out
    }
    fun fill(m: Int, base: Color): Color = when {
        m in wrong -> KeyWrongColor
        m in playing -> KeyPlayingColor
        m in highlighted -> highlightColor
        m in due -> KeyDueColor
        m == selected -> SELECTED
        else -> base
    }
    fun lit(m: Int) = m in wrong || m in playing || m in highlighted || m in due || m == selected
    Canvas(modifier.pointerInput(first, last) {
        detectTapGestures(onPress = { pos ->
            val keys = layout(size.width.toFloat(), size.height.toFloat())
            val hit = keys.filter { it.third }.firstOrNull { it.second.contains(pos) }
                ?: keys.firstOrNull { !it.third && it.second.contains(pos) }
            hit?.let { onKey(it.first) }
        })
    }) {
        val keys = layout(size.width, size.height)
        keys.filter { !it.third }.forEach { (m, r, _) ->
            drawRect(fill(m, Color.White), r.topLeft, r.size)
            drawRect(Color(0xFF888888), r.topLeft, r.size, style = Stroke(1.5f))
        }
        keys.filter { it.third }.forEach { (m, r, _) ->
            drawRect(fill(m, Color(0xFF1A1A1A)), r.topLeft, r.size)
        }
        if (labels) {   // kleiner Notenname auf jeder Taste
            val nc = drawContext.canvas.nativeCanvas
            val kw = size.width / whites.size
            keys.filter { !it.third }.forEach { (m, r, _) ->
                paint.textSize = minOf(11.sp.toPx(), kw * 0.42f)
                paint.color = if (lit(m)) 0xFFFFFFFF.toInt() else 0xFF333333.toInt()
                nc.drawText(NoteNames.short(m) + if (m % 12 == 0) "${m / 12 - 1}" else "", r.center.x, r.bottom - 6.dp.toPx(), paint)
            }
            keys.filter { it.third }.forEach { (m, r, _) ->
                paint.textSize = minOf(8.sp.toPx(), kw * 0.32f)
                paint.color = 0xFFFFFFFF.toInt()
                nc.drawText(NoteNames.short(m), r.center.x, r.bottom - 5.dp.toPx(), paint)
            }
        }
    }
}
