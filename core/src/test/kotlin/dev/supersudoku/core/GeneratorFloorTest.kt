package dev.supersudoku.core

import kotlin.test.Test
import kotlin.test.assertEquals

/** The per-grid safety floor must never exceed the givens that actually exist. */
class GeneratorFloorTest {
    @Test
    fun floorIsCappedByAvailableGivens() {
        assertEquals(6, perGridFloor(givenCount = 10, fraction = 0.4))
        assertEquals(4, perGridFloor(givenCount = 5, fraction = 0.4))
        assertEquals(0, perGridFloor(givenCount = 1, fraction = 0.4))
        assertEquals(0, perGridFloor(givenCount = 0, fraction = 0.4))
    }

    @Test
    fun floorLeavesRoomForAtLeastOneRemoval() {
        for (n in 1..40) {
            val floor = perGridFloor(n, 0.4)
            assertEquals(true, floor <= n, "floor $floor exceeds givens $n")
            if (n > 1) assertEquals(true, floor <= n - 1, "floor $floor leaves no removal room at $n")
        }
    }
}
