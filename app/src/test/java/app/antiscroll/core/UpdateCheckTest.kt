package app.antiscroll.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckTest {
    @Test fun `parses tags and dev versions`() {
        assertEquals(listOf(0, 1, 12), Versions.parse("v0.1.12"))
        assertEquals(listOf(0, 1, 0), Versions.parse("0.1.0-dev"))
        assertNull(Versions.parse("nightly"))
        assertNull(Versions.parse(""))
    }

    @Test fun `newer only when strictly greater, numerically`() {
        assertTrue(Versions.isNewer("v0.1.2", "0.1.1"))
        assertTrue(Versions.isNewer("v0.1.10", "0.1.9"))
        assertTrue(Versions.isNewer("v0.1.1", "0.1.0-dev"))
        assertTrue(Versions.isNewer("v0.2", "0.1.40"))
        assertFalse(Versions.isNewer("v0.1.1", "0.1.1"))
        assertFalse(Versions.isNewer("v0.1.0", "0.1.0.0"))
        assertFalse(Versions.isNewer("v0.1.1", "0.1.2"))
        assertFalse(Versions.isNewer("garbage", "0.1.0"))
        assertFalse(Versions.isNewer("v0.1.5", "?"))
    }

    private fun release(assets: String, extra: String = "") =
        """{"tag_name":"v0.1.7","draft":false,"prerelease":false$extra,"assets":[$assets]}"""

    private fun asset(name: String, size: Long = 100) =
        """{"name":"$name","size":$size,"browser_download_url":"https://github.com/TartexFumex/antiscroll/releases/download/v0.1.7/$name"}"""

    @Test fun `reads the signed apk from the latest release`() {
        val r = parseLatestRelease(release(asset("notes.txt") + "," + asset("antiscroll-0.1.7-debug.apk") + "," + asset("antiscroll-0.1.7.apk", 7_000_000)))
        assertEquals("0.1.7", r!!.version)
        assertTrue(r.apkUrl.endsWith("/antiscroll-0.1.7.apk"))
        assertEquals(7_000_000, r.apkSize)
    }

    @Test fun `falls back to the debug apk when it is the only one`() {
        assertTrue(parseLatestRelease(release(asset("antiscroll-0.1.7-debug.apk")))!!.apkUrl.endsWith("-debug.apk"))
    }

    @Test fun `ignores releases without apk, drafts, prereleases and bad json`() {
        assertNull(parseLatestRelease(release(asset("notes.txt"))))
        assertNull(parseLatestRelease(release(asset("a.apk"), ""","draft":true""").replace("\"draft\":false,", "")))
        assertNull(parseLatestRelease(release(asset("a.apk")).replace("\"prerelease\":false", "\"prerelease\":true")))
        assertNull(parseLatestRelease("""{"message":"API rate limit exceeded"}"""))
        assertNull(parseLatestRelease("<html>"))
    }

    @Test fun `refuses non https download links`() {
        val http = """{"tag_name":"v0.1.7","assets":[{"name":"a.apk","browser_download_url":"http://example.com/a.apk"}]}"""
        assertNull(parseLatestRelease(http))
    }
}
