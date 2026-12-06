package ai.openraphael.voice

import org.junit.Assert.*
import org.junit.Test

class WakePhraseMatcherTest {
    @Test fun detectsBothWakePhrasesAndExtractsFollowingCommand() {
        assertEquals("remind me tomorrow", WakePhraseMatcher.extractCommand("Hey Raphael, remind me tomorrow"))
        assertEquals("open settings", WakePhraseMatcher.extractCommand("Raphael, wake up, open settings"))
    }

    @Test fun returnsEmptyCommandWhenOnlyWakePhraseIsSpoken() {
        assertEquals("", WakePhraseMatcher.extractCommand("Hey Raphael"))
    }

    @Test fun ignoresUnrelatedSpeech() {
        assertNull(WakePhraseMatcher.extractCommand("Please open the calendar"))
    }
}
