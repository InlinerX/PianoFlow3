package de.pianoflow.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.pianoflow.data.Library
import de.pianoflow.data.Palette
import de.pianoflow.data.PracticeLog
import de.pianoflow.data.Stats

private data class Tile(val title: String, val phase: Int?, val emoji: String, val kind: Int)   // kind: 0/1/2 = Farbgruppe

// phase = null -> Einstellungen; 0 = fertig; sonst Phase, in der das Feature entsteht. Titel werden in AppNav zugeordnet – nicht umbenennen.
private val hero = Tile("Weitermachen", 0, "▶️", 0)
private val tiles = listOf(
    Tile("Alle Lieder", 0, "🎼", 0), Tile("Neue Lieder", 0, "✨", 0), Tile("Meine Favoriten", 0, "⭐", 0),
    Tile("Leichte Lieder", 0, "🟢", 1), Tile("Mittlere Lieder", 0, "🟡", 1), Tile("Schwere Lieder", 0, "🔴", 1),
    Tile("Genres entdecken", 0, "🧭", 2), Tile("Online-Suche", 0, "🔎", 2), Tile("Eigene Noten importieren", 0, "📥", 2),
    Tile("Lied erstellen", 0, "✏️", 0), Tile("Meine Aufnahmen", 0, "🎙️", 2),
    Tile("Meine Dateien", 0, "🗂️", 1), Tile("Weihnachtslieder", 0, "🎄", 1),
)

@Composable
fun HomeScreen(onOpenSettings: () -> Unit = {}, onOpenPlanned: (String, String) -> Unit, palette: Palette = Palette.BLUE, name: String = "") {
    val xmas = palette == Palette.CHRISTMAS
    val songs by Stats.all.collectAsState()
    val days by PracticeLog.days.collectAsState()
    val last = songs.entries.filter { Library.find(it.key) != null }.maxByOrNull { it.value.lastPlayed }?.let { Library.find(it.key) }
    val streak = PracticeLog.streak(days)
    fun open(t: Tile) { if (t.phase == null) onOpenSettings() else onOpenPlanned(t.title, t.phase.toString()) }
    Scaffold { pad ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            modifier = Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { Header(palette, name) }
            item(span = { GridItemSpan(maxLineSpan) }) { Hero(xmas, last?.title, streak) { open(hero) } }
            items(tiles) { t -> TileCard(t) { open(t) } }
        }
    }
}

@Composable
private fun Header(palette: Palette, name: String) {
    val cs = MaterialTheme.colorScheme
    val who = name.trim()
    val g = palette.greeting
    val sub = if (g != null) (if (who.isNotEmpty()) "$g, $who! Spiel dich in Stimmung." else "$g! Spiel dich in Stimmung.")
        else (if (who.isNotEmpty()) "Hallo $who! 👋 Noten, Liedtext und Akkorde – zum Mitspielen." else "Noten, Liedtext und Akkorde – zum Mitspielen.")
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(cs.primary, if (palette.holiday) cs.secondary else cs.tertiary)))
            .padding(22.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${palette.emoji} PianoFlow", style = MaterialTheme.typography.headlineMedium,
                color = cs.onPrimary, fontWeight = FontWeight.Bold)
            Text(sub, style = MaterialTheme.typography.bodyMedium, color = cs.onPrimary.copy(alpha = 0.92f))
        }
        if (palette.holiday) Text(palette.emoji, Modifier.align(Alignment.TopEnd), style = MaterialTheme.typography.displaySmall)
    }
}

@Composable
private fun Hero(xmas: Boolean, lastTitle: String?, streak: Int, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.horizontalGradient(listOf(cs.primaryContainer, cs.secondaryContainer)))
            .clickable(onClick = onClick).padding(20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(if (xmas) "🎁" else hero.emoji, style = MaterialTheme.typography.headlineLarge)
        Column(Modifier.weight(1f)) {
            Text("Weitermachen", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = cs.onPrimaryContainer)
            Text(lastTitle ?: "Dort weiterspielen, wo du aufgehört hast", style = MaterialTheme.typography.bodySmall, color = cs.onPrimaryContainer, maxLines = 1)
        }
        if (streak > 0) Text("🔥 $streak", style = MaterialTheme.typography.titleMedium, color = cs.onPrimaryContainer, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TileCard(t: Tile, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val (bg, fg) = when (t.kind) {
        0 -> cs.primaryContainer to cs.onPrimaryContainer
        1 -> cs.secondaryContainer to cs.onSecondaryContainer
        else -> cs.tertiaryContainer to cs.onTertiaryContainer
    }
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier.fillMaxWidth().height(116.dp).clip(shape)
            .background(Brush.linearGradient(listOf(bg, lerp(bg, cs.surface, 0.45f))))
            .clickable(onClick = onClick).padding(14.dp),
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(fg.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Text(t.emoji, style = MaterialTheme.typography.titleLarge)
            }
            Text(t.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = fg)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannedScreen(title: String, phase: String, onBack: () -> Unit) {
    Scaffold(topBar = {
        TopAppBar(title = { Text(title) }, navigationIcon = { TextButton(onClick = onBack) { Text("Zurück") } })
    }) { pad ->
        Box(Modifier.padding(pad).padding(24.dp)) {
            Text("Diese Funktion ist noch nicht umgesetzt (geplant in Phase $phase). Siehe PLAN.md.")
        }
    }
}

