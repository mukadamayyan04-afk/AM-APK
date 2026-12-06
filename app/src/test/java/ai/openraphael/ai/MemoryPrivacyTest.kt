package ai.openraphael.ai

import org.junit.Assert.*
import org.junit.Test

class MemoryPrivacyTest {
    @Test fun memoryCodecRoundTripsEntries() {
        val entries = listOf(
            MemoryEntry("id-1", MemoryCategory.PROJECT, "OpenRaphael", "Android-first assistant", 100L, 200L),
            MemoryEntry("id-2", MemoryCategory.TASK, "Test", "Verify memory deletion", 300L, 400L)
        )
        assertEquals(entries, MemoryCodec.decode(MemoryCodec.encode(entries)))
    }

    @Test fun memoryCodecBoundsStoredRecords() {
        val entries = (1..510).map {
            MemoryEntry("id-$it", MemoryCategory.NOTE, "Title $it", "Content $it", it.toLong(), it.toLong())
        }
        val decoded = MemoryCodec.decode(MemoryCodec.encode(entries))
        assertEquals(500, decoded.size)
        assertEquals("id-11", decoded.first().id)
        assertEquals("id-510", decoded.last().id)
    }

    @Test fun blocksCredentialPatternsAndSensitiveIdentifiers() {
        assertTrue(SensitiveContentGuard.containsLikelySensitiveData("api_key: sk-example-secret-value"))
        assertTrue(SensitiveContentGuard.containsLikelySensitiveData("Authorization: Bearer abcdefghijklmnop"))
        assertTrue(SensitiveContentGuard.containsLikelySensitiveData("Contact me at person@example.com"))
        assertTrue(SensitiveContentGuard.containsLikelySensitiveData("Card 4111 1111 1111 1111"))
        assertFalse(SensitiveContentGuard.containsLikelySensitiveData("Raphael is an Android project"))
    }

    @Test fun emptySearchReturnsNoContextAndRelevantSearchIsBounded() {
        val entries = (1..8).map {
            MemoryEntry("id-$it", MemoryCategory.PROJECT, "Raphael task $it", "Android assistant milestone", 1, 1)
        }
        assertEquals("", ConversationContextBuilder.memoryNotes(entries, "unrelated query"))
        val notes = ConversationContextBuilder.memoryNotes(entries, "Raphael Android", 3)
        assertEquals(3, notes.lines().size)
    }
}
