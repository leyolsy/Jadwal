package com.example.jadwal.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArchAssetMapTest {

    private val html = "https://github.com/leyolsy/Jadwal/releases/tag/v2.10.8"
    private val arm64 = "https://example.test/jadwal-v2.10.8-arm64-v8a.apk"
    private val arm32 = "https://example.test/jadwal-v2.10.8-armeabi-v7a.apk"

    private fun release(
        arm64Url: String? = null,
        arm32Url: String? = null,
        fallbackApkUrl: String? = null,
    ) = AppRelease(
        tagName = "v2.10.8",
        releaseName = "Jadwal 2.10.8",
        changelogBullets = emptyList(),
        htmlUrl = html,
        arm64Url = arm64Url,
        arm32Url = arm32Url,
        fallbackApkUrl = fallbackApkUrl,
        isNewer = true,
        currentVersion = "2.10.7",
    )

    @Test
    fun `arm64 v8a filename maps to arm64`() {
        val urls = ReleaseParser.selectAssets(listOf("jadwal-v2.10.8-arm64-v8a.apk" to arm64))

        assertEquals(AssetUrls(arm64, null, null), urls)
    }

    @Test
    fun `app prefixed arm64 release filename maps to arm64`() {
        val urls = ReleaseParser.selectAssets(listOf("app-arm64-v8a-release.apk" to arm64))

        assertEquals(AssetUrls(arm64, null, null), urls)
    }

    @Test
    fun `armeabi v7a filename maps to arm32`() {
        val urls = ReleaseParser.selectAssets(listOf("jadwal-v2.10.8-armeabi-v7a.apk" to arm32))

        assertEquals(AssetUrls(null, arm32, null), urls)
    }

    @Test
    fun `v7a and armeabi short forms map to arm32`() {
        assertEquals(
            AssetUrls(null, arm32, null),
            ReleaseParser.selectAssets(listOf("jadwal-v2.10.8-v7a.apk" to arm32)),
        )
        assertEquals(
            AssetUrls(null, arm32, null),
            ReleaseParser.selectAssets(listOf("jadwal-v2.10.8-armeabi.apk" to arm32)),
        )
    }

    @Test
    fun `an untagged release APK is a fallback`() {
        val url = "https://example.test/jadwal-v2.10.8-67-release.apk"

        assertEquals(
            AssetUrls(null, null, url),
            ReleaseParser.selectAssets(listOf("jadwal-v2.10.8-67-release.apk" to url)),
        )
    }

    @Test
    fun `matching is case insensitive and apk only`() {
        assertEquals(
            AssetUrls(arm64, null, null),
            ReleaseParser.selectAssets(listOf("JADWAL-V2.10.8-ARM64-V8A.APK" to arm64)),
        )
        assertEquals(
            AssetUrls(null, null, null),
            ReleaseParser.selectAssets(
                listOf(
                    "jadwal-v2.10.8-arm64-v8a.zip" to arm64,
                    "checksums.txt" to "https://example.test/checksums.txt",
                ),
            ),
        )
    }

    @Test
    fun `both architectures plus a generic apk fill all three slots`() {
        val generic = "https://example.test/jadwal-v2.10.8-67-release.apk"

        val urls = ReleaseParser.selectAssets(
            listOf(
                "jadwal-v2.10.8-armeabi-v7a.apk" to arm32,
                "jadwal-v2.10.8-67-release.apk" to generic,
                "jadwal-v2.10.8-arm64-v8a.apk" to arm64,
            ),
        )

        assertEquals(AssetUrls(arm64, arm32, generic), urls)
    }

    @Test
    fun `download url prefers the matching architecture`() {
        val release = release(arm64Url = arm64, arm32Url = arm32, fallbackApkUrl = "https://example.test/generic.apk")

        assertEquals(arm64, release.downloadUrlFor(DeviceArch.Arm64))
        assertEquals(arm32, release.downloadUrlFor(DeviceArch.Arm32))
    }

    @Test
    fun `missing arm32 never selects an arm64-only binary`() {
        val release = release(arm64Url = arm64)

        assertNull(release.downloadUrlFor(DeviceArch.Arm32))
        assertEquals(arm64, release.downloadUrlFor(DeviceArch.Arm64))
    }

    @Test
    fun `missing arm64 falls back to the fallback apk`() {
        val fallback = "https://example.test/jadwal-v2.10.8-67-release.apk"
        val release = release(arm32Url = arm32, fallbackApkUrl = fallback)

        assertEquals(fallback, release.downloadUrlFor(DeviceArch.Arm64))
        assertEquals(arm32, release.downloadUrlFor(DeviceArch.Arm32))
    }

    @Test
    fun `arm32 prefers universal over incompatible arm64`() {
        val universal = "https://example.test/jadwal-universal.apk"
        assertEquals(universal, release(arm64Url = arm64, fallbackApkUrl = universal).downloadUrlFor(DeviceArch.Arm32))
        assertNull(ReleaseParser.selectAssets(listOf("jadwal-x86_64.apk" to "x86.apk")).fallbackApkUrl)
    }

    @Test
    fun `releases without APK assets have no download actions`() {
        val release = release()

        assertNull(release.downloadUrlFor(DeviceArch.Arm64))
        assertNull(release.downloadUrlFor(DeviceArch.Arm32))
        assertNull(release.arm64Url)
        assertNull(release.arm32Url)
        assertNull(release.fallbackApkUrl)
    }
}
