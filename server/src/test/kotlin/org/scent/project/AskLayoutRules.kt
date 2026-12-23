package org.scent.project

import ai.koog.http.client.KoogHttpClientException
import ai.koog.prompt.Prompt
import ai.koog.prompt.executor.clients.LLMClient
import ai.koog.prompt.executor.clients.LLMClientException
import ai.koog.prompt.llm.LLModel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import org.scent.project.data.mapper.A2uiMessageMapper.toSurfaceMessage
import org.scent.project.data.remote.a2ui.A2UI_VERSION
import org.scent.project.data.remote.a2ui.A2uiServerMessage
import org.scent.project.data.remote.a2ui.UpdateComponents
import org.scent.project.data.remote.a2ui.catalog.ColumnVariant
import org.scent.project.data.remote.a2ui.catalog.ScentComponent
import org.scent.project.data.remote.a2ui.schema.catalogSchema
import org.scent.project.domain.surface.SurfaceMessage
import org.scent.project.domain.surface.SurfaceNode
import routing.seedFragrances
import java.io.IOException

// What both screens of the go or stop check share: the rules planned for ComposedLayoutValidator.

internal const val MAX_LAYOUT_TEXT = 80
internal const val PROVIDER_ERROR = "provider error"

internal val lenientJson =
    Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

// Unknown props and wrong types fail, unlike A2uiJson, which has to forgive them.
private val strictJson = Json

private val facts: Set<String> =
    seedFragrances.flatMap { it.notes.all + it.name + it.brand }.map { it.trim().lowercase() }.toSet()

internal data class Checked(
    val problem: String?,
    val shape: String,
)

/** Decodes the model's component list and applies every rule both screens share. */
internal fun checkLayout(
    raw: JsonElement?,
    allowed: Set<String>,
    buttons: Int,
    screenRule: (List<ScentComponent>) -> String?,
): Checked {
    val list = raw as? JsonArray ?: return Checked("no components list", "")
    val components =
        try {
            list.map { strictJson.decodeFromJsonElement<ScentComponent>(it) }
        } catch (e: SerializationException) {
            return Checked("does not fit the catalog: ${e.message?.lineSequence()?.first()}", "")
        }
    val problem =
        catalogProblem(components, allowed)
            ?: treeProblem(components, buttons)
            ?: screenRule(components)
            ?: components.firstNotNullOfOrNull { textProblem(it) }
    return Checked(problem, shapeOf(components))
}

private fun actionOf(component: ScentComponent) =
    when (component) {
        is ScentComponent.Button -> component.action
        is ScentComponent.RecommendationCard -> component.action
        else -> null
    }

private fun catalogProblem(
    components: List<ScentComponent>,
    allowed: Set<String>,
): String? {
    val update = UpdateComponents("ask-eval", components)
    val mapped = A2uiServerMessage(A2UI_VERSION, updateComponents = update).toSurfaceMessage().getOrNull()
    val nodes = (mapped as? SurfaceMessage.UpdateComponents)?.nodes
    return when {
        components.any { it::class.simpleName !in allowed } -> "component not allowed here"
        components.any { actionOf(it) != null } -> "a component has an action"
        nodes == null || nodes.any { it is SurfaceNode.Unsupported } -> "the app could not draw a component"
        else -> null
    }
}

private fun treeProblem(
    components: List<ScentComponent>,
    buttons: Int,
): String? {
    val byId = components.associateBy { it.id }
    val children = components.filterIsInstance<ScentComponent.Column>().flatMap { it.children.orEmpty() }
    val reached = mutableSetOf<String>()

    fun visit(id: String) {
        if (reached.add(id)) (byId[id] as? ScentComponent.Column)?.children?.forEach(::visit)
    }
    visit("root")
    return when {
        byId.size != components.size -> "duplicate id"
        byId["root"] !is ScentComponent.Column -> "no root column"
        children.any { it !in byId } -> "a child id does not exist"
        children.size != children.toSet().size || "root" in children -> "a component is placed twice"
        reached.size != components.size -> "a component is not on the screen"
        components.any { it is ScentComponent.Column && it.children.isNullOrEmpty() } -> "empty column"
        components.count { it is ScentComponent.Button } != buttons -> "wrong number of buttons"
        else -> null
    }
}

private fun textProblem(component: ScentComponent): String? {
    val text = wordingOf(component) ?: return null
    val lower = text.lowercase()
    val fact = facts.firstOrNull { Regex("(?<![a-z])${Regex.escape(it)}(?![a-z])").containsMatchIn(lower) }
    return when {
        text.isBlank() || text.length > MAX_LAYOUT_TEXT -> "wording is blank or too long"
        text.any { it.isDigit() || it == '£' } -> "wording has a digit or price"
        "http" in lower || "www." in lower -> "wording has a link"
        fact != null -> "wording names a fact: $fact"
        component is ScentComponent.Text && component.variant == "caption" -> "caption is Kotlin's"
        else -> null
    }
}

private fun wordingOf(component: ScentComponent): String? =
    when (component) {
        is ScentComponent.Text -> component.text.orEmpty()
        is ScentComponent.Button -> component.label.orEmpty()
        is ScentComponent.ChoicePicker -> component.label.orEmpty()
        is ScentComponent.RangeSlider -> component.label.orEmpty()
        else -> null
    }

// The tree without its wording, so two layouts with different words but one structure compare equal.
internal fun shapeOf(components: List<ScentComponent>): String {
    val byId = components.associateBy { it.id }

    fun shape(
        id: String,
        ancestors: Set<String>,
    ): String =
        when (val node = byId[id]?.takeIf { id !in ancestors }) {
            is ScentComponent.Column -> {
                val name = if (node.variant == ColumnVariant.RAISED) "Card" else "Column"
                node.children.orEmpty().joinToString(" ", "$name[", "]") { shape(it, ancestors + id) }
            }
            is ScentComponent.Text -> "Text:${node.variant ?: "body"}"
            is ScentComponent.ChoicePicker -> "Choice:${node.value?.path?.substringAfterLast('/')}"
            is ScentComponent.RangeSlider -> "Slider:${node.value?.path?.substringAfterLast('/')}"
            is ScentComponent.RecommendationCard -> "Card:${node.name?.path?.split('/')?.getOrNull(2)}"
            null -> "?"
            else -> node::class.simpleName.orEmpty()
        }
    return shape("root", emptySet())
}

/** The catalog schema cut to [allowed], without actions, which Kotlin adds. */
internal fun layoutSchema(allowed: Set<String>): String {
    val schema = catalogSchema()
    val components =
        (schema.getValue("components") as JsonObject).filterKeys { it in allowed }.mapValues { (_, value) ->
            val component = value as JsonObject
            val properties = component.getValue("properties") as JsonObject
            JsonObject(component + ("properties" to JsonObject(properties - "action")))
        }
    val defs = (schema.getValue("\$defs") as JsonObject).filterKeys { it == "DataBinding" }
    return JsonObject(mapOf("components" to JsonObject(components), "\$defs" to JsonObject(defs))).toString()
}

internal fun objectIn(text: String): JsonObject? {
    val start = text.indexOf('{')
    val end = text.lastIndexOf('}')
    if (start < 0 || end <= start) return null
    return try {
        lenientJson.parseToJsonElement(text.substring(start, end + 1)) as? JsonObject
    } catch (ignored: SerializationException) {
        null
    }
}

internal fun quoted(text: String) = "\"${text.replace("\"", "\"\"")}\""

/** The model's text, or why the provider gave none. */
internal data class Reply(
    val text: String?,
    val failure: String?,
)

// The same exceptions KoogAskBackAgent maps. The type and status only are kept, because Koog puts the
// provider's error body in the message.
internal fun replyTo(
    client: LLMClient,
    prompt: Prompt,
    model: LLModel,
): Reply =
    try {
        Reply(runBlocking { client.execute(prompt, model).textContent() }, null)
    } catch (e: LLMClientException) {
        failed(e)
    } catch (e: KoogHttpClientException) {
        failed(e)
    } catch (e: IOException) {
        failed(e)
    } catch (e: IllegalArgumentException) {
        failed(e)
    } catch (e: IllegalStateException) {
        failed(e)
    }

private fun failed(error: Exception): Reply {
    val status =
        generateSequence<Throwable>(error) { it.cause }
            .filterIsInstance<KoogHttpClientException>()
            .firstOrNull()
            ?.statusCode
    return Reply(null, "$PROVIDER_ERROR ${error::class.simpleName} status=$status")
}

/** Null when the reply's fields have the wrong types, so one bad reply is a failed row, not a crash. */
internal inline fun <reified T> decodeReply(json: JsonObject): T? =
    try {
        lenientJson.decodeFromJsonElement<T>(json)
    } catch (ignored: SerializationException) {
        null
    }
