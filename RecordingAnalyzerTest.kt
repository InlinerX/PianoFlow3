package de.pianoflow

import de.pianoflow.domain.*
import de.pianoflow.learn.OnsetDetector
import de.pianoflow.learn.RecordingAnalyzer
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
import kotlin.random.Random

class RecordingAnalyzerTest {
    private val sr = 44100
    private val spb = 60.0 / 90
    private val seq = listOf(60, 62, 64, 65, 67)

    private fun synth(notes: List<Triple<Int, Double, Double>>, total: Double): FloatArray {
        val x = FloatArray((total * sr).toInt())
        for ((m, t, d) in notes) {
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
    private fun song(pitches: List<Int>) = Song("t", "t", "", "", "x", 90, "4/4", "C-Dur",
        pitches.mapIndexed { i, m -> NoteEvent(m, i.toDouble(), 1.0, Hand.RIGHT) }, 0)
    private fun play(skip: Set<Int> = emptySet(), extra: List<Triple<Int, Double, Double>> = emptyList(), pitches: List<Int> = seq) =
        synth(pitches.mapIndexed { i, m -> Triple(m, 1.0 + i * spb, spb * 0.9) }.filterIndexed { i, _ -> i !in skip } + extra, 1.0 + pitches.size * spb + 1.5)

    @Test fun findsOneOnsetPerNote() = assertEquals(5, OnsetDetector.detect(play(), sr).size)

    @Test fun perfectPlayingIsFullyMatched() {
        val r = RecordingAnalyzer.analyze(play(), sr, song(seq), setOf(Hand.RIGHT))
        assertEquals(5, r.hits); assertEquals(0, r.missed); assertTrue(r.extras.isEmpty())
        assertEquals(90.0, r.tempoBpm!!, 6.0)
    }

    @Test fun skippedNoteIsReportedAsMissed() {
        val r = RecordingAnalyzer.analyze(play(skip = setOf(2)), sr, song(seq), setOf(Hand.RIGHT))
        assertEquals(listOf(2), r.steps.filter { !it.played }.map { it.index })
    }

    @Test fun extraNoteIsCounted() {
        val r = RecordingAnalyzer.analyze(play(extra = listOf(Triple(69, 1.0 + 2.5 * spb, 0.4))), sr, song(seq), setOf(Hand.RIGHT))
        assertEquals(5, r.hits); assertTrue(r.extras.any { it.midi == 69 })
    }

    @Test fun repeatedNotesAreSeparated() {
        val p = listOf(60, 60, 67, 67)
        val r = RecordingAnalyzer.analyze(play(pitches = p), sr, song(p), setOf(Hand.RIGHT))
        assertEquals(4, r.hits)
    }
}

