package com.jiugjk.iq33.feature.feed.data.datasource.remote

import com.jiugjk.iq33.feature.feed.domain.model.Category
import com.jiugjk.iq33.feature.feed.domain.model.QuestionPage
import com.jiugjk.iq33.feature.feed.domain.model.QuestionType
import com.jiugjk.iq33.feature.feed.presentation.paging.mergeUniqueById
import com.jiugjk.iq33.library.network.IqHtmlClient
import com.jiugjk.iq33.library.network.IqLoginRequiredException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.amshove.kluent.shouldBeEqualTo
import org.amshove.kluent.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import java.io.IOException

class CapturedResponseReplayTest {
    private val tag = "/tag/%C2%DF%BC%AD%CB%BC%CE%AC"
    private val latest = "/question/?type=&tag=all&sort=new"
    private val featured = "/question/?p=1"
    private val login = "/index/search?k=%C2%DF%BC%AD&type=question&p=1"
    private val logic = Category.DEFAULT_CATEGORIES.first { it.id == "logic" }

    private fun client(files: Map<String, String>): IqHtmlClient {
        val http =
            OkHttpClient
                .Builder()
                .addInterceptor { chain ->
                    val request = chain.request()
                    val path = request.url.toString().removePrefix("https://www.33iq.com")
                    val file = files[path] ?: throw IOException("No such response for $path")
                    if (request.method != "GET") throw IOException("Only GET is supported")
                    Response
                        .Builder()
                        .request(request)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(
                            requireNotNull(javaClass.getResource("/protocol/$file"))
                                .readText()
                                .toByteArray(charset("GBK"))
                                .toResponseBody("text/html; charset=gbk".toMediaType()),
                        ).build()
                }.build()
        return IqHtmlClient(http)
    }

    private fun source(vararg files: Pair<String, String>) =
        QuestionRemoteDataSource(client(mapOf(*files)), QuestionHtmlParser(), QuestionJsonParser(), Dispatchers.Default)

    private suspend fun QuestionRemoteDataSource.twoPages(
        category: Category,
        total: Int,
    ): QuestionPage {
        val one = fetchQuestionList(category, null)
        val two = fetchQuestionList(category, requireNotNull(one.nextPageUrl))
        listOf(one, two).forEach { page ->
            page.questions.size shouldBeEqualTo 15
            page.isNextPageInferred shouldBeEqualTo false
            (page.nextPageUrl != null) shouldBeEqualTo true
            page.questions.all { it.id > 0 && it.title.isNotBlank() && !it.title.contains('�') && it.tags.isNotEmpty() } shouldBeEqualTo
                true
        }
        val merged = mergeUniqueById(one.questions, two.questions) { it.id }
        merged.first.size shouldBeEqualTo total
        merged.second shouldBeEqualTo true
        return one
    }

    @Test
    fun mobileFeatured() =
        runTest {
            val page = source(featured to "mobile.html", "/question/?page=2&p=1" to "mobile-page2.html").twoPages(Category.FEATURED, 20)
            page.questions.first().id shouldBeEqualTo 598_468L
            page.questions.first().tags shouldBeEqualTo listOf("知识百科", "文史知识")
            page.questions.first().upvoteCount shouldBeEqualTo 7
        }

    @Test
    fun desktopFeatured() =
        runTest {
            val page = source(featured to "feed.html", "/question/?page=2&p=1" to "feed2.html").twoPages(Category.FEATURED, 20)
            page.questions.first().id shouldBeEqualTo 598_468L
        }

    @Test
    fun mobileLatest() =
        runTest {
            val page = source("$latest&p=1" to "mobile-new.html", "$latest&page=2&p=1" to "latest2.html").twoPages(Category.ALL, 30)
            page.nextPageUrl shouldBeEqualTo "https://www.33iq.com$latest&page=2"
        }

    @Test
    fun tagAndCounts() =
        runTest {
            val page = source("$tag.html?p=1" to "mobile-tag.html", "$tag/2.html?p=1" to "tag2.html").twoPages(logic, 28)
            val desktop = source("$tag.html?p=1" to "tag.html").fetchQuestionList(logic, null)
            desktop.questions.map { it.id } shouldBeEqualTo page.questions.map { it.id }
            val summary = page.questions.first { it.id == 800L }
            summary.commentCount shouldBeEqualTo 146
            summary.upvoteCount shouldBeEqualTo 3_000
            summary.upvotesApproximate shouldBeEqualTo true
            val detail = source("/question/800.html?p=3" to "discussion.json").fetchQuestionDetail(800)
            detail.commentCount shouldBeEqualTo summary.commentCount
            detail.upvoteCount shouldBeEqualTo desktop.questions.first { it.id == 800L }.upvoteCount
            detail.upvoteCount shouldBeEqualTo 3_751
        }

    @Test
    fun detailTypes() =
        runTest {
            val data = source("/question/589144.html?p=3" to "detail.json", "/question/598468.html?p=3" to "choice.json")
            val wordBank = data.fetchQuestionDetail(589_144)
            wordBank.questionType shouldBeEqualTo QuestionType.WORD_BANK
            wordBank.answerLength shouldBeEqualTo 1
            wordBank.answerCandidates.size shouldBeEqualTo 24
            val choice = data.fetchQuestionDetail(598_468)
            choice.questionType shouldBeEqualTo QuestionType.CHOICE
            choice.choices.size shouldBeEqualTo 4
            choice.commentCount shouldBeEqualTo 0
            choice.upvoteCount shouldBeEqualTo 7
            choice.sourceUrl shouldBeEqualTo "https://www.33iq.com/question/598468.html"
        }

    @Test
    fun guest() =
        runTest {
            for (file in listOf("mobile-search.html", "search.html")) {
                val error = runCatching { source(login to file).fetchSearchResults("逻辑", 1) }.exceptionOrNull()
                error shouldBeInstanceOf IqLoginRequiredException::class
            }
            val path = "/app/taskall?lang=zh-cn&p=3"
            client(mapOf(path to "guest.json")).getText("https://www.33iq.com$path").trim() shouldBeEqualTo """{"status":"guest"}"""
        }
}
