package dev.notonza.uriex

import dev.notonza.uriex.component.HttpUriComponent as C
import dev.notonza.uriex.composition.HttpUriComposition as Projection
import dev.notonza.uriex.policy.HttpUriPolicies
import dev.notonza.uriex.policy.RepeatedPathSlashes
import dev.notonza.uriex.policy.SchemeAndHostCase
import dev.notonza.uriex.policy.WhenRelativePathWithHost
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HttpUriTest {

    @Test
    fun rawValueAndPresence() {
        val uri = HttpUri.parse("HTTPS://Reader@Example.COM:00443/Orders?flag#")
        assertEquals("HTTPS", uri.scheme)
        assertEquals("Reader", uri.userInfo)
        assertEquals("Example.COM", uri.host)
        assertEquals("00443", uri.rawPort)
        assertEquals("/Orders", uri.path)
        assertEquals("flag", uri.query)
        assertEquals("", uri.fragment)
        assertTrue(uri.isAbsolute && uri.isHttps && uri.hasFragment && uri.hasPort)
        assertEquals(uri.value, uri.toString())
        assertEquals(UriPath.parse("/Orders"), uri.uriPath)
        assertEquals(UriQuery.parse("flag"), uri.uriQuery)

        val empty = HttpUri.parse("")
        assertTrue(empty.isEmpty)
        assertFalse(empty.hasPath)
        assertNull(empty.uriQuery)
        assertEquals(UriQuery.parse(""), HttpUri.parse("?").uriQuery)
        assertTrue(HttpUri.parse("https://example.com:").hasPort)
        assertEquals("", HttpUri.parse("https://example.com:").rawPort)
    }

    @Test
    fun policyOrderAndValidation() {
        val policies = HttpUriPolicies(
            whenRelativePathWithHost = WhenRelativePathWithHost.ToAbsoluteRemovingDots,
            schemeAndHostCase = SchemeAndHostCase.LowerCase,
            repeatedPathSlashes = RepeatedPathSlashes.Collapse,
        )
        val uri = HttpUri.fromComponents(
            scheme = "HTTPS", host = "EX%4Ample.COM", path = "a//../b",
            query = "x=//", fragment = "//", policies = policies,
        )
        assertEquals("https://ex%4Ample.com/a/b?x=//#//", uri.value)
        assertEquals(policies, uri.policies)
        assertEquals("https://ex%4Ample.com/a/b?x=//#//",
            uri.withPolicies(HttpUriPolicies()).value)

        assertEquals("//example.com/a/../b", HttpUri.fromComponents(host = "example.com", path = "a/../b").value)
        assertFailsWith<IllegalArgumentException> {
            HttpUri.fromComponents(host = "example.com", path = "a",
                policies = HttpUriPolicies(whenRelativePathWithHost = WhenRelativePathWithHost.Throw))
        }
        assertFailsWith<IllegalArgumentException> { HttpUri.parse("http:///a", policies) }
        assertFailsWith<IllegalArgumentException> { HttpUri.fromComponents(host = "example.com", path = "a?new", policies = policies) }
        assertFailsWith<IllegalArgumentException> { HttpUri.fromComponents(path = "//not-a-path", policies = policies) }
        assertFailsWith<IllegalArgumentException> { HttpUri.fromComponents(host = "example.com", path = "x%/../a", policies = policies) }
    }

    @Test
    fun typedReplacementAndAtomicTransfer() {
        val uri = HttpUri.parse("http://Reader@example.com:8080/orders?old#top")
        val changed = uri.withPath(uri.uriPath.appendSegment("a/b"))
            .withQuery(uri.uriQuery!!.appendData("name", "a+b"))
        assertEquals("http://Reader@example.com:8080/orders/a%2Fb?old&name=a%2Bb#top", changed.value)
        assertEquals("http://Reader@example.com:8080/orders?old#top", uri.value)
        assertEquals("http://Reader@example.com:8080/orders#top", uri.withQuery(null).value)

        val donor = HttpUri.parse("https://preview.example.com?")
        assertEquals("https://Reader@preview.example.com/orders?old#top",
            uri.replaceFrom(donor, C.Scheme, C.Host, C.Port).value)
        assertEquals("https://preview.example.com:8080?", uri.replaceFromExcept(donor, C.Port).value)
        assertEquals("http://Reader@example.com:8080/orders?#top", uri.overlayOnly(donor, C.Query).value)
        assertEquals("https://Reader@preview.example.com:8080/orders?#top", uri.overlay(donor).value)
        assertEquals(uri, uri.replaceFrom(donor))
        assertEquals(uri, uri.overlayOnly(donor))
        assertEquals("?", HttpUri.parse("?#").replaceFrom(HttpUri.parse("?"), C.Fragment).value)
        assertFailsWith<IllegalArgumentException> { uri.withHost(null) }
        assertEquals("/orders?old#top", uri.replaceFrom(HttpUri.parse(""), C.Scheme, C.UserInfo, C.Host, C.Port).value)
        assertFailsWith<IllegalArgumentException> { uri.withPath("/new?injected") }
        assertFailsWith<IllegalArgumentException> { uri.withQuery("x#injected") }
        assertFailsWith<IllegalArgumentException> { uri.replace(C.Path, null) }
        var called = 0
        assertEquals("http://Reader@example.com:8080/orders?old#TOP",
            uri.transform(C.Fragment) { called++; it?.uppercase() }.value)
        assertEquals(1, called)
    }

    @Test
    fun selectionAndCompositionAreDifferent() {
        val uri = HttpUri.parse("https://guest@example.com:08443/books/?lang=ja#reviews")
        val expected = listOf(
            uri.value, "https://example.com:08443", "https://example.com:08443/books/",
            "https://example.com:08443/books/?lang=ja", "//guest@example.com:08443",
            "//guest@example.com:08443/books/", "//guest@example.com:08443/books/?lang=ja",
            "//example.com:08443", "//example.com:08443/books/", "//example.com:08443/books/?lang=ja",
            "/books/", "/books/?lang=ja", "/books/#reviews", "/books/?lang=ja#reviews",
            "https://guest@example.com:08443/books/#reviews", "https://guest@example.com:08443/books/?lang=ja",
        )
        assertEquals(expected, Projection.entries.map { uri.compose(it).value })
        val path = HttpUri.parse("/orders")
        assertEquals(mapOf(C.Host to null, C.Path to "/orders"), path.componentsOnly(C.Path, C.Host))
        assertEquals(listOf(C.Host, C.Path), path.componentsOnly(C.Path, C.Host).keys.toList())
        assertFalse(path.componentsOnly(C.Host).containsKey(C.Query))
        assertEquals(C.entries.filter { it != C.Query }, uri.componentsExcept(C.Query).keys.toList())
        assertEquals("", path.compose(Projection.Origin).value)
        assertFailsWith<IllegalArgumentException> {
            HttpUri.parse("https://example.com//a").compose(Projection.Path)
        }
        assertFailsWith<IllegalArgumentException> {
            HttpUri.parse("https://example.com//a").replaceFrom(HttpUri.parse(""), C.Scheme, C.Host)
        }
    }

    @Test
    fun builderAndComponentFactories() {
        val path = UriPath.fromSegments(listOf("a", "b"), absolute = false)
        val query = UriQuery.fromPairs(listOf(QueryField("flag", null), QueryField("empty", "")))
        val expected = "https://example.com:00443/a/b?flag&empty="
        val uri = HttpUri.fromComponents(scheme = "https", host = "example.com", rawPort = "00443",
            path = path, query = query)
        assertEquals(expected, uri.value)
        assertEquals(uri, HttpUri.fromComponents(scheme = "https", host = "example.com", rawPort = "00443",
            path = path, query = query.value))
        assertEquals(uri, HttpUri.fromComponents(scheme = "https", host = "example.com", rawPort = "00443",
            path = path.value, query = query))
        val builder = HttpUri.builder().scheme("https").path(path).query(query).rawPort("00443")
        assertFailsWith<IllegalArgumentException> { builder.build() }
        val built = builder.host("example.com").build()
        assertEquals(expected, built.value)
        assertEquals("https://example.com:00443/other?flag&empty=", builder.path("other").build().value)
        assertEquals(expected, built.value)
        assertEquals("https://example.com:00443/a/b", built.toBuilder().query(null).build().value)
        assertEquals(expected, built.value)
    }

    @Test
    fun structuralEqualityAndPolicyEquality() {
        val a = HttpUri.parse("https://example.com/a")
        val b = a.withPolicies(HttpUriPolicies(repeatedPathSlashes = RepeatedPathSlashes.Collapse))
        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
        assertFalse(a.equalsIncludingPolicies(b))
        assertEquals(1, setOf(a, b).size)
        assertNotEquals(a, HttpUri.parse("HTTPS://example.com/a"))
        assertNotEquals(HttpUri.parse("/%2f"), HttpUri.parse("/%2F"))
        assertNotEquals(HttpUri.parse("/a?"), HttpUri.parse("/a"))
        assertTrue(a.equalsOnly(HttpUri.parse("https://other.example/a"), C.Path))
        assertTrue(a.equalsExcept(HttpUri.parse("https://other.example/a"), C.Host))
        assertTrue(a.equalsOnly(HttpUri.parse("/other")))
    }
}
