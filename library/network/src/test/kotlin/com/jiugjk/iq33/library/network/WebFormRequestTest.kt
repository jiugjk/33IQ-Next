package com.jiugjk.iq33.library.network

import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.amshove.kluent.shouldBeEqualTo
import org.junit.jupiter.api.Test
import java.nio.charset.Charset

class WebFormRequestTest {
    @Test
    fun `app forms encode names and values as GBK and cannot be replayed`() =
        runTest {
            var requests = 0
            val client =
                OkHttpClient
                    .Builder()
                    .addInterceptor { chain ->
                        requests++
                        val request = chain.request()
                        val body = requireNotNull(request.body)
                        body.isOneShot() shouldBeEqualTo true
                        val buffer = Buffer()
                        body.writeTo(buffer)
                        buffer.readUtf8() shouldBeEqualTo "%D7%D6%B6%CE=%BD%E2%CE%F6+%26%3D"
                        Response
                            .Builder()
                            .request(request)
                            .protocol(Protocol.HTTP_1_1)
                            .code(200)
                            .message("OK")
                            .body("成功".toByteArray(Charset.forName("GBK")).toResponseBody())
                            .build()
                    }.build()
            IqHtmlClient(client).postFormForText(IqConstants.SUBMIT_ANSWER_URL, mapOf("字段" to "解析 &=")) shouldBeEqualTo "成功"
            requests shouldBeEqualTo 1
        }

    @Test
    fun `web actions use AJAX headers UTF8 fields a non replayable body and GBK response decoding`() =
        runTest {
            var requests = 0
            val client =
                OkHttpClient
                    .Builder()
                    .addInterceptor { chain ->
                        requests++
                        val request = chain.request()
                        request.header("X-Requested-With") shouldBeEqualTo "XMLHttpRequest"
                        request.header("Origin") shouldBeEqualTo IqConstants.BASE_URL
                        request.header("Referer") shouldBeEqualTo "${IqConstants.BASE_URL}/"
                        val body = requireNotNull(request.body)
                        body.isOneShot() shouldBeEqualTo true
                        val buffer = Buffer()
                        body.writeTo(buffer)
                        buffer.readUtf8() shouldBeEqualTo "q_id=1&text=%E8%A7%A3%E6%9E%90"
                        Response
                            .Builder()
                            .request(request)
                            .protocol(Protocol.HTTP_1_1)
                            .code(200)
                            .message("OK")
                            .body("解析".toByteArray(Charset.forName("GBK")).toResponseBody("text/html; charset=gbk".toMediaType()))
                            .build()
                    }.build()
            IqHtmlClient(client).postWebFormForText(IqConstants.ANSWER_QUOTE_URL, mapOf("q_id" to "1", "text" to "解析")) shouldBeEqualTo "解析"
            requests shouldBeEqualTo 1
        }

    @Test
    fun `custom api path prefixes do not leak into the origin header`() =
        runTest {
            val endpoints = IqApiEndpoints("https://api.example.com/v2")
            val client =
                OkHttpClient
                    .Builder()
                    .addInterceptor { chain ->
                        val request = chain.request()
                        request.url.toString() shouldBeEqualTo "https://api.example.com/v2/index/showanswernew"
                        request.header("Origin") shouldBeEqualTo "https://api.example.com"
                        request.header("Referer") shouldBeEqualTo "https://api.example.com/"
                        Response
                            .Builder()
                            .request(request)
                            .protocol(Protocol.HTTP_1_1)
                            .code(200)
                            .message("OK")
                            .body("{}".toResponseBody("application/json".toMediaType()))
                            .build()
                    }.build()

            IqHtmlClient(client, endpoints = endpoints)
                .postWebFormForText(endpoints.answerQuote, mapOf("q_id" to "1")) shouldBeEqualTo "{}"
        }
}
