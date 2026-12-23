package ui.marketplace

import org.scent.project.domain.error.AppError
import org.scent.project.domain.model.Concentration
import org.scent.project.domain.model.Fragrance
import org.scent.project.domain.model.Listing
import org.scent.project.domain.model.ListingKind
import ui.components.ErrorStateVariant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MarketplaceUiMapperTest {
    @Test
    fun `no connection is the offline state with no retry`() {
        val model = AppError.NetworkError.NoConnection().toListingsErrorModel()

        assertEquals(ErrorStateVariant.Offline, model.variant)
        assertEquals("You're offline", model.title)
        assertNull(model.retryLabel)
    }

    @Test
    fun `an unreachable server is the error state with a retry and not the offline state`() {
        val model = AppError.NetworkError.ServerUnreachable().toListingsErrorModel()

        assertEquals(ErrorStateVariant.Error, model.variant)
        assertEquals("Couldn't load listings", model.title)
        assertEquals("RETRY", model.retryLabel)
    }

    @Test
    fun `a server error is the error state with a retry`() {
        val model = AppError.NetworkError.ServerError(statusCode = 503).toListingsErrorModel()

        assertEquals(ErrorStateVariant.Error, model.variant)
        assertEquals("RETRY", model.retryLabel)
    }

    @Test
    fun `every concentration has a readable label on the card`() {
        val labels =
            Concentration.entries.associateWith {
                listing(concentration = it).toListingCardUi().sizeAndConcentration
            }

        assertEquals(
            mapOf<Concentration, String?>(
                Concentration.EAU_DE_COLOGNE to "Eau de Cologne",
                Concentration.EAU_DE_TOILETTE to "Eau de Toilette",
                Concentration.EAU_DE_PARFUM to "Eau de Parfum",
                Concentration.PARFUM to "Parfum",
                Concentration.EAU_SOLID to "Solid perfume",
                Concentration.MIST to "Body mist",
            ),
            labels,
        )
    }

    @Test
    fun `size and concentration share a line and either can stand alone`() {
        assertEquals(
            "50ml · Eau de Parfum",
            listing(volume = 50, concentration = Concentration.EAU_DE_PARFUM).toListingCardUi().sizeAndConcentration,
        )
        assertEquals("50ml", listing(volume = 50).toListingCardUi().sizeAndConcentration)
        assertNull(listing().toListingCardUi().sizeAndConcentration)
    }

    @Test
    fun `announcement reads the concentration label after the brand`() {
        val card = listing(concentration = Concentration.EAU_DE_PARFUM).toListingCardUi()

        assertEquals(
            "Aventus by Creed, Eau de Parfum, NEW condition, £285, or offer, sold by seller, fill not stated",
            card.contentDescription,
        )
    }

    @Test
    fun `announcement of a firm listing with no concentration leaves it out`() {
        val card = listing().copy(isNegotiable = false).toListingCardUi()

        assertEquals(
            "Aventus by Creed, NEW condition, £285, firm price, sold by seller, fill not stated",
            card.contentDescription,
        )
        assertEquals("firm", card.termsText)
        assertEquals(false, card.canMakeOffer)
    }

    @Test
    fun `announcement ends with the fill for each kind of listing`() {
        fun fill(
            kind: ListingKind,
            remainingMl: Int? = null,
        ) = listing()
            .copy(kind = kind, nominalSizeMl = 100, remainingMl = remainingMl)
            .toListingCardUi()
            .contentDescription
            .substringAfter("sold by seller, ")

        assertEquals("sealed, 100ml", fill(ListingKind.SEALED))
        assertEquals("100ml decant", fill(ListingKind.DECANT))
        assertEquals("90 of 100ml remaining", fill(ListingKind.OPENED, remainingMl = 90))
        assertEquals("fill not stated", fill(ListingKind.TESTER))
    }

    @Test
    fun `card image is the first listing photo and falls back to the catalogue image`() {
        val stockOnly = listing(imageUrls = listOf("http://stock/1.jpg"))
        val withPhotos = stockOnly.copy(photoUrls = listOf("http://photo/1.jpg", "http://photo/2.jpg"))

        assertEquals("http://photo/1.jpg", withPhotos.toListingCardUi().imageUrl)
        assertEquals("http://stock/1.jpg", stockOnly.toListingCardUi().imageUrl)
    }

    @Test
    fun `stock and rating are left out until there is something to say`() {
        val plain = listing().toListingCardUi()
        val full = listing(rating = 4.5f).copy(stockQuantity = 3).toListingCardUi()

        assertNull(plain.stockText)
        assertNull(plain.ratingText)
        assertEquals("3 available", full.stockText)
        assertEquals("4.5", full.ratingText)
    }

    @Test
    fun `long condition is cut to fit the badge`() {
        val card = listing().copy(condition = "Unused, sealed box").toListingCardUi()

        assertEquals("Unused, seale…", card.conditionText)
    }

    @Test
    fun `owner toggle offers the opposite of the current state`() {
        assertEquals("Unlist", listing().toListingCardUi().toggleActiveLabel)
        assertEquals("Relist", listing().copy(isActive = false).toListingCardUi().toggleActiveLabel)
    }

    private fun listing(
        volume: Int? = null,
        concentration: Concentration? = null,
        imageUrls: List<String> = emptyList(),
        rating: Float = 0f,
    ) = Listing(
        id = 1,
        fragrance =
            Fragrance(
                id = 1,
                name = "Aventus",
                brand = "Creed",
                imageUrls = imageUrls,
                volume = volume,
                concentration = concentration,
                rating = rating,
            ),
        sellerId = 1,
        sellerUsername = "seller",
        price = 285.0,
        condition = "NEW",
        isNegotiable = true,
    )
}
