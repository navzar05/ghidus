package ro.ghidus.joc.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Short plucked notes synthesised at start-up; the app ships no audio files. */
class Sounds(context: Context) {
    enum class Cue(val millis: Long, vararg val notes: Double) {
        CORRECT(60, 587.33, 880.0),
        PASS(120, 392.0, 293.66),
        /** Last seconds of a round: sound only, so it is not mistaken for an answer. */
        TICK(0, 1046.5),
        /** Each second before a round, then its start. */
        COUNT(70, 1046.5),
        START(400, 783.99, 1174.66),
        END(350, 659.25, 523.25, 392.0),
    }

    var soundOn = true
    var vibrationOn = true

    @Suppress("DEPRECATION")
    private val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    private val tracks: Map<Cue, AudioTrack> = Cue.entries.mapNotNull { cue ->
        runCatching { cue to track(synth(cue.notes)) }.getOrNull()
    }.toMap()

    fun play(cue: Cue) {
        if (soundOn) tracks[cue]?.let {
            runCatching {
                it.stop()
                it.reloadStaticData()
                it.play()
            }
        }
        if (vibrationOn && cue.millis > 0) vibrate(cue.millis)
    }

    fun release() = tracks.values.forEach { it.release() }

    @Suppress("DEPRECATION")
    private fun vibrate(millis: Long) {
        val v = vibrator?.takeIf { it.hasVibrator() } ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createOneShot(millis, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            v.vibrate(millis)
        }
    }

    private fun synth(notes: DoubleArray): ShortArray {
        val step = RATE * 11 / 100
        val out = DoubleArray(step * (notes.size - 1) + RATE * 3 / 10)
        notes.forEachIndexed { n, hz ->
            for (i in n * step until out.size) {
                val t = (i - n * step) / RATE.toDouble()
                val attack = (t / 0.004).coerceAtMost(1.0)
                val wave = sin(2 * PI * hz * t) + 0.35 * sin(4 * PI * hz * t)
                out[i] += wave * attack * exp(-t * 14) * 0.4
            }
        }
        return ShortArray(out.size) { (out[it].coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort() }
    }

    private fun track(pcm: ShortArray) = AudioTrack(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
        AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
        pcm.size * 2, AudioTrack.MODE_STATIC, 0,
    ).also { it.write(pcm, 0, pcm.size) }

    private companion object { const val RATE = 22050 }
}
