package ro.ghidus.joc

import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.semantics.SemanticsActions
import android.os.Vibrator
import android.content.Context
import android.content.pm.ActivityInfo
import android.view.Surface
import androidx.compose.ui.test.*
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDisplay
import ro.ghidus.joc.game.GameViewModel
import ro.ghidus.joc.game.Screen
import ro.ghidus.joc.game.Sensitivity

/** Plays whole rounds by tilting, and checks rotation, pausing and leaving. */
@RunWith(RobolectricTestRunner::class)
class AppTest : AppTestBase() {
    @Test fun fullMatchByTilting() {
        launch()
        shot("1-home")
        ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Oameni celebri"))
        advance(300); shot("1-home-end")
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
        ui.onNodeWithText("0 puncte").assertExists()
        advance(300); shot("14-round-$rotation")
    }

    @Test fun startsInLandscape() = checkStartsOnlyInLandscape(Surface.ROTATION_90, 9.6f)

    @Test fun startsInReverseLandscape() = checkStartsOnlyInLandscape(Surface.ROTATION_270, -9.6f)

    @Test fun playsWithoutTeams() {
        launch()
        openDeck("Animale")
        ui.onNodeWithText("Fără echipe").performScrollTo().performClick()
        ui.onNodeWithText("Echipe").assertDoesNotExist()
        advance(300); shot("15-no-teams-setup")
        ui.onNodeWithText("Începe jocul").performClick()
        repeat(2) {
            ui.onNodeWithText("Animale").assertExists()
            ui.onNodeWithText("Echipa", substring = true).assertDoesNotExist()
            hold(0f); advance(3500); hold(0f)
            assertEquals(Screen.ROUND, vm.screen)
            hold(-8f); advance(700); hold(0f); hold(0f)
            advance(61_000)
            assertEquals(Screen.RESULT, vm.screen)
            assertEquals("each round starts from zero", 1, vm.answers.size)
            ui.onNodeWithText("1 punct").assertExists()
            advance(300); shot("16-no-teams-result")
            if (it == 0) ui.onNodeWithText("Încă o rundă").performClick()
            ui.waitForIdle()
        }
        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        ui.waitForIdle()
        assertEquals(Screen.HOME, vm.screen)
    }

    @Test fun countdownVibratesShortThenLong() {
        val vibrator = shadowOf(
            ApplicationProvider.getApplicationContext<Context>().getSystemService(Context.VIBRATOR_SERVICE) as Vibrator,
        )
        launch(); startMatch()
        val lengths = mutableListOf<Long>()
        hold(0f)
        repeat(4) {
            advance(10)
            lengths += vibrator.milliseconds
            advance(990)
        }
        assertEquals(Screen.ROUND, vm.screen)
        assertEquals("3, 2, 1, start", listOf(70L, 70L, 70L, 400L), lengths)
    }

    @Test fun chosenSensitivityIsUsedAndRemembered() {
        launch()
        ui.onNodeWithText("Setări").performClick()
        ui.onNodeWithText("Mare").performScrollTo().performClick()
        advance(300); shot("22-settings")
        ui.onNodeWithText("Înapoi").performClick()
        ui.waitForIdle(); startMatch()
        hold(0f); advance(3500); hold(0f); hold(-5f)
        assertEquals("a small lean is enough", 1, vm.answers.size)
        scenario.close()
        launch()
        assertEquals(Sensitivity.HIGH, vm.sensitivity)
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
        val everything = vm.decks.flatMap { it.easy + it.hard }
        listOf(
            "Cuvinte încrucișate",
            everything.maxBy { it.length },
            everything.maxBy { phrase -> phrase.split(' ').maxOf { it.length } },
        ).forEachIndexed { i, phrase ->
            setWord.invoke(vm, phrase)
            advance(100)
            ui.onNodeWithText(phrase).assertIsDisplayed()
            shot("12-long-$i")
        }
    }

    /** Every category name must be whole on its card: nothing cut off, no word split between lines. */
    private fun checkCards(name: String) {
        launch()
        vm.updateAdult(true)
        ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("18+"))
        shot("19-cards-$name-end")
        ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Obiecte din casă"))
        shot("19-cards-$name")
        vm.decks.forEach { deck ->
            ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(deck.name))
            val layouts = mutableListOf<TextLayoutResult>()
            ui.onNodeWithText(deck.name, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val layout = layouts.single()
            val room = layout.layoutInput.constraints
            val widest = (0 until layout.lineCount).maxOf { layout.getLineRight(it) - layout.getLineLeft(it) }
            val text = "${deck.name}: $widest x ${layout.multiParagraph.height} in ${room.maxWidth} x ${room.maxHeight}"
            assertTrue(text, widest <= room.maxWidth && layout.multiParagraph.height <= room.maxHeight)
            for (line in 0 until layout.lineCount - 1) {
                val end = layout.getLineEnd(line)
                assertTrue("${deck.name} splits a word", deck.name[end - 1] in " -")
            }
        }
    }

    @Test fun cardsFitOnANormalPhone() = checkCards("normal")

    @Test @Config(qualifiers = "ro-w320dp-h640dp-port-xhdpi") fun cardsFitOnASmallPhone() = checkCards("small")

    @Test @Config(qualifiers = "ro-w360dp-h740dp-port-xhdpi", fontScale = 1.5f)
    fun cardsFitWithLargeText() = checkCards("large-text")
}
