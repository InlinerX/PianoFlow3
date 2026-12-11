package de.pianoflow

import android.app.Application
import android.util.Log
import java.io.File

/** Merkt sich Abstürze in crash.txt, damit die App beim nächsten Start die Fehlermeldung zeigen kann. */
class PianoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val old = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { File(filesDir, "crash.txt").writeText(Log.getStackTraceString(e).take(8000)) }
            old?.uncaughtException(t, e)
        }
    }
}
