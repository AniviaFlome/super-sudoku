package dev.supersudoku.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.After
import org.junit.Rule

/**
 * Shared helpers for all e2e suites.
 *
 * Conventions: production code exposes stable testTags for canvases,
 * keypad keys and nav entry points (see Home/SuperScreen/SingleBoard/
 * Keypad/CustomPlay). Everything else is matched by visible text so the
 * tests break when user-facing copy changes.
 */
open class E2eHelpers {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @After
    fun settleBeforeTeardown() {
        compose.waitForIdle()
    }

    fun waitForTag(tag: String, timeoutMs: Long = 15_000) {
        compose.waitUntil(timeoutMillis = timeoutMs) {
            compose.onAllNodesWithTag(tag, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.waitForIdle()
    }

    fun waitForText(text: String, substring: Boolean = false, timeoutMs: Long = 15_000) {
        compose.waitUntil(timeoutMillis = timeoutMs) {
            compose.onAllNodesWithText(text, substring = substring, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.waitForIdle()
    }

    fun waitUntilTextGone(text: String, substring: Boolean = false, timeoutMs: Long = 15_000) {
        compose.waitUntil(timeoutMillis = timeoutMs) {
            compose.onAllNodesWithText(text, substring = substring, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isEmpty()
        }
        compose.waitForIdle()
    }

    /** Home -> Super maps library. */
    fun openSuperMaps() {
        waitForTag("homeSuper")
        compose.onNodeWithTag("homeSuper").performClick()
        waitForText("Super maps")
        waitForText("Original", substring = true)
    }

    /** Home -> Super maps -> Original puzzle overview board. */
    fun openSuperOriginal() {
        openSuperMaps()
        waitForText("Original", substring = true)
        compose.onNodeWithText("Original", substring = true, useUnmergedTree = true)
            .performClick()
        waitForTag("overviewBoard")
    }

    /** Home -> Variants list. */
    fun openVariants() {
        waitForTag("homeVariants")
        compose.onNodeWithTag("homeVariants").performClick()
        waitForText("Variants")
        waitForText("Each variant as its own", substring = true)
        waitUntilTextGone("Loading levels", substring = true)
        waitForText("Sudoku", substring = true)
    }

    /** Home -> Normal Sudoku library. */
    fun openNormal() {
        waitForTag("homeNormal")
        compose.onNodeWithTag("homeNormal").performClick()
        waitForText("Normal Sudoku")
        waitForText("Classic generated puzzles", substring = true)
        waitForText("New", substring = true)
    }

    /** Home -> How to play. */
    fun openRules() {
        waitForTag("homeRules")
        compose.onNodeWithTag("homeRules").performClick()
        waitForText("How to play")
    }

    /** Home -> Variants -> first variant's games library (waits until Original + New render). */
    fun openFirstVariantGames(timeoutMs: Long = 20_000) {
        openVariants()
        compose.onAllNodesWithText("Sudoku", substring = true, useUnmergedTree = true)[0]
            .performClick()
        waitForText("Original", substring = true, timeoutMs = timeoutMs)
        waitForText("New", substring = true, timeoutMs = timeoutMs)
    }

    /** Home -> Variants -> first variant -> Original 9x9 board. */
    fun openStandaloneOriginal() {
        openFirstVariantGames()
        compose.onNodeWithText("Original", substring = true, useUnmergedTree = true)
            .performClick()
        waitForTag("singleBoard", timeoutMs = 20_000)
    }
}
