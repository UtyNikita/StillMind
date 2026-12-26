package com.stillmind.app.worker

import android.content.Context
import com.stillmind.app.R
import com.stillmind.app.domain.DigestCopy
import com.stillmind.app.util.AppLocale

object DigestCopyFactory {
    fun from(context: Context): DigestCopy {
        val localized = AppLocale.wrap(context)
        return DigestCopy(
            systemPrompt = localized.getString(R.string.ai_system_digest),
            userPromptTemplate = localized.getString(R.string.ai_user_digest),
            fallbackHeader = localized.getString(R.string.digest_fallback_header),
            fallbackLine = localized.getString(R.string.digest_fallback_line),
            fallbackEmpty = localized.getString(R.string.digest_fallback_empty),
        )
    }
}
