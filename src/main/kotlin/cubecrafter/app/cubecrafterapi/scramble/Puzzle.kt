package cubecrafter.app.cubecrafterapi.scramble

import org.worldcubeassociation.tnoodle.scrambles.PuzzleRegistry

/**
 * The WCA events the API offers scrambles for. [id] is the WCA event ID, used
 * in URLs, and [displayName] the WCA's name for the event.
 *
 * Several events share a puzzle but not always its scrambles: blindfolded ones
 * end in a random orientation, and fewest moves ones start and end with R' U' F.
 *
 * Listed by hand rather than taken from [PuzzleRegistry], which knows puzzles
 * and not events, and has a faster, non-WCA 4x4 scrambler we don't offer.
 */
enum class Puzzle(
    val id: String,
    val displayName: String,
    val registry: PuzzleRegistry,
    /**
     * How many moves are enough for TNoodle's solveIn to solve any state, or
     * null if it can't do so quickly. Never call solveIn on those: it may not
     * come back, or fill the memory, which stops the server.
     */
    val maxSolutionLength: Int? = null,
) {
    TWO("222", "2x2x2 Cube", PuzzleRegistry.TWO, maxSolutionLength = 11),
    THREE("333", "3x3x3 Cube", PuzzleRegistry.THREE, maxSolutionLength = 21),
    FOUR("444", "4x4x4 Cube", PuzzleRegistry.FOUR),
    FIVE("555", "5x5x5 Cube", PuzzleRegistry.FIVE),
    SIX("666", "6x6x6 Cube", PuzzleRegistry.SIX),
    SEVEN("777", "7x7x7 Cube", PuzzleRegistry.SEVEN),
    MEGAMINX("minx", "Megaminx", PuzzleRegistry.MEGA),
    PYRAMINX("pyram", "Pyraminx", PuzzleRegistry.PYRA, maxSolutionLength = 15),
    SQUARE_ONE("sq1", "Square-1", PuzzleRegistry.SQ1),
    SKEWB("skewb", "Skewb", PuzzleRegistry.SKEWB, maxSolutionLength = 11),
    CLOCK("clock", "Clock", PuzzleRegistry.CLOCK),
    THREE_BLINDFOLDED("333bf", "3x3x3 Blindfolded", PuzzleRegistry.THREE_NI, maxSolutionLength = 21),
    THREE_FEWEST_MOVES("333fm", "3x3x3 Fewest Moves", PuzzleRegistry.THREE_FM, maxSolutionLength = 21),
    THREE_ONE_HANDED("333oh", "3x3x3 One-Handed", PuzzleRegistry.THREE, maxSolutionLength = 21),
    FOUR_BLINDFOLDED("444bf", "4x4x4 Blindfolded", PuzzleRegistry.FOUR_NI),
    FIVE_BLINDFOLDED("555bf", "5x5x5 Blindfolded", PuzzleRegistry.FIVE_NI),

    /** One scramble is one cube of the attempt. */
    THREE_MULTI_BLIND("333mbf", "3x3x3 Multi-Blind", PuzzleRegistry.THREE_NI, maxSolutionLength = 21),
    FTO("fto", "Face Turning Octahedron", PuzzleRegistry.FTO),
    ;

    /** The parts of the puzzle whose colour can be chosen when it is drawn: U, R, F and so on, except on the clock. */
    val faces: List<String>
        get() {
            val names = registry.scrambler.faceNames
            return names.asList()
        }

    /** Whether it is solved by [FourByFourSolver] rather than TNoodle's solveIn. */
    val isFourByFour: Boolean
        get() = this == FOUR || this == FOUR_BLINDFOLDED

    /** Whether [ScrambleService.solve] can solve it. */
    val hasSolver: Boolean
        get() = maxSolutionLength != null || isFourByFour

    companion object {
        private val byId = entries.associateBy { it.id }

        fun fromId(id: String): Puzzle? = byId[id.lowercase()]
    }
}
