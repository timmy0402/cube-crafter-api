package cubecrafter.app.cubecrafterapi.scramble

import org.springframework.stereotype.Service
import org.worldcubeassociation.tnoodle.scrambles.AlgorithmBuilder
import org.worldcubeassociation.tnoodle.scrambles.InvalidMoveException
import org.worldcubeassociation.tnoodle.scrambles.InvalidScrambleException
import org.worldcubeassociation.tnoodle.scrambles.Puzzle.PuzzleState
import org.worldcubeassociation.tnoodle.svglite.Color
import java.security.SecureRandom

/**
 * Face turns that do nothing to a solved FTO but turn it as a whole, by a third
 * around one axis each. Together they reach every way it can come to be held.
 */
private val FTO_ROTATIONS = listOf(
    "L' B' L R B' L' D' U B U' R B U R' U R' U L U' L U B' U L R'",
    "U' BR' U F BR' U' BL' R BR R' F BR R F' R F' R U R' U R BR' R U F'",
)

/** The [move], the [number]th of its text, is unknown or can't be done where it comes. */
class RefusedMoveException(val number: Int, val move: String, cause: Throwable) :
    Exception("Move $number, $move, was refused", cause)

@Service
class ScrambleService {
    private val random = SecureRandom()

    /** A solved FTO in all 12 orientations that face turns can leave it in. */
    private val solvedFtos: Set<PuzzleState> by lazy {
        generateSequence(setOf(Puzzle.FTO.registry.scrambler.solvedState)) { known ->
            val more = known + known.flatMap { state -> FTO_ROTATIONS.map(state::applyAlgorithm) }
            more.takeIf { it.size > known.size }
        }.last()
    }

    /** Generates [count] random WCA scrambles. A 3x3 one takes about 200 ms, by tnoodle's design. */
    fun generate(puzzle: Puzzle, count: Int): List<String> =
        List(count) { puzzle.registry.scrambler.generateWcaScramble(random) }

    /**
     * Draws the state [scramble] leaves a solved puzzle in, as an SVG document.
     * Faces that [colors] leaves out have their usual colour.
     */
    @Throws(InvalidScrambleException::class)
    fun drawSvg(puzzle: Puzzle, scramble: String, colors: Map<String, Color> = emptyMap()): String =
        puzzle.registry.scrambler.drawScramble(scramble, colors).toString()

    /**
     * The state [moves] leave a solved [puzzle] in, or one already in the given [state].
     * Takes the usual ways to write a cube's moves too, see [toTNoodleMoves].
     */
    @Throws(RefusedMoveException::class)
    fun applyMoves(puzzle: Puzzle, moves: String, state: PuzzleState = puzzle.registry.scrambler.solvedState): PuzzleState =
        AlgorithmBuilder.splitAlgorithm(moves.trim()).foldIndexed(state) { index, before, move ->
            try {
                toTNoodleMoves(puzzle, move).fold(before) { current, turn -> current.apply(turn) }
            } catch (e: InvalidMoveException) {
                throw RefusedMoveException(index + 1, move, e)
            }
        }

    /**
     * Whether [state] is a solved [puzzle], however it is held. TNoodle sees to
     * that for cubes and megaminxes but not for the FTO, which has no fixed centres.
     */
    fun isSolved(puzzle: Puzzle, state: PuzzleState): Boolean =
        if (puzzle == Puzzle.FTO) state in solvedFtos else state.isSolved

    /**
     * Solves the state [scramble] leaves [puzzle] in, within a few milliseconds.
     * The puzzle must have a [Puzzle.maxSolutionLength].
     */
    @Throws(RefusedMoveException::class)
    fun solve(puzzle: Puzzle, scramble: String): String {
        val maxLength = requireNotNull(puzzle.maxSolutionLength) { "${puzzle.id} has no solver" }
        val state = applyMoves(puzzle, scramble)
        val solution = state.solveIn(maxLength)
        check(solution != null && isSolved(puzzle, applyMoves(puzzle, solution, state))) { "Wrong ${puzzle.id} solution $solution for $scramble" }
        return solution
    }
}
