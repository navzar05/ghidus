package ro.ghidus.joc

import androidx.compose.ui.test.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ro.ghidus.joc.data.Difficulty
import ro.ghidus.joc.game.Screen

/** Checks which words reach the screen: chosen categories, level and history. */
@RunWith(RobolectricTestRunner::class)
class WordChoiceTest : AppTestBase() {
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
        // Only the switched-off ones are saved, so categories added later start switched on.
        assertEquals(vm.decks.map { it.id }.toSet() - setOf("natura", "locuri"), savedData().getStringSet("mixOff", null))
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
            val saved = savedData().getString("history", "").orEmpty().split("\n")
            assertEquals("history must match the screen", seen, saved.takeLast(seen.size))
            scenario.close()
            return seen
        }
        val first = playSome(39)
        val second = playSome(39)
        assertEquals("no word returns while new ones are left", 80, (first + second).toSet().size)
        // Pretend all but five words were already shown: those five come first, then the oldest.
        val all = vm.decks.first { it.id == "animale" }.words(Difficulty.ALL).shuffled()
        val fresh = all.take(5)
        val shown = all.drop(5)
        savedData().edit().putString("history", shown.joinToString("\n")).commit()
        val third = playSome(9)
        assertEquals(fresh.toSet(), third.take(5).toSet())
        assertTrue("$third", shown.take(10).containsAll(third.drop(5)))
    }
}
