package dev.supersudoku.app

import android.app.Application
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.supersudoku.app.state.PuzzleSource
import dev.supersudoku.app.state.StandaloneViewModel
import dev.supersudoku.app.state.SuperViewModel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A missing/corrupt file must become a visible error state, not a permanent
 * spinner or an uninitialized-board crash.
 */
@RunWith(AndroidJUnit4::class)
class LoadFailureTest {
    private fun awaitMessage(block: () -> String?): String {
        val deadline = SystemClock.uptimeMillis() + 5_000
        while (SystemClock.uptimeMillis() < deadline) {
            block()?.let { return it }
            SystemClock.sleep(25)
        }
        throw AssertionError("load error was never reported")
    }

    @Test
    fun missingStandaloneGameDoesNotBecomeReady() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = StandaloneViewModel(app)
        vm.ensureGame("vdefinitely-missing")
        awaitMessage { vm.loadError }
        assertFalse(vm.ready)
    }

    @Test
    fun missingCustomPuzzleReportsError() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = SuperViewModel(app)
        vm.ensureLoaded(PuzzleSource.Custom("definitely-missing"))
        awaitMessage { vm.loadError }
        assertNull(vm.puzzle.value)
    }
}
