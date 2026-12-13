package com.jiugjk.iq33.feature.feed.data.datasource.remote

import com.jiugjk.iq33.feature.feed.domain.model.Category
import com.jiugjk.iq33.feature.feed.domain.model.CategorySource
import com.jiugjk.iq33.feature.feed.domain.model.QuestionDetail
import com.jiugjk.iq33.feature.feed.domain.model.QuestionSummary
import com.jiugjk.iq33.feature.feed.domain.model.QuestionPage
import com.jiugjk.iq33.library.network.IqApiEndpoints
import com.jiugjk.iq33.library.network.IqHtmlClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Fetches question lists, search results and question details.
 *
 * [IqHtmlClient] already moves the network I/O off the caller's thread, but the CPU work that
 * follows - Jsoup selector traversal, JSON parsing, rich-text conversion - would otherwise resume on
 * the caller's (main) thread and stall input and drawing on a large response. Every parse therefore
 * runs on [parsingDispatcher], making these suspend functions main-safe end to end.
 */
internal class QuestionRemoteDataSource(
    private val htmlClient: IqHtmlClient,
    private val htmlParser: QuestionHtmlParser,
    private val jsonParser: QuestionJsonParser,
    private val parsingDispatcher: CoroutineDispatcher,
    private val endpoints: IqApiEndpoints = IqApiEndpoints.DEFAULT,
) {
    suspend fun fetchQuestionList(
        category: Category,
        nextPageUrl: String?,
    ): QuestionPage {
        require(nextPageUrl == null || QuestionListLinks.isSafeListUrl(nextPageUrl, endpoints.baseUrl)) { "Invalid question list cursor" }
        val url = nextPageUrl ?: buildListUrl(category)
        val document = htmlClient.get(QuestionListLinks.withAppParam(url, endpoints.questionListAppParam))

        return withContext(parsingDispatcher) {
            val questions = htmlParser.parseQuestionSummaries(document)
            if (questions.isEmpty()) {
                QuestionPage(questions, null)
            } else {
                val advertisedNext = QuestionListLinks.nextPage(document, endpoints.baseUrl)
                val next = advertisedNext ?: QuestionListLinks.legacyNextPage(document, endpoints.baseUrl)
                QuestionPage(questions, next, isNextPageInferred = advertisedNext == null && next != null)
            }
        }
    }

    suspend fun fetchSearchResults(
        keyword: String,
        page: Int,
    ): List<QuestionSummary> {
        val document = htmlClient.get(endpoints.searchUrl(keyword, page))

        return withContext(parsingDispatcher) { htmlParser.parseQuestionSummaries(document) }
    }

    /**
     * Fetches the app-facing JSON variant of the question detail page (see [QuestionJsonParser]),
     * which carries real choices/stats rather than what HTML scraping alone could offer.
     */
    suspend fun fetchQuestionDetail(id: Long): QuestionDetail {
        // The `?p=3` switch is what makes this address serve JSON; it belongs to the fetch only.
        // The model carries the public page URL instead - see QuestionJsonParser.
        val rawJson = htmlClient.getText(endpoints.detailUrl(id))

        return withContext(parsingDispatcher) {
            jsonParser.parseQuestionDetail(rawJson, id)
                ?: throw IOException("Unexpected question detail response shape for id=$id")
        }
    }

    private fun buildListUrl(category: Category): String =
        when (val source = category.source) {
            CategorySource.QuestionList -> endpoints.questionList
            CategorySource.Latest -> endpoints.latestQuestions
            is CategorySource.Tag -> endpoints.tagUrl(source.path)
        }
}
