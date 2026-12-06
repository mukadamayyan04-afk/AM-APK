package ai.openraphael

/**
 * Provider-neutral contract between the Android application and the Raphael backend.
 *
 * This is an interface and DTO boundary only. No fake network implementation is supplied:
 * the concrete HTTPS transport and server endpoints are implemented in the backend stage.
 */
data class BackendHealth(
    val status: String,
    val serviceVersion: String? = null
)

sealed interface BackendResult<out T> {
    data class Success<T>(val value: T, val requestId: String? = null) : BackendResult<T>
    data class Failure(
        val error: RaphaelError,
        val requestId: String? = null,
        val httpStatus: Int? = null
    ) : BackendResult<Nothing>
}

interface RaphaelBackend {
    suspend fun checkHealth(): BackendResult<BackendHealth>
}
