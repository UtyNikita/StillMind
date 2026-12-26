package com.stillmind.app.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class GithubRelease(
    val tagName: String,
    val htmlUrl: String,
    val notes: String?,
    val downloadUrl: String,
)

sealed class UpdateCheckResult {
    data class Available(
        val latestTag: String,
        val downloadUrl: String,
        val releasePageUrl: String,
        val notes: String?,
    ) : UpdateCheckResult()

    data object UpToDate : UpdateCheckResult()
    data object NoReleases : UpdateCheckResult()
    data object Failed : UpdateCheckResult()
}

object GithubReleaseParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun parse(raw: String): GithubRelease? {
        if (raw.isBlank()) return null
        return runCatching {
            val parsed = json.decodeFromString(GithubReleaseDto.serializer(), raw)
            val tagName = parsed.tagName?.trim().orEmpty()
            val htmlUrl = parsed.htmlUrl?.trim().orEmpty()
            if (tagName.isEmpty() || htmlUrl.isEmpty()) {
                return@runCatching null
            }
            val apkUrl = parsed.assets
                .firstOrNull { asset ->
                    asset.name?.endsWith(".apk", ignoreCase = true) == true &&
                        !asset.browserDownloadUrl.isNullOrBlank()
                }
                ?.browserDownloadUrl
                ?.trim()
            GithubRelease(
                tagName = tagName,
                htmlUrl = htmlUrl,
                notes = parsed.body?.trim()?.takeIf { it.isNotEmpty() },
                downloadUrl = apkUrl ?: htmlUrl,
            )
        }.getOrNull()
    }
}

object UpdateChecker {
    fun interpret(httpCode: Int, body: String, installedVersion: String): UpdateCheckResult {
        if (httpCode == 404) return UpdateCheckResult.NoReleases
        if (httpCode !in 200..299) return UpdateCheckResult.Failed
        val release = GithubReleaseParser.parse(body) ?: return UpdateCheckResult.Failed
        val comparison = AppVersion.compare(release.tagName, installedVersion)
            ?: return UpdateCheckResult.Failed
        return if (comparison > 0) {
            UpdateCheckResult.Available(
                latestTag = release.tagName,
                downloadUrl = release.downloadUrl,
                releasePageUrl = release.htmlUrl,
                notes = release.notes,
            )
        } else {
            UpdateCheckResult.UpToDate
        }
    }
}

@Serializable
internal data class GithubReleaseDto(
    @SerialName("tag_name") val tagName: String? = null,
    @SerialName("html_url") val htmlUrl: String? = null,
    val body: String? = null,
    val assets: List<GithubReleaseAssetDto> = emptyList(),
)

@Serializable
internal data class GithubReleaseAssetDto(
    val name: String? = null,
    @SerialName("browser_download_url") val browserDownloadUrl: String? = null,
)
