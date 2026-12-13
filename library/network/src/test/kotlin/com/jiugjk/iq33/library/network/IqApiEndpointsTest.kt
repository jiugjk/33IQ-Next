package com.jiugjk.iq33.library.network

import org.amshove.kluent.shouldBeEqualTo
import org.junit.jupiter.api.Test

class IqApiEndpointsTest {
    @Test
    fun `routes are derived from a configured origin and optional path prefix`() {
        val endpoints = IqApiEndpoints("https://api.example.com/v2/")

        endpoints.baseUrl shouldBeEqualTo "https://api.example.com/v2"
        endpoints.login shouldBeEqualTo "https://api.example.com/v2/index/login"
        endpoints.questionPageUrl(42) shouldBeEqualTo "https://api.example.com/v2/question/42.html"
        endpoints.tagUrl("logic") shouldBeEqualTo "https://api.example.com/v2/tag/logic.html"
        endpoints.originUrl shouldBeEqualTo "https://api.example.com"
        endpoints.detailUrl(42) shouldBeEqualTo "https://api.example.com/v2/question/42.html?p=3"
        endpoints.latestQuestions shouldBeEqualTo "https://api.example.com/v2/question/?type=&tag=all&sort=new"
        endpoints.tagUrl("逻辑思维") shouldBeEqualTo "https://api.example.com/v2/tag/%C2%DF%BC%AD%CB%BC%CE%AC.html"
        endpoints.searchUrl("逻辑 &?", 2) shouldBeEqualTo
            "https://api.example.com/v2/index/search?k=%C2%DF%BC%AD+%26%3F&type=question&p=1&page=2"
    }

    @Test
    fun `public storage names survive upgrades and each new service uses its own data`() {
        val site = IqApiEndpoints("https://www.33iq.com:443/")
        site.preferencesName shouldBeEqualTo "iq_network_prefs"
        site.cookieStorageKey shouldBeEqualTo "persisted_cookies_www.33iq.com_443"
        site.answerDatabaseName shouldBeEqualTo "AnswerRecords.db"
        site.bookmarkDatabaseName shouldBeEqualTo "Favourites.db"
        val services =
            listOf(
                site,
                IqApiEndpoints("https://www.33iq.com:8443"),
                IqApiEndpoints("https://api.example.com/v1"),
                IqApiEndpoints("https://api.example.com/v2"),
            )
        services.distinctBy { it.cookieStorageKey }.size shouldBeEqualTo services.size
        services.distinctBy { it.preferencesName }.size shouldBeEqualTo services.size
        services.distinctBy { it.answerDatabaseName }.size shouldBeEqualTo services.size
        services.distinctBy { it.bookmarkDatabaseName }.size shouldBeEqualTo services.size
        IqApiEndpoints("https://api.example.com/v2/").preferencesName shouldBeEqualTo services.last().preferencesName
    }

    @Test
    fun `base url rejects insecure and ambiguous values`() {
        listOf(
            "http://api.example.com",
            "https://user:pass@api.example.com",
            "https://api.example.com?tenant=1",
            "https://api.example.com#fragment",
            "https://api.example.com:65536",
            "https://api.example.com:0",
            "not a url",
        ).forEach { value ->
            runCatching { IqApiEndpoints(value) }.isFailure shouldBeEqualTo true
        }
    }
}
