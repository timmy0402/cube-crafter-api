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
            AlgorithmSet.PLL.cases.map { it.id },
        )
        assertEquals((1..57).map { "$it" }, AlgorithmSet.OLL.cases.map { it.id })
        assertEquals((1..41).map { "$it" }, AlgorithmSet.F2L.cases.map { it.id })
    }

    /** The scrambler relies on it: another orientation would show the case on another face. */
    @ParameterizedTest
    @EnumSource(AlgorithmSet::class)
    fun `no algorithm leaves the cube turned as a whole`(set: AlgorithmSet) {
        for (case in set.cases) assertTrue(stateAfter(case.algorithm).isNormalized, case.name)
    }

    /** With the solved last layer they make up all of its 4! · 4! / 2 permutations, so none is missing or there twice. */
    @Test
    fun `PLL cases are all the ways to permute the last layer`() {
        val states = AlgorithmSet.PLL.cases.map { case ->
            val state = stateAfter(undo(case.algorithm))
            assertTrue(state.isF2lSolved() && state.isLastLayerOriented(), case.name)
            // A turn of the last layer before the algorithm, and one after it.
            AUF.flatMap { after -> stateAfter("$after ${undo(case.algorithm)}").anyAuf { toFaceCube() } }.toSet()
        }

        assertAllDifferent(states, solved = stateAfter("").anyAuf { toFaceCube() }, total = 288)
    }

    /** With the solved one they make up all 3³ · 2³ orientations of the last layer. */
    @Test
    fun `OLL cases are all the ways to orient the last layer`() {
        val states = AlgorithmSet.OLL.cases.map { case ->
            val state = stateAfter(undo(case.algorithm))
            assertTrue(state.isF2lSolved(), case.name)
            state.anyAuf { orientation() }
        }

        assertAllDifferent(states, solved = setOf(stateAfter("").orientation()), total = 216)
    }

    /** With the solved one they make up all (5 · 3) · (5 · 2) ways to place a corner and an edge in the last layer or the slot. */
    @Test
    fun `F2L cases are all the ways to place the pair`() {
        val states = AlgorithmSet.F2L.cases.map { case ->
            val state = stateAfter(undo(case.algorithm))
            assertTrue(state.isF2lSolved(exceptSlot = true), case.name)
            assertFalse(state.isF2lSolved(), case.name)
            state.anyAuf { pair() }
        }

        assertAllDifferent(states, solved = setOf(stateAfter("").pair()), total = 150)
    }

    private fun assertAllDifferent(cases: List<Set<String>>, solved: Set<String>, total: Int) {
        val all = cases.flatten() + solved
        assertEquals(total, all.size)
        assertEquals(total, all.toSet().size)
    }
}
