package ro.ghidus.joc

import androidx.compose.ui.graphics.toArgb
import ro.ghidus.joc.ui.Cream
import ro.ghidus.joc.ui.HotPink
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

    @Test fun adultWordsNeedConfirmationAndStayOutOfTheMix() {
        launch(withSensor = false)
        fun flip() = ui.onNodeWithText("Categoria 18+").performScrollTo().performClick()
        assertTrue(vm.decks.none { it.adult })
        ui.onNodeWithText("Setări").performClick()
        flip()
        assertFalse("asking is not enough", vm.adultOn)
        ui.onNodeWithText("Da, avem peste 18").performClick()
        ui.waitForIdle()
        assertTrue(vm.decks.any { it.adult })
        assertFalse("adulti" in vm.mixIds)
        ui.onNodeWithText("MagicalMysticVA", substring = true).assertExists()
        advance(300); shot("17-adult-settings")
        flip()
        ui.waitForIdle()
        assertTrue(vm.decks.none { it.adult })
    }

    @Test fun adultWordsChangeTheBackgroundInAMix() {
        launch(withSensor = false)
        vm.updateAdult(true)
        vm.decks.filter { it.id !in setOf("animale", "adulti") }.forEach { vm.toggleMix(it.id) }
        vm.toggleMix("adulti")
        assertEquals(setOf("animale", "adulti"), vm.mixIds)
        openDeck("Mix de categorii")
        ui.onNodeWithText("Începe jocul").performClick()
        ui.onNodeWithText("Începe runda").performClick()
        advance(3500)
        val adult = vm.decks.first { it.adult }.words(Difficulty.ALL).toSet()
        val colors = mutableMapOf<Boolean, MutableSet<Int>>()
        repeat(40) {
            val hot = vm.word in adult
            if (hot !in colors) shot("18-background-$hot")
            colors.getOrPut(hot) { mutableSetOf() } += backgroundColor()
            ui.onNodeWithText("Corect").performClick()
            advance(650)
        }
        assertEquals(mapOf(true to setOf(HotPink.toArgb()), false to setOf(Cream.toArgb())), colors.toMap())
    }

    @Test fun playersCanWriteAndPlayTheirOwnWords() {
        launch(withSensor = false)
        ui.onNodeWithText("Cuvintele noastre").performClick()
        ui.onNodeWithText("Adaugă cel puțin 5 cuvinte").assertIsNotEnabled()
        ui.onNode(hasSetTextAction()).performTextInput("Ana, Bogdan\nCabana de la munte, ana, Dan, Elena, Greșit")
        ui.onNodeWithText("Adaugă").performClick()
        ui.onNodeWithContentDescription("Șterge: Greșit").performScrollTo().performClick()
        val ours = setOf("Ana", "Bogdan", "Cabana de la munte", "Dan", "Elena")
        assertEquals(ours, vm.customWords.toSet())
        advance(300); shot("20-own-words")
        ui.onNodeWithText("Joacă cu ele").performClick()
        ui.onNodeWithText("Dificultate").assertDoesNotExist()
        ui.onNodeWithText("Începe jocul").performClick()
        ui.onNodeWithText("Începe runda").performClick()
        advance(3500)
        val seen = List(5) { vm.word.also { ui.onNodeWithText("Corect").performClick(); advance(650) } }
        assertEquals(ours, seen.toSet())
        scenario.close()
        launch(withSensor = false)
        assertEquals("kept after closing", ours, vm.customWords.toSet())
        assertTrue(vm.mixDecks.last().custom && vm.mixDecks.last().id in vm.mixIds)
    }

    @Test fun hiddenWordsNeverComeBackUntilReset() {
        launch(withSensor = false)
        vm.addCustomWords("Unu,Doi,Trei,Patru,Cinci")
        vm.updateTeamsOn(false)
        vm.chooseDeck(vm.customDeck)
        ui.waitForIdle()
        fun round(): List<String> {
            ui.onNodeWithText("Începe runda").performClick()
            advance(3500)
            val seen = List(12) { vm.word.also { ui.onNodeWithText("Corect").performClick(); advance(650) } }
            advance(60_000)
            assertEquals(Screen.RESULT, vm.screen)
            return seen
        }
        ui.onNodeWithText("Începe jocul").performClick()
        val bad = round().first()
        ui.onAllNodesWithText(bad)[0].performTouchInput { longClick() }
        ui.waitForIdle()
        assertEquals(setOf(bad), vm.hiddenWords)
        assertTrue("holding must not change the answer", vm.answers.first().guessed)
        advance(300); shot("21-hidden")
        ui.onNodeWithText("Încă o rundă").performClick()
        val seen = round()
        assertFalse(bad in seen)
        assertEquals(4, seen.toSet().size)
        vm.goHome()
        ui.waitForIdle()
        ui.onNodeWithText("Setări").performClick()
        ui.onNodeWithText("Arată-le din nou").performScrollTo().performClick()
        assertTrue(vm.hiddenWords.isEmpty())
    }
}
