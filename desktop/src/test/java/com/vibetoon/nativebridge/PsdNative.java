package com.vibetoon.nativebridge;
import java.nio.ByteBuffer;
public final class PsdNative {
    public native long nativeOpen(String path);
    public native int nativeGetLayerCount(long handle);
    public native LayerInfo nativeGetLayerInfo(long handle, int index);
    public native int nativeDecodeLayer(long handle, int index, ByteBuffer buffer, int stride);
    public native void nativeClose(long handle);
}
