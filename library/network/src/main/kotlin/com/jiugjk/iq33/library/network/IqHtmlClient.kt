package com.jiugjk.iq33.library.network

import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.Call
import okhttp3.Callback
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okhttp3.Response
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.IOException
import java.net.URLEncoder
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Thrown when 33IQ redirects a request to its login page instead of serving the requested content.
 *
 * The message is a diagnostic, not UI copy - callers map this type to their own localised text.
 */
class IqLoginRequiredException : IOException("33IQ served its login wall instead of the requested content")

/**
 * Rebuilds an expired 33IQ session from the remember-me cookie, with no stored password to do it
 * with.
 *
 * Implemented by `SessionManager`, which [IqHtmlClient] holds as a provider rather than as a
 * reference because the two own each other: the manager sends its probes and its renewal through
 * the client, and the client asks the manager to re-authenticate whenever one of its own requests
 * comes back as the login wall.
 */
fun interface SessionRecovery {
    /** Restores the session, reporting whether the request that hit the wall is worth repeating. */
    suspend fun recoverSession(): Boolean
}

/**
 * Thin HTTP client around [OkHttpClient] used to fetch and parse 33IQ's server-rendered pages.
 *
 * 33IQ has no public JSON API, so this app works by requesting the same HTML pages a mobile browser
 * would get and parsing them with Jsoup. The site's pages are served as GBK (not UTF-8), which is
 * handled explicitly here since OkHttp/Jsoup both default to UTF-8.
 *
 * Every call is bound to its coroutine: cancelling the caller aborts the HTTP call instead of
 * leaving it to run to completion on an IO thread with nobody waiting for - or wanting - its result.
 */
class IqHtmlClient(
    private val okHttpClient: OkHttpClient,
    private val endpoints: IqApiEndpoints = IqApiEndpoints.DEFAULT,
    private val sessionRecovery: () -> SessionRecovery? = { null },
) {
    private val actionClient by lazy {
        okHttpClient
            .newBuilder()
            .retryOnConnectionFailure(false)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    suspend fun get(
        url: String,
        allowSessionRecovery: Boolean = true,
    ): Document {
        val request =
            Request
                .Builder()
                .url(url)
                .cacheControl(CacheControl.FORCE_NETWORK)
                .get()
                .build()

        return withSessionRecovery(allowSessionRecovery) {
            execute(request) { response ->
                val html = decodeGbk(response.body.bytes())
                val document = Jsoup.parse(html, response.request.url.toString())

                if (isLoginWall(document)) throw IqLoginRequiredException()

                document
            }
        }
    }

    /** Raw text response (e.g. for the JSON login endpoint) rather than a parsed HTML [Document]. */
    suspend fun postFormForText(
        url: String,
        params: Map<String, String>,
    ): String {
        val encodedBody = params.entries.joinToString("&") { (key, value) -> "${encodeGbk(key)}=${encodeGbk(value)}" }
        val request =
            Request
                .Builder()
                .url(url)
                .post(encodedBody.toRequestBody(FORM_MEDIA_TYPE).oneShot())
                .build()

        return execute(request, actionClient) { response ->
            val text = decodeGbk(response.body.bytes())

            if (isLoginWallText(text)) throw IqLoginRequiredException()

            text
        }
    }

    /** Browser AJAX form: UTF-8 request fields, GBK response, matching the captured web protocol. */
    suspend fun postWebFormForText(
        url: String,
        params: Map<String, String>,
    ): String {
        val form = FormBody.Builder().apply { params.forEach { (name, value) -> add(name, value) } }.build()
        val request =
            Request
                .Builder()
                .url(url)
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Origin", endpoints.originUrl)
                .header("Referer", "${endpoints.originUrl}/")
                .post(form.oneShot())
                .build()
        return execute(request, actionClient) { response ->
            val text = decodeGbk(response.body.bytes())
            if (isLoginWallText(text)) throw IqLoginRequiredException()
            text
        }
    }

    /**
     * Raw text response for 33IQ's app-facing JSON endpoints (e.g. `/question/<id>.html?p=3`,
     * `/app/taskall`). These are the *same* URLs the public website serves as HTML, but adding the
     * right `p` query parameter (confirmed from a captured app session, value differs per
     * endpoint) flips the response to plain JSON.
     */
    suspend fun getText(
        url: String,
        allowSessionRecovery: Boolean = true,
    ): String {
        val request =
            Request
                .Builder()
                .url(url)
                .cacheControl(CacheControl.FORCE_NETWORK)
                .get()
                .build()

        return withSessionRecovery(allowSessionRecovery) {
            execute(request) { response ->
                val text = decodeGbk(response.body.bytes())

                if (isLoginWallText(text)) throw IqLoginRequiredException()

                text
            }
        }
    }

    /**
     * Runs [request], and on 33IQ's login wall lets [SessionRecovery] rebuild the session from the
     * remember-me cookie before sending it once more.
     *
     * Only the two GETs above go through here, and only they ever will: a POST that reached the
     * wall may still have been acted on - the answer, hint and payment endpoints are not idempotent
     * and [postWebFormForText] goes out of its way to make its body one-shot - so a POST keeps
     * failing outright rather than being replayed against a freshly restored session.
     *
     * [allowSessionRecovery] is how the recovery itself avoids calling itself: `SessionManager`
     * sends its probe and its renewal with recovery off, so the wall those two run into is an
     * answer ("the remember-me cookie is dead") rather than the start of another recovery.
     */
    private suspend fun <T> withSessionRecovery(
        allowSessionRecovery: Boolean,
        request: suspend () -> T,
    ): T =
        try {
            request()
        } catch (loginWall: IqLoginRequiredException) {
            if (!allowSessionRecovery || sessionRecovery()?.recoverSession() != true) throw loginWall

            request()
        }

    /**
     * Enqueues the call and cancels it from [CancellableContinuation.invokeOnCancellation], which
     * runs as soon as the coroutine enters Cancelling - unlike [Job.invokeOnCompletion], which waits
     * until a blocking [Call.execute] has already finished reading the body.
     */
    private suspend fun <T> execute(
        request: Request,
        client: OkHttpClient = okHttpClient,
        readResponse: (Response) -> T,
    ): T {
        coroutineContext.ensureActive()

        return withContext(Dispatchers.IO) {
            suspendCancellableCoroutine { continuation ->
                val call = client.newCall(request)

                continuation.invokeOnCancellation { call.cancel() }

                call.enqueue(ResponseCallback(continuation, readResponse))
            }
        }
    }

    private inner class ResponseCallback<T>(
        private val continuation: CancellableContinuation<T>,
        private val readResponse: (Response) -> T,
    ) : Callback {
        override fun onFailure(
            call: Call,
            e: IOException,
        ) {
            continuation.resumeIfActive(
                if (call.isCanceled()) CancellationException("HTTP call cancelled", e) else e,
            )
        }

        override fun onResponse(
            call: Call,
            response: Response,
        ) {
            response.use { body ->
                val outcome =
                    runCatching {
                        check(continuation.isActive)
                        body.checkSuccessful()
                        readResponse(body)
                    }
                outcome.fold(
                    onSuccess = { value -> if (continuation.isActive) continuation.resume(value) },
                    onFailure = { error -> continuation.resumeIfActive(error) },
                )
            }
        }
    }

    private fun <T> CancellableContinuation<T>.resumeIfActive(error: Throwable) {
        if (isActive) resumeWithException(error)
    }

    private fun isLoginWall(document: Document): Boolean = document.title().contains("用户登录") || document.selectFirst(".login-card") != null

    /**
     * JSON payloads (question detail, probes, action endpoints) are never a login wall, even when a
     * riddle's body happens to contain the words "用户登录". Only HTML-shaped responses are checked.
     */
    private fun isLoginWallText(text: String): Boolean {
        val trimmed = text.trimStart()

        if (trimmed.startsWith("{") || trimmed.startsWith("[")) return false

        return text.contains("用户登录") || text.contains("login-card")
    }

    private fun Response.checkSuccessful() {
        if (!isSuccessful) throw IOException("HTTP $code")
    }

    private companion object {
        val FORM_MEDIA_TYPE = "application/x-www-form-urlencoded".toMediaType()
    }
}

/** 33IQ serves and expects GBK for its server-rendered pages and app-protocol forms. */
private fun decodeGbk(bytes: ByteArray): String = String(bytes, charset(IqApiEndpoints.PAGE_CHARSET))

private fun encodeGbk(value: String): String = URLEncoder.encode(value, IqApiEndpoints.PAGE_CHARSET)

/** Prevent a form from being submitted twice by HTTP redirects, authentication or recovery. */
private fun RequestBody.oneShot(): RequestBody {
    val original = this
    return object : RequestBody() {
        override fun contentType() = original.contentType()

        override fun contentLength() = original.contentLength()

        override fun writeTo(sink: BufferedSink) = original.writeTo(sink)

        override fun isOneShot() = true
    }
}
