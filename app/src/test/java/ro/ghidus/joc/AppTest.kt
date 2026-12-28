package ro.ghidus.joc

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.hardware.Sensor
import android.hardware.SensorManager
import android.view.Surface
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.SensorEventBuilder
import org.robolectric.shadows.ShadowDisplay
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSensor
import ro.ghidus.joc.game.GameViewModel
import ro.ghidus.joc.game.Screen
import java.io.File

/** Plays the real activity from start to finish, feeding it sensor events. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "en-w411dp-h891dp-port-xhdpi")
class AppTest {
    @get:Rule val ui = createEmptyComposeRule()

    private val sensors = ApplicationProvider.getApplicationContext<Context>()
        .getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private lateinit var gravity: Sensor
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var vm: GameViewModel

    private fun launch(withSensor: Boolean = true) {
        gravity = ShadowSensor.newInstance(Sensor.TYPE_GRAVITY)
        if (withSensor) shadowOf(sensors).addSensor(gravity)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        scenario.onActivity { vm = ViewModelProvider(it)[GameViewModel::class.java] }
        ui.waitForIdle()
    }

    private fun advance(ms: Long) {
        ShadowLooper.idleMainLooper(ms, java.util.concurrent.TimeUnit.MILLISECONDS)
        ui.waitForIdle()
    }

    private fun hold(z: Float, x: Float = 9.6f, y: Float = 0f) {
        shadowOf(sensors).sendSensorEventToListeners(
            SensorEventBuilder.newBuilder().setSensor(gravity).setValues(floatArrayOf(x, y, z)).build(),
        )
        ui.waitForIdle()
    }

    private fun shot(name: String) = scenario.onActivity {
        val v = it.window.decorView
        val bitmap = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bitmap))
        val dir = File("build/screens").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
    }

    private fun openDeck(name: String) {
        ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(name))
        ui.onNodeWithText(name).performClick()
        ui.waitForIdle()
    }

    private fun startMatch() {
        openDeck("Animale")
        ui.onNodeWithText("Începe jocul").performClick()
        ui.waitForIdle()
        assertEquals(Screen.READY, vm.screen)
    }

    @Test fun fullMatchByTilting() {
        launch()
        shot("1-home")
        openDeck("Animale")
        advance(300); shot("2-setup")
        ui.onNodeWithText("Începe jocul").performClick()
        ui.waitForIdle(); advance(300)
        shot("3-ready")

        repeat(4) { turn ->
            // Looking at the screen must not start the round; lifting it to the forehead does.
            hold(z = 9f, x = 2f); advance(4000)
            assertEquals(Screen.READY, vm.screen)
            hold(z = 0f); advance(1000)
            assertNotNull(vm.countdown)
            advance(2500)
            assertEquals(Screen.ROUND, vm.screen)

            hold(0f)
            if (turn == 0) shot("4-word")
            val first = vm.word
            hold(-8f)
            ui.onNodeWithText("Corect!").assertExists()
            if (turn == 0) shot("5-correct")
            advance(700); hold(-8f)
            assertEquals("held tilt counts once", 1, vm.answers.size)
            hold(0f); hold(0f)
            assertNotEquals(first, vm.word)
            hold(8f)
            if (turn == 0) shot("6-pass")
            assertEquals(listOf(true, false), vm.answers.map { it.guessed })
            advance(700); hold(0f); hold(0f)
            if (turn % 2 == 0) { hold(-8f); advance(700); hold(0f); hold(0f) }

            advance(61_000)
            assertEquals(Screen.RESULT, vm.screen)
            if (turn == 0) { advance(300); shot("7-result") }
            ui.onNodeWithText(if (turn == 3) "Vezi clasamentul" else "Urmează", substring = true).performClick()
            ui.waitForIdle()
        }
        assertEquals(Screen.FINAL, vm.screen)
        ui.onNodeWithText("Câștigă Echipa 1!").assertExists()
        // Romanian plural rules, although this test phone is set to English.
        ui.onNodeWithText("4 puncte").assertExists()
        advance(300); shot("8-final")
    }

    @Test fun foreheadScreensAreLandscape() {
        fun orientation(): Int {
            var value = 0
            scenario.onActivity { value = it.requestedOrientation }
            return value
        }
        launch()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, orientation())
        startMatch()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, orientation())
        hold(0f); advance(3500)
        assertEquals(Screen.ROUND, vm.screen)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_LOCKED, orientation())
        advance(61_000)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, orientation())
    }

    @Test fun mixUsesOnlyChosenCategoriesAndLevel() {
        launch(withSensor = false)
        openDeck("Mix de categorii")
        vm.decks.filter { it.id !in setOf("natura", "locuri") }.forEach {
            ui.onNodeWithText(it.name).performScrollTo().performClick()
        }
        ui.onNodeWithText("Greu").performScrollTo().performClick()
        advance(300); shot("13-mix")
        ui.onNodeWithText("Începe jocul").performClick()
        ui.onNodeWithText("Începe runda").performClick()
        advance(3500)
        val seen = mutableSetOf<String>()
        while (seen.size < 60 && vm.screen == Screen.ROUND) {
            seen += vm.word
            ui.onNodeWithText("Corect").performClick()
            advance(650)
        }
        assertEquals(60, seen.size)
        val hard = vm.decks.associate { it.id to it.hard }
        assertTrue(seen.all { it in hard.getValue("natura") + hard.getValue("locuri") })
        assertTrue(seen.any { it in hard.getValue("natura") } && seen.any { it in hard.getValue("locuri") })
    }

    /** Turns the simulated phone the way Android does when a screen asks for landscape. */
    private fun rotateToLandscape(rotation: Int) {
        shadowOf(ShadowDisplay.getDefaultDisplay()).setRotation(rotation)
        RuntimeEnvironment.setQualifiers("+w891dp-h411dp-land")
        scenario.onActivity { it.onConfigurationChanged(RuntimeEnvironment.getApplication().resources.configuration) }
        ui.waitForIdle()
    }

    private fun checkStartsOnlyInLandscape(rotation: Int, x: Float) {
        launch(); startMatch(); rotateToLandscape(rotation)
        hold(z = 0f, x = 0f, y = 9.6f); advance(1000)
        assertNull("portrait must not start the countdown", vm.countdown)
        hold(z = 0f, x = x); advance(1000)
        assertNotNull("landscape must start the countdown", vm.countdown)
        advance(2500)
        assertEquals(Screen.ROUND, vm.screen)
    }

    @Test fun romanianContextStillFollowsRotation() {
        val context = MainActivity.inRomanian(ApplicationProvider.getApplicationContext())
        assertEquals("ro", context.resources.configuration.locales[0].language)
        assertEquals(Configuration.ORIENTATION_PORTRAIT, context.resources.configuration.orientation)
        RuntimeEnvironment.setQualifiers("+w891dp-h411dp-land")
        assertEquals(Configuration.ORIENTATION_LANDSCAPE, context.resources.configuration.orientation)
    }

    @Test fun startsInLandscape() = checkStartsOnlyInLandscape(Surface.ROTATION_90, 9.6f)

    @Test fun startsInReverseLandscape() = checkStartsOnlyInLandscape(Surface.ROTATION_270, -9.6f)

    @Test fun wordsAreRememberedAfterClosingTheApp() {
        // Plays part of a round with buttons, then closes the app for good.
        fun playSome(count: Int): List<String> {
            launch(withSensor = false)
            openDeck("Animale")
            ui.onNodeWithText("Amestecat").performScrollTo().performClick()
            ui.onNodeWithText("Începe jocul").performClick()
            ui.onNodeWithText("Începe runda").performClick()
            advance(3500)
            val seen = List(count) {
                vm.word.also { ui.onNodeWithText("Corect").performClick(); advance(650) }
            } + vm.word
            scenario.close()
            return seen
        }
        val first = playSome(39)
        val second = playSome(39)
        assertEquals("no word returns while new ones are left", 80, (first + second).toSet().size)
        // 100 words in the category: 20 new ones remain, then the oldest return.
        val third = playSome(29)
        assertTrue(third.take(20).none { it in first || it in second })
        assertEquals(first.take(10).toSet(), third.drop(20).toSet())
    }

    @Test fun leavingTheAppStopsTheClock() {
        launch(); startMatch()
        hold(0f); advance(3500); hold(0f); advance(10_000)
        val left = vm.secondsLeft
        assertTrue(left in 45..55)
        scenario.moveToState(Lifecycle.State.STARTED)
        advance(30_000)
        scenario.moveToState(Lifecycle.State.RESUMED)
        ui.waitForIdle()
        assertEquals(Screen.READY, vm.screen)
        assertEquals(left, vm.secondsLeft)
    }

    @Test fun backAsksBeforeEndingMatch() {
        launch(); startMatch()
        hold(0f); advance(3500)
        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        ui.waitForIdle()
        ui.onNodeWithText("Închizi meciul?").assertExists()
        hold(0f); advance(5000)
        assertEquals(Screen.READY, vm.screen)
        ui.onNodeWithText("Închide meciul").performClick()
        ui.waitForIdle()
        assertEquals(Screen.HOME, vm.screen)
    }

    @Test fun phoneWithoutSensorUsesButtons() {
        launch(withSensor = false); startMatch()
        ui.onNodeWithText("Începe runda").performClick()
        advance(3500)
        ui.onNodeWithText("Corect").performClick()
        advance(800)
        ui.onNodeWithText("Pas").performClick()
        advance(800)
        assertEquals(listOf(true, false), vm.answers.map { it.guessed })
        shot("9-buttons")
    }

    @Test @Config(qualifiers = "ro-w891dp-h411dp-land-xhdpi") fun roundInLandscape() {
        launch(withSensor = false)
        ui.onNodeWithText("Setări").performClick()
        advance(300); shot("10-settings")
        ui.onNodeWithText("Înapoi").performClick()
        ui.waitForIdle(); startMatch()
        advance(300); shot("11-ready-landscape")
        ui.onNodeWithText("Începe runda").performClick()
        advance(3500)
        val setWord = GameViewModel::class.java.getDeclaredMethod("setWord", String::class.java).apply { isAccessible = true }
        listOf("A merge în vârful picioarelor", "Cuvinte încrucișate", "Floarea-soarelui").forEachIndexed { i, phrase ->
            setWord.invoke(vm, phrase)
            advance(100)
            ui.onNodeWithText(phrase).assertIsDisplayed()
            shot("12-long-$i")
        }
    }
}
