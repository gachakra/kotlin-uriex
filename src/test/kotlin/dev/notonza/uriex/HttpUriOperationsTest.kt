package dev.notonza.uriex

import dev.notonza.uriex.component.HttpUriComponent as C
import dev.notonza.uriex.option.TrailingSlashComparison as SlashComparison
import dev.notonza.uriex.option.UriSlash
import dev.notonza.uriex.policy.HttpUriPolicies
import dev.notonza.uriex.policy.RepeatedPathSlashes
import dev.notonza.uriex.policy.SchemeAndHostCase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HttpUriOperationsTest {
    @Test
    fun normalizationPreservesRolesAndIsExplicit() {
        val raw = "HTTPS://Rea%64er@EX%41MPLE.COM:00443/a/../%7euser/%2f?x=%7e&x=%ff#%41"
        val original = HttpUri.parse(raw)
        val normalized = original.normalize()
        assertEquals("https://Reader@example.com/~user/%2F?x=~&x=%FF#A", normalized.value)
        assertEquals(normalized, normalized.normalize())
        assertEquals(raw, original.value)

        val examples = mapOf(
            "http://example.com:" to "http://example.com/",
            "https://example.com:000" to "https://example.com:0/",
            "//example.com:00443" to "//example.com:443",
            "//example.com:00099999999999999999999999" to "//example.com:99999999999999999999999",
            "//[2001:0DB8::1]/" to "//[2001:0db8::1]/",
            "/a//../b" to "/a/b",
            "a/../b" to "a/../b",
            "a/%2e%2e/b" to "a/../b",
            "/a/%2e%2e/b?#" to "/b?#",
            "/a%2fb" to "/a%2Fb",
            "" to "",
            "?#" to "?#",
        )
        for ((input, expected) in examples) {
            val result = HttpUri.parse(input).normalize()
            assertEquals(expected, result.value, input)
            assertEquals(result, result.normalize(), input)
        }
        // Dot removal exposes an authority-shaped path where there is no authority.
        assertFailsWith<IllegalArgumentException> { HttpUri.parse("/a/..//host").normalize() }
    }

    @Test
    fun allPercentOctetsNormalizeAcrossRawComponents() {
        val unreserved = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
        for (octet in 0..255) {
            val escape = "%" + octet.toString(16).padStart(2, '0')
            val expected = if (octet.toChar() in unreserved) octet.toChar().toString() else escape.uppercase()
            val original = HttpUri.parse("https://u${escape}@h${escape}/p${escape}?q${escape}#f${escape}")
            val normalized = original.normalize()
            val expectedHost = if (octet.toChar() in unreserved) expected.lowercase() else expected
            assertEquals("https://u${expected}@h${expectedHost}/p${expected}?q${expected}#f${expected}", normalized.value, escape)
            assertEquals(normalized, normalized.normalize(), escape)
        }
    }

    @Test
    fun rfc3986ResolutionExamplesWithinHttpScope() {
        val base = HttpUri.parse("http://a/b/c/d;p?q")
        val expected = linkedMapOf(
            "g" to "http://a/b/c/g",
            "./g" to "http://a/b/c/g",
            "g/" to "http://a/b/c/g/",
            "/g" to "http://a/g",
            "//g" to "http://g",
            "?y" to "http://a/b/c/d;p?y",
            "g?y" to "http://a/b/c/g?y",
            "#s" to "http://a/b/c/d;p?q#s",
            "g#s" to "http://a/b/c/g#s",
            "g?y#s" to "http://a/b/c/g?y#s",
            ";x" to "http://a/b/c/;x",
            "g;x" to "http://a/b/c/g;x",
            "g;x?y#s" to "http://a/b/c/g;x?y#s",
            "" to "http://a/b/c/d;p?q",
            "." to "http://a/b/c/",
            "./" to "http://a/b/c/",
            ".." to "http://a/b/",
            "../" to "http://a/b/",
            "../g" to "http://a/b/g",
            "../.." to "http://a/",
            "../../" to "http://a/",
            "../../g" to "http://a/g",
            "../../../g" to "http://a/g",
            "../../../../g" to "http://a/g",
            "/./g" to "http://a/g",
            "/../g" to "http://a/g",
            "g." to "http://a/b/c/g.",
            ".g" to "http://a/b/c/.g",
            "g.." to "http://a/b/c/g..",
            "..g" to "http://a/b/c/..g",
            "./../g" to "http://a/b/g",
            "./g/." to "http://a/b/c/g/",
            "g/./h" to "http://a/b/c/g/h",
            "g/../h" to "http://a/b/c/h",
            "g;x=1/./y" to "http://a/b/c/g;x=1/y",
            "g;x=1/../y" to "http://a/b/c/y",
            "g?y/./x" to "http://a/b/c/g?y/./x",
            "g?y/../x" to "http://a/b/c/g?y/../x",
            "g#s/./x" to "http://a/b/c/g#s/./x",
            "g#s/../x" to "http://a/b/c/g#s/../x",
        )
        for ((reference, target) in expected) {
            val parsed = HttpUri.parse(reference)
            assertEquals(target, base.resolve(parsed).value, reference)
            assertEquals(target, parsed.resolveAgainst(base).value, reference)
        }
    }

    @Test
    fun resolutionInheritsRawSpellingAndReceiverPolicies() {
        val base = HttpUri.parse("HTTPS://@EXAMPLE.COM:00443/a//b?old#top")
        assertEquals("HTTPS://@EXAMPLE.COM:00443/a//b?", base.resolve(HttpUri.parse("?")).value)
        assertEquals("HTTPS://@EXAMPLE.COM:00443/a//b?old", base.resolve(HttpUri.parse("")).value)
        assertEquals("HTTPS://@EXAMPLE.COM:00443/a//b?old#", base.resolve(HttpUri.parse("#")).value)
        assertEquals("HTTPS://example.net:/x", base.resolve(HttpUri.parse("//example.net:/x")).value)
        assertEquals("http://other.example/a/b", base.resolve(HttpUri.parse("http://other.example/a//../b")).value)
        assertEquals("HTTPS://@EXAMPLE.COM:00443/a//%2e%2e", base.resolve(HttpUri.parse("%2e%2e")).value)
        assertEquals("https://example.com/a", HttpUri.parse("https://example.com").resolve(HttpUri.parse("a")).value)
        val policy = HttpUriPolicies(schemeAndHostCase = SchemeAndHostCase.LowerCase,
            repeatedPathSlashes = RepeatedPathSlashes.Collapse)
        val receiver = HttpUri.parse("https://EXAMPLE.COM", policy)
        val donor = HttpUri.parse("/a//../b")
        assertEquals("https://example.com/a/b", receiver.resolve(donor).value)
        assertEquals(policy, receiver.resolve(donor).policies)
        assertEquals(donor.policies, donor.resolveAgainst(receiver).policies)
        assertFailsWith<IllegalArgumentException> { HttpUri.parse("//example.com").resolve(donor) }
    }

    @Test
    fun representationAndComparisonDoNotMutate() {
        val uri = HttpUri.parse("//example.com/orders///?")
        assertEquals("example.com/orders?", uri.value(without = setOf(UriSlash.AuthorityPrefix, UriSlash.Trailing)))
        assertEquals(uri.toString(), uri.value())
        assertEquals("//example.com/orders///?", uri.value)
        assertEquals("https://example.com/a", HttpUri.parse("https://example.com/a").value(without = setOf(UriSlash.AuthorityPrefix, UriSlash.Leading)))
        assertEquals("//example.com/", HttpUri.parse("//example.com").value(with = setOf(UriSlash.Leading)))
        assertEquals("//example.com", HttpUri.parse("//example.com///").value(without = setOf(UriSlash.Trailing)))
        assertEquals("/orders/", HttpUri.parse("orders").value(with = setOf(UriSlash.Leading, UriSlash.Trailing)))
        assertEquals("/", HttpUri.parse("/").value(without = setOf(UriSlash.Leading, UriSlash.Trailing)))
        assertEquals("?", HttpUri.parse("?").value(with = setOf(UriSlash.Leading, UriSlash.Trailing)))
        assertFailsWith<IllegalArgumentException> { uri.value(with = setOf(UriSlash.Trailing), without = setOf(UriSlash.Trailing)) }

        val a = HttpUri.parse("/orders/?x=1")
        val b = HttpUri.parse("/orders?x=2")
        assertFalse(a.equalsWith(b, SlashComparison.Ignore))
        assertTrue(a.equalsOnlyWith(b, SlashComparison.Ignore, C.Path))
        assertTrue(a.equalsExceptWith(b, SlashComparison.Ignore, C.Query))
        assertFalse(a.equalsOnlyWith(b, SlashComparison.Exact, C.Path))
        assertFalse(HttpUri.parse("").equalsWith(HttpUri.parse("/"), SlashComparison.Ignore))
        assertTrue(HttpUri.parse("//example.com///").equalsWith(HttpUri.parse("//example.com/"), SlashComparison.Ignore))
        assertFalse(HttpUri.parse("/a//b").equalsWith(HttpUri.parse("/a/b"), SlashComparison.Ignore))
    }
}
