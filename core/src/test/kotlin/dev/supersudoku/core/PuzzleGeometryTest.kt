package dev.supersudoku.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Coordinate contract: board extents must cover absolute cell positions. */
class PuzzleGeometryTest {
    @Test
    fun emptySuperPuzzleHasAUsableBoardSize() {
        val empty = SuperPuzzle(emptyList(), emptyList())
        assertEquals(9 to 9, empty.boardSize())
        assertSame(empty, empty.normalized())
    }

    @Test
    fun offsetPuzzleBoardCoversEveryGiven() {
        val grid = GridDef(
            id = "offset",
            name = "Offset",
            variant = Variant.CLASSIC,
            x = 6,
            y = 6,
            givens = mapOf(Pos(6, 6) to 1, Pos(14, 14) to 2),
        )
        val puzzle = SuperPuzzle(listOf(grid), emptyList())
        val (w, h) = puzzle.boardSize()
        assertEquals(15 to 15, w to h)
        val board = PlayBoard(w, h)
        for ((p, v) in grid.givens) {
            assertTrue(board.inBounds(p.x, p.y), "$p outside ${w}x$h board")
            board.setGiven(p.x, p.y, v)
            assertEquals(v, board.get(p))
        }
    }

    @Test
    fun shiftedGridsKeepTheirAbsolutePositions() {
        val a = GridDef("a", "A", Variant.CLASSIC, 0, 0, emptyMap())
        val b = GridDef("b", "B", Variant.CLASSIC, 12, 12, emptyMap())
        val puzzle = SuperPuzzle(listOf(a, b), emptyList())
        val (w, h) = puzzle.boardSize()
        assertEquals(21 to 21, w to h)
        assertTrue(PlayBoard(w, h).inBounds(20, 20))
    }
}
