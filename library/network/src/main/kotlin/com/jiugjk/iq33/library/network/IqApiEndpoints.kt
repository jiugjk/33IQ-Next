package com.jiugjk.iq33.library.network

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URLEncoder
import java.security.MessageDigest

/**
 * The single route catalog for the 33IQ-compatible service.
 *
 * The service has no published third-party API contract, so routes and request formats remain the
 * ones already verified by this client. The origin and optional path prefix can be changed at
 * build time without scattering host-specific strings through features and session code.
 */
class IqApiEndpoints(
    baseUrl: String,
) {
    val base: HttpUrl =
        requireNotNull(baseUrl.trim().trimEnd('/').toHttpUrlOrNull()) {
            "Invalid IQ API base URL"
        }.also { url ->
            require(url.isHttps) { "IQ API base URL must use HTTPS" }
            require(url.username.isEmpty() && url.password.isEmpty()) { "IQ API base URL must not include credentials" }
            require(url.query == null && url.fragment == null) { "IQ API base URL must not include a query or fragment" }
        }

    val baseUrl: String = base.toString().trimEnd('/')
    val originUrl: String =
        base
            .newBuilder()
            .encodedPath("/")
            .build()
            .toString()
            .trimEnd('/')
    val host: String = base.host
    val isDefaultService = this.baseUrl == DEFAULT_BASE_URL

    // Separate sessions even for tenants on different paths of one reverse proxy. The original
    // public site keeps its existing storage names so installed users retain their history.
    private val storageSuffix =
        if (isDefaultService) {
            ""
        } else {
            val digest = MessageDigest.getInstance("SHA-256").digest(this.baseUrl.toByteArray())
            "_" + digest.joinToString("") { "%02x".format(it) }
        }
    val preferencesName = "iq_network_prefs$storageSuffix"
    val cookieStorageKey = "persisted_cookies_${host}_${base.port}$storageSuffix"
    val answerDatabaseName = "AnswerRecords$storageSuffix.db"
    val bookmarkDatabaseName = "Favourites$storageSuffix.db"

    val login = route(LOGIN_PATH)
    val search = route(SEARCH_PATH)
    val questionList = route(QUESTION_LIST_PATH)
    val latestQuestions = "$questionList?type=&tag=all&sort=new"
    val questionDetail = route(QUESTION_DETAIL_PATH)
    val guestProbe = route(GUEST_PROBE_PATH)
    val sessionRenewal = route(SESSION_RENEWAL_PATH)
    val submitAnswer = route(SUBMIT_ANSWER_PATH)
    val answerQuote = route(ANSWER_QUOTE_PATH)
    val answerPayment = route(ANSWER_PAYMENT_PATH)
    val answerReveal = route(ANSWER_REVEAL_PATH)
    val showTips = route(SHOW_TIPS_PATH)
    val showTipsBuy = route(SHOW_TIPS_BUY_PATH)
    val praise = route(PRAISE_PATH)
    val dailyTask = route(DAILY_TASK_PATH)
    val signIn = route(SIGN_IN_PATH)

    val pageCharset: String = PAGE_CHARSET
    val questionDetailAppParam: String = QUESTION_DETAIL_APP_P_PARAM
    val questionListAppParam: String = QUESTION_LIST_APP_P_PARAM
    val actionQuerySuffix: String = ACTION_QUERY_SUFFIX

    fun questionPageUrl(id: Long): String {
        require(id > 0) { "A question id must be positive" }
        return "$questionDetail/$id.html"
    }

    fun detailUrl(id: Long): String = "${questionPageUrl(id)}?p=$questionDetailAppParam"

    fun tagUrl(tag: String): String = "$baseUrl/tag/${encode(tag)}.html"

    fun searchUrl(
        keyword: String,
        page: Int,
    ): String {
        require(page > 0) { "Search pages start at one" }
        val pageParam = if (page > 1) "&page=$page" else ""
        return "$search?k=${encode(keyword)}&type=question&p=$questionListAppParam$pageParam"
    }

    fun probeUrl(time: Long): String = "$guestProbe?lang=zh-cn&p=3&time=$time"

    internal fun hasOrigin(url: HttpUrl): Boolean =
        url.isHttps && url.host == base.host && url.port == base.port && url.username.isEmpty() && url.password.isEmpty()

    private fun encode(value: String): String = URLEncoder.encode(value, pageCharset)

    private fun route(path: String): String = baseUrl + path

    companion object {
        const val DEFAULT_BASE_URL = "https://www.33iq.com"
        const val PAGE_CHARSET = "GBK"
        const val QUESTION_DETAIL_APP_P_PARAM = "3"
        const val QUESTION_LIST_APP_P_PARAM = "1"
        const val ACTION_QUERY_SUFFIX = "?p=1&lang=zh-cn"
        const val LOGIN_PATH = "/index/login"
        const val SEARCH_PATH = "/index/search"
        const val QUESTION_LIST_PATH = "/question/"
        const val QUESTION_DETAIL_PATH = "/question"
        const val GUEST_PROBE_PATH = "/app/taskall"
        const val SESSION_RENEWAL_PATH = "/"
        const val SUBMIT_ANSWER_PATH = "/index/commentdeal"
        const val ANSWER_QUOTE_PATH = "/index/showanswernew"
        const val ANSWER_PAYMENT_PATH = "/index/payforshowanswer"
        const val ANSWER_REVEAL_PATH = "/index/showanswertrue"
        const val SHOW_TIPS_PATH = "/index/showtips"
        const val SHOW_TIPS_BUY_PATH = "/index/showtipsbuy"
        const val PRAISE_PATH = "/index/praise"
        const val DAILY_TASK_PATH = "/member/gettask"
        const val SIGN_IN_PATH = "/index/signin"

        val DEFAULT = IqApiEndpoints(DEFAULT_BASE_URL)
    }
}
