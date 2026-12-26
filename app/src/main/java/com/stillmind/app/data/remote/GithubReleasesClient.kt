package com.stillmind.app.data.remote

import com.stillmind.app.domain.UpdateCheckResult
import com.stillmind.app.domain.UpdateChecker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class GithubReleasesClient(
    private val httpClient: OkHttpClient = defaultClient(),
    private val latestReleaseUrl: String = LATEST_RELEASE_URL,
) {
    suspend fun checkForUpdate(installedVersion: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(latestReleaseUrl)
            .addHeader("Accept", "application/vnd.github+json")
            .addHeader("User-Agent", USER_AGENT)
            .get()
            .build()
        runCatching {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                UpdateChecker.interpret(response.code, body, installedVersion)
            }
        }.getOrElse { UpdateCheckResult.Failed }
    }

    companion object {
        const val LATEST_RELEASE_URL =
            "https://api.github.com/repos/UtyNikita/StillMind/releases/latest"
        const val USER_AGENT = "StillMind-Android"

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            .build()
    }
}
