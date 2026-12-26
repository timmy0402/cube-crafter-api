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
            if (puzzle.maxSolutionLength != null) {
                assertTrue(solves(puzzle, scramble, solution(puzzle, scramble)), scramble)
            } else {
                // TNoodle's search for these can take all of the memory, so it must not even start.
                get("solution", puzzle, "scramble" to scramble).andExpect {
                    status { isBadRequest() }
                    jsonPath("$.detail") {
                        value(containsString("The supported puzzles are 222, 333, pyram, skewb, 333bf, 333fm, 333oh, 333mbf."))
                    }
                }
            }
        }
    }

    /** Blindfolded scrambles end in a rotation or a wide turn, which moves the centres. */
    @ParameterizedTest
    @ValueSource(strings = ["R U R' U' x", "Rw U Fw' z2", "Dw2 Lw y'", "R L'", "U R2 F B R B2 R U2 L B2 R U' D' R2 F R' L B2 U2 F2"])
    fun `a cube left in another orientation is solved too`(scramble: String) {
        assertTrue(solves(Puzzle.THREE, scramble, solution(Puzzle.THREE, scramble)))
    }

    @ParameterizedTest
    @CsvSource("222, ''", "222, R R'", "333, ''", "333, Rw L'", "333, x y", "pyram, ''", "pyram, u u'", "skewb, ''")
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

    /** R++ turns all of a megaminx but its L face, so L2' completes a turn of the whole. */
    @ParameterizedTest
    @CsvSource("333, R, R' x y", "444, Rw, Lw'", "minx, R++ U, U' L2'", "clock, UR3+, UR3- y2")
    fun `a solved puzzle may be held in any way`(id: String, scramble: String, solution: String) {
        assertTrue(solves(Puzzle.fromId(id)!!, scramble, solution))
    }

    @ParameterizedTest
    @CsvSource(
        "foo,   R,       R',      404, Unknown puzzle",
        "333,   garbage, R',      400, Not a valid 3x3x3 Cube scramble",
        "333,   R,       garbage, 400, Not a valid 3x3x3 Cube solution",
        // The pieces are in the way of the slice.
        "sq1,   '(1,0) /', '(1,0) /', 400, Not a valid Square-1 solution",
    )
    fun `a wrong check says which of the two is wrong`(id: String, scramble: String, solution: String, status: Int, detail: String) {
        mockMvc.get("/v1/puzzles/{id}/check?scramble={scramble}&solution={solution}", id, scramble, solution).andExpect {
            status { isEqualTo(status) }
            jsonPath("$.detail") { value(containsString(detail)) }
        }
    }

    @Test
    fun `a scramble or solution longer than any real one is refused`() {
        val long = "R".repeat(1001)
        for ((url, name) in listOf(
            "solution?scramble=$long" to "scramble",
            "check?scramble=$long&solution=R" to "scramble",
            "check?scramble=R&solution=$long" to "solution",
        )) {
            mockMvc.get("/v1/puzzles/333/$url").andExpect {
                status { isBadRequest() }
                jsonPath("$.detail") { value("$name must be at most 1000 characters") }
            }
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
        mockMvc.get("/v1/puzzles/${puzzle.id}/$path") { params.forEach { (name, value) -> param(name, value) } }

    /** The opposite moves in the opposite order, in the notation of any of the puzzles. */
    private fun undo(scramble: String): String = scramble.trim().split(Regex("\\s+")).reversed().joinToString(" ") { move ->
        when {
            move == "/" || move.endsWith("2") -> move
            move.startsWith("(") -> // Square-1 layers turn by -5 to 6.
                move.trim('(', ')').split(",").joinToString(",", "(", ")") { if (it == "6") it else "${-it.toInt()}" }
            move.endsWith("++") -> move.replace("++", "--")
            move.endsWith("--") -> move.replace("--", "++")
            move.endsWith("+") -> if (move.contains(Regex("[06]"))) move else move.replace("+", "-")
            move.endsWith("-") -> move.replace("-", "+")
            move.endsWith("'") -> move.dropLast(1)
            else -> "$move'"
        }
    }
}
