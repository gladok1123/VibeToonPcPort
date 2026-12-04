package com.vibetoon.desktop

import com.vibetoon.nativebridge.PsdNative
import java.nio.ByteBuffer

/** Isolated, fitted layer preview; not PSD document composition or export. All calls use the GL worker. */
internal fun loadPsdLayer(host: Long, path: String, requestedIndex: Int?, state: DesktopLayerState) {
    val doc = PsdNative.nativeOpen(path)
    try {
        val records = (0 until PsdNative.nativeGetLayerCount(doc)).map { PsdNative.nativeGetLayerInfo(doc, it) }
        check(state.open(path, records)) { "Invalid PSD layer list: ${state.error}" }
        val index = requestedIndex ?: records.indexOfFirst(::isPreviewable).takeIf { it >= 0 }
            ?: error("PSD contains no non-empty pixel layer")
        uploadLayer(host, doc, index, state)
    } finally { PsdNative.nativeClose(doc) }
}

internal fun selectPsdLayer(host: Long, path: String, index: Int, state: DesktopLayerState) {
    val doc = PsdNative.nativeOpen(path)
    try {
        // Fail closed if the physical list changed since opening, rather than selecting a different record.
        val count = PsdNative.nativeGetLayerCount(doc)
        require(count == state.layers.size) { "PSD layer list changed; reopen the preview" }
        require(index in 0 until count && PsdNative.nativeGetLayerInfo(doc, index) == state.layers[index]) {
            "PSD layer changed; reopen the preview"
        }
        uploadLayer(host, doc, index, state)
    } finally { PsdNative.nativeClose(doc) }
}

private fun uploadLayer(host: Long, doc: Long, index: Int, state: DesktopLayerState) {
    val info = state.layers.getOrNull(index) ?: error("Invalid PSD record index: $index")
    require(isPreviewable(info)) { "Selected PSD record is not a non-empty layer" }
    val size = info.width.toLong() * info.height.toLong() * 4
    require(size in 1..(64L * 1024 * 1024)) { "Preview layer exceeds 64 MiB" }
    val stride = Math.multiplyExact(info.width, 4)
    val pixels = ByteBuffer.allocateDirect(size.toInt())
    check(PsdNative.nativeDecodeLayer(doc, index, pixels, stride) == stride)
    // One isolated preview texture slot; physical PSD IDs remain in DesktopLayerState.
    NativeSmoke.showLayer(host, 0, info.width, info.height, pixels, stride)
    check(state.selectPhysicalIndex(index)) { "Invalid PSD record index: $index" }
}
