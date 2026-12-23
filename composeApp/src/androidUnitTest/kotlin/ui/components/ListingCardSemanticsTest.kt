package ui.components

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.testing.composeHostActivityRule
import kotlin.test.assertEquals

private const val DESCRIPTION =
    "Aventus by Creed, NEW condition, £285, or offer, sold by scent_seed_seller, fill not stated"

private const val FIRM_DESCRIPTION =
    "Aventus by Creed, NEW condition, £285, firm price, sold by scent_seed_seller, fill not stated"

private val testListing =
    ListingCardUi(
        imageUrl = null,
        brand = "CREED",
        name = "Aventus",
        sizeAndConcentration = null,
        priceText = "£285",
        termsText = "or offer",
        stockText = null,
        conditionText = "NEW",
        sellerName = "scent_seed_seller",
        ratingText = null,
        canMakeOffer = true,
        toggleActiveLabel = "Unlist",
        contentDescription = DESCRIPTION,
    )

private val firmListing =
    testListing.copy(termsText = "firm", canMakeOffer = false, contentDescription = FIRM_DESCRIPTION)

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ListingCardSemanticsTest {
    @get:Rule(order = 0)
    val hostActivity = composeHostActivityRule()

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    @Test
    fun `listing card has a click action`() {
        composeRule.setContent { MaterialTheme { ListingCard(listing = testListing, onClick = {}) } }

        composeRule.onNode(hasContentDescription(DESCRIPTION)).assertHasClickAction()
    }

    @Test
    fun `OnClick semantics action invokes onClick once`() {
        var clicks = 0
        composeRule.setContent { MaterialTheme { ListingCard(listing = testListing, onClick = { clicks++ }) } }

        composeRule.onNode(hasContentDescription(DESCRIPTION)).performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(1, clicks)
    }

    @Test
    fun `listing card with offer has a click action`() {
        composeRule.setContent {
            MaterialTheme {
                ListingCardWithOffer(listing = testListing, onClick = {}, onBuyNow = {}, onMakeOffer = {})
            }
        }

        composeRule.onNode(hasContentDescription(DESCRIPTION)).assertHasClickAction()
    }

    @Test
    fun `owner listing card exposes its custom actions`() {
        composeRule.setContent {
            MaterialTheme {
                OwnerListingCard(listing = testListing, onClick = {}, onToggleActive = {}, onDeleteRequest = {})
            }
        }

        composeRule
            .onNode(hasContentDescription(DESCRIPTION))
            .assert(hasCustomActionLabels(listOf("Unlist", "Delete")))
    }

    @Test
    fun `content description is exactly the hand-written announcement`() {
        composeRule.setContent { MaterialTheme { ListingCard(listing = testListing, onClick = {}) } }

        composeRule
            .onNode(hasContentDescription(DESCRIPTION))
            .assert(
                SemanticsMatcher("ContentDescription == [description]") {
                    it.config.getOrNull(SemanticsProperties.ContentDescription) == listOf(DESCRIPTION)
                },
            )
    }

    @Test
    fun `touch click invokes onClick once`() {
        var clicks = 0
        composeRule.setContent { MaterialTheme { ListingCard(listing = testListing, onClick = { clicks++ }) } }

        composeRule.onNode(hasContentDescription(DESCRIPTION)).performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun `child text stays cleared`() {
        composeRule.setContent { MaterialTheme { ListingCard(listing = testListing, onClick = {}) } }

        composeRule.onAllNodesWithText("Aventus").assertCountEquals(0)
    }

    @Test
    fun `negotiable offer card exposes Offer then Buy now custom actions`() {
        setOfferCard(testListing)

        composeRule
            .onNode(hasContentDescription(DESCRIPTION))
            .assert(hasCustomActionLabels(listOf("Offer", "Buy Now")))
    }

    @Test
    fun `firm offer card exposes only Buy now custom action`() {
        setOfferCard(firmListing)

        composeRule
            .onNode(hasContentDescription(FIRM_DESCRIPTION))
            .assert(hasCustomActionLabels(listOf("Buy Now")))
    }

    @Test
    fun `Offer custom action invokes onMakeOffer only`() {
        setOfferCard(testListing)

        performCustomAction(DESCRIPTION, "Offer")

        assertEquals(1, makeOffers)
        assertEquals(0, buyNows)
    }

    @Test
    fun `Buy now custom action on negotiable card invokes onBuyNow only`() {
        setOfferCard(testListing)

        performCustomAction(DESCRIPTION, "Buy Now")

        assertEquals(1, buyNows)
        assertEquals(0, makeOffers)
    }

    @Test
    fun `Buy now custom action on firm card invokes onBuyNow`() {
        setOfferCard(firmListing)

        performCustomAction(FIRM_DESCRIPTION, "Buy Now")

        assertEquals(1, buyNows)
        assertEquals(0, makeOffers)
    }

    @Test
    fun `offer card content description is the negotiable announcement`() {
        setOfferCard(testListing)

        composeRule.onNode(hasContentDescription(DESCRIPTION)).assert(hasExactContentDescription(DESCRIPTION))
    }

    @Test
    fun `firm offer card content description is the firm announcement`() {
        setOfferCard(firmListing)

        composeRule
            .onNode(hasContentDescription(FIRM_DESCRIPTION))
            .assert(hasExactContentDescription(FIRM_DESCRIPTION))
    }

    @Test
    fun `firm offer card has a click action`() {
        setOfferCard(firmListing)

        composeRule.onNode(hasContentDescription(FIRM_DESCRIPTION)).assertHasClickAction()
    }

    @Test
    fun `touch click on offer card invokes onClick only`() {
        setOfferCard(testListing)

        composeRule.onNode(hasContentDescription(DESCRIPTION)).performClick()

        assertEquals(1, cardClicks)
        assertEquals(0, buyNows)
        assertEquals(0, makeOffers)
    }

    @Test
    fun `offer card button text stays cleared`() {
        setOfferCard(testListing)

        composeRule.onAllNodesWithText("Buy Now").assertCountEquals(0)
    }

    private var cardClicks = 0
    private var buyNows = 0
    private var makeOffers = 0

    private fun setOfferCard(listing: ListingCardUi) {
        composeRule.setContent {
            MaterialTheme {
                ListingCardWithOffer(
                    listing = listing,
                    onClick = { cardClicks++ },
                    onBuyNow = { buyNows++ },
                    onMakeOffer = { makeOffers++ },
                )
            }
        }
    }

    private fun performCustomAction(
        description: String,
        label: String,
    ) {
        val action =
            composeRule
                .onNode(hasContentDescription(description))
                .fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]
                .single { it.label == label }
        composeRule.runOnIdle { action.action() }
    }
}

private fun hasExactContentDescription(expected: String) =
    SemanticsMatcher("ContentDescription == [$expected]") {
        it.config.getOrNull(SemanticsProperties.ContentDescription) == listOf(expected)
    }

private fun hasCustomActionLabels(expected: List<String>) =
    SemanticsMatcher("CustomActions labels == $expected") {
        it.config.getOrNull(SemanticsActions.CustomActions)?.map { action -> action.label } == expected
    }
