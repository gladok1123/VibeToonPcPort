package com.vibetoon.desktop.export

import com.vibetoon.nativebridge.LayerInfo
import java.nio.ByteBuffer
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Test-only fake; no native PSD/GPU resources are opened. */
class IsolatedPsdLifetimeTest {
    private class FakeReader : IsolatedPsdReader {
        var opens = 0; var closes = 0; var decodedIndex: Int? = null; var openPath = ""
        var openError: Throwable? = null; var decodeError: Throwable? = null; var closeError: Throwable? = null
        override fun open(path: String): Long { opens++; openPath = path; openError?.let { throw it }; return 41 }
        override fun count(handle: Long): Int = 2
        override fun info(handle: Long, index: Int) = LayerInfo(index, "layer $index", 0, 0, 1, 1, 1f, true,
            if (index == 0) 1 else 0, -1, "norm", false)
        override fun decode(handle: Long, index: Int, pixels: ByteBuffer, stride: Int): Int {
            decodedIndex = index; decodeError?.let { throw it }
            pixels.put(0, 32); pixels.put(1, 64); pixels.put(2, 96); pixels.put(3, 128.toByte())
            return stride
        }
        override fun close(handle: Long) { closes++; closeError?.let { throw it } }
    }

    @Test fun successClosesOnceAndFirstMeansFirstPreviewablePhysicalLayer() {
        val fake = FakeReader()
        val image = isolatedPsdFrame(Path.of("test path", "sample.psd"), -1, fake)
        assertEquals(1, fake.opens); assertEquals(1, fake.closes); assertEquals(1, fake.decodedIndex)
        assertTrue(fake.openPath.contains("test path"))
        assertEquals(1, image.width); assertEquals(1, image.height); assertEquals(128, image.getRGB(0, 0) ushr 24)
    }

    @Test fun invalidIndexAndFailedOpenDoNotAttemptClose() {
        val fake = FakeReader()
        assertFailsWith<IllegalArgumentException> { isolatedPsdFrame(Path.of("x"), -2, fake) }
        assertEquals(0, fake.opens); assertEquals(0, fake.closes)
        val openError = IllegalStateException("open failed"); fake.openError = openError
        assertSame(openError, assertFailsWith<IllegalStateException> { isolatedPsdFrame(Path.of("x"), 1, fake) })
        assertEquals(1, fake.opens); assertEquals(0, fake.closes)
    }

    @Test fun unsupportedAndOutOfRangeRecordsCloseWithoutDecoding() {
        for (index in listOf(0, 2, Int.MAX_VALUE)) {
            val fake = FakeReader()
            assertFailsWith<IllegalArgumentException> { isolatedPsdFrame(Path.of("x"), index, fake) }
            assertEquals(1, fake.opens); assertEquals(1, fake.closes); assertEquals(null, fake.decodedIndex)
        }
    }

    @Test fun decodeAndCloseFailuresRemainDistinguishableAndNoFrameIsReturned() {
        val fake = FakeReader()
        val decode = IllegalStateException("decode failed"); val close = IllegalStateException("close failed")
        fake.decodeError = decode; fake.closeError = close
        var frameReturned = false
        val error = assertFailsWith<IllegalStateException> {
            isolatedPsdFrame(Path.of("x"), 1, fake); frameReturned = true
        }
        assertSame(decode, error); assertSame(close, error.suppressed.single())
        assertEquals(1, fake.closes); assertFalse(frameReturned)
        val diagnostics = exportErrorLines(error)
        assertEquals("Export failed: decode failed", diagnostics[0])
        assertTrue(diagnostics[1].contains("close failed"))
    }

    private class NoSuppressionException(message: String) : Exception(message, null, false, true)

    @Test fun disabledSuppressionStillReportsPrimaryAndCloseFailure() {
        val fake = FakeReader(); val primary = NoSuppressionException("decode failed")
        val close = IllegalStateException("close failed")
        fake.decodeError = primary; fake.closeError = close
        val error = assertFailsWith<PsdExportCleanupException> { isolatedPsdFrame(Path.of("x"), 1, fake) }
        assertSame(primary, error.cause); assertSame(close, error.suppressed.single())
        assertEquals(1, fake.closes)
        val lines = exportErrorLines(error)
        assertEquals("Export failed: decode failed", lines.first())
        assertTrue(lines.any { it.contains("close failed") })
    }

    @Test fun closeFailureAfterDecodePreventsReturningAFrame() {
        val fake = FakeReader(); val close = IllegalStateException("close failed"); fake.closeError = close
        var frameReturned = false
        assertSame(close, assertFailsWith<IllegalStateException> {
            isolatedPsdFrame(Path.of("x"), 1, fake); frameReturned = true
        })
        assertEquals(1, fake.decodedIndex); assertEquals(1, fake.closes); assertFalse(frameReturned)
    }
}
