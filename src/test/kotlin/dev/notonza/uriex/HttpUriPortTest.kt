package dev.notonza.uriex

import dev.notonza.uriex.component.HttpUriComponent as C
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HttpUriPortTest {

    @Test
    fun distinguishRawExplicitAndEffectivePort() {
        data class Example(val input: String, val raw: String?, val numeric: Int?, val effective: Int?)
        for (example in listOf(
            Example("http://example.com", null, null, 80),
            Example("HTTPS://example.com", null, null, 443),
            Example("https://example.com:", "", null, 443),
            Example("https://example.com:00443", "00443", 443, 443),
            Example("https://example.com:0", "0", 0, 0),
            Example("//example.com:8443", "8443", 8443, 8443),
            Example("//example.com:", "", null, null),
            Example("//example.com", null, null, null),
            Example("/a", null, null, null),
        )) {
            val uri = HttpUri.parse(example.input)
            assertEquals(example.raw, uri.rawPort)
            assertEquals(example.raw, uri.component(C.Port))
            assertEquals(example.numeric, uri.port)
            assertEquals(example.effective, uri.effectivePort)
            assertEquals(example.raw != null, uri.hasPort)
            assertEquals(example.input, uri.value)
        }
    }

    @Test
    fun integerBoundIsNotNetworkPortBound() {
        val max = HttpUri.parse("//example.com:2147483647")
        assertEquals(Int.MAX_VALUE, max.port)
        assertEquals(65536, HttpUri.parse("//example.com:65536").port)
        val padded = "0".repeat(128) + "2147483647"
        val paddedUri = HttpUri.parse("//example.com:$padded")
        assertEquals(padded, paddedUri.rawPort)
        assertEquals(Int.MAX_VALUE, paddedUri.port)
        assertEquals(max, paddedUri.normalize())
        assertEquals(0, HttpUri.parse("//example.com:" + "0".repeat(128)).port)

        for (invalid in listOf("2147483648", "0002147483648", "9999999999999999999999", "-1", "+1")) {
            assertFailsWith<IllegalArgumentException> { HttpUri.parse("//example.com:$invalid") }
            assertFailsWith<IllegalArgumentException> { max.withRawPort(invalid) }
            assertFailsWith<IllegalArgumentException> { HttpUri.fromComponents(host = "example.com", rawPort = invalid) }
            assertFailsWith<IllegalArgumentException> { max.toBuilder().rawPort(invalid).build() }
        }
    }

    @Test
    fun numericReplacementIsExplicitAndImmutable() {
        val original = HttpUri.parse("https://example.com:00443/a")
        assertEquals("https://example.com:443/a", original.withPort(443).value)
        assertEquals("https://example.com:0/a", original.withPort(0).value)
        assertEquals("https://example.com/a", original.withPort(null).value)
        assertEquals("https://example.com:/a", original.withRawPort("").value)
        assertNull(original.withRawPort("").port)
        assertTrue(original.withRawPort("").hasPort)
        assertEquals("https://example.com:08443/a", original.toBuilder().rawPort("08443").build().value)
        assertEquals("https://example.com:8443/a", original.toBuilder().port(8443).build().value)
        assertFailsWith<IllegalArgumentException> { original.withPort(-1) }
        assertFailsWith<IllegalArgumentException> { original.toBuilder().port(-1).build() }
        assertFailsWith<IllegalArgumentException> { HttpUri.parse("/a").withPort(80) }
        assertEquals("00443", original.rawPort)
    }
}
