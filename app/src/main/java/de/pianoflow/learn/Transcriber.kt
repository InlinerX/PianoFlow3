package de.pianoflow.learn

import de.pianoflow.audio.SpectrumAnalyzer
import de.pianoflow.domain.*
import kotlin.math.*

class RawNote(val onset: Double, val end: Double, val midi: Int)
class TranscribeRaw(val notes: List<RawNote>, val onsets: List<Double>, val candidates: List<Int>, val durationSec: Double, val truncated: Boolean)

/**
 * Aufnahme -> Noten: Anschläge finden, je Anschlag die Töne bestimmen (ungeführte Erkennung, zwei Fenster müssen übereinstimmen),
 * Tondauer bis zum nächsten Anschlag (klingt der Ton vorher deutlich ab, kürzer), Tempo-Kandidaten aus dem Raster der Anschläge.
 * Danach `quantize` (schnell, beliebig oft mit anderen Einstellungen): Raster, Taktart, Handtrennung, Tonart.
 * Am besten: einstimmige Melodien oder einfache Akkorde, ruhige Aufnahme. Dichte Akkorde/Oktaven und sehr schnelle Läufe werden ungenau.
 */
object Transcriber {
    private val allowed = doubleArrayOf(0.25, 0.5, 0.75, 1.0, 1.5, 2.0, 3.0, 4.0)
    private const val WINDOW = 8192

    private fun segEnd(x: FloatArray, t: Double, sr: Int): FloatArray {
        val e = (t * sr).toInt().coerceIn(0, x.size)
        val out = FloatArray(WINDOW)
        if (e >= WINDOW) System.arraycopy(x, e - WINDOW, out, 0, WINDOW) else System.arraycopy(x, 0, out, WINDOW - e, e)
        return out
    }

    fun detect(x: FloatArray, sr: Int, truncated: Boolean = false, onProgress: (Float) -> Unit = {}): TranscribeRaw {
        val det = SpectrumAnalyzer(sr)
        val ons = OnsetDetector.detect(x, sr)
        val raw = ArrayList<RawNote>()
        for ((i, o) in ons.withIndex()) {
            if (i % 4 == 0) onProgress(i / ons.size.coerceAtLeast(1).toFloat())
            val nxt = ons.getOrNull(i + 1) ?: (o + 1.0)
            val sets = doubleArrayOf(0.20, 0.27).map { dt ->
                det.analyze(segEnd(x, o + dt, sr)).filter { it.strength >= 0.3 }.associate { it.midi to it.strength }
            }
            val both = sets[0].keys.filter { it in sets[1] }.sortedByDescending { sets[0][it] }.take(5)
            if (both.isEmpty()) continue
            val set = both.toSet()
            val checkSustain = i + 1 < ons.size && nxt - o > 0.35
            val lp = if (checkSustain) det.levelsDb(segEnd(x, o + 0.2, sr), set) else emptyMap()
            val lq = if (checkSustain) det.levelsDb(segEnd(x, nxt - 0.03, sr), set) else emptyMap()
            for (m in both) {
                val end = when {
                    i + 1 >= ons.size -> o + 1.0
                    !checkSustain -> nxt
                    (lq[m] ?: -120.0) >= (lp[m] ?: -120.0) - 20.0 -> nxt
                    else -> o + 0.6 * (nxt - o)
                }
                raw += RawNote(o, end, m)
            }
        }
        onProgress(1f)
        val c = candidates(ons)
        return TranscribeRaw(raw, ons, c, x.size.toDouble() / sr, truncated)
    }

    /** Tempo-Kandidaten (BPM, Viertel = ein Schlag): wie gut passen die Anschläge auf ein Achtel-Raster? Beste 5, mindestens 8 % auseinander. */
    fun candidates(ons: List<Double>): List<Int> {
        if (ons.size < 3) return listOf(90)
        val t0 = ons[0]
        val scored = (40..180).map { b ->
            val g = 60.0 / b / 2
            val err = ons.map { t -> val f = ((t - t0) % g) / g; min(f, 1 - f) }.average() + 0.02 * abs(ln(b / 90.0) / ln(2.0))
            b to err
        }.sortedBy { it.second }
        val pick = ArrayList<Int>()
        for ((b, _) in scored) { if (pick.all { abs(b.toDouble() / it - 1) > 0.08 }) pick += b; if (pick.size == 5) break }
        return pick
    }

    fun defaultBpm(c: List<Int>): Int = c.firstOrNull { it in 60..110 } ?: c.first()

    /** `grid` = Teilung pro Schlag (2 = Achtel, 4 = Sechzehntel). Töne ab `split` (MIDI) rechte Hand, darunter linke. */
    fun quantize(raw: TranscribeRaw, bpm: Int, grid: Int, sig: String, split: Int, title: String, id: String): Song {
        if (raw.notes.isEmpty()) return Song(id, title, "", "", "Eigene", bpm, sig, "C-Dur", emptyList(), (System.currentTimeMillis() / 1000).toInt(), "Nichts erkannt")
        val t0 = raw.notes.minOf { it.onset }; val spb = 60.0 / bpm
        class Q(val midi: Int, val start: Double, var dur: Double, val hand: Hand)
        val qs = raw.notes.map { n ->
            val st = (n.onset - t0) / spb * grid
            val en = (n.end - t0) / spb * grid
            val s = st.roundToInt().toDouble() / grid
            val d = (en.roundToInt().toDouble() / grid - s).coerceAtLeast(1.0 / grid)
            Q(n.midi, s, allowed.minByOrNull { abs(it - d) }!!, if (n.midi >= split) Hand.RIGHT else Hand.LEFT)
        }.distinctBy { Triple(it.midi, it.start, it.hand) }
        for (h in Hand.values()) {   // je Hand einstimmig/Akkord: Ton endet spätestens beim nächsten Anschlag
            val starts = qs.filter { it.hand == h }.map { it.start }.distinct().sorted()
            for (q in qs.filter { it.hand == h }) {
                val next = starts.firstOrNull { it > q.start + 1e-9 } ?: continue
                val gap = next - q.start
                if (q.dur > gap + 1e-9) q.dur = allowed.lastOrNull { it <= gap + 1e-9 } ?: 0.25
            }
        }
        val notes = qs.map { NoteEvent(it.midi, it.start, it.dur, it.hand) }.sortedWith(compareBy({ it.startBeat }, { it.midi }))
        return Song(id, title, "", "", "Eigene", bpm, sig, guessKey(notes), notes, (System.currentTimeMillis() / 1000).toInt(),
            "Aus einer Aufnahme umgewandelt – bitte im Editor prüfen")
    }

    /** Tonart mit den wenigsten Fremdtönen (bei Gleichstand weniger Vorzeichen); Moll, wenn der letzte Ton der Moll-Grundton ist. */
    fun guessKey(notes: List<NoteEvent>): String {
        if (notes.isEmpty()) return "C-Dur"
        val scale = intArrayOf(0, 2, 4, 5, 7, 9, 11)
        val best = (-6..6).maxWithOrNull(compareBy<Int> { f ->
            val tonic = ((f * 7) % 12 + 12) % 12
            notes.count { n -> ((n.midi - tonic) % 12 + 12) % 12 in scale }
        }.thenBy { -abs(it) })!!
        val tonic = ((best * 7) % 12 + 12) % 12
        val last = notes.maxByOrNull { it.startBeat }!!.midi % 12
        return if (last == (tonic + 9) % 12 && last != tonic) Keys.name(best, true) else Keys.name(best, false)
    }
}

