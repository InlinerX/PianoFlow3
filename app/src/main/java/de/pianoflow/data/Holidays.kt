package de.pianoflow.data

import java.time.LocalDate

/** Welches Design passt zu welchem Datum (für „Automatisch zum Feiertag“). */
object Holidays {
    /** Ostersonntag (Gregorianischer Kalender, Gauß/„Anonymous“-Verfahren). */
    fun easter(y: Int): LocalDate {
        val a = y % 19; val b = y / 100; val c = y % 100
        val d = b / 4; val e = b % 4; val f = (b + 8) / 25; val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4; val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = (h + l - 7 * m + 114) % 31 + 1
        return LocalDate.of(y, month, day)
    }

    fun paletteFor(d: LocalDate): Palette? {
        val e = easter(d.year)
        val mo = d.monthValue; val da = d.dayOfMonth
        fun within(from: LocalDate, to: LocalDate) = !d.isBefore(from) && !d.isAfter(to)
        return when {
            (mo == 12 && da >= 29) || (mo == 1 && da <= 2) -> Palette.NEWYEAR
            within(e.minusDays(7), e.plusDays(1)) -> Palette.EASTER          // Palmsonntag bis Ostermontag
            within(e.minusDays(52), e.minusDays(47)) -> Palette.CARNIVAL     // Weiberfastnacht bis Fastnachtsdienstag
            mo == 2 && da in 12..15 -> Palette.VALENTINE
            (mo == 10 && da >= 25) || (mo == 11 && da == 1) -> Palette.HALLOWEEN
            mo == 12 && da in 24..28 -> Palette.CHRISTMAS
            mo == 12 && da in 1..23 -> Palette.ADVENT
            else -> null
        }
    }
}
