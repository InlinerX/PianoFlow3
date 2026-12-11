package de.pianoflow.learn

import de.pianoflow.audio.Fft
import kotlin.math.*

/** Findet Anschläge (Zeitpunkte, an denen neue Töne beginnen) per Spektralfluss: Summe der positiven Zunahmen im Log-Spektrum (100–5000 Hz). */
object OnsetDetector {
    private const val WIN = 1024
    private const val HOP = 256

    fun detect(x: FloatArray, sampleRate: Int): List<Double> {
        val n = (x.size - WIN) / HOP + 1
        if (n < 8) return emptyList()
        val w = DoubleArray(WIN) { 0.5 - 0.5 * cos(2 * PI * it / (WIN - 1)) }
        val binHz = sampleRate.toDouble() / WIN
        val lo = (100 / binHz).toInt(); val hi = (5000 / binHz).toInt()
        val re = DoubleArray(WIN); val im = DoubleArray(WIN)
        val flux = DoubleArray(n)
        var prev: DoubleArray? = null
        for (i in 0 until n) {
            for (k in 0 until WIN) { re[k] = x[i * HOP + k] * w[k]; im[k] = 0.0 }
            Fft.transform(re, im)
            val cur = DoubleArray(hi - lo) { ln(1.0 + 30.0 * hypot(re[lo + it], im[lo + it])) }
            val p = prev
            if (p != null) { var s = 0.0; for (j in cur.indices) { val d = cur[j] - p[j]; if (d > 0) s += d }; flux[i] = s }
            prev = cur
        }
        val sorted = flux.sortedArray()
        val med = sorted[n / 2]
        val mad = DoubleArray(n) { abs(flux[it] - med) }.also { it.sort() }[n / 2]
        val thr = max(med + 8.0 * mad, 2.5 * med + 1.0)
        val out = ArrayList<Double>(); var last = -1.0
        for (i in 2 until n - 2) {
            if (flux[i] >= flux[i - 1] && flux[i] > flux[i + 1] && flux[i] > thr) {
                val t = (i * HOP + WIN * 0.75) / sampleRate
                if (t - last > 0.07) { out += t; last = t }
            }
        }
        return out
    }
}

