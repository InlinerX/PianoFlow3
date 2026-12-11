package de.pianoflow.domain

/** Tonleiter-Übungen: erzeugt ein normales `Song`-Objekt, das im Lernmodus (Mikrofon-Erkennung) geübt wird. */
enum class ScaleType(val label: String, val up: List<Int>, val down: List<Int>? = null, val minor: Boolean = false) {
    MAJOR("Dur", listOf(0, 2, 4, 5, 7, 9, 11)),
    MINOR_NATURAL("Moll natürlich", listOf(0, 2, 3, 5, 7, 8, 10), minor = true),
    MINOR_HARMONIC("Moll harmonisch", listOf(0, 2, 3, 5, 7, 8, 11), minor = true),
    MINOR_MELODIC("Moll melodisch", listOf(0, 2, 3, 5, 7, 9, 11), down = listOf(0, 2, 3, 5, 7, 8, 10), minor = true),
    PENTATONIC("Pentatonik (Dur)", listOf(0, 2, 4, 7, 9)),
    CHROMATIC("Chromatisch", listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11)),
}

enum class ScaleDir(val label: String) { UP("Aufwärts"), DOWN("Abwärts"), BOTH("Auf & ab") }

object Scales {
    /** Tonika-Auswahl (Tonhöhenklasse 0 = C) mit deutschen Namen. */
    val ROOTS = listOf("C" to 0, "Des" to 1, "D" to 2, "Es" to 3, "E" to 4, "F" to 5, "Fis" to 6, "G" to 7, "As" to 8, "A" to 9, "B" to 10, "H" to 11)

    private val MAJOR_FIFTHS = intArrayOf(0, -5, 2, -3, 4, -1, 6, 1, -4, 3, -2, 5)
    private val MINOR_FIFTHS = intArrayOf(-3, 4, -1, -6, 1, -4, 3, -2, 5, 0, -5, 2)

    private val FLAT_NAMES = arrayOf("C", "Des", "D", "Es", "E", "F", "Ges", "G", "As", "A", "B", "H")
    private val SHARP_NAMES = arrayOf("C", "Cis", "D", "Dis", "E", "F", "Fis", "G", "Gis", "A", "Ais", "H")
    fun noteName(midi: Int, flats: Boolean) = (if (flats) FLAT_NAMES else SHARP_NAMES)[midi % 12]

    fun fifths(root: Int, type: ScaleType): Int = when (type) {
        ScaleType.CHROMATIC -> 0
        else -> (if (type.minor) MINOR_FIFTHS else MAJOR_FIFTHS)[root % 12]
    }

    /** Töne einer Tonleiter vom Grundton `rootMidi` an (aufwärts inkl. Oktavton, `octaves` Oktaven). */
    fun pitchesUp(rootMidi: Int, type: ScaleType, octaves: Int): List<Int> {
        val out = ArrayList<Int>()
        for (o in 0 until octaves) type.up.forEach { out += rootMidi + 12 * o + it }
        out += rootMidi + 12 * octaves
        return out
    }
    fun pitchesDown(rootMidi: Int, type: ScaleType, octaves: Int): List<Int> {
        val steps = type.down ?: type.up
        val out = ArrayList<Int>()
        out += rootMidi + 12 * octaves
        for (o in octaves - 1 downTo 0) steps.reversed().forEach { out += rootMidi + 12 * o + it }
        return out
    }

    /** Abfolge der Töne in Spielrichtung (bei „Auf & ab“ ohne doppelten Spitzenton). */
    fun sequence(rootMidi: Int, type: ScaleType, octaves: Int, dir: ScaleDir): List<Int> = when (dir) {
        ScaleDir.UP -> pitchesUp(rootMidi, type, octaves)
        ScaleDir.DOWN -> pitchesDown(rootMidi, type, octaves)
        ScaleDir.BOTH -> pitchesUp(rootMidi, type, octaves) + pitchesDown(rootMidi, type, octaves).drop(1)
    }

    /** Rechte Hand beginnt zwischen C4 und H4, die linke Hand parallel eine Oktave tiefer. Letzter Ton füllt den Takt auf. */
    fun build(root: Int, type: ScaleType, octaves: Int, dir: ScaleDir, hands: Set<Hand>, bpm: Int): Song {
        val rootRight = 60 + root % 12
        val seq = sequence(rootRight, type, octaves, dir)
        val notes = ArrayList<NoteEvent>()
        for (h in listOf(Hand.RIGHT, Hand.LEFT)) {
            if (h !in hands) continue
            val shift = if (h == Hand.LEFT) -12 else 0
            seq.forEachIndexed { i, m ->
                val last = i == seq.lastIndex
                val dur = if (last) 1.0 + (4 - seq.size % 4) % 4 else 1.0
                notes += NoteEvent(m + shift, i.toDouble(), dur, h)
            }
        }
        val fifths = fifths(root, type)
        val key = Keys.name(fifths, type.minor)
        val rootName = noteName(rootRight, fifths < 0).let { if (type.minor) it.lowercase() else it }
        val handTxt = when (hands) { setOf(Hand.RIGHT) -> "rechte Hand"; setOf(Hand.LEFT) -> "linke Hand"; else -> "beide Hände" }
        val title = "Tonleiter $rootName-${if (type.minor) type.label.replace("Moll ", "Moll, ") else type.label} · $octaves Okt. · ${dir.label.lowercase()} · $handTxt"
        val id = "scale-$root-${type.name}-$octaves-${dir.name}-${hands.sortedBy { it.name }.joinToString("") { it.name.take(1) }}"
        return Song(id, title, "", "", "Übung", bpm, "4/4", if (type == ScaleType.CHROMATIC) "C-Dur" else key, notes, 0)
    }
}

/** Übergabe der gerade geübten Tonleiter an den Lernmodus (nicht in der Bibliothek gespeichert). */
object ScaleSong {
    var current: Song? = null
    /** Tempo-Leiter an: Der Lernmodus startet im Tempo-Modus und wird nach guten Durchgängen automatisch schneller. */
    var ladder: Boolean = false
}

