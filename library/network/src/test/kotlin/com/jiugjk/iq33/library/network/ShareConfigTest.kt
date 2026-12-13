package com.jiugjk.iq33.library.network

import org.amshove.kluent.shouldBeEqualTo
import org.junit.jupiter.api.Test

class ShareConfigTest {
    @Test
    fun `tracking parameters preserve a configured service origin`() {
        ShareConfig.questionShareUrl("https://api.example.com/v2/question/42.html") shouldBeEqualTo
            "https://api.example.com/v2/question/42.html?rruID=6470927&source=ard"
    }
}
