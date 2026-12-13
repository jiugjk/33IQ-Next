package com.jiugjk.iq33.library.network

import android.content.Context
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module
import timber.log.Timber
import java.util.concurrent.TimeUnit

val networkModule =
    module {
        single {
            androidContext().getSharedPreferences(get<IqApiEndpoints>().preferencesName, Context.MODE_PRIVATE)
        }

        single { IqApiEndpoints(BuildConfig.IQ_API_BASE_URL) }
        single { PersistentCookieJar(preferences = get(), endpoints = get()) }

        single {
            // BASIC logs method/URL only. Never raise this to BODY: login form fields would leak.
            HttpLoggingInterceptor { message -> Timber.tag(TIMBER_LOG_TAG_NETWORK).d(message) }.apply {
                level =
                    if (BuildConfig.DEBUG) {
                        HttpLoggingInterceptor.Level.BASIC
                    } else {
                        HttpLoggingInterceptor.Level.NONE
                    }
            }
        }

        single {
            OkHttpClient
                .Builder()
                .cookieJar(get<PersistentCookieJar>())
                .connectTimeout(HTTP_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(HTTP_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .writeTimeout(HTTP_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .addInterceptor(CookieEpochInterceptor(get()))
                .addInterceptor(UserAgentInterceptor)
                .addInterceptor(get<HttpLoggingInterceptor>())
                .build()
        }

        // The client and the manager own each other: the manager sends its probes and its
        // remember-me renewal through the client, and the client asks the manager to restore an
        // expired session when a request comes back as the login wall. Resolving the manager inside
        // the provider - on the call, not on the build - is what keeps Koin out of that cycle.
        single {
            val scope = this
            IqHtmlClient(
                okHttpClient = get(),
                sessionRecovery = { scope.get<SessionManager>() },
                endpoints = get(),
            )
        }

        // Clock is a defaulted constructor argument, not a Koin binding - singleOf would look for one.
        single { SessionManager(preferences = get(), cookieJar = get(), htmlClient = get(), endpoints = get()) }
        singleOf(::KnowledgeChangeLog)

        // Clock is a defaulted constructor argument, not a Koin binding - singleOf would look for one.
        single { DailyCheckIn(htmlClient = get(), preferences = get(), endpoints = get()) }
    }

private object UserAgentInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response =
        chain
            .request()
            .newBuilder()
            .header("User-Agent", IqConstants.USER_AGENT)
            .build()
            .let { chain.proceed(it) }
}

private const val HTTP_TIMEOUT_SECONDS = 30L

private const val TIMBER_LOG_TAG_NETWORK = "Network"
