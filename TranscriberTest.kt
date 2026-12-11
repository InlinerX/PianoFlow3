package de.pianoflow

import de.pianoflow.domain.Hand
import de.pianoflow.learn.Transcriber
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
import kotlin.random.Random

class TranscriberTest {
    private val sr = 44100
    private val spb = 60.0 / 90
    private val seq = listOf(60, 62, 64, 65, 67)

    private fun audio(): FloatArray {
        val x = FloatArray(((1.0 + seq.size * spb + 1.5) * sr).toInt())
        seq.forEachIndexed { k, m ->
            val t = 1.0 + k * spb; val d = spb * 0.9
            val f0 = 440.0 * 2.0.pow((m - 69) / 12.0); val i0 = (t * sr).toInt()
            val n = ((d + 0.5) * sr).toInt().coerceAtMost(x.size - i0)
            for (i in 0 until n) {
                val tt = i.toDouble() / sr
                var v = 0.0
                for (h in 1..6) v += sin(2 * PI * f0 * h * tt) / h * exp(-tt / (1.8 / (1 + 0.3 * h))) * min(1.0, tt / 0.004)
                val rel = if (tt > d * 0.95) exp(-(tt - d * 0.95) / 0.10) else 1.0
                x[i0 + i] += (0.25 * v * rel).toFloat()
            }
        }
        val rnd = Random(1)
        for (i in x.indices) x[i] += ((rnd.nextDouble() - 0.5) * 0.004).toFloat()
        return x
    }
    private val raw by lazy { Transcriber.detect(audio(), sr) }

    @Test fun recognizesTheMelody() = assertEquals(seq, raw.notes.map { it.midi })
    @Test fun tempoCandidatesContainTheRealTempo() = assertTrue(raw.candidates.any { abs(it - 90) <= 2 })
    @Test fun quantizesToQuarterNoteGrid() {
        val s = Transcriber.quantize(raw, 90, 2, "4/4", 60, "t", "u_1")
        assertEquals(listOf(0.0, 1.0, 2.0, 3.0, 4.0), s.notes.map { it.startBeat })
        assertEquals(seq, s.notes.map { it.midi })
        assertTrue(s.notes.dropLast(1).all { it.durBeats == 1.0 })
    }
    @Test fun splitsHandsAtTheGivenNote() {
        val s = Transcriber.quantize(raw, 90, 2, "4/4", 64, "t", "u_1")
        assertEquals(listOf(Hand.LEFT, Hand.LEFT, Hand.RIGHT, Hand.RIGHT, Hand.RIGHT), s.notes.map { it.hand })
    }
    @Test fun keyIsCMajor() = assertEquals("C-Dur", Transcriber.quantize(raw, 90, 2, "4/4", 60, "t", "u_1").key)
}

