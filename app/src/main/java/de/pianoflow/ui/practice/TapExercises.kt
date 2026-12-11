package de.pianoflow.ui.practice

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.pianoflow.audio.Metronome
import de.pianoflow.audio.ToneSynth
import de.pianoflow.data.PracticeLog
import de.pianoflow.domain.*
import de.pianoflow.ui.keyboard.NoteNames
import de.pianoflow.ui.keyboard.PianoKeyboard
import de.pianoflow.ui.sheet.SheetView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Random
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

private val NAME_BUTTONS = listOf("C" to 0, "D" to 2, "E" to 4, "F" to 5, "G" to 7, "A" to 9, "H" to 11)
private val WHITE_PC = setOf(0, 2, 4, 5, 7, 9, 11)

/** Notenlese-Quiz: Note im Notensystem sehen, Namen tippen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteReadingScreen(onBack: () -> Unit) {
    val rnd = remember { Random() }
    var clef by rememberSaveable { mutableIntStateOf(0) }   // 0 Violin, 1 Bass, 2 gemischt
    fun fresh(): NoteEvent {
        val bass = clef == 1 || (clef == 2 && rnd.nextBoolean())
        val pool = (if (bass) 41..60 else 60..81).filter { it % 12 in WHITE_PC }
        return NoteEvent(pool[rnd.nextInt(pool.size)], 0.0, 4.0, if (bass) Hand.LEFT else Hand.RIGHT)
    }
    var note by remember { mutableStateOf(fresh()) }
    var right by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }
    var best by remember { mutableIntStateOf(0) }
    var msg by remember { mutableStateOf("") }
    var locked by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val t0 = remember { System.currentTimeMillis() }
    DisposableEffect(Unit) {
        onDispose { if (total > 0) PracticeLog.recordSession("tap-reading", "Notenlese-Quiz", (System.currentTimeMillis() - t0) / 1000, 100 * right / total) }
    }
    val song = remember(note) { Song("quiz", "", "", "", "Übung", 60, "4/4", "C-Dur", listOf(note), 0) }
    fun answer(pc: Int) {
        if (locked) return
        locked = true; total++
        if (pc == note.midi % 12) { right++; streak++; best = max(best, streak); msg = "✅ Richtig!" }
        else { streak = 0; msg = "❌ Das war ${NoteNames.short(note.midi)}" }
        scope.launch { delay(900); note = fresh(); msg = ""; locked = false }
    }
    Scaffold(topBar = { TopAppBar(title = { Text("📖 Notenlese-Quiz") }, navigationIcon = { TextButton(onClick = onBack) { Text("Zurück") } }) }) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Violinschlüssel", "Bassschlüssel", "Gemischt").forEachIndexed { i, t -> FilterChip(clef == i, { clef = i; note = fresh(); msg = ""; locked = false }, label = { Text(t) }) }
            }
            Text("Richtig: $right/$total · Serie: $streak · beste Serie: $best", style = MaterialTheme.typography.titleSmall)
            SheetView(song, 1.3f)
            Text(msg, style = MaterialTheme.typography.titleMedium, modifier = Modifier.height(28.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((name, pc) in NAME_BUTTONS) FilledTonalButton(onClick = { answer(pc) }, Modifier.weight(1f).height(60.dp), contentPadding = PaddingValues(0.dp)) {
                    Text(name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text("Es zählt nur der Notenname, nicht die Oktave. H ist das englische B.", style = MaterialTheme.typography.labelSmall)
        }
    }
}

private val INTERVALS = listOf(2 to "Sekunde", 4 to "Große Terz", 5 to "Quarte", 7 to "Quinte", 9 to "Große Sexte", 12 to "Oktave")

/** Gehör-Training: Einzelton auf der Klaviatur finden oder ein Intervall benennen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EarTrainingScreen(onBack: () -> Unit) {
    val rnd = remember { Random() }
    val scope = rememberCoroutineScope()
    var mode by rememberSaveable { mutableIntStateOf(0) }       // 0 Einzelton, 1 Intervall
    var hint by rememberSaveable { mutableStateOf(true) }
    var target by remember { mutableIntStateOf(60 + rnd.nextInt(13)) }
    var start by remember { mutableIntStateOf(55 + rnd.nextInt(13)) }
    var iv by remember { mutableIntStateOf(rnd.nextInt(INTERVALS.size)) }
    var picked by remember { mutableStateOf<Int?>(null) }
    var right by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    val t0 = remember { System.currentTimeMillis() }
    DisposableEffect(Unit) {
        onDispose { ToneSynth.stop(); if (total > 0) PracticeLog.recordSession("tap-ear", "Gehör-Training", (System.currentTimeMillis() - t0) / 1000, 100 * right / total) }
    }
    fun play() {
        val m = mode; val tg = target; val st = start; val iy = INTERVALS[iv].first
        scope.launch(Dispatchers.Default) {
            val notes = if (m == 0) listOf(NoteEvent(tg, 0.0, 1.0, Hand.RIGHT))
                else listOf(NoteEvent(st, 0.0, 1.0, Hand.RIGHT), NoteEvent(st + iy, 1.0, 1.0, Hand.RIGHT))
            ToneSynth.play(ToneSynth.render(notes, 100))
        }
    }
    fun next() { target = 60 + rnd.nextInt(13); start = 55 + rnd.nextInt(13); iv = rnd.nextInt(INTERVALS.size); picked = null; play() }
    LaunchedEffect(mode) { next() }
    fun settle(ok: Boolean, value: Int) {
        if (picked != null) return
        picked = value; total++; if (ok) right++
        scope.launch { delay(1100); next() }
    }
    val p = picked
    Scaffold(topBar = { TopAppBar(title = { Text("👂 Gehör-Training") }, navigationIcon = { TextButton(onClick = onBack) { Text("Zurück") } }) }) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(mode == 0, { mode = 0 }, label = { Text("Einzelton") })
                FilterChip(mode == 1, { mode = 1 }, label = { Text("Intervall") })
                if (mode == 0) FilterChip(hint, { hint = !hint }, label = { Text("Tastennamen") })
            }
            Text("Richtig: $right/$total", style = MaterialTheme.typography.titleSmall)
            Button(onClick = { play() }) { Text("🔊 Nochmal hören") }
            if (mode == 0) {
                Text("Welche Taste war das? (C4 bis C5)", style = MaterialTheme.typography.bodyMedium)
                PianoKeyboard(Modifier.fillMaxWidth().height(170.dp), first = 60, last = 72, labels = hint,
                    playing = if (p != null) setOf(target) else emptySet(), wrong = if (p != null && p != target) setOf(p) else emptySet(),
                    onKey = { m -> settle(m == target, m) })
            } else {
                Text("Wie groß ist der Abstand der beiden Töne?", style = MaterialTheme.typography.bodyMedium)
                INTERVALS.chunked(2).forEachIndexed { row, pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEachIndexed { j, (_, name) ->
                            val idx = row * 2 + j
                            val good = p != null && idx == iv
                            val bad = p != null && idx == p && idx != iv
                            val colors = when { good -> ButtonDefaults.filledTonalButtonColors(containerColor = androidx.compose.ui.graphics.Color(0xFF2E9E5B), contentColor = androidx.compose.ui.graphics.Color.White)
                                bad -> ButtonDefaults.filledTonalButtonColors(containerColor = androidx.compose.ui.graphics.Color(0xFFD32F2F), contentColor = androidx.compose.ui.graphics.Color.White)
                                else -> ButtonDefaults.filledTonalButtonColors() }
                            FilledTonalButton(onClick = { settle(idx == iv, idx) }, Modifier.weight(1f).height(56.dp), colors = colors) { Text(name) }
                        }
                    }
                }
            }
            Text(if (p == null) "" else if ((mode == 0 && p == target) || (mode == 1 && p == iv)) "✅ Richtig!" else "❌ Leider falsch – die richtige Antwort ist grün.", style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** Taktgefühl: 8 Schläge mit Metronom mitklopfen, dann 8 Schläge ohne – die App misst, wie gleichmäßig du bist. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RhythmScreen(onBack: () -> Unit) {
    val total = 16
    var bpm by rememberSaveable { mutableIntStateOf(80) }
    var phase by remember { mutableIntStateOf(0) }     // 0 bereit, 1 läuft, 2 fertig
    var beat by remember { mutableIntStateOf(0) }
    val taps = remember { mutableStateListOf<Long>() }
    val t0 = remember { longArrayOf(0L) }
    var result by remember { mutableStateOf("") }
    var score by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) { onDispose { Metronome.stop() } }
    LaunchedEffect(phase) {
        if (phase != 1) return@LaunchedEffect
        val period = 60.0 / bpm
        while (true) {
            val b = ((System.nanoTime() - t0[0]) / 1e9 / period).toInt()
            beat = b.coerceAtMost(total)
            if (b >= 8) Metronome.stop()
            if (b >= total) break
            delay(15)
        }
        Metronome.stop()
        val devs = HashMap<Int, Double>()
        for (t in taps.toList()) {
            val s = (t - t0[0]) / 1e9; val k = Math.round(s / period).toInt()
            if (k in 2 until total) { val dv = s - k * period; val old = devs[k]; if (old == null || abs(dv) < abs(old)) devs[k] = dv }
        }
        fun sd(l: List<Double>): Double { if (l.size < 2) return 0.0; val m = l.average(); return sqrt(l.sumOf { (it - m) * (it - m) } / l.size) }
        val sdAll = sd(devs.values.toList()) * 1000
        val sd1 = sd(devs.filterKeys { it < 8 }.values.toList()) * 1000
        val sd2 = sd(devs.filterKeys { it >= 8 }.values.toList()) * 1000
        score = ((100 - sdAll / 2.5) * devs.size / (total - 2)).toInt().coerceIn(0, 100)
        result = "Getroffene Schläge: ${devs.size} von ${total - 2}\nSchwankung mit Metronom: ±${sd1.toInt()} ms\nSchwankung ohne Metronom: ±${sd2.toInt()} ms"
        PracticeLog.recordSession("tap-rhythm", "Taktgefühl", (total * period).toLong().coerceAtLeast(3L), score)
        phase = 2
    }
    Scaffold(topBar = { TopAppBar(title = { Text("🥁 Taktgefühl") }, navigationIcon = { TextButton(onClick = onBack) { Text("Zurück") } }) }) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Tippe ab dem 3. Schlag in die große Fläche genau im Takt. Nach 8 Schlägen wird das Metronom stumm – halte das Tempo!", style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { if (phase != 1) bpm = (bpm - 5).coerceAtLeast(40) }) { Text("−") }
                Text("♩ = $bpm")
                OutlinedButton(onClick = { if (phase != 1) bpm = (bpm + 5).coerceAtMost(160) }) { Text("+") }
            }
            val bg = when (phase) { 1 -> if (beat < 8) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer; else -> MaterialTheme.colorScheme.surfaceVariant }
            Box(Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(24.dp)).background(bg)
                .pointerInput(Unit) { detectTapGestures(onPress = { if (phase == 1) taps.add(System.nanoTime()) }) },
                contentAlignment = Alignment.Center) {
                Text(when (phase) { 0 -> "Start drücken, dann hier tippen"; 1 -> "Schlag ${beat + 1}/$total · " + (if (beat < 8) "Metronom an" else "Metronom AUS – Tempo halten!"); else -> "Fertig" },
                    style = MaterialTheme.typography.titleMedium)
            }
            if (phase != 1) Button(onClick = { taps.clear(); result = ""; beat = 0; t0[0] = System.nanoTime(); Metronome.start(bpm); phase = 1 }, Modifier.fillMaxWidth()) {
                Text(if (phase == 0) "Start" else "Nochmal")
            }
            if (phase == 2) {
                Text("Ergebnis: $score %", style = MaterialTheme.typography.titleLarge)
                Text(result, style = MaterialTheme.typography.bodyMedium)
                Text("Je kleiner die Schwankung (in Millisekunden), desto gleichmäßiger spielst du.", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
