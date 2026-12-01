package dev.supersudoku.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Malformed imports must fail with a typed, explainable error, never a raw index crash. */
class LoaderValidationTest {
    private fun puzzleJson(givens: String) = """
        {
          "meta": {"name": "t"},
          "grids": [{
            "id": "g", "name": "G", "variant": "classic", "x": 0, "y": 0,
            "size": 9, "givens": $givens
          }],
          "labels": []
        }
    """.trimIndent()

    @Test
    fun shortGivenEntryIsRejectedWithExplanation() {
        val e = assertFailsWith<IllegalArgumentException> {
            PuzzleLoader.load(puzzleJson("[[0,0]]"))
        }
        assertTrue(e.message!!.contains("given", ignoreCase = true), e.message!!)
    }

    @Test
    fun outOfRangeGivenValueIsRejected() {
        val e = assertFailsWith<IllegalArgumentException> {
            PuzzleLoader.load(puzzleJson("[[0,0,99]]"))
        }
        assertTrue(e.message!!.contains("value", ignoreCase = true), e.message!!)
    }

    @Test
    fun shortSolutionCellIsRejectedWithExplanation() {
        val e = assertFailsWith<IllegalArgumentException> {
            PuzzleLoader.loadSolution("""{"cells":[[3,4]]}""")
        }
        assertTrue(e.message!!.contains("solution", ignoreCase = true), e.message!!)
    }

    @Test
    fun shortStandaloneGivenIsRejected() {
        val e = assertFailsWith<IllegalArgumentException> {
            StandaloneLoader.load("""{"grids":[{"id":"g","givens":[[1,2]]}]}""")
        }
        assertTrue(e.message!!.contains("given", ignoreCase = true), e.message!!)
    }

    @Test
    fun validPuzzleStillLoads() {
        val p = PuzzleLoader.load(puzzleJson("[[1,2,3]]"))
        assertEquals(1, p.grids.size)
        assertEquals(3, p.grids[0].givens[Pos(1, 2)])
    }

    @Test
    fun givenOutsideItsGridIsRejected() {
        val e = assertFailsWith<IllegalArgumentException> {
            PuzzleLoader.load(puzzleJson("[[20,20,3]]"))
        }
        assertTrue(e.message!!.contains("outside", ignoreCase = true), e.message!!)
    }

    @Test
    fun negativeGridOriginIsRejected() {
        val json = """
            {
              "meta": {"name": "t"},
              "grids": [{
                "id": "g", "name": "G", "variant": "classic", "x": -1, "y": 0,
                "size": 9, "givens": []
              }],
              "labels": []
            }
        """.trimIndent()
        val e = assertFailsWith<IllegalArgumentException> { PuzzleLoader.load(json) }
        assertTrue(e.message!!.contains("non-negative", ignoreCase = true), e.message!!)
    }

    @Test
    fun duplicateGridIdsAreRejected() {
        val json = """
            {
              "meta": {"name": "t"},
              "grids": [
                {"id":"g","name":"G","variant":"classic","x":0,"y":0,"size":9,"givens":[]},
                {"id":"g","name":"G2","variant":"classic","x":9,"y":0,"size":9,"givens":[]}
              ],
              "labels": []
            }
        """.trimIndent()
        val e = assertFailsWith<IllegalArgumentException> { PuzzleLoader.load(json) }
        assertTrue(e.message!!.contains("duplicate", ignoreCase = true), e.message!!)
    }
}
