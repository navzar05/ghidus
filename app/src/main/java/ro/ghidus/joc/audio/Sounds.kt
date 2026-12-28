package ro.ghidus.joc.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import ro.ghidus.joc.R

/** Plays short sounds, nearly all of them synthesised at start-up. */
class Sounds(context: Context) {
    enum class Cue(val millis: Long, val recording: Int? = null, val wave: () -> DoubleArray = { DoubleArray(0) }) {
        CORRECT(60, wave = { Synth.pluck(587.33, 880.0) }),
        PASS(120, wave = Synth::nope),
        /** Cut from a free sample by the voice actor MagicalMysticVA, credited in the settings. */
        ADULT_CORRECT(60, R.raw.adult_correct),
        ADULT_PASS(120, wave = Synth::whip),
        /** Last seconds of a round: sound only, so it is not mistaken for an answer. */
        TICK(0, wave = { Synth.pluck(1046.5) }),
        /** Each second before a round, then its start. */
        COUNT(70, wave = { Synth.pluck(1046.5) }),
        START(400, wave = { Synth.pluck(783.99, 1174.66) }),
        END(350, wave = { Synth.pluck(659.25, 523.25, 392.0) });

        companion object {
            fun forAnswer(correct: Boolean, adult: Boolean) = when {
                adult -> if (correct) ADULT_CORRECT else ADULT_PASS
                else -> if (correct) CORRECT else PASS
            }
        }
    }

    var soundOn = true
    var vibrationOn = true

    @Suppress("DEPRECATION")
    private val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    private val tracks: Map<Cue, AudioTrack> = Cue.entries.mapNotNull { cue ->
        runCatching { cue to track(samples(context, cue)) }.getOrNull()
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

    private fun samples(context: Context, cue: Cue) = cue.recording?.let { id ->
        readWav(context.resources.openRawResource(id).use { it.readBytes() })
    } ?: Synth.toPcm(cue.wave())

    private fun track(pcm: ShortArray) = AudioTrack(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
        AudioFormat.Builder().setSampleRate(Synth.RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
        pcm.size * 2, AudioTrack.MODE_STATIC, 0,
    ).also { it.write(pcm, 0, pcm.size) }
}
