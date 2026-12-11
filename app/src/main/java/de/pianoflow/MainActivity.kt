package de.pianoflow

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.ui.unit.dp
import java.io.File
import androidx.compose.ui.Modifier
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.pianoflow.data.*
import de.pianoflow.ui.navigation.AppNav
import de.pianoflow.ui.share.ShareImageDialog
import de.pianoflow.ui.theme.PianoFlowTheme
import de.pianoflow.ui.theme.EffectOverlay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Ist die App beim letzten Start abgestürzt, zeigen wir die Fehlermeldung an, statt sofort wieder zu schließen.
        val crashFile = File(filesDir, "crash.txt")
        if (crashFile.exists()) {
            val text = runCatching { crashFile.readText() }.getOrDefault("(Fehlermeldung nicht lesbar)")
            setContent {
                MaterialTheme {
                    CrashScreen(text,
                        onCopy = { (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("PianoFlow-Absturz", text)) },
                        onRetry = { crashFile.delete(); recreate() })
                }
            }
            return
        }
        val repo = SettingsRepository(applicationContext)
        Library.init(applicationContext)
        MyFiles.init(applicationContext)
        Stats.init(applicationContext)
        PracticeLog.init(applicationContext)
        handleIntent(intent)
        setContent {
            val s by repo.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            val dark = when (s.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val holiday = if (s.autoHoliday) Holidays.paletteFor(java.time.LocalDate.now()) else null   // „Automatisch zum Feiertag“
            val pal = holiday ?: s.palette
            val fx = when { holiday != null -> holiday.effect; s.snow -> if (pal.effect != Effect.NONE) pal.effect else Effect.SNOW; else -> Effect.NONE }
            PianoFlowTheme(dark, pal, s.accent) {
                Box(Modifier.fillMaxSize()) {
                    AppNav(repo, s.copy(palette = pal))
                    if (fx != Effect.NONE) EffectOverlay(fx, Modifier.fillMaxSize())
                }
                SharedImage.uri.value?.let { u -> ShareImageDialog(u) { SharedImage.uri.value = null } }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    /** „Teilen“ eines Bildes aus einer anderen App -> Dialog „zu welchem Lied speichern?“. */
    @Suppress("DEPRECATION")
    private fun handleIntent(i: Intent?) {
        val it = i ?: return
        if (it.action != Intent.ACTION_SEND || it.type?.startsWith("image/") != true) return
        val u: Uri? = if (Build.VERSION.SDK_INT >= 33) it.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) else it.getParcelableExtra(Intent.EXTRA_STREAM)
        if (u != null) SharedImage.uri.value = u
    }
}

@androidx.compose.runtime.Composable
private fun CrashScreen(text: String, onCopy: () -> Unit, onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("PianoFlow ist beim letzten Start abgestürzt", style = MaterialTheme.typography.titleLarge)
        Text("Tippe auf „Kopieren“ und schicke mir den Text. Dann kann ich den Fehler genau beheben.", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onCopy) { Text("Kopieren") }
            OutlinedButton(onClick = onRetry) { Text("Nochmal starten") }
        }
        SelectionContainer(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text(text, style = MaterialTheme.typography.bodySmall)
        }
    }
}
