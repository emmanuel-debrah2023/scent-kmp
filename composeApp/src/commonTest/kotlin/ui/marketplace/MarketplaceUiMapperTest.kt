package ui.marketplace

import org.scent.project.domain.error.AppError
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
}
