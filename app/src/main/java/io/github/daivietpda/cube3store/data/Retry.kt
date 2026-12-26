package io.github.daivietpda.cube3store.data

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import java.io.IOException
import java.security.cert.CertificateException
import javax.net.ssl.SSLPeerUnverifiedException

class ChecksumMismatchException(
    val expected: String,
    val actual: String,
    /** The file was put together from more than one connection, so a clean download may still match. */
    val afterResume: Boolean = false,
) : IOException("SHA-256 mismatch: expected $expected, got $actual")

class HttpStatusException(val code: Int, url: String) : IOException("HTTP $code for $url")

/** Writing the download to the device failed. The network is not to blame. */
class StorageException(cause: IOException) : IOException(cause.message ?: cause.javaClass.simpleName, cause)

/** What went wrong, in terms the person at the TV can act on. */
enum class FailureKind { NETWORK, SERVER, CERTIFICATE, CHECKSUM, OTHER }

data class Failure(val kind: FailureKind, val detail: String)

fun failureOf(e: Throwable): Failure {
    val detail = e.message ?: e.javaClass.simpleName
    return when {
        e is ChecksumMismatchException -> Failure(FailureKind.CHECKSUM, detail)
        e is HttpStatusException -> Failure(FailureKind.SERVER, "HTTP ${e.code}")
        e is StorageException -> Failure(FailureKind.OTHER, detail)
        isCertificateProblem(e) -> Failure(FailureKind.CERTIFICATE, detail)
        e is IOException -> Failure(FailureKind.NETWORK, detail)
        else -> Failure(FailureKind.OTHER, detail)
    }
}

private fun isCertificateProblem(e: Throwable): Boolean =
    e is SSLPeerUnverifiedException || generateSequence(e) { it.cause }.take(10).any { it is CertificateException }

/** True when the same request may work a moment later. */
fun isTransient(e: Throwable): Boolean = when {
    e is HttpStatusException -> e.code == 408 || e.code == 429 || e.code >= 500
    e is ChecksumMismatchException -> e.afterResume
    else -> failureOf(e).kind == FailureKind.NETWORK
}

/** One entry in [timeoutsSeconds] per try, with [pausesMillis] between them. */
data class RetryPolicy(val timeoutsSeconds: List<Long>, val pausesMillis: List<Long>) {
    val attempts: Int get() = timeoutsSeconds.size

    fun pauseBefore(attempt: Int): Long = pausesMillis.getOrElse(attempt - 2) { pausesMillis.lastOrNull() ?: 0 }

    companion object {
        /** The timeout is how long the server may stay silent, TLS handshake included. */
        val DOWNLOAD = RetryPolicy(listOf(30, 45, 60, 60), listOf(1_000, 3_000, 6_000))

        /** The timeout covers the whole request. Short enough that the saved list appears soon when offline. */
        val TEXT = RetryPolicy(listOf(20, 30, 40), listOf(1_000, 3_000))

        val ONCE = RetryPolicy(listOf(20), emptyList())
    }
}

/**
 * Runs [block] until it succeeds, fails for a reason that a new try cannot fix, or the tries run out.
 * [onRetry] is called with the number of the try that is about to start (2 or more).
 */
suspend fun <T> retrying(
    policy: RetryPolicy,
    onRetry: (attempt: Int) -> Unit = {},
    block: suspend (timeoutSeconds: Long) -> T,
): T {
    var attempt = 1
    while (true) {
        try {
            return block(policy.timeoutsSeconds[attempt - 1])
        } catch (e: IOException) {
            // A cancelled call also ends in an IOException; that one must not be tried again.
            currentCoroutineContext().ensureActive()
            if (attempt >= policy.attempts || !isTransient(e)) throw e
        }
        attempt++
        onRetry(attempt)
        delay(policy.pauseBefore(attempt))
    }
}
