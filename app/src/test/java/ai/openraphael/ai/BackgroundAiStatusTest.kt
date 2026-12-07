package ai.openraphael.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundAiStatusTest {
    @Test
    fun onlyTerminalStatesAreMarkedTerminal() {
        assertFalse(BackgroundAiStatus.QUEUED.isTerminal)
        assertFalse(BackgroundAiStatus.RUNNING.isTerminal)
        assertTrue(BackgroundAiStatus.SUCCEEDED.isTerminal)
        assertTrue(BackgroundAiStatus.FAILED.isTerminal)
    }
}
