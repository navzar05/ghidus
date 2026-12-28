package ro.ghidus.joc.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp

/**
 * Cross-stitch emblems. Each row is the left half plus the centre column of an
 * 11-stitch-wide motif; the right half is mirrored.
 */
private val motifs = mapOf(
    // cat's face
    "animale" to "#.....|##....|###...|######|######|##.###|##.###|#####.|.####.|..####|...###",
    // apple with leaf
    "mancare" to "....##|.....#|.##..#|######|######|######|######|######|.#####|.#####|..###.",
    // rosette
    "meserii" to "...###|..####|.###..|.##..#|.##..#|.###..|..####|...###|..###.|.###..|.##...",
    // table lamp
    "casa" to "...###|...###|..####|..####|.#####|######|.....#|.....#|.....#|...###|..####",
    // cup
    "sport" to ".#####|######|#.####|#.####|######|..####|...###|.....#|.....#|...###|..####",
    // house
    "locuri" to ".....#|....##|...###|..####|.#####|######|.#####|.#..##|.#..##|.####.|.####.",
    // laughing mask
    "mimeaza" to "..####|.#####|######|##..##|##..##|######|#.....|##....|###...|.#####|..####",
    // speech bubble
    "expresii" to ".#####|######|######|##.##.|##.##.|######|######|.#####|....##|....##|.....#",
    // heart
    "emotii" to ".##...|####..|#####.|######|######|######|.#####|..####|...###|....##|.....#",
    // standing figure
    "corp" to "....##|....##|.....#|..####|.#####|##.###|#..###|...###|...##.|...##.|..###.",
    // front of a bus
    "transport" to ".#####|######|#.....|#.....|#.....|######|##.###|##.###|######|.#####|.##...",
    // robot head
    "tehnologie" to ".....#|.....#|.#####|.#####|##..##|##..##|.#####|.##...|.#####|...###|.#####",
    // lyre
    "muzica" to ".##...|##....|#..#.#|##.#.#|##.#.#|##.#.#|.#.#.#|.#####|..####|....##|..####",
    // crown
    "povesti" to ".....#|#....#|#...##|##..##|##.###|######|######|######|......|######|######",
    // gift box
    "sarbatori" to "..##..|.#..#.|..####|######|######|......|#####.|#####.|#####.|#####.|#####.",
    // strip of film
    "film" to "######|#.####|###...|#.#...|###...|#.####|###...|#.#...|###...|#.####|######",
    // temple
    "istorie" to ".....#|...###|.#####|######|......|.##..#|.##..#|.##..#|.##..#|######|######",
    // star
    "celebri" to ".....#|.....#|....##|....##|######|.#####|..####|..####|.#####|.###..|##....",
    // smiling face
    "proprii" to "..####|.#####|######|##.###|##.###|######|######|#.####|##....|.#####|..####",
    // flame
    "adulti" to ".....#|....##|...###|..####|.#####|######|####.#|###...|###...|.##...|..####",
    // eight-pointed folk star
    "mix" to "#....#|##..##|.##.##|..####|.#####|######|.#####|..####|.##.##|##..##|#....#",
    // tulip
    "natura" to "..#..#|..##.#|..####|..####|...###|.....#|##...#|.##..#|.###.#|..####|....##",
)

private fun DrawScope.stitch(x: Float, y: Float, cell: Float, color: Color) {
    val pad = cell * 0.22f
    val w = cell * 0.27f
    drawLine(color, Offset(x + pad, y + pad), Offset(x + cell - pad, y + cell - pad), w, StrokeCap.Round)
    drawLine(color, Offset(x + cell - pad, y + pad), Offset(x + pad, y + cell - pad), w, StrokeCap.Round)
}

@Composable
fun DeckEmblem(id: String, color: Color, modifier: Modifier = Modifier) {
    val rows = motifs.getValue(id).split("|")
    Canvas(modifier) {
        val cell = size.minDimension / 11
        val left = (size.width - cell * 11) / 2
        val top = (size.height - cell * 11) / 2
        rows.forEachIndexed { r, row ->
            for (c in 0..10) if (row[minOf(c, 10 - c)] == '#') stitch(left + c * cell, top + r * cell, cell, color)
        }
    }
}

/** A stitched zigzag-and-diamond border, repeated across the width. */
@Composable
fun StitchBand(first: Color, second: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(28.dp)) {
        val cell = size.height / 5
        val count = (size.width / cell).toInt()
        val left = (size.width - count * cell) / 2
        for (c in 0 until count) {
            val p = c % 8
            val ridge = if (p <= 4) p else 8 - p
            stitch(left + c * cell, ridge * cell, cell, first)
            when (p) {
                0 -> stitch(left + c * cell, 3 * cell, cell, second)
                4 -> stitch(left + c * cell, cell, cell, second)
                1, 7 -> stitch(left + c * cell, 4 * cell, cell, second)
                3, 5 -> stitch(left + c * cell, 0f, cell, second)
            }
        }
    }
}
