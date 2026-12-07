package ai.openraphael

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Configurable local pagination. Callers must provide a stable, uniquely ordered list. */
object LocalPagination {
    const val DEFAULT_PAGE_SIZE = 26

    fun <T> page(items: List<T>, page: Int, pageSize: Int = DEFAULT_PAGE_SIZE): List<T> {
        require(page >= 1)
        require(pageSize in 1..200)
        val requestedCount = page.toLong() * pageSize.toLong()
        return items.take(requestedCount.coerceAtMost(items.size.toLong()).toInt())
    }

    fun <T> hasMore(items: List<T>, page: Int, pageSize: Int = DEFAULT_PAGE_SIZE): Boolean =
        items.size.toLong() > page.toLong() * pageSize.toLong()
}

/** Apply reversible UI state immediately; persist off the main thread and restore on failure. */
fun <T> CoroutineScope.runOptimisticMutation(
    previous: T,
    optimistic: T,
    updateUi: (T) -> Unit,
    persist: suspend () -> Unit,
    onSuccess: () -> Unit = {},
    onFailure: (Throwable) -> Unit
): Job {
    updateUi(optimistic)
    return launch {
        val result = runCatching { withContext(Dispatchers.IO) { persist() } }
        result.onSuccess { onSuccess() }
            .onFailure { error ->
                updateUi(previous)
                onFailure(error)
            }
    }
}
