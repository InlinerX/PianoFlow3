package de.pianoflow.ui.recordings

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import de.pianoflow.audio.MicEngine
import de.pianoflow.audio.WavRecorder
import de.pianoflow.audio.WavSink
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Dateiname aus einem frei gewählten Namen (nur Buchstaben, Ziffern, Leerzeichen, - und _). */
internal fun safeRecordingName(name: String): String =
    name.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().take(50)

/** Freier Dateiname im Ordner: „Name.wav“, sonst „Name 2.wav“ usw. `ignore` = die Datei selbst (beim Umbenennen). */
internal fun uniqueRecordingFile(dir: File, name: String, ignore: File? = null): File {
    val base = safeRecordingName(name).ifBlank { "Aufnahme" }
    var f = File(dir, "$base.wav"); var i = 2
    while (f.exists() && f != ignore) { f = File(dir, "$base $i.wav"); i++ }
    return f
}

internal fun defaultRecordingName(title: String): String =
    safeRecordingName(title).ifBlank { "Aufnahme" } + " " + SimpleDateFormat("yyyy-MM-dd HH-mm", Locale.GERMANY).format(Date())

/** Kleiner Dialog mit einem Textfeld für den Namen. */
@Composable
internal fun NameDialog(title: String, initial: String, confirmLabel: String, dismissLabel: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit, cancelable: Boolean = true) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = { if (cancelable) onDismiss() },   // beim Speichern-Dialog nicht versehentlich verwerfen
        title = { Text(title) },
        text = { OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name der Aufnahme") }) },
        confirmButton = { TextButton(onClick = { onConfirm(name) }) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissLabel) } },
    )
}

/**
 * Aufnahme-Knopf für jeden Bildschirm mit Noten/Bild/Abspielen: ● fragt nach einem Namen und startet, ■ beendet und fragt noch einmal
 * nach dem Namen (oder verwirft). Gespeichert wird in „Meine Aufnahmen“. Läuft im Lernmodus das Mikrofon (`engine`), wird dessen Signal
 * mitgeschnitten, sonst nimmt `WavRecorder` auf. Mit `onCompare` erscheint nach dem Speichern „Vergleichen“. Nur auf Knopfdruck, nur lokal.
 */
@Composable
fun RecordButton(title: String, engine: MicEngine? = null, engineRunning: Boolean = false, onCompare: ((String) -> Unit)? = null) {
    val ctx = LocalContext.current
    val rec = remember { WavRecorder() }
    var sink by remember { mutableStateOf<WavSink?>(null) }
    var recording by remember { mutableStateOf(false) }
    var seconds by remember { mutableIntStateOf(0) }
    var current by remember { mutableStateOf<File?>(null) }
    var saved by remember { mutableStateOf<String?>(null) }
    var msg by remember { mutableStateOf("") }
    var askStart by remember { mutableStateOf(false) }
    var askStop by remember { mutableStateOf(false) }
    val dir = remember { File(ctx.filesDir, "recordings").also { it.mkdirs() } }

    fun finish() {
        if (!recording) return
        rec.stop(); engine?.tap = null; sink?.close(); sink = null
        recording = false; saved = current?.nameWithoutExtension
    }
    fun start(name: String) {
        val f = uniqueRecordingFile(dir, name.ifBlank { defaultRecordingName(title) })
        val ok = if (engine != null && engineRunning) {
            runCatching { val w = WavSink(f); sink = w; engine.tap = { s, n -> w.write(s, n) } }.isSuccess
        } else rec.start(f)
        if (ok) { current = f; recording = true; seconds = 0; saved = null; msg = "" } else msg = "Aufnahme konnte nicht gestartet werden."
    }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) askStart = true else msg = "Ohne Mikrofon-Berechtigung keine Aufnahme."
    }
    LaunchedEffect(recording) { while (recording) { delay(1000); seconds++ } }
    LaunchedEffect(engineRunning) { if (recording && sink != null && !engineRunning) { finish(); askStop = true } }   // Mikrofon im Lernmodus ausgeschaltet
    DisposableEffect(Unit) { onDispose { finish() } }   // Bildschirm verlassen: Aufnahme bleibt unter dem Startnamen gespeichert

    if (askStart) NameDialog("Aufnahme starten", defaultRecordingName(title), "● Starten", "Abbrechen",
        onConfirm = { askStart = false; start(it) }, onDismiss = { askStart = false })
    if (askStop) NameDialog("Aufnahme speichern", current?.nameWithoutExtension.orEmpty(), "Speichern", "Verwerfen",
        onConfirm = { n ->
            askStop = false
            val f = current
            if (f != null && f.exists()) {
                val target = uniqueRecordingFile(dir, n.ifBlank { f.nameWithoutExtension }, ignore = f)
                if (target != f && f.renameTo(target)) current = target
                saved = current?.nameWithoutExtension
            }
        },
        onDismiss = { askStop = false; current?.delete(); current = null; saved = null }, cancelable = false)

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!recording) OutlinedButton(onClick = {
            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) askStart = true
            else perm.launch(Manifest.permission.RECORD_AUDIO)
        }) { Text("● Aufnahme") }
        else Button(onClick = { finish(); askStop = true }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
            Text("■ Stopp %d:%02d".format(seconds / 60, seconds % 60))
        }
        val s = saved
        if (!recording && s != null) {
            Text("Gespeichert ✓", style = MaterialTheme.typography.labelSmall)
            if (onCompare != null) TextButton(onClick = { onCompare(current?.name ?: "$s.wav") }) { Text("Vergleichen") }
        }
        if (msg.isNotEmpty()) Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
    }
}

