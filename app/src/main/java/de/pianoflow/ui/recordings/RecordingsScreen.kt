package de.pianoflow.ui.recordings

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import de.pianoflow.audio.WavRecorder
import de.pianoflow.data.Library
import de.pianoflow.domain.Song
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun listWavs(dir: File): List<File> =
    dir.listFiles { f -> f.extension == "wav" }?.sortedByDescending { it.lastModified() } ?: emptyList()

/** Eigene Aufnahmen: nur auf Knopfdruck, nur lokal gespeichert (App-Speicher), jederzeit löschbar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordingsScreen(onBack: () -> Unit, onCompare: (String, String, Int) -> Unit = { _, _, _ -> }, onTranscribe: (String) -> Unit = {}) {
    val ctx = LocalContext.current
    val dir = remember { File(ctx.filesDir, "recordings").also { it.mkdirs() } }
    var files by remember { mutableStateOf(listWavs(dir)) }
    val rec = remember { WavRecorder() }
    var recording by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf<String?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var msg by remember { mutableStateOf("") }
    var compareFile by remember { mutableStateOf<File?>(null) }
    var query by remember { mutableStateOf("") }
    var askStart by remember { mutableStateOf(false) }
    var askStop by remember { mutableStateOf(false) }
    var renameFile by remember { mutableStateOf<File?>(null) }
    var currentRec by remember { mutableStateOf<File?>(null) }

    fun stopPlay() { player?.let { runCatching { it.stop() }; it.release() }; player = null; playing = null }
    fun startRec(name: String) {
        val f = uniqueRecordingFile(dir, name.ifBlank { defaultRecordingName("Aufnahme") })
        stopPlay()
        if (rec.start(f)) { currentRec = f; recording = true; msg = "" } else msg = "Aufnahme konnte nicht gestartet werden."
    }
    fun stopRec() { rec.stop(); recording = false; files = listWavs(dir); askStop = true }
    fun play(f: File) {
        stopPlay()
        runCatching {
            val mp = MediaPlayer()
            mp.setDataSource(f.absolutePath); mp.prepare()
            mp.setOnCompletionListener { stopPlay() }
            mp.start(); player = mp; playing = f.name
        }.onFailure { msg = "Abspielen fehlgeschlagen." }
    }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) askStart = true else msg = "Ohne Mikrofon-Berechtigung ist keine Aufnahme möglich."
    }
    DisposableEffect(Unit) { onDispose { rec.stop(); stopPlay() } }
    if (askStart) NameDialog("Aufnahme starten", defaultRecordingName("Aufnahme"), "● Starten", "Abbrechen",
        onConfirm = { askStart = false; startRec(it) }, onDismiss = { askStart = false })
    if (askStop) NameDialog("Aufnahme speichern", currentRec?.nameWithoutExtension.orEmpty(), "Speichern", "Verwerfen",
        onConfirm = { n ->
            askStop = false
            currentRec?.let { f -> if (f.exists()) { val t = uniqueRecordingFile(dir, n.ifBlank { f.nameWithoutExtension }, ignore = f); if (t != f) f.renameTo(t) } }
            currentRec = null; files = listWavs(dir)
        },
        onDismiss = { askStop = false; currentRec?.delete(); currentRec = null; files = listWavs(dir) }, cancelable = false)
    renameFile?.let { f -> NameDialog("Aufnahme umbenennen", f.nameWithoutExtension, "Speichern", "Abbrechen",
        onConfirm = { n -> val t = uniqueRecordingFile(dir, n.ifBlank { f.nameWithoutExtension }, ignore = f); if (t != f) f.renameTo(t); renameFile = null; files = listWavs(dir) },
        onDismiss = { renameFile = null }) }
    compareFile?.let { f -> PickSongDialog(onClose = { compareFile = null }, onPick = { song, hands -> compareFile = null; onCompare(f.name, song.id, hands) }) }

    Scaffold(topBar = { TopAppBar(title = { Text("Meine Aufnahmen") }, navigationIcon = { TextButton(onClick = { if (recording) stopRec(); onBack() }) { Text("Zurück") } }) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Aufnahmen entstehen nur, wenn du sie startest, bleiben auf diesem Gerät und werden nie hochgeladen.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            if (!recording) Button(onClick = {
                if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) askStart = true
                else perm.launch(Manifest.permission.RECORD_AUDIO)
            }) { Text("● Aufnahme starten") }
            else Button(onClick = { stopRec() }) { Text("■ Aufnahme beenden") }
            if (recording) Text("Aufnahme läuft …")
            if (msg.isNotEmpty()) Text(msg, color = MaterialTheme.colorScheme.error)
            if (files.isNotEmpty()) OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Aufnahmen suchen") })
            val shown = files.filter { query.isBlank() || it.nameWithoutExtension.contains(query, ignoreCase = true) }
            if (files.isEmpty()) Text("Noch keine Aufnahmen.") else if (shown.isEmpty()) Text("Nichts gefunden für „$query“.") else Text("${shown.size} von ${files.size}", style = MaterialTheme.typography.labelSmall)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shown, key = { it.name }) { f ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text(f.nameWithoutExtension, style = MaterialTheme.typography.titleMedium)
                            Text("${(f.length() - 44).coerceAtLeast(0) / 88200} s · " + SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.GERMANY).format(Date(f.lastModified())), style = MaterialTheme.typography.bodySmall)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (playing == f.name) OutlinedButton(onClick = { stopPlay() }) { Text("■ Stopp") }
                                else OutlinedButton(enabled = !recording, onClick = { play(f) }) { Text("▶ Abspielen") }
                                OutlinedButton(enabled = !recording, onClick = { stopPlay(); compareFile = f }) { Text("Vergleichen") }
                                OutlinedButton(enabled = !recording, onClick = { stopPlay(); onTranscribe(f.name) }) { Text("In Noten umwandeln") }
                                OutlinedButton(enabled = !recording, onClick = { renameFile = f }) { Text("Umbenennen") }
                                OutlinedButton(enabled = !recording, onClick = { if (playing == f.name) stopPlay(); f.delete(); files = listWavs(dir) }) { Text("Löschen") }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Welches Lied hast du gespielt? Suche + Hand (beide / rechte / linke), dann startet der Vergleich. */
@Composable
private fun PickSongDialog(onClose: () -> Unit, onPick: (Song, Int) -> Unit) {
    val songs by Library.songs.collectAsState()
    var q by remember { mutableStateOf("") }
    var hands by remember { mutableIntStateOf(0) }   // 0 beide, 1 rechte, 2 linke
    val list = remember(songs, q) { songs.filter { it.notes.isNotEmpty() && (q.isBlank() || listOf(it.title, it.composer, it.genre).any { s -> s.contains(q, ignoreCase = true) }) }.take(40) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Welches Lied hast du gespielt?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Lied suchen") })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(hands == 0, { hands = 0 }, label = { Text("Beide Hände") })
                    FilterChip(hands == 1, { hands = 1 }, label = { Text("Rechts") })
                    FilterChip(hands == 2, { hands = 2 }, label = { Text("Links") })
                }
                LazyColumn(Modifier.heightIn(max = 280.dp)) {
                    items(list, key = { it.id }) { s -> Text(s.title, Modifier.fillMaxWidth().clickable { onPick(s, hands) }.padding(vertical = 12.dp)) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onClose) { Text("Abbrechen") } },
    )
}

