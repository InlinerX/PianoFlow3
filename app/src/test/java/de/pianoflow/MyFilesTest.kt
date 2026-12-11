package de.pianoflow

import de.pianoflow.data.MyFile
import de.pianoflow.data.MyFiles
import org.junit.Assert.*
import org.junit.Test

class MyFilesTest {
    private fun f(name: String, original: String = "x.jpg", mime: String = "image/jpeg", songId: String = "") =
        MyFile("id", name, "id.jpg", original, mime, 0L, songId)

    @Test fun leereSucheFindetAlles() = assertTrue(MyFiles.matches(f("Foto"), "  "))
    @Test fun nameUndDateinameWerdenGefunden() {
        assertTrue(MyFiles.matches(f("Weihnachtstext", "IMG_0042.jpg"), "weihn"))
        assertTrue(MyFiles.matches(f("Weihnachtstext", "IMG_0042.jpg"), "0042"))
        assertFalse(MyFiles.matches(f("Weihnachtstext", "IMG_0042.jpg"), "Mozart"))
    }
    @Test fun artWortFindetBilderUndPdf() {
        assertTrue(MyFiles.matches(f("a"), "bild"))
        assertTrue(MyFiles.matches(f("a", mime = "application/pdf"), "pdf"))
        assertFalse(MyFiles.matches(f("a", mime = "application/pdf"), "bild"))
    }
    @Test fun liedtitelDesVerknuepftenLiedesZaehlt() {
        assertTrue(MyFiles.matches(f("Foto 1", songId = "ode"), "freude"))      // „Ode an die Freude“ (eingebaut)
        assertFalse(MyFiles.matches(f("Foto 1"), "freude"))
    }
    @Test fun mehrereWorteMuessenAlleVorkommen() {
        assertTrue(MyFiles.matches(f("Foto 1", songId = "ode"), "foto freude"))
        assertFalse(MyFiles.matches(f("Foto 1", songId = "ode"), "foto elise"))
    }
}

