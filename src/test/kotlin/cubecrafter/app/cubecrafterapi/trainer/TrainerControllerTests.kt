package cubecrafter.app.cubecrafterapi.trainer

import com.jayway.jsonpath.JsonPath
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.EnumSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.worldcubeassociation.tnoodle.puzzle.CubePuzzle.CubeState
import java.net.URI
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@SpringBootTest
@AutoConfigureMockMvc
class TrainerControllerTests(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val trainerService: TrainerService,
) {
    @ParameterizedTest
    @CsvSource("pll, 21, T, T perm", "oll, 57, 27, OLL 27", "f2l, 41, 1, F2L 1", "PLL, 21, Aa, Aa perm")
    fun `lists the cases of a set`(set: String, count: Int, id: String, name: String) {
        mockMvc.get("/v1/trainer/$set").andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(count) }
            jsonPath("$[?(@.id == '$id')].name") { value(name) }
        }
    }

    @ParameterizedTest
    @EnumSource(AlgorithmSet::class)
    fun `every scramble leads to its case, on top of a solved rest`(set: AlgorithmSet) {
        for (case in set.cases) {
            for (generated in trainerService.generate(set, case, 3)) {
                val scramble = generated.scramble
                val state = stateAfter(scramble)
                assertTrue(state.isF2lSolved(exceptSlot = set == AlgorithmSet.F2L), "${case.name}: $scramble")
                assertTrue(state.isSolvedBy(set, case), "${case.name}: $scramble")
            }
        }
    }

    @ParameterizedTest
    @EnumSource(AlgorithmSet::class)
    fun `a scramble looks like any other and doesn't show the algorithm`(set: AlgorithmSet) {
        for (generated in trainerService.generate(set, null, 100)) {
            val case = generated.case
            val scramble = generated.scramble
            assertTrue(undo(case.algorithm) !in scramble, "${case.name}: $scramble")

            val moves = scramble.split(" ")
            assertTrue(moves.size in 17..21, scramble)

            var lastFace = ' '
            for (move in moves) {
                assertTrue(move.matches(Regex("[RUFLDB]['2]?")), scramble)
                val face = move[0]
                assertTrue(face != lastFace, "$scramble turns a face twice in a row")
                lastFace = face
            }
        }
    }

    /** A T perm has 16 states, one for each turn of the last layer before and after it. The others have over 1000. */
    @ParameterizedTest
    @CsvSource("PLL, T, 8", "OLL, 27, 30", "F2L, 1, 30")
    fun `what a case leaves open is random`(set: AlgorithmSet, case: String, different: Int) {
        val states = mutableSetOf<CubeState>()
        for (generated in trainerService.generate(set, set.findCase(case), 40)) {
            states.add(stateAfter(generated.scramble))
        }

        assertTrue(states.size >= different, "only ${states.size} different states")
    }

    @Test
    fun `scrambles without a case are for random ones`() {
        val body = mockMvc.get("/v1/trainer/oll/scrambles?count=100").andExpect {
            status { isOk() }
            header { string("Cache-Control", "no-store") }
            jsonPath("$.set") { value("oll") }
            jsonPath("$.scrambles.length()") { value(100) }
        }.andReturn().response.contentAsString

        val ids: List<String> = JsonPath.read(body, "$.scrambles[*].case.id")
        assertTrue(ids.toSet().size > 20, "$ids")
    }

    @Test
    fun `a scramble names its case and links to its picture`() {
        val body = mockMvc.get("/v1/trainer/pll/scrambles?case=ga").andExpect {
            status { isOk() }
            jsonPath("$.scrambles.length()") { value(1) }
            jsonPath("$.scrambles[0].case.id") { value("Ga") }
            jsonPath("$.scrambles[0].case.name") { value("Ga perm") }
        }.andReturn().response.contentAsString

        // On U everything is white, the colour of U, and nothing of it is elsewhere.
        val svgLink: String = JsonPath.read(body, "$.scrambles[0].images.svg")
        val svg = mockMvc.get(URI(svgLink)).andExpect {
            status { isOk() }
        }.andReturn().response.contentAsString
        assertEquals(9, Regex("#ffffff").findAll(svg).count())

        val pngLink: String = JsonPath.read(body, "$.scrambles[0].images.png")
        mockMvc.get(URI(pngLink)).andExpect {
            status { isOk() }
            content { contentType(MediaType.IMAGE_PNG) }
        }
    }

    @ParameterizedTest
    @CsvSource(
        "coll,                          404, 'Unknown algorithm set. The supported ones are pll, oll, f2l.'",
        "coll/scrambles,                404, Unknown algorithm set",
        "pll/scrambles?case=X,          400, Unknown case. /v1/trainer/pll lists those of PLL.",
        "oll/scrambles?case=58,         400, Unknown case. /v1/trainer/oll lists those of OLL.",
        "f2l/scrambles?count=0,         400, count must be between 1 and 100",
        "f2l/scrambles?case=1&count=101,400, count must be between 1 and 100",
    )
    fun `a wrong request gets a problem that says what is wrong`(path: String, status: Int, detail: String) {
        mockMvc.get(URI("/v1/trainer/$path")).andExpect {
            status { isEqualTo(status) }
            content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
            jsonPath("$.detail") { value(containsString(detail)) }
        }
    }

    @ParameterizedTest
    @CsvSource("R U2 F', F U2 R'", "Rw' x Lw2, Lw2 x' Rw", "'', ''")
    fun `moves are taken back in the opposite order`(moves: String, undone: String) {
        assertEquals(undone, undo(moves))
    }
}
