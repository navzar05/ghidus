package ro.ghidus.joc.game

import kotlin.math.abs

enum class Tilt { CORRECT, PASS }

/** How far the phone must lean, as gravity on the screen axis: about 50, 38 or 27 degrees. */
enum class Sensitivity(val trigger: Float) { LOW(7.5f), MEDIUM(6f), HIGH(4.5f) }

/**
 * Turns gravity along the screen's axis (z, in m/s²) into answers.
 * On a forehead z is near 0; it goes negative as the screen faces the floor
 * and positive as it faces the ceiling. After one answer the phone must come
 * back upright before another can count.
 */
class TiltDetector(var sensitivity: Sensitivity = Sensitivity.MEDIUM) {
    var isArmed = false
        private set

    fun reset() {
        isArmed = false
    }

    fun onGravity(z: Float): Tilt? {
        if (!isArmed) {
            if (abs(z) < REARM) isArmed = true
            return null
        }
        val tilt = when {
            z <= -sensitivity.trigger -> Tilt.CORRECT
            z >= sensitivity.trigger -> Tilt.PASS
            else -> return null
        }
        isArmed = false
        return tilt
    }

    companion object {
        private const val REARM = 3f

        /** [longSide] is gravity along the edge that points down when held in landscape. */
        fun isOnForehead(longSide: Float, z: Float) = abs(z) < 4f && abs(longSide) > 6f
    }
}
