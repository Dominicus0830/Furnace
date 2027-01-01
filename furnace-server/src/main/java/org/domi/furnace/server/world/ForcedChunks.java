// 바닐라 ForcedChunksSavedData("chunks" → <차원 폴더>/data/chunks.dat, gzip {data:{Forced:[long…]}, DataVersion}): /forceload 로 붙잡아 둔 청크.
// 키는 바닐라 ChunkPos.asLong(x 가 아래 32비트, z 가 위 32비트)이라 파일과 목록 정렬 순서가 바닐라와 같다.
package org.domi.furnace.server.world;

import org.domi.furnace.api.GameVersion;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.ForcedChunksSavedData")
public final class ForcedChunks {
    private static final Logger LOG = LoggerFactory.getLogger(ForcedChunks.class);
    private static final int DATA_VERSION = GameVersion.DATA_VERSION;

    private final Path file;
    private final LongTable<Boolean> chunks = new LongTable<>();
    private volatile boolean dirty;
    private final java.util.concurrent.atomic.AtomicLong version = new java.util.concurrent.atomic.AtomicLong();
    private final Object writeLock = new Object();

    private ForcedChunks(Path file) { this.file = file; }

    /** 파일 없이 메모리에서만. */
    public static ForcedChunks detached() { return new ForcedChunks(null); }

    /** <차원 폴더>/data/chunks.dat 을 읽는다(없거나 깨졌으면 빈 집합). */
    public static ForcedChunks open(Path dimensionDir) {
        ForcedChunks f = new ForcedChunks(dimensionDir.resolve("data").resolve("chunks.dat"));
        f.load();
        return f;
    }

    /** 바닐라 ChunkPos.asLong. */
    public static long asLong(int x, int z) { return (long) x & 0xFFFFFFFFL | ((long) z & 0xFFFFFFFFL) << 32; }

    public static int xOf(long key) { return (int) key; }

    public static int zOf(long key) { return (int) (key >> 32); }

    private void load() {
        if (file == null || !Files.isRegularFile(file)) return;
        try (InputStream in = Files.newInputStream(file)) {
            NbtCompound root = org.domi.furnace.server.datafix.DataUpgrade.upgrade(org.domi.furnace.server.datafix.DataUpgrade.Kind.FORCED_CHUNKS, NbtIo.readGzip(in), "chunks.dat");
            NbtCompound data = root.contains("data") ? root.getCompound("data") : root;
            if (data.tags().get("Forced") instanceof long[] forced) for (long k : forced) chunks.put(k, true);
        } catch (org.domi.furnace.server.world.anvil.UnsupportedDataVersionException e) {
            throw e;   // 옛 판 올림 실패 — 빈 값으로 시작해 덮지 않는다
        } catch (IOException | RuntimeException e) {
            LOG.warn(Lang.t("forced.read-failed"), e);
        }
    }

    public boolean contains(int x, int z) { return chunks.containsKey(asLong(x, z)); }

    public int size() { return chunks.size(); }

    /** 집합이 바뀔 때마다 는다(바뀐 뒤에). */
    long version() { return version.get(); }

    /** 정렬한 키 목록(바닐라 목록 출력 순서: 부호 있는 long 오름차순). */
    public long[] sortedKeys() {
        long[] a = chunks.keys();
        java.util.Arrays.sort(a);
        return a;
    }

    /** 바닐라 ServerLevel.setChunkForced 의 집합 부분: 바뀌었으면 참. */
    public boolean set(int x, int z, boolean forced) {
        boolean changed = forced ? chunks.put(asLong(x, z), true) == null : chunks.remove(asLong(x, z)) != null;
        if (changed) {
            version.incrementAndGet();
            dirty = true;
        }
        return changed;
    }

    /** 바뀐 것이 있으면 chunks.dat 을 쓴다. */
    public void saveIfDirty() {
        if (file == null || !dirty) return;
        synchronized (writeLock) {
            dirty = false;
            NbtCompound data = new NbtCompound();
            data.putLongArray("Forced", sortedKeys());
            NbtCompound root = new NbtCompound();
            root.putCompound("data", data);
            root.putInt("DataVersion", DATA_VERSION);
            try {
                Files.createDirectories(file.getParent());
                Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
                try (OutputStream os = Files.newOutputStream(tmp)) {
                    NbtIo.writeGzip(os, root, "");
                }
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                dirty = true;
                LOG.error(Lang.t("forced.save-failed"), e);
            }
        }
    }
}
