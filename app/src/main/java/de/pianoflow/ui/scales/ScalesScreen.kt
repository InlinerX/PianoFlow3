package de.pianoflow.ui.scales

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.pianoflow.domain.*

/** Tonleitern üben: Tonart, Art, Hände, Oktaven, Richtung und Tempo wählen, dann im Lernmodus mit Mikrofon spielen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScalesScreen(onBack: () -> Unit, onStart: (Song) -> Unit) {
    var root by rememberSaveable { mutableIntStateOf(0) }
    var typeI by rememberSaveable { mutableIntStateOf(0) }
    var handsI by rememberSaveable { mutableIntStateOf(0) }      // 0 rechts, 1 links, 2 beide
    var octaves by rememberSaveable { mutableIntStateOf(1) }
    var dirI by rememberSaveable { mutableIntStateOf(2) }
    var bpm by rememberSaveable { mutableIntStateOf(60) }
    val type = ScaleType.entries[typeI]
    val dir = ScaleDir.entries[dirI]
    val hands = when (handsI) { 0 -> setOf(Hand.RIGHT); 1 -> setOf(Hand.LEFT); else -> setOf(Hand.RIGHT, Hand.LEFT) }
    val flats = Scales.fifths(root, type) < 0
    val preview = Scales.sequence(60 + root, type, octaves, dir).joinToString(" ") { Scales.noteName(it, flats) }

    @Composable fun title(t: String) = Text(t, style = MaterialTheme.typography.titleSmall)
    Scaffold(topBar = { TopAppBar(title = { Text("Tonleitern üben") }, navigationIcon = { TextButton(onClick = onBack) { Text("Zurück") } }) }) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            title("Tonart (Anfangston)")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Scales.ROOTS.forEach { (n, pc) -> FilterChip(root == pc, { root = pc }, label = { Text(if (type.minor) n.lowercase() else n) }) }
            }
            title("Art")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ScaleType.entries.forEachIndexed { i, t -> FilterChip(typeI == i, { typeI = i }, label = { Text(t.label) }) }
            }
            title("Hand")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(handsI == 0, { handsI = 0 }, label = { Text("Rechte Hand") })
                FilterChip(handsI == 1, { handsI = 1 }, label = { Text("Linke Hand") })
                FilterChip(handsI == 2, { handsI = 2 }, label = { Text("Beide") })
            }
            title("Umfang und Richtung")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(octaves == 1, { octaves = 1 }, label = { Text("1 Oktave") })
                FilterChip(octaves == 2, { octaves = 2 }, label = { Text("2 Oktaven") })
                ScaleDir.entries.forEachIndexed { i, d -> FilterChip(dirI == i, { dirI = i }, label = { Text(d.label) }) }
            }
            title("Tempo")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { bpm = (bpm - 5).coerceAtLeast(30) }) { Text("−") }
                Text("♩ = $bpm")
                OutlinedButton(onClick = { bpm = (bpm + 5).coerceAtMost(160) }) { Text("+") }
            }
            Text("Töne: $preview", style = MaterialTheme.typography.bodyMedium)
            if (handsI == 2) Text("Beide Hände spielen parallel, die linke eine Oktave tiefer.", style = MaterialTheme.typography.labelSmall)
            Button(onClick = { onStart(Scales.build(root, type, octaves, dir, hands, bpm)) }, Modifier.fillMaxWidth()) { Text("Üben starten") }
            Text("Im nächsten Bild „Üben starten“ tippen, dann spielst du die markierte Taste – die App wartet auf jeden richtigen Ton. Tipp: Erst langsam, dann mit „Tempo-Modus“ und Metronom.",
                style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(16.dp))
        }
    }
}

