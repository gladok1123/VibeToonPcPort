package com.vibetoon.desktop;

import java.io.File;

/** Standalone JVM JNI test; this class is not included in the desktop application. */
public final class NativeSmoke {
    public native int ping();

    public static void main(String[] args) {
        if (args.length != 1) throw new IllegalArgumentException("Expected DLL directory");
        System.load(new File(args[0], "vibetoon_native.dll").getAbsolutePath());
        int result = new NativeSmoke().ping();
        if (result != 2026) throw new AssertionError("Unexpected ping: " + result);
        System.out.println("JNI ping: " + result);
    }
}
