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

    @Test fun contextLossRemainsRecognizableForExistingRecoveryAndSuccessReturnsValue() {
        val loss = IllegalStateException("EGL_CONTEXT_LOST: injected")
        assertSame(loss, assertFailsWith<IllegalStateException> { guardSelectionUpload<Unit> { mark -> mark(); throw loss } })
        assertTrue(isPreviewContextLoss(loss))
        assertFalse(isPreviewContextLoss(IllegalStateException("not lost")))
        assertEquals(42, guardSelectionUpload { mark -> mark(); 42 })
    }
}
