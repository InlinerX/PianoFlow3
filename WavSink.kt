package de.pianoflow.audio

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Schreibt PCM-16-Mono-Daten, die ein anderer (z. B. `MicEngine`) schon mitliest, als WAV-Datei. Lokal, nur auf Knopfdruck. */
class WavSink(file: File, private val sampleRate: Int = 44100) {
    private val raf = RandomAccessFile(file, "rw").also { it.setLength(0); it.write(ByteArray(44)) }
    private var total = 0L
    private var closed = false
    private var bytes = ByteArray(0)

    @Synchronized fun write(s: ShortArray, n: Int) {
        if (closed) return
        if (bytes.size < n * 2) bytes = ByteArray(n * 2)
        for (i in 0 until n) { bytes[2 * i] = (s[i].toInt() and 0xFF).toByte(); bytes[2 * i + 1] = (s[i].toInt() shr 8).toByte() }
        raf.write(bytes, 0, n * 2); total += n * 2
    }

    @Synchronized fun close() {
        if (closed) return
        closed = true
        val h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        h.put("RIFF".toByteArray()); h.putInt((36 + total).toInt()); h.put("WAVE".toByteArray())
        h.put("fmt ".toByteArray()); h.putInt(16); h.putShort(1); h.putShort(1)
        h.putInt(sampleRate); h.putInt(sampleRate * 2); h.putShort(2); h.putShort(16)
        h.put("data".toByteArray()); h.putInt(total.toInt())
        raf.seek(0); raf.write(h.array()); raf.close()
    }
}

