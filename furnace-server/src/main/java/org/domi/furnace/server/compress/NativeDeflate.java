// libdeflate(jar 에 든 네이티브 파일)로 zlib 압축·풀기. 네이티브를 못 쓰거나 다루지 않는 크기면 "못 했다"고만 알리고, 부르는 쪽이 java.util.zip 으로 한다.
// 나가는 것은 보통 zlib 스트림이라 바닐라 클라이언트·다른 서버가 그대로 푼다. 네이티브 소스와 빌드법은 tools/native-compress/.
package org.domi.furnace.server.compress;

import io.netty.buffer.ByteBuf;
import io.netty.util.internal.NativeLibraryLoader;
import io.netty.util.internal.PlatformDependent;
import java.nio.ByteBuffer;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

public final class NativeDeflate {

    private NativeDeflate() {}

    /** 이보다 작은 입력은 zlib 이 더 빠르다(libdeflate 는 부를 때마다 표를 비운다). 그래도 압축기는 연결마다 두지 않고 여기 것을 돌려 쓴다. */
    static final int SMALL = 1024;
    /** 한 번에 다루는 가장 큰 버퍼. 넘으면 부르는 쪽이 java.util.zip 으로 한다 — 돌려 쓰는 버퍼가 끝없이 커지지 않게. */
    static final int MAX_BUFFER = 2 << 20;
    private static final int MIN_BUFFER = 256 << 10;
    private static final int INSUFFICIENT_SPACE = -3;   // libdeflate_result

    private static final String PLATFORM = PlatformDependent.normalizedOs() + "_" + PlatformDependent.normalizedArch();
    private static boolean loaded;
    private static final String FAILURE;

    static {
        String failure = null;
        if (!Boolean.parseBoolean(System.getProperty("furnace.nativeCompression", "true"))) {
            failure = "-Dfurnace.nativeCompression=false";
        } else {
            try {
                loadLibrary();
                selfTest();
            } catch (Throwable t) {   // 파일 없음·noexec 임시 폴더·모르는 운영체제 — 어느 것이든 java.util.zip 으로 돌면 된다
                String m = t.getMessage();
                failure = PLATFORM + ": " + (m == null ? t.getClass().getSimpleName() : m.lines().findFirst().orElse(""));
            }
        }
        FAILURE = failure;
    }

    /** 네이티브 파일을 읽는다(한 번만). 압축 말고 다른 것({@code mem.HugePages})도 같은 파일에 들어 있다. 못 읽으면 예외. */
    public static synchronized void loadLibrary() {
        if (loaded) return;
        NativeLibraryLoader.load("furnace_deflate_" + PLATFORM, NativeDeflate.class.getClassLoader());
        loaded = true;
    }

    public static boolean available() { return FAILURE == null; }

    /** 못 쓰는 까닭(쓸 수 있으면 null). */
    public static String failure() { return FAILURE; }

    /** 실린 파일의 운영체제·CPU 이름(예: linux_x86_64). */
    public static String platform() { return PLATFORM; }

    /** 한 번에 한 스레드만 쥐는 압축기·버퍼 묶음. 동시에 압축하는 스레드 수만큼만 생기고 버리지 않는다. */
    private static final class Context {
        final long[] compressors = new long[10];
        final Deflater[] small = new Deflater[10];
        long decompressor;
        ByteBuffer in = ByteBuffer.allocateDirect(MIN_BUFFER), out = ByteBuffer.allocateDirect(MIN_BUFFER);

        long compressor(int level) {
            if (compressors[level] == 0) compressors[level] = newCompressor(level);
            return compressors[level];
        }

        ByteBuffer in(byte[] data) {
            if (in.capacity() < data.length) in = grow(data.length);
            return in.put(0, data);
        }

        void needOut(int size) {
            if (out.capacity() < size) out = grow(size);
        }

        private static ByteBuffer grow(int size) { return ByteBuffer.allocateDirect(Integer.highestOneBit(size - 1) << 1); }
    }

    private static final ConcurrentLinkedDeque<Context> POOL = new ConcurrentLinkedDeque<>();

    private static Context take() {
        Context c = POOL.pollFirst();
        return c != null ? c : new Context();
    }

    private static int level(int zlibLevel) { return zlibLevel == Deflater.DEFAULT_COMPRESSION ? 6 : zlibLevel; }

    /** 압축이 안 되는 자료가 가장 커졌을 때의 크기(libdeflate 의 상한보다 넉넉하다). */
    private static int bound(int len) { return len + (len >>> 8) + 64; }

    /** zlib 스트림. 못 하면(네이티브 없음·레벨 0·너무 큼) null. */
    public static byte[] deflate(byte[] data, int zlibLevel) {
        int level = level(zlibLevel), bound = bound(data.length);
        if (FAILURE != null || level == 0 || data.length > MAX_BUFFER || bound > MAX_BUFFER) return null;
        Context c = take();
        try {
            int n = run(c, level, c.in(data), 0, data.length, bound);
            if (n == 0) return null;
            byte[] r = new byte[n];
            c.out.get(0, r);
            return r;
        } finally {
            POOL.addFirst(c);
        }
    }

    /** {@code in} 의 읽을 바이트 전부를 압축해 {@code out} 끝에 붙인다({@code in} 의 읽는 자리는 그대로). 못 하면 {@code out} 을 건드리지 않고 거짓. */
    public static boolean deflate(ByteBuf in, ByteBuf out, int zlibLevel) {
        int level = level(zlibLevel), len = in.readableBytes(), bound = bound(len);
        if (FAILURE != null || level == 0 || len > MAX_BUFFER || bound > MAX_BUFFER) return false;
        Context c = take();
        try {
            ByteBuffer src;
            int off = 0;
            if (len < SMALL) {
                return deflateSmall(c, level, in, len, out);
            } else if (in.isDirect() && in.nioBufferCount() == 1) {
                src = in.nioBuffer(in.readerIndex(), len);
                off = src.position();
            } else {
                if (c.in.capacity() < len) c.in = Context.grow(len);
                src = c.in;
                in.getBytes(in.readerIndex(), src.duplicate().clear().limit(len));
            }
            int n = run(c, level, src, off, len, bound);
            if (n == 0) return false;
            out.writeBytes(c.out.duplicate().clear().limit(n));
            return true;
        } finally {
            POOL.addFirst(c);
        }
    }

    private static int run(Context c, int level, ByteBuffer in, int off, int len, int bound) {
        long h = c.compressor(level);
        if (h == 0) return 0;
        c.needOut(bound);
        return compress0(h, in, off, len, c.out, c.out.capacity());
    }

    private static boolean deflateSmall(Context c, int level, ByteBuf in, int len, ByteBuf out) {
        Deflater d = c.small[level];
        if (d == null) d = c.small[level] = new Deflater(level);
        ByteBuffer src = c.in.duplicate().clear().limit(len);
        in.getBytes(in.readerIndex(), src);
        try {
            d.setInput(src.flip());
            d.finish();
            ByteBuffer dst = c.out.duplicate().clear();   // 돌려 쓰는 버퍼의 자리·한도는 건드리지 않는다(늘 전체)
            int n = d.deflate(dst);   // MIN_BUFFER 가 bound(SMALL) 보다 훨씬 커서 한 번에 끝난다
            if (!d.finished()) return false;
            out.writeBytes(dst.flip());
            return n > 0;
        } finally {
            d.reset();
        }
    }

    /** 첫 zlib 스트림을 푼다(뒤에 남은 바이트는 무시). 못 하거나 깨졌으면 null — 부르는 쪽이 java.util.zip 으로 다시 풀어 예전과 같은 예외를 낸다. */
    public static byte[] inflate(byte[] data) {
        if (FAILURE != null || data.length > MAX_BUFFER) return null;
        Context c = take();
        try {
            if (c.decompressor == 0 && (c.decompressor = newDecompressor()) == 0) return null;
            ByteBuffer src = c.in(data);
            int n;
            while ((n = decompress0(c.decompressor, src, data.length, c.out, c.out.capacity())) == INSUFFICIENT_SPACE) {
                if (c.out.capacity() >= MAX_BUFFER) return null;
                c.needOut(c.out.capacity() * 2);
            }
            if (n < 0) return null;
            byte[] r = new byte[n];
            c.out.get(0, r);
            return r;
        } finally {
            POOL.addFirst(c);
        }
    }

    /** 이 기계에서 정말 맞는 zlib 스트림이 나오는지 한 번 확인한다(잘못 빌드된 파일이 월드 저장에 쓰이지 않게). */
    private static void selfTest() throws Exception {
        byte[] data = new byte[20_000];
        for (int i = 0; i < data.length; i++) data[i] = (byte) (i * 31 % 17 * (i >> 9));
        ByteBuffer in = ByteBuffer.allocateDirect(data.length).put(0, data), out = ByteBuffer.allocateDirect(bound(data.length));
        long c = newCompressor(6), d = newDecompressor();
        if (c == 0 || d == 0) throw new IllegalStateException("out of native memory");
        try {
            int n = compress0(c, in, 0, data.length, out, out.capacity());
            byte[] back = new byte[data.length];
            Inflater inf = new Inflater();
            try {
                inf.setInput(out.duplicate().limit(n));
                if (inf.inflate(back) != data.length || !inf.finished() || !java.util.Arrays.equals(data, back)) throw new IllegalStateException("self-test failed (compress)");
            } finally {
                inf.end();
            }
            ByteBuffer plain = ByteBuffer.allocateDirect(data.length);
            if (decompress0(d, out, n, plain, data.length) != data.length || !plain.equals(in)) throw new IllegalStateException("self-test failed (decompress)");
        } finally {
            free0(c, d);
        }
    }

    private static native long newCompressor(int level);

    private static native long newDecompressor();

    private static native void free0(long compressor, long decompressor);

    private static native int compress0(long compressor, ByteBuffer in, int inOff, int inLen, ByteBuffer out, int outCap);

    private static native int decompress0(long decompressor, ByteBuffer in, int inLen, ByteBuffer out, int outCap);
}
