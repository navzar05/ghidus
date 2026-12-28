package ro.ghidus.joc.data

import android.content.Context
import org.json.JSONArray

data class Deck(val id: String, val name: String, val words: List<String>)

object DeckRepository {
    fun load(context: Context): List<Deck> =
        parse(context.assets.open("decks.json").bufferedReader().use { it.readText() })

    fun parse(json: String): List<Deck> {
        val decks = JSONArray(json)
        return List(decks.length()) { i ->
            val deck = decks.getJSONObject(i)
            val words = deck.getJSONArray("words")
            Deck(deck.getString("id"), deck.getString("name"), List(words.length()) { words.getString(it) })
        }
    }
}
