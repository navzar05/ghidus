package ro.ghidus.joc.game

enum class Plural { ONE, FEW, MANY }

/**
 * Romanian number agreement: 1 punct, 2 puncte, 20 de puncte, 101 puncte.
 * Android's own plurals follow the phone's language, but the game is always in Romanian.
 */
fun pluralOf(n: Int) = when {
    n == 1 -> Plural.ONE
    n == 0 || n % 100 in 1..19 -> Plural.FEW
    else -> Plural.MANY
}
