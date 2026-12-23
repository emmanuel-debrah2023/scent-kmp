package askback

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
