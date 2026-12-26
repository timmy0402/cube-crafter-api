package cubecrafter.app.cubecrafterapi.scramble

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
import java.awt.image.BufferedImage
import java.net.URI
import javax.imageio.ImageIO
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@SpringBootTest
@AutoConfigureMockMvc
class PuzzleControllerTests(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val scrambleService: ScrambleService,
) {
    @Test
    fun `lists the puzzles by WCA event ID`() {
        mockMvc.get("/v1/puzzles").andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(18) }
            jsonPath("$[?(@.id == '333')].name") { value("3x3x3 Cube") }
            jsonPath("$[?(@.id == 'minx')].name") { value("Megaminx") }
            jsonPath("$[?(@.id == '333mbf')].name") { value("3x3x3 Multi-Blind") }
        }
    }

    /** Follows the links as given, so it also proves that they are encoded correctly. */
    @ParameterizedTest
    @EnumSource(Puzzle::class)
    fun `every puzzle gives a scramble whose links show its picture`(puzzle: Puzzle) {
        val body = mockMvc.get("/v1/puzzles/${puzzle.id}/scrambles").andExpect {
            status { isOk() }
            header { string("Cache-Control", "no-store") }
            jsonPath("$.puzzle") { value(puzzle.id) }
            jsonPath("$.scrambles.length()") { value(1) }
        }.andReturn().response.contentAsString
        val scramble = JsonPath.read<String>(body, "$.scrambles[0].scramble")
        assertTrue(scramble.isNotBlank())

        val svg = mockMvc.get(URI(JsonPath.read(body, "$.scrambles[0].images.svg"))).andExpect {
            status { isOk() }
            content { contentTypeCompatibleWith("image/svg+xml") }
            header { string("Cache-Control", containsString("immutable")) }
        }.andReturn().response.contentAsString
        // Clients keep pictures for a year, so they must stay as TNoodle draws them.
        assertEquals(puzzle.registry.scrambler.drawScramble(scramble, null).toString(), svg)

        val png = png(JsonPath.read(body, "$.scrambles[0].images.png"))
        assertTrue(png.width >= 50 && png.height >= 50, "${png.width}x${png.height}")
    }

    @ParameterizedTest
    @EnumSource(Puzzle::class)
    fun `every puzzle's picture is drawn at the width asked for`(puzzle: Puzzle) {
        val natural = png("/v1/puzzles/${puzzle.id}/image.png?scramble=")
        val wide = png("/v1/puzzles/${puzzle.id}/image.png?scramble=&width=500")

        assertEquals(500, wide.width)
        assertEquals(natural.height * 500.0 / natural.width, wide.height.toDouble(), 5.0)
        assertTrue(wide.colours().size > 3, "the picture is blank")
    }

    @ParameterizedTest
    @EnumSource(Puzzle::class)
    fun `every face listed for a puzzle can be given a colour`(puzzle: Puzzle) {
        val body = mockMvc.get("/v1/puzzles").andReturn().response.contentAsString
        val matches: List<List<String>> = JsonPath.read(body, "$[?(@.id == '${puzzle.id}')].faces")
        val faces = matches.single()
        assertTrue(faces.isNotEmpty())

        for (face in faces) {
            val picture = svg("/v1/puzzles/${puzzle.id}/image.svg?scramble=&colors=$face:1A2b3c")
            assertTrue("#1a2b3c" in picture, face)
        }
    }

    @Test
    fun `faces without a colour of their own keep the usual one`() {
        val usual = svg("/v1/puzzles/333/image.svg?scramble=R")
        val custom = svg("/v1/puzzles/333/image.svg?scramble=R&colors=U:1a2b3c,F:000001")

        // White is the usual U and green the usual F. No other face has either.
        assertEquals(usual.replace("#ffffff", "#1a2b3c").replace("#00ff00", "#000001"), custom)
    }

    @Test
    fun `a PNG is drawn in the colours asked for`() {
        val custom = png("/v1/puzzles/333/image.png?scramble=R&colors=U:1a2b3c")
        val usual = png("/v1/puzzles/333/image.png?scramble=R")

        assertTrue(0x1A2B3C in custom.colours())
        assertTrue(0x1A2B3C !in usual.colours())
    }

    @Test
    fun `gives as many different scrambles as asked for`() {
        val body = mockMvc.get("/v1/puzzles/222/scrambles?count=25").andExpect { status { isOk() } }
            .andReturn().response.contentAsString
        val scrambles = JsonPath.read<List<String>>(body, "$.scrambles[*].scramble")

        assertEquals(25, scrambles.size)
        assertEquals(25, scrambles.toSet().size)
    }

    /** Only the turns that reorient the cube match [turn]. One scramble in 24 needs none, so five of them always have one. */
    @ParameterizedTest
    @CsvSource("333bf, [RUF]w", "333mbf, [RUF]w", "444bf, [xyz]", "555bf, 3[RUF]w")
    fun `blindfolded scrambles end in a random orientation`(id: String, turn: String) {
        val puzzle = assertNotNull(Puzzle.fromId(id))
        val endsInTurn = Regex("$turn['2]?$")

        val scrambles = scrambleService.generate(puzzle, 5)
        var found = false
        for (scramble in scrambles) {
            if (endsInTurn.containsMatchIn(scramble)) {
                found = true
            }
        }
        assertTrue(found, "$scrambles")
    }

    @Test
    fun `fewest moves scrambles are padded as the WCA's are`() {
        val scramble = scrambleService.generate(Puzzle.THREE_FEWEST_MOVES, 1).single()

        assertTrue(scramble.startsWith("R' U' F "), scramble)
        assertTrue(scramble.endsWith(" R' U' F"), scramble)
    }

    @Test
    fun `puzzle IDs ignore case`() {
        mockMvc.get("/v1/puzzles/MINX/scrambles").andExpect {
            status { isOk() }
            jsonPath("$.puzzle") { value("minx") }
        }
    }

    @ParameterizedTest
    @CsvSource(
        "/v1/puzzles/foo/scrambles,                      404, Unknown puzzle",
        "/v1/puzzles/THREE/image.svg?scramble=R,         404, Unknown puzzle",
        "/v1/puzzles/foo/image.png?scramble=R,           404, Unknown puzzle",
        "/v1/puzzles/333/scrambles?count=0,              400, count must be between 1 and 25",
        "/v1/puzzles/333/scrambles?count=26,             400, count must be between 1 and 25",
        "/v1/puzzles/333/scrambles?count=abc,            400, count",
        "/v1/puzzles/333/image.svg,                      400, scramble",
        "/v1/puzzles/333/image.svg?scramble=garbage,     400, Not a valid 3x3x3 Cube scramble",
        "/v1/puzzles/sq1/image.png?scramble=garbage,     400, Not a valid Square-1 scramble",
        "/v1/puzzles/333/image.png?scramble=R&width=49,  400, width must be between 50 and 1000",
        "/v1/puzzles/333/image.png?scramble=R&width=1001,400, width must be between 50 and 1000",
        "/v1/puzzles/333/image.svg?scramble=R&colors=X:ffffff,        400, 'Unknown face X in colors. 3x3x3 Cube has B, D, F, L, R, U.'",
        "/v1/puzzles/pyram/image.png?scramble=R&colors=U:ffffff,      400, 'Unknown face U in colors. Pyraminx has D, F, L, R.'",
        "'/v1/puzzles/333/image.svg?scramble=R&colors=U:ffffff,U:000000', 400, colors gives the face U twice",
        "/v1/puzzles/333/image.svg?scramble=R&colors=,                400, colors must be face:rrggbb pairs",
        "/v1/puzzles/333/image.svg?scramble=R&colors=U:%2Bfffff,      400, colors must be face:rrggbb pairs",
        "/v1/puzzles/333/image.svg?scramble=R&colors=U:-fffff,        400, colors must be face:rrggbb pairs",
        "/v1/puzzles/333/image.svg?scramble=R&colors=U:fff,           400, colors must be face:rrggbb pairs",
        "/v1/puzzles/333/image.svg?scramble=R&colors=U:%23ffffff,     400, colors must be face:rrggbb pairs",
        "'/v1/puzzles/333/image.svg?scramble=R&colors=U:ffffff,',     400, colors must be face:rrggbb pairs",
        "/v1/puzzles/333/image.png?scramble=R&colors=white,           400, colors must be face:rrggbb pairs",
    )
    fun `a wrong request gets a problem that says what is wrong`(url: String, status: Int, detail: String) {
        // An <img> tag asks for images only: the problem must still come back as JSON.
        val accepts = if ("/image." in url) listOf(MediaType.ALL_VALUE, "image/*") else listOf(MediaType.ALL_VALUE)
        for (accept in accepts) {
            mockMvc.get(URI(url)) { header("Accept", accept) }.andExpect {
                status { isEqualTo(status) }
                content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
                jsonPath("$.status") { value(status) }
                jsonPath("$.detail") { value(containsString(detail)) }
            }
        }
    }

    @Test
    fun `a scramble longer than any real one is refused`() {
        mockMvc.get("/v1/puzzles/333/image.svg?scramble=${"R".repeat(1001)}").andExpect {
            status { isBadRequest() }
            jsonPath("$.detail") { value("scramble must be at most 1000 characters") }
        }
    }

    @Test
    fun `any website may call the API`() {
        mockMvc.get("/v1/puzzles") { header("Origin", "https://example.com") }.andExpect {
            status { isOk() }
            header { string("Access-Control-Allow-Origin", "*") }
        }
    }

    @Test
    fun `only health is exposed of the actuator`() {
        mockMvc.get("/actuator/health").andExpect { status { isOk() } }
        mockMvc.get("/actuator/env").andExpect { status { isNotFound() } }
    }

    @Test
    fun `the OpenAPI description lists every endpoint`() {
        mockMvc.get("/v3/api-docs").andExpect {
            status { isOk() }
            jsonPath("$.paths.length()") { value(8) }
        }
    }

    private fun svg(url: String): String =
        mockMvc.get(URI(url)).andExpect {
            status { isOk() }
            header { string("Cache-Control", containsString("immutable")) }
        }.andReturn().response.contentAsString

    private fun png(url: String): BufferedImage {
        val bytes = mockMvc.get(URI(url)).andExpect {
            status { isOk() }
            content { contentType(MediaType.IMAGE_PNG) }
            header { string("Cache-Control", containsString("immutable")) }
        }.andReturn().response.contentAsByteArray
        return assertNotNull(ImageIO.read(bytes.inputStream()), "not a readable PNG")
    }

    /** Every colour in the picture, as 0xRRGGBB. */
    private fun BufferedImage.colours(): Set<Int> {
        val colours = mutableSetOf<Int>()
        for (x in 0 until width) {
            for (y in 0 until height) {
                colours.add(getRGB(x, y) and 0xFFFFFF)
            }
        }
        return colours
    }
}
