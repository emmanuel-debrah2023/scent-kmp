package org.scent.project.domain.error

sealed class AppError {
    abstract val message: String
    abstract val cause: Throwable?

    sealed class NetworkError : AppError() {
        data class NoConnection(
            override val message: String = "No internet connection available",
            override val cause: Throwable? = null,
        ) : NetworkError()

        /** The device is online but Scent's server refused the connection: it is down or not listening. */
        data class ServerUnreachable(
            override val message: String = "Scent's server can't be reached right now",
            override val cause: Throwable? = null,
        ) : NetworkError()

        data class Timeout(
            override val message: String = "Request timed out. Please try again",
            override val cause: Throwable? = null,
        ) : NetworkError()

        data class ServerError(
            val statusCode: Int,
            override val message: String = "Server error occurred (Code: $statusCode)",
            override val cause: Throwable? = null,
        ) : NetworkError()

        data class ParseError(
            val fieldName: String? = null,
            override val message: String =
                "Failed to parse server response" +
                    (if (fieldName != null) ": $fieldName" else ""),
            override val cause: Throwable? = null,
        ) : NetworkError()

        data class NotFound(
            override val message: String = "This item could not be found",
            override val cause: Throwable? = null,
        ) : NetworkError()
    }

    sealed class AuthError : AppError() {
        data class InvalidCredentials(
            override val message: String = "Invalid email or password",
            override val cause: Throwable? = null,
        ) : AuthError()

        data class UserAlreadyExists(
            override val message: String = "An account with this email already exists",
            override val cause: Throwable? = null,
        ) : AuthError()

        data class TokenExpired(
            override val message: String = "Your session has expired. Please login again",
            override val cause: Throwable? = null,
        ) : AuthError()

        data class Unauthorized(
            override val message: String = "You are not authorized to perform this action",
            override val cause: Throwable? = null,
        ) : AuthError()

        /** 403 — authenticated, but not the owner of the resource being acted on. */
        data class Forbidden(
            override val message: String = "You don't have permission to do that",
            override val cause: Throwable? = null,
        ) : AuthError()
    }

    sealed class ValidationError : AppError() {
        data class InvalidEmail(
            override val message: String = "Please enter a valid email address",
            override val cause: Throwable? = null,
        ) : ValidationError()

        data class PasswordTooShort(
            val minLength: Int = 8,
            override val message: String = "Password must be at least $minLength characters",
            override val cause: Throwable? = null,
        ) : ValidationError()

        data class RequiredFieldEmpty(
            val fieldName: String,
            override val message: String = "$fieldName is required",
            override val cause: Throwable? = null,
        ) : ValidationError()

        data class InvalidInput(
            val fieldName: String,
            override val message: String = "Invalid $fieldName",
            override val cause: Throwable? = null,
        ) : ValidationError()

        data class InvalidMinPrice(
            val rawValue: String,
            override val message: String = "Enter a valid minimum price",
            override val cause: Throwable? = null,
        ) : ValidationError()

        data class InvalidMaxPrice(
            val rawValue: String,
            override val message: String = "Enter a valid maximum price",
            override val cause: Throwable? = null,
        ) : ValidationError()

        data class MinPriceExceedsMax(
            val min: Double,
            val max: Double,
            override val message: String = "Minimum price cannot exceed maximum price",
            override val cause: Throwable? = null,
        ) : ValidationError()

        /** A listing's own price, as opposed to a filter bound. Blank is invalid here. */
        data class InvalidPrice(
            val rawValue: String,
            override val message: String = "Enter a valid price",
            override val cause: Throwable? = null,
        ) : ValidationError()

        /** Every listing kind needs a nominal size before fill means anything. */
        data class MissingNominalSize(
            override val message: String = "Select a bottle size",
            override val cause: Throwable? = null,
        ) : ValidationError()

        /** OPENED and TESTER require a declared fill level; SEALED and DECANT do not. */
        data class MissingFillLevel(
            override val message: String = "Select how full the bottle is",
            override val cause: Throwable? = null,
        ) : ValidationError()

        data class FillExceedsNominal(
            val remainingMl: Int,
            val nominalSizeMl: Int,
            override val message: String = "Fill cannot exceed the bottle size",
            override val cause: Throwable? = null,
        ) : ValidationError()
    }

    sealed class ContentError : AppError() {
        data class UploadFailed(
            override val message: String = "Media upload failed. Please try again.",
            override val cause: Throwable? = null,
        ) : ContentError()

        data class UploadUrlFetchFailed(
            override val message: String = "Could not get upload URL. Please try again.",
            override val cause: Throwable? = null,
        ) : ContentError()

        /** The post is not in the local cache, or was removed since it was cached. */
        data class PostNotFound(
            val postId: String,
            override val message: String = "This post is no longer available",
            override val cause: Throwable? = null,
        ) : ContentError()
    }

    sealed class StorageError : AppError() {
        data class ReadFailed(
            override val message: String = "Failed to read data from storage",
            override val cause: Throwable? = null,
        ) : StorageError()

        data class WriteFailed(
            override val message: String = "Failed to save data",
            override val cause: Throwable? = null,
        ) : StorageError()
    }

    /** A server-driven surface message could not be applied. Never carries user text, only where. */
    sealed class SurfaceError : AppError() {
        data class Invalid(
            val surfaceId: String? = null,
            val path: String? = null,
            override val message: String = "The surface update was rejected",
            override val cause: Throwable? = null,
        ) : SurfaceError()
    }

    /** The ask-back assistant could not answer. Every case is expected, never thrown. */
    sealed class AgentError : AppError() {
        data class NotConfigured(
            override val message: String = "The assistant is not configured",
            override val cause: Throwable? = null,
        ) : AgentError()

        data class RateLimited(
            override val message: String = "The assistant is busy. Try again shortly",
            override val cause: Throwable? = null,
        ) : AgentError()

        /**
         * Scent's own daily limit on model calls was reached, for this user or for everyone. Not the
         * provider's 429, which is [RateLimited].
         */
        data class QuotaExceeded(
            val scope: Scope,
            override val message: String = "The assistant has reached today's limit",
            override val cause: Throwable? = null,
        ) : AgentError() {
            enum class Scope { USER, GLOBAL }
        }

        data class Unavailable(
            val statusCode: Int? = null,
            override val message: String = "The assistant is unavailable (Code: $statusCode)",
            override val cause: Throwable? = null,
        ) : AgentError()

        data class TimedOut(
            override val message: String = "The assistant took too long to answer",
            override val cause: Throwable? = null,
        ) : AgentError()

        /** The model replied, but the reply broke a rule; [reason] names the rule, never the reply. */
        data class InvalidOutput(
            val reason: String,
            override val message: String = "The assistant's answer was rejected: $reason",
            override val cause: Throwable? = null,
        ) : AgentError()
    }

    data class Unknown(
        override val message: String = "An unexpected error occurred",
        override val cause: Throwable? = null,
    ) : AppError()
}
