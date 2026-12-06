package factory.ops.ui.admin

data class LoomCatalog(val categories: List<LoomCategory>)

data class LoomCategory(val name: String, val groups: List<LoomGroup>)

data class LoomGroup(val name: String, val types: List<LoomTypeOption>)

data class LoomTypeOption(val name: String, val description: String)

fun parseLoomCatalog(yaml: String): LoomCatalog {
    val categories = mutableListOf<LoomCategory>()
    var groups = mutableListOf<LoomGroup>()
    var types = mutableListOf<LoomTypeOption>()
    var categoryName: String? = null
    var groupName: String? = null
    var typeName: String? = null

    fun finishType() {
        typeName = null
    }

    fun finishGroup() {
        finishType()
        val name = groupName ?: return
        groups += LoomGroup(name, types.toList())
        types = mutableListOf()
        groupName = null
    }

    fun finishCategory() {
        finishGroup()
        val name = categoryName ?: return
        categories += LoomCategory(name, groups.toList())
        groups = mutableListOf()
        categoryName = null
    }

    yaml.lineSequence().forEach { raw ->
        val line = raw.trim()
        if (line.isEmpty() || line.startsWith("#")) return@forEach
        val indent = raw.takeWhile { it == ' ' }.length
        val body = line.removePrefix("-").trim()
        val colon = body.indexOf(':')
        if (colon < 0) return@forEach
        val key = body.substring(0, colon).trim()
        val value = unquote(body.substring(colon + 1))
        when (key) {
            "name" -> when {
                indent <= 4 -> {
                    finishCategory()
                    categoryName = value
                }
                indent <= 8 -> {
                    finishGroup()
                    groupName = value
                }
                else -> {
                    finishType()
                    typeName = value
                }
            }
            "description" -> {
                val name = typeName ?: return@forEach
                types += LoomTypeOption(name, value)
                typeName = null
            }
        }
    }
    finishCategory()
    return LoomCatalog(categories)
}

fun LoomCatalog.findType(name: String): LoomTypeOption? =
    categories.asSequence().flatMap { it.groups }.flatMap { it.types }.firstOrNull { it.name == name }

private fun unquote(value: String): String {
    val trimmed = value.trim()
    if (trimmed.length >= 2 && trimmed.first() == '"' && trimmed.last() == '"') {
        return trimmed.substring(1, trimmed.lastIndex).replace("\\\"", "\"").replace("\\\\", "\\")
    }
    return trimmed
}
