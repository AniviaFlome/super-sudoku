package dev.supersudoku.core

import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Negative Kropki ("no dot means not consecutive") belongs to one 9x9 grid.
 * Two neighbouring grids that both contain dots must not constrain each
 * other's boundary cells.
 */
class NegativeKropkiScopeTest {
    private fun dottedGrid(id: String, x: Int): GridDef = GridDef(
        id = id,
        name = id,
        variant = Variant.KROPKI,
        x = x,
        y = 0,
        givens = emptyMap(),
        dots = listOf(Pos(x, 0) to Pos(x, 1)),
    )

    @Test
    fun boundaryCellsOfDifferentGridsAreNotConstrained() {
        val grids = listOf(dottedGrid("left", 0), dottedGrid("right", 9))
        val solver = SuperSolver(grids, negativeKropki = true)
        val dom = solver.initialDomains()
        // Consecutive digits on either side of the shared edge: legal,
        // because no single grid owns both cells.
        solver.setGiven(dom, Pos(8, 0), 1)
        solver.setGiven(dom, Pos(9, 0), 2)
        assertTrue(solver.propagate(dom), "boundary cells were treated as same-grid neighbours")
    }
}
