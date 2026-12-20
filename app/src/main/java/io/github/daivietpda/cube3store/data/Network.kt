package io.github.daivietpda.cube3store.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class ChecksumMismatchException(val expected: String, val actual: String) :
    IOException("SHA-256 mismatch: expected $expected, got $actual")

/** Latest release of this app on GitHub. */
data class AppRelease(val versionName: String, val apkUrl: String, val sha256: String?)

@Serializable
private data class GhAsset(val name: String, val browser_download_url: String, val digest: String? = null)

@Serializable
private data class GhRelease(val tag_name: String, val draft: Boolean = false, val assets: List<GhAsset> = emptyList())

class Network(context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val catalogCache = File(context.filesDir, "catalog.json")

    private fun fetchText(url: String): String {
        val request = Request.Builder().url(url).header("Cache-Control", "no-cache").build()
        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code} for $url")
            return resp.body?.string() ?: throw IOException("Empty response from $url")
        }
    }

    /** Loads the catalog from the network, falling back to the last copy saved on the device. */
    suspend fun loadCatalog(url: String): Pair<Catalog, Boolean> = withContext(Dispatchers.IO) {
        try {
            val text = fetchText(url)
            val catalog = CatalogParser.parse(text)
            catalogCache.writeText(text)
            catalog to false
        } catch (e: Exception) {
            if (catalogCache.exists()) CatalogParser.parse(catalogCache.readText()) to true else throw e
        }
    }

    suspend fun fetchUpdateJson(url: String): UpdateJson? = withContext(Dispatchers.IO) {
        runCatching { CatalogParser.parseUpdateJson(fetchText(url)) }.getOrNull()
    }

    suspend fun latestAppRelease(apiUrl: String, apkName: String): AppRelease? = withContext(Dispatchers.IO) {
        runCatching {
            val rel = CatalogParser.json.decodeFromString(GhRelease.serializer(), fetchText(apiUrl))
            val asset = rel.assets.firstOrNull { it.name == apkName } ?: return@runCatching null
            AppRelease(
                versionName = rel.tag_name.removePrefix("v"),
                apkUrl = asset.browser_download_url,
                sha256 = asset.digest?.removePrefix("sha256:"),
            )
        }.getOrNull()
    }

    /**
     * Downloads [url] into [dest] while computing its SHA-256. Deletes the file and throws
     * [ChecksumMismatchException] when [expectedSha256] is given and does not match.
     */
    suspend fun download(
        url: String,
        dest: File,
        expectedSha256: String?,
        onProgress: (done: Long, total: Long) -> Unit,
    ): String = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).build()
        val digest = MessageDigest.getInstance("SHA-256")
        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code} for $url")
            val body = resp.body ?: throw IOException("Empty response from $url")
            val total = body.contentLength()
            dest.parentFile?.mkdirs()
            dest.outputStream().use { out ->
                body.byteStream().use { input ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var lastReport = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        digest.update(buf, 0, n)
                        done += n
                        if (done - lastReport > 128 * 1024 || done == total) {
                            lastReport = done
                            onProgress(done, total)
                        }
                    }
                    onProgress(done, total)
                }
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        if (expectedSha256 != null && !actual.equals(expectedSha256, ignoreCase = true)) {
            dest.delete()
            throw ChecksumMismatchException(expectedSha256, actual)
        }
        actual
    }
}
