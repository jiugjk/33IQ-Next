package com.jiugjk.iq33.feature.feed.data.datasource.remote

import com.jiugjk.iq33.feature.feed.domain.model.QuestionSummary
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.io.IOException

/** 33IQ returned HTML that is neither a question list nor a confirmed empty list. */
internal class UnexpectedPageException : IOException("33IQ served a page that is not a question list")

/** Maps the current mobile feed, desktop cards and legacy results in document order. */
internal class QuestionHtmlParser {
    fun parseQuestionSummaries(document: Document): List<QuestionSummary> {
        val nodes = document.select("a.wapui-feed-item, div.question[id^=question_], div.linktopic[itemtype*=Question]")
        val questions =
            nodes
                .mapNotNull { card ->
                    when {
                        card.hasClass("wapui-feed-item") -> parseMobile(card)
                        card.hasClass("question") -> parseDesktop(card)
                        else -> parseLegacy(card)
                    }
                }.distinctBy { it.id }

        // A layout change used to look like a legitimate empty feed because its pager survived.
        if (questions.isEmpty() && (nodes.isNotEmpty() || !looksLikeEmptyList(document))) throw UnexpectedPageException()
        return questions
    }

    private fun looksLikeEmptyList(document: Document): Boolean {
        val title = document.title()
        if (title.contains("安全验证") || title.contains("用户登录")) return false
        if (document.select("a[href]").any { questionIdFromHref(it.attr("href")) != null }) return false
        val container = document.selectFirst(".wapui-feed, #questions")
        return if (container != null) container.childrenSize() == 0 else title.contains("题目") || title.contains("搜索")
    }

    private fun parseMobile(card: Element): QuestionSummary? {
        val id = questionIdFromHref(card.attr("href")) ?: return null
        val title = card.selectFirst(".wapui-feed-title, [itemprop=name]") ?: return null
        val meta = card.selectFirst(".wapui-feed-meta")
        val stats = meta?.text().orEmpty()
        val tags =
            card
                .select(".wapui-feed-tag")
                .flatMap { it.text().split('·') }
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
        return summary(id, title.preview(id), tags, stats)
    }

    private fun parseDesktop(card: Element): QuestionSummary? {
        val id =
            card
                .id()
                .removePrefix("question_")
                .toLongOrNull()
                ?.takeIf { it > 0 } ?: return null
        val body = card.selectFirst(".timu_text, [itemprop=text]") ?: return null
        val tags = card.select(".question_route a, .tag-color a").eachText().distinct()
        return QuestionSummary(
            id = id,
            title = body.preview(id),
            tags = tags,
            upvoteCount = card.metaCount("upvoteCount"),
            commentCount = card.metaCount("commentCount"),
        )
    }

    private fun Element.preview(id: Long): String {
        val text = text().ifBlank { selectFirst("img[alt]")?.attr("alt").orEmpty() }.ifBlank { "#$id" }
        if (text.length <= MAX_PREVIEW_LENGTH) return text
        val limit = if (text[MAX_PREVIEW_LENGTH - 1].isHighSurrogate()) MAX_PREVIEW_LENGTH - 1 else MAX_PREVIEW_LENGTH
        return text.take(limit).trimEnd() + "…"
    }

    private fun Element.metaCount(name: String): Int =
        selectFirst("meta[itemprop=$name]")?.attr("content")?.toIntOrNull()?.coerceAtLeast(0) ?: 0

    private fun parseLegacy(element: Element): QuestionSummary? {
        val link = element.selectFirst(".title a") ?: return null
        val id = questionIdFromHref(link.attr("href")) ?: return null
        val tags = element.select(".info .pull-right a").eachText().distinct()
        return summary(id, link.preview(id), tags, element.selectFirst(".info")?.text().orEmpty())
    }

    private fun summary(
        id: Long,
        title: String,
        tags: List<String>,
        stats: String,
    ): QuestionSummary {
        val upvotes = UPVOTE_COUNT.find(stats)
        val comments = COMMENT_COUNT.find(stats)
        return QuestionSummary(
            id = id,
            title = title,
            tags = tags,
            upvoteCount = upvotes.toCount(),
            commentCount = comments.toCount(),
            upvotesApproximate = upvotes?.value?.contains('+') == true,
            commentsApproximate = comments?.value?.contains('+') == true,
        )
    }

    private fun questionIdFromHref(href: String): Long? =
        QUESTION_ID_IN_HREF
            .find(href)
            ?.groupValues
            ?.get(1)
            ?.toLongOrNull()
            ?.takeIf { it > 0 }

    private fun MatchResult?.toCount(): Int {
        val number = this?.groupValues?.get(1)?.toLongOrNull() ?: return 0
        val unit =
            when (groupValues[2].lowercase()) {
                "k" -> 1_000
                "w", "万" -> TEN_THOUSAND
                else -> 1
            }
        return (number.coerceAtMost(Int.MAX_VALUE.toLong()) * unit).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    private companion object {
        const val TEN_THOUSAND = 10_000
        const val MAX_PREVIEW_LENGTH = 180
        val QUESTION_ID_IN_HREF = Regex("""^[^?#]*/question/(\d+)\.html(?:[?#].*)?$""")
        private const val COUNT = """(\d+)([kKwW万]?)\+?\s*"""
        val UPVOTE_COUNT = Regex(COUNT + "点赞")
        val COMMENT_COUNT = Regex(COUNT + "评论")
    }
}
