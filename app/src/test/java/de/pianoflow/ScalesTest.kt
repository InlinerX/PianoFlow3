package de.pianoflow

import de.pianoflow.domain.*
import org.junit.Assert.*
import org.junit.Test

class ScalesTest {
    private fun pitches(s: Song, h: Hand) = s.notes.filter { it.hand == h }.map { it.midi }

    @Test fun cMajorUpOneOctave() =
        assertEquals(listOf(60, 62, 64, 65, 67, 69, 71, 72), Scales.sequence(60, ScaleType.MAJOR, 1, ScaleDir.UP))
    @Test fun cMajorDownOneOctave() =
        assertEquals(listOf(72, 71, 69, 67, 65, 64, 62, 60), Scales.sequence(60, ScaleType.MAJOR, 1, ScaleDir.DOWN))
    @Test fun upAndDownHasNoDoubleTop() =
        assertEquals(15, Scales.sequence(60, ScaleType.MAJOR, 1, ScaleDir.BOTH).size)
    @Test fun twoOctavesUp() = assertEquals(15, Scales.sequence(60, ScaleType.MAJOR, 2, ScaleDir.UP).size)
    @Test fun harmonicMinorHasRaisedSeventh() =
        assertEquals(listOf(69, 71, 72, 74, 76, 77, 80, 81), Scales.sequence(69, ScaleType.MINOR_HARMONIC, 1, ScaleDir.UP))
    @Test fun melodicMinorGoesDownAsNaturalMinor() =
        assertEquals(listOf(72, 70, 68, 67, 65, 63, 62, 60), Scales.sequence(60, ScaleType.MINOR_MELODIC, 1, ScaleDir.DOWN))
    @Test fun leftHandIsOneOctaveLower() {
        val s = Scales.build(0, ScaleType.MAJOR, 1, ScaleDir.UP, setOf(Hand.RIGHT, Hand.LEFT), 60)
        assertEquals(pitches(s, Hand.RIGHT).map { it - 12 }, pitches(s, Hand.LEFT))
    }
    @Test fun singleHandHasOnlyThatHand() {
        val s = Scales.build(7, ScaleType.MAJOR, 1, ScaleDir.UP, setOf(Hand.LEFT), 60)
        assertTrue(s.notes.all { it.hand == Hand.LEFT })
    }
    @Test fun lastNoteFillsTheMeasure() {
        val s = Scales.build(0, ScaleType.MAJOR, 1, ScaleDir.BOTH, setOf(Hand.RIGHT), 60)
        assertEquals(16.0, s.notes.maxOf { it.startBeat + it.durBeats }, 1e-9)
    }
    @Test fun keySignatures() {
        assertEquals(0, Scales.fifths(0, ScaleType.MAJOR)); assertEquals(1, Scales.fifths(7, ScaleType.MAJOR))
        assertEquals(0, Scales.fifths(9, ScaleType.MINOR_NATURAL)); assertEquals(-6, Scales.fifths(3, ScaleType.MINOR_HARMONIC))
        assertEquals("Fis-Dur", Keys.name(Scales.fifths(6, ScaleType.MAJOR), false))
    }
}

