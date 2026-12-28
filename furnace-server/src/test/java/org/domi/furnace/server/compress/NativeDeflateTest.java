// 네이티브 압축(libdeflate): 실린 파일이 읽히는지, java.util.zip 이 그대로 푸는지, 크기가 zlib 과 같은 수준인지, 끄면 예전 바이트인지.
package org.domi.furnace.server.compress;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.SplittableRandom;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.zip.Deflater;
import java.util.zip.GZIPInputStream;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.net.io.CompressionEncoder;
import org.junit.jupiter.api.Test;

public class NativeDeflateTest {

    private static final String DIR = "/META-INF/native/";
    private static final String[] FILES = {
        "libfurnace_deflate_linux_x86_64.so", "libfurnace_deflate_linux_aarch_64.so",
        "libfurnace_deflate_osx_x86_64.dylib", "libfurnace_deflate_osx_aarch_64.dylib",
        "furnace_deflate_windows_x86_64.dll", "furnace_deflate_windows_aarch_64.dll"};

    private static byte[] resource(String name) throws Exception {
        try (InputStream in = NativeDeflateTest.class.getResourceAsStream(name)) {
            assertNotNull(in, name);
            return in.readAllBytes();
        }
    }

    private static byte[] java(byte[] data) {
        Deflater d = new Deflater();
        d.setInput(data);
        d.finish();
        byte[] out = new byte[data.length + data.length / 100 + 100];
        int n = d.deflate(out);
        assertTrue(d.finished());
        d.end();
        return Arrays.copyOf(out, n);
    }

    private static byte[] javaInflate(byte[] z) throws Exception {
        try (InflaterInputStream in = new InflaterInputStream(new ByteArrayInputStream(z))) {
            return in.readAllBytes();
        }
    }

    private static byte[] random(SplittableRandom r, int n) {
        byte[] b = new byte[n];
        int alphabet = 1 + r.nextInt(r.nextBoolean() ? 4 : 256);
        for (int i = 0; i < n; i++) b[i] = (byte) r.nextInt(alphabet);
        return b;
    }

    @Test
    void loadsOnEveryShippedPlatform() {
        String p = NativeDeflate.platform();
        if (Arrays.stream(FILES).anyMatch(f -> f.contains("_" + p + "."))) assertTrue(NativeDeflate.available(), NativeDeflate.failure());
    }

    // 여섯 파일이 모두 실려 있고, 소스에서 만든 그대로인지(빌드 스크립트가 적은 해시와 같은지)
    @Test
    void shippedFilesMatchTheirHashes() throws Exception {
        String sums = new String(resource(DIR + "furnace_deflate.sha256"), StandardCharsets.UTF_8);
        assertEquals(FILES.length, sums.lines().count());
        for (String f : FILES) {
            String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(resource(DIR + f)));
            assertTrue(sums.contains(hash + "  " + f), f);
        }
    }

    @Test
    void everySizeAndLevel_javaReadsIt() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(NativeDeflate.available());
        SplittableRandom r = new SplittableRandom(5);
        int[] sizes = {0, 1, 255, NativeDeflate.SMALL - 1, NativeDeflate.SMALL, 5000, 100_000, 262_144, 262_145, 1_500_000};
        for (int level : new int[] {-1, 1, 4, 6, 9}) for (int size : sizes) {
            byte[] data = random(r, size);
            assertArrayEquals(data, javaInflate(NativeDeflate.deflate(data, level)), "level " + level + " size " + size);
            for (ByteBuf in : new ByteBuf[] {Unpooled.wrappedBuffer(data), Unpooled.directBuffer(size + 9).writeZero(7).skipBytes(7).writeBytes(data)}) {
                ByteBuf out = Unpooled.buffer(3).writeByte(42);
                assertTrue(NativeDeflate.deflate(in, out, level));
                assertEquals(size, in.readableBytes(), "읽는 자리는 그대로");
                assertEquals(42, out.readByte());
                byte[] z = new byte[out.readableBytes()];
                out.readBytes(z);
                assertArrayEquals(data, javaInflate(z), "level " + level + " size " + size);
                in.release();
                out.release();
            }
        }
    }

    @Test
    void leavesTheRestToJava() {
        byte[] big = new byte[NativeDeflate.MAX_BUFFER + 1];
        ByteBuf out = Unpooled.buffer();
        assertNull(NativeDeflate.deflate(big, 6));
        assertNull(NativeDeflate.inflate(big));
        assertNull(NativeDeflate.inflate(java(big)), "풀면 상한을 넘는 것");
        assertNull(NativeDeflate.deflate(new byte[2000], 0), "레벨 0 은 압축 안 함");
        assertFalse(NativeDeflate.deflate(Unpooled.wrappedBuffer(big), out, 6));
        assertEquals(0, out.readableBytes());
        assertNull(NativeDeflate.inflate(new byte[] {1, 2, 3}));
        assertNull(NativeDeflate.inflate(new byte[0]));
    }

    // 실제 바닐라 청크: 저장 본문 크기가 zlib 기본 레벨과 같은 수준이다(보내는 양을 늘려 CPU 를 아끼는 것이 아니다).
    // 청크마다 몇 바이트는 오르내린다 — 여러 청크의 평균은 context-notes/2026-12-28-1201-native-deflate.md
    @Test
    void vanillaChunkIsAsSmallAsZlib() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(NativeDeflate.available());
        byte[] nbt;
        try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(resource("/storage/" + GameVersion.RESOURCE_TAG + "/vanilla-chunk--25.-4.nbt.gz")))) {
            nbt = in.readAllBytes();
        }
        byte[] z = NativeDeflate.deflate(nbt, -1), old = java(nbt);
        assertTrue(z.length <= old.length * 1.01, z.length + " > " + old.length);
        assertArrayEquals(nbt, NativeDeflate.inflate(old));
        assertArrayEquals(nbt, NativeDeflate.inflate(z));
    }

    @Test
    void manyThreadsShareThePool() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(NativeDeflate.available());
        var pool = Executors.newFixedThreadPool(8);
        try {
            var jobs = new java.util.ArrayList<Future<?>>();
            for (int t = 0; t < 8; t++) {
                int seed = t;
                jobs.add(pool.submit(() -> {
                    SplittableRandom r = new SplittableRandom(seed);
                    for (int i = 0; i < 200; i++) {
                        byte[] data = random(r, r.nextInt(120_000));
                        byte[] z = NativeDeflate.deflate(data, 1 + r.nextInt(9));
                        assertArrayEquals(data, javaInflate(z));
                        assertArrayEquals(data, NativeDeflate.inflate(z));
                    }
                    return null;
                }));
            }
            for (Future<?> j : jobs) j.get();
        } finally {
            pool.shutdownNow();
        }
    }

    /** 네이티브를 끈 JVM 에서 도는 쪽. */
    public static void main(String[] a) {
        if (NativeDeflate.available()) throw new AssertionError("꺼져 있어야 한다");
        byte[] data = random(new SplittableRandom(9), 60_000), z = java(data);
        byte[] frame = new CompressionEncoder(256).encodeToBytes(data);
        if (!Arrays.equals(Arrays.copyOfRange(frame, 3, frame.length), z)) throw new AssertionError("java.util.zip 과 같은 바이트여야 한다");
        System.out.println("OFF-OK " + NativeDeflate.failure());
    }

    @Test
    void turnedOff_sameBytesAsJavaZlib() throws Exception {
        Process p = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-Dfurnace.nativeCompression=false",
                "-cp", System.getProperty("java.class.path"), NativeDeflateTest.class.getName()).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(0, p.waitFor(), out);
        assertTrue(out.contains("OFF-OK -Dfurnace.nativeCompression=false"), out);
    }
}
