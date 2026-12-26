package cubecrafter.app.cubecrafterapi.scramble

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.web.util.UriComponentsBuilder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlin.test.assertEquals

/** Runs a real server, as MockMvc has none of Tomcat's limits. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LongUrlTests(
    @LocalServerPort private val port: Int,
    @Autowired private val scrambleService: ScrambleService,
) {
    /** Megaminx moves such as R++ take the most room in a URL, where each + becomes %2B. */
    @Test
    fun `the longest solution allowed fits in a URL`() {
        val scramble = scrambleService.generate(Puzzle.MEGAMINX, 1).single()
        val solution = "R++ R-- ".repeat(625)
        assertEquals(5000, solution.length)

        val url = UriComponentsBuilder.fromUriString("http://localhost:$port/v1/puzzles/minx/check")
            .queryParam("scramble", "{scramble}")
            .queryParam("solution", "{solution}")
            .encode()
            .buildAndExpand(scramble, solution)
            .toUri()
        val client = HttpClient.newHttpClient()
        val request = HttpRequest.newBuilder(url).build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        client.close()

        assertEquals(200, response.statusCode(), response.body())
        assertEquals("""{"puzzle":"minx","solved":false}""", response.body())
    }
}
