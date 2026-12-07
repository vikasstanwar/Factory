package factory.ops.ui.yarn

data class YarnColor(
    val primary: String,
    val name: String,
    val hex: String,
    val description: String,
) {
    val label: String = "$primary $name"
}

fun parseYarnColors(yaml: String): List<YarnColor> {
    val colors = mutableListOf<YarnColor>()
    var primary = ""
    var name = ""
    var hex = ""
    var description = ""

    fun finish() {
        if (primary.isNotEmpty() && name.isNotEmpty()) {
            colors += YarnColor(primary, name, hex, description)
        }
        primary = ""
        name = ""
        hex = ""
        description = ""
    }

    yaml.lineSequence().forEach { raw ->
        val line = raw.trim()
        if (line.isEmpty() || line.startsWith("#") || line == "colors:") return@forEach
        val body = line.removePrefix("-").trim()
        val colon = body.indexOf(':')
        if (colon < 0) return@forEach
        val key = body.substring(0, colon).trim()
        val value = unquote(body.substring(colon + 1))
        when (key) {
            "primary" -> {
                finish()
                primary = value
            }
            "name" -> name = value
            "hex" -> hex = value
            "description" -> description = value
        }
    }
    finish()
    return colors
}

private fun unquote(value: String): String {
    val trimmed = value.trim()
    if (trimmed.length >= 2 && trimmed.first() == '"' && trimmed.last() == '"') {
        return trimmed.substring(1, trimmed.lastIndex).replace("\\\"", "\"").replace("\\\\", "\\")
    }
    return trimmed
}
