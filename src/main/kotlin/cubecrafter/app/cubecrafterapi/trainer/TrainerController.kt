package cubecrafter.app.cubecrafterapi.trainer

import cubecrafter.app.cubecrafterapi.scramble.ImageLinks
import cubecrafter.app.cubecrafterapi.scramble.Puzzle
import cubecrafter.app.cubecrafterapi.scramble.imageLinks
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

private const val TRAINER_PATH = "/v1/trainer"

/** At 2 to 4 ms per scramble, 100 take less than half a second. */
private const val MAX_COUNT = 100

data class CaseResponse(val id: String, val name: String)

data class TrainerScramblesResponse(val set: String, val scrambles: List<TrainerScrambleResponse>)

data class TrainerScrambleResponse(val case: CaseResponse, val scramble: String, val images: ImageLinks)

@RestController
@RequestMapping(TRAINER_PATH)
@Tag(name = "Trainer", description = "3x3 scrambles that lead to a chosen PLL, OLL or F2L case")
class TrainerController(private val trainerService: TrainerService) {
    @GetMapping("/{set}", produces = [MediaType.APPLICATION_JSON_VALUE])
    @Operation(summary = "List the cases of an algorithm set")
    fun cases(
        @Parameter(description = "pll, oll or f2l", example = "pll") @PathVariable set: String,
    ): List<CaseResponse> {
        val responses = mutableListOf<CaseResponse>()
        for (case in findSet(set).cases) {
            responses.add(toResponse(case))
        }
        return responses
    }

    @GetMapping("/{set}/scrambles", produces = [MediaType.APPLICATION_JSON_VALUE])
    @Operation(
        summary = "Generate random scrambles that lead to a case",
        description = "The case is on the U face, with the solved part at the bottom, and an F2L pair belongs in the front right slot. " +
            "What the case leaves open is random: turns of the last layer, the PLL under an OLL case, the last layer above an F2L case.",
    )
    fun scrambles(
        @Parameter(description = "pll, oll or f2l", example = "pll") @PathVariable set: String,
        @Parameter(description = "The case's ID. Without it, each scramble leads to a random case.")
        @RequestParam(required = false) case: String?,
        @Parameter(description = "How many scrambles, 1 to 100") @RequestParam(defaultValue = "1") count: Int,
    ): ResponseEntity<TrainerScramblesResponse> {
        val algorithmSet = findSet(set)
        val algorithmCase = findCase(algorithmSet, case)
        if (count !in 1..MAX_COUNT) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "count must be between 1 and $MAX_COUNT")
        }

        val scrambles = mutableListOf<TrainerScrambleResponse>()
        for (generated in trainerService.generate(algorithmSet, algorithmCase, count)) {
            val images = imageLinks(Puzzle.THREE, generated.scramble)
            scrambles.add(TrainerScrambleResponse(toResponse(generated.case), generated.scramble, images))
        }
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(TrainerScramblesResponse(algorithmSet.id, scrambles))
    }

    private fun findSet(id: String): AlgorithmSet {
        val set = AlgorithmSet.fromId(id)
        if (set == null) {
            val supported = mutableListOf<String>()
            for (entry in AlgorithmSet.entries) {
                supported.add(entry.id)
            }
            throw ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Unknown algorithm set. The supported ones are ${supported.joinToString(", ")}.",
            )
        }
        return set
    }

    /** The case of [set] with this [id], or null if the client didn't ask for one. */
    private fun findCase(set: AlgorithmSet, id: String?): AlgorithmCase? {
        if (id == null) {
            return null
        }
        val case = set.findCase(id)
        if (case == null) {
            throw ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Unknown case. $TRAINER_PATH/${set.id} lists those of ${set.name}.",
            )
        }
        return case
    }

    private fun toResponse(case: AlgorithmCase): CaseResponse {
        return CaseResponse(case.id, case.name)
    }
}
