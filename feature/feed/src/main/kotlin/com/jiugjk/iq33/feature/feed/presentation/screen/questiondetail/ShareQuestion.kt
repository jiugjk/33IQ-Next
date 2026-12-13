package com.jiugjk.iq33.feature.feed.presentation.screen.questiondetail

import android.content.Context
import android.content.Intent
import com.jiugjk.iq33.feature.feed.domain.model.QuestionDetail
import com.jiugjk.iq33.library.network.ShareConfig

/**
 * Hands [detail] to the system share sheet as a label plus its 33IQ link.
 *
 * Tracking parameters are added in [ShareConfig] to the public page URL produced by the active API
 * configuration, so a custom service origin is preserved in shared links.
 */
internal fun shareQuestion(
    context: Context,
    detail: QuestionDetail,
) {
    val sendIntent =
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "${detail.shortLabel}\n${ShareConfig.questionShareUrl(detail.sourceUrl)}")
        }
    context.startActivity(Intent.createChooser(sendIntent, null))
}
