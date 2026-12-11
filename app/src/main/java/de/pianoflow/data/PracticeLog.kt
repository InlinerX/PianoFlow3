package de.pianoflow.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/** Eine Übung (Name + Summe): Zeit, Anzahl Durchgänge, beste Trefferquote in %. */
data class ExStat(val title: String, val seconds: Long, val sessions: Int, val bestAcc: Int?, val last: Long)

/** Übungszeit pro Tag und Ergebnisse pro Übung (JSON-Datei, offline). Grundlage der Statistik-Seite. */
object PracticeLog {
    private var file: File? = null
    private val _days = MutableStateFlow<Map<String, Long>>(emptyMap())
    private val _ex = MutableStateFlow<Map<String, ExStat>>(emptyMap())
    val days: StateFlow<Map<String, Long>> = _days
    val exercises: StateFlow<Map<String, ExStat>> = _ex

    @Synchronized
    fun init(c: Context) {
        if (file != null) return
        val f = File(c.filesDir, "practice.json").also { file = it }
        if (!f.exists()) return
        runCatching {
            val o = JSONObject(f.readText())
            val d = HashMap<String, Long>()
            o.optJSONObject("days")?.let { dj -> for (k in dj.keys()) d[k] = dj.getLong(k) }
            val e = HashMap<String, ExStat>()
            o.optJSONObject("ex")?.let { ej ->
                for (k in ej.keys()) {
                    val s = ej.getJSONObject(k)
                    e[k] = ExStat(s.optString("t", k), s.getLong("sec"), s.getInt("n"), if (s.has("best")) s.getInt("best") else null, s.optLong("last", 0L))
                }
            }
            _days.value = d; _ex.value = e
        }
    }

    fun today(): String = LocalDate.now().toString()

    /** Übungszeit zum heutigen Tag addieren (Statistik-Balken, Serie). */
    @Synchronized
    fun addSeconds(sec: Long) {
        if (sec <= 0) return
        val t = today()
        _days.value = _days.value + (t to ((_days.value[t] ?: 0L) + sec))
        persist()
    }

    /** Ergebnis einer Übung merken (ohne Tageszeit – die kommt bei Lernmodus-Übungen schon über Stats.record). */
    @Synchronized
    fun recordExercise(id: String, title: String, seconds: Long, acc: Int?) {
        val old = _ex.value[id]
        val best = if (acc == null) old?.bestAcc else maxOf(old?.bestAcc ?: 0, acc)
        _ex.value = _ex.value + (id to ExStat(title, (old?.seconds ?: 0L) + seconds, (old?.sessions ?: 0) + 1, best, System.currentTimeMillis()))
        persist()
    }

    /** Für Tipp-Übungen (ohne Lernmodus): Tageszeit und Ergebnis zusammen. */
    @Synchronized
    fun recordSession(id: String, title: String, seconds: Long, acc: Int?) {
        if (seconds < 3) return
        addSeconds(seconds)
        recordExercise(id, title, seconds, acc)
    }

    /** Anzahl Tage in Folge mit Übung (heute noch nichts geübt zählt die Serie bis gestern weiter). */
    fun streak(days: Map<String, Long> = _days.value): Int {
        var d = LocalDate.now()
        if ((days[d.toString()] ?: 0L) <= 0L) d = d.minusDays(1)
        var n = 0
        while ((days[d.toString()] ?: 0L) > 0L) { n++; d = d.minusDays(1) }
        return n
    }

    /** Die letzten n Tage (älteste zuerst) mit Sekunden. */
    fun lastDays(n: Int, days: Map<String, Long> = _days.value): List<Pair<LocalDate, Long>> {
        val today = LocalDate.now()
        return (n - 1 downTo 0).map { i -> val d = today.minusDays(i.toLong()); d to (days[d.toString()] ?: 0L) }
    }

    private fun persist() {
        val f = file ?: return
        val o = JSONObject()
        o.put("days", JSONObject().apply { _days.value.forEach { (k, v) -> put(k, v) } })
        o.put("ex", JSONObject().apply {
            _ex.value.forEach { (id, s) ->
                put(id, JSONObject().put("t", s.title).put("sec", s.seconds).put("n", s.sessions).put("last", s.last)
                    .apply { s.bestAcc?.let { put("best", it) } })
            }
        })
        val tmp = File(f.parentFile, "practice.json.tmp"); tmp.writeText(o.toString()); tmp.renameTo(f)
    }
}
