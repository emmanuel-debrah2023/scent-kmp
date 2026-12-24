package surfaces

import askback.ClaimRules
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElement
import org.scent.project.data.mapper.A2uiMessageMapper.toSurfaceMessage
import org.scent.project.data.remote.a2ui.A2UI_VERSION
import org.scent.project.data.remote.a2ui.A2uiServerMessage
import org.scent.project.data.remote.a2ui.UpdateComponents
import org.scent.project.data.remote.a2ui.catalog.ScentComponent
import org.scent.project.data.remote.a2ui.catalog.ScentComponent.Button
import org.scent.project.data.remote.a2ui.catalog.ScentComponent.ChoicePicker
import org.scent.project.data.remote.a2ui.catalog.ScentComponent.Column
import org.scent.project.data.remote.a2ui.catalog.ScentComponent.RangeSlider
import org.scent.project.data.remote.a2ui.catalog.ScentComponent.RecommendationCard
import org.scent.project.data.remote.a2ui.catalog.ScentComponent.Text
import org.scent.project.data.remote.a2ui.catalog.TextVariant
import org.scent.project.domain.error.AppError
import org.scent.project.domain.surface.SurfaceMessage
import org.scent.project.domain.surface.SurfaceNode
import org.scent.project.domain.util.Result
import org.scent.project.domain.util.asLeft
import org.scent.project.domain.util.asRight

private const val ROOT_ID = "root"
internal const val MAX_LAYOUT_TEXT = 80

// Parts Kotlin adds to the top of every screen; the model neither writes them nor reuses their ids.
private val kotlinIds = setOf("summary", "caption", "notice", "shortfall")
private val questionComponents =
    setOf(Column::class, Text::class, Button::class, ChoicePicker::class, RangeSlider::class)
private val resultComponents = setOf(Column::class, Text::class, RecommendationCard::class)

// Unknown props and wrong types fail here, unlike A2uiJson, which has to forgive them.
private val strictJson = Json

/**
 * The safety boundary for a model written layout. The planner's own screen is the answer key: the
 * model's tree must show the same inputs or cards over the same data paths, and may only add its own
 * order, grouping and wording. A rejection names the rule, never the model's text.
 */
object ComposedLayoutValidator {
    /** The model's components with Kotlin's caption, answers bar and actions added. [facts] are lowercase. */
    fun validate(
        raw: JsonElement,
        planner: List<ScentComponent>,
        facts: Set<String>,
    ): Result<List<ScentComponent>> {
        val list = raw as? JsonArray ?: return reject("no components list")
        val components =
            try {
                list.map { strictJson.decodeFromJsonElement<ScentComponent>(it) }
            } catch (ignored: IllegalArgumentException) {
                return reject("a component does not fit the catalog")
            }
        val problem =
            catalogProblem(components, planner)
                ?: treeProblem(components, planner.count { it is Button })
                ?: bindingProblem(components, planner)
                ?: components.firstNotNullOfOrNull { textProblem(it, facts) }
                ?: claimProblem(components, planner)
        return problem?.let(::reject) ?: withKotlinParts(components, planner).asRight()
    }

    private fun reject(rule: String): Result<Nothing> = AppError.AgentError.InvalidOutput(rule).asLeft()

    private fun catalogProblem(
        components: List<ScentComponent>,
        planner: List<ScentComponent>,
    ): String? {
        val allowed = if (planner.any { it is Button }) questionComponents else resultComponents
        return when {
            components.any { it::class !in allowed } -> "component not allowed here"
            components.any { actionOf(it) != null } -> "a component has an action"
            components.any { it.id in kotlinIds } -> "an id is reserved"
            !drawable(components) -> "the app could not draw a component"
            else -> null
        }
    }

    // The app's own mapper has the last word on whether it can draw each component.
    private fun drawable(components: List<ScentComponent>): Boolean {
        val update = UpdateComponents("layout-check", components)
        val mapped = A2uiServerMessage(A2UI_VERSION, updateComponents = update).toSurfaceMessage().getOrNull()
        val nodes = (mapped as? SurfaceMessage.UpdateComponents)?.nodes
        return nodes != null && nodes.none { it is SurfaceNode.Unsupported }
    }

    private fun actionOf(component: ScentComponent) =
        when (component) {
            is Button -> component.action
            is RecommendationCard -> component.action
            else -> null
        }

    private fun treeProblem(
        components: List<ScentComponent>,
        buttons: Int,
    ): String? {
        val byId = components.associateBy { it.id }
        val children = components.filterIsInstance<Column>().flatMap { it.children.orEmpty() }
        return when {
            byId.size != components.size -> "duplicate id"
            byId[ROOT_ID] !is Column -> "no root column"
            children.any { it !in byId } -> "a child id does not exist"
            children.size != children.toSet().size || ROOT_ID in children -> "a component is placed twice"
            reachable(byId).size != components.size -> "a component is not on the screen"
            components.any { it is Column && it.children.isNullOrEmpty() } -> "empty column"
            components.count { it is Button } != buttons -> "wrong number of buttons"
            else -> null
        }
    }

    private fun reachable(byId: Map<String?, ScentComponent>): Set<String> {
        val reached = mutableSetOf<String>()

        fun visit(id: String) {
            if (reached.add(id)) (byId[id] as? Column)?.children?.forEach(::visit)
        }
        visit(ROOT_ID)
        return reached
    }

    // Each input or card once, bound exactly as the planner binds it, so every path exists.
    private fun bindingProblem(
        components: List<ScentComponent>,
        planner: List<ScentComponent>,
    ): String? {
        val wanted = planner.mapNotNull(::bindings).map { it.toString() }.sorted()
        val got = components.mapNotNull(::bindings).map { it.toString() }.sorted()
        return when {
            got == wanted -> null
            planner.any { it is Button } -> "inputs do not match the questions asked"
            else -> "cards do not match the picks"
        }
    }

    private fun bindings(component: ScentComponent): List<String?>? =
        when (component) {
            is ChoicePicker -> listOf(component.options?.path, component.value?.path)
            is RangeSlider ->
                listOf(component.min?.path, component.max?.path, component.step?.path, component.value?.path)
            is RecommendationCard ->
                listOf(component.name, component.price, component.why, component.meta, component.reasons)
                    .map { it?.path }
            else -> null
        }

    private fun textProblem(
        component: ScentComponent,
        facts: Set<String>,
    ): String? {
        val text = wordingOf(component) ?: return null
        val lower = text.lowercase()
        return when {
            text.isBlank() || text.length > MAX_LAYOUT_TEXT -> "wording is blank or too long"
            text.any { it.isDigit() || it == '£' } -> "wording has a digit or price"
            "://" in lower || "www." in lower || "http" in lower -> "wording has a link"
            facts.any { lower.mentions(it) } -> "wording names a note, fragrance or brand"
            component is Text && component.variant == TextVariant.CAPTION -> "caption is Kotlin's"
            else -> null
        }
    }

    // Only results wording describes listings; a question may well ask "light or strong?".
    private fun claimProblem(
        components: List<ScentComponent>,
        planner: List<ScentComponent>,
    ): String? {
        if (planner.any { it is Button }) return null
        return components
            .firstNotNullOfOrNull { component -> wordingOf(component)?.let(ClaimRules::bannedIn) }
            ?.let { "wording claims ${it.label}" }
    }

    private fun wordingOf(component: ScentComponent): String? =
        when (component) {
            is Text -> component.text.orEmpty()
            is Button -> component.label.orEmpty()
            is ChoicePicker -> component.label.orEmpty()
            is RangeSlider -> component.label.orEmpty()
            else -> null
        }

    // A whole word match, so "rose" does not refuse "prosecco".
    private fun String.mentions(fact: String) =
        fact in this && Regex("(?<!\\p{L})${Regex.escape(fact)}(?!\\p{L})").containsMatchIn(this)

    private fun withKotlinParts(
        components: List<ScentComponent>,
        planner: List<ScentComponent>,
    ): List<ScentComponent> {
        val kept = planner.filter { it.id in kotlinIds }
        val buttonAction = planner.filterIsInstance<Button>().firstOrNull()?.action
        val cardActions = planner.filterIsInstance<RecommendationCard>().associate { it.name to it.action }
        return components.map {
            when {
                it is Column && it.id == ROOT_ID ->
                    it.copy(children = kept.mapNotNull { part -> part.id } + it.children.orEmpty())
                it is Button -> it.copy(action = buttonAction)
                it is RecommendationCard -> it.copy(action = cardActions[it.name])
                else -> it
            }
        } + kept
    }
}
