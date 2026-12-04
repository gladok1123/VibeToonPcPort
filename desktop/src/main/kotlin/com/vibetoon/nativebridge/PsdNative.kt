package com.vibetoon.nativebridge

import com.vibetoon.desktop.NativeSmoke
import java.nio.ByteBuffer

/** Desktop-only prototype; caller must close handles. Buffer is a direct slice, offset 0. */
object PsdNative {
    init { NativeSmoke.load() }
    external fun nativeOpen(path: String): Long
    external fun nativeGetLayerCount(handle: Long): Int
    external fun nativeGetLayerInfo(handle: Long, index: Int): LayerInfo
    /** Full-resolution, top-down premultiplied RGBA8; returns stride. */
    external fun nativeDecodeLayer(handle: Long, index: Int, buffer: ByteBuffer, stride: Int): Int
    external fun nativeClose(handle: Long)
}
