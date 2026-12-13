package com.jiugjk.iq33.feature.feed.data.datasource.remote

import com.jiugjk.iq33.library.network.IqApiEndpoints
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.nodes.Document

/** Prefer advertised same-list links; otherwise the old client's `?page=N` on the current URL. */
internal object QuestionListLinks {
    private val NEXT_LABELS = setOf("下一页", "下一页 »", "下页", "next", ">", ">>", "›", "»")
    private val DETAIL_PATH = Regex("/question/\\d+\\.html")
    private const val APP_PARAM = "p"

    /**
     * The URL actually requested for a list page: [url] plus the app's `p` flag, without which 33IQ
     * answers with its captcha wall (see IqApiEndpoints.QUESTION_LIST_APP_P_PARAM). The flag is a
     * transport detail only - cursors handed out by this object never carry it.
     */
    fun withAppParam(
        url: String,
        appParamValue: String = IqApiEndpoints.QUESTION_LIST_APP_P_PARAM,
    ): String =
        url
            .toHttpUrlOrNull()
            ?.newBuilder()
            ?.setQueryParameter(APP_PARAM, appParamValue)
            ?.build()
            ?.toString() ?: url

    fun nextPage(
        document: Document,
        baseUrl: String = IqApiEndpoints.DEFAULT_BASE_URL,
    ): String? {
        val current = currentListUrl(document) ?: return null
        val candidates = document.select("a[rel=next], link[rel=next], .pagination a[href], .pager a[href], .page a[href]")
        val explicit =
            candidates.filter { link ->
                "next" in link.attr("rel").lowercase().split(Regex("\\s+")) ||
                    listOf(link.text(), link.attr("title"), link.attr("aria-label")).any { it.trim().lowercase() in NEXT_LABELS }
            }
        val following =
            document.select(
                ".pagination .active + li a[href], .pagination .current + a[href], .pagination .current + li a[href]",
            )
        // Captured tag HTML uses ">" for the LAST page (e.g. 932), not the next page.
        // A declared rel=next wins; otherwise prefer the current page's immediate successor.
        val declaredNext = document.select("a[rel=next], link[rel=next]")
        return (declaredNext + following + explicit)
            .asSequence()
            .filterNot { link ->
                link.attr("href").isBlank() || link.hasClass("disabled") ||
                    link.parent()?.hasClass("disabled") == true || link.attr("aria-disabled") == "true"
            }.mapNotNull { link ->
                current
                    .resolve(link.attr("href"))
                    ?.newBuilder()
                    ?.removeAllQueryParameters(APP_PARAM)
                    ?.fragment(null)
                    ?.build()
                    ?.toString()
            }.firstOrNull { url ->
                isSafeListUrl(url, baseUrl) && url !=
                    current
                        .newBuilder()
                        .fragment(null)
                        .build()
                        .toString()
            }
    }

    /**
     * Old client always requested `$listUrl?page=N`. Keep that when the HTML has no usable next
     * link — including pages whose pagination points off-list (e.g. `/24h/2.html`) or only has a
     * last-page arrow. Do not invent cursor parameters. Caller must skip empty pages and stop on
     * duplicate-only replies.
     */
    @Suppress("ReturnCount") // Fail closed at each URL/page-number validation boundary.
    fun legacyNextPage(
        document: Document,
        baseUrl: String = IqApiEndpoints.DEFAULT_BASE_URL,
    ): String? {
        val current = currentListUrl(document) ?: return null
        if (!isSafeListUrl(current.toString(), baseUrl) || current.queryParameterNames.any { it != "page" }) return null
        val values = current.queryParameterValues("page")
        val page = if (values.isEmpty()) 1 else values.singleOrNull()?.toIntOrNull() ?: return null
        if (page < 1 || page == Int.MAX_VALUE) return null

        return current
            .newBuilder()
            .setQueryParameter("page", (page + 1).toString())
            .fragment(null)
            .build()
            .toString()
    }

    /** The page's own URL minus the transport-only `p` flag [withAppParam] added to the request. */
    private fun currentListUrl(document: Document): HttpUrl? =
        document
            .location()
            .toHttpUrlOrNull()
            ?.newBuilder()
            ?.removeAllQueryParameters(APP_PARAM)
            ?.build()

    fun isSafeListUrl(
        value: String,
        baseUrl: String = IqApiEndpoints.DEFAULT_BASE_URL,
    ): Boolean {
        val url = value.toHttpUrlOrNull() ?: return false
        val expectedOrigin = baseUrl.toHttpUrlOrNull() ?: return false
        val basePath = expectedOrigin.encodedPath.trimEnd('/')
        val pathWithinBase =
            when {
                basePath.isEmpty() -> url.encodedPath
                url.encodedPath == basePath -> "/"
                url.encodedPath.startsWith("$basePath/") -> url.encodedPath.removePrefix(basePath)
                else -> ""
            }
        return url.scheme == "https" && url.host == expectedOrigin.host &&
            url.port == expectedOrigin.port && url.username.isEmpty() && url.password.isEmpty() &&
            (pathWithinBase.startsWith("/question/") || pathWithinBase.startsWith("/tag/")) &&
            !DETAIL_PATH.matches(pathWithinBase)
    }
}
