package ro.ghidus.joc.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Plum = Color(0xFF2B1230)
val PlumLight = Color(0xFF45224D)
val Coral = Color(0xFFFF6B57)
val Mustard = Color(0xFFF2B33D)
val Cream = Color(0xFFFFF1DC)
val Mint = Color(0xFF8FD3B0)
/** Background for 18+ words, so everyone notices when one comes up in a mix. */
val HotPink = Color(0xFFFF8FB1)
val Muted = Color(0xFFCDB4CF)

val deckColors = listOf(Coral, Mustard, Mint, Cream)

@Composable
fun GhidusTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Coral, onPrimary = Plum, secondary = Mustard, onSecondary = Plum,
        background = Plum, onBackground = Cream, surface = Plum, onSurface = Cream,
        surfaceVariant = PlumLight, onSurfaceVariant = Muted, surfaceContainerHigh = PlumLight,
        outline = Muted,
    ),
    content = content,
)
