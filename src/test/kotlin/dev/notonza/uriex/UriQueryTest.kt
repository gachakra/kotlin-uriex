package dev.notonza.uriex

import dev.notonza.uriex.option.QueryKeyMatching
import kotlin.test.*

class UriQueryTest {

    @Test fun `ordered raw fields retain duplicates null and empty`() {
        val q = UriQuery.parse("a=1&%61=%2F&a&flag&empty=&&=v&x=a=b&")
        assertEquals(listOf("1", null), q.values("a"))
        assertEquals(listOf("1", "/", null), q.decodedValues("a"))
        assertEquals(listOf<String?>(null), q.values("flag"))
        assertEquals(listOf(""), q.values("empty"))
        assertEquals(emptyList(), q.values("missing"))
        assertEquals(listOf(null, "v", null), q.values(""))
        assertEquals(listOf("a=b"), q.values("x"))
        assertTrue(q.hasKey("flag"))
        assertTrue(q.hasDecodedKey("a"))
        assertEquals(q, UriQuery.fromPairs(q.pairs()))
        assertEquals(emptyList(), UriQuery.parse("").pairs())
        assertEquals(listOf(QueryField("", null), QueryField("", null)), UriQuery.parse("&").pairs())
    }

    @Test fun `selection never rewrites raw fields`() {
        val q = UriQuery.parse("tag=php&%74ag=uri&flag&%70age=3")
        assertEquals("tag=php&%74ag=uri&flag", q.only(listOf("tag", "flag"), QueryKeyMatching.Decoded).value)
        assertEquals("tag=php", q.only(listOf("tag")).value)
        assertEquals("tag=php&%74ag=uri&flag", q.except(listOf("page"), QueryKeyMatching.Decoded).value)
        assertEquals("", q.only(emptyList()).value)
        assertEquals(q, q.except(emptyList()))
    }

    @Test fun `raw and data append differ and do not consume empty fields`() {
        val q = UriQuery.parse("flag&")
        assertEquals("flag&&format=csv", q.append("format", "csv").value)
        assertEquals("flag&&filename=books%20%26%20journals.csv", q.appendData("filename", "books & journals.csv").value)
        assertEquals("x=%252F", UriQuery.parse("").appendData("x", "%2F").value)
        assertEquals("x=a=b", UriQuery.parse("").append("x", "a=b").value)
        assertEquals("flag&", q.value)
        assertFailsWith<IllegalArgumentException> { q.append("a=b", "v") }
        assertFailsWith<IllegalArgumentException> { q.append("a", "v&x") }
        assertFailsWith<IllegalArgumentException> { UriQuery.fromPairs(listOf(QueryField("", null))) }
        assertEquals("&", UriQuery.fromPairs(listOf(QueryField("", null), QueryField("", null))).value)
        assertFailsWith<IllegalArgumentException> { UriQuery.parse("&flag").only(listOf("")) }
    }

    @Test fun `percent decoding is lossless and strict text is optional`() {
        val q = UriQuery.parse("x=a+b&%FF=%FE&z=%00&x=%2B")
        assertEquals(listOf("a+b", "+"), q.decodedValues("x"))
        assertEquals(listOf(UriBytes.of(byteArrayOf(-2))), q.decodedByteValues(UriBytes.of(byteArrayOf(-1))))
        assertEquals(listOf("\u0000"), q.decodedValues("z"))
        assertFailsWith<IllegalArgumentException> { q.decodedPairs() }
        assertFalse(q.hasDecodedKey("\uFFFD"))
        assertEquals("%FF=%FE", UriQuery.parse("").appendBytes(UriBytes.of(byteArrayOf(-1)), UriBytes.of(byteArrayOf(-2))).value)
        assertFailsWith<IllegalArgumentException> { q.appendData("x", "\ud800") }
    }

    @Test fun `raw grammar rejects delimiters invalid escapes and non ASCII`() {
        for (raw in listOf("x#frag", "x=é", "x= ", "x=%2", "%GG", "x=\u0000", "\ud800")) {
            assertFailsWith<IllegalArgumentException> { UriQuery.parse(raw) }
        }
        assertEquals("?x=/a", UriQuery.parse("?x=/a").value)
    }
}
