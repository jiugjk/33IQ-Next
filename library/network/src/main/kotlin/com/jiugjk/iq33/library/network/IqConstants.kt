package com.jiugjk.iq33.library.network

/*
 * 33IQ (https://www.33iq.com) has no official public API. These constants and the rest of this
 * module were derived from two sources:
 *
 * 1. The publicly served HTML/JS of the mobile-optimized website (the site itself renders pages
 *    server-side using the GBK encoding declared in its own <meta charset>).
 * 2. A HAR capture of the real Android app's traffic, provided by the project owner. It revealed
 *    that several of the *same* URLs the website serves as HTML instead return rich JSON when an
 *    extra `p` query parameter (a per-endpoint "platform"-ish flag, exact meaning unconfirmed) is
 *    present, e.g. `/question/<id>.html?p=3`. This was verified live against the real server before
 *    being relied on here - see [QUESTION_DETAIL_APP_P_PARAM].
 *
 * This client is an unofficial, personal-learning project and is not affiliated with 33IQ.
 */
object IqConstants {
    /** Compile-time compatibility values. Production requests use the configured [IqApiEndpoints]. */
    const val BASE_URL = IqApiEndpoints.DEFAULT_BASE_URL

    // The site's server-rendered HTML is served as GBK, not UTF-8.
    const val PAGE_CHARSET = IqApiEndpoints.PAGE_CHARSET

    const val LOGIN_URL = "$BASE_URL${IqApiEndpoints.LOGIN_PATH}"
    const val SEARCH_URL = "$BASE_URL${IqApiEndpoints.SEARCH_PATH}"
    const val QUESTION_LIST_URL = "$BASE_URL${IqApiEndpoints.QUESTION_LIST_PATH}"
    const val QUESTION_DETAIL_URL = "$BASE_URL${IqApiEndpoints.QUESTION_DETAIL_PATH}"

    // Confirmed live: GET $QUESTION_DETAIL_URL/<id>.html?p=3 returns a JSON array (not HTML) with
    // the full question payload (choices, tags, stats, ...). See QuestionJsonParser.
    const val QUESTION_DETAIL_APP_P_PARAM = IqApiEndpoints.QUESTION_DETAIL_APP_P_PARAM

    // Confirmed live (2026-09): 33IQ now puts a Geetest "安全验证" captcha page in front of its
    // server-rendered list pages (/question/, /tag/<name>.html, /tag/<name>/<n>.html) - unless the
    // request carries the app's non-empty `p` flag, which is how the official app keeps working. With
    // `p=1` the same URLs still serve the ordinary list HTML. See QuestionListLinks.withAppParam.
    const val QUESTION_LIST_APP_P_PARAM = IqApiEndpoints.QUESTION_LIST_APP_P_PARAM

    // The app's own "am I logged in" signal: this endpoint replies {"status":"guest"} for guests
    // and (presumably) real task data otherwise - confirmed live for the guest case.
    const val GUEST_PROBE_URL = "$BASE_URL${IqApiEndpoints.GUEST_PROBE_PATH}"

    // Where SessionManager sends a request carrying the remember-me cookie so 33IQ can hand back a
    // fresh session (and, on a site that re-issues it, a fresh remember-me cookie).
    //
    // UNCONFIRMED: no capture of this site's remember-me handling was ever taken, so which URL
    // performs the exchange is a guess. The site root is the choice most likely to work, because a
    // server-rendered page is what runs the site's own auth middleware, and because the login wall
    // it serves once the token is dead is exactly the "stop retrying" answer the client needs. If a
    // capture ever shows a dedicated endpoint, this constant is the only thing that changes.
    const val SESSION_RENEWAL_URL = "$BASE_URL${IqApiEndpoints.SESSION_RENEWAL_PATH}"

    // Answer-submission / paid-reveal endpoints, confirmed from a follow-up HAR capture of a real
    // logged-in Android app session actually submitting answers, buying hints and viewing answers.
    // All take a single `q_id` (or, for submission, `id`) form field. See AnswerRemoteDataSource.
    //
    // Every one of them was called by the real app with `?p=1&lang=zh-cn` on the URL (in addition to
    // the form body) - unlike the question-detail endpoint's `p=3`, this `p=1` was identical across
    // all of these action endpoints. An earlier version of this client dropped it, which broke every
    // one of these calls at runtime ("网络异常" from a real user report) - so it's required, not just
    // cosmetic like the `time=<cache-busting timestamp>` param the real app also adds.
    const val ACTION_QUERY_SUFFIX = IqApiEndpoints.ACTION_QUERY_SUFFIX

    // Submits an answer. Despite the name/shape (it is 33IQ's generic "post a comment" endpoint,
    // reused for answers via isanswer=1), this is confirmed to score the account and reject a
    // second submission for the same question with {"status":"repeat"}.
    const val SUBMIT_ANSWER_URL = "$BASE_URL${IqApiEndpoints.SUBMIT_ANSWER_PATH}"

    // Web quote/payment/reveal sequence confirmed by the supplied HAR and public index.js.
    // These web requests do not use ACTION_QUERY_SUFFIX. Never use payment/reveal as a history probe.
    const val ANSWER_QUOTE_URL = "$BASE_URL${IqApiEndpoints.ANSWER_QUOTE_PATH}"
    const val ANSWER_PAYMENT_URL = "$BASE_URL${IqApiEndpoints.ANSWER_PAYMENT_PATH}"
    const val ANSWER_REVEAL_URL = "$BASE_URL${IqApiEndpoints.ANSWER_REVEAL_PATH}"

    // Paid-hint flow: showtipsbuy returns a price quote (with separate normal/member/life-member
    // 学识 costs), showtips returns the actual hint text.
    const val SHOW_TIPS_URL = "$BASE_URL${IqApiEndpoints.SHOW_TIPS_PATH}"
    const val SHOW_TIPS_BUY_URL = "$BASE_URL${IqApiEndpoints.SHOW_TIPS_BUY_PATH}"

    // Praises ("点赞") a question. Confirmed live: form body `q_id=<id>&type=question`, replies
    // `{"status":"success","num":"<new upvote count>"}`.
    const val PRAISE_URL = "$BASE_URL${IqApiEndpoints.PRAISE_PATH}"

    // Daily check-in, captured from a logged-in web session (not the official Android app HAR):
    // POST /member/gettask with tasktype=lottery&reason=, then POST /index/signin with an empty
    // body. The capture only asserted HTTP 200, so response `status` strings are unconfirmed - see
    // DailyCheckIn. These are the website's own AJAX URLs; they do not take ACTION_QUERY_SUFFIX.
    const val DAILY_TASK_URL = "$BASE_URL${IqApiEndpoints.DAILY_TASK_PATH}"
    const val SIGN_IN_URL = "$BASE_URL${IqApiEndpoints.SIGN_IN_PATH}"

    const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/126.0.0.0 Mobile Safari/537.36 33iqNext/1.0"

    /** The page a browser renders for a question - what a share link must point at, not the JSON API URL. */
    fun questionPageUrl(id: Long): String = IqApiEndpoints.DEFAULT.questionPageUrl(id)
}
