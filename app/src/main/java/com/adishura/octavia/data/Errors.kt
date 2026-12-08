package com.adishura.octavia.data

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** An HTTP error from GitHub, already turned into a message people can read. */
class GitHubException(val code: Int, message: String) : IOException(message)

/** No network and nothing saved for this page. */
class OfflineException : IOException("You're offline and this page hasn't been saved yet.")

/**
 * Turns a failed GitHub response into a readable message.
 * Pure function so it can be unit-tested on the JVM.
 */
fun httpErrorMessage(
    code: Int,
    apiMessage: String?,
    rateRemaining: String?,
    rateResetEpochSec: String?,
    retryAfterSec: String?,
): String = when {
    code == 401 -> "Your token has expired or was revoked. Please sign in again."
    (code == 403 || code == 429) && rateRemaining == "0" -> {
        val reset = rateResetEpochSec?.toLongOrNull()?.let {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it * 1000))
        }
        "GitHub's hourly limit is used up." + (reset?.let { " It resets at $it." } ?: "")
    }
    (code == 403 || code == 429) && retryAfterSec != null ->
        "GitHub asked us to slow down. Try again in ${retryAfterSec}s."
    code == 403 -> apiMessage ?: "You don't have access to this."
    code == 404 -> "Not found. It may be private or deleted."
    code == 409 -> "The file changed on GitHub meanwhile. Try again."
    code == 413 -> "This file is too large for GitHub to accept here."
    code == 422 -> apiMessage ?: "GitHub couldn't process this request."
    code >= 500 -> "GitHub is having trouble right now (HTTP $code). Try again shortly."
    else -> apiMessage ?: "HTTP $code"
}

/** Message for any exception thrown while loading. */
fun friendly(e: Throwable): String = when (e) {
    is GitHubException -> e.message ?: "HTTP ${e.code}"
    is OfflineException -> e.message!!
    is UnknownHostException -> "You're offline. Check your connection."
    is SocketTimeoutException -> "GitHub took too long to answer. Try again."
    is IOException -> "Network error: ${e.message ?: e.javaClass.simpleName}"
    is kotlinx.serialization.SerializationException -> "Couldn't read GitHub's reply."
    else -> e.message ?: e.javaClass.simpleName
}
