package ro.ghidus.joc.game

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ro.ghidus.joc.R
import ro.ghidus.joc.audio.Sounds
import ro.ghidus.joc.data.Deck
import ro.ghidus.joc.data.DeckRepository
import ro.ghidus.joc.data.Difficulty
import ro.ghidus.joc.data.parseTyped
import ro.ghidus.joc.data.withoutRepeats

enum class Screen { HOME, HELP, SETTINGS, CUSTOM, SETUP, READY, ROUND, RESULT, FINAL }

class GameViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("ghidus", Context.MODE_PRIVATE)
    private val sounds = Sounds(app)
    private val tilt = TiltDetector()

    private val allDecks = DeckRepository.load(app)

    /** The players' own words, kept only on this phone. */
    var customWords by mutableStateOf(savedList("custom"))
        private set
    val customDeck get() = Deck(CUSTOM_ID, getApplication<Application>().getString(R.string.custom), customWords, emptyList(), custom = true)

    /** Words the players never want to see again. */
    var hiddenWords by mutableStateOf(savedList("hidden").toSet())
        private set

    /** Adult words stay hidden until someone confirms their age in the settings. */
    var adultOn by mutableStateOf(prefs.getBoolean("adult", false))
        private set
    private val adultWords = allDecks.filter { it.adult }.flatMap { it.easy + it.hard }.toSet()
    val isAdultWord get() = word in adultWords
    /** Everything that can go in a mix. */
    val mixDecks get() = if (customWords.isEmpty()) decks else decks + customDeck
    val decks get() = allDecks.filter { adultOn || !it.adult }
    var screen by mutableStateOf(Screen.HOME)
        private set
    /** The chosen category, or null for a mix of the categories in [mixIds]. */
    var deck by mutableStateOf<Deck?>(null)
        private set
    var mixIds by mutableStateOf(savedMix())
        private set
    var difficulty by mutableStateOf(
        Difficulty.entries.firstOrNull { it.name == prefs.getString("difficulty", null) } ?: Difficulty.ALL,
    )
        private set
    private var matchWords = emptyList<String>()
    private val history = WordHistory(prefs.getString("history", null).orEmpty().split('\n').filter { it.isNotEmpty() })

    // Settings, remembered between launches.
    var soundOn by mutableStateOf(prefs.getBoolean("sound", true))
        private set
    var vibrationOn by mutableStateOf(prefs.getBoolean("vibration", true))
        private set
    var buttonsOn by mutableStateOf(prefs.getBoolean("buttons", false))
        private set
    var sensitivity by mutableStateOf(
        Sensitivity.entries.firstOrNull { it.name == prefs.getString("sensitivity", null) } ?: Sensitivity.MEDIUM,
    )
        private set
    var hasSensor by mutableStateOf(true)
    val showButtons get() = buttonsOn || !hasSensor

    // Match setup. Names stay blank until edited, so the default can be localised.
    var teamNames by mutableStateOf(List(MAX_TEAMS) { prefs.getString("team$it", "").orEmpty() })
        private set
    /** Off means single rounds with no teams, turns or ranking. */
    var teamsOn by mutableStateOf(prefs.getBoolean("teamsOn", true))
        private set
    var teamCount by mutableIntStateOf(prefs.getInt("teams", 2).coerceIn(2, MAX_TEAMS))
        private set
    var rounds by mutableIntStateOf(prefs.getInt("rounds", 2).coerceIn(1, 5))
        private set
    var seconds by mutableIntStateOf(prefs.getInt("seconds", 60))
        private set

    // Current match, mirrored from the engine so the UI can observe it.
    var engine by mutableStateOf<GameEngine?>(null)
        private set
    var word by mutableStateOf("")
        private set
    var answers by mutableStateOf(emptyList<Answer>())
        private set
    var feedback by mutableStateOf<Tilt?>(null)
        private set
    var secondsLeft by mutableIntStateOf(0)
        private set
    /** Seconds left before the round starts, or null while waiting for the phone to be in place. */
    var countdown by mutableStateOf<Int?>(null)
        private set
    var confirmQuit by mutableStateOf(false)
        private set

    private var millisLeft = 0L
    private var countdownJob: Job? = null
    private var timerJob: Job? = null
    private var feedbackJob: Job? = null
    private var feedbackUntil = 0L

    init {
        applySoundSettings()
        tilt.sensitivity = sensitivity
    }

    fun updateSound(on: Boolean) { soundOn = on; saveSettings() }
    fun updateVibration(on: Boolean) { vibrationOn = on; saveSettings() }
    fun updateSensitivity(s: Sensitivity) {
        sensitivity = s
        tilt.sensitivity = s
        prefs.edit { putString("sensitivity", s.name) }
    }

    /** Adds every typed word that is not there yet and returns how many were new. */
    fun addCustomWords(text: String): Int {
        val before = customWords.size
        customWords = (customWords + parseTyped(text)).withoutRepeats().take(MAX_CUSTOM)
        saveList("custom", customWords)
        if (before == 0 && customWords.isNotEmpty()) mixIds = mixIds + CUSTOM_ID
        return customWords.size - before
    }
    fun removeCustomWord(word: String) {
        customWords = customWords - word
        saveList("custom", customWords)
        if (customWords.isEmpty()) mixIds = (mixIds - CUSTOM_ID).ifEmpty { savedMix() }
    }

    fun toggleHidden(word: String) {
        hiddenWords = if (word in hiddenWords) hiddenWords - word else hiddenWords + word
        saveList("hidden", hiddenWords)
    }
    fun showAllHidden() {
        hiddenWords = emptySet()
        saveList("hidden", hiddenWords)
    }

    private fun savedList(key: String) = prefs.getString(key, null).orEmpty().split('\n').filter { it.isNotEmpty() }
    private fun saveList(key: String, words: Collection<String>) = prefs.edit { putString(key, words.joinToString("\n")) }

    fun updateAdult(on: Boolean) {
        adultOn = on
        prefs.edit { putBoolean("adult", on); if (!on) putBoolean("mixAdult", false) }
        mixIds = savedMix()
    }
    fun updateButtons(on: Boolean) { buttonsOn = on; saveSettings() }
    fun updateTeamName(i: Int, name: String) {
        teamNames = teamNames.toMutableList().also { it[i] = name.take(18) }
    }
    fun updateTeamsOn(on: Boolean) { teamsOn = on }
    fun updateTeamCount(n: Int) { teamCount = n.coerceIn(2, MAX_TEAMS) }
    fun updateRounds(n: Int) { rounds = n.coerceIn(1, 5) }
    fun updateSeconds(n: Int) { seconds = n }

    fun open(target: Screen) { screen = target }
    fun updateDifficulty(d: Difficulty) { difficulty = d }

    /** Adds or removes a category from the mix; the last one always stays. */
    fun toggleMix(id: String) {
        val next = if (id in mixIds) mixIds - id else mixIds + id
        if (next.isNotEmpty()) mixIds = next
    }

    /** Remembers what was switched off, so categories added by an update start switched on. */
    private fun savedMix(): Set<String> {
        val all = mixDecks.filter { !it.adult }.map { it.id }.toSet()
        // Adult words join the mix only when picked by hand.
        val adult = if (adultOn && prefs.getBoolean("mixAdult", false)) allDecks.filter { it.adult }.map { it.id } else emptyList()
        return (all - prefs.getStringSet("mixOff", null).orEmpty() + adult).ifEmpty { all }
    }

    fun chooseDeck(d: Deck?) { deck = d; screen = Screen.SETUP }

    fun startMatch(defaultName: (Int) -> String) {
        prefs.edit {
            putBoolean("teamsOn", teamsOn)
            putInt("teams", teamCount); putInt("rounds", rounds); putInt("seconds", seconds)
            putString("difficulty", difficulty.name); putStringSet("mixOff", mixDecks.filter { !it.adult }.map { it.id }.toSet() - mixIds)
            putBoolean("mixAdult", allDecks.any { it.adult && it.id in mixIds })
            teamNames.forEachIndexed { i, n -> putString("team$i", n) }
        }
        val names = if (teamsOn) List(teamCount) { teamNames[it].trim().ifEmpty { defaultName(it + 1) } } else listOf("")
        val turns = if (teamsOn) rounds else 1
        val chosen = deck?.let(::listOf) ?: mixDecks.filter { it.id in mixIds }
        matchWords = chosen.flatMap { it.words(difficulty) }
        engine = GameEngine(playable(), MatchConfig(names, turns, seconds), recent = history.words)
        prepareTurn()
    }

    /** Leaves out hidden words, unless that would leave nothing to play with. */
    private fun playable() = matchWords.filter { it !in hiddenWords }.ifEmpty { matchWords }

    fun playAgain() {
        val old = engine ?: return
        engine = GameEngine(playable(), old.config, recent = history.words)
        prepareTurn()
    }

    private fun prepareTurn() {
        millisLeft = engine!!.config.seconds * 1000L
        sync()
        waitForForehead()
    }

    private fun waitForForehead() {
        cancelJobs()
        feedback = null
        secondsLeft = ((millisLeft + 999) / 1000).toInt()
        screen = Screen.READY
    }

    /** Called for every sensor reading. [longSide] and [z] are gravity in m/s². */
    fun onGravity(longSide: Float, z: Float) {
        if (confirmQuit) return
        when (screen) {
            Screen.READY -> if (!showButtons) {
                if (!TiltDetector.isOnForehead(longSide, z)) {
                    countdownJob?.cancel()
                    countdownJob = null
                    countdown = null
                } else if (countdownJob == null) {
                    startCountdown()
                }
            }
            Screen.ROUND -> if (!showButtons) {
                tilt.onGravity(z)?.let(::answer)
                if (feedback != null && tilt.isArmed && now() >= feedbackUntil) showNextWord()
            }
            else -> Unit
        }
    }

    fun startCountdown() {
        if (countdownJob != null) return
        countdownJob = viewModelScope.launch {
            for (n in 3 downTo 1) {
                countdown = n
                sounds.play(Sounds.Cue.COUNT)
                delay(1000)
            }
            countdown = null
            sounds.play(Sounds.Cue.START)
            startRound()
        }
    }

    private fun startRound() {
        tilt.reset()
        screen = Screen.ROUND
        rememberWord()
        val deadline = now() + millisLeft
        timerJob = viewModelScope.launch {
            while (true) {
                millisLeft = (deadline - now()).coerceAtLeast(0)
                val shown = ((millisLeft + 999) / 1000).toInt()
                if (shown != secondsLeft && shown in 1..5) sounds.play(Sounds.Cue.TICK)
                secondsLeft = shown
                if (millisLeft == 0L) break
                delay(50)
            }
            sounds.play(Sounds.Cue.END)
            feedbackJob?.cancel()
            feedback = null
            screen = Screen.RESULT
        }
    }

    fun answer(result: Tilt) {
        if (screen != Screen.ROUND || feedback != null) return
        engine!!.answer(result == Tilt.CORRECT)
        sounds.play(Sounds.Cue.forAnswer(result == Tilt.CORRECT, isAdultWord))
        feedback = result
        feedbackUntil = now() + FEEDBACK_MS
        sync()
        if (showButtons) feedbackJob = viewModelScope.launch {
            delay(FEEDBACK_MS)
            showNextWord()
        }
    }

    private fun showNextWord() {
        engine!!.nextWord()
        feedback = null
        sync()
        rememberWord()
    }

    private fun rememberWord() {
        history.record(word)
        prefs.edit { putString("history", history.words.joinToString("\n")) }
    }

    fun toggleAnswer(index: Int) { engine!!.toggle(index); sync() }

    fun finishTurn() {
        val e = engine!!
        e.finishTurn()
        if (e.isOver) screen = Screen.FINAL else prepareTurn()
    }

    /** Leaving the app stops the clock; the round continues from the forehead prompt. */
    fun pause() {
        if (screen == Screen.ROUND) {
            if (feedback != null) showNextWord()
            waitForForehead()
        } else if (screen == Screen.READY) {
            cancelJobs()
        }
    }

    fun back() {
        when (screen) {
            Screen.HOME -> Unit
            Screen.RESULT -> if (teamsOn) confirmQuit = true else goHome()
            Screen.READY, Screen.ROUND -> { pause(); confirmQuit = true }
            else -> goHome()
        }
    }
    fun dismissQuit() { confirmQuit = false }
    fun goHome() {
        cancelJobs()
        confirmQuit = false
        engine = null
        screen = Screen.HOME
    }

    private fun sync() {
        engine?.let { word = it.currentWord; answers = it.answers }
    }
    private fun cancelJobs() {
        countdownJob?.cancel(); countdownJob = null; countdown = null
        timerJob?.cancel(); feedbackJob?.cancel()
    }
    private fun saveSettings() {
        prefs.edit {
            putBoolean("sound", soundOn); putBoolean("vibration", vibrationOn); putBoolean("buttons", buttonsOn)
        }
        applySoundSettings()
    }
    private fun applySoundSettings() { sounds.soundOn = soundOn; sounds.vibrationOn = vibrationOn }
    private fun now() = SystemClock.elapsedRealtime()
    override fun onCleared() = sounds.release()

    companion object {
        const val MAX_TEAMS = 6
        const val MIN_CUSTOM = 5
        const val MAX_CUSTOM = 300
        private const val CUSTOM_ID = "proprii"
        private const val FEEDBACK_MS = 600L
    }
}
