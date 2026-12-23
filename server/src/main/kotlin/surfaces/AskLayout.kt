package surfaces

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.scent.project.data.remote.a2ui.A2uiServerMessage
import org.scent.project.data.remote.a2ui.DataBinding
import org.scent.project.data.remote.a2ui.catalog.A2uiAction
import org.scent.project.data.remote.a2ui.catalog.ScentAction
import org.scent.project.data.remote.a2ui.catalog.ScentComponent
import org.scent.project.domain.error.AppError
import org.scent.project.domain.util.Either
import org.scent.project.domain.util.Result
import org.slf4j.LoggerFactory
import preferences.NameVocabulary
import preferences.NoteVocabulary

private const val QUESTION_KEY = "question"

/** Who arranges an ask screen. [PLANNER] is Kotlin and the default. */
enum class LayoutMode {
    PLANNER,
    AGENT_COMPOSED,
    ;

    companion object {
        /** Blank, unset or unknown is [PLANNER]. */
        fun from(raw: String?) = entries.firstOrNull { it.name == raw?.trim()?.uppercase() } ?: PLANNER
    }
}

/**
 * The last step before an ask screen is sent. [messages] is the planner's finished screen,
 * [components] is what the model wrote for it (null when no model was asked) and [question] is the
 * shopper's cleaned words, for a screen that has to carry them to the next call.
 */
fun interface AskLayout {
    suspend fun compose(
        messages: List<A2uiServerMessage>,
        components: JsonElement?,
        question: String?,
    ): List<A2uiServerMessage>
}

val PlannerLayout = AskLayout { messages, _, _ -> messages }

/**
 * Sends the model's layout when [ComposedLayoutValidator] accepts it and the planner's otherwise,
 * logging the rule that failed. The server keeps nothing between calls, so the question travels in
 * the data model and comes back in the context of the button or the Change action.
 */
class AgentComposedLayout(
    private val notes: NoteVocabulary,
    private val names: NameVocabulary,
) : AskLayout {
    private val log = LoggerFactory.getLogger(AgentComposedLayout::class.java)

    override suspend fun compose(
        messages: List<A2uiServerMessage>,
        components: JsonElement?,
        question: String?,
    ): List<A2uiServerMessage> {
        val arranged = components?.let { arranged(messages, it) } ?: messages
        return if (question.isNullOrBlank()) arranged else arranged.map { it.carrying(question) }
    }

    private suspend fun arranged(
        messages: List<A2uiServerMessage>,
        raw: JsonElement,
    ): List<A2uiServerMessage> {
        val planner = messages.firstNotNullOfOrNull { it.updateComponents?.components }.orEmpty()
        return facts()
            .flatMap { ComposedLayoutValidator.validate(raw, planner, it) }
            .fold(
                ifLeft = { error ->
                    val rule = (error as? AppError.AgentError.InvalidOutput)?.reason ?: error::class.simpleName
                    log.info("Ask layout falling back to the planner: rule={}", rule)
                    messages
                },
                ifRight = { composed ->
                    messages.map { message ->
                        message.updateComponents
                            ?.let { message.copy(updateComponents = it.copy(components = composed)) }
                            ?: message
                    }
                },
            )
    }

    private suspend fun facts(): Result<Set<String>> =
        when (val vocabulary = notes.notes()) {
            is Either.Left -> vocabulary
            is Either.Right -> names.names().map { it + vocabulary.value }
        }

    private fun A2uiServerMessage.carrying(question: String): A2uiServerMessage {
        val data = updateDataModel
        val update = updateComponents
        return when {
            data != null -> {
                val value = data.value as? JsonObject ?: return this
                val carried = JsonObject(value + (QUESTION_KEY to JsonPrimitive(question)))
                copy(updateDataModel = data.copy(value = carried))
            }
            update != null -> copy(updateComponents = update.copy(components = update.components?.map(::carrying)))
            else -> this
        }
    }

    private fun carrying(component: ScentComponent): ScentComponent =
        when (component) {
            is ScentComponent.Button -> component.copy(action = component.action?.withQuestion())
            is ScentComponent.PreferenceSummary -> component.copy(action = component.action?.withQuestion())
            else -> component
        }

    // Only actions the server answers: opening a listing is handled by the app.
    private fun A2uiAction.withQuestion(): A2uiAction {
        val event = event ?: return this
        if (ScentAction.fromWireName(event.name)?.handledOnClient != false) return this
        val context = event.context.orEmpty() + (QUESTION_KEY to DataBinding(AskPaths.QUESTION))
        return copy(event = event.copy(context = context))
    }
}
