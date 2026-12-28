package ro.ghidus.joc

import org.junit.Assert.*
import org.junit.Test
import ro.ghidus.joc.audio.Sounds.Cue
import ro.ghidus.joc.audio.Synth
import ro.ghidus.joc.audio.readWav
import java.io.ByteArrayInputStream
import java.io.File
import javax.sound.sampled.AudioFileFormat
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import kotlin.math.abs

class SoundTest {
    @Test fun adultWordsHaveTheirOwnSounds() {
        assertEquals(Cue.CORRECT, Cue.forAnswer(correct = true, adult = false))
        assertEquals(Cue.PASS, Cue.forAnswer(correct = false, adult = false))
        assertEquals(Cue.ADULT_CORRECT, Cue.forAnswer(correct = true, adult = true))
        assertEquals(Cue.ADULT_PASS, Cue.forAnswer(correct = false, adult = true))
    }

    @Test fun soundsAreAudibleShortAndClean() = Cue.entries.forEach { cue ->
        val wave = if (cue.recording == null) cue.wave() else {
            val samples = readWav(File("src/main/res/raw/adult_correct.wav").readBytes())
            DoubleArray(samples.size) { samples[it] / 32768.0 }
        }
        assertTrue("$cue has bad samples", wave.all { it.isFinite() })
        assertTrue("$cue level", wave.maxOf { abs(it) } in 0.3..1.0)
        assertTrue("$cue length", wave.size / Synth.RATE.toDouble() in 0.2..1.1)
        assertTrue("$cue ends with a click", abs(wave.last()) < 0.02)
        // Saved so they can be listened to on a computer.
        val pcm = Synth.toPcm(wave).flatMap { listOf(it.toInt().toByte(), (it.toInt() shr 8).toByte()) }.toByteArray()
        val format = AudioFormat(Synth.RATE.toFloat(), 16, 1, true, false)
        val file = File("build/sounds/$cue.wav").apply { parentFile.mkdirs() }
        AudioSystem.write(AudioInputStream(ByteArrayInputStream(pcm), format, wave.size.toLong()), AudioFileFormat.Type.WAVE, file)
    }
}
