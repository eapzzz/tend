package tend.core

/** The eight task colours, in picker order, measured from Structured's dark theme. */
object Palette {
    const val DEFAULT = "night"

    val keys: List<String> = listOf("coral", "orange", "yellow", "leaf", "night", "forest", "red", "deepblue")

    val argb: Map<String, Long> = mapOf(
        "coral" to 0xFFF88E87, "orange" to 0xFFF27C49, "yellow" to 0xFFFFC630, "leaf" to 0xFF70B044,
        "night" to 0xFF5E96CB, "forest" to 0xFF007F5C, "red" to 0xFFD4464A, "deepblue" to 0xFF1B5AA6,
    )

    val labels: Map<String, String> = mapOf(
        "coral" to "Koral", "orange" to "Pomarańcz", "yellow" to "Żółty", "leaf" to "Liść",
        "night" to "Noc", "forest" to "Las", "red" to "Czerwony", "deepblue" to "Głęboki niebieski",
    )

    // The 12 hue names written by version 0.2, mapped by eye to the nearest new colour.
    private val legacy = mapOf(
        "peach" to "orange", "marigold" to "yellow", "lime" to "leaf", "mint" to "leaf",
        "teal" to "forest", "sky" to "night", "periwinkle" to "night", "lilac" to "deepblue",
        "rose" to "coral", "sand" to "yellow", "slate" to "night",
    )

    /** A palette key passes through, an old hue name maps, anything else is null. */
    fun key(name: String?): String? = when (name) {
        null -> null
        in argb -> name
        else -> legacy[name]
    }
}

fun colorKeyOf(task: Task, project: Project?, accent: String): String =
    Palette.key(task.color) ?: Palette.key(project?.hue) ?: accent
