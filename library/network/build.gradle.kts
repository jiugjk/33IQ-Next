import java.net.URI

plugins {
    id("com.jiugjk.iq33.convention.library")
}

android {
    namespace = "com.jiugjk.iq33.library.network"

    val configuredApiBaseUrl =
        providers
            .gradleProperty("iqApiBaseUrl")
            .orElse(providers.environmentVariable("IQ_API_BASE_URL"))
            .orElse("https://www.33iq.com")
            .get()
            .trim()

    val configuredApiUri = URI(configuredApiBaseUrl)
    require(configuredApiUri.scheme.equals("https", ignoreCase = true) && configuredApiUri.host != null) {
        "iqApiBaseUrl must be an absolute HTTPS URL"
    }
    require(configuredApiUri.rawUserInfo == null && configuredApiUri.rawQuery == null && configuredApiUri.rawFragment == null) {
        "iqApiBaseUrl must not contain credentials, a query or a fragment"
    }
    @Suppress("MagicNumber") // Highest valid TCP port.
    val maxPort = 65_535
    require(configuredApiUri.port == -1 || configuredApiUri.port in 1..maxPort) {
        "iqApiBaseUrl must have a valid port"
    }

    val escapedApiBaseUrl =
        configuredApiBaseUrl
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")

    defaultConfig {
        buildConfigField("String", "IQ_API_BASE_URL", "\"$escapedApiBaseUrl\"")
    }
}

dependencies {
    implementation(libs.core.ktx)
    implementation(libs.timber)
    implementation(libs.coroutines)

    implementation(libs.okhttp)
    implementation(libs.okhttp.interceptor)
    // SessionManager parses 33IQ's probe reply instead of pattern-matching its raw text.
    implementation(libs.serialization.json)
    // api: IqHtmlClient's public functions return org.jsoup.nodes.Document, so consumers
    // (feature/feed) need Jsoup types on their compile classpath too.
    api(libs.jsoup)

    implementation(platform(libs.koin.bom))
    implementation(libs.koin)

    testImplementation(libs.bundles.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.junit.platform.launcher)
}
