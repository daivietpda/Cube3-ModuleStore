package io.github.daivietpda.cube3store.data

/** A Magisk version as shown to the user, such as 31.1 with code 31100. */
data class MagiskVersion(val name: String, val code: Long) {
    override fun toString() = "$name ($code)"
}

/** Pure helpers for comparing the Magisk app with the Magisk core (the daemon). */
object MagiskVersions {
    /**
     * True when both versions are known and differ. The Magisk app and the core from the same
     * build share one version code, so any difference means the app was updated without the
     * core (or the other way round). In that state Magisk may not show the root prompt.
     */
    fun mismatch(app: MagiskVersion?, core: MagiskVersion?): Boolean =
        app != null && core != null && app.code > 0 && core.code > 0 && app.code != core.code

    /** Parses the first line of `magisk -V`, such as `30700`. */
    fun parseCode(output: String): Long? =
        output.lineSequence().firstOrNull()?.trim()?.toLongOrNull()?.takeIf { it > 0 }

    /** Parses the first line of `magisk -v`, such as `30.7:MAGISK:R`, into `30.7`. */
    fun parseName(output: String): String? =
        output.lineSequence().firstOrNull()?.substringBefore(':')?.trim()?.ifBlank { null }

    /** Builds a version from `magisk -v` and `magisk -V` output, or null if the code is missing. */
    fun fromOutput(nameOutput: String, codeOutput: String): MagiskVersion? {
        val code = parseCode(codeOutput) ?: return null
        return MagiskVersion(parseName(nameOutput) ?: nameFromCode(code), code)
    }

    /** Magisk codes are major * 1000 + minor * 100, plus a build number for Canary: 30700 is 30.7. */
    fun nameFromCode(code: Long): String {
        val major = code / 1000
        val minor = (code % 1000) / 100
        val build = code % 100
        return if (build == 0L) "$major.$minor" else "$major.$minor-$build"
    }
}
