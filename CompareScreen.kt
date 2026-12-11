package de.pianoflow.ui.recordings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.pianoflow.audio.WavReader
import de.pianoflow.data.Library
import de.pianoflow.domain.Hand
import de.pianoflow.learn.CompareResult
import de.pianoflow.learn.RecordingAnalyzer
import de.pianoflow.ui.keyboard.NoteNames
import de.pianoflow.ui.sheet.SheetView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/** Aufnahme mit einem Lied vergleichen: getroffen / ausgelassen / Zusatztöne / zu früh / zu spät, Tempo und Gleichmäßigkeit, Notenblatt farbig markiert. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompareScreen(fileName: String, songId: String, handsCode: Int, onBack: () -> Unit, onPractice: (String) -> Unit) {
    val ctx = LocalContext.current
    val song = remember(songId) { Library.find(songId) }
    val hands = when (handsCode) { 1 -> setOf(Hand.RIGHT); 2 -> setOf(Hand.LEFT); else -> setOf(Hand.RIGHT, Hand.LEFT) }
    var result by remember { mutableStateOf<CompareResult?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(fileName, songId, handsCode) {
        if (song == null) { error = "Lied nicht gefunden."; return@LaunchedEffect }
        val r = withContext(Dispatchers.Default) {
            val wav = WavReader.read(File(File(ctx.filesDir, "recordings"), fileName)) ?: return@withContext null
            RecordingAnalyzer.analyze(wav.samples, wav.sampleRate, song, hands, wav.truncated) { progress = it }
        }
        if (r == null) error = "Die Aufnahme konnte nicht gelesen werden." else result = r
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Vergleich", maxLines = 1) }, navigationIcon = { TextButton(onClick = onBack) { Text("Zurück") } }) }) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (song != null) Text(song.title + " · " + File(fileName).nameWithoutExtension, style = MaterialTheme.typography.titleSmall)
            val r = result
            when {
                error != null -> Text(error!!, color = MaterialTheme.colorScheme.error)
                r == null || song == null -> {
                    Text("Analysiere die Aufnahme … das kann bei langen Aufnahmen etwas dauern.")
                    LinearProgressIndicator(progress = { progress }, Modifier.fillMaxWidth())
                }
                else -> {
                    Summary(r, song.bpm)
                    val hit = r.steps.filter { it.played }.flatMap { it.notes }.toSet()
                    val miss = r.steps.filter { !it.played }.flatMap { it.notes }.toSet()
                    val hot = r.perMeasure.filter { it.problems > 0 }.map { it.measure }.toSet()
                    Text("Grün = getroffen · Rot = ausgelassen · Takte mit Problemen sind hervorgehoben", style = MaterialTheme.typography.labelSmall)
                    SheetView(song, 1.0f, highlighted = hit, highlightColor = Color(0xFF2E7D32), missed = miss, hotMeasures = hot)
                    Problems(r)
                    Button(onClick = { onPractice(songId) }, Modifier.fillMaxWidth()) { Text("Im Lernmodus üben") }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun Summary(r: CompareResult, songBpm: Int) {
    val total = r.steps.size.coerceAtLeast(1)
    val pct = (100.0 * r.hits / total).roundToInt()
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("$pct % getroffen", style = MaterialTheme.typography.headlineSmall)
            Text("${r.hits} von ${r.steps.size} Noten/Akkorden gespielt · ${r.missed} ausgelassen · ${r.extras.size} Zusatztöne")
            if (r.lateCount + r.earlyCount > 0) Text("Timing: ${r.lateCount} zu spät, ${r.earlyCount} zu früh (gemessen an deinem eigenen Grundtempo)")
            r.tempoBpm?.let { bpm ->
                val d = bpm / songBpm
                Text("Tempo: ca. ${bpm.roundToInt()} BPM (Lied: $songBpm)" + if (d < 0.85) " – langsamer als vorgegeben" else if (d > 1.15) " – schneller als vorgegeben" else "")
            }
            r.steadyMs?.let { ms ->
                val label = when { ms < 40 -> "sehr gleichmäßig"; ms < 80 -> "gleichmäßig"; ms < 130 -> "etwas wackelig"; else -> "ungleichmäßig" }
                Text("Gleichmäßigkeit: ±${ms.roundToInt()} ms – $label")
            }
            if (r.trend > 0) Text("Du wirst im Verlauf schneller – Metronom im Lernmodus hilft.")
            if (r.trend < 0) Text("Du wirst im Verlauf langsamer.")
            if (r.truncated) Text("Es wurden nur die ersten 4 Minuten der Aufnahme geprüft.", style = MaterialTheme.typography.labelSmall)
            if (pct < 30) Text("Nur wenig erkannt: Mikrofon näher ans Instrument, ruhiger Raum, und prüfe, ob Lied und Hand zur Aufnahme passen.",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun Problems(r: CompareResult) {
    val bad = r.perMeasure.filter { it.problems > 0 }
    if (bad.isEmpty() && r.extras.isEmpty()) { Text("Keine Auffälligkeiten – sehr gut! 🎉"); return }
    if (bad.isNotEmpty()) {
        Text("Takte mit Auffälligkeiten", style = MaterialTheme.typography.titleSmall)
        bad.sortedByDescending { it.problems }.take(12).sortedBy { it.measure }.forEach { m ->
            val parts = listOfNotNull(
                m.missed.takeIf { it > 0 }?.let { "$it ausgelassen" }, m.late.takeIf { it > 0 }?.let { "$it zu spät" },
                m.early.takeIf { it > 0 }?.let { "$it zu früh" }, m.extras.takeIf { it > 0 }?.let { "$it Zusatzton" })
            Text("Takt ${m.measure + 1}: ${parts.joinToString(", ")}", style = MaterialTheme.typography.bodyMedium)
        }
    }
    if (r.extras.isNotEmpty()) {
        Text("Zusätzlich gespielte Töne", style = MaterialTheme.typography.titleSmall)
        r.extras.take(12).forEach { e ->
            val s = e.timeSec.toInt()
            Text("bei %d:%02d – %s (um Takt %d)".format(s / 60, s % 60, NoteNames.full(e.midi), e.measure + 1), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

