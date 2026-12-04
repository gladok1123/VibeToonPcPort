package com.vibetoon.desktop

import com.vibetoon.nativebridge.PsdNative
import java.nio.ByteBuffer

/** Isolated, fitted layer preview; not PSD document composition or export. Called on the GL owner thread. */
internal fun loadPsdLayer(host: Long, path: String, requestedIndex: Int?, state: DesktopLayerState) {
    val doc = PsdNative.nativeOpen(path)
    try {
        val count = PsdNative.nativeGetLayerCount(doc)
        val records = (0 until count).map { PsdNative.nativeGetLayerInfo(doc, it) }
        check(state.open(path, records)) { "Invalid PSD layer list: ${state.error}" }
        val index = requestedIndex ?: state.layers.indexOfFirst {
            it.kindCode == 0 && it.width > 0 && it.height > 0
        }.takeIf { it >= 0 } ?: error("PSD contains no non-empty pixel layer")
        require(state.selectPhysicalIndex(index)) { "Invalid PSD record index: $index" }
        val info = checkNotNull(state.selectedLayer)
        require(info.kindCode == 0 && info.width > 0 && info.height > 0) { "Selected PSD record is not a non-empty layer" }
        val size = info.width.toLong() * info.height.toLong() * 4
        require(size in 1..(64L * 1024 * 1024)) { "Preview layer exceeds 64 MiB" }
        val stride = Math.multiplyExact(info.width, 4)
        val pixels = ByteBuffer.allocateDirect(size.toInt())
        check(PsdNative.nativeDecodeLayer(doc, index, pixels, stride) == stride)
        NativeSmoke.showLayer(host, info.id, info.width, info.height, pixels, stride)
    } finally {
        PsdNative.nativeClose(doc)
    }
}
