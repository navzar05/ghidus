package ro.ghidus.joc.game

import kotlin.math.abs

enum class Tilt { CORRECT, PASS }

/**
 * Turns gravity along the screen's axis (z, in m/s²) into answers.
 * On a forehead z is near 0; it goes negative as the screen faces the floor
 * and positive as it faces the ceiling. After one answer the phone must come
 * back upright before another can count.
 */
class TiltDetector(private val trigger: Float = 6f, private val rearm: Float = 3f) {
    var isArmed = false
        private set

    fun reset() {
        isArmed = false
    }

    fun onGravity(z: Float): Tilt? {
        if (!isArmed) {
            if (abs(z) < rearm) isArmed = true
            return null
        }
        val tilt = when {
            z <= -trigger -> Tilt.CORRECT
            z >= trigger -> Tilt.PASS
            else -> return null
        }
        isArmed = false
        return tilt
    }

    companion object {
        /** [longSide] is gravity along the edge that points down when held in landscape. */
        fun isOnForehead(longSide: Float, z: Float) = abs(z) < 4f && abs(longSide) > 6f
    }
}
