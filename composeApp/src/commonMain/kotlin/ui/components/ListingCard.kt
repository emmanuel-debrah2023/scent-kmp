package ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Liquor
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import ui.accessibility.clearedDescription
import ui.components.buttons.ScentPrimaryButton
import ui.components.buttons.ScentSecondaryButton
import ui.theme.ScentTheme
import ui.theme.ScentThemeExtras

private const val OFFER_LABEL = "Offer"
private const val BUY_NOW_LABEL = "Buy Now"

/** Everything the listing cards draw, already turned into words. A null line is left out. */
data class ListingCardUi(
    val imageUrl: String?,
    val brand: String,
    val name: String,
    /** "50ml · Eau de Parfum", or whichever half is known. */
    val sizeAndConcentration: String?,
    val priceText: String,
    val termsText: String,
    val stockText: String?,
    val conditionText: String,
    val sellerName: String,
    val ratingText: String?,
    val canMakeOffer: Boolean,
    /** "Unlist" or "Relist", for the owner's card. */
    val toggleActiveLabel: String,
    /** The one announcement for the whole card; see `clearedDescription`. */
    val contentDescription: String,
)

@Composable
fun ListingCard(
    listing: ListingCardUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ListingCardScaffold(listing = listing, onClick = onClick, modifier = modifier)
}

@Composable
fun ListingCardWithOffer(
    listing: ListingCardUi,
    onClick: () -> Unit,
    onBuyNow: () -> Unit,
    onMakeOffer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val customActions =
        buildList {
            if (listing.canMakeOffer) {
                add(
                    CustomAccessibilityAction(OFFER_LABEL) {
                        onMakeOffer()
                        true
                    },
                )
            }
            add(
                CustomAccessibilityAction(BUY_NOW_LABEL) {
                    onBuyNow()
                    true
                },
            )
        }
    ListingCardScaffold(
        listing = listing,
        onClick = onClick,
        modifier = modifier,
        customActions = customActions,
    ) {
        // TODO(fix/text-scaling-app-wide): weight(1f) halves the width, so labels break mid-word at large font scale;
        // use ScentButtonRow per design.md Text Scaling.
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = ScentThemeExtras.spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(ScentThemeExtras.spacing.xs),
        ) {
            if (listing.canMakeOffer) {
                ScentSecondaryButton(
                    text = OFFER_LABEL,
                    onClick = onMakeOffer,
                    modifier = Modifier.weight(1f),
                )
            }
            ScentPrimaryButton(
                text = BUY_NOW_LABEL,
                onClick = onBuyNow,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun OwnerListingCard(
    listing: ListingCardUi,
    onClick: () -> Unit,
    onToggleActive: () -> Unit,
    onDeleteRequest: () -> Unit,
    modifier: Modifier = Modifier,
    isActionInFlight: Boolean = false,
) {
    ListingCardScaffold(
        listing = listing,
        onClick = onClick,
        modifier = modifier,
        // Empty while an action is in flight — mirrors the visible buttons' disabled
        // state so a TalkBack user can't re-trigger unlist/delete mid-request either.
        customActions =
            if (isActionInFlight) {
                emptyList()
            } else {
                listOf(
                    CustomAccessibilityAction(listing.toggleActiveLabel) {
                        onToggleActive()
                        true
                    },
                    CustomAccessibilityAction("Delete") {
                        onDeleteRequest()
                        true
                    },
                )
            },
    ) {
        // TODO(fix/text-scaling-app-wide): weight(1f) halves the width, so labels break mid-word at large font scale;
        // use ScentButtonRow per design.md Text Scaling.
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = ScentThemeExtras.spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(ScentThemeExtras.spacing.xs),
        ) {
            ScentSecondaryButton(
                text = listing.toggleActiveLabel,
                onClick = onToggleActive,
                modifier = Modifier.weight(1f),
                enabled = !isActionInFlight,
            )
            ScentSecondaryButton(
                text = "Delete",
                onClick = onDeleteRequest,
                modifier = Modifier.weight(1f),
                enabled = !isActionInFlight,
            )
        }
    }
}

@Composable
private fun ListingCardScaffold(
    listing: ListingCardUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    customActions: List<CustomAccessibilityAction> = emptyList(),
    footer: (@Composable () -> Unit)? = null,
) {
    Card(
        onClick = onClick,
        modifier =
            modifier
                .fillMaxWidth()
                .clearedDescription(
                    description = listing.contentDescription,
                    customActions = customActions,
                    onClick = onClick,
                ),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = ScentThemeExtras.elevation.card),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        ListingHero(listing = listing)

        Column(
            modifier = Modifier.padding(ScentThemeExtras.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(ScentThemeExtras.spacing.xxs),
        ) {
            ListingTitle(listing = listing)
            ListingPrice(listing = listing)
            listing.stockText?.let { stock ->
                Text(
                    text = stock,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            ScentDivider(modifier = Modifier.padding(vertical = ScentThemeExtras.spacing.xxs))

            ListingSeller(listing = listing)

            footer?.invoke()
        }
    }
}

// Emits straight into the card's column, which spaces the lines.
@Composable
private fun ColumnScope.ListingTitle(listing: ListingCardUi) {
    Text(
        text = listing.brand,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        text = listing.name,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
    )
    listing.sizeAndConcentration?.let { line ->
        Text(
            text = line,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ListingPrice(listing: ListingCardUi) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ScentThemeExtras.spacing.xxs),
    ) {
        Text(
            text = listing.priceText,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = listing.termsText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ListingSeller(listing: ListingCardUi) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = listing.sellerName,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        listing.ratingText?.let { rating ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ScentThemeExtras.spacing.xxs),
            ) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = null,
                    modifier = Modifier.size(ScentThemeExtras.spacing.iconSizeSmall),
                    tint = ScentThemeExtras.accent,
                )
                Text(
                    text = rating,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ListingHero(listing: ListingCardUi) {
    Box(
        modifier = Modifier.fillMaxWidth().height(ScentThemeExtras.spacing.cardHeroHeight),
        contentAlignment = Alignment.Center,
    ) {
        val imageUrl = listing.imageUrl
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    ScentThemeExtras.listingPlaceholder,
                                    ScentThemeExtras.listingPlaceholder.copy(alpha = 0.6f),
                                ),
                            ),
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Liquor,
                    contentDescription = null,
                    modifier = Modifier.size(ScentThemeExtras.spacing.iconSizeLarge),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Box(
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(ScentThemeExtras.spacing.xs)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.shapes.small)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
                    .padding(horizontal = ScentThemeExtras.spacing.xs, vertical = ScentThemeExtras.spacing.xxs),
        ) {
            Text(
                text = listing.conditionText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val previewListing =
    ListingCardUi(
        imageUrl = null,
        brand = "CREED",
        name = "Aventus",
        sizeAndConcentration = "100ml · Eau de Parfum",
        priceText = "£185",
        termsText = "or offer",
        stockText = "3 available",
        conditionText = "90% full",
        sellerName = "scent_collector",
        ratingText = "4.5",
        canMakeOffer = true,
        toggleActiveLabel = "Unlist",
        contentDescription = "",
    )

private val previewFirmListing =
    previewListing.copy(
        brand = "LE LABO",
        name = "Santal 33",
        sizeAndConcentration = null,
        priceText = "£120",
        termsText = "firm",
        stockText = null,
        conditionText = "Unused, seale…",
        sellerName = "notes_and_musk",
        ratingText = null,
        canMakeOffer = false,
        toggleActiveLabel = "Relist",
    )

@Preview(showBackground = true)
@Composable
private fun ListingCardPreview() {
    ScentTheme { ListingCard(listing = previewListing, onClick = {}, modifier = Modifier.padding(16.dp)) }
}

@Preview(showBackground = true)
@Composable
private fun ListingCardFirmPreview() {
    ScentTheme { ListingCard(listing = previewFirmListing, onClick = {}, modifier = Modifier.padding(16.dp)) }
}

@Preview(showBackground = true)
@Composable
private fun OwnerListingCardActivePreview() {
    ScentTheme {
        OwnerListingCard(
            listing = previewListing,
            onClick = {},
            onToggleActive = {},
            onDeleteRequest = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun OwnerListingCardUnlistedPreview() {
    ScentTheme {
        OwnerListingCard(
            listing = previewFirmListing,
            onClick = {},
            onToggleActive = {},
            onDeleteRequest = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
