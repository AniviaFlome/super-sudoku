package dev.supersudoku.app.state

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreIdsTest {
    @Test
    fun acceptsGeneratedIds() {
        assertTrue(StoreIds.isValid("m8f14e45f-ceea-467f-a8b1-2e3d4c5b6a7d"))
        assertTrue(StoreIds.isValid("v8f14e45f-ceea-467f-a8b1-2e3d4c5b6a7d"))
        assertTrue(StoreIds.isValid("my-puzzle-2"))
        assertTrue(StoreIds.isValid("p123"))
    }

    @Test
    fun rejectsTraversalAndSeparators() {
        assertFalse(StoreIds.isValid(".."))
        assertFalse(StoreIds.isValid("../secret"))
        assertFalse(StoreIds.isValid("a/b"))
        assertFalse(StoreIds.isValid("a\\b"))
        assertFalse(StoreIds.isValid(""))
        assertFalse(StoreIds.isValid("with space"))
        assertFalse(StoreIds.isValid("puzzle.json"))
    }
}
