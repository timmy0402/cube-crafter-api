package cubecrafter.app.cubecrafterapi.scramble

import org.springframework.stereotype.Service
import org.worldcubeassociation.tnoodle.scrambles.AlgorithmBuilder
import org.worldcubeassociation.tnoodle.scrambles.AlgorithmBuilder.MergingMode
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
    private val solvedFtos: Set<PuzzleState> by lazy { findSolvedFtos() }

    private val fourByFourSolver by lazy { FourByFourSolver() }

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
    fun applyMoves(puzzle: Puzzle, moves: String, state: PuzzleState = puzzle.registry.scrambler.solvedState): PuzzleState {
        val moveList = AlgorithmBuilder.splitAlgorithm(moves.trim())
        var current = state

        for (index in moveList.indices) {
            val move = moveList[index]
            try {
                // One move can be two of TNoodle's: M is Lw L'.
                for (turn in toTNoodleMoves(puzzle, move)) {
                    current = current.apply(turn)
                }
            } catch (e: InvalidMoveException) {
                throw RefusedMoveException(index + 1, move, e)
            }
        }
        return current
    }

    /**
     * Whether [state] is a solved [puzzle], however it is held. TNoodle sees to
     * that for cubes and megaminxes but not for the FTO, which has no fixed centres.
     */
    fun isSolved(puzzle: Puzzle, state: PuzzleState): Boolean {
        if (puzzle == Puzzle.FTO) {
            return state in solvedFtos
        }
        return state.isSolved
    }

    /** Turns a solved FTO as a whole, and each result again, until nothing new comes up. */
    private fun findSolvedFtos(): Set<PuzzleState> {
        val solved: PuzzleState = Puzzle.FTO.registry.scrambler.solvedState
        val found = mutableSetOf(solved)
        val notTurnedYet = mutableListOf(solved)

        while (notTurnedYet.isNotEmpty()) {
            val state = notTurnedYet.removeAt(0)
            for (rotation in FTO_ROTATIONS) {
                val turned = state.applyAlgorithm(rotation)
                if (turned !in found) {
                    found.add(turned)
                    notTurnedYet.add(turned)
                }
            }
        }
        return found
    }

    /**
     * Solves the state [scramble] leaves [puzzle] in, within a few milliseconds,
     * or usually 100 to 200 for a 4x4x4. The puzzle must have a solver, see
     * [Puzzle.hasSolver].
     */
    @Throws(RefusedMoveException::class)
    fun solve(puzzle: Puzzle, scramble: String): String {
        if (!puzzle.hasSolver) {
            throw IllegalArgumentException("${puzzle.id} has no solver")
        }

        val state = applyMoves(puzzle, scramble)
        val solution: String?
        if (puzzle.isFourByFour) {
            solution = solveFourByFour(puzzle, scramble, state)
        } else {
            solution = state.solveIn(puzzle.maxSolutionLength!!)
        }
        if (solution == null) {
            throw IllegalStateException("No ${puzzle.id} solution for $scramble")
        }

        val end = applyMoves(puzzle, solution, state)
        if (!isSolved(puzzle, end)) {
            throw IllegalStateException("Wrong ${puzzle.id} solution $solution for $scramble")
        }
        return solution
    }

    /** Solves the [state] that the [scramble], already checked, leaves a 4x4x4 in. */
    private fun solveFourByFour(puzzle: Puzzle, scramble: String, state: PuzzleState): String {
        if (state.isSolved) {
            return ""
        }

        val moves = mutableListOf<String>()
        for (move in AlgorithmBuilder.splitAlgorithm(scramble.trim())) {
            moves.addAll(toTNoodleMoves(puzzle, move))
        }

        // The solver works in steps, and one can end with the face the next
        // starts with. This makes one turn of such a pair.
        val merged = AlgorithmBuilder(MergingMode.CANONICALIZE_MOVES, state)
        for (move in fourByFourSolver.solve(moves)) {
            merged.appendMove(move)
        }
        return merged.toString()
    }
}
