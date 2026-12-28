package ro.ghidus.joc.game

import kotlin.random.Random

data class MatchConfig(val teams: List<String>, val roundsPerTeam: Int, val seconds: Int) {
    init {
        require(teams.isNotEmpty() && roundsPerTeam > 0 && seconds > 0)
    }
}

data class Answer(val word: String, val guessed: Boolean)

data class Standing(val place: Int, val team: String, val score: Int)

/**
 * Words shown in earlier rounds and matches, oldest first. Saved between launches so
 * that new matches start with words the players have not seen lately.
 */
class WordHistory(saved: List<String> = emptyList()) {
    private val shown = LinkedHashSet(saved)
    val words: List<String> get() = shown.toList()

    fun record(word: String) {
        shown.remove(word)
        shown.add(word)
    }
}

/**
 * Deals words in random order and repeats none until every word has been used.
 * Words in [recent] (oldest first) come after all the others, the oldest ones first.
 */
class WordBag(words: List<String>, private val random: Random = Random.Default, recent: List<String> = emptyList()) {
    private val all = words.distinct().also { require(it.isNotEmpty()) }
    private val remaining = ArrayDeque<String>()
    private var last: String? = null

    init {
        val inDeck = all.toSet()
        val seen = recent.filter { it in inDeck }
        remaining.addAll((all - seen.toSet()).shuffled(random))
        // Shuffle within small groups, so old words return first but not in the same order.
        seen.chunked(10).forEach { remaining.addAll(it.shuffled(random)) }
    }

    fun next(): String {
        if (remaining.isEmpty()) {
            remaining.addAll(all.shuffled(random))
            // Avoid showing the same word twice in a row across a reshuffle.
            if (remaining.size > 1 && remaining.first() == last) remaining.addLast(remaining.removeFirst())
        }
        return remaining.removeFirst().also { last = it }
    }
}

/** Rules and scoring for one match. Holds no Android code, so it can be unit tested. */
class GameEngine(
    words: List<String>,
    val config: MatchConfig,
    random: Random = Random.Default,
    recent: List<String> = emptyList(),
) {
    private val bag = WordBag(words, random, recent)
    private val scores = IntArray(config.teams.size)
    private var turn = 0
    private val totalTurns = config.teams.size * config.roundsPerTeam

    var currentWord: String = bag.next()
        private set
    var answers: List<Answer> = emptyList()
        private set

    val isOver get() = turn >= totalTurns
    val isLastTurn get() = turn == totalTurns - 1
    val teamIndex get() = turn % config.teams.size
    val teamName get() = config.teams[teamIndex]
    val nextTeamName get() = config.teams[(turn + 1) % config.teams.size]
    val round get() = turn / config.teams.size + 1
    val turnScore get() = answers.count { it.guessed }

    fun answer(guessed: Boolean) {
        check(!isOver)
        answers = answers + Answer(currentWord, guessed)
    }

    fun nextWord() {
        currentWord = bag.next()
    }

    /** Flips one answer on the result screen, for a tilt that registered wrongly. */
    fun toggle(index: Int) {
        answers = answers.mapIndexed { i, a -> if (i == index) a.copy(guessed = !a.guessed) else a }
    }

    fun finishTurn() {
        check(!isOver)
        scores[teamIndex] += turnScore
        answers = emptyList()
        turn++
        if (!isOver) nextWord()
    }

    /** Best first. Equal scores share a place: 1, 1, 3. */
    fun standings(): List<Standing> = config.teams.indices
        .sortedByDescending { scores[it] }
        .map { i -> Standing(1 + scores.count { it > scores[i] }, config.teams[i], scores[i]) }
}
