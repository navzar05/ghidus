package ro.ghidus.joc

import org.junit.After
import android.content.SharedPreferences
import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.SensorEventBuilder
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSensor
import ro.ghidus.joc.game.GameViewModel
import ro.ghidus.joc.game.Screen
import java.io.File

/** Drives the real activity, feeding it sensor events and taps. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "en-w411dp-h891dp-port-xhdpi")
abstract class AppTestBase {
    @get:Rule val ui = createEmptyComposeRule()

    protected val sensors = ApplicationProvider.getApplicationContext<Context>()
        .getSystemService(Context.SENSOR_SERVICE) as SensorManager
    protected lateinit var gravity: Sensor
    protected lateinit var scenario: ActivityScenario<MainActivity>
    protected lateinit var vm: GameViewModel

    /** The app's own storage. AndroidX keeps the first simulated Application for the whole test process. */
    protected fun savedData(): SharedPreferences =
        vm.getApplication<Application>().getSharedPreferences("ghidus", Context.MODE_PRIVATE)

    /** Stops words and settings from one test leaking into the next. */
    @After fun clearSavedData() {
        if (::vm.isInitialized) savedData().edit().clear().commit()
    }

    protected fun launch(withSensor: Boolean = true) {
        gravity = ShadowSensor.newInstance(Sensor.TYPE_GRAVITY)
        if (withSensor) shadowOf(sensors).addSensor(gravity)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        scenario.onActivity { vm = ViewModelProvider(it)[GameViewModel::class.java] }
        ui.waitForIdle()
    }

    protected fun advance(ms: Long) {
        ShadowLooper.idleMainLooper(ms, java.util.concurrent.TimeUnit.MILLISECONDS)
        ui.waitForIdle()
    }

    protected fun hold(z: Float, x: Float = 9.6f, y: Float = 0f) {
        shadowOf(sensors).sendSensorEventToListeners(
            SensorEventBuilder.newBuilder().setSensor(gravity).setValues(floatArrayOf(x, y, z)).build(),
        )
        ui.waitForIdle()
    }

    /** Colour near the left edge, halfway down: the screen's background. */
    protected fun backgroundColor(): Int {
        var color = 0
        scenario.onActivity {
            val v = it.window.decorView
            val bitmap = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(bitmap))
            color = bitmap.getPixel(4, v.height / 2)
        }
        return color
    }

    protected fun shot(name: String) = scenario.onActivity {
        val v = it.window.decorView
        val bitmap = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bitmap))
        val dir = File("build/screens").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
    }

    protected fun openDeck(name: String) {
        ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(name))
        ui.onNodeWithText(name).performClick()
        ui.waitForIdle()
    }

    protected fun startMatch() {
        openDeck("Animale")
        ui.onNodeWithText("Începe jocul").performClick()
        ui.waitForIdle()
        assertEquals(Screen.READY, vm.screen)
    }

}
