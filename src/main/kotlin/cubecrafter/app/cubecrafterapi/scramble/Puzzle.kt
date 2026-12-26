package cubecrafter.app.cubecrafterapi.scramble

import org.worldcubeassociation.tnoodle.scrambles.PuzzleRegistry

/**
 * The puzzles the API offers. [id] is the WCA event ID, used in URLs.
 *
 * Listed by hand rather than taken from [PuzzleRegistry], which also holds
 * variants we don't offer, such as a faster, non-WCA 4x4 scrambler.
 */
enum class Puzzle(val id: String, val displayName: String, val registry: PuzzleRegistry) {
    TWO("222", "2x2x2 Cube", PuzzleRegistry.TWO),
    THREE("333", "3x3x3 Cube", PuzzleRegistry.THREE),
    FOUR("444", "4x4x4 Cube", PuzzleRegistry.FOUR),
    FIVE("555", "5x5x5 Cube", PuzzleRegistry.FIVE),
    SIX("666", "6x6x6 Cube", PuzzleRegistry.SIX),
    SEVEN("777", "7x7x7 Cube", PuzzleRegistry.SEVEN),
    MEGAMINX("minx", "Megaminx", PuzzleRegistry.MEGA),
    PYRAMINX("pyram", "Pyraminx", PuzzleRegistry.PYRA),
    SQUARE_ONE("sq1", "Square-1", PuzzleRegistry.SQ1),
    SKEWB("skewb", "Skewb", PuzzleRegistry.SKEWB),
    CLOCK("clock", "Clock", PuzzleRegistry.CLOCK),
    FTO("fto", "Face Turning Octahedron", PuzzleRegistry.FTO),
    ;

    companion object {
        private val byId = entries.associateBy { it.id }

        fun fromId(id: String): Puzzle? = byId[id.lowercase()]
    }
}
