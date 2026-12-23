package askback

import kotlinx.serialization.json.JsonObject
import org.scent.project.data.remote.a2ui.schema.catalogSchema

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
