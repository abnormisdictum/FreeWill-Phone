package freewill.updates

import freewill.contracts.Problem
import freewill.contracts.Release
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReleasesTest {
    private val files = "https://github.com/me/App/releases/download/"
    private val print = "ab".repeat(32)

    private fun asset(name: String, link: String = "$files$name", digest: String = "sha256:$print") = """{"name":"$name","browser_download_url":"$link","size":42,"digest":"$digest"}"""

    private fun newer(current: String, vararg assets: String) = Releases(current, "", files) { "App-$it-full.apk" }.newer("""{"tag_name":"v0.2.10","assets":[${assets.joinToString()}]}""")

    @Test fun `offers a newer version, and only the file of this edition`() =
        assertEquals(Release("0.2.10", "${files}App-0.2.10-full.apk", 42, print), newer("0.2.9", asset("App-0.2.10-minimal.apk"), asset("App-0.2.10-full.apk")))

    @Test fun `offers nothing when this is the newest version, or a later one`() {
        assertNull(newer("0.2.10"))
        assertNull(newer("0.3"))
    }

    @Test fun `refuses a release that isn't for this edition, comes from elsewhere or can't be checked`() {
        val name = "App-0.2.10-full.apk"
        listOf(asset("App-0.2.10-minimal.apk"), asset(name, link = "https://evil.example/$name"), asset(name, digest = "null"), asset(name, digest = "md5:12")).forEach { assertThrows(it, Problem::class.java) { newer("0.2.9", it) } }
    }

    @Test fun `compares versions number by number`() {
        listOf("0.2.10" to "0.2.9", "1.0" to "0.9.9", "1.0.1" to "1.0").forEach { (one, other) -> assertTrue(isNewer(one, other)); assertFalse(isNewer(other, one)) }
        assertFalse(isNewer("1.0", "1.0.0"))
    }
}
