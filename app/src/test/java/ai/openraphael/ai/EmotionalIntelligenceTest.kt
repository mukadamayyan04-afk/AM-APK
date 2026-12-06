package ai.openraphael.ai

import org.junit.Assert.*
import org.junit.Test

class EmotionalIntelligenceTest {
    private val engine = EmotionalIntelligenceEngine()

    @Test fun recognizesFrustrationAsTentativeSignal() {
        val result = engine.assess("This is not working again and it is frustrating.")
        assertEquals(EmotionSignal.FRUSTRATION, result.context.emotion)
        assertEquals(SentimentSignal.NEGATIVE, result.context.sentiment)
        assertTrue(result.context.confidence in 0f..1f)
        assertTrue(result.responseStyle.contains("calm"))
    }

    @Test fun recognizesConfusionAndAdaptsExplanationStyle() {
        val result = engine.assess("I don't understand, explain again please.")
        assertEquals(EmotionSignal.CONFUSION, result.context.emotion)
        assertTrue(result.responseStyle.contains("plain language"))
    }

    @Test fun tracksContextAcrossTurnsWithoutClaimingCertainty() {
        val first = engine.assess("I am worried about this.")
        val second = engine.assess("Thanks, that helped.", first.context)
        assertEquals(1, first.context.turnCount)
        assertEquals(2, second.context.turnCount)
        assertTrue(engine.systemContext(second).contains("uncertain text-based estimates"))
        assertTrue(engine.systemContext(second).contains("Do not claim consciousness"))
    }

    @Test fun humorIsOptionalAndOnlyForPositiveLowStakesCue() {
        assertTrue(engine.assess("Great, thanks!").mayUseLightHumor)
        assertFalse(engine.assess("I am overwhelmed and worried.").mayUseLightHumor)
        assertFalse(engine.assess("Please explain this API contract.").mayUseLightHumor)
    }

    @Test fun recentContextKeepsOrderAndIsBounded() {
        val messages = (1..60).map { ChatMessage(if (it % 2 == 0) "assistant" else "user", "turn-$it") }
        val recent = ConversationContextBuilder.recent(messages, 12)
        assertEquals(12, recent.size)
        assertEquals("turn-49", recent.first().content)
        assertEquals("turn-60", recent.last().content)
    }

    @Test fun memoryRetrievalOnlyReturnsRelevantApprovedEntries() {
        val entries = listOf(
            MemoryEntry("1", MemoryCategory.PROJECT, "Raphael app", "Android assistant build", 1, 1),
            MemoryEntry("2", MemoryCategory.PREFERENCE, "Food", "Likes mangoes", 1, 1)
        )
        val notes = ConversationContextBuilder.memoryNotes(entries, "How is the Raphael Android app?")
        assertTrue(notes.contains("Raphael app"))
        assertFalse(notes.contains("mangoes"))
    }
}
