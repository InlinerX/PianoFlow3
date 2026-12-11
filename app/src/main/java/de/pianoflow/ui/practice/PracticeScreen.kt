package de.pianoflow.ui.practice

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.pianoflow.data.PracticeLog
import de.pianoflow.domain.*

private data class Entry(val route: String, val emoji: String, val title: String, val desc: String, val level: String)

private fun fromExercises(group: String) = Exercises.all.filter { it.group == group }.map { Entry("exercise/${it.id}", it.emoji, it.title, it.desc, it.level) }

private val sections: List<Pair<String, List<Entry>>> = listOf(
    "Ohne Keyboard – einfach tippen" to listOf(
        Entry("ex-reading", "📖", "Notenlese-Quiz", "Eine Note erscheint im Notensystem – tippe den richtigen Namen. Violin- und Bassschlüssel.", "Leicht"),
        Entry("ex-ear", "👂", "Gehör-Training", "Töne und Intervalle erkennen: Erst hören, dann die richtige Taste oder das Intervall wählen.", "Mittel"),
        Entry("ex-rhythm", "🥁", "Taktgefühl (Metronom wird stumm)", "Klopfe mit dem Metronom mit – nach 8 Schlägen geht es aus und du musst das Tempo halten.", "Mittel"),
    ),
    "Grundlagen" to (listOf(Entry("scales", "🎹", "Tonleitern", "Alle Tonarten, Dur und Moll, ein oder zwei Oktaven, jede Hand oder beide.", "Leicht")) + fromExercises(Exercises.G_BASE)),
    "Schnell & Fingerfertig" to fromExercises(Exercises.G_FAST),
    "Beide Hände" to fromExercises(Exercises.G_BOTH),
    "Vom Blatt spielen" to fromExercises(Exercises.G_SIGHT),
)

/** Übungs-Fenster: alle Übungen an einem Ort. Die meisten laufen im Lernmodus (Mikrofon, Tasten, Notenblatt). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeScreen(onOpen: (String) -> Unit) {
    val days by PracticeLog.days.collectAsState()
    val today = (days[PracticeLog.today()] ?: 0L) / 60
    val streak = PracticeLog.streak(days)
    Scaffold(topBar = { TopAppBar(title = { Text("Üben") }) }) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Heute geübt: $today min · Serie: $streak ${if (streak == 1) "Tag" else "Tage"} 🔥", style = MaterialTheme.typography.titleMedium)
                        LinearProgressIndicator(progress = { (today / 10f).coerceIn(0f, 1f) }, Modifier.fillMaxWidth().padding(top = 8.dp))
                        Text("Tagesziel: 10 Minuten · Wähle eine Übung und tippe dann auf „Üben starten“.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            sections.forEach { (title, list) ->
                item { Text("● $title", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp)) }
                items(list, key = { it.route }) { e ->
                    Card(Modifier.fillMaxWidth().clickable { onOpen(e.route) }) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(46.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                                Text(e.emoji, style = MaterialTheme.typography.titleLarge)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(e.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(e.desc, style = MaterialTheme.typography.bodySmall)
                            }
                            val lc = when (e.level) { "Leicht" -> Color(0xFF2E9E5B); "Mittel" -> Color(0xFFF9A825); else -> Color(0xFFD32F2F) }
                            Text(e.level, style = MaterialTheme.typography.labelSmall, color = if (e.level == "Mittel") Color.Black else Color.White,
                                modifier = Modifier.clip(RoundedCornerShape(50)).background(lc).padding(horizontal = 8.dp, vertical = 2.dp))
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}

/** Einstellungen einer Übung (Tonart, Hände, Tempo, Tempo-Leiter), dann geht es in den Lernmodus. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseSetupScreen(exId: String, onBack: () -> Unit, onStart: (Song, Boolean) -> Unit) {
    val ex = Exercises.find(exId) ?: return
    var root by rememberSaveable { mutableIntStateOf(0) }
    var handsI by rememberSaveable { mutableIntStateOf(2) }      // 0 rechts, 1 links, 2 beide
    var bpm by rememberSaveable { mutableIntStateOf(ex.bpm) }
    var ladder by rememberSaveable { mutableStateOf(ex.ladder) }
    val hands = when (handsI) { 0 -> setOf(Hand.RIGHT); 1 -> setOf(Hand.LEFT); else -> setOf(Hand.RIGHT, Hand.LEFT) }
    @Composable fun title(t: String) = Text(t, style = MaterialTheme.typography.titleSmall)
    Scaffold(topBar = { TopAppBar(title = { Text("${ex.emoji} ${ex.title}") }, navigationIcon = { TextButton(onClick = onBack) { Text("Zurück") } }) }) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(ex.desc, style = MaterialTheme.typography.bodyMedium)
            if (ex.needsRoot) {
                title("Tonart (Dur)")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Scales.ROOTS.forEach { (n, pc) -> FilterChip(root == pc, { root = pc }, label = { Text(n) }) }
                }
            }
            if (ex.needsHands) {
                title("Hand")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(handsI == 0, { handsI = 0 }, label = { Text("Rechte Hand") })
                    FilterChip(handsI == 1, { handsI = 1 }, label = { Text("Linke Hand") })
                    FilterChip(handsI == 2, { handsI = 2 }, label = { Text("Beide") })
                }
            }
            title("Tempo")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { bpm = (bpm - 5).coerceAtLeast(30) }) { Text("−") }
                Text("♩ = $bpm")
                OutlinedButton(onClick = { bpm = (bpm + 5).coerceAtMost(200) }) { Text("+") }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Tempo-Leiter", style = MaterialTheme.typography.titleSmall)
                    Text("Ab 85 % Treffern wird es nach jedem Durchgang um 5 ♩ schneller (Mikrofon nötig).", style = MaterialTheme.typography.labelSmall)
                }
                Switch(ladder, { ladder = it })
            }
            if (ex.kind.name.startsWith("SIGHT")) Text("Bei jedem Start gibt es eine neue, zufällige Aufgabe.", style = MaterialTheme.typography.labelSmall)
            Button(onClick = { onStart(Exercises.build(ex, root, hands, bpm), ladder) }, Modifier.fillMaxWidth()) { Text("Übung öffnen") }
            Text("Im nächsten Bild „Üben starten“ tippen und auf deinem Keyboard spielen. Tipp: erst langsam, dann schneller.", style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(16.dp))
        }
    }
}
