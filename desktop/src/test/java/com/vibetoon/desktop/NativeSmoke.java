package com.vibetoon.desktop;

import java.io.File;
import java.util.concurrent.atomic.AtomicReference;

/** Standalone JNI smoke; this class is not included in the desktop application. */
public final class NativeSmoke {
    public native int ping();
    public native long createHost(int width, int height);
    public native void resizeHost(long host, int width, int height);
    public native int[] renderHost(long host);
    public native void closeHost(long host);

    private void checkFrame(long host, int width, int height) {
        int[] frame = renderHost(host);
        if (frame == null || frame.length != width * height) throw new AssertionError("Unexpected frame size");
        int corner = frame[0];
        int center = frame[(height / 2) * width + width / 2];
        if (corner == center) throw new AssertionError("Canvas and background unexpectedly match: " + Integer.toHexString(center));
        System.out.printf("Renderer frame %dx%d corner=%08x center=%08x%n", width, height, corner, center);
    }
    public static void main(String[] args) throws InterruptedException {
        if (args.length < 1 || args.length > 2) throw new IllegalArgumentException("Expected DLL directory [--renderer]");
        System.load(new File(args[0], "vibetoon_native.dll").getAbsolutePath());
        NativeSmoke bridge = new NativeSmoke();
        int result = bridge.ping();
        if (result != 2026) throw new AssertionError("Unexpected ping: " + result);
        System.out.println("JNI ping: " + result);
        if (args.length == 2) {
            if (!"--renderer".equals(args[1])) throw new IllegalArgumentException("Unknown option");
            long host = bridge.createHost(64, 48);
            if (host == 0) throw new AssertionError("Null host");
            try {
                bridge.checkFrame(host, 64, 48);
                AtomicReference<Throwable> threadError = new AtomicReference<>();
                Thread wrongThread = new Thread(() -> {
                    try { bridge.resizeHost(host, 64, 48); }
                    catch (Throwable e) { threadError.set(e); }
                });
                wrongThread.start(); wrongThread.join();
                if (!(threadError.get() instanceof IllegalStateException)) throw new AssertionError("Wrong-thread call was not rejected");
                bridge.resizeHost(host, 80, 60);
                bridge.checkFrame(host, 80, 60);
            } finally { bridge.closeHost(host); }
            System.out.println("Renderer host create/readback/resize/thread-check/close OK");
        }
    }
}
