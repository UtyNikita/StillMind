package com.stillmind.app.worker

import android.content.Context
import com.stillmind.app.AppContainer
import com.stillmind.app.R
import com.stillmind.app.data.remote.AiCallResult
import com.stillmind.app.domain.DigestCompiler
import com.stillmind.app.domain.DigestCopy
import com.stillmind.app.domain.DigestRunResult
import com.stillmind.app.domain.LatestDigest
import com.stillmind.app.util.AppLocale

class DigestRunner(
    private val context: Context,
    private val container: AppContainer,
) {
    suspend fun run(manual: Boolean, copy: DigestCopy? = null): DigestRunResult {
        val localized = AppLocale.wrap(context)
        val strings = copy ?: DigestCopyFactory.from(localized)
        val items = container.repository.digestQueueNow()
        if (items.isEmpty()) {
            return DigestRunResult.Empty
        }
        val compiled = DigestCompiler.compile(
            items = items,
            copy = strings,
            hasApiKey = container.hasAiAccess(),
            complete = { systemPrompt, userPrompt ->
                when (val result = container.openAiClient.complete(systemPrompt, userPrompt, feature = "digest")) {
                    is AiCallResult.Success -> result.text
                    else -> null
                }
            },
        )
        val latest = LatestDigest(
            summary = compiled.summary,
            generatedAt = System.currentTimeMillis(),
            itemCount = compiled.itemCount,
            fromAi = compiled.fromAi,
            items = compiled.items,
        )
        container.repository.saveLatestDigest(latest)
        container.repository.clearDigestQueue()
        NotificationChannels.showDigest(
            context = localized,
            title = localized.getString(R.string.notify_digest_title),
            body = compiled.summary.ifBlank { localized.getString(R.string.notify_digest_body) },
        )
        if (!manual) {
            container.digestScheduler.reschedule()
        }
        return DigestRunResult.Delivered(latest)
    }
}
