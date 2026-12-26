package io.github.daivietpda.cube3store

import io.github.daivietpda.cube3store.data.ChecksumMismatchException
import io.github.daivietpda.cube3store.data.FailureKind
import io.github.daivietpda.cube3store.data.HttpStatusException
import io.github.daivietpda.cube3store.data.Network
import io.github.daivietpda.cube3store.data.RetryPolicy
import io.github.daivietpda.cube3store.data.StorageException
import io.github.daivietpda.cube3store.data.failureOf
import io.github.daivietpda.cube3store.data.isTransient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLHandshakeException
import kotlin.concurrent.thread
import kotlin.random.Random

class NetworkRetryTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val server = MockWebServer()
    private val payload = Random(1).nextBytes(700_000)
    private val sha = sha256(payload)
    private val dest by lazy { File(tmp.root, "modules/m.zip") }
    private val cache by lazy { File(tmp.root, "catalog.json") }
    private val fast = RetryPolicy(listOf(1, 1, 1), listOf(10, 10))
    private val net by lazy { Network(cache, fast, fast) }
    private val retries = mutableListOf<Int>()

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.shutdown()

    private fun url() = server.url("/m.zip").toString()
    private fun full(bytes: ByteArray = payload) = MockResponse().setBody(Buffer().write(bytes))
    private fun rest(from: Int) = MockResponse().setResponseCode(206)
        .setHeader("Content-Range", "bytes $from-${payload.size - 1}/${payload.size}")
        .setBody(Buffer().write(payload, from, payload.size - from))

    /** Sends the headers and part of the body, then drops the connection. */
    private fun cutOff() = full().setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY)

    /** Answers each request from its range start, and lists the range starts that were asked for. */
    private fun answer(block: (from: Int?, request: Int) -> MockResponse): List<Int?> {
        val ranges = CopyOnWriteArrayList<Int?>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val from = request.getHeader("Range")?.removePrefix("bytes=")?.removeSuffix("-")?.toInt()
                ranges += from
                return block(from, ranges.size)
            }
        }
        return ranges
    }

    private fun download(expected: String? = sha) = runBlocking {
        net.download(url(), dest, expected, onRetry = { retries += it }) { _, _ -> }
    }

    private inline fun <reified T : Throwable> expect(block: () -> Unit): T {
        try {
            block()
        } catch (e: Throwable) {
            if (e is T) return e
            throw e
        }
        fail("Expected ${T::class.simpleName}")
        throw IllegalStateException()
    }

    private fun assertNothingKept() {
        assertFalse(dest.exists())
        assertEquals(emptyList<String>(), dest.parentFile!!.list()!!.toList())
    }

    @Test
    fun succeedsFirstTimeWithoutRetry() {
        server.enqueue(full())
        assertEquals(sha, download())
        assertArrayEquals(payload, dest.readBytes())
        assertEquals(listOf("m.zip"), dest.parentFile!!.list()!!.toList())
        assertEquals(emptyList<Int>(), retries)
    }

    @Test
    fun retriesWhenTheServerStaysSilent() {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        server.enqueue(full())
        assertEquals(sha, download())
        assertArrayEquals(payload, dest.readBytes())
        assertEquals(listOf(2), retries)
    }

    /** The failure seen on a user's Cube: the connection opens, but the TLS handshake never finishes. */
    @Test
    fun retriesATlsHandshakeThatTimesOut() {
        val open = CopyOnWriteArrayList<Socket>()
        ServerSocket(0, 10, InetAddress.getByName("127.0.0.1")).use { silent ->
            thread(isDaemon = true) { runCatching { while (true) open += silent.accept() } }
            val e = expect<SocketTimeoutException> {
                runBlocking {
                    net.download("https://127.0.0.1:${silent.localPort}/m.zip", dest, sha, { retries += it }) { _, _ -> }
                }
            }
            assertEquals(FailureKind.NETWORK, failureOf(e).kind)
        }
        assertEquals(listOf(2, 3), retries)
        assertTrue("connections: ${open.size}", open.size >= 3)
        open.forEach { it.close() }
        assertNothingKept()
    }

    @Test
    fun carriesOnFromTheBytesAlreadyReceived() {
        val ranges = answer { from, _ -> if (from == null) cutOff() else rest(from) }
        assertEquals(sha, download())
        assertArrayEquals(payload, dest.readBytes())
        assertEquals(2, ranges.size)
        assertNull(ranges[0])
        assertTrue("resumed at ${ranges[1]}", ranges[1]!! > 0)
    }

    @Test
    fun startsOverWhenTheServerIgnoresTheRange() {
        server.enqueue(cutOff())
        server.enqueue(full())
        assertEquals(sha, download())
        assertArrayEquals(payload, dest.readBytes())
    }

    @Test
    fun doesNotResumeWithoutAChecksum() {
        server.enqueue(cutOff())
        server.enqueue(full())
        assertEquals(sha, download(expected = null))
        server.takeRequest()
        assertNull(server.takeRequest().getHeader("Range"))
    }

    @Test
    fun wrongJoinedFileIsThrownAwayAndDownloadedAgain() {
        val ranges = answer { from, request ->
            when {
                from != null -> rest(from).setBody(Buffer().write(ByteArray(payload.size - from)))
                request == 1 -> cutOff()
                else -> full()
            }
        }
        assertEquals(sha, download())
        assertArrayEquals(payload, dest.readBytes())
        assertEquals(3, ranges.size)
        assertNull(ranges[2])
    }

    @Test
    fun wrongChecksumFailsAtOnceAndKeepsNothing() {
        server.enqueue(full(payload.copyOf().also { it[5] = (it[5] + 1).toByte() }))
        val e = expect<ChecksumMismatchException> { download() }
        assertEquals(FailureKind.CHECKSUM, failureOf(e).kind)
        assertEquals(1, server.requestCount)
        assertNothingKept()
    }

    @Test
    fun givesUpAfterTheLastTryAndKeepsNothing() {
        repeat(3) { server.enqueue(cutOff()) }
        val e = expect<IOException> { download() }
        assertEquals(FailureKind.NETWORK, failureOf(e).kind)
        assertEquals(3, server.requestCount)
        assertNothingKept()
    }

    @Test
    fun retriesServerTroubleButNotAMissingFile() {
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(full())
        assertEquals(sha, download())
        server.enqueue(MockResponse().setResponseCode(404))
        val e = expect<HttpStatusException> { download() }
        assertEquals("HTTP 404", failureOf(e).detail)
        assertEquals(3, server.requestCount)
    }

    @Test
    fun cancellingStopsAtOnceAndDoesNotRetry() = runBlocking {
        val slow = Network(cache, RetryPolicy(listOf(30, 30), listOf(10)), fast)
        server.enqueue(full().throttleBody(200_000, 3, TimeUnit.SECONDS))
        val started = CompletableDeferred<Unit>()
        var failure: Throwable? = null
        val job = launch(Dispatchers.Default) {
            try {
                slow.download(url(), dest, sha, { retries += it }) { _, _ -> started.complete(Unit) }
            } catch (e: Throwable) {
                failure = e
            }
        }
        started.await()
        val before = System.nanoTime()
        job.cancelAndJoin()
        assertTrue((System.nanoTime() - before) / 1_000_000 < 2_000)
        assertTrue("$failure", failure is CancellationException)
        assertEquals(emptyList<Int>(), retries)
        assertNothingKept()
    }

    @Test
    fun catalogIsRetriedThenFallsBackToTheSavedCopy() = runBlocking {
        val text = """{"schema":1,"modules":[]}"""
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        server.enqueue(MockResponse().setBody(text))
        assertFalse(net.loadCatalog(url()).second)
        assertEquals(text, cache.readText())

        repeat(3) { server.enqueue(MockResponse().setResponseCode(500)) }
        assertTrue(net.loadCatalog(url()).second)
        assertEquals(5, server.requestCount)
    }

    @Test
    fun namesTheCauseOfAFailure() {
        assertEquals(FailureKind.NETWORK, failureOf(UnknownHostException("github.com")).kind)
        assertEquals(FailureKind.NETWORK, failureOf(SSLHandshakeException("connection closed")).kind)
        val clock = SSLHandshakeException("Chain validation failed").apply { initCause(CertificateException()) }
        assertEquals(FailureKind.CERTIFICATE, failureOf(clock).kind)
        assertFalse(isTransient(clock))
        assertEquals(FailureKind.OTHER, failureOf(StorageException(IOException("No space left"))).kind)
        assertFalse(isTransient(StorageException(IOException("No space left"))))
        assertFalse(isTransient(ChecksumMismatchException("a", "b")))
    }

    private fun sha256(b: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
}
