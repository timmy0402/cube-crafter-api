package cubecrafter.app.cubecrafterapi.scramble

import org.worldcubeassociation.tnoodle.puzzle.CubePuzzle
import org.worldcubeassociation.tnoodle.puzzle.ThreeByThreeCubePuzzle
import org.worldcubeassociation.tnoodle.puzzle.TwoByTwoCubePuzzle

/** The face each slice of a 3x3 turns with: M is a wide L turn and the face turned back. */
private val SLICES = mapOf("M" to "L", "E" to "D", "S" to "F")

/** On a 2x2, a wide turn is a turn of the whole cube. */
private val TWO_BY_TWO_ROTATIONS = mapOf("x" to "Rw", "y" to "Uw", "z" to "Fw")

private val LOWERCASE_WIDE_TURNS =
    mapOf("r" to "Rw", "u" to "Uw", "f" to "Fw", "l" to "Lw", "d" to "Dw", "b" to "Bw")

/** A cube's move split in two: Rw2 is the [name] Rw and the [amount] 2. */
internal data class CubeMove(val name: String, val amount: String)

/** Splits a cube's move into its name and how far it turns. R2' turns as far as R2. */
internal fun splitMove(move: String): CubeMove {
    if (move.endsWith("2'")) {
        return CubeMove(move.removeSuffix("2'"), "2")
    }
    if (move.endsWith("2")) {
        return CubeMove(move.removeSuffix("2"), "2")
    }
    if (move.endsWith("'")) {
        return CubeMove(move.removeSuffix("'"), "'")
    }
    return CubeMove(move, "")
}

/**
 * [move] in the notation TNoodle knows, if it is a common way to write a cube's
 * move that TNoodle doesn't: M, E, S and lowercase wide turns on a 3x3, x, y
 * and z on a 2x2, and R2' for R2 on any cube. Other moves are left as they are.
 *
 * Bigger cubes don't get M or r, which mean different things to different
 * people there. Nor do other puzzles: on a megaminx, R2 and R2' aren't the same.
 */
internal fun toTNoodleMoves(puzzle: Puzzle, move: String): List<String> {
    val cube = puzzle.registry.scrambler
    if (cube !is CubePuzzle) {
        return listOf(move)
    }

    val (name, amount) = splitMove(move)

    if (cube is TwoByTwoCubePuzzle && name in TWO_BY_TWO_ROTATIONS) {
        val wideTurn = TWO_BY_TWO_ROTATIONS.getValue(name)
        return listOf(wideTurn + amount)
    }
    if (cube is ThreeByThreeCubePuzzle && name in LOWERCASE_WIDE_TURNS) {
        val wideTurn = LOWERCASE_WIDE_TURNS.getValue(name)
        return listOf(wideTurn + amount)
    }
    if (cube is ThreeByThreeCubePuzzle && name in SLICES) {
        // Turn the slice together with the face beside it, then the face back.
        val face = SLICES.getValue(name)
        val wideTurn = face + "w" + amount
        val faceBack = face + opposite(amount)
        return listOf(wideTurn, faceBack)
    }
    return listOf(name + amount)
}

/** How far to turn to take back a turn by [amount]. */
internal fun opposite(amount: String): String {
    if (amount == "") {
        return "'"
    }
    if (amount == "'") {
        return ""
    }
    return amount
}
