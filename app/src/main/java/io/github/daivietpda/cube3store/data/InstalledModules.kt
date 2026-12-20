package io.github.daivietpda.cube3store.data

/** A module found under /data/adb/modules. */
data class InstalledModule(
    val id: String,
    val name: String,
    val version: String,
    val versionCode: Long,
    val author: String,
    val description: String,
    val disabled: Boolean,
    val removePending: Boolean,
    val updatePending: Boolean,
    val hasAction: Boolean,
) {
    /** Active means it will be loaded on the next boot. */
    val active: Boolean get() = !disabled && !removePending
}

object ModulePropParser {
    const val MODULE_MARK = "@@MODULE "
    const val FLAG_MARK = "@@FLAG "
    const val PENDING_MARK = "@@PENDING "

    fun parseProps(text: String): Map<String, String> =
        text.lineSequence()
            .map { it.trimEnd('\r') }
            .filter { it.contains('=') && !it.trimStart().startsWith("#") }
            .associate {
                val i = it.indexOf('=')
                it.substring(0, i).trim() to it.substring(i + 1).trim()
            }

    /** Parses the output of the listing script in [io.github.daivietpda.cube3store.root.Magisk]. */
    fun parseListing(lines: List<String>): List<InstalledModule> {
        val result = mutableListOf<InstalledModule>()
        val pending = mutableSetOf<String>()
        var currentId: String? = null
        val props = StringBuilder()
        var flags = mutableSetOf<String>()

        fun flush() {
            val id = currentId ?: return
            val p = parseProps(props.toString())
            result += InstalledModule(
                id = id,
                name = p["name"]?.ifBlank { null } ?: id,
                version = p["version"] ?: "",
                versionCode = p["versionCode"]?.toLongOrNull() ?: 0,
                author = p["author"] ?: "",
                description = p["description"] ?: "",
                disabled = "disable" in flags,
                removePending = "remove" in flags,
                updatePending = "update" in flags,
                hasAction = "action" in flags,
            )
            currentId = null
            props.clear()
            flags = mutableSetOf()
        }

        for (line in lines) {
            when {
                line.startsWith(MODULE_MARK) -> {
                    flush()
                    currentId = line.removePrefix(MODULE_MARK).trim().takeIf(CatalogParser::isValidId)
                }
                line.startsWith(FLAG_MARK) -> flags += line.removePrefix(FLAG_MARK).trim()
                line.startsWith(PENDING_MARK) -> {
                    flush()
                    pending += line.removePrefix(PENDING_MARK).trim()
                }
                currentId != null -> props.appendLine(line)
            }
        }
        flush()
        return result
            .map { if (it.id in pending) it.copy(updatePending = true) else it }
            .sortedBy { it.name.lowercase() }
    }
}
