package org.scent.project

import kotlin.test.Test
import kotlin.test.assertEquals
import data.schema.Concentration as StoredConcentration
import org.scent.project.domain.model.Concentration as ClientConcentration

class ConcentrationContractTest {
    // The server sends the enum name and the client drops a name it does not know, so a value added on
    // one side only would silently vanish from listing cards.
    @Test
    fun `client knows every concentration the server can store`() {
        assertEquals(
            StoredConcentration.entries.map { it.name }.toSet(),
            ClientConcentration.entries.map { it.name }.toSet(),
        )
    }
}
