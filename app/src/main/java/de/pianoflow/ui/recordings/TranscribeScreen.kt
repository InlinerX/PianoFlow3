package de.pianoflow.ui.recordings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.pianoflow.audio.ToneSynth
import de.pianoflow.audio.WavReader
import de.pianoflow.data.Library
import de.pianoflow.learn.TranscribeRaw
import de.pianoflow.learn.Transcriber
import de.pianoflow.ui.keyboard.NoteNames
import de.pianoflow.ui.sheet.SheetView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Aufnahme in Noten umwandeln: Vorschau im Notenblatt, Tempo/Raster/Takt/Handtrennung einstellbar, dann als eigenes Lied speichern und im Editor öffnen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranscribeScreen(fileName: String, onBack: () -> Unit, onOpenEditor: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var raw by remember { mutableStateOf<TranscribeRaw?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var error by remember { mutableStateOf<String?>(null) }
    var bpm by remember { mutableIntStateOf(90) }
    var grid by remember { mutableIntStateOf(4) }
    var sig by remember { mutableStateOf("4/4") }
    var split by remember { mutableIntStateOf(60) }
    var title by remember { mutableStateOf(File(fileName).nameWithoutExtension) }
    val id = remember { Library.newId() }

    LaunchedEffect(fileName) {
        val r = withContext(Dispatchers.Default) {
            val wav = WavReader.read(File(File(ctx.filesDir, "recordings"), fileName)) ?: return@withContext null
            Transcriber.detect(wav.samples, wav.sampleRate, wav.truncated) { progress = it }
        }
        if (r == null) error = "Die Aufnahme konnte nicht gelesen werden." else { raw = r; bpm = Transcriber.defaultBpm(r.candidates) }
    }
    DisposableEffect(Unit) { onDispose { ToneSynth.stop() } }

    Scaffold(topBar = { TopAppBar(title = { Text("Aufnahme zu Noten") }, navigationIcon = { TextButton(onClick = onBack) { Text("Zurück") } }) }) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val r = raw
            when {
                error != null -> Text(error!!, color = MaterialTheme.colorScheme.error)
                r == null -> {
                    Text("Höre die Aufnahme ab … das kann bei langen Aufnahmen etwas dauern.")
                    LinearProgressIndicator(progress = { progress }, Modifier.fillMaxWidth())
                }
                r.notes.isEmpty() -> Text("Es wurden keine Töne erkannt. Tipp: näher am Instrument aufnehmen, ruhiger Raum, nicht zu leise.")
                else -> {
                    val song = remember(r, bpm, grid, sig, split, title) { Transcriber.quantize(r, bpm, grid, sig, split, title.ifBlank { "Aus Aufnahme" }, id) }
                    OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name des Liedes") })
                    Text("${r.onsets.size} Anschläge, ${r.notes.size} Töne erkannt · Tonart geschätzt: ${song.key}", style = MaterialTheme.typography.labelMedium)

                    Text("Tempo – wenn die Noten seltsam aussehen (viele 16tel, Triolen), anderes Tempo probieren", style = MaterialTheme.typography.titleSmall)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        r.candidates.sorted().forEach { c -> FilterChip(bpm == c, { bpm = c }, label = { Text("$c") }) }
                        OutlinedButton(onClick = { bpm = (bpm - 1).coerceAtLeast(30) }) { Text("−") }
                        Text("♩ = $bpm")
                        OutlinedButton(onClick = { bpm = (bpm + 1).coerceAtMost(200) }) { Text("+") }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(grid == 2, { grid = 2 }, label = { Text("Raster Achtel") })
                        FilterChip(grid == 4, { grid = 4 }, label = { Text("Raster 16tel") })
                        listOf("4/4", "3/4", "2/4", "6/8").forEach { s -> FilterChip(sig == s, { sig = s }, label = { Text(s) }) }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Rechte Hand ab", style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(onClick = { split = (split - 1).coerceAtLeast(36) }) { Text("−") }
                        Text(NoteNames.full(split).substringBefore(" "))
                        OutlinedButton(onClick = { split = (split + 1).coerceAtMost(84) }) { Text("+") }
                    }
                    SheetView(song, 1.0f)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { scope.launch(Dispatchers.Default) { ToneSynth.play(ToneSynth.render(song.notes, song.bpm), 1f) } }) { Text("Anhören") }
                        OutlinedButton(onClick = { ToneSynth.stop() }) { Text("Stopp") }
                    }
                    Button(onClick = { ToneSynth.stop(); Library.save(song); onOpenEditor(song.id) }, Modifier.fillMaxWidth()) { Text("Speichern und im Editor öffnen") }
                    Text("Am besten klappt es mit einstimmigen Melodien oder einfachen Akkorden. Fehler korrigierst du danach im Editor. Das Lied liegt dann in deiner Bibliothek (Genre „Eigene“).",
                        style = MaterialTheme.typography.labelSmall)
                    if (r.truncated) Text("Es wurden nur die ersten 4 Minuten umgewandelt.", style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

