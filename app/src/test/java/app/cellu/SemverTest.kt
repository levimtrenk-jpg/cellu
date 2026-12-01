package app.cellu

import app.cellu.update.Semver
import org.junit.Assert.*
import org.junit.Test

class SemverTest {
    @Test fun newer() { assertTrue(Semver.isNewer("v0.2.0", "0.1.9")); assertTrue(Semver.isNewer("1.0.0", "0.99.99")) }
    @Test fun sameOrOlder() { assertFalse(Semver.isNewer("v0.1.0", "0.1.0")); assertFalse(Semver.isNewer("0.1.0", "0.1.1")) }
    @Test fun tenIsMoreThanNine() { assertTrue(Semver.isNewer("0.10.0", "0.9.0")) }
    @Test fun garbageIsZero() { assertEquals(0, Semver.compare("abc", "0.0.0")) }
    @Test fun codes() { assertEquals(10203, Semver.code("v1.2.3")); assertEquals(100, Semver.code("0.1.0")) }
}

class ReleaseParseTest {
    @Test fun parses() {
        val j = """{"tag_name":"v0.2.0","body":"x","assets":[{"name":"cellu.apk","browser_download_url":"https://a/b.apk"},{"name":"cellu.apk.sha256","browser_download_url":"https://a/b.sha"}]}"""
        val r = app.cellu.update.Updater.parseRelease(j)!!
        assertEquals("v0.2.0", r.version); assertEquals("https://a/b.apk", r.apkUrl); assertEquals("https://a/b.sha", r.shaUrl)
    }
    @Test fun noApkIsNull() { assertNull(app.cellu.update.Updater.parseRelease("""{"tag_name":"v1","assets":[]}""")) }
}
