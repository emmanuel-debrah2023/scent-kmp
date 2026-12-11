package ui.marketplace

import org.scent.project.domain.error.AppError
import ui.components.ErrorStateVariant

/** What the listings body shows in place of the list when it failed to load. No retry label, no retry. */
internal data class ListingsErrorModel(
    val variant: ErrorStateVariant,
    val title: String,
    val message: String,
    val retryLabel: String?,
)

// Only a device with no connection is offline. A server that refused the connection or answered with an
// error is our problem, so it gets the error state and a retry.
internal fun AppError.toListingsErrorModel(): ListingsErrorModel =
    if (this is AppError.NetworkError.NoConnection) {
        ListingsErrorModel(
            variant = ErrorStateVariant.Offline,
            title = "You're offline",
            message = "Offline browsing is coming soon.",
            retryLabel = null,
        )
    } else {
        ListingsErrorModel(
            variant = ErrorStateVariant.Error,
            title = "Couldn't load listings",
            message = "Something went wrong on our end. Your filters are still applied.",
            retryLabel = "RETRY",
        )
    }
