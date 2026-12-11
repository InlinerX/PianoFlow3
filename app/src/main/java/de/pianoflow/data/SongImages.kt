package de.pianoflow.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.mutableStateOf
import java.io.File

/** Bilder zu Liedern (Liedtext-/Noten-Fotos, Screenshots). Werden seit der Datei-Mappe in „Meine Dateien“ gespeichert (mit dem Lied verknüpft). */
object SongImages {
    /** Speichert die Bytes, falls es wirklich ein Bild ist, in „Meine Dateien“. Gibt die Datei zurück oder null. */
    @Suppress("UNUSED_PARAMETER")
    fun save(ctx: Context, songId: String, bytes: ByteArray): File? {
        if (bytes.isEmpty() || bytes.size > 25_000_000) return null
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        if (o.outWidth <= 0 || o.outHeight <= 0) return null
        val mime = o.outMimeType.orEmpty()
        val ext = when { mime.contains("png") -> "png"; mime.contains("webp") -> "webp"; else -> "jpg" }
        val m = MyFiles.addBytes(bytes, Library.find(songId)?.title ?: "Bild", "bild.$ext", mime.ifBlank { "image/jpeg" }, songId) ?: return null
        return MyFiles.file(m)
    }

    /** Lädt das Bild verkleinert (höchstens ca. `maxWidth` Pixel breit), damit der Speicher reicht. */
    fun decode(f: File, maxWidth: Int): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        if (o.outWidth <= 0) return null
        var sample = 1
        while (o.outWidth / sample > maxWidth * 2) sample *= 2
        return BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}

/** Ein über „Teilen“ aus einer anderen App (Chrome, Google, Galerie …) empfangenes Bild, das noch einem Lied zugeordnet werden muss. */
object SharedImage {
    val uri = mutableStateOf<Uri?>(null)
}

