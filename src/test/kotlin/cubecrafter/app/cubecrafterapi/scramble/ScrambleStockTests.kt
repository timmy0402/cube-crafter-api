package cubecrafter.app.cubecrafterapi.scramble

import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val STOCK_SIZE = 2

/** Far more than it takes, as the other tests keep the CPU busy too. */
private val TIMEOUT = Duration.ofMinutes(2)

/** The only tests with a stock: it is off in src/test/resources/config/application.properties. */
@SpringBootTest(properties = ["scrambles.stock-size=$STOCK_SIZE"])
class ScrambleStockTests(
    @Autowired private val stock: ScrambleStock,
    @Autowired private val scrambleService: ScrambleService,
) {
    @ParameterizedTest
    @EnumSource(Puzzle::class)
    fun `every event gets a stock of scrambles that can be drawn`(puzzle: Puzzle) {
        val scramble = takeWhenReady(puzzle)

        val picture = scrambleService.drawSvg(puzzle, scramble)
        assertTrue("<svg" in picture, scramble)
    }

    @Test
    fun `fewest moves scrambles from the stock are padded as the WCA's are`() {
        val scramble = takeWhenReady(Puzzle.THREE_FEWEST_MOVES)

        assertTrue(scramble.startsWith("R' U' F "), scramble)
        assertTrue(scramble.endsWith(" R' U' F"), scramble)
    }

    @Test
    fun `a request for more than the stock holds gets as many different scrambles as asked for`() {
        await().atMost(TIMEOUT).until { stock.available(Puzzle.FIVE) == STOCK_SIZE }

        val scrambles = scrambleService.generate(Puzzle.FIVE, 10)

        assertEquals(10, scrambles.size)
        assertEquals(10, scrambles.toSet().size)
    }

    @Test
    fun `a stock that was used is filled again, and never beyond its size`() {
        // More than there were at first, so some were made to replace others.
        val scrambles = mutableSetOf<String>()
        for (number in 1..3 * STOCK_SIZE) {
            scrambles.add(takeWhenReady(Puzzle.MEGAMINX))
        }
        assertEquals(3 * STOCK_SIZE, scrambles.size)

        // A stock that gets too many never comes back to its size, as nothing is taken any more.
        await().atMost(TIMEOUT).during(Duration.ofSeconds(1)).until { everyStockIsFull() }
    }

    @Test
    fun `a request takes from the stock first, and the rest are made for it`() {
        val service = ScrambleService(StockOfOne())

        val scrambles = service.generate(Puzzle.PYRAMINX, 2)

        assertEquals(2, scrambles.size)
        assertEquals("from the stock", scrambles[0])
        assertTrue(scrambles[1].isNotBlank())
    }

    /** What it gives is no real scramble, so that it can be told apart. */
    private class StockOfOne : ScrambleStock(size = 0) {
        private var isEmpty = false

        override fun take(puzzle: Puzzle): String? {
            if (isEmpty) {
                return null
            }
            isEmpty = true
            return "from the stock"
        }
    }

    private fun takeWhenReady(puzzle: Puzzle): String {
        var scramble: String? = null
        await().atMost(TIMEOUT).until {
            scramble = stock.take(puzzle)
            scramble != null
        }
        return scramble!!
    }

    private fun everyStockIsFull(): Boolean {
        for (puzzle in Puzzle.entries) {
            if (stock.available(puzzle) != STOCK_SIZE) {
                return false
            }
        }
        return true
    }
}
