package de.pianoflow.audio

import kotlin.math.*

object Fft {
    /** In-place Radix-2-FFT; Länge muss Zweierpotenz sein. */
    fun transform(re: DoubleArray, im: DoubleArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) { val tr = re[i]; re[i] = re[j]; re[j] = tr; val ti = im[i]; im[i] = im[j]; im[j] = ti }
        }
        var len = 2
        while (len <= n) {
            val ang = -2 * PI / len; val wr = cos(ang); val wi = sin(ang)
            var i = 0
            while (i < n) {
                var cr = 1.0; var ci = 0.0
                for (k in 0 until len / 2) {
                    val a = i + k; val b = a + len / 2
                    val vr = re[b] * cr - im[b] * ci; val vi = re[b] * ci + im[b] * cr
                    re[b] = re[a] - vr; im[b] = im[a] - vi; re[a] += vr; im[a] += vi
                    val nr = cr * wr - ci * wi; ci = cr * wi + ci * wr; cr = nr
                }
                i += len
            }
            len = len shl 1
        }
    }
}

data class DetectedNote(val midi: Int, val strength: Double)

private val NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
fun midiName(m: Int) = NAMES[m % 12] + (m / 12 - 1)

/**
 * Tonerkennung (überarbeitet): Spektrumspitzen (Hann-Fenster, FFT, interpolierte Frequenzen) -> Oberton-Summe je Halbton
 * (Grundton + bis zu 8 Obertöne, mit Toleranz für Verstimmung/Inharmonie) statt „erste Spitze = Ton“.
 *
 * Zwei Arten:
 * - GEFÜHRT (`expected` gesetzt, Lernmodus): Jeder erwartete Ton wird einzeln geprüft („ist er da?“). Das erkennt auch Oktaven und
 *   Quinten über einem Basston (früher als Oberton verworfen -> Beide-Hände-Schritte blieben hängen). Töne, die nur über gerade Obertöne
 *   eines tieferen Tons „vorhanden“ wirken (Oktave höher/tiefer gespielt), zählen nicht. Danach werden die dadurch erklärten Spitzen
 *   entfernt und im Rest nach Zusatztönen gesucht (für „falscher Ton“).
 * - UNGEFÜHRT (`expected` leer, Mikrofontest): iterative Suche des stärksten Halbtons, dessen Spitzen werden entfernt, usw.
 * Außerdem: automatische Stimmungs-Korrektur (Median der Abweichung der stärksten Spitze vom Halbton-Raster, ±50 Cent).
 * Grenzen: dichte Akkorde und viel Hall bleiben schwierig; gleichzeitig gespielte Oktaven sind physikalisch nicht von einem
 * Basston mit kräftigem 2. Oberton zu trennen (dann wird großzügig akzeptiert). Zusatztöne werden nur bei Stärke >= 0.35 als „falsch“ gewertet.
 */
class SpectrumAnalyzer(private val sampleRate: Int = 44100, val size: Int = 8192) {
    private val window = DoubleArray(size) { 0.5 - 0.5 * cos(2 * PI * it / (size - 1)) }
    private val re = DoubleArray(size); private val im = DoubleArray(size)
    private val mag = DoubleArray(size / 2)
    private val devs = ArrayList<Double>()
    /** Aktuelle Stimmungs-Abweichung der Quelle in Cent (z. B. Keyboard 20 Cent zu tief = -20). */
    @Volatile var tuneCents = 0.0; private set
    fun resetTuning() { devs.clear(); tuneCents = 0.0 }

    private class Peak(val f: Double, var a: Double)
    private class Ev(val s: Double, val idx: IntArray, val amps: DoubleArray)

    private val wts = doubleArrayOf(1.0, 0.9, 0.8, 0.7, 0.6, 0.5, 0.4, 0.35)
    private val sumW = wts.sum()
    private val harmDiffs = setOf(12, 19, 24, 28, 31, 34, 36)

    private fun hz(m: Int) = 440.0 * 2.0.pow((m - 69) / 12.0 + tuneCents / 1200.0)

    private var lastMax = 0.0

    private fun peaks(samples: FloatArray): List<Peak> {
        for (i in 0 until size) { re[i] = samples[i] * window[i]; im[i] = 0.0 }
        Fft.transform(re, im)
        val half = size / 2
        for (k in 0 until half) mag[k] = hypot(re[k], im[k])
        val binHz = sampleRate.toDouble() / size
        val lo = (60 / binHz).toInt().coerceAtLeast(2); val hi = min(half - 2, (5000 / binHz).toInt())
        var mx = 0.0
        for (k in lo..hi) if (mag[k] > mx) mx = mag[k]
        lastMax = mx
        if (mx < 1e-3) return emptyList()
        val seg = DoubleArray(hi - lo + 1) { mag[lo + it] }.also { it.sort() }
        val thr = max(mx * 0.01, seg[seg.size / 2] * 6.0)
        val out = ArrayList<Peak>()
        for (k in lo..hi) {
            if (mag[k] > thr && mag[k] > mag[k - 1] && mag[k] >= mag[k + 1]) {
                val a = ln(mag[k - 1] + 1e-12); val b = ln(mag[k] + 1e-12); val c = ln(mag[k + 1] + 1e-12)
                val den = a - 2 * b + c
                val d = if (den == 0.0) 0.0 else (0.5 * (a - c) / den).coerceIn(-0.5, 0.5)
                out += Peak((k + d) * binHz, mag[k] / mx)
            }
        }
        return out
    }

    /** Stimmungsabweichung aus der stärksten Spitze (liegt bei Grundton/2./4. Oberton exakt auf dem Halbton-Raster). */
    private fun track(pk: List<Peak>) {
        val top = pk.maxByOrNull { it.a } ?: return
        if (top.a < 0.99 || top.f > 1500) return
        var d = (1200 * log2(top.f / 440.0)) % 100.0
        if (d < 0) d += 100.0
        if (d > 50) d -= 100.0
        devs += d
        if (devs.size > 15) devs.removeAt(0)
        if (devs.size >= 5) tuneCents = devs.sorted()[devs.size / 2].coerceIn(-45.0, 45.0)
    }

    private fun match(pk: List<Peak>, f: Double, h: Int): Pair<Double, Int> {
        val tol = 30 + 3 * h
        var best = 0.0; var bi = -1
        for (i in pk.indices) {
            val p = pk[i]
            if (p.a > best && abs(1200 * log2(p.f / f)) <= tol) { best = p.a; bi = i }
        }
        return best to bi
    }

    private fun ev(pk: List<Peak>, m: Int): Ev {
        val f0 = hz(m); var s = 0.0; val idx = ArrayList<Int>(); val amps = DoubleArray(4)
        for (h in 1..8) {
            val f = f0 * h
            if (f > 5000) break
            val (a, i) = match(pk, f, h)
            if (i >= 0) { s += wts[h - 1] * sqrt(a); idx += i; if (h <= 4) amps[h - 1] = a }
        }
        return Ev(s / sumW, idx.toIntArray(), amps)
    }

    private fun oddOk(amps: DoubleArray): Boolean {
        val mxA = amps.max()
        if (mxA <= 0) return false
        val o = max(amps[0], amps[2])
        return o >= 0.15 * mxA && o >= 0.03
    }

    /** Ist der erwartete Ton `e` hörbar? Gibt Stärke + erklärte Spitzen zurück, sonst null. */
    private fun present(pk: List<Peak>, e: Int, expected: Set<Int>, benign: Set<Int>): Ev? {
        val v = ev(pk, e)
        val low = v.amps.count { it > 0 }
        val f0 = hz(e)
        if (v.s < 0.12 || low < (if (f0 < 1000) 2 else 1) || !oddOk(v.amps)) return null
        if (expected.none { it < e && (e - it) in harmDiffs }) {   // läuft nur ein tieferer Ton (Oktave/Quinte tiefer gespielt)?
            for (sub in intArrayOf(12, 19, 24)) {
                val l = e - sub
                if (l < 28 || l in expected || l in benign) continue
                val aL = match(pk, hz(l), 1).first
                if (aL > 0.3 * max(v.amps[0], 1e-9) && aL > 0.1) return null
            }
        }
        return v
    }

    private fun detect(pk: List<Peak>, thr: Double, maxNotes: Int): List<DetectedNote> {
        val res = pk.map { Peak(it.f, it.a) }
        val out = ArrayList<DetectedNote>()
        repeat(maxNotes) {
            var bestS = 0.0
            val cand = ArrayList<Triple<Double, Int, IntArray>>()
            for (m in 36..96) {
                val v = ev(res, m)
                var s = v.s
                if (hz(m) >= 150 && v.amps[0] == 0.0) s *= 0.6
                if (v.amps.count { it > 0 } >= 2 || (hz(m) > 1000 && v.amps[0] > 0)) { cand += Triple(s, m, v.idx); if (s > bestS) bestS = s }
            }
            if (cand.isEmpty() || bestS < thr) return out
            val pick = cand.filter { it.first >= 0.97 * bestS }.minBy { it.second }
            out += DetectedNote(pick.second, pick.first)
            for (i in pick.third) res[i].a = 0.0
        }
        return out
    }

    /** Absoluter Pegel (dB) der Töne `midis` im Fenster: stärkste Spitze bei Grundton und 2./3. Oberton. Zum Erkennen eines neuen Anschlags. */
    fun levelsDb(samples: FloatArray, midis: Set<Int>): Map<Int, Double> {
        val pk = peaks(samples)
        val out = HashMap<Int, Double>()
        for (m in midis) {
            var best = 0.0
            if (pk.isNotEmpty()) for (h in 1..3) best = max(best, match(pk, hz(m) * h, h).first * lastMax)
            out[m] = 20 * log10(best + 1e-6)
        }
        return out
    }

    /**
     * `expected`: Töne, die gerade gespielt werden sollen (Lernmodus); `benign`: Töne, die noch nachklingen dürfen (Vorschritt).
     * Ergebnis: erkannte Töne (MIDI) mit Stärke 0..1, sortiert nach Tonhöhe.
     */
    fun analyze(samples: FloatArray, expected: Set<Int> = emptySet(), benign: Set<Int> = emptySet(), maxNotes: Int = 8): List<DetectedNote> {
        val pk = peaks(samples)
        if (pk.isEmpty()) return emptyList()
        track(pk)
        val out = LinkedHashMap<Int, Double>()
        val res = pk.map { Peak(it.f, it.a) }
        for (e in expected) {
            val v = present(pk, e, expected, benign) ?: continue
            out[e] = v.s
            for (i in v.idx) res[i].a = 0.0
        }
        for (n in detect(res, 0.25, 6)) if (n.midi !in out) out[n.midi] = n.strength
        return out.map { DetectedNote(it.key, it.value) }.sortedByDescending { it.strength }.take(maxNotes).sortedBy { it.midi }
    }
}

