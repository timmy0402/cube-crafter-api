package cubecrafter.app.cubecrafterapi.scramble

import org.springframework.web.util.UriComponentsBuilder

/** Links to the scramble's picture, relative to the API's address. */
data class ImageLinks(val svg: String, val png: String)

fun imageLinks(puzzle: Puzzle, scramble: String): ImageLinks {
    val svg = imageLink(puzzle, "svg", scramble)
    val png = imageLink(puzzle, "png", scramble)
    return ImageLinks(svg, png)
}

/** Encodes every reserved character of the scramble: a bare "+", as in megaminx's "R++", would be read as a space. */
private fun imageLink(puzzle: Puzzle, format: String, scramble: String): String {
    val template = UriComponentsBuilder.fromPath("$PUZZLES_PATH/{id}/image.{format}")
        .queryParam("scramble", "{scramble}")
        .encode()
    val link = template.buildAndExpand(puzzle.id, format, scramble)
    return link.toUriString()
}
