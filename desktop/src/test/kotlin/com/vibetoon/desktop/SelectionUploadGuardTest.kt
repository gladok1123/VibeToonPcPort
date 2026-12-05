package com.vibetoon.desktop

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class SelectionUploadGuardTest {
    @Test fun errorsBeforeUploadStayRecoverableAndPreserveTheOriginalException() {
        val invalid = IllegalArgumentException("bad record")
        assertSame(invalid, assertFailsWith<IllegalArgumentException> { guardSelectionUpload<Unit> { throw invalid } })
        val decode = IllegalStateException("decode failed")
        assertSame(decode, assertFailsWith<IllegalStateException> { guardSelectionUpload<Unit> { throw decode } })
    }

    @Test fun uploadAndSubsequentCleanupFailuresAreUncertain() {
        val upload = IllegalStateException("GL failure")
        val caught = assertFailsWith<SelectionUploadUncertainException> {
            guardSelectionUpload<Unit> { mark -> mark(); throw upload }
        }
        assertSame(upload, caught.cause)
        val close = IllegalStateException("close failure")
        val cleanup = assertFailsWith<SelectionUploadUncertainException> {
            guardSelectionUpload<Unit> { mark -> try { mark() } finally { throw close } }
        }
        assertSame(close, cleanup.cause)
    }

    @Test fun cleanupNeverMasksPrimaryFailureAndRunsExactlyOnce() {
        var opens = 0; var closes = 0
        val primary = IllegalStateException("EGL_CONTEXT_LOST: injected")
        val cleanup = IllegalStateException("close failed")
        val caught = assertFailsWith<IllegalStateException> {
            guardSelectionUpload<Unit> { mark ->
                withSelectionDocument({ opens++; 12 }, { closes++; throw cleanup }) { _: Int -> mark(); throw primary }
            }
        }
        assertSame(primary, caught)
        assertTrue(isPreviewContextLoss(caught))
        assertSame(cleanup, caught.suppressed.single())
        assertEquals(1, opens); assertEquals(1, closes)
        val upload = IllegalStateException("upload failed")
        val wrapped = assertFailsWith<SelectionUploadUncertainException> {
            guardSelectionUpload<Unit> { mark ->
                withSelectionDocument({ 1 }, { throw cleanup }) { _: Int -> mark(); throw upload }
            }
        }
        assertSame(upload, wrapped.cause)
        assertSame(cleanup, upload.suppressed.single())
        val closeOnly = assertFailsWith<SelectionUploadUncertainException> {
            guardSelectionUpload<Unit> { mark -> withSelectionDocument({ 1 }, { throw cleanup }) { _: Int -> mark() } }
        }
        assertSame(cleanup, closeOnly.cause)
        assertEquals(8, withSelectionDocument({ 7 }, { closes++ }) { it + 1 })
        assertEquals(2, closes)
        assertFailsWith<IllegalArgumentException> {
            withSelectionDocument<Int, Unit>({ throw IllegalArgumentException("open") }, { closes++ }) { }
        }
        assertEquals(2, closes)
    }

    @Test fun cleanupDiagnosticsIncludeWrappedFailuresWithoutDuplicateIdentity() {
        val first = IllegalStateException("first close")
        val second = IllegalStateException("second close")
        val cause = IllegalStateException("upload")
        cause.addSuppressed(first); cause.addSuppressed(second)
        val wrapper = SelectionUploadUncertainException(cause)
        wrapper.addSuppressed(first)
        val failures = selectionCleanupFailures(wrapper)
        assertEquals(2, failures.size)
        assertSame(first, failures[0]); assertSame(second, failures[1])
        assertTrue(selectionCleanupFailures(IllegalStateException("no cleanup")).isEmpty())
    }

    @Test fun contextLossRemainsRecognizableForExistingRecoveryAndSuccessReturnsValue() {
        val loss = IllegalStateException("EGL_CONTEXT_LOST: injected")
        assertSame(loss, assertFailsWith<IllegalStateException> { guardSelectionUpload<Unit> { mark -> mark(); throw loss } })
        assertTrue(isPreviewContextLoss(loss))
        assertFalse(isPreviewContextLoss(IllegalStateException("not lost")))
        assertEquals(42, guardSelectionUpload { mark -> mark(); 42 })
    }
}
