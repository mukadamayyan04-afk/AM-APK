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

    @Test fun memoryEntriesCanBeEditedAndDeleted() {
        val original = MemoryEntry("id-1", MemoryCategory.PROJECT, "Old title", "Old content", 10L, 10L)
        val updated = MemoryCollection.update(listOf(original), "id-1", MemoryCategory.TASK, "New title", "New content", 20L)
        assertEquals("New title", updated.single().title)
        assertEquals(MemoryCategory.TASK, updated.single().category)
        assertEquals(20L, updated.single().updatedAt)
        assertTrue(MemoryCollection.delete(updated, "id-1").isEmpty())
    }

    @Test fun historyRequiresOptInAndRejectsSensitiveSnapshots() {
        val safe = listOf(ChatMessage("user", "Build my Android app"))
        val sensitive = listOf(ChatMessage("user", "api_key: sk-example-secret-value"))
        assertFalse(ConversationHistoryPolicy.shouldPersist(false, safe))
        assertTrue(ConversationHistoryPolicy.shouldPersist(true, safe))
        assertFalse(ConversationHistoryPolicy.shouldPersist(true, sensitive))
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
