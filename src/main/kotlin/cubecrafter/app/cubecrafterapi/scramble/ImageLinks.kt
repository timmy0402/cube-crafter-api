package cubecrafter.app.cubecrafterapi.scramble

import org.springframework.web.util.UriComponentsBuilder

/** Links to the scramble's picture, relative to the API's address. */
data class ImageLinks(val svg: String, val png: String)

fun imageLinks(puzzle: Puzzle, scramble: String) =
    ImageLinks(svg = imageLink(puzzle, "svg", scramble), png = imageLink(puzzle, "png", scramble))

/** Encodes every reserved character of the scramble: a bare "+", as in megaminx's "R++", would be read as a space. */
private fun imageLink(puzzle: Puzzle, format: String, scramble: String): String =
    UriComponentsBuilder.fromPath("$PUZZLES_PATH/{id}/image.{format}")
        .queryParam("scramble", "{scramble}")
        .encode()
        .buildAndExpand(puzzle.id, format, scramble)
        .toUriString()
