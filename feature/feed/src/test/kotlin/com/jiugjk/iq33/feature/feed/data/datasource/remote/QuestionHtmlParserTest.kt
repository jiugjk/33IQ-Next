package com.jiugjk.iq33.feature.feed.data.datasource.remote

import org.amshove.kluent.shouldBeEmpty
import org.amshove.kluent.shouldBeEqualTo
import org.amshove.kluent.shouldBeInstanceOf
import org.jsoup.Jsoup
import org.junit.jupiter.api.Test

class QuestionHtmlParserTest {
    private val sut = QuestionHtmlParser()

    @Test
    fun `mobile cards provide rich titles categories and abbreviated counts without duplicate ids`() {
        val html = requireNotNull(javaClass.getResource("/protocol/parser-mobile.html")).readText()
        val questions = sut.parseQuestionSummaries(Jsoup.parse(html))
        questions.map { it.id } shouldBeEqualTo listOf(42L, 43L)
        questions.first().title shouldBeEqualTo "甲 & 乙"
        questions.first().tags shouldBeEqualTo listOf("逻辑思维", "推理")
        questions.first().upvoteCount shouldBeEqualTo 3_000
        questions.first().upvotesApproximate shouldBeEqualTo true
        questions.first().commentCount shouldBeEqualTo 146
        questions.first().commentsApproximate shouldBeEqualTo false
        questions.last().title shouldBeEqualTo "看图"
        questions.last().upvoteCount shouldBeEqualTo 10_000
    }

    @Test
    fun `desktop cards use metadata and do not include answers or surrounding page controls`() {
        val html = requireNotNull(javaClass.getResource("/protocol/parser-desktop.html")).readText()
        val result = sut.parseQuestionSummaries(Jsoup.parse(html)).single()
        result.id shouldBeEqualTo 55L
        result.title shouldBeEqualTo "图形 有几条边？"
        result.tags shouldBeEqualTo listOf("数学天地", "几何", "计数")
        result.upvoteCount shouldBeEqualTo 3_751
        result.commentCount shouldBeEqualTo 146
        result.upvotesApproximate shouldBeEqualTo false
    }

    @Test
    fun `a changed card structure or a broken id is not mistaken for an empty result`() {
        listOf(
            "<article><a href='/question/55.html'>新版标题</a></article>",
            "<a class='wapui-feed-item' href='/question/3.html'>缺少标题容器</a>",
            "<a class='wapui-feed-item' href='/question/0.html'><span itemprop='name'>无效题号</span></a>",
            "<div class='wapui-feed'><section>新版卡片</section></div>",
            "<div class='question' id='question_1'>缺少内容</div>",
        ).forEach { html ->
            val page = Jsoup.parse("<title>精选题目</title>$html<div class='pagination'></div>")
            runCatching { sut.parseQuestionSummaries(page) }.exceptionOrNull() shouldBeInstanceOf UnexpectedPageException::class
        }
    }

    @Test
    fun `a recognised empty list page is empty rather than a parse failure`() {
        val document = Jsoup.parse("<html><head><title>精选题目</title></head><body><div class='pagination'></div></body></html>")

        sut.parseQuestionSummaries(document).shouldBeEmpty()
    }

    @Test
    fun `an unrelated page is not reported as an empty list`() {
        val document = Jsoup.parse("<html><head><title>出错了</title></head><body><p>维护中</p></body></html>")

        val error = runCatching { sut.parseQuestionSummaries(document) }.exceptionOrNull()

        error shouldBeInstanceOf UnexpectedPageException::class
    }

    @Test
    @Suppress("MaxLineLength")
    fun `question nodes are parsed`() {
        val html =
            """<div class="linktopic" itemtype="https://schema.org/Question"><div class="title"><a href="/question/12.html">标题</a></div><div class="info"><span>3 点赞 1 评论</span></div></div>"""

        val questions = sut.parseQuestionSummaries(Jsoup.parse(html))

        questions.map { it.id } shouldBeEqualTo listOf(12L)
        questions.single().title shouldBeEqualTo "标题"
    }
}
