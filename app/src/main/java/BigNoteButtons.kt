package de.pianoflow.ui.keyboard

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LETTERS = listOf("C" to 0, "D" to 2, "E" to 4, "F" to 5, "G" to 7, "A" to 9, "H" to 11)

/** Zweite Eingabeart ohne Klaviertasten: sieben große Notenknöpfe (C D E F G A H), ♯/♭ und Oktave getrennt wählbar. Kaum Vertippen mit großen Fingern. */
@Composable
fun BigNoteButtons(
    octaveNo: Int, accidental: Int, selected: Int?,
    onAccidental: (Int) -> Unit, onOctave: (Int) -> Unit, onNote: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sym = when (accidental) { 1 -> "♯"; -1 -> "♭"; else -> "" }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((letter, base) in LETTERS) {
                val m = 12 * (octaveNo + 1) + base + accidental
                val label: @Composable () -> Unit = { Text(letter + sym, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                if (selected == m) Button(onClick = { onNote(m) }, Modifier.weight(1f).height(60.dp), contentPadding = PaddingValues(0.dp)) { label() }
                else FilledTonalButton(onClick = { onNote(m) }, Modifier.weight(1f).height(60.dp), contentPadding = PaddingValues(0.dp)) { label() }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(accidental == 1, { onAccidental(if (accidental == 1) 0 else 1) }, label = { Text("♯") })
            FilterChip(accidental == -1, { onAccidental(if (accidental == -1) 0 else -1) }, label = { Text("♭") })
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = { onOctave(-1) }) { Text("−") }
            Text("Oktave $octaveNo")
            OutlinedButton(onClick = { onOctave(1) }) { Text("+") }
        }
    }
}

