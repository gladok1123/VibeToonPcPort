package com.vibetoon.desktop;
import com.vibetoon.nativebridge.PsdNative;
import com.vibetoon.nativebridge.LayerInfo;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;

public final class PsdJniSmoke {
    static void check(boolean v, String reason) { if (!v) throw new AssertionError(reason); }
    static void expect(Class<? extends Throwable> type, Runnable r) {
        try { r.run(); } catch (Throwable e) { if (type.isInstance(e)) return; throw e; }
        throw new AssertionError("Expected " + type.getName());
    }
    static String hex(byte[] b) { StringBuilder s = new StringBuilder(); for (byte x:b) s.append(String.format("%02x",x&255)); return s.toString(); }
    public static void main(String[] args) throws Exception {
        System.load(new File(args[0], "vibetoon_native.dll").getAbsolutePath());
        PsdNative psd = new PsdNative();
        long original = psd.nativeOpen(new File(args[1]).getAbsolutePath());
        try { check(psd.nativeGetLayerCount(original) == 72, "test.psd count"); check(psd.nativeGetLayerInfo(original, 0) != null, "test.psd info"); }
        finally { psd.nativeClose(original); }
        Path dir = Files.createTempDirectory("vibetoon-\u0422\u0435\u0441\u0442-\uD83C\uDFA8");
        Path copy = dir.resolve("\u0421\u043B\u043E\u0439-\uD83C\uDFA8.psd");
        Files.copy(Path.of(args[2]), copy);
        try {
            String expected = args[3];
            for (int cycle = 0; cycle < 20; cycle++) {
                long h = psd.nativeOpen(copy.toString());
                try {
                    check(psd.nativeGetLayerCount(h) == 64, "stress physical records");
                    int index = -1;
                    for (int i = 0; i < psd.nativeGetLayerCount(h); i++) {
                        LayerInfo info = psd.nativeGetLayerInfo(h, i);
                        if (info.name.equals("\u0421\u043B\u043E\u0439 00 \uD83C\uDFA8")) {
                            index = i; check(info.width == 16 && info.height == 12 && info.blendMode.equals("mul "), "stress metadata"); break;
                        }
                    }
                    check(index >= 0, "Unicode layer missing"); final int selected = index;
                    expect(IllegalArgumentException.class, () -> psd.nativeDecodeLayer(h, selected, ByteBuffer.allocate(768),64));
                    expect(IllegalArgumentException.class, () -> psd.nativeDecodeLayer(h, selected, ByteBuffer.allocateDirect(767),64));
                    ByteBuffer out = ByteBuffer.allocateDirect(12 * 68);
                    check(psd.nativeDecodeLayer(h, selected, out, 68) == 68, "stride return");
                    MessageDigest md = MessageDigest.getInstance("SHA-256");
                    for (int y=0; y<12; y++) for (int x=0; x<64; x++) md.update(out.get(y*68+x));
                    check(hex(md.digest()).equals(expected), "premultiplied RGBA hash differs from independent reference");
                } finally { psd.nativeClose(h); }
                expect(IllegalStateException.class, () -> psd.nativeGetLayerCount(h));
                expect(IllegalStateException.class, () -> psd.nativeClose(h));
            }
        } finally { Files.deleteIfExists(copy); Files.deleteIfExists(dir); }
        System.out.println("PSD JNI 20 open/decode/close cycles, Unicode paths/layers, alpha hash and invalid buffers OK; leaks not measured");
    }
}
