package cubecrafter.app.cubecrafterapi.trainer

/** A case to recognise and solve. [algorithm] is one way to solve it, in TNoodle's notation: M is written Lw L'. */
data class AlgorithmCase(val id: String, val name: String, val algorithm: String)

/**
 * The 3x3 algorithm sets to practise. The last layer is on U, and an F2L pair
 * belongs in the front right slot.
 *
 * Names and numbers are those of SpeedCubeDB (https://speedcubedb.com/a/3x3).
 * The Speedsolving wiki has the same ones, except that it counts the solved
 * pair as F2L 37, so that its 38 to 42 are 37 to 41 here. Tests prove that the
 * cases are complete and all different, but they can't notice a wrong name.
 */
enum class AlgorithmSet(val cases: List<AlgorithmCase>) {
    PLL(PLL_CASES),
    OLL(OLL_CASES),
    F2L(F2L_CASES),
    ;

    /** Used in URLs. */
    val id: String = name.lowercase()

    fun findCase(id: String): AlgorithmCase? {
        for (case in cases) {
            if (case.id.equals(id, ignoreCase = true)) {
                return case
            }
        }
        return null
    }

    companion object {
        fun fromId(id: String): AlgorithmSet? {
            for (set in entries) {
                if (set.id.equals(id, ignoreCase = true)) {
                    return set
                }
            }
            return null
        }
    }
}

private fun pll(letter: String, algorithm: String) = AlgorithmCase(letter, "$letter perm", algorithm)

private fun oll(number: Int, algorithm: String) = AlgorithmCase("$number", "OLL $number", algorithm)

private fun f2l(number: Int, algorithm: String) = AlgorithmCase("$number", "F2L $number", algorithm)

private val PLL_CASES = listOf(
    pll("Aa", "R' D R U' R' D' R U' R' D R U2 R' D' R"),
    pll("Ab", "R' B' R U' R D R' U R D' R2 B R"),
    pll("E", "R2 U F' R' U R U' R' U R U' R' U R U' F U' R2"),
    pll("F", "R' U R U' R2 F' U' F U R F R' F' R2"),
    pll("Ga", "R2 U R' U R' U' R U' R2 D U' R' U R D'"),
    pll("Gb", "D R' U' R U D' R2 U R' U R U' R U' R2"),
    pll("Gc", "R2 U' R U' R U R' U R2 D' U R U' R' D"),
    pll("Gd", "R U R' U' D R2 U' R U' R' U R' U R2 D'"),
    pll("H", "R2 F2 B2 L2 D' R2 F2 B2 L2"),
    pll("Ja", "L' U' L F L' U' L U L F' L2 U L"),
    pll("Jb", "R U R' F' R U R' U' R' F R2 U' R'"),
    pll("Na", "R U R' U R U R' F' R U R' U' R' F R2 U' R' U2 R U' R'"),
    pll("Nb", "R' U R U' R' F' U' F R U R' F R' F' R U' R"),
    pll("Ra", "L U2 L' U2 L F' L' U' L U L F L2"),
    pll("Rb", "R' U2 R U2 R' F R U R' U' R' F' R2"),
    pll("T", "R U R' U' R' F R2 U' R' U' R U R' F'"),
    pll("Ua", "R U R' U R' U' R2 U' R' U R' U R"),
    pll("Ub", "R' U R' U' R' U' R' U R U R2"),
    pll("V", "R' U R' U' R D' R' D R' U D' R2 U' R2 D R2"),
    pll("Y", "F R U' R' U' R U R' F' R U R' U' R' F R F'"),
    pll("Z", "R' U' R U' R U R U' R' U R U R2 U' R'"),
)

private val OLL_CASES = listOf(
    oll(1, "R U2 R2 F R F' U2 R' F R F'"),
    oll(2, "F R U R' U' F' Fw R U R' U' Fw'"),
    oll(3, "R' F2 R2 U2 R' F R U2 R2 F2 R"),
    oll(4, "R' F2 R2 U2 R' F' R U2 R2 F2 R"),
    oll(5, "Rw' U2 R U R' U Rw"),
    oll(6, "F U' R2 D R' U' R D' R2 U F'"),
    oll(7, "L' U2 L U2 L F' L' F"),
    oll(8, "R U2 R' U2 R' F R F'"),
    oll(9, "R U R' U' R' F R2 U R' U' F'"),
    oll(10, "R U R' U R' F R F' R U2 R'"),
    oll(11, "Rw U R' U R' F R F' R U2 Rw'"),
    oll(12, "F R U R' U' F' U F R U R' U' F'"),
    oll(13, "F U R U2 R' U' R U R' F'"),
    oll(14, "R' F R U R' F' R F U' F'"),
    oll(15, "Rw' U' Rw R' U' R U Rw' U Rw"),
    oll(16, "Rw U Rw' R U R' U' Rw U' Rw'"),
    oll(17, "R U R' U R' F R F' U2 R' F R F'"),
    oll(18, "R U R2 F' U' F U R U2 R' F R F'"),
    oll(19, "R' U2 F R U R' U' F2 U2 F R"),
    oll(20, "Rw U R' U' Lw2 L2 U R U' R' U' Lw' L"),
    oll(21, "R U R' U R U' R' U R U2 R'"),
    oll(22, "R U2 R2 U' R2 U' R2 U2 R"),
    oll(23, "R2 D R' U2 R D' R' U2 R'"),
    oll(24, "Rw U R' U' Rw' F R F'"),
    oll(25, "R U2 R D R' U2 R D' R2"),
    oll(26, "R' U' R U' R' U2 R"),
    oll(27, "R U R' U R U2 R'"),
    oll(28, "Rw U R' U' Rw' R U R U' R'"),
    oll(29, "R U R' U' R U' R' F' U' F R U R'"),
    oll(30, "F U R U2 R' U' R U2 R' U' F'"),
    oll(31, "R' U' F U R U' R' F' R"),
    oll(32, "R U B' U' R' U R B R'"),
    oll(33, "R U R' U' R' F R F'"),
    oll(34, "R U R2 U' R' F R U R U' F'"),
    oll(35, "R U2 R2 F R F' R U2 R'"),
    oll(36, "R U R' U' F' U2 F U R U R'"),
    oll(37, "F R' F' R U R U' R'"),
    oll(38, "R U R' U R U' R' U' R' F R F'"),
    oll(39, "L F' L' U' L U F U' L'"),
    oll(40, "R' F R U R' U' F' U R"),
    oll(41, "R U R' U R U2 R' F R U R' U' F'"),
    oll(42, "R' U' R U' R' U2 R F R U R' U' F'"),
    oll(43, "B' U' R' U R B"),
    oll(44, "F U R U' R' F'"),
    oll(45, "F R U R' U' F'"),
    oll(46, "R' U' R' F R F' U R"),
    oll(47, "F' L' U' L U L' U' L U F"),
    oll(48, "F R U R' U' R U R' U' F'"),
    oll(49, "R B' R2 F R2 B R2 F' R"),
    oll(50, "R' F R2 B' R2 F' R2 B R'"),
    oll(51, "F U R U' R' U R U' R' F'"),
    oll(52, "R U R' U R U' B U' B' R'"),
    oll(53, "Rw' U' R U' R' U R U' R' U2 Rw"),
    oll(54, "Rw U R' U R U' R' U R U2 Rw'"),
    oll(55, "R U2 R2 U' R U' R' U2 F R F'"),
    oll(56, "Rw U Rw' U R U' R' U R U' R' Rw U' Rw'"),
    oll(57, "R U R' U' R' Rw U R U' Rw'"),
)

private val F2L_CASES = listOf(
    f2l(1, "U R U' R'"),
    f2l(2, "F R' F' R"),
    f2l(3, "F' U' F"),
    f2l(4, "R U R'"),
    f2l(5, "U' R U R' U2 R U' R'"),
    f2l(6, "U' Rw U' R' U R U Rw'"),
    f2l(7, "U' R U2 R' U' R U2 R'"),
    f2l(8, "U R' F R F' R' F R F' R U' R'"),
    f2l(9, "U' R U' R' U F' U' F"),
    f2l(10, "U' R U R' U R U R'"),
    f2l(11, "U' R U2 R' U F' U' F"),
    f2l(12, "R U' R' U R U' R' U2 R U' R'"),
    f2l(13, "R U' R' U R' F R F' R U' R'"),
    f2l(14, "U' R U' R' U R U R'"),
    f2l(15, "R U R' U2 R U' R' U R U' R'"),
    f2l(16, "R U' R' U2 F' U' F"),
    f2l(17, "R U2 R' U' R U R'"),
    f2l(18, "F' U2 F U F' U' F"),
    f2l(19, "U R U2 R' U R U' R'"),
    f2l(20, "U' R U' R2 F R F' R U' R'"),
    f2l(21, "U2 R U R' U R U' R'"),
    f2l(22, "F' L' U2 L F"),
    f2l(23, "U R U' R' U' R U' R' U R U' R'"),
    f2l(24, "F U R U' R' F' R U' R'"),
    f2l(25, "U' R' F R F' R U R'"),
    f2l(26, "U R U' R' F R' F' R"),
    f2l(27, "R U' R' U R U' R'"),
    f2l(28, "R U R' U' F R' F' R"),
    f2l(29, "R' F R F' U R U' R'"),
    f2l(30, "R U R' U' R U R'"),
    f2l(31, "U' R' F R F' R U' R'"),
    f2l(32, "U R U' R' U R U' R' U R U' R'"),
    f2l(33, "U' R U' R' U2 R U' R'"),
    f2l(34, "U R U R' U2 R U R'"),
    f2l(35, "U' R U R' U F' U' F"),
    f2l(36, "U F' U' F U' R U R'"),
    f2l(37, "R2 U2 F R2 F' U2 R' U R'"),
    f2l(38, "R U' R' U' R U R' U2 R U' R'"),
    f2l(39, "R U' R' U R U2 R' U R U' R'"),
    f2l(40, "F' L' U2 L F R U R'"),
    f2l(41, "R U' R' F' L' U2 L F"),
)
