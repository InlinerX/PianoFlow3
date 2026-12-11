package de.pianoflow

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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

