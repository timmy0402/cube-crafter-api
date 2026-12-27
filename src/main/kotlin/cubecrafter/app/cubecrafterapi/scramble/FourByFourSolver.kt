package cubecrafter.app.cubecrafterapi.scramble

import cs.threephase.Search

/** Before the first turn of the whole cube, every face is in its own place. */
private val FACES_AT_START = mapOf("U" to "U", "R" to "R", "F" to "F", "D" to "D", "L" to "L", "B" to "B")

/** Where a turn of the whole cube brings faces from: x brings the one at F to U. The other two stay. */
private val WHOLE_TURNS = mapOf(
    "x" to mapOf("U" to "F", "B" to "U", "D" to "B", "F" to "D"),
    "y" to mapOf("F" to "R", "L" to "F", "B" to "L", "R" to "B"),
    "z" to mapOf("R" to "U", "D" to "R", "L" to "D", "U" to "L"),
)

/** The same as a turn of three layers: 3Rw leaves only the L layer behind, so it is L and x. */
private class ThreeLayerTurn(val face: String, val wholeTurn: String, val backwards: Boolean)

private val THREE_LAYER_TURNS = mapOf(
    "3Rw" to ThreeLayerTurn("L", "x", backwards = false),
    "3Uw" to ThreeLayerTurn("D", "y", backwards = false),
    "3Fw" to ThreeLayerTurn("B", "z", backwards = false),
    "3Lw" to ThreeLayerTurn("R", "x", backwards = true),
    "3Dw" to ThreeLayerTurn("U", "y", backwards = true),
    "3Bw" to ThreeLayerTurn("F", "z", backwards = true),
)

/**
 * Solves a 4x4x4 with the solver TNoodle makes its 4x4x4 scrambles with, which
 * TNoodle doesn't offer for solving. It usually takes 100 to 200 ms, now and
 * then more than a second, and a solution has about 45 moves.
 *
 * That solver only knows turns of one or two layers. It skips x and reads 3Rw
 * as Rw, without an error. So those are translated here, which means keeping
 * track of how the cube is held: after x, a turn of U is one of the face that
 * was at F.
 */
internal class FourByFourSolver {
    private val search = Search()

    init {
        // It would give the solution backwards, which is a scramble.
        search.inverse_solution = false
    }

    /**
     * Moves that solve the cube from the way the [scramble] leaves it held.
     * The scramble must be in TNoodle's notation, and already checked.
     */
    fun solve(scramble: List<String>): List<String> {
        // The face that is now at U, at R and so on, by the name it had at the start.
        var faceAt = FACES_AT_START
        val turns = mutableListOf<String>()

        for (move in scramble) {
            val (name, amount) = splitMove(move)
            val threeLayers = THREE_LAYER_TURNS[name]
            if (name in WHOLE_TURNS) {
                faceAt = turnWhole(faceAt, name, amount)
            } else if (threeLayers != null) {
                turns.add(faceAt.getValue(threeLayers.face) + amount)
                val wholeAmount = if (threeLayers.backwards) opposite(amount) else amount
                faceAt = turnWhole(faceAt, threeLayers.wholeTurn, wholeAmount)
            } else {
                turns.add(renameFace(move, faceAt))
            }
        }

        val placeOf = mutableMapOf<String, String>()
        for ((place, face) in faceAt) {
            placeOf[face] = place
        }

        val solution = mutableListOf<String>()
        for (move in search(turns)) {
            solution.add(renameFace(move, placeOf))
        }
        return solution
    }

    /** One search at a time: they are all CPU work, and a search has large buffers of its own. */
    @Synchronized
    private fun search(turns: List<String>): List<String> {
        val solution = search.solve(turns.joinToString(" "))
        return solution.trim().split(Regex("\\s+"))
    }

    /** What [faceAt] becomes when the whole cube turns. */
    private fun turnWhole(faceAt: Map<String, String>, name: String, amount: String): Map<String, String> {
        val quarterTurns = when (amount) {
            "" -> 1
            "2" -> 2
            else -> 3
        }
        val cameFrom = WHOLE_TURNS.getValue(name)

        var current = faceAt
        repeat(quarterTurns) {
            val turned = current.toMutableMap()
            for ((place, from) in cameFrom) {
                turned[place] = current.getValue(from)
            }
            current = turned
        }
        return current
    }

    /** The same turn of another face: Uw2 becomes Fw2 if [names] has F for U. */
    private fun renameFace(move: String, names: Map<String, String>): String {
        val face = move.take(1)
        val rest = move.drop(1)
        return names.getValue(face) + rest
    }
}
