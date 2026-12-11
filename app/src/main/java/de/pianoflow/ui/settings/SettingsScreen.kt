package de.pianoflow.ui.settings
import de.pianoflow.data.DisplayMode
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.pianoflow.data.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(repo: SettingsRepository, s: AppSettings, onBack: (() -> Unit)?, onOpenMic: () -> Unit) {
    val scope = rememberCoroutineScope()
    var scale by remember(s.noteScale) { mutableFloatStateOf(s.noteScale) }
    var name by remember { mutableStateOf(s.profileName) }
    val days by PracticeLog.days.collectAsState()
    val streak = PracticeLog.streak(days)
    val todayMin = (days[PracticeLog.today()] ?: 0L) / 60

    Scaffold(topBar = {
        TopAppBar(title = { Text("Profil & Einstellungen") }, navigationIcon = { if (onBack != null) TextButton(onClick = onBack) { Text("Zurück") } })
    }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                        Text(name.trim().firstOrNull()?.uppercase() ?: "🎹", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onPrimary)
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it.take(20); scope.launch { repo.setProfileName(name) } },
                        label = { Text("Dein Name") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                    Text("🔥 Serie: $streak ${if (streak == 1) "Tag" else "Tage"} · Heute geübt: $todayMin min", style = MaterialTheme.typography.bodyMedium)
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Ansicht", style = MaterialTheme.typography.titleMedium)
            DisplayMode.values().forEach { m ->
                RadioRow(m.label, s.displayMode == m) { scope.launch { repo.setDisplayMode(m) } }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Design", style = MaterialTheme.typography.titleMedium)
            ThemeMode.values().forEach { m ->
                RadioRow(m.label, s.themeMode == m) { scope.launch { repo.setThemeMode(m) } }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Farben", style = MaterialTheme.typography.titleMedium)
            Palette.values().filter { it != Palette.CUSTOM && !it.holiday }.forEach { p ->
                PaletteRow(p.label, Color(p.seed), s.palette == p) {
                    scope.launch { repo.setPalette(p); repo.setSnow(false) }
                }
            }
            Text("Feiertage & Anlässe", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            Palette.values().filter { it.holiday }.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { p -> HolidayCard(p, s.palette == p, Modifier.weight(1f)) { scope.launch { repo.setPalette(p); repo.setSnow(p.effect != Effect.NONE) } } }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Automatisch zum Feiertag", style = MaterialTheme.typography.titleSmall)
                    Text("Wechselt das Design passend zum Datum (Ostern, Silvester, Halloween …).", style = MaterialTheme.typography.labelSmall)
                }
                Switch(s.autoHoliday, { scope.launch { repo.setAutoHoliday(it) } })
            }
            Text("Eigene Farbe wählen", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
            SWATCHES.chunked(7).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { c ->
                        val sel = s.palette == Palette.CUSTOM && s.accent == c
                        Box(Modifier.size(38.dp).clip(CircleShape).background(Color(c))
                            .border(if (sel) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                            .clickable { scope.launch { repo.setAccent(c); repo.setPalette(Palette.CUSTOM); repo.setSnow(false) } })
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Animation (Schnee, Eier, Konfetti …) ein/aus", Modifier.weight(1f))
                Switch(s.snow, { scope.launch { repo.setSnow(it) } })
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Notengröße: ${(scale * 100).toInt()} %", style = MaterialTheme.typography.titleMedium)
            Slider(value = scale, onValueChange = { scale = it }, valueRange = 0.6f..2.0f,
                onValueChangeFinished = { scope.launch { repo.setNoteScale(scale) } })
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Mikrofon", style = MaterialTheme.typography.titleMedium)
            Button(onClick = onOpenMic) { Text("Mikrofon testen & kalibrieren") }
            Text("Das Mikrofon läuft nur im Lernmodus, im Mikrofontest und bei Aufnahmen, die du selbst startest. Nichts wird gespeichert oder übertragen, außer deinen eigenen Aufnahmen auf diesem Gerät.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
        }
    }
}

private val SWATCHES = listOf(
    0xFFE53935, 0xFFD81B60, 0xFF8E24AA, 0xFF5E35B1, 0xFF3949AB, 0xFF1E88E5, 0xFF00ACC1,
    0xFF00897B, 0xFF43A047, 0xFF7CB342, 0xFFFB8C00, 0xFFF4511E, 0xFF6D4C41, 0xFF546E7A,
)

@Composable
private fun PaletteRow(label: String, color: Color, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().selectable(selected, onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.size(24.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(12.dp))
        Text(label)
    }
}

@Composable
private fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().selectable(selected, onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Text(label)
    }
}


@Composable
private fun HolidayCard(p: Palette, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.clip(shape).background(Color(p.seed).copy(alpha = 0.18f))
            .border(if (selected) 3.dp else 0.dp, Color(p.seed), shape)
            .clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(p.emoji, style = MaterialTheme.typography.headlineSmall)
        Text(p.label, style = MaterialTheme.typography.labelLarge)
    }
}
