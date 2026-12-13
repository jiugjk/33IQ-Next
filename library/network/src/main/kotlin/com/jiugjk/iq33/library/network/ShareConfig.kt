package com.jiugjk.iq33.library.network

import okhttp3.HttpUrl.Companion.toHttpUrl

/**
 * The one place a shareable 33IQ link is built.
 *
 * Every link this app hands out carries the same two tracking parameters, so they live here as
 * constants rather than being spelled out at each share entry point: a value that appears in more
 * than one string literal is a value that eventually disagrees with itself.
 *
 * It sits next to [IqApiEndpoints.questionPageUrl] - the plain page URL it builds on - so "which URL
 * does a question have" and "what do we append when sharing it" stay one decision in one file.
 */
object ShareConfig {
    /** Referrer id credited for questions opened through a link this app shared. */
    const val RRU_ID = "6470927"

    /** Marks the traffic as coming from the Android client. */
    const val SOURCE = "ard"

    private const val RRU_ID_PARAM = "rruID"
    private const val SOURCE_PARAM = "source"

    /**
     * The public question link to hand out, with this client's tracking parameters attached.
     *
     * Set each parameter once, preserving any unrelated query values.
     */
    fun questionShareUrl(questionId: Long): String =
        questionShareUrl(IqApiEndpoints(BuildConfig.IQ_API_BASE_URL).questionPageUrl(questionId))

    /** Adds the common tracking parameters to a public question page from the active API config. */
    fun questionShareUrl(questionPageUrl: String): String =
        questionPageUrl
            .toHttpUrl()
            .newBuilder()
            .setQueryParameter(RRU_ID_PARAM, RRU_ID)
            .setQueryParameter(SOURCE_PARAM, SOURCE)
            .build()
            .toString()
}
