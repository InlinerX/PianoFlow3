package de.pianoflow.domain

import java.util.Random

enum class ExKind { ARPEGGIO, HANON, FIVEFINGER, CONTRARY, INDEP_R, INDEP_L, CHORDS, INVERSIONS, THIRDS, TRILL, STRIDE, HANDSWITCH, SIGHT_EASY, SIGHT_MID, SIGHT_HARD }

/** Eine Übung, die als normales `Song`-Objekt erzeugt und im Lernmodus (Mikrofon, Tasten, Notenblatt) gespielt wird. */
data class Exercise(
    val kind: ExKind, val id: String, val emoji: String, val title: String, val desc: String, val level: String, val group: String,
    val needsRoot: Boolean = true, val needsHands: Boolean = false, val bpm: Int = 60, val ladder: Boolean = false,
)

object Exercises {
    const val G_BASE = "Grundlagen"
    const val G_FAST = "Schnell & Fingerfertig"
    const val G_BOTH = "Beide Hände"
    const val G_SIGHT = "Vom Blatt spielen"
    val groups = listOf(G_BASE, G_FAST, G_BOTH, G_SIGHT)

    val all = listOf(
        Exercise(ExKind.FIVEFINGER, "fivefinger", "🖐️", "Fünf-Finger-Muster", "Vier Muster in der Fünf-Finger-Lage – gleichmäßig und ohne Verkrampfen.", "Leicht", G_BASE, needsHands = true, bpm = 60),
        Exercise(ExKind.ARPEGGIO, "arpeggio", "🌈", "Dreiklänge rauf & runter", "Gebrochene Dur-Dreiklänge über zwei Oktaven.", "Mittel", G_BASE, needsHands = true, bpm = 60),
        Exercise(ExKind.INVERSIONS, "inversions", "🔄", "Akkord-Umkehrungen", "Grundstellung, 1. und 2. Umkehrung – erst hoch, dann zurück.", "Mittel", G_BASE, needsHands = true, bpm = 50),
        Exercise(ExKind.CHORDS, "chords", "🎼", "Akkordwechsel (Stufen I–IV–V)", "Dreiklänge rechts, Grundton links: C – F – G – C – a – F – G – C.", "Mittel", G_BASE, needsHands = true, bpm = 60),

        Exercise(ExKind.FIVEFINGER, "speedladder", "🪜", "Speed-Ladder", "Die Fünf-Finger-Muster in der Tempo-Leiter: Ab 85 % Treffern wird es automatisch um 5 ♩ schneller.", "Schwer", G_FAST, needsHands = true, bpm = 50, ladder = true),
        Exercise(ExKind.HANON, "hanon", "⚡", "Hanon-Fingerübung", "Klassisches Muster, das Stufe für Stufe wandert – beide Hände eine Oktave auseinander.", "Schwer", G_FAST, needsHands = true, bpm = 50),
        Exercise(ExKind.THIRDS, "thirds", "👫", "Terzen-Tonleiter", "Doppelgriffe: immer zwei Töne gleichzeitig in der rechten Hand.", "Schwer", G_FAST, bpm = 50),
        Exercise(ExKind.TRILL, "trill", "〰️", "Triller & Tremolo", "Zwei Töne in 16teln im Wechsel – Tempo und Gleichmäßigkeit.", "Schwer", G_FAST, needsHands = true, bpm = 50),

        Exercise(ExKind.CONTRARY, "contrary", "↔️", "Gegenbewegung", "Rechte Hand steigt, linke fällt – beide starten auf demselben Ton und treffen sich wieder.", "Mittel", G_BOTH, bpm = 60),
        Exercise(ExKind.INDEP_R, "indep_r", "🏃", "Rechts schnell, links ruhig", "Rechts 8tel, links Viertel (2 : 1) – die Hände unabhängig machen.", "Schwer", G_BOTH, bpm = 55),
        Exercise(ExKind.INDEP_L, "indep_l", "🚶", "Links schnell, rechts ruhig", "Links 8tel, rechts Viertel – die schwächere Hand trainieren.", "Schwer", G_BOTH, bpm = 55),
        Exercise(ExKind.STRIDE, "stride", "🦘", "Oompah-Begleitung (Stride)", "Links springt zwischen Bass und Akkord, rechts spielt die Melodie darüber.", "Schwer", G_BOTH, bpm = 60),
        Exercise(ExKind.HANDSWITCH, "handswitch", "🔀", "Hand-Wechsel", "Die Melodie wandert alle zwei Takte von rechts nach links und zurück.", "Mittel", G_BOTH, bpm = 60),

        Exercise(ExKind.SIGHT_EASY, "sight_easy", "👀", "Blattspiel leicht", "Neue Noten, nur rechte Hand, Fünf-Finger-Lage. Jedes Mal eine neue Aufgabe.", "Leicht", G_SIGHT, needsRoot = false, bpm = 60),
        Exercise(ExKind.SIGHT_MID, "sight_mid", "📖", "Blattspiel mittel", "Rechts Melodie mit 8teln, links Grundton – über eine Oktave.", "Mittel", G_SIGHT, needsRoot = false, bpm = 55),
        Exercise(ExKind.SIGHT_HARD, "sight_hard", "🔥", "Blattspiel schwer", "Größere Sprünge, 8tel und Begleitung links – ohne Vorbereitung.", "Schwer", G_SIGHT, needsRoot = false, bpm = 50),
    )

    fun find(id: String): Exercise? = all.firstOrNull { it.id == id }

    private val MAJ = intArrayOf(0, 2, 4, 5, 7, 9, 11)
    /** Tonleiterstufe d (auch negativ) über dem Grundton base. */
    private fun deg(base: Int, d: Int): Int = base + 12 * Math.floorDiv(d, 7) + MAJ[Math.floorMod(d, 7)]

    /** Letzte Note je Hand verlängern, damit der letzte Takt voll wird. */
    private fun finish(n: List<NoteEvent>): List<NoteEvent> {
        val out = ArrayList<NoteEvent>()
        for (h in listOf(Hand.RIGHT, Hand.LEFT)) {
            val hn = n.filter { it.hand == h }
            if (hn.isEmpty()) continue
            val end = hn.maxOf { it.startBeat + it.durBeats }
            val add = Math.ceil(end / 4.0 - 1e-9) * 4.0 - end
            out += hn.map { if (add > 1e-9 && Math.abs(it.startBeat + it.durBeats - end) < 1e-9) it.copy(durBeats = it.durBeats + add) else it }
        }
        return out.sortedBy { it.startBeat }
    }

    fun build(ex: Exercise, root: Int, hands: Set<Hand>, bpm: Int): Song {
        val rt = if (ex.needsRoot) root % 12 else 0
        val r = 60 + rt; val l = r - 12
        val n = ArrayList<NoteEvent>()
        fun add(m: Int, s: Double, d: Double, h: Hand) { n += NoteEvent(m, s, d, h) }
        fun baseOf(h: Hand) = if (h == Hand.RIGHT) r else l
        val hs = listOf(Hand.RIGHT, Hand.LEFT).filter { it in hands }
        when (ex.kind) {
            ExKind.ARPEGGIO -> {
                val up = listOf(0, 4, 7, 12, 16, 19, 24); val seq = up + up.reversed().drop(1)
                for (h in hs) seq.forEachIndexed { i, o -> add(baseOf(h) + o, i.toDouble(), 1.0, h) }
            }
            ExKind.HANON -> {
                val p = listOf(0, 2, 3, 4, 5, 4, 3, 2)
                for (h in hs) for (k in 0 until 6) p.forEachIndexed { i, d -> add(deg(baseOf(h), k + d), (k * 8 + i) * 0.5, 0.5, h) }
            }
            ExKind.FIVEFINGER -> {
                val pats = listOf(listOf(0, 1, 2, 3, 4, 3, 2, 1), listOf(0, 2, 1, 3, 2, 4, 3, 1), listOf(4, 3, 2, 1, 0, 1, 2, 3), listOf(0, 4, 1, 3, 2, 3, 1, 4))
                for (h in hs) pats.forEachIndexed { b, p -> p.forEachIndexed { i, d -> add(deg(baseOf(h), d), b * 4.0 + i * 0.5, 0.5, h) } }
            }
            ExKind.CONTRARY -> {
                val up = listOf(0, 2, 4, 5, 7, 9, 11, 12)
                val idx = (0..7).toList() + (6 downTo 0).toList()
                idx.forEachIndexed { i, k -> add(r + up[k], i.toDouble(), 1.0, Hand.RIGHT); add(l + up[7 - k], i.toDouble(), 1.0, Hand.LEFT) }
            }
            ExKind.INDEP_R, ExKind.INDEP_L -> {
                val fastHand = if (ex.kind == ExKind.INDEP_R) Hand.RIGHT else Hand.LEFT
                val slowHand = if (fastHand == Hand.RIGHT) Hand.LEFT else Hand.RIGHT
                val roots = listOf(0, 3, 4, 0); val fast = listOf(0, 1, 2, 3, 4, 3, 2, 1); val slow = listOf(0, 2, 4, 2)
                roots.forEachIndexed { bar, c ->
                    fast.forEachIndexed { i, d -> add(deg(baseOf(fastHand), c + d), bar * 4.0 + i * 0.5, 0.5, fastHand) }
                    slow.forEachIndexed { i, d -> add(deg(baseOf(slowHand), c + d), bar * 4.0 + i, 1.0, slowHand) }
                }
            }
            ExKind.CHORDS -> {
                val roots = listOf(0, 3, 4, 0, 5, 3, 4, 0)
                roots.forEachIndexed { bar, c ->
                    for (half in 0..1) {
                        val s = bar * 4.0 + half * 2.0
                        if (Hand.RIGHT in hands) for (o in listOf(0, 2, 4)) add(deg(r, c + o), s, 2.0, Hand.RIGHT)
                        if (Hand.LEFT in hands) add(deg(l, c), s, 2.0, Hand.LEFT)
                    }
                }
            }
            ExKind.INVERSIONS -> {
                val ch = listOf(listOf(0, 4, 7), listOf(4, 7, 12), listOf(7, 12, 16), listOf(12, 16, 19), listOf(7, 12, 16), listOf(4, 7, 12), listOf(0, 4, 7))
                ch.forEachIndexed { i, c -> for (h in hs) for (o in c) add(baseOf(h) + o, i * 2.0, 2.0, h) }
            }
            ExKind.THIRDS -> {
                val idx = (0..7).toList() + (6 downTo 0).toList()
                idx.forEachIndexed { i, d -> add(deg(r, d), i.toDouble(), 1.0, Hand.RIGHT); add(deg(r, d + 2), i.toDouble(), 1.0, Hand.RIGHT) }
            }
            ExKind.TRILL -> {
                val pairs = listOf(0 to 1, 1 to 2, 2 to 3, 1 to 2)
                for (h in hs) pairs.forEachIndexed { bar, (a, b) -> for (i in 0 until 16) add(deg(baseOf(h), if (i % 2 == 0) a else b), bar * 4.0 + i * 0.25, 0.25, h) }
            }
            ExKind.STRIDE -> {
                val roots = listOf(0, 3, 4, 0, 0, 3, 4, 0)
                roots.forEachIndexed { bar, c ->
                    val s = bar * 4.0
                    add(deg(l, c - 7), s, 1.0, Hand.LEFT)
                    for (o in listOf(0, 2, 4)) add(deg(l, c + o), s + 1, 1.0, Hand.LEFT)
                    add(deg(l, c - 3), s + 2, 1.0, Hand.LEFT)
                    for (o in listOf(0, 2, 4)) add(deg(l, c + o), s + 3, 1.0, Hand.LEFT)
                    listOf(4, 2, 4, 7).forEachIndexed { i, d -> add(deg(r, c + d), s + i, 1.0, Hand.RIGHT) }
                }
            }
            ExKind.HANDSWITCH -> {
                for (b in 0 until 8) {
                    val h = if ((b / 2) % 2 == 0) Hand.RIGHT else Hand.LEFT
                    listOf(b, b + 2, b + 4, b + 2).forEachIndexed { i, d -> add(deg(baseOf(h), d), b * 4.0 + i, 1.0, h) }
                }
            }
            ExKind.SIGHT_EASY, ExKind.SIGHT_MID, ExKind.SIGHT_HARD -> {
                val rnd = Random(System.nanoTime())
                val easy = ex.kind == ExKind.SIGHT_EASY; val mid = ex.kind == ExKind.SIGHT_MID
                val lo = if (ex.kind == ExKind.SIGHT_HARD) -2 else 0
                val hi = if (easy) 4 else if (mid) 7 else 9
                val leap = if (easy) 1 else if (mid) 2 else 3
                val simple = listOf(listOf(1.0, 1.0, 1.0, 1.0), listOf(2.0, 1.0, 1.0), listOf(1.0, 1.0, 2.0), listOf(2.0, 2.0), listOf(1.0, 2.0, 1.0))
                val eighth = listOf(listOf(0.5, 0.5, 1.0, 1.0, 1.0), listOf(1.0, 0.5, 0.5, 1.0, 1.0), listOf(1.0, 1.0, 0.5, 0.5, 1.0), listOf(0.5, 0.5, 0.5, 0.5, 2.0))
                val pats = if (easy) simple else simple + eighth
                var d = 0
                for (bar in 0 until 8) {
                    val pat = pats[rnd.nextInt(pats.size)]; var t = bar * 4.0
                    for (dur in pat) { d = (d + rnd.nextInt(2 * leap + 1) - leap).coerceIn(lo, hi); add(deg(r, d), t, dur, Hand.RIGHT); t += dur }
                }
                if (!easy) {
                    val chords = listOf(0, 3, 4, 0, 0, 3, 4, 0)
                    for (bar in 0 until 8) {
                        val c = chords[bar]
                        if (mid) add(deg(l, c), bar * 4.0, 4.0, Hand.LEFT)
                        else { add(deg(l, c), bar * 4.0, 2.0, Hand.LEFT); add(deg(l, c + 4), bar * 4.0 + 2, 2.0, Hand.LEFT) }
                    }
                }
            }
        }
        val fifths = Scales.fifths(rt, ScaleType.MAJOR)
        val keyName = if (ex.needsRoot) Keys.name(fifths, false) else "C-Dur"
        val handTxt = when (hs) { listOf(Hand.RIGHT) -> "rechte Hand"; listOf(Hand.LEFT) -> "linke Hand"; else -> "beide Hände" }
        val title = ex.title + (if (ex.needsRoot) " · ${Scales.noteName(r, fifths < 0)}-Dur" else "") + (if (ex.needsHands) " · $handTxt" else "")
        val id = if (ex.kind.name.startsWith("SIGHT")) "ex-${ex.id}" else "ex-${ex.id}-$rt-${hs.joinToString("") { it.name.take(1) }}"
        return Song(id, title, "", "", "Übung", bpm, "4/4", keyName, finish(n), 0)
    }
}
