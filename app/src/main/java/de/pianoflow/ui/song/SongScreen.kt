package de.pianoflow.ui.song
import de.pianoflow.data.DisplayMode
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.withContext
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.platform.LocalContext
import de.pianoflow.audio.ToneSynth
import de.pianoflow.io.MidiIO
import de.pianoflow.io.MusicXmlIO
import de.pianoflow.io.PdfExport
import de.pianoflow.data.*
import de.pianoflow.domain.*
import de.pianoflow.ui.files.AddFileDialog
import de.pianoflow.ui.recordings.RecordButton
import de.pianoflow.ui.files.LinkedFilesBlock
import de.pianoflow.ui.keyboard.PianoKeyboard
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay
import kotlin.math.max
import de.pianoflow.ui.sheet.SheetView
import de.pianoflow.ui.sheet.measureBeats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** MODUS A: normales Notenblatt. Keine Mikrofonerkennung; beim Anhören und beim Antippen der Tasten wird der klingende Ton auf Notenblatt und Tasten grün markiert. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongScreen(song: Song, settings: AppSettings, onBack: () -> Unit, onLearn: () -> Unit, onSearchImage: () -> Unit = {}, onCompare: (String) -> Unit = {}) {
    var scale by remember { mutableFloatStateOf(settings.noteScale) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val safeName = song.title.replace(Regex("[^A-Za-z0-9ÄÖÜäöüß _-]"), "_")
    val midiOut = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/midi")) { uri ->
        uri?.let { u -> ctx.contentResolver.openOutputStream(u)?.use { it.write(MidiIO.write(song)) } }
    }
    val xmlOut = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/xml")) { uri ->
        uri?.let { u -> ctx.contentResolver.openOutputStream(u)?.use { it.write(MusicXmlIO.write(song).toByteArray()) } }
    }
    val pdfOut = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        uri?.let { u -> ctx.contentResolver.openOutputStream(u)?.use { PdfExport.write(song, it) } }
    }
    var imgRefresh by remember { mutableIntStateOf(0) }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }?.let { SongImages.save(ctx, song.id, it) } != null }.getOrDefault(false)
            }
            if (ok) imgRefresh++ else Toast.makeText(ctx, "Das war kein Bild.", Toast.LENGTH_SHORT).show()
        }
    }
    var addFile by remember { mutableStateOf(false) }
    if (addFile) AddFileDialog(songId = song.id, defaultName = song.title, onClose = { addFile = false })
    DisposableEffect(Unit) { onDispose { ToneSynth.stop() } }

    // --- Anzeige des klingenden Tons (Anhören + eigenes Antippen) ---
    val mb = measureBeats(song.timeSig)
    val playNotes = remember(song) { unfoldRepeats(song, mb) }
    val repS = song.repeatFrom?.let { it * mb }; val repE = song.repeatTo?.let { (it + 1) * mb }
    val repLen = if (repS != null && repE != null && repE > repS) repE - repS else 0.0
    fun toSheetBeat(b: Double): Double = if (repLen > 0.0 && b >= repE!! - 1e-9) b - repLen else b   // Position im ungefalteten Notenblatt
    var playing by remember { mutableStateOf(false) }
    var runId by remember { mutableIntStateOf(0) }
    var playBeat by remember { mutableDoubleStateOf(0.0) }
    var tapped by remember { mutableStateOf<Int?>(null) }
    val endBeat = remember(playNotes) { playNotes.maxOfOrNull { it.startBeat + it.durBeats } ?: 0.0 }
    LaunchedEffect(runId) {
        if (!playing) return@LaunchedEffect
        val t0 = System.nanoTime()
        while (true) {
            val b = (System.nanoTime() - t0) / 1e9 * song.bpm / 60.0
            playBeat = b
            if (b > endBeat) break
            delay(30)
        }
        playing = false
    }
    val activeNow = if (playing) playNotes.filter { playBeat >= it.startBeat - 1e-9 && playBeat < it.startBeat + it.durBeats } else emptyList()
    val sheetActive: Set<NoteEvent> = (activeNow.map { it.copy(startBeat = toSheetBeat(it.startBeat)) } +
        (tapped?.let { m -> song.notes.filter { it.midi == m } } ?: emptyList())).toSet()
    val keysPlaying: Set<Int> = activeNow.map { it.midi }.toSet() + setOfNotNull(tapped)
    val nextMidis: Set<Int> = if (playing) playNotes.filter { it.startBeat > playBeat && it.startBeat <= playBeat + 1.0 }.map { it.midi }.toSet() - keysPlaying else emptySet()
    val minMidi = song.notes.minOfOrNull { it.midi } ?: 60; val maxMidi = song.notes.maxOfOrNull { it.midi } ?: 72
    val firstKey = (minMidi / 12) * 12; val lastKey = max(firstKey + 35, (maxMidi / 12) * 12 + 11)
    val scroll = rememberScrollState()
    var cursorY by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(cursorY, playing) { if (playing) scroll.animateScrollTo(max(0, cursorY.toInt() - 40)) }
    val green = Color(0xFF2E9E5B)

    Scaffold(topBar = {
        TopAppBar(title = { Text(song.title) }, navigationIcon = { TextButton(onClick = onBack) { Text("Zurück") } },
            actions = {
                TextButton(onClick = { scale = (scale - 0.15f).coerceAtLeast(0.6f) }) { Text("A−") }
                TextButton(onClick = { scale = (scale + 0.15f).coerceAtMost(2.0f) }) { Text("A+") }
            })
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (song.note.startsWith("Quelle:")) Text(song.note, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onSearchImage) { Text("🔎 Text/Noten als Bild suchen") }
                OutlinedButton(onClick = { pickImage.launch("image/*") }) { Text("🖼️ Bild aus Galerie") }
                OutlinedButton(onClick = { addFile = true }) { Text("📎 Datei hinzufügen") }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { playBeat = 0.0; playing = true; runId++; scope.launch(Dispatchers.Default) { ToneSynth.play(ToneSynth.render(playNotes, song.bpm)) } }) { Text("Anhören") }
                OutlinedButton(onClick = { playing = false; ToneSynth.stop() }) { Text("Stopp") }
                OutlinedButton(onClick = onLearn) { Text("Lernmodus") }
                RecordButton(song.title, onCompare = onCompare)
            }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { midiOut.launch("$safeName.mid") }) { Text("Export MIDI") }
                OutlinedButton(onClick = { xmlOut.launch("$safeName.musicxml") }) { Text("Export MusicXML") }
                OutlinedButton(onClick = { pdfOut.launch("$safeName.pdf") }) { Text("Export PDF") }
            }
            Text("${song.composer} · ${song.key} · ${song.timeSig} · ♩=${song.bpm}",
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall)
            val tap: (Int) -> Unit = { m ->
                tapped = m
                scope.launch(Dispatchers.Default) { ToneSynth.play(ToneSynth.render(listOf(NoteEvent(m, 0.0, 1.0, Hand.RIGHT)), 120)) }
                scope.launch { delay(450); if (tapped == m) tapped = null }
            }
            val sheetBeat: Double? = if (playing) toSheetBeat(playBeat) else null
            when (settings.displayMode) {
                DisplayMode.SHEET -> Column(Modifier.weight(1f).verticalScroll(scroll)) {
                    SheetView(song, scale, highlighted = sheetActive, highlightColor = green, currentBeat = sheetBeat, onCursorY = { cursorY = it })
                    LinkedFilesBlock(song.id, large = true, modifier = Modifier.padding(16.dp))
                }
                DisplayMode.KEYS -> PianoKeyboard(Modifier.fillMaxWidth().weight(1f).padding(8.dp), first = firstKey, last = lastKey, playing = keysPlaying, due = nextMidis, onKey = tap)
                DisplayMode.COMBINED -> {
                    Column(Modifier.weight(1f).verticalScroll(scroll)) {
                    SheetView(song, scale, highlighted = sheetActive, highlightColor = green, currentBeat = sheetBeat, onCursorY = { cursorY = it })
                    LinkedFilesBlock(song.id, large = true, modifier = Modifier.padding(16.dp))
                }
                    PianoKeyboard(Modifier.fillMaxWidth().height(140.dp).padding(8.dp), first = firstKey, last = lastKey, playing = keysPlaying, due = nextMidis, onKey = tap)
                }
            }
        }
    }
}

