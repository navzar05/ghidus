package ro.ghidus.joc.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Every sound in the game, computed from scratch as samples between -1 and 1. */
object Synth {
    const val RATE = 22050

    /** Plucked notes, one after another. */
    fun pluck(vararg notes: Double): DoubleArray {
        val step = RATE * 11 / 100
        val out = DoubleArray(step * (notes.size - 1) + RATE * 3 / 10)
        notes.forEachIndexed { n, hz ->
            for (i in n * step until out.size) {
                val t = (i - n * step) / RATE.toDouble()
                val wave = sin(2 * PI * hz * t) + 0.35 * sin(4 * PI * hz * t)
                out[i] += wave * (t / 0.004).coerceAtMost(1.0) * exp(-t * 14) * 0.4
            }
        }
        return out
    }

    /** Two flat, buzzy beeps, the second one lower: "nope". */
    fun nope(): DoubleArray = samples(0.42) { t ->
        val second = t >= 0.17
        val local = if (second) t - 0.17 else t
        val length = if (second) 0.24 else 0.12
        if (local > length) return@samples 0.0
        val hz = if (second) 116.5 else 174.6
        // Odd harmonics give the hollow sound of an old computer speaker.
        val buzz = (1..9 step 2).sumOf { k -> sin(2 * PI * hz * k * local) / k }
        buzz * fade(local, length, 0.006, 0.03)
    }.normalized(0.6)

    /** A rising swish, then a sharp crack. */
    fun whip(): DoubleArray {
        val noise = Random(7)
        var low = 0.0
        var lower = 0.0
        return samples(0.5) { t ->
            val white = noise.nextDouble(-1.0, 1.0)
            if (t < CRACK) {
                val rise = t / CRACK
                // The gap between two low-pass filters is a band that climbs as the whip speeds up.
                low += (0.08 + 0.5 * rise) * (white - low)
                lower += (0.02 + 0.2 * rise) * (white - lower)
                (low - lower) * rise.pow(3) * 0.7
            } else {
                val after = t - CRACK
                white * (exp(-after * 170) + 0.16 * exp(-after * 17))
            }
        }.normalized(0.9)
    }

    /** A short comic "mmm-aah" by a grown woman's voice: harmonics shaped by vowel resonances. */
    fun moan(): DoubleArray {
        val length = 1.0
        val noise = Random(3)
        var phase = 0.0
        var breath = 0.0
        return samples(length) { t ->
            val x = t / length
            val hz = 205 + 75 * sin(PI * x.pow(0.8)) - 25 * x + 4 * sin(2 * PI * 5.2 * t)
            phase += 2 * PI * hz / RATE
            val open = ((x - 0.12) / 0.25).coerceIn(0.0, 1.0)
            var voice = 0.0
            var k = 1
            while (k * hz < 4500) {
                val f = k * hz
                val vowel = peak(f, 300 + 520 * open, 110.0) +
                    open * (0.6 * peak(f, 1250.0, 130.0) + 0.25 * peak(f, 2850.0, 200.0))
                voice += sin(k * phase) / k * (0.05 + vowel)
                k++
            }
            breath += 0.35 * (noise.nextDouble(-1.0, 1.0) - breath)
            (voice + 0.1 * open * breath) * fade(t, length, 0.12, 0.45)
        }.normalized(0.75)
    }

    fun toPcm(wave: DoubleArray) =
        ShortArray(wave.size) { (wave[it].coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort() }

    private const val CRACK = 0.2

    private inline fun samples(seconds: Double, wave: (Double) -> Double) =
        DoubleArray((seconds * RATE).toInt()) { wave(it / RATE.toDouble()) }

    private fun fade(t: Double, length: Double, attack: Double, release: Double) =
        (t / attack).coerceIn(0.0, 1.0) * ((length - t) / release).coerceIn(0.0, 1.0)

    private fun peak(f: Double, center: Double, width: Double) = 1 / (1 + ((f - center) / width).pow(2))

    private fun DoubleArray.normalized(level: Double): DoubleArray {
        val top = maxOf { abs(it) }
        return DoubleArray(size) { this[it] / top * level }
    }
}
