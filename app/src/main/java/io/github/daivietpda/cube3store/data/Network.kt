package io.github.daivietpda.cube3store.data

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** Latest release of this app on GitHub. */
data class AppRelease(val versionName: String, val apkUrl: String, val sha256: String?)

@Serializable
private data class GhAsset(val name: String, val browser_download_url: String, val digest: String? = null)

@Serializable
private data class GhRelease(val tag_name: String, val draft: Boolean = false, val assets: List<GhAsset> = emptyList())

class Network(
    private val catalogCache: File,
    private val downloadPolicy: RetryPolicy = RetryPolicy.DOWNLOAD,
    private val textPolicy: RetryPolicy = RetryPolicy.TEXT,
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    /** How many times a download is tried in all. */
    val downloadAttempts: Int get() = downloadPolicy.attempts

    private suspend fun fetchText(url: String, policy: RetryPolicy = textPolicy): String = retrying(policy) { timeout ->
        val request = Request.Builder().url(url).header("Cache-Control", "no-cache").build()
        client.newBuilder().callTimeout(timeout, TimeUnit.SECONDS).build().newCall(request).executeCancellable { resp ->
            if (!resp.isSuccessful) throw HttpStatusException(resp.code, url)
            resp.body?.string() ?: throw IOException("Empty response from $url")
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

    /** Tried once only: it is a hint about the author's version, and nothing should wait for it. */
    suspend fun fetchUpdateJson(url: String): UpdateJson? = withContext(Dispatchers.IO) {
        runCatching { CatalogParser.parseUpdateJson(fetchText(url, RetryPolicy.ONCE)) }.getOrNull()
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
     * Downloads [url] into [dest] while computing its SHA-256, trying again when the network fails.
     * Throws [ChecksumMismatchException] when [expectedSha256] is given and does not match.
     * [dest] exists only after a complete download that passed that check.
     *
     * A later try carries on from the bytes already received, but only when [expectedSha256] is
     * known, since that check is what proves the joined file is right.
     */
    suspend fun download(
        url: String,
        dest: File,
        expectedSha256: String?,
        onRetry: (attempt: Int) -> Unit = {},
        onProgress: (done: Long, total: Long) -> Unit,
    ): String = withContext(Dispatchers.IO) {
        dest.parentFile?.mkdirs()
        dest.delete()
        val part = PartialFile(File(dest.path + ".part"))
        try {
            val actual = retrying(downloadPolicy, onRetry) { timeout ->
                if (expectedSha256 == null) part.restart()
                fetchInto(part, url, timeout, onProgress)
                val resumed = part.resumed
                val sha = part.sha256()
                if (expectedSha256 != null && !sha.equals(expectedSha256, ignoreCase = true)) {
                    part.restart()
                    throw ChecksumMismatchException(expectedSha256, sha, afterResume = resumed)
                }
                sha
            }
            if (!part.file.renameTo(dest)) throw StorageException(IOException("Could not save ${dest.name}"))
            actual
        } finally {
            part.file.delete()
        }
    }

    private suspend fun fetchInto(
        part: PartialFile,
        url: String,
        timeoutSeconds: Long,
        onProgress: (done: Long, total: Long) -> Unit,
    ) {
        val request = Request.Builder().url(url)
            // Byte offsets only make sense on the file itself, not on a compressed copy of it.
            .header("Accept-Encoding", "identity")
            .apply { if (part.size > 0) header("Range", "bytes=${part.size}-") }
            .build()
        val call = client.newBuilder().readTimeout(timeoutSeconds, TimeUnit.SECONDS).build().newCall(request)
        call.executeCancellable { resp ->
            when {
                resp.code == 206 && resp.header("Content-Range")?.startsWith("bytes ${part.size}-") == true ->
                    part.resumed = true
                resp.code == 206 || resp.code == 416 -> {
                    part.restart()
                    throw IOException("The server could not continue the download")
                }
                !resp.isSuccessful -> throw HttpStatusException(resp.code, url)
                else -> part.restart()
            }
            val body = resp.body ?: throw IOException("Empty response from $url")
            val total = body.contentLength().let { if (it < 0) it else part.size + it }
            part.append { write ->
                body.byteStream().use { input ->
                    val buf = ByteArray(64 * 1024)
                    var lastReport = part.size
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        write(buf, n)
                        if (part.size - lastReport > 128 * 1024 || part.size == total) {
                            lastReport = part.size
                            onProgress(part.size, total)
                        }
                    }
                    onProgress(part.size, total)
                }
            }
        }
    }
}

/** Runs the call, and closes its connection at once when the coroutine is cancelled. */
private suspend fun <T> Call.executeCancellable(block: (Response) -> T): T = coroutineScope {
    val call = this@executeCancellable
    val watcher = launch(start = CoroutineStart.UNDISPATCHED) {
        try {
            awaitCancellation()
        } finally {
            call.cancel()
        }
    }
    try {
        call.execute().use(block)
    } finally {
        watcher.cancel()
    }
}

/** A download in progress, with the digest of exactly the bytes in [file]. */
private class PartialFile(val file: File) {
    private var digest = MessageDigest.getInstance("SHA-256")

    var size = 0L
        private set

    /** The bytes came from more than one connection. */
    var resumed = false

    init {
        restart()
    }

    fun restart() {
        file.delete()
        digest = MessageDigest.getInstance("SHA-256")
        size = 0
        resumed = false
    }

    fun append(block: (write: (ByteArray, Int) -> Unit) -> Unit) {
        storage { FileOutputStream(file, true) }.use { out ->
            block { buf, n ->
                storage { out.write(buf, 0, n) }
                digest.update(buf, 0, n)
                size += n
            }
        }
    }

    fun sha256(): String = digest.digest().joinToString("") { "%02x".format(it) }

    private inline fun <T> storage(block: () -> T): T =
        try {
            block()
        } catch (e: IOException) {
            throw StorageException(e)
        }
}
