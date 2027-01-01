package cubecrafter.app.cubecrafterapi.scramble

import com.jayway.jsonpath.JsonPath
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@SpringBootTest
@AutoConfigureMockMvc
class PuzzleSolutionTests(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val scrambleService: ScrambleService,
) {
    @ParameterizedTest
    @EnumSource(Puzzle::class)
    fun `a puzzle is solved, or refused if it has no solver`(puzzle: Puzzle) {
        for (scramble in scrambleService.generate(puzzle, 5)) {
            if (puzzle.hasSolver) {
                val solution = solution(puzzle, scramble)
                assertTrue(solves(puzzle, scramble, solution), scramble)
            } else {
                // TNoodle's search for these can take all of the memory, so it must not even start.
                get("solution", puzzle, "scramble" to scramble).andExpect {
                    status { isBadRequest() }
                    jsonPath("$.detail") {
                        value(containsString("The supported puzzles are 222, 333, 444, pyram, skewb, 333bf, 333fm, 333oh, 444bf, 333mbf."))
                    }
                }
            }
        }
    }

    /** Blindfolded scrambles end in a rotation or a wide turn, which moves the centres. */
    @ParameterizedTest
    @ValueSource(strings = ["R U R' U' x", "Rw U Fw' z2", "Dw2 Lw y'", "R L'", "U R2 F B R B2 R U2 L B2 R U' D' R2 F R' L B2 U2 F2"])
    fun `a cube left in another orientation is solved too`(scramble: String) {
        val solution = solution(Puzzle.THREE, scramble)
        assertTrue(solves(Puzzle.THREE, scramble, solution))
    }

    /** The 4x4x4 solver doesn't know turns of three layers or the whole cube, so each of them is tried here. */
    @ParameterizedTest
    @ValueSource(
        strings = [
            "R Uw F x", "R Uw F x'", "R Uw F y", "R Uw F y2", "R Uw F z", "R Uw F z'",
            "R 3Rw U Fw", "R 3Uw' F Rw", "R 3Fw2 U Rw", "R 3Lw U Fw", "R 3Dw' F Rw", "R 3Bw2 U Rw",
            "Lw D Bw' Dw2 B", "x R y Uw' z2 3Lw' F2 x' Dw", "Rw2' U2' 3Rw2' x2' F",
        ],
    )
    fun `a 4x4x4 is solved however the scramble turns and leaves it`(scramble: String) {
        val solution = solution(Puzzle.FOUR, scramble)
        assertTrue(solves(Puzzle.FOUR, scramble, solution), solution)
    }

    @Test
    fun `a move the 4x4x4 solver would skip is refused`() {
        get("solution", Puzzle.FOUR, "scramble" to "R M U").andExpect {
            status { isBadRequest() }
            jsonPath("$.detail") { value(containsString("Not a valid 4x4x4 Cube scramble: move 2, M, is unknown")) }
        }
    }

    @ParameterizedTest
    @CsvSource("222, ''", "222, R R'", "333, ''", "333, Rw L'", "333, x y", "444, ''", "444, Rw Lw'", "444, 3Uw D'", "444bf, x y", "pyram, ''", "pyram, u u'", "skewb, ''")
    fun `a puzzle that is already solved needs no moves`(id: String, scramble: String) {
        assertEquals("", solution(Puzzle.fromId(id)!!, scramble))
    }

    @ParameterizedTest
    @EnumSource(Puzzle::class)
    fun `every puzzle can be checked`(puzzle: Puzzle) {
        val scramble = scrambleService.generate(puzzle, 1).single()

        assertTrue(solves(puzzle, scramble, undo(scramble)), scramble)
        assertFalse(solves(puzzle, scramble, ""), scramble)
    }

    /** R++ turns all of a megaminx but its L face, so L2' completes a turn of the whole. An FTO needs many moves for one. */
    @ParameterizedTest
    @CsvSource(
        "333, R, R' x y",
        "444, Rw, Lw'",
        "minx, R++ U, U' L2'",
        "clock, UR3+, UR3- y2",
        "fto, L' B' L R B' L' D' U B U' R B U R' U R' U L U' L U B' U L R', ''",
        "fto, U' BR' U F BR' U' BL' R BR R' F BR R F' R F' R U R' U R BR' R U F', ''",
        "fto, L' B' L R B' L' D' U B U' R B U R', U R' U L U' L U B' U L R' U' BR' U F BR' U' BL' R BR R' F BR R F' R F' R U R' U R BR' R U F'",
    )
    fun `a solved puzzle may be held in any way`(id: String, scramble: String, solution: String) {
        assertTrue(solves(Puzzle.fromId(id)!!, scramble, solution))
    }

    /** Each scramble is in TNoodle's own notation, and the solution takes it back in another. */
    @ParameterizedTest
    @CsvSource(
        "333,   Lw' L,             M",
        "333,   Dw D',             E'",
        "333,   Fw2 F2,            S2'",
        "333bf, Rw U Fw' Dw2,      d2' f U' r'",
        "333,   Rw Uw2 Bw',        b u2' r'",
        "222,   R U,               x x' y2 y2' z z' U' R'",
        "222,   R U,               z2 D' z2' x2 x2 R'",
        "444,   Rw2 U2 x2,         x2' U2' Rw2'",
        "777,   3Rw2 U,            U' 3Rw2'",
    )
    fun `a cube's solution may be in the usual notation`(id: String, scramble: String, solution: String) {
        assertTrue(solves(Puzzle.fromId(id)!!, scramble, solution))
    }

    /** M' is x R' L, E is y' U D' and S is z F' B: seen from outside, a slice stays while the rest turns. */
    @ParameterizedTest
    @CsvSource("M', x R' L", "E, y' U D'", "S, z F' B", "r, x L", "u, y D", "f, z B", "l, x' R", "d, y' U", "b, z' F")
    fun `slices and wide turns go the right way`(move: String, sameAs: String) {
        val expected = scrambleService.applyMoves(Puzzle.THREE, sameAs)
        val actual = scrambleService.applyMoves(Puzzle.THREE, move)

        assertEquals(expected, actual)
    }

    @Test
    fun `R2' is a move of its own on a megaminx`() {
        assertTrue(solves(Puzzle.MEGAMINX, "R2", "R2'"))
        assertFalse(solves(Puzzle.MEGAMINX, "R2", "R2"))
    }

    @ParameterizedTest
    @CsvSource(
        "foo,   R,       R',      404, Unknown puzzle",
        "333,   garbage, R',      400, 'Not a valid 3x3x3 Cube scramble: move 1, garbage, is unknown'",
        "333,   R,       R' U M9, 400, 'Not a valid 3x3x3 Cube solution: move 3, M9, is unknown'",
        // On bigger cubes, people don't agree on what these turn.
        "444,   R,       R' M,    400, 'Not a valid 4x4x4 Cube solution: move 2, M, is unknown'",
        "555,   R,       r2',     400, 'Not a valid 5x5x5 Cube solution: move 1, r2'', is unknown'",
        "333,   R,       aaaaaaaaaaaaaaaaaaaaaaaaaaa, 400, 'move 1, aaaaaaaaaaaaaaaaaaaa, is unknown'",
        // The pieces are in the way of the slice.
        "sq1,   '(1,0) /', '(1,0) /', 400, 'Not a valid Square-1 solution: move 2, /, is unknown or can''t be done there'",
    )
    fun `a wrong check says which of the two is wrong`(id: String, scramble: String, solution: String, status: Int, detail: String) {
        mockMvc.get("/v1/puzzles/{id}/check?scramble={scramble}&solution={solution}", id, scramble, solution).andExpect {
            status { isEqualTo(status) }
            jsonPath("$.detail") { value(containsString(detail)) }
        }
    }

    @Test
    fun `a scramble or solution longer than any real one is refused`() {
        val longScramble = "R".repeat(1001)
        val longSolution = "R".repeat(5001)

        assertRefused("solution?scramble=$longScramble", "scramble must be at most 1000 characters")
        assertRefused("check?scramble=$longScramble&solution=R", "scramble must be at most 1000 characters")
        assertRefused("check?scramble=R&solution=$longSolution", "solution must be at most 5000 characters")
    }

    private fun assertRefused(path: String, detail: String) {
        mockMvc.get("/v1/puzzles/333/$path").andExpect {
            status { isBadRequest() }
            jsonPath("$.detail") { value(detail) }
        }
    }

    private fun solution(puzzle: Puzzle, scramble: String): String {
        val body = get("solution", puzzle, "scramble" to scramble).andExpect {
            status { isOk() }
            header { string("Cache-Control", "no-store") }
            jsonPath("$.puzzle") { value(puzzle.id) }
        }.andReturn().response.contentAsString
        return JsonPath.read(body, "$.solution")
    }

    private fun solves(puzzle: Puzzle, scramble: String, solution: String): Boolean {
        val body = get("check", puzzle, "scramble" to scramble, "solution" to solution).andExpect {
            status { isOk() }
            header { string("Cache-Control", "max-age=86400, public") }
        }.andReturn().response.contentAsString
        return JsonPath.read(body, "$.solved")
    }

    private fun get(path: String, puzzle: Puzzle, vararg params: Pair<String, String>) =
        mockMvc.get("/v1/puzzles/${puzzle.id}/$path") {
            for ((name, value) in params) {
                param(name, value)
            }
        }

    /** The opposite moves in the opposite order, in the notation of any of the puzzles. */
    private fun undo(scramble: String): String {
        val undone = mutableListOf<String>()
        for (move in scramble.trim().split(Regex("\\s+")).reversed()) {
            undone.add(undoMove(move))
        }
        return undone.joinToString(" ")
    }

    private fun undoMove(move: String): String {
        if (move == "/" || move.endsWith("2")) {
            return move
        }
        // Square-1, such as (1,-3)
        if (move.startsWith("(")) {
            val layers = move.removePrefix("(").removeSuffix(")").split(",")
            return "(" + undoLayer(layers[0]) + "," + undoLayer(layers[1]) + ")"
        }
        // Megaminx, such as R++
        if (move.endsWith("++")) {
            return move.replace("++", "--")
        }
        if (move.endsWith("--")) {
            return move.replace("--", "++")
        }
        // Clock, such as UR3+. Turns by 0 and 6 have no opposite.
        if (move.endsWith("0+") || move.endsWith("6+")) {
            return move
        }
        if (move.endsWith("+")) {
            return move.replace("+", "-")
        }
        if (move.endsWith("-")) {
            return move.replace("-", "+")
        }
        if (move.endsWith("'")) {
            return move.removeSuffix("'")
        }
        return "$move'"
    }

    /** Square-1 layers turn by -5 to 6, so there is no -6. */
    private fun undoLayer(turn: String): String {
        if (turn == "6") {
            return turn
        }
        val opposite = -turn.toInt()
        return opposite.toString()
    }
}
