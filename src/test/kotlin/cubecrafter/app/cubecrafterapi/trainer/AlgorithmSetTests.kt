package cubecrafter.app.cubecrafterapi.trainer

import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Proves the cases rather than trusting them. Only their names and numbers can't be proven, see [AlgorithmSet]. */
class AlgorithmSetTests {
    @Test
    fun `cases have the usual letters and numbers`() {
        assertEquals(
            listOf("Aa", "Ab", "E", "F", "Ga", "Gb", "Gc", "Gd", "H", "Ja", "Jb", "Na", "Nb", "Ra", "Rb", "T", "Ua", "Ub", "V", "Y", "Z"),
            idsOf(AlgorithmSet.PLL),
        )
        assertEquals(numbersTo(57), idsOf(AlgorithmSet.OLL))
        assertEquals(numbersTo(41), idsOf(AlgorithmSet.F2L))
    }

    /** The scrambler relies on it: another orientation would show the case on another face. */
    @ParameterizedTest
    @EnumSource(AlgorithmSet::class)
    fun `no algorithm leaves the cube turned as a whole`(set: AlgorithmSet) {
        for (case in set.cases) {
            assertTrue(stateAfter(case.algorithm).isNormalized, case.name)
        }
    }

    /** With the solved last layer they make up all of its 4! · 4! / 2 permutations, so none is missing or there twice. */
    @Test
    fun `PLL cases are all the ways to permute the last layer`() {
        val cases = mutableListOf<Set<String>>()
        for (case in AlgorithmSet.PLL.cases) {
            val undone = undo(case.algorithm)
            val state = stateAfter(undone)
            assertTrue(state.isF2lSolved(), case.name)
            assertTrue(state.isLastLayerOriented(), case.name)

            // A turn of the last layer before the case, and one after it.
            val permutations = mutableSetOf<String>()
            for (before in AUF) {
                for (after in AUF) {
                    permutations.add(stateAfter("$before $undone $after").toFaceCube())
                }
            }
            cases.add(permutations)
        }

        val solved = mutableSetOf<String>()
        for (turn in AUF) {
            solved.add(stateAfter(turn).toFaceCube())
        }
        assertAllDifferent(cases, solved, total = 288)
    }

    /** With the solved one they make up all 3³ · 2³ orientations of the last layer. */
    @Test
    fun `OLL cases are all the ways to orient the last layer`() {
        val cases = mutableListOf<Set<String>>()
        for (case in AlgorithmSet.OLL.cases) {
            val state = stateAfter(undo(case.algorithm))
            assertTrue(state.isF2lSolved(), case.name)

            val orientations = mutableSetOf<String>()
            for (turn in AUF) {
                orientations.add(state.after(turn).orientation())
            }
            cases.add(orientations)
        }

        val solved = setOf(stateAfter("").orientation())
        assertAllDifferent(cases, solved, total = 216)
    }

    /** With the solved one they make up all (5 · 3) · (5 · 2) ways to place a corner and an edge in the last layer or the slot. */
    @Test
    fun `F2L cases are all the ways to place the pair`() {
        val cases = mutableListOf<Set<String>>()
        for (case in AlgorithmSet.F2L.cases) {
            val state = stateAfter(undo(case.algorithm))
            assertTrue(state.isF2lSolved(exceptSlot = true), case.name)
            assertFalse(state.isF2lSolved(), case.name)

            val places = mutableSetOf<String>()
            for (turn in AUF) {
                places.add(state.after(turn).pair())
            }
            cases.add(places)
        }

        val solved = setOf(stateAfter("").pair())
        assertAllDifferent(cases, solved, total = 150)
    }

    /** Whether the states of all [cases] and the [solved] ones are [total] in number, with none there twice. */
    private fun assertAllDifferent(cases: List<Set<String>>, solved: Set<String>, total: Int) {
        val all = mutableListOf<String>()
        for (states in cases) {
            all.addAll(states)
        }
        all.addAll(solved)

        assertEquals(total, all.size)
        assertEquals(total, all.toSet().size)
    }

    private fun idsOf(set: AlgorithmSet): List<String> {
        val ids = mutableListOf<String>()
        for (case in set.cases) {
            ids.add(case.id)
        }
        return ids
    }

    private fun numbersTo(last: Int): List<String> {
        val numbers = mutableListOf<String>()
        for (number in 1..last) {
            numbers.add(number.toString())
        }
        return numbers
    }
}
