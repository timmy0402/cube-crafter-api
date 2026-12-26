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
    val free = (if (exceptSlot) lastLayer + slot else lastLayer).flatten().toSet()
    val stickers = toFaceCube()
    return stickers.indices.all { it in free || stickers[it] == solvedStickers[it] }
}

fun CubeState.isLastLayerOriented(): Boolean = toFaceCube().startsWith("U".repeat(9))

/** Where the last layer's own colour is: what makes an OLL case. */
fun CubeState.orientation(): String = toFaceCube().map { if (it == 'U') 'U' else '-' }.joinToString("")

/** Where the slot's corner and edge are, and how they are turned: what makes an F2L case. */
fun CubeState.pair(): String {
    val stickers = toFaceCube()
    return (lastLayer + slot).joinToString(" ") { piece ->
        val colours = piece.map { stickers[it] }.joinToString("")
        if ('U' in colours) "-" else colours
    }
}

/** What [describe] gives for the state after each turn of the last layer, so that turning it makes no difference. */
fun CubeState.anyAuf(describe: CubeState.() -> String): Set<String> = AUF.map { after(it).describe() }.toSet()

/** Whether [case]'s algorithm, after some turn of the last layer, completes the step that [set] is for. */
fun CubeState.isSolvedBy(set: AlgorithmSet, case: AlgorithmCase): Boolean = AUF.any { auf ->
    val end = after("$auf ${case.algorithm}")
    when (set) {
        AlgorithmSet.PLL -> AUF.any { end.after(it).toFaceCube() == solvedStickers }
        AlgorithmSet.OLL -> end.isF2lSolved() && end.isLastLayerOriented()
        AlgorithmSet.F2L -> end.isF2lSolved()
    }
}
