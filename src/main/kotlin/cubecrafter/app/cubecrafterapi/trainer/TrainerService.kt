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

data class TrainerScramble(val case: AlgorithmCase, val scramble: String)

/** Makes 3x3 scrambles that lead to a given case. */
@Service
class TrainerService {
    private val cube = PuzzleRegistry.THREE.scrambler as ThreeByThreeCubePuzzle

    /** Moves to each of the 288 ways to permute a solved last layer, once each, so that all are as likely. */
    private val permutations: List<String> by lazy {
        waysTo(AlgorithmSet.PLL).flatMap { way -> AUF.map { sequence(it, way) } }.distinctBy(::state)
    }

    /** Moves to each of the 216 ways to orient the last layer, once each. */
    private val orientations: List<String> by lazy {
        waysTo(AlgorithmSet.OLL).distinctBy { way -> state(way).toFaceCube().map { it == 'U' } }
    }

    /** Generates [count] scrambles for [case], or each for a random case of [set] if there is none. */
    fun generate(set: AlgorithmSet, case: AlgorithmCase?, count: Int): List<TrainerScramble> = List(count) {
        val picked = case ?: set.cases.random()
        TrainerScramble(picked, scramble(set, picked))
    }

    /**
     * Draws states of [case] until one gets a good scramble: 70% do, and 30%
     * for the H perm, the worst. Don't retry with the same state, which could go
     * on forever: F2L 4 under a solved last layer never gets one.
     */
    private fun scramble(set: AlgorithmSet, case: AlgorithmCase): String {
        val undoneCase = undo(case.algorithm)
        return generateSequence {
            val lastLayer = when (set) {
                AlgorithmSet.PLL -> AUF.random()
                AlgorithmSet.OLL -> permutations.random()
                AlgorithmSet.F2L -> sequence(permutations.random(), orientations.random())
            }
            disguise(sequence(lastLayer, undoneCase, AUF.random()))
        }.first { it.split(" ").size in SCRAMBLE_LENGTHS && undoneCase !in it }
    }

    /**
     * Finds other moves to the state that [moves] lead to: two random turns,
     * then whatever the solver comes up with from there. Without the turns the
     * solver often gives back [moves], or a scramble of only a few turns.
     */
    private fun disguise(moves: String): String {
        val (first, second) = AXES.shuffled().map { it.random() }
        val start = listOf(first, second).joinToString(" ") { it + listOf("", "2", "'").random() }
        // The solution, undone, follows the second turn, so it must not end with a turn that would merge with it.
        val solution = cube.solveIn(state(sequence(undo(start), moves)), MAX_SOLUTION_LENGTH, null, second)
        return sequence(start, undo(checkNotNull(solution) { "No solution after $start for $moves" }))
    }

    /** Moves from a solved cube to every case of [set] and to no case at all, seen from every side. */
    private fun waysTo(set: AlgorithmSet): List<String> =
        (set.cases.map { undo(it.algorithm) } + "").flatMap { way -> AUF.map { sequence(way, it) } }

    private fun state(moves: String) = cube.solvedState.applyAlgorithm(moves) as CubeState
}

/** The moves that take back [moves]. */
internal fun undo(moves: String): String = moves.split(" ").filter { it.isNotEmpty() }.reversed().joinToString(" ") {
    when {
        it.endsWith("2") -> it
        it.endsWith("'") -> it.dropLast(1)
        else -> "$it'"
    }
}

/** Joins moves with single spaces: TNoodle refuses a leading one. */
private fun sequence(vararg moves: String): String = moves.filter { it.isNotEmpty() }.joinToString(" ")
