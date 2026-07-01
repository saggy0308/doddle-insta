package com.doodle.core.common

/**
 * Lightweight result type used across module boundaries instead of throwing.
 * Keeps error handling explicit and testable.
 */
sealed interface DoodleResult<out T> {
    data class Success<T>(val value: T) : DoodleResult<T>
    data class Failure(val error: DoodleError) : DoodleResult<Nothing>

    fun getOrNull(): T? = (this as? Success)?.value

    inline fun <R> map(transform: (T) -> R): DoodleResult<R> = when (this) {
        is Success -> Success(transform(value))
        is Failure -> this
    }

    inline fun onSuccess(action: (T) -> Unit): DoodleResult<T> {
        if (this is Success) action(value)
        return this
    }

    inline fun onFailure(action: (DoodleError) -> Unit): DoodleResult<T> {
        if (this is Failure) action(error)
        return this
    }

    companion object {
        fun <T> success(value: T): DoodleResult<T> = Success(value)
        fun failure(error: DoodleError): DoodleResult<Nothing> = Failure(error)
    }
}

/** Structured, user-presentable error categories. */
sealed class DoodleError(open val message: String, open val cause: Throwable? = null) {
    data class Network(override val message: String, override val cause: Throwable? = null) :
        DoodleError(message, cause)

    data class RateLimited(val retryAfterSeconds: Long?) :
        DoodleError("Rate limited by the AI provider.")

    data class Auth(override val message: String = "Invalid or missing API key.") :
        DoodleError(message)

    /** The model declined to produce output (e.g. safety refusal). */
    data class Refused(override val message: String) : DoodleError(message)

    data class InvalidResponse(override val message: String, override val cause: Throwable? = null) :
        DoodleError(message, cause)

    data class Permission(override val message: String) : DoodleError(message)

    data class Capture(override val message: String, override val cause: Throwable? = null) :
        DoodleError(message, cause)

    data class Unknown(override val message: String, override val cause: Throwable? = null) :
        DoodleError(message, cause)
}
