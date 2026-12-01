package dev.supersudoku.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BoardUndoTest {
    @Test
    fun undoRedoRoundTrip() {
        val b = PlayBoard(9, 9)
        b.setGiven(0, 0, 5)
        val undo = UndoStack(b)
        assertFalse(undo.canUndo())

        undo.checkpoint()
        b.enterDigit(1, 0, 3)
        assertEquals(3, b.get(1, 0))
        assertTrue(undo.canUndo())

        undo.checkpoint()
        b.toggleNote(2, 0, 7)
        assertTrue(b.hasNote(2, 0, 7))

        assertTrue(undo.undo())
        assertEquals(3, b.get(1, 0))
        assertFalse(b.hasNote(2, 0, 7))

        assertTrue(undo.undo())
        assertEquals(0, b.get(1, 0))
        assertFalse(undo.canUndo())

        assertTrue(undo.redo())
        assertEquals(3, b.get(1, 0))
        assertTrue(undo.redo())
        assertTrue(b.hasNote(2, 0, 7))
        assertFalse(undo.canRedo())
    }

    @Test
    fun enterDigitPreservesMarksAndEraseRevealsThem() {
        val b = PlayBoard(9, 9)
        b.toggleNote(4, 4, 2)
        b.toggleNote(4, 4, 5)
        // Entering a digit hides the cell's own marks behind the value
        // but keeps them, so erasing brings them back.
        b.enterDigit(4, 4, 2)
        assertTrue(b.hasNote(4, 4, 2))
        assertTrue(b.hasNote(4, 4, 5))
        b.enterDigit(4, 4, 0)
        assertTrue(b.hasNote(4, 4, 2))
        assertTrue(b.hasNote(4, 4, 5))
    }

    @Test
    fun givensAreImmutable() {
        val b = PlayBoard(9, 9)
        b.setGiven(0, 0, 5)
        assertFalse(b.enterDigit(0, 0, 1))
        assertFalse(b.toggleNote(0, 0, 1))
        assertEquals(5, b.get(0, 0))
    }

    @Test
    fun undoAndRedoStacksRespectTheCap() {
        val b = PlayBoard(9, 9)
        val undo = UndoStack(b, cap = 5)
        for (i in 0 until 10) {
            undo.checkpoint()
            b.enterDigit(0, 0, i % 9 + 1)
        }
        var undone = 0
        while (undo.undo()) undone++
        assertEquals(5, undone)
        var redone = 0
        while (undo.redo()) redone++
        assertEquals(5, redone)
    }
}
