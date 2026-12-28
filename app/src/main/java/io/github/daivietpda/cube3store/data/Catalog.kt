package io.github.daivietpda.cube3store.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Text shown in the UI in English and Vietnamese. */
@Serializable
data class LocalizedText(val en: String = "", val vi: String = "") {
    fun get(language: String): String =
        if (language == "vi" && vi.isNotBlank()) vi else en.ifBlank { vi }

    val isBlank: Boolean get() = en.isBlank() && vi.isBlank()
}

/** One module entry in catalog/index.json. */
@Serializable
data class CatalogModule(
    val id: String,
    val name: LocalizedText,
    val description: LocalizedText = LocalizedText(),
    val category: String = "other",
    val author: String = "",
    val license: String = "",
    val source: String = "",
    val credits: LocalizedText = LocalizedText(),
    val version: String,
    val versionCode: Long,
    val zipUrl: String,
    val sha256: String,
    val size: Long = 0,
    val updateJson: String? = null,
    val devices: List<String> = emptyList(),
    val firmware: List<String> = emptyList(),
    val requires: List<String> = emptyList(),
    val conflicts: List<String> = emptyList(),
    val ownUpdater: Boolean = false,
    val minMagisk: Int = 0,
    val notes: LocalizedText = LocalizedText(),
    val status: String = "stable",
)

@Serializable
data class Catalog(
    val schema: Int,
    val updated: String = "",
    val modules: List<CatalogModule> = emptyList(),
) {
    /** Only the modules for this device, and those for any. */
    fun forDevice(device: String): Catalog =
        copy(modules = modules.filter { it.devices.isEmpty() || device in it.devices })
}

/** Magisk updateJson format. */
@Serializable
data class UpdateJson(
    val version: String = "",
    val versionCode: Long = 0,
    val zipUrl: String = "",
    val changelog: String = "",
)

object CatalogParser {
    const val SUPPORTED_SCHEMA = 1

    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private val idRegex = Regex("^[a-zA-Z][a-zA-Z0-9._-]+$")
    private val shaRegex = Regex("^[0-9a-f]{64}$")

    /** Magisk's own rule for module ids. Ids are used in shell paths, so this check matters. */
    fun isValidId(id: String): Boolean = idRegex.matches(id)

    fun isValidEntry(m: CatalogModule): Boolean =
        isValidId(m.id) &&
            shaRegex.matches(m.sha256) &&
            m.zipUrl.startsWith("https://") &&
            m.versionCode > 0 &&
            m.requires.all { it == REQ_ZYGISK || it == REQ_DVFEL || isValidId(it) } &&
            m.conflicts.all { isValidId(it) }

    /** Parses the catalog and drops entries that fail validation. */
    fun parse(text: String): Catalog {
        val catalog = json.decodeFromString(Catalog.serializer(), text)
        require(catalog.schema == SUPPORTED_SCHEMA) { "Unsupported catalog schema ${catalog.schema}" }
        return catalog.copy(modules = catalog.modules.filter(::isValidEntry).distinctBy { it.id })
    }

    fun parseUpdateJson(text: String): UpdateJson = json.decodeFromString(UpdateJson.serializer(), text)

    const val REQ_ZYGISK = "zygisk"
    const val REQ_DVFEL = "dvfel"
}
