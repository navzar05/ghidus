package ro.ghidus.joc.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Reads the samples of a 16-bit mono WAV file recorded at [Synth.RATE]. */
fun readWav(bytes: ByteArray): ShortArray {
    val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    fun tag(at: Int) = String(bytes, at, 4, Charsets.US_ASCII)
    require(tag(0) == "RIFF" && tag(8) == "WAVE")
    var at = 12
    while (true) {
        val size = data.getInt(at + 4)
        val body = at + 8
        when (tag(at)) {
            "fmt " -> require(
                data.getShort(body + 2).toInt() == 1 && data.getInt(body + 4) == Synth.RATE &&
                    data.getShort(body + 14).toInt() == 16,
            )
            "data" -> return ShortArray(size / 2) { data.getShort(body + it * 2) }
        }
        at = body + size + size % 2
    }
}
