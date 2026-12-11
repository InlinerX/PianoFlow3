package de.pianoflow.learn

import de.pianoflow.audio.SpectrumAnalyzer
import de.pianoflow.domain.*
import de.pianoflow.ui.sheet.measureBeats
import kotlin.math.*

data class StepResult(val index: Int, val beat: Double, val notes: List<NoteEvent>, val timeSec: Double?, val devSec: Double?, val measure: Int) {
    val played get() = timeSec != null
}
data class ExtraNote(val timeSec: Double, val midi: Int, val measure: Int)
data class MeasureStat(val measure: Int, val total: Int, val missed: Int, val extras: Int, val late: Int, val early: Int) {
    val problems get() = missed + extras + late + early
}
data class CompareResult(
    val steps: List<StepResult>, val extras: List<ExtraNote>, val tempoBpm: Double?, val steadyMs: Double?,
    val trend: Int, val perMeasure: List<MeasureStat>, val durationSec: Double, val truncated: Boolean,
    val lateCount: Int, val earlyCount: Int,
) {
    val hits get() = steps.count { it.played }
    val missed get() = steps.size - hits
}

/**
 * Vergleicht eine Aufnahme mit den Noten eines Liedes:
 * 1) Anschläge finden (Spektralfluss), 2) je Anschlag die gezielte Tonerkennung auf die nächsten erwarteten Schritte,
 * 3) Schritte der Reihe nach zuordnen (Auslassungen werden übersprungen, Zusatztöne gezählt),
 * 4) Tempo/Gleichmäßigkeit aus den Anschlagzeiten (Median-Schätzung, robust gegen Ausreißer).
 * Grenzen: Töne kürzer als ca. 0.1 s hintereinander (Triller, sehr schnelle Läufe) werden nicht getrennt; Hall/Pedal stört.
 */
object RecordingAnalyzer {
    private class RStep(val beat: Double, val notes: List<NoteEvent>) { val midis = notes.map { it.midi }.toSet() }
    private val harm = setOf(12, 19, 24, 28, 31, 34, 36)
    private const val WINDOW = 8192

    private fun segEnd(x: FloatArray, t: Double, sr: Int): FloatArray {
        val e = (t * sr).toInt().coerceIn(0, x.size)
        val out = FloatArray(WINDOW)
        if (e >= WINDOW) System.arraycopy(x, e - WINDOW, out, 0, WINDOW) else System.arraycopy(x, 0, out, WINDOW - e, e)
        return out
    }

    fun analyze(x: FloatArray, sampleRate: Int, song: Song, hands: Set<Hand>, truncated: Boolean = false, onProgress: (Float) -> Unit = {}): CompareResult {
        val mb = measureBeats(song.timeSig)
        val steps = song.notes.filter { it.hand in hands }.groupBy { it.startBeat }.toSortedMap().map { RStep(it.key, it.value) }
        val det = SpectrumAnalyzer(sampleRate)
        val ons = OnsetDetector.detect(x, sampleRate)
        val look = 3
        var s = 0
        val matched = ArrayList<Pair<Int, Double>>()
        val extrasRaw = ArrayList<Pair<Double, Int>>()
        val recent = ArrayList<Pair<Double, Set<Int>>>()
        for ((oi, o) in ons.withIndex()) {
            if (oi % 8 == 0) onProgress(oi / ons.size.coerceAtLeast(1).toFloat())
            if (s >= steps.size) break
            val cand = (s until min(s + look, steps.size)).toList()
            val union = cand.flatMap { steps[it].midis }.toSet()
            val ring = recent.filter { o - it.first < 1.5 }.flatMap { it.second }.toSet()
            val res = doubleArrayOf(0.20, 0.27).map { det.analyze(segEnd(x, o + it, sampleRate), union, ring) }
            val all2 = res.map { r -> r.map { it.midi }.toSet() }
            val strong2 = res.map { r -> r.filter { it.strength >= 0.35 }.map { it.midi }.toSet() }
            fun wrongNotes(): Set<Int> {
                val allowed = union + ring
                return (strong2[0] intersect strong2[1]).filter { m -> m !in allowed && allowed.none { (m - it) in harm } }.toSet()
            }
            var pick = -1; var fallback = -1
            for (k in cand) {
                val need = steps[k].midis
                if (!(all2[0].containsAll(need) || all2[1].containsAll(need))) continue
                val shared = need intersect ring
                if (k > s && shared.isNotEmpty()) continue          // Vorgriff nur mit Tönen, die nicht schon nachklingen
                if (shared.isNotEmpty()) {                           // gleicher Ton klingt noch: Pegel muss durch neuen Anschlag steigen
                    val lp = det.levelsDb(segEnd(x, o - 0.01, sampleRate), shared)
                    val lq = det.levelsDb(segEnd(x, o + 0.20, sampleRate), shared)
                    if (!shared.all { (lq[it] ?: -120.0) - (lp[it] ?: -120.0) >= 1.0 }) { if (k == s && fallback < 0) fallback = k; continue }
                }
                pick = k; break
            }
            if (pick < 0 && fallback >= 0 && wrongNotes().isEmpty()) pick = fallback
            if (pick >= 0) {
                matched += pick to o; recent += o to steps[pick].midis; s = pick + 1
            } else {
                for (m in wrongNotes()) extrasRaw += o to m
            }
        }
        onProgress(1f)
        // Zeiten -> Tempo (Median der Schlaglängen), Abweichungen vom gleichmäßigen Tempo
        var b = 0.0; var a = 0.0
        val dev = HashMap<Int, Double>()
        var steady: Double? = null; var bpm: Double? = null; var trend = 0
        val slopes = ArrayList<Double>()
        for (i in 1 until matched.size) {
            val db = steps[matched[i].first].beat - steps[matched[i - 1].first].beat
            if (db >= 0.5) slopes += (matched[i].second - matched[i - 1].second) / db
        }
        if (matched.size >= 3 && slopes.isNotEmpty()) {
            b = median(slopes)
            a = median(matched.map { it.second - b * steps[it.first].beat })
            for ((i, t) in matched) dev[i] = t - (a + b * steps[i].beat)
            bpm = 60.0 / b
            val good = dev.values.filter { abs(it / b) < 1.0 }
            if (good.size > 1) { val mean = good.average(); steady = sqrt(good.map { (it - mean) * (it - mean) }.average()) * 1000 }
            if (slopes.size >= 6) {
                val h = slopes.size / 2
                val b1 = median(slopes.subList(0, h)); val b2 = median(slopes.subList(h, slopes.size))
                trend = if (b2 < b1 * 0.9) 1 else if (b2 > b1 * 1.1) -1 else 0
            }
        }
        val tol = if (b > 0) max(0.12, 0.2 * b) else 0.12
        val playedAt = matched.toMap()
        val results = steps.mapIndexed { i, st ->
            StepResult(i, st.beat, st.notes, playedAt[i], dev[i], (st.beat / mb).toInt())
        }
        val extras = extrasRaw.map { (t, m) ->
            // Takt aus der Zeit: nächster zugeordneter Schritt
            val near = matched.minByOrNull { abs(it.second - t) }
            ExtraNote(t, m, near?.let { (steps[it.first].beat / mb).toInt() } ?: 0)
        }
        val late = results.count { (it.devSec ?: 0.0) > tol }
        val early = results.count { (it.devSec ?: 0.0) < -tol }
        val per = results.groupBy { it.measure }.map { (m, list) ->
            MeasureStat(m, list.size, list.count { !it.played }, extras.count { it.measure == m },
                list.count { (it.devSec ?: 0.0) > tol }, list.count { (it.devSec ?: 0.0) < -tol })
        }.sortedBy { it.measure }
        return CompareResult(results, extras, bpm, steady, trend, per, x.size.toDouble() / sampleRate, truncated, late, early)
    }

    private fun median(v: List<Double>): Double { val s = v.sorted(); return if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2 }
}

