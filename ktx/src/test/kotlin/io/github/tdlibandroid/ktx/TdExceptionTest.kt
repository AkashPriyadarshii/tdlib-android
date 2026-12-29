package io.github.tdlibandroid.ktx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TdExceptionTest {

    @Test
    fun testFloodWaitParsing() {
        val ex = TdException(code = 429, message = "FLOOD_WAIT_42")
        assertTrue(ex.isFloodWait)
        assertEquals(42L, ex.floodWaitSeconds)
        assertFalse(ex.isUnauthorized)
    }

    @Test
    fun testFloodWaitCaseInsensitive() {
        val ex = TdException(code = 429, message = "flood_wait_7")
        assertTrue(ex.isFloodWait)
        assertEquals(7L, ex.floodWaitSeconds)
    }

    @Test
    fun testRetryAfter429Parsing() {
        val ex = TdException(code = 429, message = "Too Many Requests: retry after 42")
        assertTrue(ex.isFloodWait)
        assertEquals(42L, ex.floodWaitSeconds)
        assertFalse(ex.isUnauthorized)
    }

    @Test
    fun testRetryAfterCaseInsensitive() {
        val ex = TdException(code = 429, message = "TOO MANY REQUESTS: RETRY AFTER 15")
        assertTrue(ex.isFloodWait)
        assertEquals(15L, ex.floodWaitSeconds)
    }

    @Test
    fun testRetryAfterNon429IsNotFloodWait() {
        val ex = TdException(code = 400, message = "retry after 42")
        assertFalse(ex.isFloodWait)
        assertEquals(0L, ex.floodWaitSeconds)
    }

    @Test
    fun testRetryAfterIntegerOverflow() {
        val ex = TdException(code = 429, message = "Too Many Requests: retry after 999999999999")
        assertTrue(ex.isFloodWait)
        assertEquals(0L, ex.floodWaitSeconds)
    }

    @Test
    fun testFloodWaitIntegerOverflow() {
        val ex = TdException(code = 429, message = "FLOOD_WAIT_999999999999")
        assertTrue(ex.isFloodWait)
        assertEquals(0L, ex.floodWaitSeconds)
    }

    @Test
    fun testNonFloodWaitException() {
        val ex = TdException(code = 400, message = "PHONE_NUMBER_INVALID")
        assertFalse(ex.isFloodWait)
        assertEquals(0L, ex.floodWaitSeconds)
        assertFalse(ex.isUnauthorized)
    }

    @Test
    fun testUnauthorizedException() {
        val ex = TdException(code = 401, message = "Unauthorized")
        assertFalse(ex.isFloodWait)
        assertEquals(0L, ex.floodWaitSeconds)
        assertTrue(ex.isUnauthorized)
    }

    @Test
    fun testMalformedFloodWaitMessage() {
        val ex = TdException(code = 429, message = "FLOOD_WAIT_INVALID_NUMBER")
        assertTrue(ex.isFloodWait)
        assertEquals(0L, ex.floodWaitSeconds)
    }

    @Test
    fun testFloodWaitTrailingSpace() {
        val ex = TdException(code = 429, message = "FLOOD_WAIT_42 ")
        assertTrue(ex.isFloodWait)
        assertEquals(42L, ex.floodWaitSeconds)
    }

    @Test
    fun testFloodWaitEmptySuffix() {
        val ex = TdException(code = 429, message = "FLOOD_WAIT_")
        assertTrue(ex.isFloodWait)
        assertEquals(0L, ex.floodWaitSeconds)
    }

    @Test
    fun testNullMessageDefaultsToEmpty() {
        val ex = TdException(code = 500, message = null)
        assertEquals("", ex.message)
        assertFalse(ex.isFloodWait)
        assertEquals(0L, ex.floodWaitSeconds)
        assertFalse(ex.isUnauthorized)
    }

    @Test
    fun testNullMessageWith429IsNotFloodWait() {
        val ex = TdException(code = 429, message = null)
        assertEquals("", ex.message)
        assertFalse(ex.isFloodWait)
        assertEquals(0L, ex.floodWaitSeconds)
    }
}
