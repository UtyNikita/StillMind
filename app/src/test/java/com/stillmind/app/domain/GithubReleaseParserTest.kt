package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GithubReleaseParserTest {
    @Test
    fun parse_readsApkAssetAndNotes() {
        val raw = """
            {
              "tag_name": "v1.0.8",
              "html_url": "https://github.com/UtyNikita/StillMind/releases/tag/v1.0.8",
              "body": "Подписанный релиз StillMind v1.0.8.",
              "assets": [
                {
                  "name": "notes.txt",
                  "browser_download_url": "https://example.com/notes.txt"
                },
                {
                  "name": "StillMind-v1.0.8.apk",
                  "browser_download_url": "https://github.com/UtyNikita/StillMind/releases/download/v1.0.8/StillMind-v1.0.8.apk"
                }
              ]
            }
        """.trimIndent()

        val release = GithubReleaseParser.parse(raw)
        requireNotNull(release)
        assertEquals("v1.0.8", release.tagName)
        assertEquals("https://github.com/UtyNikita/StillMind/releases/tag/v1.0.8", release.htmlUrl)
        assertEquals("Подписанный релиз StillMind v1.0.8.", release.notes)
        assertEquals(
            "https://github.com/UtyNikita/StillMind/releases/download/v1.0.8/StillMind-v1.0.8.apk",
            release.downloadUrl,
        )
    }

    @Test
    fun parse_fallsBackToReleasePageWhenApkMissing() {
        val raw = """
            {
              "tag_name": "v1.0.8",
              "html_url": "https://github.com/UtyNikita/StillMind/releases/tag/v1.0.8",
              "body": "",
              "assets": [
                {
                  "name": "checksums.txt",
                  "browser_download_url": "https://example.com/checksums.txt"
                }
              ]
            }
        """.trimIndent()

        val release = GithubReleaseParser.parse(raw)
        requireNotNull(release)
        assertEquals("https://github.com/UtyNikita/StillMind/releases/tag/v1.0.8", release.downloadUrl)
        assertNull(release.notes)
    }

    @Test
    fun parse_returnsNullForEmptyOrInvalidJson() {
        assertNull(GithubReleaseParser.parse(""))
        assertNull(GithubReleaseParser.parse("   "))
        assertNull(GithubReleaseParser.parse("not-json"))
        assertNull(GithubReleaseParser.parse("{}"))
        assertNull(GithubReleaseParser.parse("""{"message":"Not Found"}"""))
    }

    @Test
    fun interpret_maps404EmptyAndVersionOutcomes() {
        assertEquals(
            UpdateCheckResult.NoReleases,
            UpdateChecker.interpret(404, """{"message":"Not Found"}""", "1.0.7"),
        )
        assertEquals(
            UpdateCheckResult.Failed,
            UpdateChecker.interpret(200, "", "1.0.7"),
        )
        assertEquals(
            UpdateCheckResult.Failed,
            UpdateChecker.interpret(500, "oops", "1.0.7"),
        )

        val newer = """
            {
              "tag_name": "v1.0.10",
              "html_url": "https://github.com/UtyNikita/StillMind/releases/tag/v1.0.10",
              "assets": [
                {
                  "name": "StillMind-v1.0.10.apk",
                  "browser_download_url": "https://github.com/UtyNikita/StillMind/releases/download/v1.0.10/StillMind-v1.0.10.apk"
                }
              ]
            }
        """.trimIndent()
        val available = UpdateChecker.interpret(200, newer, "1.0.9")
        assertTrue(available is UpdateCheckResult.Available)
        available as UpdateCheckResult.Available
        assertEquals("v1.0.10", available.latestTag)

        assertEquals(
            UpdateCheckResult.UpToDate,
            UpdateChecker.interpret(200, newer.replace("v1.0.10", "v1.0.9"), "1.0.9"),
        )
        assertEquals(
            UpdateCheckResult.UpToDate,
            UpdateChecker.interpret(200, newer.replace("v1.0.10", "v1.0.8"), "1.0.9"),
        )
    }
}
