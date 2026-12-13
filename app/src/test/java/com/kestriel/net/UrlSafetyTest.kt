package com.kestriel.net

import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class UrlSafetyTest {

    @Test
    fun mediaRejectsHttp() {
        val c = UrlSafety.checkMediaUrl("http://example.com/a.mp4", resolveDns = false)
        assertTrue(c is UrlSafety.Check.Reject)
    }

    @Test
    fun mediaRejectsUserinfo() {
        val c = UrlSafety.checkMediaUrl("https://user:pass@example.com/a.mp4", resolveDns = false)
        assertTrue(c is UrlSafety.Check.Reject)
    }

    @Test
    fun mediaRejectsLocalhostLiteral() {
        val c = UrlSafety.checkMediaUrl("https://localhost/a.mp4", resolveDns = false)
        assertTrue(c is UrlSafety.Check.Reject)
    }

    @Test
    fun mediaRejectsRfc1918Literal() {
        val c = UrlSafety.checkMediaUrl("https://192.168.1.1/a.mp4", resolveDns = false)
        assertTrue(c is UrlSafety.Check.Reject)
        val c2 = UrlSafety.checkMediaUrl("https://10.0.0.5/x", resolveDns = false)
        assertTrue(c2 is UrlSafety.Check.Reject)
    }

    @Test
    fun mediaAcceptsPublicHttpsWithoutDns() {
        // resolveDns=false only checks scheme/userinfo/literal IP
        val c = UrlSafety.checkMediaUrl("https://example.com/video.mp4", resolveDns = false)
        assertTrue(c is UrlSafety.Check.Ok)
    }

    @Test
    fun cobaltBaseAllowsLanHttps() {
        val c = UrlSafety.checkCobaltBaseUrl("https://192.168.1.50:9000")
        assertTrue(c is UrlSafety.Check.Ok)
    }

    @Test
    fun cobaltBaseRejectsHttp() {
        val c = UrlSafety.checkCobaltBaseUrl("http://192.168.1.50:9000")
        assertTrue(c is UrlSafety.Check.Reject)
    }

    @Test
    fun nonGlobalDetectsLoopback() {
        assertTrue(UrlSafety.isNonGlobal(InetAddress.getByName("127.0.0.1")))
    }
}
