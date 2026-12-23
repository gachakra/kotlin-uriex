package dev.notonza.uriex.internal

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class HttpUriParserTest {

    @Test
    fun exactComponentsAndPresence() {
        assertEquals(
            RawComponents("HTTPS", "Reader", "Example.COM", "00443", "/Orders", "flag", ""),
            HttpUriParser.parse("HTTPS://Reader@Example.COM:00443/Orders?flag#"),
        )
        assertEquals(RawComponents(host = "example.com", port = "", query = "", fragment = ""),
            HttpUriParser.parse("//example.com:?#"))
        assertEquals(RawComponents(host = "example.com", userInfo = ""), HttpUriParser.parse("//@example.com"))
        assertEquals(RawComponents(), HttpUriParser.parse(""))
        assertEquals(RawComponents(query = ""), HttpUriParser.parse("?"))
        assertEquals(RawComponents(fragment = ""), HttpUriParser.parse("#"))
    }

    @Test
    fun validReferencesRoundTrip() {
        val valid = listOf(
            "", "/", "a", "a/b:c", "./a:b", "/a:b", "/a//../b", "?a?b", "#x?y",
            "//example.com", "http://example.com", "https://example.com:",
            "HTTPS://Reader@Example.COM:00443/Orders?flag#", "//@example.com:0",
            "https://exa%6Dple.com/", "//_service.example/", "//a!b;=c/",
            "https://example.com:99999999999999999999999/",
            "//[::]/", "//[::1]/", "//[2001:0DB8::1]:00443/", "//[1:2:3:4:5:6:7:8]/",
            "//[1:2:3:4:5:6:192.0.2.1]/", "//[::ffff:192.0.2.1]/",
            "//[v1.a]/", "//[Vf.a:b]/", "//[vAb.!$&'()*+,;=~_:]/",
            "/%FF/%00?x=%FE&x=%2f#%23",
        )
        for (raw in valid) {
            val parts = HttpUriParser.parse(raw)
            assertEquals(raw, parts.render(), raw)
            assertEquals(parts, parts.checked(), raw)
        }
    }

    @Test
    fun invalidSyntaxAndModelAreRejectedWithoutEchoingInput() {
        val invalid = listOf(
            "https:foo", "http:/a", "http:///a", "http://", "//", "///a", "//:80", "//@",
            "ftp://example.com", "a:b", "htTpſ://example.com", "https://a:abc", "//a:+80",
            "//a:１２", "//a:1:2", "//a@b@c", "//a%GG", "//a[", "/a b", "/é", "/\uD800",
            "/\u0000", "/%2", "?a#b#c", "//[::1", "//[::1]suffix", "//[]", "//[v1.]",
            "//[v.a]", "//[v1.%41]", "//[v1.a/b]", "//[v1.a@b]",
            "//[1:2:3:4:5:6:7]/", "//[1:2:3:4:5:6:7:8:9]/", "//[1:2:3:4:5:6:7:8::]/",
            "//[1::2::3]", "//[:::1]", "//[1:::]", "//[::ffff:192.0.2.256]",
            "//[::ffff:192.00.2.1]", "//[192.0.2.1::]", "//[fe80::1%25eth0]",
        )
        for (raw in invalid) {
            val failure = assertFailsWith<IllegalArgumentException>(raw) { HttpUriParser.parse(raw) }
            if (raw.length > 3) assertFalse(failure.message.orEmpty().contains(raw))
        }
    }

    @Test
    fun checkedRenderingRejectsRoleMigration() {
        val invalid = listOf(
            RawComponents(path = "//host/path"),
            RawComponents(path = "/a?x=1"),
            RawComponents(path = "/a#x"),
            RawComponents(query = "x#fragment"),
            RawComponents(host = "example.com:443"),
            RawComponents(host = "a@b"),
            RawComponents(userInfo = "reader"),
            RawComponents(port = "443"),
            RawComponents(host = "example.com", path = "rootless"),
        )
        for (parts in invalid) assertFailsWith<IllegalArgumentException> { parts.checked() }
    }
}
