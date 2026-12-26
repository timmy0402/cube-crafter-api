package cubecrafter.app.cubecrafterapi.scramble

import org.springframework.stereotype.Service
import org.worldcubeassociation.tnoodle.scrambles.InvalidScrambleException
import org.worldcubeassociation.tnoodle.svglite.Color
import java.security.SecureRandom

@Service
class ScrambleService {
    private val random = SecureRandom()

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
}
