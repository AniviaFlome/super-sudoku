package dev.supersudoku.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * A "solution count" over a grid with contradictory givens must be zero.
 * The solver previously short-circuited on "no empty cell" and reported one
 * solution for any full grid, valid or not.
 */
class SolverConsistencyTest {
    @Test
    fun fullInvalidGridHasNoSolutions() {
        // Nine 5s in every row: filled, but not a legal Sudoku.
        val invalid = IntArray(81) { 5 }
        assertEquals(0, ClassicSolver.countSolutions(invalid.copyOf(), 2))
        assertFalse(ClassicSolver.solveInto(invalid.copyOf(), Random(1)))
    }

    @Test(timeout = 10_000)
    fun duplicateGivenWithEmptyCellsHasNoSolutions() {
        val g = IntArray(81)
        g[0] = 5
        g[1] = 5
        assertEquals(0, ClassicSolver.countSolutions(g.copyOf(), 2))
        assertFalse(ClassicSolver.solveInto(g.copyOf(), Random(2)))
    }

    @Test
    fun validPuzzleStillHasOneSolution() {        val puzzle = intArrayOf(
            5, 3, 0, 0, 7, 0, 0, 0, 0,
            6, 0, 0, 1, 9, 5, 0, 0, 0,
            0, 9, 8, 0, 0, 0, 0, 6, 0,
            8, 0, 0, 0, 6, 0, 0, 0, 3,
            4, 0, 0, 8, 0, 3, 0, 0, 1,
            7, 0, 0, 0, 2, 0, 0, 0, 6,
            0, 6, 0, 0, 0, 0, 2, 8, 0,
            0, 0, 0, 4, 1, 9, 0, 0, 5,
            0, 0, 0, 0, 8, 0, 0, 7, 9,
        )
        assertEquals(1, ClassicSolver.countSolutions(puzzle.copyOf(), 2))
        val solved = puzzle.copyOf()
        assertTrue(ClassicSolver.solveInto(solved, Random(3)))
        assertEquals(0, solved.count { it == 0 })
    }

    @Test
    fun superSolverRejectsOutOfRangeGivens() {
        val grid = GridDef("g", "G", Variant.CLASSIC, 0, 0, emptyMap())
        val solver = SuperSolver(listOf(grid))
        val dom = solver.initialDomains()
        kotlin.test.assertFailsWith<IllegalArgumentException> {
            solver.setGiven(dom, Pos(0, 0), 10)
        }
        kotlin.test.assertFailsWith<IllegalArgumentException> {
            solver.setGiven(dom, Pos(0, 0), 0)
        }
    }
}
