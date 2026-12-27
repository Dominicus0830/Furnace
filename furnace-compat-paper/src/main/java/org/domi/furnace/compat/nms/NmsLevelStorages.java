package org.domi.furnace.compat.nms;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import org.domi.furnace.api.internal.ChunkInternals;
import org.domi.furnace.api.world.World;

/**
 * 서버 월드의 디스크 저장소 보기(2026-12-22, 설계 docs/compat/level-region-storage-2026-12-22.md). {@code ChunkMap}·{@code PoiManager} 가 쥔 Paper
 * {@link RegionFileStorage} 는 서버가 저장하는 바로 그 폴더를 가리킨다. Paper 몸통대로 지역 파일을 따로 열면 서버와 같은 파일을 두 곳이 서로 모르게 써서 섹터 표가 어긋나고
 * 월드가 깨지므로, 이 저장소와 거기서 나온 {@link RegionFile} 은 서버 저장에 묶는다({@link NmsBoundCalls}): 읽기·쓰기는 서버의 그 파일 IO 차례에서 앞선 저장 뒤에 한다.
 * 저장소의 나머지(좌표 검사·다시 쓰기·훑기)는 Paper 몸통이 이 지역 파일 보기를 부른다. 플러그인이 자기 폴더로 만든 저장소와 따로 떨어진 레벨의 저장소는 묶지 않는다(Paper 그대로).
 * 기다리는 메서드는 Paper 처럼 부른 스레드를 디스크가 끝날 때까지 막는다 — IO 차례는 플러그인 코드를 돌리지 않으므로 어느 스레드에서 불러도 멈추지 않는다.
 */
public final class NmsLevelStorages {

    private NmsLevelStorages() {}

    private static final String[] FOLDERS = {"region", "poi", "entities"};   // ChunkInternals.STORED_* 차례

    /** 껍데기 없는 실행(축소 빌드·일반 시험)에서는 저장소 클래스가 던지는 틀이라 null — 그때는 저장소를 읽는 Paper 몸통도 없다. */
    public static <T> T orNull(Path folder, Supplier<T> make) { return folder == null ? null : orNull(make); }

    private static <T> T orNull(Supplier<T> make) {
        try {
            return make.get();
        } catch (UnsupportedNmsCall noShells) {
            return null;
        }
    }

    /** 그 레벨의 저장 폴더(바닐라 {@code getDimensionPath(차원).resolve("region")} 등). 폴더가 없는 시험용 월드면 null. */
    public static Path folder(ServerLevel level, int kind) {
        Path file = level.furnaceScratch() ? null : serverFile(level, kind, 0, 0);
        if (file != null) return file.getParent();
        var access = level.convertable;
        if (access == null) return null;
        Path levelFolder = orNull(() -> access.levelDirectory.path());
        return levelFolder == null ? null
                : net.minecraft.world.level.storage.LevelStorageSource.getStorageFolder(levelFolder, access.dimensionType).resolve(FOLDERS[kind]);
    }

    /** 디스크에 저장된 그 청크의 데이터(없으면 빈 것). 읽을 때까지 기다린다(Paper RegionFileIOThread.loadData 와 같은 규칙). */
    public static net.minecraft.nbt.CompoundTag storedChunkTag(ServerLevel level, ChunkPos pos) {
        try {
            var tag = io.papermc.paper.chunk.system.io.RegionFileIOThread.loadData(level, pos.x, pos.z,
                    io.papermc.paper.chunk.system.io.RegionFileIOThread.RegionFileType.CHUNK_DATA,
                    io.papermc.paper.chunk.system.io.RegionFileIOThread.getIOBlockingPriorityForCurrentThread());
            return tag == null ? new net.minecraft.nbt.CompoundTag() : tag;
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** Paper {@code ChunkStorage#flushWorker}: 지금까지 넣은 지역 파일 읽기·쓰기가 끝날 때까지 기다린다(모든 월드). */
    @org.domi.furnace.compat.nms.link.LinkTarget(check = "api", mutates = true)
    public static void flushWorker(Object self) {
        io.papermc.paper.chunk.system.io.RegionFileIOThread.flush();
    }

    /** server.properties sync-chunk-writes. 서버 없는 시험이면 거짓. */
    public static boolean sync() {
        try {
            return NmsChunks.bridge().syncChunkWrites();
        } catch (UnsupportedOperationException | IllegalStateException | NullPointerException noServer) {
            return false;
        }
    }

    /** 서버가 저장하는 월드면 그 청크가 드는 지역 파일, 아니면(저장하지 않는 월드·따로 떨어진 레벨·시험용 월드) null. */
    private static Path serverFile(ServerLevel level, int kind, int chunkX, int chunkZ) {
        World w = level.getWorld().furnaceHandle();
        try {
            return NmsChunks.bridge().storedRegionFile(w, kind, chunkX, chunkZ);
        } catch (UnsupportedOperationException | IllegalStateException | NullPointerException noServer) {
            return null;
        }
    }

    /** 그 레벨의 엔티티 저장소({@code ServerLevel.entityStorage}). 저장하지 않는 월드와 껍데기 없는 실행에서는 null. */
    public static <T extends RegionFileStorage> T entityStorage(ServerLevel level, java.util.function.BiFunction<Path, Boolean, T> make) {
        Path folder = folder(level, org.domi.furnace.api.internal.ChunkInternals.STORED_ENTITIES);
        T storage = orNull(folder, () -> make.apply(folder, sync()));
        bind(storage, level, org.domi.furnace.api.internal.ChunkInternals.STORED_ENTITIES);
        return storage;
    }

    /** 서버가 저장하는 월드의 저장소면 서버 저장에 묶는다. */
    public static void bind(RegionFileStorage storage, ServerLevel level, int kind) {
        if (storage == null || level.furnaceScratch() || serverFile(level, kind, 0, 0) == null) return;
        NmsBoundCalls.bind(storage, new StorageView(level.getWorld().furnaceHandle(), kind));
    }

    private abstract static class View implements NmsBoundView {
        final World world;
        final int kind;

        View(World world, int kind) {
            this.world = world;
            this.kind = kind;
        }

        @Override
        public final boolean furnaceBound() { return true; }

        @Override
        public final Object furnaceBoundField(String key) { throw new UnsupportedOperationException(key); }

        @Override
        public final void furnaceSetBoundField(String key, Object value) { throw new UnsupportedOperationException(key); }

        @Override
        public final Object furnaceBoundCall(String key, Object[] args) {
            try {
                return call(key.substring(key.indexOf('#') + 1), args);
            } catch (IOException e) {
                throw NmsLevelStorages.<RuntimeException>sneaky(e);   // Paper 메서드가 선언한 예외 — 머리는 선언하지 않는다
            }
        }

        abstract Object call(String method, Object[] args) throws IOException;

        final Object flush() throws IOException { return await(NmsChunks.bridge().flushStored(world, kind)); }
    }

    /** {@link RegionFileStorage}: 지역 파일을 찾는 곳과 내려 쓰기만 갈아 끼운다. */
    private static final class StorageView extends View {
        private final ConcurrentHashMap<Long, RegionFile> files = new ConcurrentHashMap<>();

        StorageView(World world, int kind) { super(world, kind); }

        @Override
        Object call(String method, Object[] a) throws IOException {
            return switch (method) {
                case "getRegionFile" -> file(((ChunkPos) a[0]).x, ((ChunkPos) a[0]).z, (Boolean) a[1]);
                case "flush" -> flush();
                default -> throw new UnsupportedOperationException("RegionFileStorage#" + method);
            };
        }

        private RegionFile file(int chunkX, int chunkZ, boolean existingOnly) throws IOException {
            Path path = NmsChunks.bridge().storedRegionFile(world, kind, chunkX, chunkZ);
            if (path == null) throw new IOException("the world is unloaded: " + world.name());
            // 파일이 없어도 저장 백엔드를 쓰는 월드에는 청크가 있을 수 있다
            if (existingOnly && !Files.exists(path) && !NmsChunks.bridge().hasStored(world, kind, chunkX, chunkZ)) return null;
            return files.computeIfAbsent(ChunkPos.asLong(chunkX >> 5, chunkZ >> 5), k -> {
                RegionFile f = (RegionFile) NmsBoundBehaviors.allocate(RegionFile.class);
                // 생성자 없이 만든 보기라 Paper 몸통이 그냥 읽는 공개 칸 둘을 묶기 전에 채운다(파일 경로, 파일마다의 자물쇠)
                fill(f, "regionFile", path);
                fill(f, "fileLock", new java.util.concurrent.locks.ReentrantLock(true));
                NmsBoundCalls.bind(f, new FileView(world, kind, path));
                return f;
            });
        }
    }

    /** 생성자를 거치지 않은 {@link RegionFile} 의 final 칸 채우기. */
    private static void fill(RegionFile file, String field, Object value) {
        try {
            var f = RegionFile.class.getField(field);
            f.setAccessible(true);
            f.set(file, value);
        } catch (ReflectiveOperationException e) {
            throw new UnsupportedNmsCall("RegionFile#" + field, "the full shell RegionFile is not loaded");
        }
    }

    /** Paper {@code RegionFile.fileLock} 을 잡는다. 서버에 묶인 지역 파일은 만들 때 넣어 둔 자물쇠({@link Storage})라 이름으로 읽는다. */
    public static void lock(RegionFile file) {
        try {
            var f = RegionFile.class.getField("fileLock");
            ((java.util.concurrent.locks.ReentrantLock) f.get(file)).lock();
        } catch (ReflectiveOperationException e) {
            throw new UnsupportedNmsCall("RegionFile#fileLock", "the full shell RegionFile is not loaded");
        }
    }

    /** {@link RegionFile}: 서버 지역 파일의 청크 자리를 읽고 쓴다. 닫기는 내려 쓰기까지만 한다(파일은 서버가 쥔다). */
    private static final class FileView extends View {
        private final Path path;

        FileView(World world, int kind, Path path) {
            super(world, kind);
            this.path = path;
        }

        @Override
        Object call(String method, Object[] a) throws IOException {
            ChunkInternals br = NmsChunks.bridge();
            return switch (method) {
                case "hasChunk", "doesChunkExist" -> br.hasStored(world, kind, ((ChunkPos) a[0]).x, ((ChunkPos) a[0]).z);
                case "getChunkDataInputStream" -> {
                    byte[] data = await(br.storedBytes(world, kind, ((ChunkPos) a[0]).x, ((ChunkPos) a[0]).z));
                    yield data == null ? null : new DataInputStream(new ByteArrayInputStream(data));
                }
                case "getChunkDataOutputStream" -> output(((ChunkPos) a[0]).x, ((ChunkPos) a[0]).z);
                case "clear" -> await(br.writeStoredBytes(world, kind, ((ChunkPos) a[0]).x, ((ChunkPos) a[0]).z, null));
                case "flush", "close" -> flush();
                // Paper 의 옛 넘친 청크 곁 파일(.oversized.nbt)은 서버가 만들지 않는다. 머리 다시 세우기도 서버가 파일을 열 때 한다
                case "isOversized", "recalculateHeader" -> false;
                case "setOversized", "getOversizedData", "getStatusIfCached", "setStatus" -> null;
                default -> throw new UnsupportedOperationException("RegionFile#" + method);
            };
        }

        private DataOutputStream output(int chunkX, int chunkZ) {
            return new DataOutputStream(new ByteArrayOutputStream(8096) {
                private boolean closed;

                @Override
                public void close() throws IOException {
                    if (closed) return;
                    closed = true;
                    await(NmsChunks.bridge().writeStoredBytes(world, kind, chunkX, chunkZ, toByteArray()));
                }
            });
        }
    }

    /**
     * 서버가 저장하지 않는 레벨(따로 떨어진 레벨)이 스스로 쥔 저장소 — 플러그인이 준 저장 폴더의 지역 파일이다. 서버가 저장하는 월드면 null. 엔티티 저장소는
     * 두지 않는다(그 레벨의 엔티티는 저장하지 않는다).
     */
    public static RegionFileStorage own(ServerLevel level, int kind) {
        if (!level.furnaceScratch()) return null;
        return switch (kind) {
            case ChunkInternals.STORED_CHUNK -> level.getChunkSource().chunkMap.regionFileCache;
            case ChunkInternals.STORED_POI -> level.getPoiManager();
            default -> null;
        };
    }

    /** 따로 떨어진 레벨을 닫을 때: 그 레벨이 스스로 연 지역 파일을 닫는다(플러그인이 저장소에 쓴 적이 없으면 열린 파일이 없다). */
    public static void closeOwn(ServerLevel level) {
        for (int kind = 0; kind < FOLDERS.length; kind++) {
            RegionFileStorage own = own(level, kind);
            if (own == null) continue;
            try {
                disk(() -> { own.close(); return null; });
            } catch (IOException e) {
                org.slf4j.LoggerFactory.getLogger(NmsLevelStorages.class).error(org.domi.furnace.compat.i18n.CompatLang.t("compat.region-close-failed",
                        FOLDERS[kind], level.getWorld().getName()), e);
            }
        }
    }

    /** 그 레벨의 저장소 셋을 디스크에 내린다(Paper RegionFileIOThread#flushRegionStorages). */
    public static void flush(ServerLevel level) throws IOException {
        if (level.furnaceScratch()) {
            for (int kind = 0; kind < FOLDERS.length; kind++) {
                RegionFileStorage own = own(level, kind);
                if (own != null) own.flush();
            }
            return;
        }
        for (int kind = 0; kind < FOLDERS.length; kind++) await(NmsChunks.bridge().flushStored(level.getWorld().furnaceHandle(), kind));
    }

    /** 껍데기 저장소 호출 — 컴파일 틀은 throws 를 적지 않지만 실제 Paper 몸통은 IOException 을 던진다. */
    interface DiskCall<T> { T run() throws IOException; }

    static <T> T disk(DiskCall<T> call) throws IOException { return call.run(); }

    /** 끝날 때까지 기다린다. 실패는 원인 그대로(IOException 등). */
    static <T> T await(CompletableFuture<T> f) throws IOException {
        try {
            return f.join();
        } catch (CompletionException e) {
            Throwable t = NmsStorage.unwrap(e);
            if (t instanceof IOException io) throw io;
            if (t instanceof RuntimeException re) throw re;
            if (t instanceof Error er) throw er;
            throw new IOException(t);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends Throwable> RuntimeException sneaky(Throwable t) throws T { throw (T) t; }
}
