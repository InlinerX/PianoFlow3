package de.pianoflow.ui.keyboard

/** Deutsche Notennamen für die Tastenbeschriftung (H statt B, ♯ für Halbtöne). */
object NoteNames {
    fun short(m: Int): String = when (m % 12) {
        0 -> "C"; 2 -> "D"; 4 -> "E"; 5 -> "F"; 7 -> "G"; 9 -> "A"; 11 -> "H"
        1 -> "C♯"; 3 -> "D♯"; 6 -> "F♯"; 8 -> "G♯"; else -> "A♯"
    }

    /** Ausführlich mit Oktavzahl, z. B. „C4“ oder „C♯4 / D♭4“. */
    fun full(m: Int): String {
        val o = m / 12 - 1
        return when (m % 12) {
            0 -> "C$o"; 2 -> "D$o"; 4 -> "E$o"; 5 -> "F$o"; 7 -> "G$o"; 9 -> "A$o"; 11 -> "H$o (englisch B$o)"
            1 -> "C♯$o / D♭$o"; 3 -> "D♯$o / E♭$o"; 6 -> "F♯$o / G♭$o"; 8 -> "G♯$o / A♭$o"; else -> "A♯$o / B♭$o"
        }
    }
}

