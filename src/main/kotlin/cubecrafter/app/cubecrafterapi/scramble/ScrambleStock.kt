package cubecrafter.app.cubecrafterapi.scramble

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.event.ContextClosedEvent
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import org.worldcubeassociation.tnoodle.scrambles.PuzzleRegistry
import java.security.SecureRandom
import java.util.Queue
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.LinkedBlockingQueue

/** How long to wait after an error, so that one that stays doesn't keep the CPU busy. */
private const val PAUSE_AFTER_ERROR_MS = 1000L

/**
 * Keeps [size] scrambles of every puzzle ready, as TNoodle takes up to 200 ms
 * for one. A thread makes them ahead of time and replaces those that are taken.
 * Each is what TNoodle's generateWcaScramble gave, and is handed out only once.
 */
@Component
class ScrambleStock(@Value("\${scrambles.stock-size}") private val size: Int) {
    private val log = LoggerFactory.getLogger(ScrambleStock::class.java)
    private val random = SecureRandom()

    /** By TNoodle's scrambler and not by event, because some events share one: 333 and 333oh, for example. */
    private val ready: Map<PuzzleRegistry, Queue<String>> = emptyQueues()

    /** One entry for each scramble that is still to be made. */
    private val missing = LinkedBlockingQueue<PuzzleRegistry>()

    private val thread = Thread(::makeMissing, "scramble-stock")

    /** Starts to fill the stock. Only once the server is ready, so that it doesn't start more slowly. */
    @EventListener(ApplicationReadyEvent::class)
    fun start() {
        // In rounds, so that every puzzle soon has a few.
        for (round in 1..size) {
            for (registry in ready.keys) {
                missing.add(registry)
            }
        }
        thread.isDaemon = true
        thread.start()
    }

    /** Stops when the shutdown begins. @PreDestroy would come only after the last requests, which need the CPU. */
    @EventListener(ContextClosedEvent::class)
    fun stop() {
        thread.interrupt()
    }

    /** Takes a scramble for [puzzle] out of the stock, or returns null if none is ready. */
    fun take(puzzle: Puzzle): String? {
        val scramble = ready.getValue(puzzle.registry).poll()
        if (scramble != null) {
            missing.add(puzzle.registry)
        }
        return scramble
    }

    /** How many scrambles for [puzzle] are ready. */
    internal fun available(puzzle: Puzzle): Int {
        return ready.getValue(puzzle.registry).size
    }

    private fun emptyQueues(): Map<PuzzleRegistry, Queue<String>> {
        val queues = mutableMapOf<PuzzleRegistry, Queue<String>>()
        for (puzzle in Puzzle.entries) {
            queues[puzzle.registry] = ConcurrentLinkedQueue()
        }
        return queues
    }

    /** What the thread does: makes the missing scrambles, and waits for more to be missing. */
    private fun makeMissing() {
        var wasFull = false
        try {
            while (true) {
                val registry = missing.take()
                try {
                    val scramble = registry.scrambler.generateWcaScramble(random)
                    ready.getValue(registry).add(scramble)
                } catch (e: Throwable) {
                    // Errors too: one that ended this thread would leave every puzzle without a stock.
                    log.error("Could not make a {} scramble for the stock", registry, e)
                    missing.add(registry)
                    Thread.sleep(PAUSE_AFTER_ERROR_MS)
                }

                if (!wasFull && missing.isEmpty()) {
                    log.info("The stock is full: {} scrambles for each of {} scramblers", size, ready.size)
                    wasFull = true
                }
            }
        } catch (e: InterruptedException) {
            // The server is stopping.
        }
    }
}
