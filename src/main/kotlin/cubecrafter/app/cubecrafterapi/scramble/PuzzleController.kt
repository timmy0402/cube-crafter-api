package cubecrafter.app.cubecrafterapi.scramble

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.CacheControl
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import org.springframework.web.util.UriComponentsBuilder
import org.worldcubeassociation.tnoodle.scrambles.InvalidScrambleException
import org.worldcubeassociation.tnoodle.svglite.Color
import java.time.Duration

private const val PUZZLES_PATH = "/v1/puzzles"
private const val SVG = "image/svg+xml"

/** At about 200 ms per 3x3 scramble, 25 keep a CPU busy for 5 seconds. */
private const val MAX_COUNT = 25

/** The longest scrambles, for 7x7, are under 400 characters. */
private const val MAX_SCRAMBLE_LENGTH = 1000

private val WIDTHS = 50..1000

/** One face of the colors parameter. Checked here because TNoodle's own parser also takes "+fffff". */
private val FACE_COLOR = Regex("([A-Za-z]+):([0-9A-Fa-f]{6})")

private const val COLORS_DESCRIPTION =
    "Sticker colours, such as U:ffffff,F:00ff00. $PUZZLES_PATH lists each puzzle's faces. Those left out keep their usual colour."

/** A scramble always gives the same picture, so clients may keep it. */
private val IMAGE_CACHE = CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable()

/** [faces] are the names the colors parameter of the pictures takes. */
data class PuzzleResponse(val id: String, val name: String, val faces: List<String>)

data class ScramblesResponse(val puzzle: String, val scrambles: List<ScrambleResponse>)

data class ScrambleResponse(val scramble: String, val images: ImageLinks)

/** Links to the scramble's picture, relative to the API's address. */
data class ImageLinks(val svg: String, val png: String)

@RestController
@RequestMapping(PUZZLES_PATH)
@Tag(name = "Puzzles", description = "WCA scrambles and pictures of the scrambled puzzle")
class PuzzleController(
    private val scrambleService: ScrambleService,
    private val pngRenderer: PngRenderer,
) {
    @GetMapping(produces = [MediaType.APPLICATION_JSON_VALUE])
    @Operation(summary = "List the supported WCA events")
    fun puzzles(): List<PuzzleResponse> = 
        Puzzle.entries.map { PuzzleResponse(it.id, it.displayName, it.faces) }

    @GetMapping("/{id}/scrambles", produces = [MediaType.APPLICATION_JSON_VALUE])
    @Operation(summary = "Generate random WCA scrambles, with links to their pictures")
    fun scrambles(
        @Parameter(description = "WCA event ID", example = "333") @PathVariable id: String,
        @Parameter(description = "How many scrambles, 1 to 25") @RequestParam(defaultValue = "1") count: Int,
    ): ResponseEntity<ScramblesResponse> {
        val puzzle = findPuzzle(id)
        if (count !in 1..MAX_COUNT) throw badRequest("count must be between 1 and $MAX_COUNT")

        val scrambles = scrambleService.generate(puzzle, count).map { ScrambleResponse(it, imageLinks(puzzle, it)) }
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(ScramblesResponse(puzzle.id, scrambles))
    }

    @GetMapping("/{id}/image.svg", produces = [SVG])
    @Operation(summary = "Draw a scrambled puzzle as SVG")
    fun svg(
        @Parameter(description = "WCA event ID", example = "333") @PathVariable id: String,
        @Parameter(description = "The scramble to draw", example = "R U R' U'") @RequestParam scramble: String,
        @Parameter(description = COLORS_DESCRIPTION) @RequestParam(required = false) colors: String?,
    ): ResponseEntity<String> =
        ResponseEntity.ok().cacheControl(IMAGE_CACHE).body(draw(findPuzzle(id), scramble, colors))

    @GetMapping("/{id}/image.png", produces = [MediaType.IMAGE_PNG_VALUE])
    @Operation(summary = "Draw a scrambled puzzle as PNG")
    fun png(
        @Parameter(description = "WCA event ID", example = "333") @PathVariable id: String,
        @Parameter(description = "The scramble to draw", example = "R U R' U'") @RequestParam scramble: String,
        @Parameter(description = "Width in pixels, 50 to 1000. The height follows from it.")
        @RequestParam(required = false) width: Int?,
        @Parameter(description = COLORS_DESCRIPTION) @RequestParam(required = false) colors: String?,
    ): ResponseEntity<ByteArray> {
        val puzzle = findPuzzle(id)
        if (width != null && width !in WIDTHS) {
            throw badRequest("width must be between ${WIDTHS.first} and ${WIDTHS.last}")
        }
        return ResponseEntity.ok().cacheControl(IMAGE_CACHE).body(pngRenderer.render(draw(puzzle, scramble, colors), width))
    }

    private fun findPuzzle(id: String): Puzzle =
        Puzzle.fromId(id) ?: throw ResponseStatusException(
            HttpStatus.NOT_FOUND,
            "Unknown puzzle. $PUZZLES_PATH lists the supported ones.",
        )

    private fun draw(puzzle: Puzzle, scramble: String, colors: String?): String {
        if (scramble.length > MAX_SCRAMBLE_LENGTH) {
            throw badRequest("scramble must be at most $MAX_SCRAMBLE_LENGTH characters")
        }
        return try {
            scrambleService.drawSvg(puzzle, scramble, parseColors(puzzle, colors))
        } catch (e: InvalidScrambleException) {
            throw badRequest("Not a valid ${puzzle.displayName} scramble", e)
        }
    }

    private fun parseColors(puzzle: Puzzle, colors: String?): Map<String, Color> = buildMap {
        for (entry in colors?.split(",").orEmpty()) {
            val (face, hex) = FACE_COLOR.matchEntire(entry)?.destructured
                ?: throw badRequest("colors must be face:rrggbb pairs separated by commas, such as U:ffffff,F:00ff00")
            if (face !in puzzle.faces) {
                throw badRequest("Unknown face $face in colors. ${puzzle.displayName} has ${puzzle.faces.joinToString()}.")
            }
            if (put(face, Color(hex.toInt(radix = 16))) != null) throw badRequest("colors gives the face $face twice")
        }
    }

    private fun imageLinks(puzzle: Puzzle, scramble: String) =
        ImageLinks(svg = imageLink(puzzle, "svg", scramble), png = imageLink(puzzle, "png", scramble))

    /** Encodes every reserved character of the scramble: a bare "+", as in megaminx's "R++", would be read as a space. */
    private fun imageLink(puzzle: Puzzle, format: String, scramble: String): String =
        UriComponentsBuilder.fromPath("$PUZZLES_PATH/{id}/image.{format}")
            .queryParam("scramble", "{scramble}")
            .encode()
            .buildAndExpand(puzzle.id, format, scramble)
            .toUriString()

    private fun badRequest(detail: String, cause: Throwable? = null) =
        ResponseStatusException(HttpStatus.BAD_REQUEST, detail, cause)
}
