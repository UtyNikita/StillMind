package com.stillmind.app.worker

import android.content.Context
import com.stillmind.app.R
import com.stillmind.app.domain.DigestCopy

object DigestCopyFactory {
    fun from(context: Context): DigestCopy = DigestCopy(
        systemPrompt = context.getString(R.string.ai_system_digest),
        userPromptTemplate = context.getString(R.string.ai_user_digest),
        fallbackHeader = context.getString(R.string.digest_fallback_header),
        fallbackLine = context.getString(R.string.digest_fallback_line),
        fallbackEmpty = context.getString(R.string.digest_fallback_empty),
    )
}
