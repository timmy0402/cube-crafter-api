package cubecrafter.app.cubecrafterapi.scramble

import org.springframework.stereotype.Service
import org.worldcubeassociation.tnoodle.scrambles.InvalidScrambleException
import org.worldcubeassociation.tnoodle.scrambles.Puzzle.PuzzleState
import org.worldcubeassociation.tnoodle.svglite.Color
import java.security.SecureRandom

@Service
class ScrambleService {
    private val random = SecureRandom()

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

    /** The state [moves] leave a solved [puzzle] in, or one already in the given [state]. */
    @Throws(InvalidScrambleException::class)
    fun applyMoves(puzzle: Puzzle, moves: String, state: PuzzleState = puzzle.registry.scrambler.solvedState): PuzzleState =
        state.applyAlgorithm(moves)

    /**
     * Solves the state [scramble] leaves [puzzle] in, within a few milliseconds.
     * The puzzle must have a [Puzzle.maxSolutionLength].
     */
    @Throws(InvalidScrambleException::class)
    fun solve(puzzle: Puzzle, scramble: String): String {
        val maxLength = requireNotNull(puzzle.maxSolutionLength) { "${puzzle.id} has no solver" }
        val state = applyMoves(puzzle, scramble)
        val solution = state.solveIn(maxLength)
        check(solution != null && applyMoves(puzzle, solution, state).isSolved) { "Wrong ${puzzle.id} solution $solution for $scramble" }
        return solution
    }
}
