package com.vibetoon.desktop

/** Upload may already have changed the GL texture/scene; the prior preview is not guaranteed. */
internal class SelectionUploadUncertainException(cause: Exception) :
    IllegalStateException("Layer upload or cleanup failed; preview state is uncertain: ${cause.javaClass.simpleName}: ${cause.message}", cause)

internal fun isPreviewContextLoss(error: Throwable): Boolean =
    error is IllegalStateException && error.message?.startsWith("EGL_CONTEXT_LOST:") == true

/** Mark the exact boundary before the first potentially mutating upload; also covers document close. */
internal fun <T> guardSelectionUpload(block: (markUploadAttempt: () -> Unit) -> T): T {
    var attempted = false
    try {
        return block { attempted = true }
    } catch (e: Exception) {
        if (attempted && !isPreviewContextLoss(e)) throw SelectionUploadUncertainException(e)
        throw e
    }
}
