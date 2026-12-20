package dev.notonza.uriex

import kotlin.test.Test
import kotlin.test.assertTrue

class BuildEnvironmentTest {
    @Test
    fun `test JVM meets minimum Java requirement`() {
        assertTrue(Runtime.version().feature() >= 25)
    }
}
