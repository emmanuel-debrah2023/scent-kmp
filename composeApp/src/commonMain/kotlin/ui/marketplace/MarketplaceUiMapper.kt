package ui.marketplace

import org.scent.project.domain.error.AppError
import org.scent.project.domain.model.Concentration
import org.scent.project.domain.model.Listing
import org.scent.project.domain.model.ListingKind
import ui.components.ErrorStateVariant
import ui.components.ListingCardUi
import kotlin.math.roundToInt

private const val CONDITION_MAX_LENGTH = 14
private const val TENTHS_PER_POINT = 10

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

internal fun Listing.toListingCardUi(): ListingCardUi =
    ListingCardUi(
        // The bottle's own photo when the seller uploaded one, else the catalogue stock image.
        imageUrl = photoUrls.firstOrNull() ?: fragrance.imageUrls.firstOrNull(),
        brand = fragrance.brand.uppercase(),
        name = fragrance.name,
        sizeAndConcentration = sizeAndConcentration(),
        priceText = priceText(),
        termsText = if (isNegotiable) "or offer" else "firm",
        stockText = if (stockQuantity > 1) "$stockQuantity available" else null,
        // TODO(fix/marketplace-condition-label): prints the raw condition name (NEW, USED); it needs a display
        // label like concentration has. Cosmetic, so safe to defer.
        conditionText = truncatedCondition(condition),
        sellerName = sellerUsername,
        ratingText = fragrance.rating.takeIf { it > 0f }?.let(::ratingText),
        canMakeOffer = isNegotiable,
        toggleActiveLabel = if (isActive) "Unlist" else "Relist",
        contentDescription = cardDescription(),
    )

private fun Concentration.displayLabel(): String =
    when (this) {
        Concentration.EAU_DE_COLOGNE -> "Eau de Cologne"
        Concentration.EAU_DE_TOILETTE -> "Eau de Toilette"
        Concentration.EAU_DE_PARFUM -> "Eau de Parfum"
        Concentration.PARFUM -> "Parfum"
        Concentration.EAU_SOLID -> "Solid perfume"
        Concentration.MIST -> "Body mist"
    }

private fun Listing.priceText(): String = "£${price.roundToInt()}"

private fun Listing.sizeAndConcentration(): String? =
    listOfNotNull(fragrance.volume?.let { "${it}ml" }, fragrance.concentration?.displayLabel())
        .joinToString(" · ")
        .ifEmpty { null }

private fun truncatedCondition(condition: String): String =
    if (condition.length <= CONDITION_MAX_LENGTH) {
        condition
    } else {
        condition.take(CONDITION_MAX_LENGTH - 1).trimEnd() + "…"
    }

private fun ratingText(rating: Float): String {
    val tenths = (rating * TENTHS_PER_POINT).roundToInt()
    return "${tenths / TENTHS_PER_POINT}.${tenths % TENTHS_PER_POINT}"
}

// Written by hand rather than joined from the visible text, since price, condition and seller read
// better reworded.
private fun Listing.cardDescription(): String =
    listOfNotNull(
        "${fragrance.name} by ${fragrance.brand}",
        fragrance.concentration?.displayLabel(),
        // TODO(fix/marketplace-condition-label): the announcement reads the raw condition name too.
        "$condition condition",
        priceText(),
        if (isNegotiable) "or offer" else "firm price",
        "sold by $sellerUsername",
        fillDescription(),
    ).joinToString(", ")

private fun Listing.fillDescription(): String {
    val nominal = nominalSizeMl ?: return "fill not stated"
    return when (kind) {
        ListingKind.SEALED -> "sealed, ${nominal}ml"
        ListingKind.DECANT -> "${nominal}ml decant"
        ListingKind.OPENED, ListingKind.TESTER ->
            remainingMl?.let { remaining -> "$remaining of ${nominal}ml remaining" } ?: "fill not stated"
    }
}
