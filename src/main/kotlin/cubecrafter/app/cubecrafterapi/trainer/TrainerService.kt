package cubecrafter.app.cubecrafterapi.trainer

import org.springframework.stereotype.Service
import org.worldcubeassociation.tnoodle.puzzle.CubePuzzle.CubeState
import org.worldcubeassociation.tnoodle.puzzle.ThreeByThreeCubePuzzle
import org.worldcubeassociation.tnoodle.scrambles.PuzzleRegistry

/** Enough for the solver to find a solution at once. */
private const val MAX_SOLUTION_LENGTH = 21

/** About as long as a WCA scramble, so that the length doesn't give the case away. */
private val SCRAMBLE_LENGTHS = 17..21

/** Turns of the last layer, which don't change a case. */
private val AUF = listOf("", "U", "U2", "U'")

private val AXES = listOf(listOf("U", "D"), listOf("R", "L"), listOf("F", "B"))

/** How far a face can turn. */
private val AMOUNTS = listOf("", "2", "'")

data class TrainerScramble(val case: AlgorithmCase, val scramble: String)

/** Makes 3x3 scrambles that lead to a given case. */
@Service
class TrainerService {
    private val cube = PuzzleRegistry.THREE.scrambler as ThreeByThreeCubePuzzle

    /** Moves to each of the 288 ways to permute a solved last layer, once each, so that all are as likely. */
    private val permutations: List<String> by lazy { findPermutations() }

    /** Moves to each of the 216 ways to orient the last layer, once each. */
    private val orientations: List<String> by lazy { findOrientations() }

    /** Generates [count] scrambles for [case], or each for a random case of [set] if there is none. */
    fun generate(set: AlgorithmSet, case: AlgorithmCase?, count: Int): List<TrainerScramble> {
        val scrambles = mutableListOf<TrainerScramble>()
        for (number in 1..count) {
            val picked = if (case != null) case else set.cases.random()
            scrambles.add(TrainerScramble(picked, scramble(set, picked)))
        }
        return scrambles
    }

    /**
     * Draws states of [case] until one gets a good scramble: 70% do, and 30%
     * for the H perm, the worst. Don't retry with the same state, which could go
     * on forever: F2L 4 under a solved last layer never gets one.
     */
    private fun scramble(set: AlgorithmSet, case: AlgorithmCase): String {
        val undoneCase = undo(case.algorithm)
        while (true) {
            val lastLayer = when (set) {
                AlgorithmSet.PLL -> AUF.random()
                AlgorithmSet.OLL -> permutations.random()
                AlgorithmSet.F2L -> sequence(permutations.random(), orientations.random())
            }
            val scramble = disguise(sequence(lastLayer, undoneCase, AUF.random()))

            val length = scramble.split(" ").size
            val showsAlgorithm = undoneCase in scramble
            if (length in SCRAMBLE_LENGTHS && !showsAlgorithm) {
                return scramble
            }
        }
    }

    /**
     * Finds other moves to the state that [moves] lead to: two random turns,
     * then whatever the solver comes up with from there. Without the turns the
     * solver often gives back [moves], or a scramble of only a few turns.
     */
    private fun disguise(moves: String): String {
        val axes = AXES.shuffled()
        val firstFace = axes[0].random()
        val secondFace = axes[1].random()
        val start = firstFace + AMOUNTS.random() + " " + secondFace + AMOUNTS.random()

        val target = stateAfter(sequence(undo(start), moves))
        // The solution, undone, follows the second turn, so it must not end with a turn that would merge with it.
        val solution = cube.solveIn(target, MAX_SOLUTION_LENGTH, null, secondFace)
        if (solution == null) {
            throw IllegalStateException("No solution after $start for $moves")
        }
        return sequence(start, undo(solution))
    }

    private fun findPermutations(): List<String> {
        val found = mutableListOf<String>()
        val seen = mutableSetOf<CubeState>()
        for (way in waysTo(AlgorithmSet.PLL)) {
            for (turn in AUF) {
                val moves = sequence(turn, way)
                val state = stateAfter(moves)
                if (state !in seen) {
                    seen.add(state)
                    found.add(moves)
                }
            }
        }
        return found
    }

    private fun findOrientations(): List<String> {
        val found = mutableListOf<String>()
        val seen = mutableSetOf<String>()
        for (way in waysTo(AlgorithmSet.OLL)) {
            // Only where the last layer's own colour is counts.
            val orientation = stateAfter(way).toFaceCube().replace(Regex("[^U]"), "-")
            if (orientation !in seen) {
                seen.add(orientation)
                found.add(way)
            }
        }
        return found
    }

    /** Moves from a solved cube to every case of [set] and to no case at all, seen from every side. */
    private fun waysTo(set: AlgorithmSet): List<String> {
        val ways = mutableListOf<String>()
        for (case in set.cases) {
            for (turn in AUF) {
                ways.add(sequence(undo(case.algorithm), turn))
            }
        }
        // No case at all is a solved cube, turned or not.
        ways.addAll(AUF)
        return ways
    }

    private fun stateAfter(moves: String): CubeState {
        return cube.solvedState.applyAlgorithm(moves) as CubeState
    }
}

/** The moves that take back [moves]. */
internal fun undo(moves: String): String {
    val undone = mutableListOf<String>()
    for (move in moves.split(" ").reversed()) {
        if (move.isEmpty()) {
            continue
        }
        if (move.endsWith("2")) {
            undone.add(move)
        } else if (move.endsWith("'")) {
            undone.add(move.removeSuffix("'"))
        } else {
            undone.add("$move'")
        }
    }
    return undone.joinToString(" ")
}

/** Joins moves with single spaces: TNoodle refuses a leading one. */
private fun sequence(vararg moves: String): String {
    val parts = mutableListOf<String>()
    for (part in moves) {
        if (part.isNotEmpty()) {
            parts.add(part)
        }
    }
    return parts.joinToString(" ")
}
