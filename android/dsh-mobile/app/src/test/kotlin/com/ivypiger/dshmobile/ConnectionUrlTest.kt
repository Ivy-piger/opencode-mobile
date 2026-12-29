package com.ivypiger.dshmobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionUrlTest {
    @Test
    fun addsHttpsAndNormalizesRootPath() {
        assertEquals("https://demo.opentunnel.xyz/", ConnectionUrl.normalize("  demo.opentunnel.xyz/ "))
        assertEquals("https://demo.opentunnel.xyz/", ConnectionUrl.normalize("https://demo.opentunnel.xyz"))
    }

    @Test
    fun preservesSubpathQueryAndLoginFragment() {
        assertEquals(
            "https://example.test/dsh?x=1#section",
            ConnectionUrl.normalize("https://example.test/dsh/?x=1#section"),
        )
        assertEquals("https://example.test:8443/dsh#section", ConnectionUrl.normalize("https://EXAMPLE.test:8443/dsh/#section"))
        assertEquals(
            "https://demo.opentunnel.xyz/?login=qr#one-time-ticket",
            ConnectionUrl.normalize("https://demo.opentunnel.xyz?login=qr#one-time-ticket"),
        )
    }

    @Test
    fun persistentAddressDropsOneTimeLoginData() {
        assertEquals(
            "https://demo.opentunnel.xyz/",
            ConnectionUrl.baseAddress("https://demo.opentunnel.xyz/?login=qr#one-time-ticket"),
        )
        assertEquals(
            "https://example.test:8443/dsh",
            ConnectionUrl.baseAddress("https://example.test:8443/dsh/?x=1#section"),
        )
        assertNull(ConnectionUrl.baseAddress("javascript:alert(1)"))
    }

    @Test
    fun identifiesOneTimeQrLoginLinks() {
        assertTrue(ConnectionUrl.isQrLogin("https://demo.opentunnel.xyz/?login=qr#one-time-ticket"))
        assertTrue(ConnectionUrl.isQrLogin("https://demo.opentunnel.xyz/dsh?login=qr#one-time-ticket"))
        assertFalse(ConnectionUrl.isQrLogin("https://demo.opentunnel.xyz/?login=qr"))
        assertFalse(ConnectionUrl.isQrLogin("https://demo.opentunnel.xyz/"))
    }

    @Test
    fun allowsHttpOnlyForPrivateAddresses() {
        assertNotNull(ConnectionUrl.normalize("http://localhost:3080"))
        assertNotNull(ConnectionUrl.normalize("http://127.0.0.1:3080"))
        assertNotNull(ConnectionUrl.normalize("http://192.168.1.20:3080"))
        assertNotNull(ConnectionUrl.normalize("http://10.0.0.8"))
        assertNotNull(ConnectionUrl.normalize("http://172.16.0.1"))
        assertNotNull(ConnectionUrl.normalize("http://172.31.255.254"))
        assertNull(ConnectionUrl.normalize("http://example.com"))
        assertNull(ConnectionUrl.normalize("http://172.15.0.1"))
        assertNull(ConnectionUrl.normalize("http://172.32.0.1"))
        assertNull(ConnectionUrl.normalize("http://10.example.com"))
        assertNull(ConnectionUrl.normalize("http://127.example.com"))
        assertNull(ConnectionUrl.normalize("http://192.168.example.com"))
        assertNull(ConnectionUrl.normalize("http://172.16.example.com"))
        assertNull(ConnectionUrl.normalize("http://192.168.01.1"))
    }

    @Test
    fun rejectsUnsafeOrMalformedAddresses() {
        listOf(
            "",
            "   ",
            "javascript:alert(1)",
            "file:///etc/passwd",
            "ftp://example.com",
            "https://user:password@example.com",
            "https://",
            "https://example.test:99999",
            "https://exa mple.test",
        ).forEach { value ->
            assertNull("expected rejection: $value", ConnectionUrl.normalize(value))
        }
    }

    @Test
    fun parsesDeepLinkAndSharedText() {
        assertEquals(
            "https://demo.opentunnel.xyz/",
            ConnectionUrl.fromIncoming("dshmobile://connect?url=https%3A%2F%2Fdemo.opentunnel.xyz%2F"),
        )
        assertEquals(
            "https://demo.opentunnel.xyz/",
            ConnectionUrl.fromIncoming("在手机上打开 https://demo.opentunnel.xyz/ 进行配对。"),
        )
        assertEquals(
            "https://demo.opentunnel.xyz/?login=qr#one-time-ticket",
            ConnectionUrl.fromIncoming("用 DSH 移动端打开 https://demo.opentunnel.xyz/?login=qr#one-time-ticket"),
        )
        assertNull(ConnectionUrl.fromIncoming("dshmobile://connect"))
    }
}
