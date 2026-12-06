package com.example.jadwal.update

import android.os.Build
import org.json.JSONObject

enum class DeviceArch(val label: String) {
    Arm64("64-bit"),
    Arm32("32-bit"),
}

/** Mirrors the source channel's `getDeviceArchitecture` (sketch §8.1). */
object DeviceArchDetector {
    fun detect(): DeviceArch {
        if (Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()) return DeviceArch.Arm64
        val primary = Build.SUPPORTED_ABIS.firstOrNull()?.lowercase().orEmpty()
        return when {
            primary.contains("arm64") || primary.contains("aarch64") || primary.contains("x86_64") ->
                DeviceArch.Arm64
            primary.contains("arm") || primary.contains("v7a") -> DeviceArch.Arm32
            else -> DeviceArch.Arm32
        }
    }
}

data class AssetUrls(val arm64Url: String?, val arm32Url: String?, val fallbackApkUrl: String?)

data class AppRelease(
    val tagName: String,
    val releaseName: String,
    val changelogBullets: List<String>,
    val htmlUrl: String,
    val arm64Url: String?,
    val arm32Url: String?,
    val fallbackApkUrl: String?,
    val isNewer: Boolean,
    val currentVersion: String,
) {
    fun downloadUrlFor(arch: DeviceArch): String? = when (arch) {
        DeviceArch.Arm32 -> arm32Url ?: fallbackApkUrl
        DeviceArch.Arm64 -> arm64Url ?: fallbackApkUrl
    }
}

/** Parses the GitHub `releases/latest` payload and its markdown changelog. */
object ReleaseParser {
    private const val RELEASES_URL = "https://github.com/leyolsy/Jadwal/releases"
    private val BULLET = Regex("""^(?:[-*]|\d+\.)\s+(.+)$""")
    private val BOLD = Regex("""\*\*([^*]+)\*\*""")
    private val ITALIC = Regex("""\*([^*]+)\*""")
    private val CODE = Regex("""`([^`]+)`""")

    private val FALLBACK_CHANGELOG = listOf(
        "New improvements and optimizations for a smoother experience.",
        "General bug fixes and stability enhancements.",
    )

    fun parse(json: String, currentVersion: String): AppRelease {
        val data = JSONObject(json)
        val tagName = stringOrNull(data, "tag_name").orEmpty().trim()
        require(tagName.isNotBlank()) { "Release is missing its version tag" }
        val releaseName = (stringOrNull(data, "name") ?: tagName).trim()
        val rawBody = stringOrNull(data, "body").orEmpty()
        val htmlUrl = stringOrNull(data, "html_url") ?: RELEASES_URL

        val assets = ArrayList<Pair<String, String>>()
        val array = data.optJSONArray("assets")
        if (array != null) {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val url = stringOrNull(item, "browser_download_url") ?: continue
                assets += stringOrNull(item, "name").orEmpty() to url
            }
        }
        val urls = selectAssets(assets)

        return AppRelease(
            tagName = tagName,
            releaseName = releaseName,
            changelogBullets = changelog(rawBody),
            htmlUrl = htmlUrl,
            arm64Url = urls.arm64Url,
            arm32Url = urls.arm32Url,
            fallbackApkUrl = urls.fallbackApkUrl,
            isNewer = SemVer.isNewer(tagName, currentVersion),
            currentVersion = currentVersion,
        )
    }

    fun changelog(rawBody: String): List<String> {
        if (rawBody.trim().isEmpty()) return FALLBACK_CHANGELOG

        val bullets = ArrayList<String>(5)
        for (line in rawBody.split('\n')) {
            val trimmed = line.trim()
            val lower = trimmed.lowercase()
            if (trimmed.isEmpty() ||
                trimmed.startsWith('#') ||
                trimmed.startsWith('|') ||
                trimmed.startsWith("```") ||
                trimmed.startsWith("---") ||
                lower.contains("downloads & architecture") ||
                lower.contains("verification & hashes")
            ) {
                continue
            }

            val match = BULLET.matchEntire(trimmed) ?: continue
            val content = match.groupValues[1]
                .replace(BOLD, "$1")
                .replace(ITALIC, "$1")
                .replace(CODE, "$1")
            if (content.isNotEmpty() && bullets.size < 5) bullets += content
        }

        return bullets.ifEmpty { FALLBACK_CHANGELOG }
    }

    /** Lowercase, `.apk` only; the last matching arch asset wins, like the source. */
    fun selectAssets(assets: List<Pair<String, String>>): AssetUrls {
        var arm64Url: String? = null
        var arm32Url: String? = null
        var fallbackApkUrl: String? = null

        for ((fileName, url) in assets) {
            val name = fileName.lowercase()
            if (!name.endsWith(".apk")) continue
            when {
                name.contains("arm32") || name.contains("v7a") || name.contains("armeabi") ->
                    arm32Url = url
                name.contains("arm64") || name.contains("v8a") ->
                    arm64Url = url
                name.contains("x86") || name.contains("riscv") || name.contains("mips") -> continue
                fallbackApkUrl == null || name.contains("universal") -> fallbackApkUrl = url
            }
        }

        return AssetUrls(arm64Url, arm32Url, fallbackApkUrl)
    }

    private fun stringOrNull(data: JSONObject, key: String): String? =
        if (data.has(key) && !data.isNull(key)) data.optString(key) else null
}
