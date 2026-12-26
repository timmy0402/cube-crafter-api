package cubecrafter.app.cubecrafterapi.scramble

import org.worldcubeassociation.tnoodle.puzzle.CubePuzzle
import org.worldcubeassociation.tnoodle.puzzle.ThreeByThreeCubePuzzle
import org.worldcubeassociation.tnoodle.puzzle.TwoByTwoCubePuzzle

/** The face each slice of a 3x3 turns with: M is a wide L turn and the face turned back. */
private val SLICES = mapOf("M" to "L", "E" to "D", "S" to "F")

/** On a 2x2, a wide turn is a turn of the whole cube. */
private val TWO_BY_TWO_ROTATIONS = mapOf("x" to "Rw", "y" to "Uw", "z" to "Fw")

private val LOWERCASE_WIDE_TURNS = "rufldb".associate { "$it" to "${it.uppercase()}w" }

/**
 * [move] in the notation TNoodle knows, if it is a common way to write a cube's
 * move that TNoodle doesn't: M, E, S and lowercase wide turns on a 3x3, x, y
 * and z on a 2x2, and R2' for R2 on any cube. Other moves are left as they are.
 *
 * Bigger cubes don't get M or r, which mean different things to different
 * people there. Nor do other puzzles: on a megaminx, R2 and R2' aren't the same.
 */
internal fun toTNoodleMoves(puzzle: Puzzle, move: String): List<String> {
    val cube = puzzle.registry.scrambler as? CubePuzzle ?: return listOf(move)

    val suffix = listOf("2'", "2", "'").firstOrNull(move::endsWith).orEmpty()
    val name = move.removeSuffix(suffix)
    val amount = if (suffix == "2'") "2" else suffix
    val opposite = when (amount) {
        "" -> "'"
        "'" -> ""
        else -> amount
    }
    return when (cube) {
        is TwoByTwoCubePuzzle -> listOf((TWO_BY_TWO_ROTATIONS[name] ?: name) + amount)
        is ThreeByThreeCubePuzzle -> SLICES[name]?.let { face -> listOf("${face}w$amount", face + opposite) }
            ?: listOf((LOWERCASE_WIDE_TURNS[name] ?: name) + amount)
        else -> listOf(name + amount)
    }
}
