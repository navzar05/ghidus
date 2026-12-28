package ro.ghidus.joc.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class Difficulty { EASY, HARD, ALL }

data class Deck(val id: String, val name: String, val easy: List<String>, val hard: List<String>, val adult: Boolean = false,
    /** Written by the players, so it has no difficulty levels. */
    val custom: Boolean = false,
) {
    fun words(difficulty: Difficulty) = when {
        custom || difficulty == Difficulty.EASY -> easy
        difficulty == Difficulty.HARD -> hard
        else -> easy + hard
    }
}

/** Splits typed text into words: one per line or separated by commas. */
fun parseTyped(text: String): List<String> = text.split('\n', ',', ';')
    .map { it.trim().replace(Regex("\\s+"), " ").take(40).trim() }
    .filter { it.isNotEmpty() }

/** Drops words that differ only in capital letters, keeping the first. */
fun List<String>.withoutRepeats() = distinctBy { it.lowercase() }

object DeckRepository {
    fun load(context: Context): List<Deck> =
        parse(context.assets.open("decks.json").bufferedReader().use { it.readText() })

    private fun JSONObject.strings(key: String) = getJSONArray(key).let { a -> List(a.length()) { a.getString(it) } }

    fun parse(json: String): List<Deck> {
        val decks = JSONArray(json)
        return List(decks.length()) { i ->
            val deck = decks.getJSONObject(i)
            Deck(deck.getString("id"), deck.getString("name"), deck.strings("words"), deck.strings("hard"), deck.optBoolean("adult"))
        }
    }
}
