package dev.notonza.uriex

import dev.notonza.uriex.policy.RepeatedPathSlashes
import kotlin.test.*

class UriPathTest {

    @Test fun `preserve path form and segment spelling`() {
        for ((raw, expected) in mapOf(
            "" to emptyList(), "/" to listOf(""), "//" to listOf("", ""),
            "/a//b/" to listOf("a", "", "b", ""), "a:b" to listOf("a:b"),
            "/a%2Fb" to listOf("a%2Fb"), "a/" to listOf("a", ""),
        )) {
            val path = UriPath.parse(raw)
            assertEquals(expected, path.segments())
            assertEquals(path, UriPath.fromSegments(path.segments(), path.isAbsolute))
        }
        assertTrue(UriPath.parse("").isEmpty)
        assertFalse(UriPath.parse("").isRelative)
        assertTrue(UriPath.parse("/").isRoot)
        assertTrue(UriPath.parse("a").isRelative)
        assertEquals(listOf("a/b"), UriPath.parse("/a%2Fb").decodedSegments())
    }

    @Test fun `invalid path and impossible segment list cannot construct values`() {
        for (raw in listOf("a?b", "a#b", "a b", "é", "a%GG", "%2", "\u0000", "\ud800")) {
            assertFailsWith<IllegalArgumentException> { UriPath.parse(raw) }
        }
        assertFailsWith<IllegalArgumentException> { UriPath.fromSegments(emptyList(), true) }
        assertFailsWith<IllegalArgumentException> { UriPath.fromSegments(listOf("")) }
        assertFailsWith<IllegalArgumentException> { UriPath.fromSegments(listOf("a/b")) }
    }

    @Test fun `joining shares only a junction slash and preserves original spelling`() {
        val original = UriPath.parse("/a//")
        assertEquals("/a///b/", original.append("//b/").value)
        assertEquals("/v2/a//", original.prepend("v2").value)
        assertEquals("/a//", original.value)
        assertEquals("/x", UriPath.parse("").append("/x").value)
        assertEquals("/a%2Fb", UriPath.parse("/").appendSegment("a/b").value)
        assertEquals("/%2520", UriPath.parse("/").appendSegment("%20").value)
        assertEquals("/%E6%97%A5", UriPath.parse("/").appendSegment("日").value)
        assertFailsWith<IllegalArgumentException> { original.appendSegment("") }
        assertFailsWith<IllegalArgumentException> { original.appendSegment("\ud800") }
    }

    @Test fun `form slash and dot operations are separate`() {
        assertEquals("/", UriPath.parse("").toAbsolute().value)
        assertEquals("a//", UriPath.parse("//a//").toRelative().value)
        assertEquals("/", UriPath.parse("///").withoutTrailingSlash().value)
        assertEquals("", UriPath.parse("").withoutTrailingSlash().value)
        assertEquals("/a//b/", UriPath.parse("/a//b").withTrailingSlash().value)
        assertEquals("/a/b/%2f/", UriPath.parse("//a///b/%2f//", RepeatedPathSlashes.Collapse).value)
        assertEquals("/a/b", UriPath.parse("/a//../b").removeDotSegments().value)
        assertEquals("/a/", UriPath.parse("/a/.").removeDotSegments().value)
        assertEquals("/", UriPath.parse("/a/..").removeDotSegments().value)
        assertEquals("/a/%2e%2e/b", UriPath.parse("/a/%2e%2e/b").removeDotSegments().value)
        assertFailsWith<IllegalArgumentException> { UriPath.parse("../a").removeDotSegments() }
    }

    @Test fun `lexical hierarchy preserves empty segments`() {
        val p = UriPath.parse("/a/")
        assertTrue(p.isParentOf(UriPath.parse("/a//b")))
        assertFalse(p.isParentOf(UriPath.parse("/a/b")))
        assertTrue(UriPath.parse("/").isAncestorOf(UriPath.parse("/a//b")))
        assertFalse(p.isAncestorOf(p))
        assertNull(UriPath.parse("/").parent())
        assertNull(UriPath.parse("a").parent())
        assertEquals(UriPath.parse("/"), UriPath.parse("/a").parent())
    }

    @Test fun `strict lexical ancestry matches the parent chain across raw paths`() {
        val segments = listOf("", "a", "ab", "%2F", "%2f", ".", "..")
        val paths = buildSet {
            add(UriPath.parse(""))
            add(UriPath.parse("/"))
            for (first in segments) {
                for (second in segments) {
                    for (third in segments) {
                        val raw = "$first/$second/$third"
                        add(UriPath.parse(raw))
                        add(UriPath.parse("/$raw"))
                    }
                }
            }
            for (segment in segments) {
                add(UriPath.parse(segment))
                add(UriPath.parse("/$segment"))
            }
        }

        for (path in paths) {
            val ancestors = generateSequence(path.parent()) { it.parent() }.toSet()
            for (candidate in paths) {
                val expected = candidate in ancestors
                assertEquals(expected, candidate.isAncestorOf(path), "$candidate -> $path")
                assertEquals(expected, path.isDescendantOf(candidate), "$path <- $candidate")
            }
        }
    }

    @Test fun `deep hierarchy needs only the raw prefix and a slash boundary`() {
        val deep = UriPath.parse("/a" + "/b".repeat(65_536))
        assertTrue(UriPath.parse("/").isAncestorOf(deep))
        assertTrue(UriPath.parse("/a").isAncestorOf(deep))
        assertFalse(UriPath.parse("/ab").isAncestorOf(deep))
        assertFalse(UriPath.parse("/a/").isAncestorOf(deep))
        assertFalse(UriPath.parse("a").isAncestorOf(deep))
        assertFalse(deep.isAncestorOf(deep))
    }

    @Test fun `byte values preserve arbitrary octets and are immutable`() {
        val bytes = byteArrayOf(-1, 0)
        val immutable = UriBytes.of(bytes)
        bytes[0] = 0
        immutable.toByteArray()[0] = 0
        assertEquals(UriBytes.of(byteArrayOf(-1, 0)), immutable)
        assertEquals(immutable.hashCode(), UriBytes.of(byteArrayOf(-1, 0)).hashCode())
        assertEquals(listOf(immutable), UriPath.parse("/%FF%00").decodedByteSegments())
        assertFailsWith<IllegalArgumentException> { immutable.utf8() }
        assertEquals("/%FF%00", UriPath.parse("/").appendSegment(immutable).value)
    }
}
