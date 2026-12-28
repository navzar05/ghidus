package ro.ghidus.joc.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class Difficulty { EASY, HARD, ALL }

data class Deck(val id: String, val name: String, val easy: List<String>, val hard: List<String>, val adult: Boolean = false) {
    fun words(difficulty: Difficulty) = when (difficulty) {
        Difficulty.EASY -> easy
        Difficulty.HARD -> hard
        Difficulty.ALL -> easy + hard
    }
}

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
