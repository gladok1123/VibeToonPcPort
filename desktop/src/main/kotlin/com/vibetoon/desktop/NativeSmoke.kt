package com.vibetoon.desktop

import java.io.File

object NativeSmoke {
    private var loaded = false
    @Synchronized fun load() {
        if (loaded) return
        val directory = System.getProperty("vibetoon.native.dir")
            ?: error("Set vibetoon.native.dir to the absolute native DLL directory")
        System.load(File(directory, "vibetoon_native.dll").absolutePath)
        loaded = true
    }

    external fun ping(): Int
    external fun createHost(width: Int, height: Int): Long
    external fun createTriangleHost(width: Int, height: Int): Long
    external fun renderTriangleHost(host: Long, angle: Float): IntArray
    external fun showLayer(host: Long, id: Int, width: Int, height: Int, pixels: java.nio.ByteBuffer, stride: Int)
    external fun resizeHost(host: Long, width: Int, height: Int)
    external fun renderHost(host: Long): IntArray
    external fun closeHost(host: Long)
}
