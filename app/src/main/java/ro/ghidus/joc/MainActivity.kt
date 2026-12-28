package ro.ghidus.joc

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Point
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.view.Surface
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import ro.ghidus.joc.game.GameViewModel
import ro.ghidus.joc.game.Screen
import ro.ghidus.joc.ui.GhidusApp
import java.util.Locale

class MainActivity : ComponentActivity(), SensorEventListener {
    private val vm: GameViewModel by viewModels()
    private lateinit var sensors: SensorManager
    private var sensor: Sensor? = null
    private val gravity = FloatArray(3)
    private var primed = false

    override fun attachBaseContext(base: Context) = super.attachBaseContext(inRomanian(base))

    override fun onCreate(savedInstanceState: Bundle?) {
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        super.onCreate(savedInstanceState)
        sensors = getSystemService(SENSOR_SERVICE) as SensorManager
        sensor = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        vm.hasSensor = sensor != null
        setContent {
            LaunchedEffect(vm.screen) { applyWindow(vm.screen) }
            GhidusApp(vm)
        }
    }

    private fun applyWindow(screen: Screen) {
        val playing = screen == Screen.READY || screen == Screen.ROUND
        requestedOrientation = when (screen) {
            Screen.READY -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            // Frozen during a round so tilting can never flip the word.
            Screen.ROUND -> ActivityInfo.SCREEN_ORIENTATION_LOCKED
            else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        val keepOn = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        if (playing) window.addFlags(keepOn) else window.clearFlags(keepOn)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (playing) hide(WindowInsetsCompat.Type.systemBars()) else show(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onResume() {
        super.onResume()
        primed = false
        sensor?.let { sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    override fun onPause() {
        sensors.unregisterListener(this)
        vm.pause()
        super.onPause()
    }

    override fun onSensorChanged(event: SensorEvent) {
        // The raw accelerometer also feels hand movement, so smooth it; gravity comes pre-filtered.
        val keep = if (primed && event.sensor.type == Sensor.TYPE_ACCELEROMETER) 0.8f else 0f
        for (i in 0..2) gravity[i] = keep * gravity[i] + (1 - keep) * event.values[i]
        primed = true
        vm.onGravity(gravity[if (isNaturallyLandscape()) 1 else 0], gravity[2])
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    /** Sensor axes follow the device's natural orientation, which is landscape on some tablets. */
    @Suppress("DEPRECATION")
    private fun isNaturallyLandscape(): Boolean {
        val display = windowManager.defaultDisplay
        val size = Point().also(display::getRealSize)
        val unrotated = display.rotation == Surface.ROTATION_0 || display.rotation == Surface.ROTATION_180
        return unrotated == (size.x > size.y)
    }

    companion object {
        /**
         * The game is only in Romanian, so use Romanian plural rules whatever the phone's language.
         * Only the locale is overridden: copying the whole configuration would also freeze the
         * orientation at its launch value.
         */
        fun inRomanian(base: Context): Context = base.createConfigurationContext(
            Configuration().apply { setLocale(Locale.forLanguageTag("ro")) },
        )
    }
}
