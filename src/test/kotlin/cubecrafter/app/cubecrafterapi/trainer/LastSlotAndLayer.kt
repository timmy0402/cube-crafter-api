package cubecrafter.app.cubecrafterapi.trainer

import org.worldcubeassociation.tnoodle.puzzle.CubePuzzle.CubeState
import org.worldcubeassociation.tnoodle.scrambles.Puzzle.PuzzleState
import org.worldcubeassociation.tnoodle.scrambles.PuzzleRegistry

val AUF = listOf("", "U", "U2", "U'")

private val solvedCube = PuzzleRegistry.THREE.scrambler.solvedState
private val solvedStickers = (solvedCube as CubeState).toFaceCube()

/**
 * The stickers of the pieces in the last layer and the front right slot, piece
 * by piece. They are places in the text toFaceCube gives: the faces U, R, F,
 * D, L and B, with nine stickers each.
 */
private val lastLayer = listOf(
    listOf(8, 9, 20), listOf(6, 18, 38), listOf(0, 36, 47), listOf(2, 45, 11),
    listOf(5, 10), listOf(7, 19), listOf(3, 37), listOf(1, 46),
)
private val slot = listOf(listOf(29, 26, 15), listOf(23, 12))

/** The state [moves] leave a solved cube in. */
fun stateAfter(moves: String): CubeState = solvedCube.after(moves)

fun PuzzleState.after(moves: String): CubeState = applyAlgorithm(moves.trim()) as CubeState

/** Whether everything but the last layer is solved, and the front right slot too unless [exceptSlot]. */
fun CubeState.isF2lSolved(exceptSlot: Boolean = false): Boolean {
    val free = mutableSetOf<Int>()
    for (piece in lastLayer) {
        free.addAll(piece)
    }
    if (exceptSlot) {
        for (piece in slot) {
            free.addAll(piece)
        }
    }

    val stickers = toFaceCube()
    for (place in stickers.indices) {
        if (place !in free && stickers[place] != solvedStickers[place]) {
            return false
        }
    }
    return true
}

fun CubeState.isLastLayerOriented(): Boolean = toFaceCube().startsWith("U".repeat(9))

/** Where the last layer's own colour is: what makes an OLL case. */
fun CubeState.orientation(): String = toFaceCube().replace(Regex("[^U]"), "-")

/** Where the slot's corner and edge are, and how they are turned: what makes an F2L case. */
fun CubeState.pair(): String {
    val stickers = toFaceCube()
    val pieces = mutableListOf<String>()
    for (piece in lastLayer + slot) {
        var colours = ""
        for (place in piece) {
            colours += stickers[place]
        }
        // A piece with the last layer's colour isn't part of the pair.
        if ('U' in colours) {
            pieces.add("-")
        } else {
            pieces.add(colours)
        }
    }
    return pieces.joinToString(" ")
}

/** Whether [case]'s algorithm, after some turn of the last layer, completes the step that [set] is for. */
fun CubeState.isSolvedBy(set: AlgorithmSet, case: AlgorithmCase): Boolean {
    for (turn in AUF) {
        val end = after("$turn ${case.algorithm}")
        val solved = when (set) {
            AlgorithmSet.PLL -> end.isSolvedByLastTurn()
            AlgorithmSet.OLL -> end.isF2lSolved() && end.isLastLayerOriented()
            AlgorithmSet.F2L -> end.isF2lSolved()
        }
        if (solved) {
            return true
        }
    }
    return false
}

/** Whether the cube is solved, or only lacks a turn of the last layer. */
private fun CubeState.isSolvedByLastTurn(): Boolean {
    for (turn in AUF) {
        if (after(turn).toFaceCube() == solvedStickers) {
            return true
        }
    }
    return false
}
