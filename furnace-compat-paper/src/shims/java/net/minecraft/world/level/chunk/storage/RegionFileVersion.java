package net.minecraft.world.level.chunk.storage;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * 지역 파일 청크의 압축 종류(Mojang 이름 shim, NMS shim 4번 묶음 — Orebfuscator 캐시). 번호·이름·스트림 감싸기는 바닐라 1.21.1 과 같다(gzip·custom 은
 * 이름이 없다). {@link #VERSION_CUSTOM}(127)은 번호만 있고 감싸면 바닐라처럼 던진다.
 */
class RegionFileVersion {

    public static final Int2ObjectMap<RegionFileVersion> VERSIONS = new Int2ObjectOpenHashMap<>();
    private static final Object2ObjectMap<String, RegionFileVersion> VERSIONS_BY_NAME = new Object2ObjectOpenHashMap<>();

    public static final RegionFileVersion VERSION_GZIP = register(new RegionFileVersion(1, null,
            in -> new BufferedInputStream(new GZIPInputStream(in)), out -> new BufferedOutputStream(new GZIPOutputStream(out))));
    public static final RegionFileVersion VERSION_DEFLATE = register(new RegionFileVersion(2, "deflate",
            in -> new BufferedInputStream(new InflaterInputStream(in)), out -> new BufferedOutputStream(new DeflaterOutputStream(out))));
    public static final RegionFileVersion VERSION_NONE = register(new RegionFileVersion(3, "none", in -> in, out -> out));
    public static final RegionFileVersion VERSION_LZ4 = register(new RegionFileVersion(4, "lz4",
            in -> lz4(in), out -> lz4(out)));
    public static final RegionFileVersion VERSION_CUSTOM = register(new RegionFileVersion(127, null,
            in -> { throw new UnsupportedOperationException(); }, out -> { throw new UnsupportedOperationException(); }));
    public static final RegionFileVersion DEFAULT = VERSION_DEFLATE;

    private final int id;
    private final String optionName;
    private final StreamWrapper<InputStream> inputWrapper;
    private final StreamWrapper<OutputStream> outputWrapper;

    private RegionFileVersion(int id, String optionName, StreamWrapper<InputStream> inputWrapper, StreamWrapper<OutputStream> outputWrapper) {
        this.id = id;
        this.optionName = optionName;
        this.inputWrapper = inputWrapper;
        this.outputWrapper = outputWrapper;
    }

    private static RegionFileVersion register(RegionFileVersion version) {
        VERSIONS.put(version.id, version);
        if (version.optionName != null) VERSIONS_BY_NAME.put(version.optionName, version);
        return version;
    }

    /** Paper 는 lz4-java 의 블록 스트림을 쓴다 — 같은 형식을 서버 구현이 만들고 푼다(닫을 때 한꺼번에). */
    private static InputStream lz4(InputStream in) throws IOException {
        try (in) {
            return new ByteArrayInputStream(org.domi.furnace.api.Furnace.server().internals().chunks().lz4Stream(in.readAllBytes(), false));
        }
    }

    private static OutputStream lz4(OutputStream out) {
        return new ByteArrayOutputStream() {
            private boolean closed;

            @Override
            public void close() throws IOException {
                if (closed) return;
                closed = true;
                try (out) {
                    out.write(org.domi.furnace.api.Furnace.server().internals().chunks().lz4Stream(toByteArray(), true));
                }
            }
        };
    }

    /** 바닐라: 그 번호의 종류(없으면 null). */
    public static RegionFileVersion fromId(int id) { return VERSIONS.get(id); }

    public static boolean isValidVersion(int id) { return VERSIONS.containsKey(id); }

    /** 바닐라: server.properties region-file-compression 이 고른 종류. Furnace 만의 종류(zstd)면 바닐라 기본(deflate)으로 답한다. */
    public static RegionFileVersion getSelected() {
        RegionFileVersion v = fromId(org.domi.furnace.api.Furnace.server().internals().chunks().regionFileCompression());
        return v == null || v == VERSION_CUSTOM ? DEFAULT : v;
    }

    /** Paper: {@link #getSelected()} 와 같다. */
    public static RegionFileVersion getCompressionFormat() { return getSelected(); }

    public int getId() { return id; }

    public OutputStream wrap(OutputStream out) throws IOException { return outputWrapper.wrap(out); }

    public InputStream wrap(InputStream in) throws IOException { return inputWrapper.wrap(in); }

    @FunctionalInterface
    interface StreamWrapper<O> {
        O wrap(O stream) throws IOException;
    }
}
