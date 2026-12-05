package com.vibetoon.desktop

/** Upload may already have changed the GL texture/scene; the prior preview is not guaranteed. */
internal class SelectionUploadUncertainException(cause: Exception) :
    IllegalStateException("Layer upload or cleanup failed; preview state is uncertain: ${cause.javaClass.simpleName}: ${cause.message}", cause)

internal fun isPreviewContextLoss(error: Throwable): Boolean =
    error is IllegalStateException && error.message?.startsWith("EGL_CONTEXT_LOST:") == true

/** Cleanup errors may be attached to a wrapped primary exception. */
internal fun selectionCleanupFailures(error: Throwable): List<Throwable> = buildList {
    for (item in error.suppressed.toList() + (error.cause?.suppressed?.toList() ?: emptyList()))
        if (none { it === item }) add(item)
}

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

/** Exceptions before upload can be reported without a fatal renderer error; Errors cannot. */
internal fun selectionNeedsShutdown(error: Throwable): Boolean =
    error !is Exception || error is SelectionUploadUncertainException

/** Context recovery must reload the initial PSD if no selection was ever committed. */
internal fun restorePsdAfterRecovery(hasPsd: Boolean, selectedIndex: Int?, initial: () -> Unit, selected: (Int) -> Unit) {
    if (!hasPsd) return
    if (selectedIndex == null) initial() else selected(selectedIndex)
}

/** Always close exactly once; a cleanup failure must not mask the original operation failure. */
internal fun <D, T> withPsdDocument(open: () -> D, close: (D) -> Unit, action: (D) -> T): T {
    val document = open()
    var failure: Throwable? = null
    try {
        return action(document)
    } catch (t: Throwable) {
        failure = t
        throw t
    } finally {
        if (failure == null) close(document)
        else try { close(document) } catch (cleanup: Throwable) {
            if (failure !== cleanup) failure.addSuppressed(cleanup)
        }
    }
}
