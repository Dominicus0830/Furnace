// 디스크(.mca) 우선 로드, 없으면 base WorldSource로 생성하는 WorldSource. 로드 청크는 clean, 새로 생성한 청크는 dirty(저장 대상).
// 깨진 청크(읽기·압축 풀기·NBT·디코드 실패)는 바닐라 ChunkMap.handleChunkLoadFailure 처럼 로그 후 새로 생성한다(A05-01) — 덮어쓰기 전에
// 원본 바이트를 <region>_corrupt/ 에 남긴다(바닐라 밖 친절). 이 서버보다 새 판(DataVersion)으로 저장된 청크는 새로 생성하지 않고 거부한다
// (Paper "Do not let the server load chunks from newer versions" — 모르는 블록이 공기로 지워지지 않게, A05-03).
package org.domi.furnace.server.world.gen;

import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.anvil.AnvilChunkCodec;
import org.domi.furnace.server.world.anvil.RegionFileStore;
import org.domi.furnace.server.datafix.DataUpgrade;
import org.domi.furnace.server.world.anvil.DataUpgradeException;
import org.domi.furnace.server.world.anvil.NewerDataVersionException;
import org.domi.furnace.server.world.anvil.UnsupportedDataVersionException;
import org.domi.furnace.server.world.anvil.RegionFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public final class AnvilWorldSource implements WorldSource {

    private final Path worldDir;
    private final RegionFileStore store;
    private final AnvilChunkCodec codec;
    private volatile WorldSource base; // 디스크 없을 때 폴백 생성(시작 때 한 번 바꿀 수 있다 — replaceBase)
    /** 이 소스로 청크를 읽거나 만든 적이 있다(그 뒤로는 바탕 생성기를 바꾸지 않는다). */
    private volatile boolean baseUsed;

    public AnvilWorldSource(Path worldDir, RegionFileStore store, AnvilChunkCodec codec, WorldSource base) {
        this.worldDir = worldDir;
        this.store = store;
        this.codec = codec;
        this.base = base;
        bindReferences(base);
    }

    private void bindReferences(WorldSource b) {
        // 탐험 지도 references(A06-06): 차원 data 폴더의 파일과, 아직 불러오지 않은 시작 청크는 디스크 NBT 에서 읽는다
        if (b instanceof NoiseWorldSource n && store != null) {
            n.structureEngine().references().bind(store.regionDir().resolveSibling("data").resolve("furnace_structure_references.dat"),
                    this::storedReferences);
            n.structureEngine().setStoredStarts(this::storedStarts);
        }
    }

    /** 이 소스로 청크를 읽거나 만든 적이 있는가(그러면 {@link #replaceBase} 가 거절한다). */
    public boolean baseUsed() { return baseUsed; }

    /**
     * 바탕 생성기를 바꾼다(T-219 — 기본 월드의 생성기를 서버 시작 중 플러그인이 정할 때). 이 소스로 아직 청크를 하나도 읽거나 만들지 않았을 때만
     * 바꾸고 true, 이미 썼으면 그대로 두고 false(옛 바탕으로 만든 청크와 경계가 생기지 않게).
     */
    public synchronized boolean replaceBase(WorldSource next) {
        java.util.Objects.requireNonNull(next, "next");
        if (baseUsed) return false;
        NoiseWorldSource from = NoiseWorldSource.of(base), to = NoiseWorldSource.of(next);
        if (from != null && to != null && from != to) to.bindLevelServices(from.levelServicesBinding());   // 그 월드의 난이도·시간(구조물 몹)
        if (from != null && to != null && from != to && from.generatorOverride() != null) to.generatorOverride(from.generatorOverride());   // 바꿔 끼운 생성기
        if (from != null && to != null && from != to) to.structureEngine().gatesFrom(from.structureEngine());   // 구조물 이벤트
        if (from != null && to != null && from != to) to.structureEngine().templateManager(from.structureEngine().templateManager());
        base = next;
        bindReferences(next);
        return true;
    }

    /**
     * 바닐라 StructureCheck.tryLoadFromStorage 의 references 부분: 디스크 청크 NBT 의 {@code structures.starts.<id>.references}.
     * 청크가 없거나 그 시작점이 없거나(INVALID 포함) 읽지 못하면 -1.
     */
    private int storedReferences(String structureId, int chunkX, int chunkZ) {
        try {
            RegionFile.Payload p = store.readPayload(chunkX, chunkZ);
            if (p == null) return -1;
            NbtCompound root = DataUpgrade.upgrade(DataUpgrade.Kind.CHUNK, NbtIo.read(p.decompress()), "structures " + chunkX + " " + chunkZ);
            if (root.tags().get("structures") instanceof NbtCompound s && s.tags().get("starts") instanceof NbtCompound starts
                    && starts.tags().get(structureId) instanceof NbtCompound st && !"INVALID".equals(st.tags().get("id"))) {
                return st.getIntOr0("references");
            }
            return -1;
        } catch (IOException | RuntimeException e) {
            return -1;
        }
    }

    /** 디스크에 완성돼 저장된 청크의 시작점 구조물 id 들(INVALID 는 뺀다). 청크가 없거나 완성되지 않았거나 읽지 못하면 null(다시 만들 청크다). */
    private java.util.Set<String> storedStarts(int chunkX, int chunkZ) {
        try {
            RegionFile.Payload p = store.readPayload(chunkX, chunkZ);
            if (p == null) return null;
            NbtCompound root = DataUpgrade.upgrade(DataUpgrade.Kind.CHUNK, NbtIo.read(p.decompress()), "structures " + chunkX + " " + chunkZ);
            if (!AnvilChunkCodec.isFull(root)) return null;
            java.util.Set<String> out = new java.util.HashSet<>();
            if (root.tags().get("structures") instanceof NbtCompound s && s.tags().get("starts") instanceof NbtCompound starts) {
                for (var e : starts.tags().entrySet()) {
                    if (e.getValue() instanceof NbtCompound st && !"INVALID".equals(st.tags().get("id"))) out.add(e.getKey());
                }
            }
            return out;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    @Override
    public ChunkColumn generate(int chunkX, int chunkZ) {
        return generate(chunkX, chunkZ, Runnable::run);
    }

    /** 동기 로드. 읽기만 ioLane 에서 하고(같은 파일의 앞선 저장 뒤에 줄 선다) 그 결과를 기다려 이 스레드에서 디코드·생성한다. */
    public ChunkColumn generate(int chunkX, int chunkZ, Executor ioLane) {
        UnsupportedDataVersionException refused = refusedNewer.get(chunkKey(chunkX, chunkZ));
        if (refused != null) throw refused;
        Read read;
        try {
            read = CompletableFuture.supplyAsync(() -> readPayload(chunkX, chunkZ), ioLane).join();
        } catch (java.util.concurrent.CompletionException e) {
            if (e.getCause() instanceof RuntimeException re) throw re;
            if (e.getCause() instanceof Error err) throw err;
            throw e;
        }
        ChunkColumn col = decode(chunkX, chunkZ, read);
        if (col != null) return withPoi(chunkX, chunkZ, col);
        col = generateFallback(chunkX, chunkZ);
        col.markDirty();   // 바닐라처럼 새로 생성한 청크도 디스크에 남긴다(깨진 청크면 다음 저장이 덮는다)
        col.newlyCreated(true);
        return col;
    }

    /** 레인에서 읽은 압축 본문. 읽기 자체가 실패했으면 failure(본문 없음). */
    private record Read(RegionFile.Payload payload, Exception failure) {}

    /**
     * 레인에서: 압축 본문만 읽는다. 실패는 던지지 않고 담아 넘긴다(디코드 쪽이 깨진 청크로 다룬다). 단 플러그인 저장 백엔드의 읽기 실패는 던진다 —
     * 새로 생성해 덮으면 백엔드의 진짜 데이터를 잃으므로, 이번에는 올리지 않고 다음 요청 때 다시 읽는다.
     */
    private Read readPayload(int chunkX, int chunkZ) {
        try {
            return new Read(store.readPayload(chunkX, chunkZ), null);
        } catch (org.domi.furnace.server.world.anvil.StorageBackendException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            return new Read(null, e);
        }
    }

    /**
     * 압축 풀기·NBT·디코드. 디스크에 없거나 완성되지 않은 청크(바닐라 월드 가장자리 proto 청크)·깨진 청크면 null — 부르는 쪽이 새로 생성한다.
     * 깨진 청크는 바닐라 handleChunkLoadFailure 처럼 로그를 남기고(원본 바이트는 백업) 새로 생성으로 넘긴다. Error 와 새 판 청크는 던진다.
     */
    private ChunkColumn decode(int chunkX, int chunkZ, Read read) {
        if (read.failure() != null) {
            corrupt(chunkX, chunkZ, read.failure(), null, null);
            return null;
        }
        RegionFile.Payload payload = read.payload();
        if (payload == null) return null;
        byte[] nbtBytes = null;
        try {
            nbtBytes = payload.decompress();
            return decodeChunk(nbtBytes);
        } catch (UnsupportedDataVersionException e) {
            refusedNewer.put(chunkKey(chunkX, chunkZ), e);
            throw e;
        } catch (IOException | RuntimeException e) {
            corrupt(chunkX, chunkZ, e, payload, nbtBytes);
            return null;
        }
    }

    /**
     * 저장된 다 만든 청크를 월드에 올리지 않고 읽는다(호환 계층의 EMPTY 단계 불러오기). 없거나 다 만들지 않은 청크면 null 로 끝난다. {@link #loadChunkAsync} 와 달리
     * 다시 생성하지 않으므로 깨진 청크도 백업하지 않고 예외로 끝낸다. 돌려준 컬럼은 부른 쪽만 쥔다.
     */
    public CompletableFuture<ChunkColumn> readStoredColumnAsync(int chunkX, int chunkZ, Executor ioExecutor, Executor decodeExecutor) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return store.readPayload(chunkX, chunkZ);
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }, ioExecutor).thenCompose(payload -> payload == null ? CompletableFuture.completedFuture(null) : CompletableFuture.supplyAsync(() -> {
            try {
                return decodeChunk(payload.decompress());
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }, decodeExecutor));
    }

    /** 바닐라 MinecraftServer.reportChunkLoadFailure 문구로 남기고, 덮어쓰이기 전에 원본을 백업한다. */
    private void corrupt(int chunkX, int chunkZ, Exception cause, RegionFile.Payload payload, byte[] nbtBytes) {
        Path backup = backupCorrupt(chunkX, chunkZ, payload, nbtBytes);
        LOG.error(Lang.t("anvil.chunk-corrupt", chunkX, chunkZ, backup != null ? backup : Lang.t("anvil.no-backup-body")), cause);
    }

    /**
     * 원본을 {@code <region 폴더>_corrupt/c.X.Z-<시각>.nbt}(압축 푼 NBT) 또는 {@code .bin}(압축 종류 1바이트 + 압축 본문, region 섹터의 길이 뒤와 같다)로 남긴다.
     * 실패해도 새로 생성은 계속한다.
     */
    private Path backupCorrupt(int chunkX, int chunkZ, RegionFile.Payload payload, byte[] nbtBytes) {
        if (payload == null && nbtBytes == null) return null;
        try {
            Path regionDir = store.regionDir();
            Path dir = regionDir.resolveSibling(regionDir.getFileName() + "_corrupt");
            Files.createDirectories(dir);
            String stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss-SSS"));
            String base = "c." + chunkX + "." + chunkZ + "-" + stamp;
            if (nbtBytes != null) {
                Path f = dir.resolve(base + ".nbt");
                Files.write(f, nbtBytes);
                return f;
            }
            Path f = dir.resolve(base + ".bin");
            byte[] data = payload.data();
            byte[] out = new byte[data.length + 1];
            out[0] = (byte) payload.type();
            System.arraycopy(data, 0, out, 1, data.length);
            Files.write(f, out);
            return f;
        } catch (IOException | RuntimeException e) {
            LOG.warn(Lang.t("anvil.backup-failed", chunkX, chunkZ), e);
            return null;
        }
    }

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(AnvilWorldSource.class);

    /** 거부한 새 판 청크 — 서버가 도는 동안 다시 읽지 않는다(파일을 바꿨으면 다시 켠다). */
    private final java.util.concurrent.ConcurrentHashMap<Long, UnsupportedDataVersionException> refusedNewer = new java.util.concurrent.ConcurrentHashMap<>();

    private static long chunkKey(int chunkX, int chunkZ) { return ((long) chunkX << 32) | (chunkZ & 0xFFFFFFFFL); }

    public CompletableFuture<ChunkColumn> loadChunkAsync(int chunkX, int chunkZ, Executor ioExecutor, Executor genExecutor) {
        return loadChunkAsync(chunkX, chunkZ, ioExecutor, ioExecutor, genExecutor);
    }

    /**
     * ioExecutor(그 지역 파일 레인)에서는 압축 본문 읽기만 하고, 압축 풀기·NBT 파싱·디코드는 decodeExecutor 에서 한다.
     * 레인은 같은 .mca 의 읽기·쓰기 순서만 지키면 되므로, 같은 파일 청크 수백 개(접속·순간이동)도 디코드는 여러 IO 스레드가 나눠 한다.
     * POI 읽기는 예전처럼 디코드 뒤 레인에 다시 줄 선다.
     */
    public CompletableFuture<ChunkColumn> loadChunkAsync(int chunkX, int chunkZ, Executor ioExecutor, Executor decodeExecutor,
                                                         Executor genExecutor) {
        return loadChunkAsync(chunkX, chunkZ, ioExecutor, decodeExecutor, genExecutor, null);
    }

    /**
     * startGate: 생성 직전에 부른다(디스크에 없을 때만). 거짓이면 만들지 않고 CancellationException 으로 끝난다 —
     * 생성 대기열이 시야 밖이 된 미리 불러오기를 시작 전에 취소한 경우(T-170). 원형·장식 중간 상태는 건드리지 않는다.
     */
    public CompletableFuture<ChunkColumn> loadChunkAsync(int chunkX, int chunkZ, Executor ioExecutor, Executor decodeExecutor,
                                                         Executor genExecutor, java.util.function.BooleanSupplier startGate) {
        UnsupportedDataVersionException refused = refusedNewer.get(chunkKey(chunkX, chunkZ));
        if (refused != null) return CompletableFuture.failedFuture(refused);   // 시야 미리 불러오기가 틱마다 다시 걸어도 다시 읽지 않는다
        return CompletableFuture.supplyAsync(() -> readPayload(chunkX, chunkZ), ioExecutor).thenCompose(read -> {
            CompletableFuture<ChunkColumn> decoded = read.payload() == null && read.failure() == null
                    ? CompletableFuture.completedFuture(null)
                    : CompletableFuture.supplyAsync(() -> decode(chunkX, chunkZ, read), decodeExecutor);
            return decoded.thenCompose(col -> {
                if (col != null) return CompletableFuture.supplyAsync(() -> withPoi(chunkX, chunkZ, col), ioExecutor);
                return CompletableFuture.supplyAsync(() -> {
                    if (startGate != null && !startGate.getAsBoolean()) throw new java.util.concurrent.CancellationException("generation request outside the view was cancelled");
                    ChunkColumn gen = generateFallback(chunkX, chunkZ);
                    gen.markDirty();
                    gen.newlyCreated(true);
                    // 노이즈 생성기만 청크 생성 때 동물을 놓는다(NoiseBasedChunkGenerator.spawnOriginalMobs — 평지 생성기는 없다, 훅 MOBS)
                    if (base() instanceof NoiseWorldSource n && n.spawnsOriginalMobs(chunkX, chunkZ)) gen.spawnsOriginalMobs(n.spawnRandom(chunkX, chunkZ));
                    return gen;
                }, genExecutor);
            });
        });
    }

    /**
     * 청크를 읽거나 만들기 직전에 바탕을 꺼낸다. 처음 한 번만 {@link #replaceBase} 와 같은 잠금으로 "썼음"을 남겨, 꺼낸 바탕과 바꿔 끼우기가
     * 엇갈리지 않게 한다(그 뒤로는 volatile 읽기만).
     */
    private WorldSource useBase() {
        if (!baseUsed) {
            synchronized (this) {
                baseUsed = true;
            }
        }
        return base;
    }

    private ChunkColumn generateFallback(int chunkX, int chunkZ) {
        WorldSource b = useBase();
        if (b instanceof NoiseWorldSource noise) {
            return noise.generateWithFeatures(chunkX, chunkZ);
        }
        return b.generate(chunkX, chunkZ);
    }

    private ChunkColumn decodeChunk(byte[] nbtBytes) throws IOException {
        NbtCompound nbt = NbtIo.read(nbtBytes);
        NewerDataVersionException.check(nbt);
        int version = DataUpgrade.versionOf(nbt, DataUpgrade.Kind.CHUNK);
        ChunkColumn col = DataUpgrade.needsUpgrade(version) ? decodeOld(nbt, version) : codec.fromNbt(nbt);
        WorldSource b = useBase();   // 읽은 청크도 바탕의 구조물 references 에 묶인다
        if (col != null && b instanceof NoiseWorldSource n) col.structures().attach(n.structureEngine().references());
        if (col != null) col.clearDirty();
        return col;
    }

    /**
     * 옛 판 청크를 올려 읽는다. 올리거나 올린 것을 읽다 실패하면 깨진 청크로 다루지 않고 DataUpgradeException — 새로 생성해 덮지 않는다.
     * 1.18 앞 지형에서 올라오다 만 청크(below_zero_retrogen)와, 다 만든 청크였는데 올린 뒤 아닌 것도 같다.
     */
    private ChunkColumn decodeOld(NbtCompound nbt, int version) {
        String what = Lang.t("anvil.what-chunk", nbt.tags().get("xPos") instanceof Number x ? x.intValue() : 0, nbt.tags().get("zPos") instanceof Number z ? z.intValue() : 0);
        boolean wasFull = AnvilChunkCodec.isFull(nbt);   // 변환기가 받은 객체를 고치므로 먼저 본다
        NbtCompound upgraded = DataUpgrade.upgrade(DataUpgrade.Kind.CHUNK, nbt, version, what);
        if (upgraded.tags().get("DataVersion") instanceof Number v && v.intValue() == version) return codec.fromNbt(upgraded);   // 올리지 않고 열기(탈출구)
        try {
            if (upgraded.tags().get("below_zero_retrogen") instanceof NbtCompound retrogen
                    && retrogen.tags().get("target_status") instanceof String target && target.endsWith("full")) {
                throw new IllegalStateException("chunk from before 1.18 is still waiting for below-zero generation");
            }
            ChunkColumn col = codec.fromNbt(upgraded);
            if (col == null && wasFull) throw new IllegalStateException("a full chunk is not full after the upgrade");
            return col;
        } catch (RuntimeException e) {
            throw new DataUpgradeException(what, version, e);
        }
    }

    public RegionFileStore store() { return store; }
    /** 디스크에 없을 때 쓰는 생성기. */
    public WorldSource base() { return base; }

    /** 디스크 없이 밑 생성기만 복사한다(T-203 임시 월드 — 저장된 청크를 읽지 않는다). */
    @Override
    public WorldSource freshCopy(long seed) { return base.freshCopy(seed); }

    @Override
    public int noiseBiome(int quartX, int quartY, int quartZ) { return base.noiseBiome(quartX, quartY, quartZ); }

    @Override
    public ChunkDecorators chunkDecorators() { return base.chunkDecorators(); }

    @Override
    public WorldSource freshCopy(long seed, org.domi.furnace.api.worldgen.BiomeProvider biomes) { return base.freshCopy(seed, biomes); }
    public AnvilChunkCodec codec() { return codec; }

    // ------------------------------------------------------------------ POI(poi/ 지역 파일 — 바닐라 PoiManager 의 SectionStorage)

    private volatile RegionFileStore poiStore;

    // C-5(F-01 후속): 저장소 전체 잠금 대신 청크별(줄무늬) 잠금. 같은 청크의 읽기·쓰기·덧붙이기(읽고·쓰기)만 서로 배제하면 되고,
    // 다른 청크끼리는 RegionFileStore 의 파일 잠금이 섹터 기록을 지킨다 — NBT 인코딩·deflate 가 레인끼리 줄 서지 않는다.
    private static final int LOCK_STRIPES = 256;
    private final Object[] poiLocks = stripes(), entityLocks = stripes();

    private static Object[] stripes() {
        Object[] a = new Object[LOCK_STRIPES];
        for (int i = 0; i < a.length; i++) a[i] = new Object();
        return a;
    }

    private static int stripe(int chunkX, int chunkZ) {
        int h = chunkX * 0x9E3779B1 ^ chunkZ * 0x85EBCA6B;
        return (h ^ (h >>> 16)) & (LOCK_STRIPES - 1);
    }

    /** 그 청크 POI 묶음의 읽기·쓰기 잠금. */
    public Object poiLock(int chunkX, int chunkZ) { return poiLocks[stripe(chunkX, chunkZ)]; }

    /** 그 청크 엔티티 묶음의 읽기·쓰기·덧붙이기 잠금. */
    public Object entityLock(int chunkX, int chunkZ) { return entityLocks[stripe(chunkX, chunkZ)]; }

    public void poiStore(RegionFileStore s) { this.poiStore = s; }

    public RegionFileStore poiStore() { return poiStore; }

    /**
     * 디스크의 POI 묶음을 청크에 붙인다(복구는 올릴 때). 읽기 실패는 경고만 — 블록에서 다시 만든다.
     * 옛 판 묶음을 올리다 실패하면 청크를 올리지 않는다(올리면 다음 저장이 그 묶음을 덮는다).
     */
    private ChunkColumn withPoi(int chunkX, int chunkZ, ChunkColumn col) {
        RegionFileStore ps = poiStore;
        if (ps == null || col == null) return col;
        try {
            byte[] bytes;
            synchronized (poiLock(chunkX, chunkZ)) {
                bytes = ps.readChunk(chunkX, chunkZ);
            }
            if (bytes != null) col.poiNbt(DataUpgrade.upgrade(DataUpgrade.Kind.POI_CHUNK, NbtIo.read(bytes), "poi " + chunkX + " " + chunkZ));
        } catch (UnsupportedDataVersionException e) {
            refusedNewer.put(chunkKey(chunkX, chunkZ), e);
            throw e;
        } catch (IOException e) {
            org.slf4j.LoggerFactory.getLogger(AnvilWorldSource.class).warn(Lang.t("anvil.poi-read-failed", chunkX, chunkZ), e);
        }
        return col;
    }

    public void writePoi(int chunkX, int chunkZ, NbtCompound root) throws IOException {
        RegionFileStore ps = poiStore;
        if (ps == null) return;
        byte[] bytes = NbtIo.toBytes(root, "");
        synchronized (poiLock(chunkX, chunkZ)) {
            ps.writeChunk(chunkX, chunkZ, bytes);
        }
    }

    // ------------------------------------------------------------------ 엔티티(entities/ 지역 파일 — 바닐라 EntityStorage)

    private volatile RegionFileStore entityStore;

    public void entityStore(RegionFileStore s) { this.entityStore = s; }

    public RegionFileStore entityStore() { return entityStore; }

    /** 그 청크의 엔티티 묶음({DataVersion, Position, Entities}). 없으면 null. IO 스레드에서. */
    public NbtCompound readEntities(int chunkX, int chunkZ) throws IOException {
        RegionFileStore es = entityStore;
        if (es == null) return null;
        byte[] bytes = es.readChunk(chunkX, chunkZ);
        return bytes == null ? null : DataUpgrade.upgrade(DataUpgrade.Kind.ENTITY_CHUNK, NbtIo.read(bytes), "entities " + chunkX + " " + chunkZ);
    }

    /**
     * 디스크의 그 청크 엔티티 묶음에 덧붙인다(읽고 → 더하고 → 쓰기). 호출자가 {@link #entityLock} 을 잡는다.
     * 디스크의 Entities 가 빈 리스트면 원소 종류가 TAG_END 로 읽힌다 — 그대로 compound 를 넣으면 쓰기에서 터지므로 compound 리스트로 새로 만든다.
     */
    public void appendEntities(int chunkX, int chunkZ, java.util.List<NbtCompound> tags) throws IOException {
        byte[] bytes = appendedEntities(chunkX, chunkZ, tags);
        if (entityStore != null) entityStore.writeChunk(chunkX, chunkZ, bytes);
    }

    /** 디스크의 묶음에 tags 를 더한 저장본(쓰지는 않는다). 한 번만 만들고 쓰기만 되풀이해야 다시 할 때 두 번 붙지 않는다. */
    public byte[] appendedEntities(int chunkX, int chunkZ, java.util.List<NbtCompound> tags) throws IOException {
        NbtCompound root = readEntities(chunkX, chunkZ);
        if (root == null) {
            root = new NbtCompound();
            root.putInt("DataVersion", org.domi.furnace.server.world.anvil.AnvilChunkCodec.DATA_VERSION);
            root.putIntArray("Position", new int[] {chunkX, chunkZ});
        }
        NbtList list = root.tags().get("Entities") instanceof NbtList l && l.size() > 0 && l.elementType() == NbtIo.TAG_COMPOUND
                ? l : new NbtList(NbtIo.TAG_COMPOUND);
        for (NbtCompound t : tags) list.add(t);
        root.putList("Entities", list);
        return NbtIo.toBytes(root, "");
    }

    public void writeEntities(int chunkX, int chunkZ, NbtCompound root) throws IOException {
        RegionFileStore es = entityStore;
        if (es == null) return;
        es.writeChunk(chunkX, chunkZ, NbtIo.toBytes(root, ""));
    }
}
