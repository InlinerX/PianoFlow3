package de.pianoflow.audio

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Liest eine 16-bit-PCM-WAV-Datei (wie sie `WavRecorder` schreibt) als Mono-Float-Array. Höchstens `maxSeconds` (Rest wird abgeschnitten). */
class WavData(val samples: FloatArray, val sampleRate: Int, val truncated: Boolean)

object WavReader {
    fun read(file: File, maxSeconds: Int = 240): WavData? = runCatching {
        RandomAccessFile(file, "r").use { raf ->
            val head = ByteArray(minOf(raf.length(), 4096L).toInt()).also { raf.readFully(it) }
            val bb = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN)
            if (String(head, 0, 4) != "RIFF") return null
            var pos = 12; var rate = 44100; var channels = 1; var dataPos = -1L; var dataLen = 0L
            while (pos + 8 <= head.size) {
                val id = String(head, pos, 4); val len = bb.getInt(pos + 4).toLong() and 0xFFFFFFFFL
                if (id == "fmt ") { channels = bb.getShort(pos + 10).toInt(); rate = bb.getInt(pos + 12) }
                if (id == "data") { dataPos = (pos + 8).toLong(); dataLen = len; break }
                pos += 8 + len.toInt() + (len.toInt() and 1)
            }
            if (dataPos < 0 || channels < 1) return null
            val avail = raf.length() - dataPos
            if (dataLen <= 0 || dataLen > avail) dataLen = avail
            val frameBytes = 2 * channels
            val maxFrames = maxSeconds.toLong() * rate
            val frames = minOf(dataLen / frameBytes, maxFrames).toInt()
            val out = FloatArray(frames)
            raf.seek(dataPos)
            val buf = ByteArray(65536 * frameBytes)
            var i = 0
            while (i < frames) {
                val n = minOf(65536, frames - i)
                raf.readFully(buf, 0, n * frameBytes)
                val b = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
                for (j in 0 until n) {   // erster Kanal reicht
                    out[i + j] = b.getShort(j * frameBytes) / 32768f
                }
                i += n
            }
            WavData(out, rate, dataLen / frameBytes > maxFrames)
        }
    }.getOrNull()
}

