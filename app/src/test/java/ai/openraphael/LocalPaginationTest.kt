package ai.openraphael

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalPaginationTest {
    @Test
    fun defaultPageSizeIsTwentySix() {
        val records = (1..80).toList()
        assertEquals(26, LocalPagination.page(records, 1).size)
        assertEquals(52, LocalPagination.page(records, 2).size)
        assertEquals(records.take(26), LocalPagination.page(records, 2).take(26))
    }

    @Test
    fun loadMoreAppearsOnlyWhenRecordsRemain() {
        val records = (1..52).toList()
        assertTrue(LocalPagination.hasMore(records, 1))
        assertFalse(LocalPagination.hasMore(records, 2))
    }

    @Test
    fun veryLargePageNumbersDoNotOverflow() {
        val records = (1..30).toList()
        assertEquals(records, LocalPagination.page(records, Int.MAX_VALUE))
        assertFalse(LocalPagination.hasMore(records, Int.MAX_VALUE))
    }

    @Test
    fun pageSizeCanBeConfigured() {
        val records = (1..30).toList()
        assertEquals(10, LocalPagination.page(records, 1, 10).size)
        assertEquals(20, LocalPagination.page(records, 2, 10).size)
    }
}
