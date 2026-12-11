package de.pianoflow.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

/** Eine eigene Datei (Bild, PDF, …) in „Meine Dateien“. `songId` leer = frei abgelegt, sonst zu einem Lied gehörig. */
data class MyFile(
    val id: String,
    val name: String,
    val stored: String,
    val original: String,
    val mime: String,
    val added: Long,
    val songId: String = "",
) {
    val isImage: Boolean get() = mime.startsWith("image/")
}

/** Eigener Datei-Ordner: Kopien liegen privat im App-Speicher (filesDir/myfiles), Liste in myfiles.json. Komplett offline. */
object MyFiles {
    private const val MAX_BYTES = 150_000_000L
    private lateinit var dir: File
    private var index: File? = null
    private var seq = 0
    private val _all = MutableStateFlow<List<MyFile>>(emptyList())
    val all: StateFlow<List<MyFile>> = _all

    @Synchronized
    fun init(ctx: Context) {
        if (index != null) return
        dir = File(ctx.filesDir, "myfiles").also { it.mkdirs() }
        val f = File(ctx.filesDir, "myfiles.json").also { index = it }
        val list = mutableListOf<MyFile>()
        if (f.exists()) runCatching {
            val a = JSONArray(f.readText())
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val m = MyFile(o.getString("id"), o.optString("name"), o.getString("stored"), o.optString("original"),
                    o.optString("mime", "application/octet-stream"), o.optLong("added"), o.optString("songId"))
                if (File(dir, m.stored).exists()) list.add(m)
            }
        }
        // Einmalig: frühere „Bilder zu Liedern“ (filesDir/songimages) in den Datei-Ordner übernehmen.
        val old = File(ctx.filesDir, "songimages")
        var migrated = false
        old.listFiles()?.forEach { o ->
            val songId = o.name.substringBefore("__", "")
            if (songId.isBlank()) return@forEach
            val ext = o.extension.lowercase().ifBlank { "jpg" }
            val id = newId()
            if (o.renameTo(File(dir, "$id.$ext"))) {
                val mime = when (ext) { "png" -> "image/png"; "webp" -> "image/webp"; else -> "image/jpeg" }
                list.add(MyFile(id, Library.find(songId)?.title ?: "Bild", "$id.$ext", "bild.$ext", mime, o.lastModified(), songId))
                migrated = true
            }
        }
        if (old.exists() && old.listFiles().isNullOrEmpty()) old.delete()
        _all.value = list
        if (migrated) persist()
    }

    fun file(f: MyFile): File = File(dir, f.stored)
    fun forSong(songId: String): List<MyFile> = _all.value.filter { it.songId == songId }

    fun uriForOpen(ctx: Context, f: MyFile): Uri = FileProvider.getUriForFile(ctx, "de.pianoflow.files", file(f))

    /** Anzeigename der gewählten Datei (z. B. „IMG_1234.jpg“). */
    fun displayName(ctx: Context, uri: Uri): String {
        val n = runCatching {
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
        return n?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment?.substringAfterLast('/').orEmpty().ifBlank { "Datei" }
    }

    /** Kopiert die gewählte Datei in den Ordner. Blockiert – in Dispatchers.IO aufrufen. Leerer Name = Dateiname. */
    fun add(ctx: Context, uri: Uri, name: String, songId: String = ""): MyFile? {
        val original = displayName(ctx, uri)
        val (id, stored) = newStoredName(original)
        val out = File(dir, stored)
        return try {
            var total = 0L
            val input = ctx.contentResolver.openInputStream(uri) ?: return null
            input.use { i ->
                out.outputStream().use { o ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = i.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAX_BYTES) throw IOException("zu groß")
                        o.write(buf, 0, n)
                    }
                }
            }
            if (total == 0L) { out.delete(); return null }
            register(id, name, stored, original, guessMime(ctx.contentResolver.getType(uri), original), songId)
        } catch (e: Exception) {
            out.delete(); null
        }
    }

    /** Speichert fertige Bytes (z. B. ein aus dem Web geladenes Bild). */
    fun addBytes(bytes: ByteArray, name: String, original: String, mime: String, songId: String = ""): MyFile? {
        if (bytes.isEmpty() || bytes.size > MAX_BYTES) return null
        val (id, stored) = newStoredName(original)
        val out = File(dir, stored)
        return try { out.writeBytes(bytes); register(id, name, stored, original, mime, songId) } catch (e: Exception) { out.delete(); null }
    }

    fun rename(id: String, name: String) {
        val n = name.trim()
        if (n.isEmpty()) return
        _all.value = _all.value.map { if (it.id == id) it.copy(name = n) else it }
        persist()
    }

    fun delete(id: String) {
        val f = _all.value.firstOrNull { it.id == id } ?: return
        file(f).delete()
        _all.value = _all.value.filterNot { it.id == id }
        persist()
    }

    fun kind(f: MyFile): String = when {
        f.isImage -> "Bild"
        f.mime == "application/pdf" -> "PDF"
        f.mime.startsWith("audio/") -> "Audio"
        f.mime.startsWith("video/") -> "Video"
        else -> "Datei"
    }

    /** Suche: jedes Wort muss in Name, Dateiname, Liedtitel/Komponist des verknüpften Liedes oder Art („Bild“, „PDF“) vorkommen. */
    fun matches(f: MyFile, query: String): Boolean {
        val words = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return true
        val song = if (f.songId.isNotBlank()) Library.find(f.songId) else null
        val hay = listOfNotNull(f.name, f.original, song?.title, song?.composer, kind(f))
        return words.all { w -> hay.any { it.contains(w, ignoreCase = true) } }
    }

    @Synchronized
    private fun newId(): String = "f_${System.currentTimeMillis()}_${seq++}"

    private fun newStoredName(original: String): Pair<String, String> {
        val id = newId()
        val ext = original.substringAfterLast('.', "").lowercase().filter { it in 'a'..'z' || it in '0'..'9' }.take(8)
        return id to if (ext.isEmpty()) id else "$id.$ext"
    }

    private fun guessMime(reported: String?, original: String): String {
        if (!reported.isNullOrBlank() && reported != "application/octet-stream") return reported
        val ext = original.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    private fun register(id: String, name: String, stored: String, original: String, mime: String, songId: String): MyFile {
        val n = name.trim().ifBlank { original.substringBeforeLast('.') }.ifBlank { "Datei" }
        val m = MyFile(id, n, stored, original, mime, System.currentTimeMillis(), songId)
        _all.value = _all.value + m
        persist()
        return m
    }

    @Synchronized
    private fun persist() {
        val f = index ?: return
        val a = JSONArray()
        _all.value.forEach {
            a.put(JSONObject().apply {
                put("id", it.id); put("name", it.name); put("stored", it.stored); put("original", it.original)
                put("mime", it.mime); put("added", it.added); put("songId", it.songId)
            })
        }
        val tmp = File(f.parentFile, "myfiles.json.tmp")
        tmp.writeText(a.toString())
        tmp.renameTo(f)
    }
}

