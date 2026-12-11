package de.pianoflow.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.pianoflow.data.*
import java.time.format.TextStyle
import java.util.Locale

/** Statistik: Übungszeit, Serie, Wochen-Diagramm, Ergebnisse der Übungen und der Lieder. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(onBack: (() -> Unit)? = null) {
    val songs by Stats.all.collectAsState()
    val days by PracticeLog.days.collectAsState()
    val ex by PracticeLog.exercises.collectAsState()
    val songRows = songs.entries.filter { Library.find(it.key) != null }.sortedByDescending { it.value.lastPlayed }
    val tapSeconds = ex.filterKeys { it.startsWith("tap-") }.values.sumOf { it.seconds }
    val totalMin = (songs.values.sumOf { it.seconds } + tapSeconds) / 60
    val todayMin = (days[PracticeLog.today()] ?: 0L) / 60
    val week = PracticeLog.lastDays(7, days)
    val weekMin = week.sumOf { it.second } / 60
    val streak = PracticeLog.streak(days)
    val exRows = ex.entries.sortedByDescending { it.value.last }

    Scaffold(topBar = { TopAppBar(title = { Text("Statistik") }, navigationIcon = { if (onBack != null) TextButton(onClick = onBack) { Text("Zurück") } }) }) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("Heute", "$todayMin min", Modifier.weight(1f)); StatTile("Diese Woche", "$weekMin min", Modifier.weight(1f)); StatTile("Serie 🔥", "$streak ${if (streak == 1) "Tag" else "Tage"}", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("Gesamt", "$totalMin min", Modifier.weight(1f)); StatTile("Lieder", "${songRows.size}", Modifier.weight(1f)); StatTile("Übungen", "${ex.size}", Modifier.weight(1f))
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Letzte 7 Tage (Minuten)", style = MaterialTheme.typography.titleSmall)
                        WeekChart(week.map { (d, s) -> d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.GERMAN) to s })
                    }
                }
            }
            if (songs.isEmpty() && ex.isEmpty()) item { Text("Noch keine Übungen. Starte einen Lernmodus oder eine Übung im Reiter „Üben“.") }
            if (exRows.isNotEmpty()) {
                item { Text("Meine Übungen", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp)) }
                items(exRows, key = { "ex-" + it.key }) { (_, s) ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text(s.title, style = MaterialTheme.typography.titleSmall)
                            Text("${s.seconds / 60} min · ${s.sessions}× geübt" + (s.bestAcc?.let { " · beste Quote: $it %" } ?: ""), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (songRows.isNotEmpty()) {
                item { Text("Meine Lieder", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp)) }
                items(songRows, key = { "s-" + it.key }) { (id, s) ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text(Library.find(id)?.title ?: id, style = MaterialTheme.typography.titleSmall)
                            Text("${s.seconds / 60} min · ${s.sessions}× geübt · ${s.completions}× durchgespielt" + (s.bestMistakes?.let { " · beste Runde: $it Fehler" } ?: ""), style = MaterialTheme.typography.bodySmall)
                            val hot = s.hot.entries.sortedByDescending { it.value }.take(3)
                            if (hot.isNotEmpty()) Text("Schwierige Takte: " + hot.joinToString { "Takt ${it.key} (${it.value}×)" }, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun WeekChart(values: List<Pair<String, Long>>) {
    val bar = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurface.toArgb()
    Canvas(Modifier.fillMaxWidth().height(170.dp)) {
        val maxMin = (values.maxOf { it.second } / 60f).coerceAtLeast(10f)
        val w = size.width / values.size
        val paint = android.graphics.Paint().apply { isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER; textSize = 12.sp.toPx(); color = ink }
        val chartH = size.height - 44.dp.toPx()
        values.forEachIndexed { i, (label, sec) ->
            val min = sec / 60f
            val h = (chartH * (min / maxMin)).coerceAtLeast(3f)
            val top = size.height - 24.dp.toPx() - h
            drawRoundRect(bar, Offset(i * w + w * 0.2f, top), Size(w * 0.6f, h), CornerRadius(10f, 10f))
            drawContext.canvas.nativeCanvas.drawText(label, i * w + w / 2, size.height - 6.dp.toPx(), paint)
            if (min >= 1f) drawContext.canvas.nativeCanvas.drawText("${min.toInt()}", i * w + w / 2, top - 4.dp.toPx(), paint)
        }
    }
}
