package app.quiet.home.model

/** What can sit on the home grid. Sizes are in cells (5-column grid). */
enum class Kind(val minW: Int, val minH: Int, val defW: Int, val defH: Int, val label: String) {
    APP(1, 1, 1, 1, "App"),
    DATE(2, 2, 2, 2, "Date"),
    CLOCK(2, 2, 2, 2, "Dot clock"),
    MUSIC(3, 1, 5, 1, "Now playing"),
    WEATHER(2, 1, 2, 1, "Weather"),
    BATTERY(2, 1, 3, 1, "Battery"),
    TORCH(1, 1, 1, 1, "Torch"),
    DND(1, 1, 1, 1, "Do not disturb"),
    EVENT(3, 1, 3, 1, "Next event"),
    CONTACT(1, 1, 1, 1, "Contact"),
    /** a widget from another app (AppWidgetHost); target = AppWidget.encode */
    MATCH(2, 2, 2, 2, "Bayern match"),
    PHOTO(2, 2, 2, 2, "Photos"),
    DUAL(2, 2, 2, 2, "Date and time"),
    TEMP(1, 1, 1, 1, "Temperature"),
    ALARM(2, 1, 2, 1, "Next alarm"),
    RINGER(1, 1, 1, 1, "Ringer"),
    WIDGET(1, 1, 2, 2, "App widget"),
    /** a group of apps; target = Folder.encode */
    FOLDER(1, 1, 1, 1, "Folder"),
}

/** Folder target: "name;comp1,comp2". Layout lines are '|'-separated, so names drop | ; and newlines. */
object Folder {
    fun encode(name: String, apps: List<String>): String =
        name.replace(Regex("[|;\r\n]+"), " ").trim().ifEmpty { "Folder" } + ";" + apps.joinToString(",")
    fun name(target: String): String = target.substringBefore(';').ifEmpty { "Folder" }
    fun apps(target: String): List<String> = target.substringAfter(';', "").split(',').filter { it.isNotBlank() }
}

/** Third-party widget target: "appWidgetId;provider component". */
object AppWidget {
    fun encode(id: Int, provider: String) = "$id;$provider"
    fun id(target: String): Int = target.substringBefore(';').toIntOrNull() ?: -1
    fun provider(target: String): String = target.substringAfter(';', "")
}

data class Item(
    val id: String, val kind: Kind, val page: Int,
    val x: Int, val y: Int, val w: Int, val h: Int,
    /** component for apps, extra data (e.g. contact lookup key) for widgets */
    val target: String = "",
)

data class Layout(val cols: Int = 5, val rows: Int, val pages: Int, val items: List<Item>, val dock: List<String>)
