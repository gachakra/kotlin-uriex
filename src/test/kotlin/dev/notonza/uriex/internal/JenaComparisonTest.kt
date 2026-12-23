package dev.notonza.uriex.internal

import dev.notonza.uriex.HttpUri
import org.apache.jena.rfc3986.IRI3986
import org.apache.jena.rfc3986.IRIParseException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Compare independent parsers over their common lexical scope, not scheme warnings. */
class JenaComparisonTest {

    private fun jenaParts(iri: IRI3986): RawComponents = RawComponents(
        scheme   = iri.scheme(),
        userInfo = iri.userInfo(),
        host     = iri.host(),
        port     = iri.port(),
        path     = iri.path(),
        query    = iri.query(),
        fragment = iri.fragment(),
    )

    private fun assertSharedParse(input: String, expected: RawComponents) {
        val jena = IRI3986.createSyntax(input)
        assertEquals(expected, jenaParts(jena), "Jena components: $input")
        assertEquals(input, jena.str(), "Jena spelling: $input")
        val actual = HttpUriParser.parse(input)
        assertEquals(expected, actual, "UriEx components: $input")
        assertEquals(input, actual.render(), "UriEx spelling: $input")
        assertEquals(actual, actual.checked())
    }

    private fun assertSharedSuffixes(authority: RawComponents, paths: List<String>) {
        for (path in paths) {
            for (query in listOf(null, "", "flag&x=%2B&x=+?")) {
                for (fragment in listOf(null, "", "%23?")) {
                    val expected = authority.copy(path = path, query = query, fragment = fragment)
                    assertSharedParse(expected.render(), expected)
                }
            }
        }
    }

    @Test
    fun generatedAuthorityReferencesPreserveEachRawField() {
        val paths = listOf("", "/", "/a//../b", "/p%2f%FF")
        for (scheme in listOf(null, "http", "HTTPS")) {
            for (userInfo in listOf(null, "", "Rea%64er:p%40ss")) {
                for (host in listOf("Example.COM", "_service.example", "exa%6Dple.com", "[2001:0DB8::1]", "[v1.a:b]")) {
                    for (port in listOf(null, "", "0", "00443", "65536", "0002147483647")) {
                        assertSharedSuffixes(RawComponents(scheme, userInfo, host, port), paths)
                    }
                }
            }
        }
    }

    @Test
    fun generatedRelativeReferencesPreserveAbsenceAndEmptyFields() {
        assertSharedSuffixes(RawComponents(), listOf("", "/", "a", "a/b:c", "./a:b", "/a:b", "/a//../b", "%00/%FF"))
    }

    @Test
    fun ipv6CompressionAndEmbeddedIpv4Grammar() {
        // Explicitly recorded Jena 6.4.0 rejections of valid single-hextet compression.
        val jenaRejects = setOf(
            "::0DB8:A:0:0123:f:0:1", "2001::A:0:0123:f:0:1", "2001:0DB8::0:0123:f:0:1",
            "2001:0DB8:A::0123:f:0:1", "2001:0DB8:A:0::f:0:1", "2001:0DB8:A:0:0123::0:1",
            "2001:0DB8:A:0:0123:f:0::", "1:2:3:4:5::192.0.2.1",
        )

        fun check(literal: String) {
            val host = "[$literal]"
            val input = "//$host/"
            val expected = RawComponents(host = host, path = "/")
            if (literal in jenaRejects) {
                assertEquals(expected, HttpUriParser.parse(input))
                assertEquals(input, expected.checked().render())
                assertFailsWith<IRIParseException>(input) { IRI3986.createSyntax(input) }
            } else {
                assertSharedParse(input, expected)
            }
        }

        // Construct expanded/compressed groups independently of either parser.
        val groups = listOf("2001", "0DB8", "A", "0", "0123", "f", "0", "1")
        check(groups.joinToString(":"))
        for (prefix in 0 until 8) {
            for (suffix in 0 until (8 - prefix)) {
                check(groups.take(prefix).joinToString(":") + "::" + groups.takeLast(suffix).joinToString(":"))
            }
        }
        for (literal in listOf(
            "1:2:3:4:5:6:192.0.2.1", "::192.0.2.1", "::ffff:192.0.2.1",
            "1:2:3:4:5::192.0.2.1", "1:2::5:6:192.0.2.1",
        )) {
            check(literal)
        }
    }

    @Test
    fun sharedMalformedSyntaxIsRejected() {
        for (input in listOf(
            "/a b", "/%gg", "/%2", "//a@b@c", "//a:abc", "//[00000::]",
            "//[v1.a%20]", "//[::1", "//[1:2:3:4:5:6:7]", "//[1:2:3:4:5:6:7:8:9]",
        )) {
            assertFailsWith<IRIParseException>(input) { IRI3986.createSyntax(input) }
            assertFailsWith<IllegalArgumentException>(input) { HttpUriParser.parse(input) }
        }
    }

    @Test
    fun explicitDifferencesAreNotTreatedAsOracleFailures() {
        // IRI input and URI schemes/empty authority outside the HTTP UriEx model.
        for (input in listOf("https://example.com/é", "ftp://example.com", "http:///a")) {
            assertEquals(input, IRI3986.createSyntax(input).str())
            assertFailsWith<IllegalArgumentException>(input) { HttpUriParser.parse(input) }
        }

        // Known Jena 6.4.0 deviations from the ASCII RFC 3986 IP-literal grammar.
        for (input in listOf("//[v1.]", "//[::ffff:192.00.2.1]", "//[1::2::3]", "//[::1]suffix")) {
            assertEquals(input, IRI3986.createSyntax(input).str())
            assertFailsWith<IllegalArgumentException>(input) { HttpUriParser.parse(input) }
        }
        val input = "//[Vf.a:b]"
        assertFailsWith<IRIParseException> { IRI3986.createSyntax(input) }
        assertEquals(RawComponents(host = "[Vf.a:b]"), HttpUriParser.parse(input))
    }

    @Test
    fun sharedResolutionExamples() {
        val base = "http://a/b/c/d;p?q"
        val jena = IRI3986.createSyntax(base)
        val uri = HttpUri.parse(base)
        for ((reference, expected) in mapOf(
            "g" to "http://a/b/c/g",
            "../g" to "http://a/b/g",
            "//g" to "http://g",
            "" to base,
            "?y" to "http://a/b/c/d;p?y",
            "?" to "http://a/b/c/d;p?",
            "#" to "$base#",
            "g?y/./x" to "http://a/b/c/g?y/./x",
            "g#s/../x" to "http://a/b/c/g#s/../x",
        )) {
            assertEquals(expected, jena.resolve(IRI3986.createSyntax(reference)).str(), "Jena: $reference")
            assertEquals(expected, uri.resolve(HttpUri.parse(reference)).value, "UriEx: $reference")
        }
    }
}
