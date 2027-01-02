package org.scent.project.domain.surface

import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SurfaceTest {
    private val card = SurfaceNode.RecommendationCard("pick", "/name", "/price", "/why", action = null)

    private fun surfaceOf(vararg nodes: SurfaceNode) =
        Surface("s1", "catalog", nodes.associateBy { it.id }, JsonObject(emptyMap()))

    @Test
    fun `finds a recommendation card at any depth`() {
        val surface =
            surfaceOf(
                SurfaceNode.Column("root", listOf("group")),
                SurfaceNode.Column("group", listOf("pick")),
                card,
            )

        assertTrue(surface.holdsRecommendation("root"))
    }

    @Test
    fun `a card beside the column is not inside it`() {
        val surface =
            surfaceOf(
                SurfaceNode.Column("root", listOf("group", "pick")),
                SurfaceNode.Column("group", emptyList()),
                card,
            )

        assertFalse(surface.holdsRecommendation("group"))
    }

    @Test
    fun `columns that contain each other end without a card`() {
        val surface =
            surfaceOf(
                SurfaceNode.Column("a", listOf("b", "missing")),
                SurfaceNode.Column("b", listOf("a")),
            )

        assertFalse(surface.holdsRecommendation("a"))
    }
}
