package com.jiugjk.iq33.library.network

import android.content.SharedPreferences
import androidx.core.content.edit
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.util.concurrent.atomic.AtomicInteger

/*
 * A [CookieJar] that persists cookies (session id, remember-me token, ...) to [SharedPreferences] so
 * a logged-in session survives process death.
 *
 * Cookies are stored under their RFC 6265 identity - name + domain + path - rather than name alone,
 * so two cookies that differ only by path can coexist instead of overwriting each other. Reads go
 * through OkHttp's own [Cookie.matches], which applies the domain, path and Secure rules against the
 * request URL; the jar never sends a cookie to a URL it was not scoped to, even if a redirect leaves
 * the host this app normally talks to.
 *
 * Every read, mutation and persist runs under [lock]. OkHttp calls a jar from whichever IO thread is
 * running a call, so overlapping requests would otherwise iterate the map while another thread
 * mutates it, and interleave a "mutate, then persist" pair into a stale snapshot.
 */
class PersistentCookieJar(
    private val preferences: SharedPreferences,
    private val endpoints: IqApiEndpoints = IqApiEndpoints.DEFAULT,
) : CookieJar {
    private val lock = Any()
    private val epoch = AtomicInteger(0)

    // Guarded by lock.
    private val cookies = mutableMapOf<CookieKey, Cookie>()

    init {
        synchronized(lock) { restore() }
    }

    fun currentEpoch(): Int = epoch.get()

    /**
     * Drops every cookie and rejects in-flight responses whose [CookieEpochInterceptor] captured an
     * older epoch, so a logout cannot be undone by a late Set-Cookie.
     */
    fun invalidate() {
        epoch.incrementAndGet()
        clear()
    }

    override fun saveFromResponse(
        url: HttpUrl,
        cookies: List<Cookie>,
    ) {
        if (cookies.isEmpty() || !endpoints.hasOrigin(url)) return

        val requestEpoch = CookieEpochInterceptor.epochForCurrentCall()

        synchronized(lock) {
            if (requestEpoch != null && requestEpoch != epoch.get()) return

            cookies.forEach { cookie ->
                if (cookie.expiresAt <= System.currentTimeMillis()) {
                    this.cookies.remove(cookie.key())
                } else {
                    this.cookies[cookie.key()] = cookie
                }
            }

            persist()
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        if (!endpoints.hasOrigin(url)) return emptyList()
        val now = System.currentTimeMillis()

        return synchronized(lock) {
            val expiredKeys = cookies.filterValues { cookie -> cookie.expiresAt <= now }.keys.toList()

            if (expiredKeys.isNotEmpty()) {
                expiredKeys.forEach { cookies.remove(it) }
                persist()
            }

            cookies.values.filter { cookie -> cookie.matches(url) }
        }
    }

    /**
     * When the longest-lived credential in the jar lapses, or null when there is none left.
     *
     * A session cookie carries no Expires/Max-Age, so OkHttp reports it as non-persistent - it is
     * the short-lived half of the pair, and the half whose expiry is what logs this app out. What
     * survives it is whatever 33IQ set with an expiry at login (its remember-me token), and that is
     * what a session can be rebuilt from without keeping the user's password anywhere.
     *
     * Matched by shape rather than by cookie name on purpose: the capture this module was written
     * from never named 33IQ's remember-me cookie, so a name here would be a guess that fails
     * silently - and goes on failing silently if the site ever renames it.
     */
    fun credentialExpiry(): Long? {
        val now = System.currentTimeMillis()

        return synchronized(lock) {
            cookies.values.filter { cookie -> cookie.persistent && cookie.expiresAt > now }.maxOfOrNull { it.expiresAt }
        }
    }

    /** Whether the jar still holds a credential that outlives this app's process. */
    fun hasCredential(): Boolean = credentialExpiry() != null

    fun clear() {
        synchronized(lock) {
            cookies.clear()
            preferences.edit {
                remove(endpoints.cookieStorageKey)
                if (endpoints.isDefaultService) remove(LEGACY_PREF_KEY_COOKIES)
            }
        }
    }

    // Must be called while holding lock.
    private fun persist() {
        val serialized = cookies.values.joinToString(separator = COOKIE_SEPARATOR) { it.toString() }

        preferences.edit {
            putString(endpoints.cookieStorageKey, serialized)
            if (endpoints.isDefaultService) remove(LEGACY_PREF_KEY_COOKIES)
        }
    }

    // Must be called while holding lock.
    private fun restore() {
        val legacy = if (endpoints.isDefaultService) preferences.getString(LEGACY_PREF_KEY_COOKIES, null) else null
        val serialized = preferences.getString(endpoints.cookieStorageKey, legacy) ?: return
        val url = endpoints.base
        val now = System.currentTimeMillis()

        serialized
            .split(COOKIE_SEPARATOR)
            .filter { it.isNotBlank() }
            .mapNotNull { cookieString -> runCatching { Cookie.parse(url, cookieString) }.getOrNull() }
            // A cookie that expired while the app was closed is not a session - dropping it here
            // keeps an expired jar from looking like a live one.
            .filter { cookie -> cookie.expiresAt > now }
            .forEach { cookie -> cookies[cookie.key()] = cookie }

        persist()
    }

    private fun Cookie.key() = CookieKey(name = name, domain = domain, path = path)

    private data class CookieKey(
        val name: String,
        val domain: String,
        val path: String,
    )

    private companion object {
        const val LEGACY_PREF_KEY_COOKIES = "persisted_cookies"
        const val COOKIE_SEPARATOR = "\n"
    }
}
