package com.example.jadwal.update

import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseParserTest {

    private val releaseJson = """
        {
          "tag_name": "v2.10.8",
          "name": "Jadwal 2.10.8",
          "body": "# Release v2.10.8\n### Features\n- **Auto-Clear Reminders**: Classes automatically dismissed after 5 min.\n- *Performance*: Fast widget update `build_check`.\n| Table | Column |\n```code\nignored\n```\n- Stability fixes across all devices.\n",
          "html_url": "https://github.com/leyolsy/Jadwal/releases/tag/v2.10.8",
          "assets": [
            {"name": "jadwal-v2.10.8-arm64-v8a.apk", "browser_download_url": "https://example.test/arm64.apk"},
            {"name": "jadwal-v2.10.8-armeabi-v7a.apk", "browser_download_url": "https://example.test/arm32.apk"},
            {"name": "checksums.txt", "browser_download_url": "https://example.test/checksums.txt"}
          ]
        }
    """.trimIndent()

    @Test
    fun `parses the release fields and assets`() {
        val release = ReleaseParser.parse(releaseJson, "2.10.7")

        assertEquals("v2.10.8", release.tagName)
        assertEquals("Jadwal 2.10.8", release.releaseName)
        assertEquals("https://github.com/leyolsy/Jadwal/releases/tag/v2.10.8", release.htmlUrl)
        assertEquals("https://example.test/arm64.apk", release.arm64Url)
        assertEquals("https://example.test/arm32.apk", release.arm32Url)
        assertNull(release.fallbackApkUrl)
        assertTrue(release.isNewer)
        assertEquals("2.10.7", release.currentVersion)
    }

    @Test
    fun `cleans markdown bullets exactly like the source`() {
        val bullets = ReleaseParser.parse(releaseJson, "2.10.7").changelogBullets

        assertEquals(3, bullets.size)
        assertEquals(
            "Auto-Clear Reminders: Classes automatically dismissed after 5 min.",
            bullets[0],
        )
        assertEquals("Performance: Fast widget update build_check.", bullets[1])
        assertEquals("Stability fixes across all devices.", bullets[2])
    }

    @Test
    fun `empty body falls back to canned copy`() {
        val bullets = ReleaseParser.changelog("")

        assertEquals(
            listOf(
                "New improvements and optimizations for a smoother experience.",
                "General bug fixes and stability enhancements.",
            ),
            bullets,
        )
    }

    @Test
    fun `body without usable bullets falls back to canned copy`() {
        val body = """
            # Release
            | Column | Value |
            ```
            code
            ```
            ---
            ## Downloads & Architecture
            ## Verification & Hashes
        """.trimIndent()

        assertEquals(2, ReleaseParser.changelog(body).size)
        assertEquals(
            "New improvements and optimizations for a smoother experience.",
            ReleaseParser.changelog(body)[0],
        )
    }

    @Test
    fun `keeps at most five bullets and skips excluded sections`() {
        val body = """
            - one
            * two
            1. three
            - four
            - five
            - six
            - downloads & architecture
            - verification & hashes
        """.trimIndent()

        val bullets = ReleaseParser.changelog(body)

        assertEquals(listOf("one", "two", "three", "four", "five"), bullets)
    }

    @Test
    fun `generic apk fills the fallback without overriding architecture selection`() {
        val url = "https://example.test/jadwal-v2.10.8-67-release.apk"
        val json = """
            {
              "tag_name": "v2.10.8",
              "body": "",
              "assets": [
                {"name": "jadwal-v2.10.8-67-release.apk", "browser_download_url": "$url"}
              ]
            }
        """.trimIndent()

        val release = ReleaseParser.parse(json, "2.10.8")

        assertNull(release.arm64Url)
        assertNull(release.arm32Url)
        assertEquals(url, release.fallbackApkUrl)
        assertEquals(url, release.downloadUrlFor(DeviceArch.Arm64))
        assertEquals(url, release.downloadUrlFor(DeviceArch.Arm32))
        assertFalse(release.isNewer)
        assertEquals("v2.10.8", release.releaseName)
    }

    @Test
    fun `missing html url uses the releases page`() {
        val release = ReleaseParser.parse("""{"tag_name":"v1.0.0"}""", "2.10.8")

        assertEquals("https://github.com/leyolsy/Jadwal/releases", release.htmlUrl)
        assertEquals("v1.0.0", release.releaseName)
        assertEquals(2, release.changelogBullets.size)
        assertFalse(release.isNewer)
    }

    @Test
    fun `malformed json is rejected for the caller to map to unreachable`() {
        assertThrows(JSONException::class.java) {
            ReleaseParser.parse("{not json", "2.10.8")
        }
    }
}
