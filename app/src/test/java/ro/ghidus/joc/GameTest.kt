package ro.ghidus.joc

import org.junit.Assert.*
import org.junit.Test
import ro.ghidus.joc.data.DeckRepository
import ro.ghidus.joc.data.Difficulty
import ro.ghidus.joc.data.parseTyped
import ro.ghidus.joc.data.withoutRepeats
import ro.ghidus.joc.game.*
import java.io.File
import kotlin.random.Random

class GameTest {
    private fun engine(teams: Int = 2, rounds: Int = 1, words: Int = 50) = GameEngine(
        List(words) { "w$it" }, MatchConfig(List(teams) { "T$it" }, rounds, 60), Random(1),
    )
    private fun GameEngine.play(correct: Int, passed: Int = 0) {
        repeat(correct) { answer(true); nextWord() }
        repeat(passed) { answer(false); nextWord() }
        finishTurn()
    }
    private fun TiltDetector.feed(vararg z: Float) = z.toList().mapNotNull { onGravity(it) }

    @Test fun oneAnswerPerTilt() =
        assertEquals(listOf(Tilt.CORRECT), TiltDetector().feed(0f, -4f, -7f, -9f, -7f, -5f, -8f))

    @Test fun rearmsWhenUprightInBothDirections() =
        assertEquals(listOf(Tilt.CORRECT, Tilt.PASS), TiltDetector().feed(0f, -8f, -1f, 8f, 9f))

    @Test fun ignoresTiltUntilFirstUpright() = assertTrue(TiltDetector().feed(9f, 8f, -8f).isEmpty())

    @Test fun smallWobbleDoesNothing() = assertTrue(TiltDetector().feed(0f, 4f, -5f, 5.9f, -5.9f).isEmpty())

    @Test fun sensitivityChangesHowFarToLean() {
        fun answers(s: Sensitivity, z: Float) = TiltDetector(s).feed(0f, z).size
        assertEquals(listOf(0, 0, 1), Sensitivity.entries.map { answers(it, -5f) })
        assertEquals(listOf(0, 1, 1), Sensitivity.entries.map { answers(it, 7f) })
        assertEquals(listOf(1, 1, 1), Sensitivity.entries.map { answers(it, -8f) })
    }

    @Test fun typedWordsAreCleaned() {
        assertEquals(listOf("Ana", "Nea Ion", "ana"), parseTyped(" Ana ,, Nea   Ion\n\nana;"))
        assertEquals(listOf("Ana", "Nea Ion"), parseTyped("Ana,Nea Ion,ANA").withoutRepeats())
        assertEquals(40, parseTyped("x".repeat(90)).single().length)
    }

    @Test fun foreheadPose() {
        assertTrue(TiltDetector.isOnForehead(9.6f, 1f))
        assertTrue(TiltDetector.isOnForehead(-9.6f, -1f))
        assertFalse(TiltDetector.isOnForehead(0.2f, 9.7f))
        assertFalse(TiltDetector.isOnForehead(0f, 0f))
    }

    @Test fun turnsAlternateAndMatchEnds() {
        val e = engine(teams = 2, rounds = 2)
        val order = mutableListOf<String>()
        while (!e.isOver) { order += "${e.teamName}/${e.round}"; e.play(1) }
        assertEquals(listOf("T0/1", "T1/1", "T0/2", "T1/2"), order)
    }

    @Test fun onlyGuessedWordsScoreAndCorrectionsCount() {
        val e = engine()
        e.answer(true); e.nextWord(); e.answer(false)
        assertEquals(1, e.turnScore)
        e.toggle(1)
        assertEquals(2, e.turnScore)
        e.toggle(0); e.finishTurn()
        assertEquals(1, e.standings().first().score)
    }

    @Test fun tiesSharePlace() {
        val e = engine(teams = 3)
        e.play(2); e.play(3, passed = 2); e.play(3)
        assertEquals(listOf(1, 1, 3), e.standings().map { it.place })
        assertEquals(listOf("T1", "T2", "T0"), e.standings().map { it.team })
    }

    @Test fun wordsDoNotRepeatUntilDeckRunsOut() {
        val bag = WordBag(List(20) { "w$it" }, Random(3))
        val dealt = List(200) { bag.next() }
        dealt.chunked(20).forEach { assertEquals(20, it.toSet().size) }
        dealt.zipWithNext().forEach { (a, b) -> assertNotEquals(a, b) }
    }

    @Test fun recentWordsComeLastOldestFirst() {
        val words = List(50) { "w$it" }
        val recent = List(30) { "w$it" }
        val bag = WordBag(words, Random(5), recent + "from another deck")
        val dealt = List(50) { bag.next() }
        assertEquals(words.drop(30).toSet(), dealt.take(20).toSet())
        assertEquals(recent.take(10).toSet(), dealt.subList(20, 30).toSet())
        assertEquals(recent.takeLast(10).toSet(), dealt.takeLast(10).toSet())
    }

    @Test fun seeingAWordAgainMakesItRecent() {
        val history = WordHistory(listOf("a", "b", "c"))
        history.record("a")
        assertEquals(listOf("b", "c", "a"), history.words)
    }

    @Test fun romanianPlurals() {
        assertEquals(Plural.ONE, pluralOf(1))
        listOf(0, 2, 19, 101, 119).forEach { assertEquals("$it", Plural.FEW, pluralOf(it)) }
        listOf(20, 21, 100, 120).forEach { assertEquals("$it", Plural.MANY, pluralOf(it)) }
    }

    @Test fun decksAreClean() {
        val decks = DeckRepository.parse(File("src/main/assets/decks.json").readText())
        assertEquals(20, decks.size)
        assertEquals(listOf("adulti"), decks.filter { it.adult }.map { it.id })
        decks.forEach {
            assertTrue(it.id, it.easy.size >= 100 && it.hard.size >= 100)
            assertTrue(it.id, it.words(Difficulty.ALL).size >= 300)
            assertEquals(it.id, it.easy.size + it.hard.size, it.words(Difficulty.ALL).size)
        }
        val words = decks.flatMap { it.words(Difficulty.ALL) }
        assertTrue(words.all { it.isNotBlank() && it == it.trim() })
        assertEquals(words.size, words.map { it.lowercase() }.toSet().size)
        assertTrue("cedilla instead of comma-below", words.none { w -> w.any { it in "şţŞŢ" } })
    }
}
