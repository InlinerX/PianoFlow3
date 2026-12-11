package de.pianoflow.ui.files

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.pianoflow.data.Library
import de.pianoflow.data.MyFile
import de.pianoflow.data.MyFiles
import de.pianoflow.data.SongImages
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun emoji(f: MyFile) = when {
    f.isImage -> "🖼️"
    f.mime == "application/pdf" -> "📕"
    f.mime.startsWith("audio/") -> "🎵"
    f.mime.startsWith("video/") -> "🎬"
    else -> "📄"
}

/** Öffnet die Datei in einer passenden anderen App (PDF-Reader, Galerie …). */
fun openExternal(ctx: Context, f: MyFile) {
    val i = Intent(Intent.ACTION_VIEW).setDataAndType(MyFiles.uriForOpen(ctx, f), f.mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try { ctx.startActivity(i) } catch (e: Exception) { Toast.makeText(ctx, "Keine App zum Öffnen gefunden", Toast.LENGTH_LONG).show() }
}

/** Vorschau: Bild verkleinert geladen, sonst ein Symbol. */
@Composable
fun FileThumb(f: MyFile, maxWidth: Int, modifier: Modifier, scale: ContentScale = ContentScale.Crop) {
    val cs = MaterialTheme.colorScheme
    if (f.isImage) {
        val bmp by produceState<ImageBitmap?>(null, f.id) { value = withContext(Dispatchers.IO) { SongImages.decode(MyFiles.file(f), maxWidth)?.asImageBitmap() } }
        val b = bmp
        if (b != null) Image(b, f.name, modifier, contentScale = scale)
        else Box(modifier.defaultMinSize(minHeight = 60.dp).background(cs.surfaceVariant), contentAlignment = Alignment.Center) { Text("🖼️") }
    } else {
        Box(modifier.defaultMinSize(minHeight = 60.dp).background(cs.surfaceVariant), contentAlignment = Alignment.Center) {
            Text(emoji(f), style = MaterialTheme.typography.headlineMedium)
        }
    }
}

/** „Meine Dateien“: eigener Ordner für Bilder und Dateien, mit Suche. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesScreen(onBack: () -> Unit, onOpenSong: (String) -> Unit) {
    val all by MyFiles.all.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var adding by rememberSaveable { mutableStateOf(false) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = remember(all, query) { all.filter { MyFiles.matches(it, query) }.sortedByDescending { it.added } }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Meine Dateien") }, navigationIcon = { TextButton(onClick = onBack) { Text("Zurück") } }) },
        floatingActionButton = { ExtendedFloatingActionButton(onClick = { adding = true }) { Text("＋ Datei hinzufügen") } },
    ) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Suchen: Name, Liedname, „Bild“, „PDF“ …") })
            when {
                all.isEmpty() -> Text("Noch nichts gespeichert. Tippe unten auf „Datei hinzufügen“, gib einen Namen ein und wähle ein Bild aus der Galerie oder eine Datei.",
                    style = MaterialTheme.typography.bodyMedium)
                shown.isEmpty() -> Text("Nichts gefunden für „$query“.", style = MaterialTheme.typography.bodyMedium)
                else -> {
                    Text("${shown.size} von ${all.size}", style = MaterialTheme.typography.labelSmall)
                    LazyVerticalGrid(GridCells.Adaptive(150.dp), Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 88.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(shown, key = { it.id }) { f -> FileCard(f) { openId = f.id } }
                    }
                }
            }
        }
    }
    if (adding) AddFileDialog(onClose = { adding = false })
    all.firstOrNull { it.id == openId }?.let { f -> FileDetailDialog(f, onClose = { openId = null }, onOpenSong = { openId = null; onOpenSong(it) }) }
}

@Composable
private fun FileCard(f: MyFile, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val song = if (f.songId.isNotBlank()) Library.find(f.songId) else null
    Column(Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.secondaryContainer).clickable(onClick = onClick)) {
        FileThumb(f, 400, Modifier.fillMaxWidth().height(110.dp))
        Column(Modifier.padding(10.dp)) {
            Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(MyFiles.kind(f) + (song?.let { " · ${it.title}" } ?: ""), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun FileDetailDialog(f: MyFile, onClose: () -> Unit, onOpenSong: (String) -> Unit) {
    val ctx = LocalContext.current
    var name by remember(f.id) { mutableStateOf(f.name) }
    var confirmDelete by remember(f.id) { mutableStateOf(false) }
    val song = if (f.songId.isNotBlank()) Library.find(f.songId) else null
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(f.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (f.isImage) FileThumb(f, 1400, Modifier.fillMaxWidth(), ContentScale.FillWidth)
                else FileThumb(f, 0, Modifier.fillMaxWidth().height(90.dp))
                Text("${MyFiles.kind(f)} · ${f.original} · ${DateFormat.getDateInstance().format(Date(f.added))}" + (song?.let { "\nZum Lied: ${it.title}" } ?: ""),
                    style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name") })
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(enabled = name.isNotBlank() && name.trim() != f.name, onClick = { MyFiles.rename(f.id, name) }) { Text("Name speichern") }
                    OutlinedButton(onClick = { openExternal(ctx, f) }) { Text("Öffnen in …") }
                    if (song != null) OutlinedButton(onClick = { onOpenSong(song.id) }) { Text("Zum Lied") }
                    OutlinedButton(onClick = { confirmDelete = true }) { Text("Löschen") }
                }
                if (f.isImage || f.mime == "application/pdf") de.pianoflow.ui.recordings.RecordButton(f.name)   // Noten-Bild/PDF anschauen und dabei aufnehmen
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Schließen") } },
    )
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("„${f.name}“ löschen?") },
        text = { Text("Die Datei wird aus PianoFlow entfernt (das Original in der Galerie bleibt).") },
        confirmButton = { TextButton(onClick = { MyFiles.delete(f.id); confirmDelete = false; onClose() }) { Text("Löschen") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Abbrechen") } },
    )
}

/** Name eingeben, Bild aus der Galerie oder beliebige Datei wählen, speichern. `songId` leer = frei im Ordner. */
@Composable
fun AddFileDialog(songId: String = "", defaultName: String = "", onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(defaultName) }
    var uri by remember { mutableStateOf<Uri?>(null) }
    var picked by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    fun take(u: Uri?) {
        if (u == null) return
        uri = u
        picked = MyFiles.displayName(ctx, u)
        if (name.isBlank()) name = picked.substringBeforeLast('.')
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { take(it) }
    val pickAny = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { take(it) }
    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text("Datei hinzufügen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name (danach kannst du suchen)") })
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickImage.launch("image/*") }) { Text("🖼️ Bild aus Galerie") }
                    OutlinedButton(onClick = { pickAny.launch(arrayOf("*/*")) }) { Text("📄 Datei wählen") }
                }
                Text(if (uri == null) "Noch nichts ausgewählt." else "Ausgewählt: $picked", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(enabled = uri != null && !busy, onClick = {
                val u = uri ?: return@TextButton
                busy = true
                scope.launch {
                    val r = withContext(Dispatchers.IO) { MyFiles.add(ctx, u, name, songId) }
                    busy = false
                    if (r != null) { Toast.makeText(ctx, "Gespeichert ✓", Toast.LENGTH_SHORT).show(); onClose() }
                    else Toast.makeText(ctx, "Konnte nicht gespeichert werden", Toast.LENGTH_LONG).show()
                }
            }) { Text(if (busy) "Speichert …" else "Speichern") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onClose) { Text("Abbrechen") } },
    )
}

/** Alle Dateien eines Liedes: im Notenblatt-Bildschirm Bilder groß (`large`), im Editor als kleine Zeilen. Löschen jederzeit möglich. */
@Composable
fun LinkedFilesBlock(songId: String, large: Boolean, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val all by MyFiles.all.collectAsState()
    val files = remember(all, songId) { all.filter { it.songId == songId }.sortedBy { it.added } }
    var delete by remember { mutableStateOf<MyFile?>(null) }
    if (files.isEmpty()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Meine Dateien zu diesem Lied", style = MaterialTheme.typography.titleSmall)
        for (f in files) key(f.id) {
            if (large && f.isImage) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FileThumb(f, 1800, Modifier.fillMaxWidth(), ContentScale.FillWidth)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(f.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                        TextButton(onClick = { openExternal(ctx, f) }) { Text("Öffnen") }
                        TextButton(onClick = { delete = f }) { Text("Löschen") }
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FileThumb(f, 200, Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)))
                    Column(Modifier.weight(1f)) {
                        Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                        Text(f.original, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(onClick = { openExternal(ctx, f) }) { Text("Öffnen") }
                    TextButton(onClick = { delete = f }) { Text("Löschen") }
                }
            }
        }
    }
    delete?.let { f ->
        AlertDialog(
            onDismissRequest = { delete = null },
            title = { Text("„${f.name}“ löschen?") },
            text = { Text("Die Datei wird aus PianoFlow entfernt.") },
            confirmButton = { TextButton(onClick = { MyFiles.delete(f.id); delete = null }) { Text("Löschen") } },
            dismissButton = { TextButton(onClick = { delete = null }) { Text("Abbrechen") } },
        )
    }
}

/** Abschnitt im Lied-Editor: Bild/Datei direkt zum Lied hinzufügen (Name = Liedname). */
@Composable
fun SongFilesSection(songId: String, songTitle: String) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    fun add(u: Uri?) {
        if (u == null) return
        scope.launch {
            val r = withContext(Dispatchers.IO) { MyFiles.add(ctx, u, songTitle, songId) }
            Toast.makeText(ctx, if (r != null) "Hinzugefügt ✓" else "Konnte nicht gespeichert werden", Toast.LENGTH_SHORT).show()
        }
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { add(it) }
    val pickAny = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { add(it) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Bilder & Dateien zu diesem Lied", style = MaterialTheme.typography.titleSmall)
        Text("Werden unter dem Liednamen abgelegt und sind unter „Meine Dateien“ über die Suche zu finden.", style = MaterialTheme.typography.labelSmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { pickImage.launch("image/*") }) { Text("🖼️ Bild aus Galerie") }
            OutlinedButton(onClick = { pickAny.launch(arrayOf("*/*")) }) { Text("📄 Datei wählen") }
        }
        LinkedFilesBlock(songId, large = false)
    }
}

