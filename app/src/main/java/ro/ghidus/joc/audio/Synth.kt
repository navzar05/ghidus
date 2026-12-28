package ro.ghidus.joc.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/** Sounds computed from scratch as samples between -1 and 1. */
object Synth {
    const val RATE = 44100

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

    /** A quick swish, then a loud crack that bounces off the walls. */
    fun whip(): DoubleArray {
        val noise = Random(7)
        val swish = Resonator()
        val snap = Resonator()
        val dry = samples(0.75) { t ->
            val white = noise.nextDouble(-1.0, 1.0)
            if (t < CRACK) {
                val rise = t / CRACK
                swish.next(white, 500 + 3500 * rise * rise, 900.0) * rise.pow(4) * 0.5
            } else {
                val after = t - CRACK
                // The tip breaks the sound barrier: one hard pressure jump, then a bright burst.
                val jump = if (after < 0.0012) 1 - after / 0.0006 else 0.0
                val burst = white * exp(-after * 320) + snap.next(white, 2600.0, 1800.0) * 2.5 * exp(-after * 55)
                tanh(6 * (jump + burst))
            }
        }
        return dry.withEcho(0.35, 0.023, 0.037, 0.061, 0.089).fadedEnd(0.1).normalized(0.98)
    }

    fun toPcm(wave: DoubleArray) =
        ShortArray(wave.size) { (wave[it].coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort() }

    private const val CRACK = 0.13

    private inline fun samples(seconds: Double, wave: (Double) -> Double) =
        DoubleArray((seconds * RATE).toInt()) { wave(it / RATE.toDouble()) }

    private fun fade(t: Double, length: Double, attack: Double, release: Double) =
        (t / attack).coerceIn(0.0, 1.0) * ((length - t) / release).coerceIn(0.0, 1.0)

    private fun DoubleArray.normalized(level: Double): DoubleArray {
        val top = maxOf { abs(it) }
        return DoubleArray(size) { this[it] / top * level }
    }

    /** Lets through a band of sound around a frequency that may change while playing. */
    private class Resonator {
        private var y1 = 0.0
        private var y2 = 0.0

        fun next(input: Double, center: Double, width: Double): Double {
            val r = exp(-PI * width / RATE)
            val y = (1 - r) * input + 2 * r * cos(2 * PI * center / RATE) * y1 - r * r * y2
            y2 = y1
            y1 = y
            return y
        }
    }

    private fun DoubleArray.withEcho(level: Double, vararg delays: Double): DoubleArray {
        val out = copyOf()
        delays.forEachIndexed { n, delay ->
            val shift = (delay * RATE).toInt()
            for (i in shift until size) out[i] += this[i - shift] * level * 0.65.pow(n)
        }
        return out
    }

    private fun DoubleArray.fadedEnd(seconds: Double): DoubleArray {
        val tail = (seconds * RATE).toInt()
        return DoubleArray(size) { this[it] * ((size - 1 - it) / tail.toDouble()).coerceAtMost(1.0) }
    }
}
