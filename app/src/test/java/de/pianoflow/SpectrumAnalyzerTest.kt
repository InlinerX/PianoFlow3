package de.pianoflow

import de.pianoflow.audio.SpectrumAnalyzer
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class SpectrumAnalyzerTest {
    private fun tone(midis: List<Int>): FloatArray {
        val sr = 44100
        return FloatArray(8192) { i ->
            midis.sumOf { m ->
                val f = 440.0 * 2.0.pow((m - 69) / 12.0)
                (1..3).sumOf { h -> sin(2 * PI * f * h * i / sr) / h }
            }.toFloat() * 0.2f
        }
    }
    private fun midis(m: List<Int>) = SpectrumAnalyzer().analyze(tone(m)).map { it.midi }.toSet()
    /** Geführt wie im Lernmodus: die gespielten Töne sind auch die erwarteten. */
    private fun guided(m: List<Int>, expected: Set<Int> = m.toSet()) = SpectrumAnalyzer().analyze(tone(m), expected).map { it.midi }.toSet()

    @Test fun singleNote() = assertEquals(setOf(69), midis(listOf(69)))
    @Test fun cMajorChordGuided() = assertTrue(guided(listOf(60, 64, 67)).containsAll(setOf(60, 64, 67)))
    @Test fun twoHandsGuided() = assertTrue(guided(listOf(48, 64)).containsAll(setOf(48, 64)))
    @Test fun octavePairIsRecognizedWhenExpected() = assertTrue(guided(listOf(48, 60)).containsAll(setOf(48, 60)))   // früher als Oberton verworfen
    @Test fun bassWithChordGuided() = assertTrue(guided(listOf(48, 60, 64, 67)).containsAll(setOf(48, 60, 64, 67)))
    @Test fun fifthAboveBassGuided() = assertTrue(guided(listOf(43, 67)).containsAll(setOf(43, 67)))
    @Test fun wrongNoteIsNotAcceptedAsExpected() = assertFalse(60 in guided(listOf(69), expected = setOf(60)))
    @Test fun missingChordNoteIsNotInvented() = assertFalse(64 in guided(listOf(60), expected = setOf(60, 64)))
}

