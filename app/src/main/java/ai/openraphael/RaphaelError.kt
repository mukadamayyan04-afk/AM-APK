package ai.openraphael

sealed class RaphaelError(
    open val userMessage: String,
    open val cause: Throwable? = null
) {
    data class Configuration(
        override val userMessage: String,
        override val cause: Throwable? = null
    ) : RaphaelError(userMessage, cause)

    data class Network(
        override val userMessage: String = "Connection problem. Check your network and try again.",
        override val cause: Throwable? = null
    ) : RaphaelError(userMessage, cause)

    data class Unexpected(
        override val userMessage: String = "Something went wrong. Please try again.",
        override val cause: Throwable? = null
    ) : RaphaelError(userMessage, cause)
}
