package net.minecraft.world.level.chunk.storage;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * 지역 파일 청크의 압축 종류(Mojang 이름 shim, NMS shim 4번 묶음 — Orebfuscator 캐시). 번호·스트림 감싸기는 바닐라
 * 1.20.1 과 같다.
 */
class RegionFileVersion {

    public static final Int2ObjectMap<RegionFileVersion> VERSIONS = new Int2ObjectOpenHashMap<>();

    public static final RegionFileVersion VERSION_GZIP = register(new RegionFileVersion(1, in -> new BufferedInputStream(new GZIPInputStream(in)), out -> new BufferedOutputStream(new GZIPOutputStream(out))));
    public static final RegionFileVersion VERSION_DEFLATE = register(new RegionFileVersion(2, in -> new BufferedInputStream(new InflaterInputStream(in)), out -> new BufferedOutputStream(new DeflaterOutputStream(out))));
    public static final RegionFileVersion VERSION_NONE = register(new RegionFileVersion(3, in -> in, out -> out));

    private final int id;
    private final StreamWrapper<InputStream> inputWrapper;
    private final StreamWrapper<OutputStream> outputWrapper;

    private RegionFileVersion(int id, StreamWrapper<InputStream> inputWrapper, StreamWrapper<OutputStream> outputWrapper) {
        this.id = id;
        this.inputWrapper = inputWrapper;
        this.outputWrapper = outputWrapper;
    }

    private static RegionFileVersion register(RegionFileVersion version) {
        VERSIONS.put(version.id, version);
        return version;
    }

    /** 바닐라: 그 번호의 종류(없으면 null). */
    public static RegionFileVersion fromId(int id) { return VERSIONS.get(id); }

    public static boolean isValidVersion(int id) { return VERSIONS.containsKey(id); }

    /** Paper: 새 지역 파일의 종류(Paper 설정) — Furnace 에서는 서버가 쓰는 종류. */
    public static RegionFileVersion getCompressionFormat() {
        RegionFileVersion v = fromId(org.domi.furnace.compat.nms.NmsChunks.bridge().regionFileCompression());
        return v == null ? VERSION_DEFLATE : v;
    }

    public int getId() { return id; }

    public OutputStream wrap(OutputStream out) throws IOException { return outputWrapper.wrap(out); }

    public InputStream wrap(InputStream in) throws IOException { return inputWrapper.wrap(in); }

    @FunctionalInterface
    interface StreamWrapper<O> {
        O wrap(O stream) throws IOException;
    }
}
