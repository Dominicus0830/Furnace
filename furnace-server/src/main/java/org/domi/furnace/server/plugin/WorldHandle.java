// 플러그인이 보는 월드 — 서버 World 를 감싼다. 블록 접근은 모두 그 칸을 가진 region 스레드에서 실행된다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.inventory.Inventory;
import org.domi.furnace.api.world.Location;
import org.domi.furnace.api.concurrent.ThreadOwner;
import org.domi.furnace.api.concurrent.ThreadOwnershipException;
import org.domi.furnace.api.sched.TaskScheduler;
import org.domi.furnace.api.world.Block;
import org.domi.furnace.api.world.BlockSnapshot;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.GameRules;
import org.domi.furnace.server.world.Region;
import org.domi.furnace.server.world.World;

public final class WorldHandle implements org.domi.furnace.api.world.World {

    private final PluginHost host;
    private final World world;

    @Override
    public void enableSpawnChunks() { world.enableSpawnChunks(); }
    @Override public boolean keepsSpawnInMemory() { return world.keepSpawnInMemory(); }
    @Override public void keepSpawnInMemory(boolean keep) { world.keepSpawnInMemory(keep); }

    private final SpawnPolicyImpl spawnPolicy;

    WorldHandle(PluginHost host, World world) {
        this.host = host;
        this.world = world;
        this.spawnPolicy = new SpawnPolicyImpl(world.spawnPolicy());
    }

    PluginHost host() { return host; }

    /** 월드를 내리면 할 일(호환 계층이 월드마다 만든 것을 놓는다). */
    final GoneTasks gone = new GoneTasks();

    public World handle() { return world; }

    private ServerCore core() { return host.core(); }

    @Override
    public String name() {
        if (world.levelName() != null) return world.levelName();   // 추가 월드: 폴더 이름
        if (!world.dimensionType().packLevel() && org.domi.furnace.server.world.DimensionType.byLevelKey(world.dimension()) == null) return world.dimension();
        return org.domi.furnace.server.world.DefaultWorldGenerators.worldName(core().levelData().levelName, world.dimension());
    }

    @Override
    public String dimension() { return world.dimension(); }

    @Override
    public int viewDistance() { return world.viewDistance(); }

    @Override
    public void setViewDistance(int chunks) { core().setViewDistance(world, chunks); }

    @Override
    public int simulationDistance() { return world.simulationDistance(); }

    @Override
    public void setSimulationDistance(int chunks) { core().setSimulationDistance(world, chunks); }

    @Override
    public int sendViewDistance() { return world.sendViewDistance(); }

    @Override
    public void setSendViewDistance(int chunks) { core().setSendViewDistance(world, chunks); }

    @Override
    public long seed() { return core().seedOf(world); }

    @Override
    public String dimensionType() { return world.dimensionType().typeKey(); }

    @Override
    public org.domi.furnace.api.world.WorldEnvironment environment() {
        if (world.dimensionType().packLevel()) return org.domi.furnace.api.world.WorldEnvironment.CUSTOM;
        return switch (world.dimensionType().gen()) {
            case NETHER -> org.domi.furnace.api.world.WorldEnvironment.NETHER;
            case END -> org.domi.furnace.api.world.WorldEnvironment.THE_END;
            default -> org.domi.furnace.api.world.WorldEnvironment.NORMAL;
        };
    }

    @Override
    public boolean isLoaded() { return !world.isUnloaded(); }

    @Override
    public String gameRule(String name) {
        GameRules.Rule r = GameRules.RULES.get(name);
        return r == null ? null : GameRules.serialize(r, core().rulesOf(world).raw(name));
    }

    @Override
    public <T> T gameRule(org.domi.furnace.api.world.GameRule<T> rule) { return GameRuleRegistryImpl.value(core().rulesOf(world), rule); }

    @Override
    public <T> void setGameRule(org.domi.furnace.api.world.GameRule<T> rule, T value) {
        core().setGameRule(world, GameRuleRegistryImpl.require(core().rulesOf(world), rule).name(), GameRuleRegistryImpl.raw(value));
    }

    @Override
    public int loadedChunkCount() { return world.loadedChunkCount(); }

    @Override
    public CompletableFuture<Boolean> regenerateChunk(int chunkX, int chunkZ, org.domi.furnace.api.world.ChunkRegeneration options) {
        java.util.Objects.requireNonNull(options, "options");
        return world.regenerateChunk(chunkX, chunkZ, options.removeEntities(), options.generationEntities());
    }

    private static final long REGION_TPS_WINDOW = 5_000_000_000L, REGION_TPS_MIN_HISTORY = 1_000_000_000L;

    private org.domi.furnace.api.world.RegionInfo toApi(org.domi.furnace.server.world.Regionizer.RegionView v) {
        var i = v.info();
        return new org.domi.furnace.api.world.RegionInfo(i.id(), world.dimension(), i.chunks(), i.minChunkX(), i.minChunkZ(),
                i.maxChunkX(), i.maxChunkZ(), i.thread(), v.tps(), i.lastTickNanos(), i.maxTickNanos(), i.players());
    }

    @Override
    public Optional<org.domi.furnace.api.world.RegionInfo> regionAt(int chunkX, int chunkZ) {
        var v = world.regionizer().regionViewAt(chunkX, chunkZ, REGION_TPS_WINDOW, REGION_TPS_MIN_HISTORY);
        return Optional.ofNullable(v == null ? null : toApi(v));
    }

    @Override
    public List<org.domi.furnace.api.world.RegionInfo> regions() {
        List<org.domi.furnace.api.world.RegionInfo> out = new ArrayList<>();
        for (var v : world.regionizer().regionViews(REGION_TPS_WINDOW, REGION_TPS_MIN_HISTORY)) out.add(toApi(v));
        return out;
    }

    boolean inHeight(int y) { return y >= world.dimensionType().minY() && y < world.dimensionType().maxY(); }

    private Optional<BlockSnapshot> read(Region r, BlockPos pos) {
        ChunkPos cp = new ChunkPos(pos.chunkX(), pos.chunkZ());
        if (!inHeight(pos.y()) || !r.chunkLoaded(cp)) return Optional.empty();
        int state = r.getBlock(pos.x(), pos.y(), pos.z());
        return Optional.of(new BlockSnapshot(world.dimension(), pos, ApiConvert.block(state, world.blockRegistry())));
    }

    @Override
    public Block block(BlockPos pos) { return new BlockHandle(this, pos); }

    @Override
    public CompletableFuture<Optional<BlockSnapshot>> blockAt(BlockPos pos) {
        CompletableFuture<Optional<BlockSnapshot>> f = world.submitAtOwnedChunk(new ChunkPos(pos.chunkX(), pos.chunkZ()), r -> read(r, pos));
        return RegionFuture.wrap(f != null ? f : CompletableFuture.completedFuture(Optional.empty()));
    }

    @Override
    public CompletableFuture<Boolean> setBlock(BlockPos pos, BlockData data) {
        int state;
        try {
            state = ApiConvert.stateId(data, world.blockRegistry());
        } catch (IllegalArgumentException e) {
            return RegionFuture.wrap(CompletableFuture.failedFuture(e));
        }
        CompletableFuture<Boolean> f = world.submitAtOwnedChunk(new ChunkPos(pos.chunkX(), pos.chunkZ()), r -> placeOwned(r, pos, state));
        return RegionFuture.wrap(f != null ? f : CompletableFuture.completedFuture(false));
    }

    /**
     * 소유 스레드에서: 그 칸을 state 로 바꾼다(청크가 없거나 높이 밖이면 false). 클라이언트에는 바닐라·Paper 처럼 틱 끝에 구역별로 묶어 보낸다 —
     * 여기서 바로 보내면 칸마다 패킷이 하나씩 나간다.
     */
    private boolean placeOwned(Region r, BlockPos pos, int state) {
        if (!inHeight(pos.y())) return false;
        var level = r.level();
        Pos p = new Pos(pos.x(), pos.y(), pos.z());
        return level.hasChunkAt(p) && level.setBlock(p, state, 11);
    }

    // ------------------------------------------------------------------ 빠른 블록 쓰기(E7)

    @Override
    public CompletableFuture<org.domi.furnace.api.world.BlockEditResult> editBlocks(org.domi.furnace.api.world.BlockEditOptions options,
                                                                                  java.util.function.Consumer<org.domi.furnace.api.world.BlockEditor> edit) {
        org.domi.furnace.server.world.BlockEditBuffer buf;
        try {
            buf = fillEdit(edit);
        } catch (IllegalArgumentException e) {
            return RegionFuture.wrap(CompletableFuture.failedFuture(e));
        }
        return RegionFuture.wrap(org.domi.furnace.server.world.BlockEdits.apply(world, buf, mode(options)).thenApply(WorldHandle::toApi));
    }

    @Override
    public org.domi.furnace.api.world.BlockEditResult editBlocksNow(org.domi.furnace.api.world.BlockEditOptions options,
                                                                    java.util.function.Consumer<org.domi.furnace.api.world.BlockEditor> edit) {
        var mode = mode(options);
        var buf = fillEdit(edit);
        // 모든 청크가 이 스레드 것인지 먼저 다 확인한다 — 하나라도 아니면 아무것도 바꾸지 않는다
        java.util.Map<Region, java.util.List<org.domi.furnace.server.world.BlockEditBuffer.ChunkEdit>> byRegion = new java.util.LinkedHashMap<>();
        for (var e : buf.chunks()) {
            Region r = ownedRegion(new BlockPos(e.cx() << 4, 0, e.cz() << 4), "editBlocksNow(chunk " + e.cx() + ", " + e.cz() + ")");
            if (r == null) throw new ThreadOwnershipException("editBlocksNow: no region for chunk " + e.cx() + ", " + e.cz());
            byRegion.computeIfAbsent(r, k -> new ArrayList<>()).add(e);
        }
        return toApi(org.domi.furnace.server.world.BlockEdits.applyNow(byRegion, buf, mode));
    }

    private static org.domi.furnace.api.world.BlockEditResult toApi(org.domi.furnace.server.world.BlockEdits.Result r) {
        return new org.domi.furnace.api.world.BlockEditResult(r.changed(), r.unchanged(), r.skipped());
    }

    /** API 옵션 → 바닐라 setBlock 플래그와 묶음 방식. */
    static org.domi.furnace.server.world.BlockEdits.Mode mode(org.domi.furnace.api.world.BlockEditOptions o) {
        java.util.Objects.requireNonNull(o, "options");
        int flags = 0;
        if (o.neighborUpdates() == org.domi.furnace.api.world.BlockEditOptions.NeighborUpdates.IMMEDIATE) flags |= 1 | 8;   // World.setBlock 의 11 과 같게
        if (o.clientUpdates() != org.domi.furnace.api.world.BlockEditOptions.ClientUpdates.NONE) flags |= 2;
        if (!o.shapeUpdates()) flags |= 16;
        return new org.domi.furnace.server.world.BlockEdits.Mode(flags,
                o.neighborUpdates() == org.domi.furnace.api.world.BlockEditOptions.NeighborUpdates.AFTER_EDIT,
                o.clientUpdates() == org.domi.furnace.api.world.BlockEditOptions.ClientUpdates.CHUNKS, o.clearContainers(), o.chunksPerTick());
    }

    /** edit 을 지금 이 스레드에서 불러 쓰기 목록을 채운다. 끝나면 닫는다. */
    private org.domi.furnace.server.world.BlockEditBuffer fillEdit(java.util.function.Consumer<org.domi.furnace.api.world.BlockEditor> edit) {
        java.util.Objects.requireNonNull(edit, "edit");
        var buf = new org.domi.furnace.server.world.BlockEditBuffer(world.dimensionType().minY(), world.dimensionType().maxY());
        Editor ed = new Editor(buf, world.blockRegistry());
        try {
            edit.accept(ed);
        } finally {
            ed.closed = true;
        }
        return buf;
    }

    /** BlockEditor 구현 — 같은 BlockData 를 거듭 넣는 반복(채우기)이 이름 조회를 칸마다 하지 않게 상태 번호를 캐시한다. */
    private static final class Editor implements org.domi.furnace.api.world.BlockEditor {
        private final org.domi.furnace.server.world.BlockEditBuffer buf;
        private final org.domi.furnace.server.world.BlockRegistry blocks;
        private final java.util.HashMap<BlockData, Integer> ids = new java.util.HashMap<>();
        private BlockData lastData;
        private int lastId;
        boolean closed;

        Editor(org.domi.furnace.server.world.BlockEditBuffer buf, org.domi.furnace.server.world.BlockRegistry blocks) {
            this.buf = buf;
            this.blocks = blocks;
        }

        @Override
        public void set(int x, int y, int z, BlockData data) {
            if (closed) throw new IllegalStateException("a BlockEditor cannot be used after the editBlocks function has returned");
            java.util.Objects.requireNonNull(data, "data");
            int id;
            if (data == lastData) {
                id = lastId;
            } else {
                Integer c = ids.get(data);
                if (c == null) ids.put(data, c = ApiConvert.stateId(data, blocks));
                lastData = data;
                lastId = id = c;
            }
            buf.set(x, y, z, id);
        }

        @Override
        public int size() { return buf.size(); }
    }

    /** 이 스레드가 그 칸을 가진 region 스레드여야 한다(아니면 ThreadOwnershipException). 그 region 을 돌려준다(없으면 null). */
    Region ownedRegion(BlockPos pos, String what) {
        ThreadOwner owner = (ThreadOwner) world.chunkScheduler(pos.chunkX(), pos.chunkZ());
        if (!owner.isOwnerThread()) {
            throw new ThreadOwnershipException(what + " can only be called on the region thread that owns that cell (current thread: " + Thread.currentThread().getName() + ") - use the Async variant");
        }
        Region r = world.regionizer().ownerOf(pos.chunkX(), pos.chunkZ());
        // 맞춤 지점(N2b-4, 설계 3.3-2 R10): 플러그인이 NMS 거울에 쓴 것이 들여오기를 기다리면 먼저 맞춘 뒤 읽고 쓴다 — 대기가 없으면 volatile 읽기 하나
        world.syncMirrorIfPending(r, pos.chunkX(), pos.chunkZ());
        return r;
    }

    /**
     * 블록·바이옴·블록 엔티티를 읽고 쓰는 진입: Paper 처럼 주 스레드(전역 빌림 구간)가 안 올라온 청크를 만지면 그 자리에서 올린 뒤(RegionBorrow.loadChunkForPrimary)
     * ownedRegion 과 같다. 전역 구간 밖이면 올리지 않는다(예전과 같다).
     */
    Region loadedOwnedRegion(BlockPos pos, String what) {
        org.domi.furnace.server.world.RegionBorrow.loadChunkForPrimary(world, pos.chunkX(), pos.chunkZ());
        return ownedRegion(pos, what);
    }

    /** 빠른 길이 마지막에 쓴 region(힌트 — 여러 스레드가 덮어써도 쓸 때마다 확인한다). */
    private Region lastFast;

    /**
     * {@link #loadedOwnedRegion} 의 빠른 길: 이 스레드가 이미 가진 region 에 그 청크가 올라와 있으면 그 region, 아니면 null(부른 쪽이 위 길로 간다).
     * 플러그인이 칸을 수만 개 읽고 쓸 때 칸마다 청크 표를 네 번 찾고 오류 문구를 만들던 것을 region 찾기 한 번으로 줄인다.
     */
    Region ownedLoadedFast(int chunkX, int chunkZ) {
        Region r = ownedFast(chunkX, chunkZ);
        if (r != null) world.syncMirrorIfPending(r, chunkX, chunkZ);   // 맞춤 지점(ownedRegion 과 같다)
        return r;
    }

    /** 이 스레드가 마지막 빠른 길의 region 을 아직 가졌고 그 청크가 거기 올라와 있으면 그 컬럼, 아니면 null(모른다 — 청크 표를 볼 것). 다른 스레드에는 비교 하나. */
    org.domi.furnace.server.world.ChunkColumn hintedColumn(int chunkX, int chunkZ) {
        Region r = lastFast;
        return r == null || !r.isOwnerThread() ? null : r.level().ownedColumn(chunkX, chunkZ);
    }

    /** {@link #ownedLoadedFast} 에서 거울 맞추기를 뺀 것(소유만 묻는다). */
    Region ownedFast(int chunkX, int chunkZ) {
        Region r = lastFast;
        if (r == null || !r.isOwnerThread() || !r.level().hasChunk(chunkX, chunkZ)) {   // hasChunk 가 그 region 의 것인지까지 본다 — 낡은 기억이면 다시 찾는다
            r = world.regionizer().ownerOf(chunkX, chunkZ);
            if (r == null || !r.isOwnerThread() || !r.level().hasChunk(chunkX, chunkZ)) return null;
            lastFast = r;
        }
        return r;
    }

    /** 소유 스레드 전용 동기 쓰기(Block.set). */
    boolean setNow(BlockPos pos, BlockData data) {
        int state = ApiConvert.stateId(data, world.blockRegistry());
        Region r = ownedLoadedFast(pos.chunkX(), pos.chunkZ());
        if (r == null) r = loadedOwnedRegion(pos, "Block.set(" + pos + ")");
        return r != null && placeOwned(r, pos, state);
    }

    @Override
    public Optional<BlockSnapshot> blockNow(BlockPos pos) {
        // Paper Level#getBlockState: 높이 밖은 청크를 보지 않고 void_air(Multiverse 가 월드 높이 위까지 훑는 안전 검사)
        if (!inHeight(pos.y())) return Optional.of(new BlockSnapshot(world.dimension(), pos, ApiConvert.block(org.domi.furnace.server.world.StateIds.VOID_AIR, world.blockRegistry())));
        Region r = ownedLoadedFast(pos.chunkX(), pos.chunkZ());
        if (r != null) return Optional.of(new BlockSnapshot(world.dimension(), pos, ApiConvert.block(r.level().getBlockState(pos.x(), pos.y(), pos.z()), world.blockRegistry())));
        r = loadedOwnedRegion(pos, "blockNow(" + pos + ")");
        return r == null ? Optional.empty() : read(r, pos);
    }

    @Override
    public TaskScheduler scheduler(BlockPos pos) { return host.profiled().wrap(world.chunkScheduler(pos.chunkX(), pos.chunkZ())); }

    // ------------------------------------------------------------------ 바이옴

    List<String> biomeNames() {
        var regs = core().registries();
        if (regs == null) {
            var dp = core().dataPacks();
            return dp != null && dp.loot() != null ? dp.loot().registries().entries(GameRegistryStore.BIOME_REGISTRY) : List.of();
        }
        return regs.entries(GameRegistryStore.BIOME_REGISTRY);
    }

    @Override
    public CompletableFuture<Optional<String>> biomeAt(BlockPos pos) {
        ChunkPos cp = new ChunkPos(pos.chunkX(), pos.chunkZ());
        List<String> names = biomeNames();
        CompletableFuture<Optional<String>> f = world.submitAtOwnedChunk(cp, r -> {
            if (!inHeight(pos.y()) || !r.chunkLoaded(cp)) return Optional.<String>empty();
            int id = r.noiseBiomeIdAtBlock(pos.x(), pos.y(), pos.z());
            return id >= 0 && id < names.size() ? Optional.of(names.get(id)) : Optional.<String>empty();
        });
        return RegionFuture.wrap(f != null ? f : CompletableFuture.completedFuture(Optional.empty()));
    }

    /** 바이옴 레지스트리 키 목록(번호 순) — 청크 내부 다리(ChunkInternals.biomeKeys)가 쓴다. */
    List<String> biomeKeyList() { return biomeNames(); }

    /** 바이옴 이름의 레지스트리 번호. 모르거나 꺼진 플러그인의 바이옴이면 IllegalArgumentException. */
    int biomeId(String biome) {
        if (biome == null) throw new NullPointerException("biome");
        String key = biome.indexOf(':') < 0 ? "minecraft:" + biome : biome;
        int id = biomeNames().indexOf(key);
        if (id < 0) throw new IllegalArgumentException("unknown biome: " + biome);
        GameRegistryStore store = host.pluginsImpl().gameRegistries();
        GameRegistryStore.Entry<?> custom = store == null ? null : store.biome(key);
        if (custom != null && !custom.active()) throw new IllegalArgumentException("biome of a disabled plugin: " + biome);
        return id;
    }

    /** 바이옴 번호의 이름, 범위 밖이면 null. */
    String biomeName(int id) {
        List<String> names = biomeNames();
        return id >= 0 && id < names.size() ? names.get(id) : null;
    }

    @Override
    public CompletableFuture<Boolean> setBiome(BlockPos pos, String biome) {
        int id;
        try {
            id = biomeId(biome);
        } catch (IllegalArgumentException e) {
            return RegionFuture.wrap(CompletableFuture.failedFuture(e));
        }
        ChunkPos cp = new ChunkPos(pos.chunkX(), pos.chunkZ());
        CompletableFuture<Boolean> f = world.submitAtOwnedChunk(cp, r -> {
            if (!inHeight(pos.y()) || !r.chunkLoaded(cp)) return false;
            int qx = (pos.x() >> 2) << 2, qy = (pos.y() >> 2) << 2, qz = (pos.z() >> 2) << 2;
            return r.fillBiomes(qx, qy, qz, qx, qy, qz, id, b -> true) > 0;
        });
        return RegionFuture.wrap(f != null ? f : CompletableFuture.completedFuture(false));
    }

    @Override
    public Optional<org.domi.furnace.api.world.BiomeFound> locateBiomeNow(int x, int y, int z, int radius, int horizontalInterval, int verticalInterval,
                                                                            java.util.Set<String> biomes) {
        var found = org.domi.furnace.server.world.gen.WorldLocate.biome(world, core().dataPacks(), x, y, z, radius, horizontalInterval, verticalInterval,
            biomes::contains, () -> false);
        return found == null ? Optional.empty() : Optional.of(new org.domi.furnace.api.world.BiomeFound(found.biome(), found.x(), found.y(), found.z()));
    }

    @Override
    public Optional<org.domi.furnace.api.world.StructureFound> locateStructureNow(int x, int y, int z, int radius, boolean findUnexplored,
                                                                                    java.util.List<String> structures) {
        var found = org.domi.furnace.server.world.gen.WorldLocate.structure(world, structures, x, y, z, radius, findUnexplored);
        return found == null ? Optional.empty() : Optional.of(new org.domi.furnace.api.world.StructureFound(found.structureId(), found.x(), found.y(), found.z()));
    }

    @Override
    public org.domi.furnace.api.item.ItemStack createExplorerMapNow(int x, int z, int scale, String decoration) {
        return ApiConvert.item(core().createExplorerMap(world, x, z, scale, decoration), world.itemRegistry());
    }

    // ------------------------------------------------------------------ 구조물 시작점(Paper World#getStructures·hasStructureAt)

    private static org.domi.furnace.api.world.StructureStartInfo.Box box(int[] a, int o) {
        return new org.domi.furnace.api.world.StructureStartInfo.Box(a[o], a[o + 1], a[o + 2], a[o + 3], a[o + 4], a[o + 5]);
    }

    static org.domi.furnace.api.world.StructureStartInfo startInfo(org.domi.furnace.server.world.gen.structure.ChunkStructures.Ref r) {
        List<org.domi.furnace.api.world.StructureStartInfo.Box> pieces = new ArrayList<>(r.pieces().length / 6);
        for (int i = 0; i < r.pieces().length; i += 6) pieces.add(box(r.pieces(), i));
        return new org.domi.furnace.api.world.StructureStartInfo(r.id(), r.chunkX(), r.chunkZ(), box(r.box(), 0), pieces);
    }

    @Override
    public Optional<List<org.domi.furnace.api.world.StructureStartInfo>> structureStartsNow(int chunkX, int chunkZ) {
        var level = ownedLevelAt(new BlockPos(chunkX << 4, 0, chunkZ << 4), "structureStartsNow(" + chunkX + "," + chunkZ + ")");
        var refs = level == null ? null : level.structureStartsIn(chunkX, chunkZ);
        if (refs == null) return Optional.empty();
        List<org.domi.furnace.api.world.StructureStartInfo> out = new ArrayList<>(refs.size());
        for (var r : refs) out.add(startInfo(r));
        return Optional.of(out);
    }

    /** 그 청크의 주인 region 에서 task 를 돌린다(주인이 없으면 null 로 완료). */
    private <T> CompletableFuture<T> ownerOf(int chunkX, int chunkZ, java.util.function.Function<org.domi.furnace.server.world.RegionLevel, T> task) {
        CompletableFuture<T> f = world.submitAtOwnedChunk(new ChunkPos(chunkX, chunkZ), r -> r.chunkLoaded(new ChunkPos(chunkX, chunkZ)) ? task.apply(r.level()) : null);
        return RegionFuture.wrap(f != null ? f : CompletableFuture.completedFuture(null));
    }

    @Override
    public CompletableFuture<List<org.domi.furnace.api.world.StructureStartInfo>> structureStarts(int chunkX, int chunkZ) {
        return loadChunkAsync(chunkX, chunkZ, true).thenCompose(ok -> {
            if (!ok) return CompletableFuture.completedFuture(List.<org.domi.furnace.api.world.StructureStartInfo>of());
            return ownerOf(chunkX, chunkZ, lv -> lv.structureReferencesOf(chunkX, chunkZ)).thenCompose(refs -> {
                if (refs == null) return CompletableFuture.completedFuture(List.<org.domi.furnace.api.world.StructureStartInfo>of());
                // 시작 청크마다 한 번씩: 불러 오고 그 청크 소유 스레드에서 시작점을 읽는다
                java.util.Map<Long, CompletableFuture<org.domi.furnace.server.world.gen.structure.ChunkStructures.Ref[]>> starts = new java.util.LinkedHashMap<>();
                for (long[] keys : refs.values()) {
                    for (long key : keys) {
                        starts.computeIfAbsent(key, k -> {
                            int sx = (int) (long) k, sz = (int) (k >>> 32);
                            return loadChunkAsync(sx, sz, true).thenCompose(loaded -> loaded
                                    ? ownerOf(sx, sz, lv -> lv.structureOwnStartsOf(sx, sz))
                                    : CompletableFuture.<org.domi.furnace.server.world.gen.structure.ChunkStructures.Ref[]>completedFuture(null));
                        });
                    }
                }
                return CompletableFuture.allOf(starts.values().toArray(new CompletableFuture[0])).thenApply(v -> {
                    List<org.domi.furnace.api.world.StructureStartInfo> out = new ArrayList<>();
                    for (var e : refs.entrySet()) {
                        for (long key : e.getValue()) {
                            var own = starts.get(key).join();
                            if (own == null) continue;
                            for (var r : own) if (r.id().equals(e.getKey())) out.add(startInfo(r));
                        }
                    }
                    return out;
                });
            });
        });
    }

    @Override
    public Optional<List<BlockPos>> blockEntityPositionsNow(int chunkX, int chunkZ) {
        var level = ownedLevelAt(new BlockPos(chunkX << 4, 0, chunkZ << 4), "blockEntityPositionsNow(" + chunkX + "," + chunkZ + ")");
        var cells = level == null ? null : level.blockEntityCellsOf(chunkX, chunkZ);
        if (cells == null) return Optional.empty();
        List<BlockPos> out = new ArrayList<>(cells.size());
        for (int[] c : cells) out.add(new BlockPos(c[0], c[1], c[2]));
        return Optional.of(out);
    }

    @Override
    public boolean unloadChunkNow(int chunkX, int chunkZ) {
        Region r = ownedRegion(new BlockPos(chunkX << 4, 0, chunkZ << 4), "unloadChunkNow(" + chunkX + "," + chunkZ + ")");
        return r == null || r.unloadChunkNow(chunkX, chunkZ);
    }

    @Override
    public void editWorldPersistentData(java.util.function.Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        java.util.Objects.requireNonNull(edit, "edit");
        world.editBukkitValues(tag -> edit.accept(new NbtPersistentData(tag, false)));
    }

    @Override
    public boolean editChunkPersistentDataNow(int chunkX, int chunkZ, java.util.function.Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        java.util.Objects.requireNonNull(edit, "edit");
        var level = ownedLevelAt(new BlockPos(chunkX << 4, 0, chunkZ << 4), "editChunkPersistentDataNow(" + chunkX + "," + chunkZ + ")");
        return level != null && level.editChunkValues(chunkX, chunkZ, tag -> edit.accept(new NbtPersistentData(tag, false)));
    }

    @Override
    public boolean editStructurePersistentDataNow(int startChunkX, int startChunkZ, String structure,
                                                  java.util.function.Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        java.util.Objects.requireNonNull(edit, "edit");
        var level = ownedLevelAt(new BlockPos(startChunkX << 4, 0, startChunkZ << 4), "editStructurePersistentDataNow(" + startChunkX + "," + startChunkZ + ")");
        return level != null && level.editStructureValues(startChunkX, startChunkZ, structure, tag -> edit.accept(new NbtPersistentData(tag, false)));
    }

    @Override
    public CompletableFuture<Boolean> editStructurePersistentData(int startChunkX, int startChunkZ, String structure,
                                                                  java.util.function.Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        java.util.Objects.requireNonNull(edit, "edit");
        return ownerOf(startChunkX, startChunkZ, lv -> lv.editStructureValues(startChunkX, startChunkZ, structure, tag -> edit.accept(new NbtPersistentData(tag, false))))
                .thenApply(b -> b != null && b);
    }

    @Override
    public Optional<String> biomeNow(BlockPos pos) {
        Region r = loadedOwnedRegion(pos, "biomeNow(" + pos + ")");
        ChunkPos cp = new ChunkPos(pos.chunkX(), pos.chunkZ());
        if (r == null || !r.chunkLoaded(cp)) return Optional.empty();   // 높이 밖은 끝 칸(LevelChunk.getNoiseBiome 처럼 죈다)
        return Optional.ofNullable(biomeName(r.noiseBiomeIdAtBlock(pos.x(), pos.y(), pos.z())));
    }

    @Override
    public boolean setBiomeNow(BlockPos pos, String biome) {
        int id = biomeId(biome);
        Region r = loadedOwnedRegion(pos, "setBiomeNow(" + pos + ")");
        ChunkPos cp = new ChunkPos(pos.chunkX(), pos.chunkZ());
        if (r == null || !r.chunkLoaded(cp)) return false;
        return r.setNoiseBiomeAtBlock(pos.x(), pos.y(), pos.z(), id);
    }

    // ------------------------------------------------------------------ 소리·입자

    @Override
    public void playSound(org.domi.furnace.api.audience.Sound sound, double x, double y, double z, long seed) {
        java.util.Objects.requireNonNull(sound, "sound");
        var pkt = ApiEffects.soundAt(sound, x, y, z, seed);
        double range = ApiEffects.range(sound.volume());
        // PlayerList.broadcast: 같은 차원에서 거리 제곱 < range² (죽음 화면·크레딧 중인 플레이어도 받는다)
        world.forEachConnectedPlayerHere(p -> {
            if (p.isDisconnected()) return;
            double dx = x - p.x(), dy = y - p.y(), dz = z - p.z();
            if (dx * dx + dy * dy + dz * dz < range * range) p.send(pkt);
        });
    }

    @Override
    public void playSound(org.domi.furnace.api.audience.Sound sound, double x, double y, double z, long seed, double range,
                          org.domi.furnace.api.entity.Player except) {
        java.util.Objects.requireNonNull(sound, "sound");
        var pkt = ApiEffects.soundAt(sound, x, y, z, seed);
        java.util.UUID exId = except == null ? null : except.uniqueId();
        // Paper PlayerList.broadcast: except 를 못 보는 사람·except 자신은 빼고, 같은 차원에서 거리 제곱 < range²
        world.forEachConnectedPlayerHere(p -> {
            if (p.isDisconnected()) return;
            if (exId != null && (p.uuid().equals(exId) || !org.domi.furnace.server.entity.view.EntityViewRules.canSee(p, exId))) return;
            double dx = x - p.x(), dy = y - p.y(), dz = z - p.z();
            if (dx * dx + dy * dy + dz * dz < range * range) p.send(pkt);
        });
    }

    @Override
    public void playSound(org.domi.furnace.api.audience.Sound sound, Entity entity, long seed) {
        java.util.Objects.requireNonNull(sound, "sound");
        java.util.Objects.requireNonNull(entity, "entity");
        // Paper: TrackedEntity.broadcastAndSend — 그 엔티티를 보는 사람 + 플레이어면 자기 자신
        if (entity instanceof PlayerHandle ph) {
            var self = ph.handle();
            if (self.isDisconnected() || !world.dimension().equals(self.dimension())) return;
            var pkt = ApiEffects.soundOn(sound, self.entityId(), seed);
            world.broadcastToTrackers(self.entityId(), pkt);
            self.send(pkt);
        } else if (entity instanceof EntityHandle eh && eh.tasks().owner() instanceof org.domi.furnace.server.entity.Entity e) {
            if (e.isRemoved() || !world.dimension().equals(e.dimensionKey())) return;
            world.broadcastToTrackers(e.id(), ApiEffects.soundOn(sound, e.id(), seed));
        }
    }

    @Override
    public void spawnParticle(org.domi.furnace.api.world.ParticleEffect particle, java.util.Collection<? extends org.domi.furnace.api.entity.Player> receivers,
                              double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ, double speed, boolean force) {
        var pkts = ApiEffects.packets(particle, world.blockRegistry(), world.itemRegistry(), force, x, y, z, count, offsetX, offsetY, offsetZ, speed);
        java.util.function.Consumer<org.domi.furnace.server.entity.Player> send = p -> {
            // ServerLevel.sendParticles(player, …): 플레이어가 이 레벨에 있고 칸 가운데가 범위 안
            if (p.isDisconnected() || !world.dimension().equals(p.dimension())) return;
            if (org.domi.furnace.server.block.ChunkLevel.particleInRange(p, force, x, y, z)) pkts.forEach(p::send);
        };
        if (receivers == null) {
            world.forEachPlayerHere(send);
        } else {
            for (var r : receivers) if (r instanceof PlayerHandle ph) send.accept(ph.handle());
        }
    }

    // ------------------------------------------------------------------ 청크

    @Override
    public ChunkHandle chunkAt(int chunkX, int chunkZ) { return new ChunkHandle(host, this, chunkX, chunkZ); }

    @Override
    public boolean isChunkLoaded(int chunkX, int chunkZ) { return world.isChunkLoaded(chunkX, chunkZ); }

    @Override
    public int[] loadedChunkCoords() { return world.loadedChunkCoords(); }

    @Override
    public org.domi.furnace.api.world.ChunkLoadLevel chunkLoadLevelNow(int chunkX, int chunkZ) {
        Region r = ownedRegion(new BlockPos(chunkX << 4, 0, chunkZ << 4), "chunkLoadLevelNow");
        if (r == null || !world.isChunkLoaded(chunkX, chunkZ)) return org.domi.furnace.api.world.ChunkLoadLevel.UNLOADED;
        return switch (r.fullChunkStatus(chunkX, chunkZ)) {
            case 3 -> org.domi.furnace.api.world.ChunkLoadLevel.ENTITY_TICKING;
            case 2 -> org.domi.furnace.api.world.ChunkLoadLevel.TICKING;
            case 1 -> org.domi.furnace.api.world.ChunkLoadLevel.BORDER;
            default -> org.domi.furnace.api.world.ChunkLoadLevel.INACCESSIBLE;
        };
    }

    @Override
    public java.util.Optional<org.domi.furnace.api.world.NoiseSample> noiseSample(int x, int y, int z) {
        var gen = org.domi.furnace.server.world.gen.NoiseWorldSource.of(world.worldSource());
        if (gen == null || gen.isFlat()) return java.util.Optional.empty();
        double[] v = gen.noiseSample(x, y, z);
        return java.util.Optional.of(new org.domi.furnace.api.world.NoiseSample(v[0], v[1], v[2], v[3], v[4], v[5], v[6]));
    }

    @Override
    public boolean isChunkGeneratedNow(int chunkX, int chunkZ) { return world.isChunkGeneratedNow(chunkX, chunkZ); }

    @Override
    public int seaLevel() { return world.seaLevel(); }

    @Override
    public boolean hasSkyLight() { return world.dimensionType().hasSkyLight(); }

    @Override
    public boolean hasCeiling() { return world.dimensionType().hasCeiling(); }

    @Override
    public boolean isUltraWarm() { return world.dimensionType().ultraWarm(); }

    @Override
    public boolean isNatural() { return world.dimensionType().natural(); }

    @Override
    public boolean isBedWorks() { return world.dimensionType().bedWorks(); }

    @Override
    public boolean isRespawnAnchorWorks() { return world.dimensionType().respawnAnchorWorks(); }

    @Override
    public boolean isPiglinSafe() { return world.dimensionType().piglinSafe(); }

    @Override
    public boolean hasRaids() { return world.dimensionType().hasRaids(); }

    @Override
    public double coordinateScale() { return world.dimensionType().coordinateScale(); }

    @Override
    public int logicalHeight() { return world.dimensionType().logicalHeight(); }

    @Override
    public boolean hasFixedTime() { return world.dimensionType().hasFixedTime(); }

    @Override
    public boolean isDayTime() { return world.isDay(); }

    @Override
    public CompletableFuture<Void> save() { return core().saveWorldAsync(world); }

    @Override
    public boolean autoSave() { return world.autosaveEnabled(); }

    @Override
    public void setAutoSave(boolean value) { world.autosaveEnabled(value); }

    @Override
    public boolean isChunkSaving(int chunkX, int chunkZ) { return world.chunkSaving(chunkX, chunkZ); }

    @Override
    public void setChunkSaving(int chunkX, int chunkZ, boolean save) { world.chunkSaving(chunkX, chunkZ, save); }

    @Override
    public float tickRate() { return world.effectiveTickRate(); }

    @Override
    public void setTickRate(float rate) {
        if (!(rate >= 1.0F && rate <= 10000.0F)) throw new IllegalArgumentException("tick rate must be 1~10000: " + rate);
        world.tickRateOverride(rate);
    }

    @Override
    public void resetTickRate() {
        world.tickRateOverride(0);
    }

    @Override
    public CompletableFuture<Boolean> loadChunkAsync(int chunkX, int chunkZ, boolean generate) {
        ChunkPos cp = new ChunkPos(chunkX, chunkZ);
        // 그 청크의 region 스레드에서 이미 올라와 있으면 곧바로(Paper: 주 스레드에서 올라와 있으면 완료된 Future)
        // (올라와 있는지를 먼저 본다 — isOwnerThread 가 옆 청크의 region 을 빌리면 그 region 에 보낸 로드를 기다리는 주 스레드가 스스로 막는다)
        if (world.isChunkLoaded(chunkX, chunkZ) && ((ThreadOwner) world.chunkScheduler(chunkX, chunkZ)).isOwnerThread()) {
            Region here = world.regionizer().ownerOf(chunkX, chunkZ);
            if (here != null && here.chunkLoaded(cp)) {
                world.addTicket(chunkX, chunkZ, 0, PLUGIN_TICKET_TICKS);
                return CompletableFuture.completedFuture(true);
            }
        }
        if (generate) return loadOnOwner(cp);
        // 생성하지 않음: 올라와 있으면 그대로, 아니면 그 지역 파일 레인에서 디스크에 있는지 본다(앞선 저장 뒤에 줄 선다).
        // 사슬은 주인 작업 안에서 잇는다 — 호출 스레드에서 thenCompose 로 이으면 앞 단계가 먼저 끝났을 때 다음 단계와 결과가
        // 호출 스레드에서 돌고 끝난다(T-161: BukkitChunkAsyncTest 가 "없음(false)" 결과를 시험 스레드에서 받은 흔들림).
        CompletableFuture<Boolean> out = new CompletableFuture<>();
        world.submitAtChunk(cp, r -> {
            if (r.chunkLoaded(cp)) {
                loadOnOwner(cp, out);
                return null;
            }
            if (!(world.worldSource() instanceof org.domi.furnace.server.world.gen.AnvilWorldSource anvil)) {
                out.complete(false);
                return null;
            }
            CompletableFuture.supplyAsync(() -> {
                try {
                    return anvil.store().hasChunk(chunkX, chunkZ);
                } catch (java.io.IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            }, world.ioLane(chunkX, chunkZ)).whenComplete((onDisk, ex) -> {
                if (ex != null) failOnOwner(cp, out, ex);   // 디스크 확인 실패도 주인 스레드에서 끝낸다(PR #401 검토 N2)
                else if (onDisk) loadOnOwner(cp, out);
                else completeOnOwner(cp, out, false);
            });
            return null;
        }).exceptionally(ex -> {   // 내린 월드·주인 작업이 던짐
            out.completeExceptionally(ex);
            return null;
        });
        return out;
    }

    /** 그 청크 주인 region 스레드에서 out 을 value 로 끝낸다. */
    private void completeOnOwner(ChunkPos cp, CompletableFuture<Boolean> out, boolean value) {
        world.submitAtChunk(cp, r -> out.complete(value)).exceptionally(ex -> {
            out.completeExceptionally(ex);
            return null;
        });
    }

    /** 그 청크 주인 region 스레드에서 out 을 cause 로 실패시킨다(내린 월드면 그 거절로). */
    private void failOnOwner(ChunkPos cp, CompletableFuture<Boolean> out, Throwable cause) {
        world.submitAtChunk(cp, r -> out.completeExceptionally(cause)).exceptionally(ex -> {
            out.completeExceptionally(cause);
            return null;
        });
    }

    @Override
    public boolean refreshChunk(int chunkX, int chunkZ) {
        if (!world.isChunkLoaded(chunkX, chunkZ)) return false;
        ChunkPos cp = new ChunkPos(chunkX, chunkZ);
        world.runAtChunk(cp, r -> { if (r.chunkLoaded(cp)) r.resendChunk(cp); });
        return true;
    }

    /**
     * Paper Add-Plugin-Tickets-to-API-Chunk-Methods: getChunkAtAsync 로 얻은 청크는 PLUGIN 티켓(레벨 33 — 올려만 두고 틱은 안 함)을
     * min(20, chunk-gc 주기) 틱 붙잡는다. 청크 퇴출 유예(chunk-eviction-grace-ticks)가 20 보다 짧아도 그만큼은 남게 같은 시간 티켓을 건다.
     */
    private static final long PLUGIN_TICKET_TICKS = 20;

    /**
     * 주인 region 에서 올리고 그 region 스레드에서 완료한다. 사슬을 주인 작업 안에서 잇는다 — 밖에서 thenCompose 로 이으면
     * 주인 작업이 붙이기보다 먼저 끝났을 때 돌려준 Future 가 호출 스레드에서 끝난다(CompletableFuture 규칙).
     */
    private CompletableFuture<Boolean> loadOnOwner(ChunkPos cp) {
        CompletableFuture<Boolean> out = new CompletableFuture<>();
        loadOnOwner(cp, out);
        return out;
    }

    private void loadOnOwner(ChunkPos cp, CompletableFuture<Boolean> out) {
        world.submitAtChunk(cp, r -> r.loadChunk(cp).whenComplete((col, ex) -> {
            if (ex != null) {
                out.completeExceptionally(ex);
                return;
            }
            if (col != null) world.addTicket(cp.x(), cp.z(), 0, PLUGIN_TICKET_TICKS);
            out.complete(col != null);
        })).exceptionally(ex -> {   // 내린 월드·주인 작업이 던짐
            out.completeExceptionally(ex);
            return null;
        });
    }

    // ------------------------------------------------------------------ 엔티티

    @Override
    public CompletableFuture<Entity> spawnEntity(String type, Location at) {
        String id = type.indexOf(':') < 0 ? "minecraft:" + type : type;
        if (!org.domi.furnace.server.command.arguments.EntityTypes.isKnown(id) || id.equals("minecraft:player") || id.equals("minecraft:fishing_bobber")) {
            return RegionFuture.wrap(CompletableFuture.failedFuture(new IllegalArgumentException("entity type that cannot be spawned: " + type)));
        }
        if (!at.world().equals(world.dimension())) {
            return RegionFuture.wrap(CompletableFuture.failedFuture(new IllegalArgumentException("position in another dimension: " + at.world())));
        }
        if (!Double.isFinite(at.x()) || !Double.isFinite(at.y()) || !Double.isFinite(at.z()) || Math.abs(at.x()) >= 3.0E7 || Math.abs(at.z()) >= 3.0E7) {
            return RegionFuture.wrap(CompletableFuture.failedFuture(new IllegalArgumentException("invalid position: " + at)));
        }
        ChunkPos cp = ChunkPos.ofBlock(at.x(), at.z());
        CompletableFuture<Entity> f = world.submitAtOwnedChunk(cp, r -> spawnOn(r, cp, id, at, "CUSTOM", true));
        return RegionFuture.wrap(f != null ? f : CompletableFuture.failedFuture(new IllegalStateException("the chunk is not loaded: " + cp)));
    }

    /** 사용자 엔티티 종류(CustomEntitiesImpl): spawnEntity 와 같은 길에서, 넣기 직전에 prepare 로 서버 엔티티를 손질한다. */
    CompletableFuture<Entity> spawnPrepared(String type, Location at, java.util.function.Consumer<org.domi.furnace.server.entity.Entity> prepare) {
        String id;
        try {
            id = spawnableId(type, at);
        } catch (IllegalArgumentException ex) {
            return RegionFuture.wrap(CompletableFuture.failedFuture(ex));
        }
        ChunkPos cp = ChunkPos.ofBlock(at.x(), at.z());
        CompletableFuture<Entity> f = world.submitAtOwnedChunk(cp, r -> spawnOn(r, cp, id, at, "CUSTOM", true, prepare));
        return RegionFuture.wrap(f != null ? f : CompletableFuture.failedFuture(new IllegalStateException("the chunk is not loaded: " + cp)));
    }

    /** {@link #spawnPrepared} 의 동기판(at 칸을 가진 region 스레드에서만). */
    Entity spawnPreparedNow(String type, Location at, java.util.function.Consumer<org.domi.furnace.server.entity.Entity> prepare) {
        String id = spawnableId(type, at);
        ChunkPos cp = ChunkPos.ofBlock(at.x(), at.z());
        Region r = ownedRegion(new BlockPos(cp.x() << 4, 0, cp.z() << 4), "spawnNow");
        if (r == null) throw new IllegalStateException("the chunk is not loaded: " + cp);
        return spawnOn(r, cp, id, at, "CUSTOM", true, prepare);
    }

    private Entity spawnOn(Region r, ChunkPos cp, String id, Location at, String reason, boolean randomizeData) {
        return spawnOn(r, cp, id, at, reason, randomizeData, null);
    }

    /** 소유 스레드에서: /summon 과 같은 경로로 만든다. 스폰 이벤트가 취소되면 null. */
    private Entity spawnOn(Region r, ChunkPos cp, String id, Location at, String reason, boolean randomizeData,
                           java.util.function.Consumer<org.domi.furnace.server.entity.Entity> prepare) {
        if (!r.chunkLoaded(cp)) throw new IllegalStateException("the chunk is not loaded: " + cp);
        var level = r.level();
        // /summon 과 같은 경로(SummonCommand.summonAt): 종류 id 만 든 태그로 만들고, 몹은 finalizeSpawn(COMMAND)
        var tag = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        tag.putString("id", id);
        var e = org.domi.furnace.server.entity.Entities.load(level, tag);
        if (e == null) throw new IllegalArgumentException("entity type that cannot be created: " + id);
        e.moveTo(at.x(), at.y(), at.z(), at.yaw(), at.pitch());
        if (e instanceof org.domi.furnace.server.entity.AreaEffectCloud cloud) cloud.applyNewObjectDefaults();   // Paper 는 새 객체(반경 3·지속 600)
        if (e instanceof org.domi.furnace.server.entity.FireworkRocketEntity rocket) rocket.applyNewObjectDefaults();   // Paper 는 새 로켓 생성자(수명 10 + 난수)
        if (randomizeData && e instanceof org.domi.furnace.server.entity.Mob mob) {   // Paper: randomizeData 가 거짓이면 finalizeSpawn 을 건너뛴다
            if (mob instanceof org.domi.furnace.server.entity.Villager v) v.setFinalizeReason(org.domi.furnace.server.entity.spawn.SpawnReason.COMMAND);
            mob.finalizeSpawnGroup(level.random(), level.getCurrentDifficultyAt(mob.blockPosition()), null);
        }
        if (prepare != null) prepare.accept(e);
        if (!level.addFreshEntityWithPassengers(e.spawnReason(reason))) return null;   // EntitySpawnEvent 취소(또는 UUID 겹침)
        return EntityHandle.of(host, e);
    }

    @Override
    public Entity strikeLightningNow(Location at, boolean effect) {
        String id = spawnableId("minecraft:lightning_bolt", at);
        ChunkPos cp = ChunkPos.ofBlock(at.x(), at.z());
        Region r = ownedRegion(new BlockPos(cp.x() << 4, 0, cp.z() << 4), "strikeLightningNow");
        if (r == null || !r.chunkLoaded(cp)) throw new IllegalStateException("the chunk is not loaded: " + cp);
        var level = r.level();
        var tag = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        tag.putString("id", id);
        var bolt = (org.domi.furnace.server.entity.LightningBolt) org.domi.furnace.server.entity.Entities.load(level, tag);
        bolt.moveTo(at.x(), at.y(), at.z(), 0f, 0f);
        bolt.setEffect(effect);
        level.strikeLightning(bolt, GameEvents.LIGHTNING_CUSTOM);
        return EntityHandle.of(host, bolt);
    }

    @Override
    public Entity spawnArrowNow(String type, Location at, double dx, double dy, double dz, float speed, float spread) {
        ChunkPos cp = ChunkPos.ofBlock(at.x(), at.z());
        Region r = ownedRegion(new BlockPos(cp.x() << 4, 0, cp.z() << 4), "spawnArrowNow");
        if (r == null || !r.chunkLoaded(cp)) throw new IllegalStateException("the chunk is not loaded: " + cp);
        var level = r.level();
        var tag = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        tag.putString("id", type);
        var e = org.domi.furnace.server.entity.Entities.load(level, tag);
        if (!(e instanceof org.domi.furnace.server.entity.AbstractArrow p)) throw new IllegalArgumentException("not an arrow type: " + type);
        p.moveTo(at.x(), at.y(), at.z(), at.yaw(), at.pitch());
        p.shoot(dx, dy, dz, speed, spread);
        level.addFreshEntity(p);   // Paper 는 결과를 보지 않고 만든 화살을 돌려준다
        return EntityHandle.of(host, p);
    }

    @Override
    public Location findLightningNow(Location at, boolean target) {
        ChunkPos cp = ChunkPos.ofBlock(at.x(), at.z());
        Region r = ownedRegion(new BlockPos(cp.x() << 4, 0, cp.z() << 4), "findLightningNow");
        if (r == null || !r.chunkLoaded(cp)) throw new IllegalStateException("the chunk is not loaded: " + cp);
        var level = r.level();
        var pos = new org.domi.furnace.server.block.Pos((int) Math.floor(at.x()), (int) Math.floor(at.y()), (int) Math.floor(at.z()));
        var found = target ? level.findLightningTargetAround(pos, true) : level.findLightningRod(pos);
        return found == null ? null : new Location(at.world(), found.x(), found.y(), found.z());
    }

    @Override
    public boolean isChunkForced(int chunkX, int chunkZ) { return world.forcedChunks().contains(chunkX, chunkZ); }

    @Override
    public boolean setChunkForced(int chunkX, int chunkZ, boolean forced) { return world.setChunkForced(chunkX, chunkZ, forced); }

    @Override
    public long[] forcedChunkKeys() { return world.forcedChunks().sortedKeys(); }

    @Override
    public Entity spawnFallingBlockNow(Location at, org.domi.furnace.api.world.BlockData data) {
        java.util.Objects.requireNonNull(at, "Location cannot be null");
        java.util.Objects.requireNonNull(data, "BlockData cannot be null");
        if (!at.world().equals(world.dimension())) throw new IllegalArgumentException("position in another dimension: " + at.world());
        ChunkPos cp = ChunkPos.ofBlock(at.x(), at.z());
        Region r = ownedRegion(new BlockPos(cp.x() << 4, 0, cp.z() << 4), "spawnFallingBlockNow");
        if (r == null || !r.chunkLoaded(cp)) throw new IllegalStateException("the chunk is not loaded: " + cp);
        var level = r.level();
        var e = org.domi.furnace.server.entity.FallingBlockEntity.forApi(level, at.x(), at.y(), at.z(), ApiConvert.stateId(data, world.blockRegistry()));
        level.addFreshEntityWithPassengers(e.spawnReason("CUSTOM"));   // Paper 는 스폰 이벤트가 취소돼도 만든 엔티티를 돌려준다
        return EntityHandle.of(host, e);
    }

    private String spawnableId(String type, Location at) {
        String id = type.indexOf(':') < 0 ? "minecraft:" + type : type;
        if (!org.domi.furnace.server.command.arguments.EntityTypes.isKnown(id) || id.equals("minecraft:player") || id.equals("minecraft:fishing_bobber")) {
            throw new IllegalArgumentException("entity type that cannot be spawned: " + type);
        }
        if (!at.world().equals(world.dimension())) throw new IllegalArgumentException("position in another dimension: " + at.world());
        if (!Double.isFinite(at.x()) || !Double.isFinite(at.y()) || !Double.isFinite(at.z()) || Math.abs(at.x()) >= 3.0E7 || Math.abs(at.z()) >= 3.0E7) {
            throw new IllegalArgumentException("invalid position: " + at);
        }
        return id;
    }

    @Override
    public Entity spawnEntityNow(String type, Location at) {
        String id = spawnableId(type, at);
        ChunkPos cp = ChunkPos.ofBlock(at.x(), at.z());
        Region r = ownedRegion(new BlockPos(cp.x() << 4, 0, cp.z() << 4), "spawnEntityNow");
        if (r == null) throw new IllegalStateException("the chunk is not loaded: " + cp);
        return spawnOn(r, cp, id, at, "CUSTOM", true);
    }

    @Override
    public Entity spawnEntityNow(String type, Location at, String reason, boolean randomizeData) {
        String id = spawnableId(type, at);
        ChunkPos cp = ChunkPos.ofBlock(at.x(), at.z());
        Region r = ownedRegion(new BlockPos(cp.x() << 4, 0, cp.z() << 4), "spawnEntityNow");
        if (r == null) throw new IllegalStateException("the chunk is not loaded: " + cp);
        return spawnOn(r, cp, id, at, reason, randomizeData);
    }

    /** 월드에 넣기 전 손질: Paper 처럼 그동안 isValid 는 거짓이고 isDead 도 거짓이다. */
    private static void setup(org.domi.furnace.server.entity.Entity e, Entity api, java.util.function.Consumer<Entity> beforeAdd) {
        if (beforeAdd == null) return;
        e.spawnPending = true;
        try {
            beforeAdd.accept(api);
        } finally {
            e.spawnPending = false;
        }
    }

    @Override
    public Entity shootFromDispenserNow(BlockPos at, String item, double[] velocity, java.util.function.Consumer<Entity> beforeAdd) {
        Region r = loadedOwnedRegion(at, "shootFromDispenserNow(" + at + ")");
        if (r == null) throw new IllegalStateException("the chunk is not loaded: " + at);
        var level = r.level();
        var p = new org.domi.furnace.server.block.Pos(at.x(), at.y(), at.z());
        if (!(level.getBlockEntity(p) instanceof org.domi.furnace.server.block.entity.DispenserBlockEntity be)) {
            throw new IllegalArgumentException("Block is no longer dispenser");
        }
        var stack = ApiConvert.item(new org.domi.furnace.api.item.ItemStack(item, 1), world.itemRegistry());
        var source = new org.domi.furnace.server.block.dispenser.BlockSource(level, p, level.getBlockState(p), be, -1);
        var proj = org.domi.furnace.server.block.dispenser.DispenseBehaviors.aimedProjectile(source, level, stack);
        if (proj == null) throw new IllegalArgumentException("not a projectile item: " + item);
        if (velocity != null) proj.setDeltaMovement(velocity[0], velocity[1], velocity[2]);
        Entity out = EntityHandle.of(host, proj);
        setup(proj, out, beforeAdd);
        level.addFreshEntity(proj);
        return out;
    }

    @Override
    public Entity launchProjectileNow(Entity shooter, String kind, double[] velocity, java.util.function.Consumer<Entity> beforeAdd) {
        var at = shooter.location();
        Region r = loadedOwnedRegion(new BlockPos((int) Math.floor(at.x()), (int) Math.floor(at.y()), (int) Math.floor(at.z())), "launchProjectileNow");
        if (r == null) throw new IllegalStateException("the chunk is not loaded: " + at);
        var level = r.level();
        var internal = (org.domi.furnace.server.entity.Targetable) host.internals().entityNow(shooter, Object.class);
        var proj = org.domi.furnace.server.entity.ProjectileLaunching.create(level, internal, kind);
        if (proj == null) return null;
        if (velocity != null) {
            proj.setDeltaMovement(velocity[0], velocity[1], velocity[2]);
            proj.hurtMarked = true;
        }
        Entity out = EntityHandle.of(host, proj);
        setup(proj, out, beforeAdd);
        if (!level.addFreshEntity(proj)) {   // Paper: 취소돼도 만든 투사체를 돌려주고, 그것은 지워진 상태다(값은 계속 읽고 쓴다)
            if (!proj.isRemoved()) proj.discard();
            proj.apiTasks().keep(proj);
        }
        return out;
    }

    @Override
    public Entity spawnWithSetupNow(String type, Location at, String reason, boolean randomizeData, java.util.function.Consumer<Entity> beforeAdd) {
        String id = spawnableId(type, at);
        ChunkPos cp = ChunkPos.ofBlock(at.x(), at.z());
        Region r = ownedRegion(new BlockPos(cp.x() << 4, 0, cp.z() << 4), "spawnWithSetupNow");
        if (r == null || !r.chunkLoaded(cp)) throw new IllegalStateException("the chunk is not loaded: " + cp);
        var level = r.level();
        var e = org.domi.furnace.server.entity.PaperSpawnEntities.create(level, id, at.x(), at.y(), at.z(), at.yaw(), at.pitch(), randomizeData);
        if (e == null) throw new IllegalArgumentException("entity type that cannot be created: " + id);
        if (randomizeData && e instanceof org.domi.furnace.server.entity.Mob mob) {
            if (mob instanceof org.domi.furnace.server.entity.Villager v) v.setFinalizeReason(org.domi.furnace.server.entity.spawn.SpawnReason.COMMAND);
            mob.finalizeSpawnGroup(level.random(), level.getCurrentDifficultyAt(mob.blockPosition()), null);
        }
        Entity out = EntityHandle.of(host, e);
        setup(e, out, beforeAdd);
        level.addFreshEntity(e.spawnReason(reason));   // Paper addEntityToWorld: 승객 없이 이 엔티티만, 결과는 보지 않는다
        return out;
    }

    @Override
    public org.domi.furnace.api.nbt.NbtCompound createEntityDataNow(String type, Location at, boolean randomizeData) {
        String id = spawnableId(type, at);
        ChunkPos cp = ChunkPos.ofBlock(at.x(), at.z());
        Region r = ownedRegion(new BlockPos(cp.x() << 4, 0, cp.z() << 4), "createEntityDataNow");
        if (r == null || !r.chunkLoaded(cp)) throw new IllegalStateException("the chunk is not loaded: " + cp);
        var e = org.domi.furnace.server.entity.PaperSpawnEntities.create(r.level(), id, at.x(), at.y(), at.z(), at.yaw(), at.pitch(), randomizeData);
        if (e == null) throw new IllegalArgumentException("entity type that cannot be created: " + id);
        var tag = e.saveWithoutId(new org.domi.furnace.server.net.io.nbt.NbtCompound());   // 저장하지 않는 종류(번개·끈 매듭)도 만들 수 있어 save 대신
        tag.putString("id", id);
        return ApiNbt.toApi(tag);
    }

    /** Paper CraftWorld#createExplosion: 원인 엔티티·플레이어를 서버 쪽으로 풀고 ServerLevel.explode 와 같이 폭발한다. 취소되지 않았으면 true. */
    @Override
    public boolean createExplosionNow(Entity source, double x, double y, double z, float power, boolean fire,
                                      org.domi.furnace.api.world.ExplosionInteraction interaction, boolean excludeSource) {
        ChunkPos cp = ChunkPos.ofBlock(x, z);
        Region r = ownedRegion(new BlockPos(cp.x() << 4, 0, cp.z() << 4), "createExplosionNow");
        if (r == null) throw new IllegalStateException("the chunk is not loaded: " + cp);
        var level = r.level();
        org.domi.furnace.server.entity.Entity srcEntity = null;
        org.domi.furnace.server.entity.Player srcPlayer = null;
        if (source != null) {
            Object internal = host.internalsQuiet().entityNow(source, Object.class);
            if (internal instanceof org.domi.furnace.server.entity.Player p) srcPlayer = p;
            else srcEntity = (org.domi.furnace.server.entity.Entity) internal;
        }
        var e = new org.domi.furnace.server.block.Explosion(level, srcEntity, x, y, z, power, fire, level.destroyType(interaction.name()))
                .excludeSourceFromDamage(excludeSource);
        if (srcPlayer != null) e.withSourcePlayer(srcPlayer);
        e.explode();
        e.finalizeExplosion(true);
        return !e.wasCanceled();
    }

    /** 공개 API 폭발: createExplosionNow 와 같은 길에 규칙(full 계산기 — 다리 NMS 폭발과 같은 자리)을 얹고 결과를 돌려준다. */
    @Override
    public org.domi.furnace.api.world.ExplosionOutcome explodeNow(org.domi.furnace.api.world.ExplosionSpec spec) {
        ChunkPos cp = ChunkPos.ofBlock(spec.x(), spec.z());
        Region r = ownedRegion(new BlockPos(cp.x() << 4, 0, cp.z() << 4), "explodeNow");
        if (r == null) throw new IllegalStateException("the chunk is not loaded: " + cp);
        var level = r.level();
        org.domi.furnace.server.entity.Entity srcEntity = null;
        org.domi.furnace.server.entity.Player srcPlayer = null;
        if (spec.source() != null) {
            Object internal = host.internalsQuiet().entityNow(spec.source(), Object.class);
            if (internal instanceof org.domi.furnace.server.entity.Player p) srcPlayer = p;
            else srcEntity = (org.domi.furnace.server.entity.Entity) internal;
        }
        var e = new org.domi.furnace.server.block.Explosion(level, srcEntity, spec.x(), spec.y(), spec.z(), spec.power(), spec.fire(),
                level.destroyType(spec.interaction().name())).excludeSourceFromDamage(spec.excludeSource());
        if (srcPlayer != null) e.withSourcePlayer(srcPlayer);
        if (spec.rules() != null) e.withCalculator(ExplosionRulesCalculator.of(host, spec.rules()));
        e.explode();
        e.finalizeExplosion(true);
        List<BlockPos> blown = new ArrayList<>(e.toBlow().size());
        for (var p : e.toBlow()) blown.add(new BlockPos(p.x(), p.y(), p.z()));
        var hit = new java.util.LinkedHashMap<org.domi.furnace.api.entity.Player, org.domi.furnace.api.math.Vector3d>();
        e.hitPlayers().forEach((p, v) -> hit.put(host.player(p), new org.domi.furnace.api.math.Vector3d(v[0], v[1], v[2])));
        return new org.domi.furnace.api.world.ExplosionOutcome(e.wasCanceled(), List.copyOf(blown), java.util.Collections.unmodifiableMap(hit));
    }

    /** 소유 스레드에서: 구 안의 엔티티와 플레이어. */
    private List<Entity> nearbyOn(Region r, Location center, double radius) {
        double r2 = radius * radius;
        List<Entity> out = new ArrayList<>();
        var box = new org.domi.furnace.server.entity.AABB(center.x() - radius, center.y() - radius, center.z() - radius,
                center.x() + radius, center.y() + radius, center.z() + radius);
        for (var e : r.level().getEntities(null, box, null)) {
            if (e.isRemoved()) continue;
            double dx = e.x() - center.x(), dy = e.y() - center.y(), dz = e.z() - center.z();
            if (dx * dx + dy * dy + dz * dz <= r2) out.add(EntityHandle.of(host, e));
        }
        for (var p : r.players().values()) {
            if (p.isDisconnected()) continue;
            double dx = p.x() - center.x(), dy = p.y() - center.y(), dz = p.z() - center.z();
            if (dx * dx + dy * dy + dz * dz <= r2) out.add(host.player(p));
        }
        return out;
    }

    @Override
    public List<Entity> nearbyEntitiesNow(Location center, double radius) {
        if (!(radius >= 0 && radius <= 128)) throw new IllegalArgumentException("radius must be 0..128: " + radius);
        if (!center.world().equals(world.dimension())) return List.of();
        ChunkPos cp = ChunkPos.ofBlock(center.x(), center.z());
        Region r = ownedRegion(new BlockPos(cp.x() << 4, 0, cp.z() << 4), "nearbyEntitiesNow");
        if (r == null || !r.chunkLoaded(cp)) return List.of();
        return nearbyOn(r, center, radius);
    }

    /**
     * 상자를 읽을 수 있는 region 들. region 스레드와 전역 스레드의 빌림 구간: 상자와 겹치는 region 을 모두 빌려 합친다(Paper 처럼 상자 안 엔티티가 다 보인다 —
     * 남의 region 은 그 틱이 끝나기를 기다려 빌린다, RegionBorrow). 못 빌린 region(한도 초과 등)은 빠진다. 그 밖의 스레드는 ThreadOwnershipException.
     */
    private List<Region> regionsForBox(org.domi.furnace.api.world.Aabb box, String what) {
        var rz = world.regionizer();
        List<Region> regions;
        if (org.domi.furnace.server.world.RegionBorrow.active() || rz.ownedByCurrentThread() != null) {
            regions = new ArrayList<>();
            for (Region r : rz.ownersOverlapping((int) Math.floor(box.minX()) >> 4, (int) Math.floor(box.maxX()) >> 4,
                    (int) Math.floor(box.minZ()) >> 4, (int) Math.floor(box.maxZ()) >> 4)) {
                if (org.domi.furnace.server.world.RegionBorrow.claim(() -> org.domi.furnace.server.world.Regionizer.live(r))) {
                    Region now = org.domi.furnace.server.world.Regionizer.live(r);
                    if (now != null && !regions.contains(now)) regions.add(now);
                }
            }
        } else {
            throw new ThreadOwnershipException(what + " can only be called on a region thread (current thread: " + Thread.currentThread().getName() + ") - use the Async variant");
        }
        return regions;
    }

    /** 서버 엔티티·플레이어 → 플러그인 손잡이(ChunkInternals 충돌 다리용). */
    Entity apiEntity(Object o) {
        return o instanceof org.domi.furnace.server.entity.Player p ? host.player(p) : EntityHandle.of(host, (org.domi.furnace.server.entity.Entity) o);
    }

    /** Paper LivingEntity.getTargetEntity(int) 패치 그대로: 시선 상자 안 후보를 AABB.clip 으로 훑어 가장 가까운(같으면 먼저 나온) 것. */
    @Override
    public java.util.Optional<org.domi.furnace.api.world.EntityRayHit> targetEntityNow(Entity viewer, int maxDistance) {
        if (maxDistance < 1 || maxDistance > 120) throw new IllegalArgumentException("maxDistance must be between 1-120");
        Object internal = host.internalsQuiet().entityNow(viewer, Object.class);
        if (!(internal instanceof org.domi.furnace.server.entity.Targetable self)) return java.util.Optional.empty();
        double[] dir;
        if (internal instanceof org.domi.furnace.server.entity.Player p) dir = org.domi.furnace.server.block.Clip.viewVector(p.pitch(), p.yaw());
        else {
            var v = ((org.domi.furnace.server.entity.Entity) internal).getViewVector(1.0F);
            dir = new double[] {v.x(), v.y(), v.z()};
        }
        double sx = self.x(), sy = self.eyeY(), sz = self.z();
        double ex = sx + dir[0] * maxDistance, ey = sy + dir[1] * maxDistance, ez = sz + dir[2] * maxDistance;
        var box = self.boundingBox().expandTowards(dir[0] * maxDistance, dir[1] * maxDistance, dir[2] * maxDistance).inflate(1.0, 1.0, 1.0);
        // entitiesInBoxNow 와 같은 길: 상자와 겹치는 region 들(이 스레드가 볼 수 있는 것)의 엔티티와 플레이어
        List<Region> regions = regionsForBox(new org.domi.furnace.api.world.Aabb(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()), "targetEntityNow");
        double best = 0.0;
        Object hitObj = null;
        double hx = 0, hy = 0, hz = 0;
        java.util.List<Object> candidates = new ArrayList<>();
        for (Region r : regions) {
            if (r.level() == null) continue;
            for (var e : r.level().getEntities(null, box, null)) {
                if (e != internal && !e.isRemoved() && !e.isSpectator() && e.isPickable()) candidates.add(e);
            }
            for (var p : r.players().values()) {
                if (p != internal && !p.isDisconnected() && !p.isSpectator() && p.isPickable() && p.boundingBox().intersects(box)) candidates.add(p);
            }
        }
        for (Object c : candidates) {
            var cbb = c instanceof org.domi.furnace.server.entity.Player pl ? pl.boundingBox() : ((org.domi.furnace.server.entity.Entity) c).boundingBox();
            double inflation = c instanceof org.domi.furnace.server.entity.Entity ce ? ce.getPickRadius() : 0.0;
            double[] hit = cbb.inflate(inflation, inflation, inflation).clip(sx, sy, sz, ex, ey, ez);
            if (hit == null) continue;
            double d = (hit[0] - sx) * (hit[0] - sx) + (hit[1] - sy) * (hit[1] - sy) + (hit[2] - sz) * (hit[2] - sz);
            if (d < best || best == 0.0) {
                hitObj = c;
                best = d;
                hx = hit[0];
                hy = hit[1];
                hz = hit[2];
            }
        }
        if (hitObj == null) return java.util.Optional.empty();
        Entity api = hitObj instanceof org.domi.furnace.server.entity.Player p ? host.player(p) : EntityHandle.of(host, (org.domi.furnace.server.entity.Entity) hitObj);
        return java.util.Optional.of(new org.domi.furnace.api.world.EntityRayHit(api, hx, hy, hz));
    }

    @Override
    public List<Entity> entitiesInBoxNow(org.domi.furnace.api.world.Aabb box) {
        if (!Double.isFinite(box.minX() + box.minY() + box.minZ() + box.maxX() + box.maxY() + box.maxZ())) return List.of();
        List<Region> regions = regionsForBox(box, "entitiesInBoxNow");
        var bb = ApiBoxes.of(box);
        List<Entity> out = new ArrayList<>();
        for (Region r : regions) {
            if (r.level() == null) continue;
            for (var e : r.level().getEntities(null, bb, null)) {
                if (!e.isRemoved()) out.add(EntityHandle.of(host, e));
            }
            for (var p : r.players().values()) {
                if (!p.isDisconnected() && p.boundingBox().intersects(bb)) out.add(host.player(p));
            }
        }
        return out;
    }

    @Override
    public java.util.Optional<org.domi.furnace.api.world.BlockHit> rayTraceBlocksNow(double fx, double fy, double fz, double tx, double ty, double tz,
            org.domi.furnace.api.world.FluidPick fluid, boolean ignorePassable, java.util.function.Predicate<BlockPos> canCollide) {
        ChunkPos cp = ChunkPos.ofBlock(fx, fz);
        Region r = ownedRegion(new BlockPos(cp.x() << 4, 0, cp.z() << 4), "rayTraceBlocksNow");
        if (r == null || !Double.isFinite(fx + fy + fz + tx + ty + tz)) return java.util.Optional.empty();
        var mode = switch (fluid) {
            case NONE -> org.domi.furnace.server.block.Clip.FluidMode.NONE;
            case SOURCE_ONLY -> org.domi.furnace.server.block.Clip.FluidMode.SOURCE_ONLY;
            case ANY -> org.domi.furnace.server.block.Clip.FluidMode.ANY;
        };
        java.util.function.Predicate<org.domi.furnace.server.block.Pos> pass = canCollide == null ? null : p -> canCollide.test(new BlockPos(p.x(), p.y(), p.z()));
        var hit = org.domi.furnace.server.block.Clip.clipApi(r.level(), fx, fy, fz, tx, ty, tz, mode, ignorePassable, pass);
        if (hit.miss()) return java.util.Optional.empty();
        return java.util.Optional.of(new org.domi.furnace.api.world.BlockHit(new BlockPos(hit.pos().x(), hit.pos().y(), hit.pos().z()),
                org.domi.furnace.api.world.Direction.values()[hit.face()], hit.x(), hit.y(), hit.z(), hit.inside()));
    }

    @Override
    public java.util.Optional<org.domi.furnace.api.world.BlockHit> rayTraceBlockNow(BlockPos pos, double fx, double fy, double fz, double tx, double ty, double tz,
            org.domi.furnace.api.world.FluidPick fluid) {
        var level = loadedLevel(pos, "rayTraceBlockNow");
        var mode = switch (fluid) {
            case NONE -> org.domi.furnace.server.block.Clip.FluidMode.NONE;
            case SOURCE_ONLY -> org.domi.furnace.server.block.Clip.FluidMode.SOURCE_ONLY;
            case ANY -> org.domi.furnace.server.block.Clip.FluidMode.ANY;
        };
        var hit = org.domi.furnace.server.block.Clip.clipAt(level, new Pos(pos.x(), pos.y(), pos.z()), fx, fy, fz, tx, ty, tz, mode);
        if (hit == null || hit.miss()) return java.util.Optional.empty();
        return java.util.Optional.of(new org.domi.furnace.api.world.BlockHit(new BlockPos(hit.pos().x(), hit.pos().y(), hit.pos().z()),
                org.domi.furnace.api.world.Direction.values()[hit.face()], hit.x(), hit.y(), hit.z(), hit.inside()));
    }

    @Override
    public CompletableFuture<List<Entity>> nearbyEntities(Location center, double radius) {
        if (!(radius >= 0 && radius <= 128)) return RegionFuture.wrap(CompletableFuture.failedFuture(new IllegalArgumentException("radius must be 0..128: " + radius)));
        if (!center.world().equals(world.dimension())) return RegionFuture.wrap(CompletableFuture.completedFuture(List.of()));
        ChunkPos cp = ChunkPos.ofBlock(center.x(), center.z());
        double r2 = radius * radius;
        CompletableFuture<List<Entity>> f = world.submitAtOwnedChunk(cp, r -> nearbyOn(r, center, radius));
        return RegionFuture.wrap(f != null ? f : CompletableFuture.completedFuture(List.of()));
    }

    // ------------------------------------------------------------------ id 로 찾기

    /** 이 월드에 접속해 있는 그 id 의 플레이어(플레이어는 엔티티 색인에 없다). */
    private Entity playerById(int id) {
        for (var p : host.core().players()) {
            if (p.entityId() == id && !p.isDisconnected() && world.dimension().equals(p.dimension())) return host.player(p);
        }
        return null;
    }

    @Override
    public Optional<java.util.UUID> entityUuidById(int entityId) {
        var e = world.entityIndex().get(entityId);
        if (e != null && !e.isRemoved()) return Optional.of(e.uuid());   // uuid 는 바뀌지 않는다(어느 스레드나 안전)
        Entity p = playerById(entityId);
        return p == null ? Optional.empty() : Optional.of(p.uniqueId());
    }

    @Override
    public Optional<Entity> entityByIdNow(int entityId) {
        var e = world.entityIndex().get(entityId);
        if (e == null || e.isRemoved()) return Optional.ofNullable(playerById(entityId));
        // 엔티티를 가진 region 스레드(빌림 구간이면 빌려서)에서만 — 아니면 낡은 값을 읽지 않고 소유 스레드가 아니라고 답한다.
        // region 사이를 넘어가는 중(옛 저장소에서 빠졌고 새 쪽이 아직 받기 전)에는 level 이 옛 쪽이라도 저장소 소속을 본다.
        boolean owned = (org.domi.furnace.server.world.RegionBorrow.claimEntity(e) || (e.level() != null && e.level().isOwnerThread()))
                && e.level() != null && e.level().entities().contains(e);
        if (!owned) {
            throw new ThreadOwnershipException("entityByIdNow can only be called on the region thread that owns that entity (current thread: "
                    + Thread.currentThread().getName() + ") - use entityById");
        }
        return e.isRemoved() ? Optional.empty() : Optional.of(EntityHandle.of(host, e));
    }

    @Override
    public CompletableFuture<Optional<Entity>> entityById(int entityId) {
        return RegionFuture.wrap(entityByIdAttempt(entityId, 0));
    }

    /**
     * 색인에서 찾은 엔티티를 가진 region 에서 읽는다. 청크 경계를 넘은 틱에는 엔티티가 새 청크 쪽에 가 있어도 옛 region 저장소에서 아직
     * 안 빠졌다(틱 끝 handOffEntities) — 새 칸의 주인에 없으면 지난 틱 칸(xo, zo)의 주인에서 한 번 더 찾고, 그래도 없으면(그 사이 옮겨 갔으면) 몇 번 다시 찾는다.
     */
    private CompletableFuture<Optional<Entity>> entityByIdAttempt(int id, int attempt) {
        var e = world.entityIndex().get(id);
        if (e == null || e.isRemoved()) return CompletableFuture.completedFuture(Optional.ofNullable(playerById(id)));
        ChunkPos now = ChunkPos.ofBlock(e.x(), e.z());
        ChunkPos before = ChunkPos.ofBlock(e.xo, e.zo);
        CompletableFuture<Optional<Entity>> f = lookupAt(now, id);
        if (f != null && !before.equals(now)) {
            f = f.thenCompose(found -> {
                if (found != null) return CompletableFuture.completedFuture(found);
                CompletableFuture<Optional<Entity>> g = lookupAt(before, id);
                return g != null ? g : CompletableFuture.<Optional<Entity>>completedFuture(null);
            });
        }
        if (f == null) {
            if (attempt >= MAX_LOOKUP_ATTEMPTS) return CompletableFuture.completedFuture(Optional.empty());
            return entityByIdAttempt(id, attempt + 1);
        }
        return f.thenCompose(found -> {
            if (found != null) return CompletableFuture.completedFuture(found);
            if (attempt >= MAX_LOOKUP_ATTEMPTS) return CompletableFuture.completedFuture(Optional.<Entity>empty());
            return entityByIdAttempt(id, attempt + 1);
        });
    }

    /** 그 청크의 주인 region 에서 id 의 엔티티를 읽는다. 저장소에 없으면 null 로 완료, 그 청크에 주인이 없으면 null(future 없음). */
    private CompletableFuture<Optional<Entity>> lookupAt(ChunkPos cp, int id) {
        return world.submitAtOwnedChunk(cp, r -> {
            var cur = r.level().entities().get(id);
            if (cur == null) return null;
            return cur.isRemoved() ? Optional.<Entity>empty() : Optional.<Entity>of(EntityHandle.of(host, cur));
        });
    }

    private static final int MAX_LOOKUP_ATTEMPTS = 3;

    // ------------------------------------------------------------------ UUID 로 찾기(T-040b)

    /** 이 월드에 접속해 있는 그 UUID 의 플레이어. */
    private Entity playerByUuid(java.util.UUID uuid) {
        for (var p : host.core().players()) {
            if (uuid.equals(p.uuid()) && !p.isDisconnected() && world.dimension().equals(p.dimension())) return host.player(p);
        }
        return null;
    }

    @Override
    public java.util.OptionalInt entityIdByUuid(java.util.UUID uuid) {
        java.util.Objects.requireNonNull(uuid, "uuid");
        var e = world.entityUuidIndex().get(uuid);
        // id 색인 확인: UUID 는 스폰 이벤트 전에 잡히지만 엔티티는 이벤트가 끝나야 레벨에 들어간다(Paper 는 처리기 안에서 못 찾는다)
        if (e != null && !e.isRemoved() && world.entityIndex().get(e.id()) == e) return java.util.OptionalInt.of(e.id());   // id 는 바뀌지 않는다(어느 스레드나 안전)
        Entity p = playerByUuid(uuid);
        return p == null ? java.util.OptionalInt.empty() : java.util.OptionalInt.of(p.entityId());
    }

    @Override
    public Optional<Entity> entityByUuidNow(java.util.UUID uuid) {
        java.util.Objects.requireNonNull(uuid, "uuid");
        var e = world.entityUuidIndex().get(uuid);
        if (e == null || e.isRemoved()) return Optional.ofNullable(playerByUuid(uuid));
        return entityByIdNow(e.id());   // 같은 소유 검사(빌림 구간 포함)·저장소 소속 검사
    }

    @Override
    public CompletableFuture<Optional<Entity>> entityByUuid(java.util.UUID uuid) {
        java.util.Objects.requireNonNull(uuid, "uuid");
        var e = world.entityUuidIndex().get(uuid);
        if (e == null || e.isRemoved()) return RegionFuture.wrap(CompletableFuture.completedFuture(Optional.ofNullable(playerByUuid(uuid))));
        return entityById(e.id());
    }

    // ------------------------------------------------------------------ 블록 칸

    @Override
    public CompletableFuture<Optional<Inventory>> inventoryAt(BlockPos pos) {
        ChunkPos cp = new ChunkPos(pos.chunkX(), pos.chunkZ());
        CompletableFuture<Optional<Inventory>> f = world.submitAtOwnedChunk(cp, r -> inventoryOn(r, pos));
        return RegionFuture.wrap(f != null ? f : CompletableFuture.completedFuture(Optional.empty()));
    }

    @Override
    public Optional<Inventory> inventoryAtNow(BlockPos pos) {
        Region r = loadedOwnedRegion(pos, "inventoryAtNow(" + pos + ")");
        return r == null ? Optional.empty() : inventoryOn(r, pos);
    }

    private Optional<Inventory> inventoryOn(Region r, BlockPos pos) {
        if (!inHeight(pos.y())) return Optional.empty();
        var col = r.ownedColumn(new ChunkPos(pos.chunkX(), pos.chunkZ()));
        var any = col == null ? null : col.blockEntityAt(pos.x(), pos.y(), pos.z());
        if (any instanceof org.domi.furnace.server.block.entity.JukeboxBlockEntity jb) {   // 바닐라 ContainerSingleItem: 칸 1개(Bukkit JukeboxInventory)
            return Optional.<Inventory>of(new OwnedInventory(host, jb.type(), 1, blockRunner(pos, jb)));
        }
        if (any instanceof org.domi.furnace.server.block.entity.LecternBlockEntity lb) {   // CraftBukkit LecternInventory: 칸 1개(책)
            return Optional.<Inventory>of(new OwnedInventory(host, lb.type(), 1, blockRunner(pos, lb)));
        }
        if (!(any instanceof org.domi.furnace.server.block.entity.ContainerBlockEntity be)
                || be instanceof org.domi.furnace.server.block.entity.CampfireBlockEntity) {   // 모닥불은 Bukkit 에서도 Inventory 가 아니다
            return Optional.empty();
        }
        return Optional.<Inventory>of(new OwnedInventory(host, be.type(), be.size(), blockRunner(pos, be)));
    }

    /** 그 칸의 region 에서 처음 찾은 그 블록 엔티티가 아직 있으면 메뉴 문맥(MenuBlockContext) 안에서 op 를 돌린다 — 바뀐 칸은 저장 표시·비교기 갱신까지 메뉴 클릭과 같다. */
    private OwnedInventory.Runner blockRunner(BlockPos pos, org.domi.furnace.server.block.entity.BlockEntity original) {
        ChunkPos cp = new ChunkPos(pos.chunkX(), pos.chunkZ());
        return new OwnedInventory.Runner() {
            @Override
            public <T> CompletableFuture<T> run(java.util.function.Function<OwnedInventory.Slots, T> op) {
                // 그 칸을 가진 region 스레드면 곧바로(Bukkit 블록 인벤토리처럼 동기로 읽고 쓰는 호출자용) — 결과는 끝난 Future
                if (world.ownsChunkOnCurrentThread(cp.x(), cp.z())) {
                    Region here = world.regionizer().ownerOf(cp.x(), cp.z());
                    if (here == null) return CompletableFuture.failedFuture(new IllegalStateException("the chunk is not loaded: " + cp));
                    try {
                        return CompletableFuture.completedFuture(applyOn(here, op));
                    } catch (RuntimeException e) {
                        return CompletableFuture.failedFuture(e);
                    }
                }
                CompletableFuture<T> f = world.submitAtOwnedChunk(cp, r -> applyOn(r, op));
                return f != null ? f : CompletableFuture.failedFuture(new IllegalStateException("the chunk is not loaded: " + cp));
            }

            private <T> T applyOn(Region r, java.util.function.Function<OwnedInventory.Slots, T> op) {
                {
                    var col = r.ownedColumn(cp);
                    if (col == null || col.blockEntityAt(pos.x(), pos.y(), pos.z()) != original) throw new IllegalStateException("the container at that cell is gone: " + pos);
                    // 바닐라 RandomizableContainerBlockEntity: 칸을 읽거나 쓰기 전에 열지 않은 전리품 표를 먼저 푼다(unpackLootTable(null))
                    if (original instanceof org.domi.furnace.server.block.entity.JukeboxBlockEntity jb) {
                        // 한 칸 음반 — 넣고 빼면 재생 시작·정지와 has_record 상태까지 바닐라 setTheItem 대로
                        Object[] o = new Object[1];
                        o[0] = op.apply(new OwnedInventory.Slots() {
                            public int size() { return 1; }

                            public org.domi.furnace.server.entity.ItemStack get(int slot) { return jb.theItem(); }

                            public void set(int slot, org.domi.furnace.server.entity.ItemStack s) { jb.setItem(0, s, r.level()); }
                        });
                        @SuppressWarnings("unchecked") T t = (T) o[0];
                        return t;
                    }
                    if (original instanceof org.domi.furnace.server.block.entity.LecternBlockEntity lb) {
                        // CraftBukkit LecternInventory.setItem: 칸 0 이면 setBook(책) 뒤 레벨이 있으면 resetBookState(has_book = 책 있음)
                        Object[] o = new Object[1];
                        o[0] = op.apply(new OwnedInventory.Slots() {
                            public int size() { return 1; }

                            public org.domi.furnace.server.entity.ItemStack get(int slot) { return slot == 0 ? lb.book() : org.domi.furnace.server.entity.ItemStack.EMPTY; }

                            public void set(int slot, org.domi.furnace.server.entity.ItemStack s) {
                                if (slot != 0) return;
                                lb.setBook(s == null ? org.domi.furnace.server.entity.ItemStack.EMPTY : s, r.level());
                                org.domi.furnace.server.block.types.LecternBlock.resetBookState(null, r.level(), lb.pos(), r.level().getBlockState(lb.pos()), lb.hasBook());
                            }
                        });
                        @SuppressWarnings("unchecked") T t = (T) o[0];
                        return t;
                    }
                    if (original instanceof org.domi.furnace.server.block.entity.ChiseledBookShelfBlockEntity bs) {
                        // Paper setItem: 책과 빈 스택만 들어가고(그 밖은 무시), 블록 상태(책 보임)·비교기 알림은 updateState 가
                        Object[] o = new Object[1];
                        o[0] = op.apply(new OwnedInventory.Slots() {
                            public int size() { return 6; }

                            public org.domi.furnace.server.entity.ItemStack get(int slot) { return bs.getItem(slot); }

                            public void set(int slot, org.domi.furnace.server.entity.ItemStack s) { bs.setItem(slot, s == null ? org.domi.furnace.server.entity.ItemStack.EMPTY : s, r.level()); }
                        });
                        @SuppressWarnings("unchecked") T t = (T) o[0];
                        return t;
                    }
                    var cbe = (org.domi.furnace.server.block.entity.ContainerBlockEntity) original;
                    if (cbe.lootTable != null) {
                        core().unpackLoot(world, cbe, null);
                        r.markBlockEntityChanged(cbe);
                    }
                    var c = new org.domi.furnace.server.world.BlockEntityContainer(cbe);
                    Object[] out = new Object[1];
                    org.domi.furnace.server.world.MenuBlockContext.runIn(r, () -> out[0] = op.apply(new OwnedInventory.Slots() {
                        public int size() { return c.size(); }

                        public org.domi.furnace.server.entity.ItemStack get(int slot) { return c.get(slot); }

                        public void set(int slot, org.domi.furnace.server.entity.ItemStack s) { c.set(slot, s); }
                    }));
                    @SuppressWarnings("unchecked") T t = (T) out[0];
                    return t;
                }
            }
        };
    }

    // ------------------------------------------------------------------ 스폰 정책·엔티티 수

    @Override
    public org.domi.furnace.api.world.SpawnPolicy spawnPolicy() { return spawnPolicy; }

    @Override
    public float rainStrength() { return world.levelServices().rainLevel(); }

    @Override
    public float thunderStrength() { return world.levelServices().thunderLevel(); }

    @Override
    public boolean isPvp() { return world.levelServices().pvp(); }

    @Override
    public void setPvp(boolean on) { world.toggles().setPvp(on); }

    private static org.domi.furnace.server.entity.spawn.MobCategory spawning(org.domi.furnace.api.worldgen.SpawnCategory c) {
        var m = org.domi.furnace.server.entity.spawn.MobCategory.byKey(c.key());
        if (m == null || m == org.domi.furnace.server.entity.spawn.MobCategory.MISC) throw new IllegalArgumentException("SpawnCategory." + c + " are not supported");
        return m;
    }

    @Override
    public long spawnIntervalTicks(org.domi.furnace.api.worldgen.SpawnCategory category) {
        var m = spawning(category);
        long v = world.toggles().spawnInterval(m);
        return v != org.domi.furnace.server.world.WorldToggles.UNSET ? v : (m.isPersistent() ? 400L : 1L);
    }

    @Override
    public void setSpawnIntervalTicks(org.domi.furnace.api.worldgen.SpawnCategory category, long ticks) {
        world.toggles().spawnInterval(spawning(category), ticks);
    }

    @Override
    public void resetSpawnIntervalTicks(org.domi.furnace.api.worldgen.SpawnCategory category) { world.toggles().spawnInterval(spawning(category), org.domi.furnace.server.world.WorldToggles.UNSET); }

    @Override
    public boolean isVoidDamageEnabled() { return world.toggles().voidEnabled(); }

    @Override
    public void setVoidDamageEnabled(boolean on) { world.toggles().voidEnabled(on); }

    @Override
    public float voidDamageAmount() { return world.toggles().voidAmount(); }

    @Override
    public void setVoidDamageAmount(float amount) { world.toggles().voidAmount(amount); }

    @Override
    public double voidDamageMinBuildHeightOffset() { return world.toggles().voidOffset(); }

    @Override
    public void setVoidDamageMinBuildHeightOffset(double offset) { world.toggles().voidOffset(offset); }

    @Override
    public boolean allowsAnimalSpawns() { return world.levelServices().spawnAnimals(); }

    @Override
    public boolean allowsMonsterSpawns() { return world.levelServices().spawnMonsters(); }

    @Override
    public void setSpawnFlags(boolean monsters, boolean animals) { world.toggles().spawnSettings(monsters, animals); }

    @Override
    public CompletableFuture<org.domi.furnace.api.world.EntityCounts> entityCounts() {
        EntityTally total = new EntityTally();
        List<CompletableFuture<Void>> fs = world.forEachRegionOwnedNow(r -> {
            EntityTally local = new EntityTally();
            for (var e : r.level().entities().all()) if (!e.isRemoved()) local.add(e);
            for (var p : r.players().values()) if (!p.isDisconnected()) local.addPlayer();
            total.merge(local);
        });
        return RegionFuture.wrap(CompletableFuture.allOf(fs.toArray(new CompletableFuture[0])).thenApply(v -> total.build()));
    }

    @Override
    public CompletableFuture<int[]> blockEntityCounts() {
        int[] sum = new int[3];
        List<CompletableFuture<Void>> fs = world.forEachRegionOwnedNow(r -> {
            int[] st = r.tickingChunkStats();
            int tickers = r.level().tickerCount();
            synchronized (sum) { sum[0] += st[0]; sum[1] += st[1]; sum[2] += tickers; }
        });
        return RegionFuture.wrap(CompletableFuture.allOf(fs.toArray(new CompletableFuture[0])).thenApply(v -> { synchronized (sum) { return sum.clone(); } }));
    }

    @Override
    public CompletableFuture<Void> sendGameEvent(String eventKey, BlockPos pos, java.util.UUID source) {
        java.util.Objects.requireNonNull(eventKey, "eventKey");
        var ev = org.domi.furnace.server.world.gameevent.GameEvent.byName(eventKey.startsWith("minecraft:") ? eventKey.substring(10) : eventKey);
        if (ev == null) return CompletableFuture.failedFuture(new java.util.NoSuchElementException("No value present"));   // Paper: Optional.orElseThrow
        Object src = null;
        if (source != null) {
            src = world.entityUuidIndex().get(source);
            if (src == null) for (var p : host.core().players()) if (source.equals(p.uuid()) && !p.isDisconnected()) { src = p; break; }
        }
        final Object origin = src;
        return onBlock(pos, (r, p) -> {
            r.level().gameEvent(ev, new org.domi.furnace.server.entity.Vec3(p.x() + 0.5, p.y() + 0.5, p.z() + 0.5),
                    org.domi.furnace.server.world.gameevent.GameEventContext.of(origin));
            return (Void) null;
        }, (Void) null);
    }

    // ------------------------------------------------------------------ 마을·POI·습격

    /**
     * 그 칸 주인 region 에서 task 를 돌린다. 부른 스레드가 이미 주인이면(이벤트 처리기 등) 그 자리에서 돌려 끝난 Future 를 준다 — 줄에 세우면 부른 쪽이
     * 기다릴 수 없어(RegionFuture) Bukkit 의 바로 돌려주는 메서드(World#sendGameEvent·locateNearestRaid)가 예외가 된다.
     */
    private <T> CompletableFuture<T> onBlock(BlockPos pos, java.util.function.BiFunction<Region, Pos, T> task, T notLoaded) {
        ChunkPos cp = new ChunkPos(pos.chunkX(), pos.chunkZ());
        if (world.ownsChunkOnCurrentThread(cp.x(), cp.z())) {
            Region r = world.regionizer().ownerOf(cp.x(), cp.z());
            try {
                return RegionFuture.wrap(CompletableFuture.completedFuture(r != null && r.chunkLoaded(cp) ? task.apply(r, new Pos(pos.x(), pos.y(), pos.z())) : notLoaded));
            } catch (RuntimeException e) {
                return RegionFuture.wrap(CompletableFuture.failedFuture(e));
            }
        }
        CompletableFuture<T> f = world.submitAtOwnedChunk(cp, r -> r.chunkLoaded(cp) ? task.apply(r, new Pos(pos.x(), pos.y(), pos.z())) : notLoaded);
        return RegionFuture.wrap(f != null ? f : CompletableFuture.completedFuture(notLoaded));
    }

    @Override
    public CompletableFuture<Boolean> isVillage(BlockPos pos) {
        return onBlock(pos, (r, p) -> r.level().poiManager().isVillage(p), false);
    }

    @Override
    public CompletableFuture<Integer> sectionsToVillage(BlockPos pos) {
        return onBlock(pos, (r, p) -> r.level().poiManager().sectionsToVillage(p.x() >> 4, p.y() >> 4, p.z() >> 4),
                org.domi.furnace.server.world.poi.PoiManager.MAX_VILLAGE_DISTANCE + 1);
    }

    @Override
    public CompletableFuture<List<org.domi.furnace.api.world.PointOfInterest>> pointsOfInterest(BlockPos center, int radius,
            java.util.Set<String> types, org.domi.furnace.api.world.PoiOccupancy occupancy) {
        if (radius < 0 || radius > 128) return RegionFuture.wrap(CompletableFuture.failedFuture(new IllegalArgumentException("radius must be 0..128: " + radius)));
        java.util.Objects.requireNonNull(types, "types");
        java.util.Objects.requireNonNull(occupancy, "occupancy");
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (String t : types) keys.add(t.indexOf(':') < 0 ? "minecraft:" + t : t);
        var occ = org.domi.furnace.server.world.poi.PoiManager.Occupancy.valueOf(occupancy.name());
        return onBlock(center, (r, p) -> {
            var found = r.level().poiManager().findAllClosestFirstWithType(t -> keys.isEmpty() || keys.contains(t.name()), q -> true, p, radius, occ);
            List<org.domi.furnace.api.world.PointOfInterest> out = new ArrayList<>(found.size());
            for (var rec : found) {
                out.add(new org.domi.furnace.api.world.PointOfInterest(rec.type().name(), new BlockPos(rec.pos().x(), rec.pos().y(), rec.pos().z()),
                        rec.freeTickets(), rec.type().maxTickets()));
            }
            return out;
        }, List.of());
    }

    private org.domi.furnace.api.world.RaidInfo toApi(org.domi.furnace.server.world.raid.Raid r) { return raidInfo(world.dimension(), r); }

    /** 서버 습격의 공개 사본(호환 계층 Raids 보기·Raider.raid 가 쓴다). 습격을 든 region 스레드에서. */
    static org.domi.furnace.api.world.RaidInfo raidInfo(String dimension, org.domi.furnace.server.world.raid.Raid r) {
        var status = switch (r.status()) {
            case ONGOING -> org.domi.furnace.api.world.RaidStatus.ONGOING;
            case VICTORY -> org.domi.furnace.api.world.RaidStatus.VICTORY;
            case LOSS -> org.domi.furnace.api.world.RaidStatus.LOSS;
            case STOPPED -> org.domi.furnace.api.world.RaidStatus.STOPPED;
        };
        var c = r.center();
        return new org.domi.furnace.api.world.RaidInfo(r.id(), dimension, new BlockPos(c.x(), c.y(), c.z()), status, r.isStarted(), r.isActive(),
                r.badOmenLevel(), r.groupsSpawned(), r.numGroups() + (r.badOmenLevel() > 1 ? 1 : 0), r.getTotalRaidersAlive(),
                r.getHealthOfLivingRaiders(), r.raidCooldownTicks(), r.isBetweenWaves(), r.heroesOfTheVillage(), r.ticksActive(),
                r.raiders().stream().map(org.domi.furnace.server.entity.Entity::uuid).toList());
    }

    @Override
    public CompletableFuture<List<org.domi.furnace.api.world.RaidInfo>> raids() {
        List<org.domi.furnace.api.world.RaidInfo> all = java.util.Collections.synchronizedList(new ArrayList<>());
        List<CompletableFuture<Void>> fs = world.forEachRegionOwnedNow(r -> {
            for (var raid : r.level().raids().all().values()) if (raid.isActive() && !raid.isStopped()) all.add(toApi(raid));
        });
        return RegionFuture.wrap(CompletableFuture.allOf(fs.toArray(new CompletableFuture[0])).thenApply(v -> {
            List<org.domi.furnace.api.world.RaidInfo> out = new ArrayList<>(all);
            out.sort(java.util.Comparator.comparingInt(org.domi.furnace.api.world.RaidInfo::id));
            return out;
        }));
    }

    @Override
    public CompletableFuture<Optional<org.domi.furnace.api.world.RaidInfo>> raidAt(BlockPos pos) {
        return onBlock(pos, (r, p) -> {
            var raid = r.level().raids().getRaidAt(p);
            return raid == null ? Optional.<org.domi.furnace.api.world.RaidInfo>empty() : Optional.of(toApi(raid));
        }, Optional.empty());
    }

    @Override
    public CompletableFuture<List<org.domi.furnace.api.world.RaidInfo>> allRaids() {
        List<org.domi.furnace.api.world.RaidInfo> all = java.util.Collections.synchronizedList(new ArrayList<>());
        List<CompletableFuture<Void>> fs = world.forEachRegionOwnedNow(r -> {
            for (var raid : r.level().raids().all().values()) all.add(toApi(raid));
        });
        return RegionFuture.wrap(CompletableFuture.allOf(fs.toArray(new CompletableFuture[0])).thenApply(v -> {
            List<org.domi.furnace.api.world.RaidInfo> out = new ArrayList<>(all);
            out.sort(java.util.Comparator.comparingInt(org.domi.furnace.api.world.RaidInfo::id));
            return out;
        }));
    }

    @Override
    public CompletableFuture<Optional<org.domi.furnace.api.world.RaidInfo>> raidNear(BlockPos pos, int radius) {
        return onBlock(pos, (r, p) -> {
            var raid = r.level().raids().getNearbyRaid(p, radius * radius);
            return raid == null ? Optional.<org.domi.furnace.api.world.RaidInfo>empty() : Optional.of(toApi(raid));
        }, Optional.empty());
    }

    @Override
    public CompletableFuture<Boolean> stopRaid(int id) {
        java.util.concurrent.atomic.AtomicBoolean found = new java.util.concurrent.atomic.AtomicBoolean();
        List<CompletableFuture<Void>> fs = world.forEachRegionOwnedNow(r -> {
            var raid = r.level().raids().get(id);
            if (raid != null && !raid.isStopped()) {
                raid.stop();
                found.set(true);
            }
        });
        return RegionFuture.wrap(CompletableFuture.allOf(fs.toArray(new CompletableFuture[0])).thenApply(v -> found.get()));
    }

    @Override
    public boolean editRaidNow(BlockPos center, int id, java.util.function.Consumer<org.domi.furnace.api.world.RaidAccess> edit) {
        java.util.Objects.requireNonNull(edit, "edit");
        var level = ownedLevelAt(center, "editRaidNow(" + center + ")");
        var raid = level == null ? null : level.raids().get(id);
        if (raid == null) return false;
        edit.accept(new RaidAccessImpl(raid, this::toApi));
        return true;
    }

    @Override
    public boolean hasDragonFight() { return world.dragonFight() != null; }

    /** 전투는 엔드 (0,0) 청크 주인 region 이 돌린다(World.tickDragonFight). */
    @Override
    public boolean editDragonFightNow(java.util.function.Consumer<org.domi.furnace.api.world.DragonFightAccess> edit) {
        java.util.Objects.requireNonNull(edit, "edit");
        ownedRegion(new BlockPos(0, 0, 0), "editDragonFightNow");
        var f = world.dragonFight();
        if (f == null) return false;
        edit.accept(new DragonFightAccessImpl(f));
        return true;
    }

    @Override
    public CompletableFuture<Boolean> editDragonFight(java.util.function.Consumer<org.domi.furnace.api.world.DragonFightAccess> edit) {
        java.util.Objects.requireNonNull(edit, "edit");
        CompletableFuture<Boolean> f = world.submitAtOwnedChunk(new ChunkPos(0, 0), r -> {
            var fight = world.dragonFight();
            if (fight == null) return false;
            edit.accept(new DragonFightAccessImpl(fight));
            return true;
        });
        return RegionFuture.wrap(f != null ? f : CompletableFuture.completedFuture(false));
    }

    @Override
    public CompletableFuture<Boolean> editRaid(BlockPos center, int id, java.util.function.Consumer<org.domi.furnace.api.world.RaidAccess> edit) {
        java.util.Objects.requireNonNull(edit, "edit");
        CompletableFuture<Boolean> hinted = onBlock(center, (r, p) -> {
            var raid = r.level().raids().get(id);
            if (raid == null) return false;
            edit.accept(new RaidAccessImpl(raid, this::toApi));
            return true;
        }, false);
        // 중심이 옮겨 간 습격: 모든 region 에서 그 번호를 찾는다
        return hinted.thenCompose(found -> {
            if (found) return CompletableFuture.completedFuture(true);
            java.util.concurrent.atomic.AtomicBoolean any = new java.util.concurrent.atomic.AtomicBoolean();
            List<CompletableFuture<Void>> fs = world.forEachRegionOwnedNow(r -> {
                var raid = r.level().raids().get(id);
                if (raid != null) {
                    edit.accept(new RaidAccessImpl(raid, this::toApi));
                    any.set(true);
                }
            });
            return RegionFuture.wrap(CompletableFuture.allOf(fs.toArray(new CompletableFuture[0])).thenApply(v -> any.get()));
        });
    }

    // ------------------------------------------------------------------ 블록 엔티티 NBT(/data block 경로)

    /** 그 칸 주인 region 에서: 로드돼 있고 블록 엔티티가 있으면 op, 아니면 none. 주인 region 이 없으면 none(region 을 만들지 않는다). */
    private <T> CompletableFuture<T> atBlockEntity(BlockPos pos, T none,
                                                   java.util.function.BiFunction<org.domi.furnace.server.world.RegionLevel, org.domi.furnace.server.block.entity.BlockEntity, T> op) {
        Pos p = new Pos(pos.x(), pos.y(), pos.z());
        CompletableFuture<T> f = world.submitAtOwnedChunk(new ChunkPos(pos.chunkX(), pos.chunkZ()), r -> {
            var level = r.level();
            if (level == null || !inHeight(pos.y()) || !level.hasChunkAt(p)) return none;
            return level.getBlockEntity(p) instanceof org.domi.furnace.server.block.entity.BlockEntity be ? op.apply(level, be) : none;
        });
        return RegionFuture.wrap(f != null ? f : CompletableFuture.completedFuture(none));
    }

    @Override
    public CompletableFuture<Optional<org.domi.furnace.api.nbt.NbtCompound>> blockEntityNbt(BlockPos pos) {
        Pos p = new Pos(pos.x(), pos.y(), pos.z());
        return atBlockEntity(pos, Optional.empty(),
                (level, be) -> Optional.of(ApiNbt.toApi(org.domi.furnace.server.command.builtin.DataCommands.blockEntityData(level, be, p))));
    }

    @Override
    public CompletableFuture<Boolean> editBlockEntityNbt(BlockPos pos, java.util.function.Consumer<org.domi.furnace.api.nbt.NbtCompound> edit) {
        java.util.Objects.requireNonNull(edit, "edit");
        Pos p = new Pos(pos.x(), pos.y(), pos.z());
        return atBlockEntity(pos, false, (level, be) -> {
            var nbt = ApiNbt.toApi(org.domi.furnace.server.command.builtin.DataCommands.blockEntityData(level, be, p));
            var before = nbt.copy();
            edit.accept(nbt);
            if (nbt.equals(before)) return false;
            org.domi.furnace.server.command.builtin.DataCommands.setBlockEntityData(level, be, p, ApiNbt.toServer(nbt));
            level.broadcastChanges();
            return true;
        });
    }

    @Override
    public Optional<org.domi.furnace.api.nbt.NbtCompound> blockEntityNbtNow(BlockPos pos) {
        Pos p = new Pos(pos.x(), pos.y(), pos.z());
        var level = ownedLevelAt(pos, "blockEntityNbtNow(" + pos + ")");
        if (level == null || !(level.getBlockEntity(p) instanceof org.domi.furnace.server.block.entity.BlockEntity be)) return Optional.empty();
        return Optional.of(ApiNbt.toApi(org.domi.furnace.server.command.builtin.DataCommands.blockEntityData(level, be, p)));
    }

    @Override
    public Optional<int[]> bellStateNow(BlockPos pos) {
        var level = ownedLevelAt(pos, "bellStateNow(" + pos + ")");
        if (level == null || !(level.getBlockEntity(new Pos(pos.x(), pos.y(), pos.z())) instanceof org.domi.furnace.server.block.entity.BellBlockEntity be)) return Optional.empty();
        return Optional.of(new int[] {be.shaking ? 1 : 0, be.ticks, be.resonating() ? 1 : 0});
    }

    @Override
    public boolean ringBellNow(BlockPos pos, int sourceEntityId, String face) {
        var level = ownedLevelAt(pos, "ringBellNow(" + pos + ")");
        if (level == null) return false;
        var p = new Pos(pos.x(), pos.y(), pos.z());
        if (!(org.domi.furnace.server.block.BlockBehaviors.of(level.getBlockState(p)) instanceof org.domi.furnace.server.block.types.BellBlock bell)) return false;
        Object source = sourceEntityId < 0 ? null : world.entityIndex().get(sourceEntityId);
        int dir = face == null ? -1 : org.domi.furnace.server.block.Dir.byName(face);
        return bell.attemptToRing(source, level, p, dir);
    }

    private org.domi.furnace.server.block.entity.JukeboxBlockEntity jukeboxAt(org.domi.furnace.server.world.RegionLevel level, BlockPos pos) {
        return level != null && level.getBlockEntity(new Pos(pos.x(), pos.y(), pos.z())) instanceof org.domi.furnace.server.block.entity.JukeboxBlockEntity jb ? jb : null;
    }

    @Override
    public Optional<Boolean> jukeboxPlayingNow(BlockPos pos) {
        var jb = jukeboxAt(ownedLevelAt(pos, "jukeboxPlayingNow(" + pos + ")"), pos);
        return jb == null ? Optional.empty() : Optional.of(jb.isPlaying());
    }

    @Override
    public boolean jukeboxStartNow(BlockPos pos) {
        var level = ownedLevelAt(pos, "jukeboxStartNow(" + pos + ")");
        var jb = jukeboxAt(level, pos);
        if (jb == null || jb.theItem().isEmpty() || jb.isPlaying()) return false;
        jb.startPlaying(level);
        return true;
    }

    @Override
    public void jukeboxStopNow(BlockPos pos) {
        var level = ownedLevelAt(pos, "jukeboxStopNow(" + pos + ")");
        var jb = jukeboxAt(level, pos);
        if (jb != null && jb.isPlaying()) jb.stopPlaying(level);
    }

    @Override
    public void jukeboxRefreshNow(BlockPos pos) {
        var level = ownedLevelAt(pos, "jukeboxRefreshNow(" + pos + ")");
        var jb = jukeboxAt(level, pos);
        if (jb == null) return;
        if (jb.theItem().isEmpty()) {
            jb.setRecordWithoutPlaying(org.domi.furnace.server.entity.ItemStack.EMPTY, level);
            level.levelEvent(null, 1011, jb.pos(), 0);
        } else {
            level.levelEvent(null, 1010, jb.pos(), jb.theItem().itemId());
        }
    }

    @Override
    public boolean jukeboxEjectNow(BlockPos pos) {
        var level = ownedLevelAt(pos, "jukeboxEjectNow(" + pos + ")");
        var jb = jukeboxAt(level, pos);
        if (jb == null || jb.theItem().isEmpty()) return false;
        jb.popOutRecord(level);
        return true;
    }

    @Override
    public Optional<Boolean> lidOpenNow(BlockPos pos) {
        var level = ownedLevelAt(pos, "lidOpenNow(" + pos + ")");
        if (level == null || !(level.getBlockEntity(new Pos(pos.x(), pos.y(), pos.z())) instanceof org.domi.furnace.server.block.entity.OpenersBlockEntity be)) return Optional.empty();
        return Optional.of(be.apiOpened);
    }

    @Override
    public boolean setLidOpenNow(BlockPos pos, boolean open) {
        var level = ownedLevelAt(pos, "setLidOpenNow(" + pos + ")");
        if (level == null || !(level.getBlockEntity(new Pos(pos.x(), pos.y(), pos.z())) instanceof org.domi.furnace.server.block.entity.OpenersBlockEntity be)) return false;
        if (open) be.apiOpen(level); else be.apiClose(level);
        return true;
    }

    @Override
    public Optional<Boolean> beehiveSedatedNow(BlockPos pos) {
        var level = ownedLevelAt(pos, "beehiveSedatedNow(" + pos + ")");
        var p = new Pos(pos.x(), pos.y(), pos.z());
        if (level == null || !(level.getBlockEntity(p) instanceof org.domi.furnace.server.block.entity.BeehiveBlockEntity be)) return Optional.empty();
        return Optional.of(be.isSedated(level));
    }

    @Override
    public Optional<java.util.List<java.util.UUID>> beehiveReleaseNow(BlockPos pos) {
        var level = ownedLevelAt(pos, "beehiveReleaseNow(" + pos + ")");
        var p = new Pos(pos.x(), pos.y(), pos.z());
        if (level == null || !(level.getBlockEntity(p) instanceof org.domi.furnace.server.block.entity.BeehiveBlockEntity be)) return Optional.empty();
        var out = new java.util.ArrayList<java.util.UUID>();
        for (var e : be.releaseAllOccupants(level, level.getBlockState(p), org.domi.furnace.server.block.entity.BeehiveBlockEntity.BeeReleaseStatus.BEE_RELEASED, true)) out.add(e.uuid());
        return Optional.of(out);
    }

    /** 청크 사본의 바탕(소유 region 스레드, 로드돼 있지 않으면 null). */
    org.domi.furnace.server.world.ChunkReadView captureViewNow(int chunkX, int chunkZ, String what) {
        var origin = new BlockPos(chunkX << 4, 0, chunkZ << 4);
        Region r = ownedRegion(origin, what);
        return r == null || !r.chunkLoaded(new ChunkPos(chunkX, chunkZ)) ? null : r.captureNow(chunkX, chunkZ);
    }

    @Override
    public Optional<org.domi.furnace.api.world.ChunkCapture> chunkCaptureNow(int chunkX, int chunkZ, boolean includeLight) {
        var view = captureViewNow(chunkX, chunkZ, "chunkCaptureNow(" + chunkX + "," + chunkZ + ")");
        if (view == null) return Optional.empty();
        int minY = world.dimensionType().minY(), height = world.dimensionType().maxY() - minY;
        int[] blocks = new int[height * 256];
        List<org.domi.furnace.api.world.BlockData> palette = new ArrayList<>();
        java.util.Map<Integer, Integer> index = new java.util.HashMap<>();
        boolean[] empty = new boolean[height >> 4];
        for (int s = 0; s < empty.length; s++) {
            empty[s] = view.sectionNonAir(s) == 0;
            int[] states = view.sectionStates(s);
            int last = -1, lastIndex = 0;
            for (int i = 0; i < 4096; i++) {
                int state = states[i];
                if (state != last) {
                    last = state;
                    lastIndex = index.computeIfAbsent(state, k -> {
                        palette.add(ApiConvert.block(k, world.blockRegistry()));
                        return palette.size() - 1;
                    });
                }
                blocks[s << 12 | i] = lastIndex;
            }
        }
        byte[] sky = includeLight ? new byte[blocks.length] : null, blk = includeLight ? new byte[blocks.length] : null;
        if (includeLight) {
            boolean hasSky = world.dimensionType().hasSkyLight();
            for (int i = 0; i < blocks.length; i++) {
                int x = i & 15, z = i >> 4 & 15, y = minY + (i >> 8);
                sky[i] = (byte) (hasSky ? view.lightOr(true, x, y, z) : 0);
                blk[i] = (byte) view.lightOr(false, x, y, z);
            }
        }
        int[] highest = new int[256];
        for (int i = 0; i < 256; i++) highest[i] = view.firstAvailable("WORLD_SURFACE", i & 15, i >> 4) - 1;
        List<String> biomes = new ArrayList<>(), names = biomeNames();
        java.util.Map<Integer, Integer> biomeIndex = new java.util.HashMap<>();
        int[] biomeIds = new int[(height >> 2) * 16];
        for (int s = 0; s < empty.length; s++) {
            int[] ids = view.sectionBiomes(s);
            for (int i = 0; i < 64; i++) {
                biomeIds[s << 6 | i] = biomeIndex.computeIfAbsent(ids[i], id -> {
                    biomes.add(id >= 0 && id < names.size() ? names.get(id) : "null");
                    return biomes.size() - 1;
                });
            }
        }
        return Optional.of(new org.domi.furnace.api.world.ChunkCapture(minY, height, blocks, palette, sky, blk, highest, biomeIds, biomes, empty));
    }

    @Override
    public org.domi.furnace.api.world.ChunkCapture emptyChunkCapture(int chunkX, int chunkZ, boolean includeBiome) {
        int minY = world.dimensionType().minY(), height = world.dimensionType().maxY() - minY;
        int[] blocks = new int[height * 256];
        List<org.domi.furnace.api.world.BlockData> palette = List.of(org.domi.furnace.api.world.BlockData.AIR);
        byte[] sky = new byte[blocks.length], blk = new byte[blocks.length];
        if (world.dimensionType().hasSkyLight()) java.util.Arrays.fill(sky, (byte) 15);
        int[] highest = new int[256];
        java.util.Arrays.fill(highest, minY - 1);
        boolean[] empty = new boolean[height >> 4];
        java.util.Arrays.fill(empty, true);
        List<String> biomes = new ArrayList<>();
        int[] biomeIds = new int[(height >> 2) * 16];
        if (!includeBiome) {
            biomes.add("minecraft:plains");
        } else {
            List<String> names = biomeNames();
            java.util.Map<Integer, Integer> index = new java.util.HashMap<>();
            for (int cy = 0; cy < height >> 2; cy++) {
                for (int cz = 0; cz < 4; cz++) {
                    for (int cx = 0; cx < 4; cx++) {
                        int id;
                        try {
                            id = world.worldSource().noiseBiome((chunkX << 2) + cx, (minY >> 2) + cy, (chunkZ << 2) + cz);
                        } catch (UnsupportedOperationException e) {
                            id = names.indexOf("minecraft:plains");
                        }
                        String name = id >= 0 && id < names.size() ? names.get(id) : "minecraft:plains";
                        biomeIds[(cy * 4 + cz) * 4 + cx] = index.computeIfAbsent(id, k -> {
                            biomes.add(name);
                            return biomes.size() - 1;
                        });
                    }
                }
            }
        }
        return new org.domi.furnace.api.world.ChunkCapture(minY, height, blocks, palette, sky, blk, highest, biomeIds, biomes, empty);
    }

    @Override
    public boolean spawnerActivatedNow(BlockPos pos, int requiredPlayerRange) {
        var level = ownedLevelAt(pos, "spawnerActivatedNow(" + pos + ")");
        return level != null && level.hasNearbyAlivePlayerThatAffectsSpawning(pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5, requiredPlayerRange);
    }

    /** Paper PaperSharedSpawnerLogic 을 블록 상태 사본에: 사본 BaseSpawner 를 진짜 레벨·칸으로 돌린다(이벤트·갱신은 진짜 칸으로). */
    @Override
    public org.domi.furnace.api.nbt.NbtCompound spawnerSnapshotNow(BlockPos pos, org.domi.furnace.api.nbt.NbtCompound snapshot, org.domi.furnace.api.nbt.NbtCompound nextEntity) {
        var level = ownedLevelAt(pos, "spawnerSnapshotNow(" + pos + ")");
        if (level == null) return snapshot;
        Pos p = new Pos(pos.x(), pos.y(), pos.z());
        var copy = new org.domi.furnace.server.block.entity.SpawnerBlockEntity(p, level.getBlockState(p)).spawner();
        copy.load(ApiNbt.toServer(snapshot));
        if (nextEntity == null) copy.resetTimer(level, p);
        else copy.setNextEntity(level, p, ApiNbt.toServer(nextEntity));
        return ApiNbt.toApi(copy.save(new org.domi.furnace.server.net.io.nbt.NbtCompound()));
    }

    @Override
    public boolean setBlockEntityNbtNow(BlockPos pos, org.domi.furnace.api.nbt.NbtCompound nbt) {
        java.util.Objects.requireNonNull(nbt, "nbt");
        Pos p = new Pos(pos.x(), pos.y(), pos.z());
        var level = ownedLevelAt(pos, "setBlockEntityNbtNow(" + pos + ")");
        if (level == null || !(level.getBlockEntity(p) instanceof org.domi.furnace.server.block.entity.BlockEntity be)) return false;
        var tag = ApiNbt.toServer(nbt);
        be.beforeSnapshotLoad(tag);
        org.domi.furnace.server.command.builtin.DataCommands.setBlockEntityData(level, be, p, tag);
        level.broadcastChanges();
        return true;
    }

    @Override
    public boolean editBlockEntityPersistentDataNow(BlockPos pos, java.util.function.Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        java.util.Objects.requireNonNull(edit, "edit");
        var level = ownedLevelAt(pos, "editBlockEntityPersistentDataNow(" + pos + ")");
        if (level == null || !(level.getBlockEntity(new Pos(pos.x(), pos.y(), pos.z())) instanceof org.domi.furnace.server.block.entity.BlockEntity be)) return false;
        editBukkitValues(level, be, edit);
        return true;
    }

    @Override
    public CompletableFuture<Boolean> editBlockEntityPersistentData(BlockPos pos, java.util.function.Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        java.util.Objects.requireNonNull(edit, "edit");
        return atBlockEntity(pos, false, (level, be) -> {
            editBukkitValues(level, be, edit);
            return true;
        });
    }

    @Override
    public CompletableFuture<Boolean> openSignEditor(BlockPos pos, boolean front, java.util.UUID player) {
        java.util.Objects.requireNonNull(player, "player");
        return atBlockEntity(pos, false, (level, be) -> {
            if (!(be instanceof org.domi.furnace.server.block.entity.SignBlockEntity sign)) return false;
            for (var p : host.core().players()) {
                if (player.equals(p.uuid()) && !p.isDisconnected() && world.dimension().equals(p.dimension())) {
                    org.domi.furnace.server.block.types.SignBlock.openTextEdit(level, new org.domi.furnace.server.block.PlayerActor(p), sign, front,
                            org.domi.furnace.api.event.player.PlayerOpenSignEvent.Cause.PLUGIN);
                    return true;
                }
            }
            return false;
        });
    }

    /** 블록 엔티티 영속 데이터만 고친다(Paper: 살아 있는 블록 엔티티 PDC). 바뀌지 않았으면 바뀜 표시도 하지 않는다. */
    private static void editBukkitValues(org.domi.furnace.server.block.BlockLevel level, org.domi.furnace.server.block.entity.BlockEntity be,
                                         java.util.function.Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        var tag = be.bukkitValues(true);
        var before = tag.copy();
        try {
            edit.accept(new NbtPersistentData(tag, false));
        } finally {
            be.settleBukkitValues(level, !org.domi.furnace.server.net.io.nbt.NbtTags.equal(tag, before));
        }
    }

    /** 소유 스레드 확인 뒤 그 칸의 레벨(높이 밖·로드 안 됨이면 null). */
    /** 호환 계층(NMS Raids#getNearbyRaid): 소유 스레드에서 곧바로 — 그 칸을 가진 region 의 습격 중 distSqr 안 활성 습격(바닐라 getNearbyRaid), 없으면 null. */
    org.domi.furnace.api.world.RaidInfo raidNearNow(BlockPos pos, int distSqr) {
        Region r = ownedRegion(pos, "Raids#getNearbyRaid(" + pos + ")");
        if (r == null || r.level() == null) return null;
        var raid = r.level().raids().getNearbyRaid(new Pos(pos.x(), pos.y(), pos.z()), distSqr);
        return raid == null ? null : toApi(raid);
    }

    /** 호환 계층(NMS Raids#createOrExtendRaid, player 가 null 이면 getOrCreateRaid 의 "이미 있는 습격" 갈래): 그 칸의 소유 스레드에서. */
    org.domi.furnace.api.world.RaidInfo raidStartNow(java.util.UUID player, BlockPos pos) {
        var level = ownedLevelAt(pos, "Raids#createOrExtendRaid(" + pos + ")");
        if (level == null) throw new IllegalStateException("no loaded chunk at " + pos);
        Pos p = new Pos(pos.x(), pos.y(), pos.z());
        if (player == null) {
            var there = level.raids().getRaidAt(p);
            if (there == null) throw new IllegalStateException("no raid at " + pos + " (a raid outside the raid list has no server value)");
            return toApi(there);
        }
        var who = level.playerByUuid(player);
        if (who == null) throw new IllegalStateException("player " + player + " is not in the region of " + pos);
        var raid = level.raids().createOrExtendRaid(who, p);
        return raid == null ? null : toApi(raid);
    }

    /** 습격 목록에 없는 습격(플러그인이 바닐라 생성자로 만든 것). 이 습격은 목록 틱도 저장도 받지 않는다(바닐라와 같다). */
    org.domi.furnace.server.world.raid.Raid raidOutsideNow(int id, BlockPos center, org.domi.furnace.api.nbt.NbtCompound tag, java.util.concurrent.atomic.AtomicReference<Object> view) {
        var nbt = tag == null ? null : ApiNbt.toServer(tag);
        BlockPos at = nbt == null ? center : new BlockPos(nbt.getIntOr0("CX"), nbt.getIntOr0("CY"), nbt.getIntOr0("CZ"));
        var level = raidLevel(at, "new Raid(" + at + ")");
        var raid = nbt == null ? new org.domi.furnace.server.world.raid.Raid(id, level, new Pos(at.x(), at.y(), at.z())) : new org.domi.furnace.server.world.raid.Raid(level, nbt);
        raid.outsideView(java.util.Objects.requireNonNull(view, "view"));
        return raid;
    }

    void raidOutsideEditNow(org.domi.furnace.server.world.raid.Raid raid, java.util.function.Consumer<org.domi.furnace.api.world.RaidAccess> edit) {
        var c = raid.center();
        raid.level(raidLevel(new BlockPos(c.x(), c.y(), c.z()), "Raid " + raid.id()));   // region 이 합쳐지거나 나뉘었을 수 있다
        edit.accept(new RaidAccessImpl(raid, this::toApi));
    }

    private org.domi.furnace.server.world.RegionLevel raidLevel(BlockPos center, String what) {
        Region r = ownedRegion(center, what);
        if (r == null || r.level() == null) throw new IllegalStateException("no loaded chunk at " + center);
        return r.level();
    }

    Object raidsCallNow(String op) {
        switch (op) {
            case "nextId" -> { return world.raidStore().nextId(); }
            case "save" -> {
                for (Region r : world.regionizer().regionsSnapshot()) if (r.isOwnerThread() && r.level() != null) r.level().raids().publishSnapshots();
                return ApiNbt.toApi(world.raidStore().saveData());
            }
            case "tick" -> {   // 이 스레드가 가진 region 모두(Paper 의 주 스레드 자리에서는 월드 전체)
                boolean any = false;
                for (Region r : world.regionizer().regionsSnapshot()) {
                    if (!r.isOwnerThread() || r.level() == null) continue;
                    any = true;
                    r.level().raids().tick();
                }
                if (!any) throw new ThreadOwnershipException("Raids#tick can only be called on a region thread of " + world.dimension());
                return null;
            }
            default -> throw new IllegalArgumentException("unknown raids call: " + op);
        }
    }

    private org.domi.furnace.server.world.RegionLevel ownedLevelAt(BlockPos pos, String what) {
        Region r = ownedRegion(pos, what);
        var level = r == null ? null : r.level();
        if (level == null || !inHeight(pos.y()) || !level.hasChunkAt(new Pos(pos.x(), pos.y(), pos.z()))) return null;
        return level;
    }

    // ------------------------------------------------------------------ 시간·날씨·스폰·폴더(T-141)

    /** 자기 시계를 가졌는가: 주 오버월드·추가 월드·시간이나 날씨를 따로 바꾼 네더·엔드(그 전에는 오버월드 시계를 함께 쓴다). */
    @Override
    public boolean ownsClock() { return world == core().world() || world.hasOwnClock(); }

    @Override
    public boolean isFlat() { return world.isFlatLevel(); }

    /** 생성기가 쥔 바이옴 공급자(T-210 보통 월드, T-203 임시 월드). */
    @Override
    public org.domi.furnace.api.worldgen.BiomeProvider biomeProvider() {
        var ws = world.worldSource();
        if (ws instanceof org.domi.furnace.server.world.gen.AnvilWorldSource a) ws = a.base();
        else if (ws instanceof org.domi.furnace.server.world.gen.ScratchWorldSource t) ws = t.base();
        return ws instanceof org.domi.furnace.server.world.gen.NoiseWorldSource n ? n.biomeProvider() : null;
    }

    /** 만들 때 단 월드젠 훅 객체(T-217). */
    @Override
    public org.domi.furnace.api.worldgen.ChunkGenerationHooks generationHooksObject() {
        var ws = baseSource();
        org.domi.furnace.server.world.gen.GenHooks h = ws instanceof org.domi.furnace.server.world.gen.NoiseWorldSource n ? n.generationHooks()
                : ws instanceof org.domi.furnace.server.world.gen.SuperflatWorldSource f ? f.generationHooks() : null;
        return h == null ? null : h.object();
    }

    @Override
    public void addChunkDecorator(org.domi.furnace.api.worldgen.ChunkDecorator decorator) {
        java.util.Objects.requireNonNull(decorator, "decorator");
        var d = world.worldSource().chunkDecorators();
        if (d == null) throw new UnsupportedOperationException("this world's generator has no decoration step");
        d.add(decorator);
    }

    @Override
    public boolean removeChunkDecorator(org.domi.furnace.api.worldgen.ChunkDecorator decorator) {
        var d = world.worldSource().chunkDecorators();
        return d != null && d.remove(decorator);
    }

    private org.domi.furnace.server.world.gen.WorldSource baseSource() {
        var ws = world.worldSource();
        if (ws instanceof org.domi.furnace.server.world.gen.AnvilWorldSource a) ws = a.base();
        else if (ws instanceof org.domi.furnace.server.world.gen.ScratchWorldSource t) ws = t.base();
        return ws;
    }

    @Override
    public boolean generatesStructures() { return world.generatesStructures(); }

    /** Paper CraftWorld#isHardcore: 이 월드 level.dat 의 hardcore(추가 월드는 만들 때 주 월드 값을 옮겨 둔다). */
    @Override
    public boolean isHardcore() {
        var ld = core().levelData();
        return ld != null && core().difficultyOf(world).hardcore();
    }

    @Override
    public void setHardcore(boolean hardcore) { core().difficultyOf(world).setHardcore(hardcore); }

    @Override
    public org.domi.furnace.api.world.Difficulty difficulty() {
        return org.domi.furnace.api.world.Difficulty.valueOf(core().difficultyOf(world).get().name());
    }

    @Override
    public void setDifficulty(org.domi.furnace.api.world.Difficulty difficulty) {
        core().setDifficulty(world, org.domi.furnace.server.world.Difficulty.valueOf(difficulty.name()), true);
    }

    @Override
    public boolean difficultyLocked() { return core().difficultyOf(world).locked(); }

    @Override
    public long dayTime() { return world.clock().dayTime(); }

    @Override
    public long gameTime() { return world.clock().gameTime(); }

    @Override
    public boolean setDayTime(long time) {
        // Paper CraftWorld#setFullTime: TimeSkipEvent(CUSTOM, 건너뛸 양 = 새 시각 - 지금). 취소하면 아무것도 바꾸지 않는다.
        var skip = world.clock().timeSkip(world.dimension(), org.domi.furnace.server.world.WorldClock.SKIP_CUSTOM, time - world.clock().dayTime());
        if (skip.isEmpty()) return true;
        if (skip.getAsLong() != 0) core().separateClock(world);   // 이 월드의 시각만 바뀐다
        var clock = world.clock();
        clock.setDayTime(clock.dayTime() + skip.getAsLong());
        core().sendTime(world);   // 이 월드 접속자에게 곧바로 시각을 보낸다(다음 20틱 동기화를 기다리지 않는다)
        return true;
    }

    @Override
    public org.domi.furnace.api.world.WeatherState weather() {
        var c = world.clock();
        synchronized (c) {
            return new org.domi.furnace.api.world.WeatherState(c.rainingFlag(), c.thunderingFlag(), c.rainTime(), c.thunderTime(), c.clearWeatherTime());
        }
    }

    @Override
    public boolean setWeather(Boolean raining, Boolean thundering, Integer rainTime, Integer thunderTime, Integer clearWeatherTime) {
        core().separateClock(world);   // 이 월드의 날씨만 바뀐다
        world.clock().setWeather(world.dimension(), raining, thundering, rainTime, thunderTime, clearWeatherTime);
        return true;
    }

    @Override
    public Location spawnLocation() {
        var sp = paperDimensionSpawn();
        return new Location(world.dimension(), sp.x(), sp.y(), sp.z(), sp.yaw(), 0f);
    }

    /**
     * 주 월드의 네더·엔드: 서버(되살아남·스폰 청크)는 바닐라처럼 오버월드 공유 스폰을 쓰지만, Paper 는 플러그인에게 그 월드의 자기 스폰을 준다.
     * 플러그인이 정한 적이 없으면 그 값을 계산해 돌려준다.
     */
    private org.domi.furnace.server.world.SpawnPoint paperDimensionSpawn() {
        boolean nether = world.dimension().equals("minecraft:the_nether");
        if ((nether || world.dimension().equals("minecraft:the_end")) && !world.isExtraWorld() && !world.hasOwnSpawn()) {
            var source = world.worldSource();
            if (source instanceof org.domi.furnace.server.world.gen.AnvilWorldSource a) source = a.base();
            if (source instanceof org.domi.furnace.server.world.gen.NoiseWorldSource n && !n.isFlat()) return n.dimensionSpawn(nether);
        }
        return world.defaultSpawn();
    }

    @Override
    public boolean setSpawnLocation(int x, int y, int z, float angle) {
        core().setWorldSpawn(world, x, y, z, angle);
        return true;
    }

    @Override
    public java.nio.file.Path levelFolder() { return world.levelRoot(); }

    @Override
    public java.nio.file.Path folder() {
        // CraftBukkit getDimensionPath = DimensionType.getStorageFolder(레벨 폴더, 차원 종류): 청크 저장소와 같은 폴더
        // (네더 환경 추가 월드는 <이름>/DIM-1, 엔드 환경은 <이름>/DIM1).
        return world.dimensionType().storageDir(world.levelRoot());
    }

    @Override
    public List<Entity> entitiesSnapshot() {
        List<Entity> out = new ArrayList<>();
        // Paper 는 isValid 로 거른다: 지워졌거나 죽어 가는(체력 0) 생물·죽은 플레이어는 빠진다. 다른 스레드 읽기라 한 틱 경합은 허용.
        for (var e : world.entityIndex().values()) if (e.isAlive()) out.add(EntityHandle.of(host, e));
        for (var p : core().players()) {
            if (!p.isDisconnected() && p.isAlive() && world.dimension().equals(p.dimension())) out.add(host.player(p));
        }
        return out;
    }

    @Override
    public List<Entity> entitiesInChunkNow(int chunkX, int chunkZ) {
        // 소유를 먼저 확인한다 — region 스레드면 지금 도는 region 만 보이므로 남의 청크에서 조용히 빈 목록이 되지 않게
        if (!org.domi.furnace.server.world.RegionBorrow.active()) ownedRegion(new BlockPos(chunkX << 4, 0, chunkZ << 4), "entitiesInChunkNow");
        double minX = chunkX << 4, minZ = chunkZ << 4;
        var box = new org.domi.furnace.api.world.Aabb(minX, -1.0E7, minZ, minX + 16, 1.0E7, minZ + 16);
        List<Entity> out = new ArrayList<>();
        for (Region r : regionsForBox(box, "entitiesInChunkNow")) {
            if (r.level() == null) continue;
            // Paper ChunkEntitySlices.getChunkEntities: 그 청크 칸의 엔티티 중 isValid(살아 있음) 인 것.
            // 그 열의 구역만 본다(구역 TreeMap 한 구간 — 상자 조회와 같은 순서). 높이 ±1e7 상자로 훑으면 열마다 125만 구역을 해시로 찾아
            // 한 번에 수백 ms 가 걸렸다(EntitiesLoadEvent 마다 부르는 플러그인이 region 틱을 몇 초씩 끌었다)
            for (var e : r.level().entities().inChunk(chunkX, chunkZ)) {
                if (e.isAlive() && inChunk(e.x(), e.z(), chunkX, chunkZ)) out.add(EntityHandle.of(host, e));
            }
            for (var p : r.players().values()) {
                if (!p.isDisconnected() && p.isAlive() && inChunk(p.x(), p.z(), chunkX, chunkZ)) out.add(host.player(p));
            }
        }
        return out;
    }

    /** 이 스레드가 region 을 가졌거나 빌릴 수 있는가(region 스레드·전역 빌림 구간). */
    private boolean mayOwnRegions() {
        return org.domi.furnace.server.world.RegionBorrow.active() || world.regionizer().ownedByCurrentThread() != null;
    }

    /**
     * {@link org.domi.furnace.api.internal.ChunkInternals#entitiesInChunkAnyThread}: 비동기 스레드는 동시 색인만 훑는다 — region 을 기다리지 않으므로
     * 그 스레드를 기다리는 region 과 서로 설 일이 없다. 차례는 id 순(플레이어는 뒤).
     */
    List<Entity> entitiesInChunkAnyThread(int chunkX, int chunkZ) {
        if (mayOwnRegions()) return entitiesInChunkNow(chunkX, chunkZ);
        return entitiesFromIndex(e -> e.isAlive() && inChunk(e.x(), e.z(), chunkX, chunkZ),
                p -> p.isAlive() && inChunk(p.x(), p.z(), chunkX, chunkZ));
    }

    /** {@link org.domi.furnace.api.internal.ChunkInternals#entitiesInBoxAnyThread}: 위와 같은 길. */
    List<Entity> entitiesInBoxAnyThread(org.domi.furnace.api.world.Aabb box) {
        if (mayOwnRegions()) return entitiesInBoxNow(box);
        var bb = ApiBoxes.of(box);
        return entitiesFromIndex(e -> !e.isRemoved() && e.boundingBox().intersects(bb), p -> p.boundingBox().intersects(bb));
    }

    private List<Entity> entitiesFromIndex(java.util.function.Predicate<org.domi.furnace.server.entity.Entity> entity,
                                           java.util.function.Predicate<org.domi.furnace.server.entity.Player> player) {
        List<org.domi.furnace.server.entity.Entity> found = new ArrayList<>();
        for (var e : world.entityIndex().values()) if (entity.test(e)) found.add(e);
        found.sort(java.util.Comparator.comparingInt(org.domi.furnace.server.entity.Entity::id));
        List<Entity> out = new ArrayList<>(found.size());
        for (var e : found) out.add(EntityHandle.of(host, e));
        for (var p : core().players()) {
            if (!p.isDisconnected() && world.dimension().equals(p.dimension()) && player.test(p)) out.add(host.player(p));
        }
        return out;
    }

    private static boolean inChunk(double x, double z, int chunkX, int chunkZ) {
        return ((int) Math.floor(x) >> 4) == chunkX && ((int) Math.floor(z) >> 4) == chunkZ;
    }

    @Override
    public Entity dropItemNow(Location at, org.domi.furnace.api.item.ItemStack stack, boolean naturally, java.util.function.Consumer<Entity> beforeSpawn) {
        java.util.Objects.requireNonNull(at, "Location cannot be null");
        java.util.Objects.requireNonNull(stack, "ItemStack cannot be null");
        if (!at.world().equals(world.dimension())) throw new IllegalArgumentException("position in another dimension: " + at.world());
        ChunkPos cp = ChunkPos.ofBlock(at.x(), at.z());
        Region r = ownedRegion(new BlockPos(cp.x() << 4, 0, cp.z() << 4), "dropItemNow");
        if (r == null || !r.chunkLoaded(cp)) throw new IllegalStateException("the chunk is not loaded: " + cp);
        var level = r.level();
        double x = at.x(), y = at.y(), z = at.z();
        if (naturally) {   // Paper CraftWorld#dropItemNaturally: 월드 난수 nextFloat 셋(x·y·z 순)
            x += level.random().nextFloat() * 0.5F + 0.25D;
            y += level.random().nextFloat() * 0.5F + 0.25D;
            z += level.random().nextFloat() * 0.5F + 0.25D;
        }
        var item = new org.domi.furnace.server.entity.ItemEntity(level, level.nextEntityId(), x, y, z, ApiConvert.item(stack, world.itemRegistry()));
        item.setDefaultPickUpDelay();   // Paper: pickupDelay = 10
        Entity handle = EntityHandle.of(host, item);
        if (beforeSpawn != null) beforeSpawn.accept(handle);
        if (!level.addFreshEntityWithPassengers(item.spawnReason("CUSTOM"))) return null;
        return handle;
    }

    // ------------------------------------------------------------------ 블록 빛·드롭·부수기(T-141 C, Paper CraftBlock)

    /** 소유 스레드이고 청크가 로드된 칸의 레벨(아니면 ThreadOwnershipException / IllegalStateException). */
    private org.domi.furnace.server.world.RegionLevel loadedLevel(BlockPos pos, String what) {
        Region r = loadedOwnedRegion(pos, what + "(" + pos + ")");
        if (r == null || !r.chunkLoaded(new ChunkPos(pos.chunkX(), pos.chunkZ()))) throw new IllegalStateException("the chunk is not loaded: " + pos);
        return r.level();
    }

    @Override
    public int lightLevelNow(BlockPos pos) { return loadedLevel(pos, "lightLevelNow").getMaxLocalRawBrightness(new Pos(pos.x(), pos.y(), pos.z())); }

    @Override
    public int skyLightNow(BlockPos pos) { return loadedLevel(pos, "skyLightNow").getSkyLight(new Pos(pos.x(), pos.y(), pos.z())); }

    @Override
    public int blockLightNow(BlockPos pos) { return loadedLevel(pos, "blockLightNow").getBlockLight(new Pos(pos.x(), pos.y(), pos.z())); }

    // ---- 레드스톤·블록 질의(Paper CraftBlock)

    private static Pos pos(BlockPos p) { return new Pos(p.x(), p.y(), p.z()); }

    @Override
    public int directSignalToNow(BlockPos pos) { return loadedLevel(pos, "directSignalToNow").getDirectSignalTo(pos(pos)); }

    @Override
    public int signalNow(BlockPos pos, org.domi.furnace.api.world.Direction dir) {
        java.util.Objects.requireNonNull(dir, "dir");
        return loadedLevel(pos, "signalNow").getSignal(pos(pos), dir.ordinal());   // API 방향 서수 = 바닐라 Direction 서수(Dir)
    }

    @Override
    public boolean hasNeighborSignalNow(BlockPos pos) { return loadedLevel(pos, "hasNeighborSignalNow").hasNeighborSignal(pos(pos)); }

    @Override
    public double[] blockShapeNow(BlockPos pos, boolean collision) {
        var level = loadedLevel(pos, "blockShapeNow");
        Pos p = pos(pos);
        int state = level.getBlockState(p);
        var b = org.domi.furnace.server.block.BlockBehaviors.of(state);
        var shape = collision ? b.getCollisionShape(state, level, p, org.domi.furnace.server.block.CollisionContext.EMPTY) : b.getShape(state, level, p);
        return BlockStateInternalsImpl.boxes(shape);
    }

    @Override
    public float destroyProgressNow(BlockPos pos, org.domi.furnace.api.entity.Player player) {
        java.util.Objects.requireNonNull(player, "player");
        if (!(player instanceof PlayerHandle ph)) throw new IllegalArgumentException("not a server player: " + player);
        Region r = ownedRegion(pos, "destroyProgressNow(" + pos + ")");
        if (r == null || !r.chunkLoaded(new ChunkPos(pos.chunkX(), pos.chunkZ()))) throw new IllegalStateException("the chunk is not loaded: " + pos);
        return r.destroyProgress(ph.handle(), pos(pos));
    }

    @Override
    public boolean canSurviveNow(BlockPos pos, org.domi.furnace.api.world.BlockData data) {
        java.util.Objects.requireNonNull(data, "data");
        var level = loadedLevel(pos, "canSurviveNow");
        int state = ApiConvert.stateId(data, world.blockRegistry());
        return org.domi.furnace.server.block.BlockBehaviors.of(state).canSurvive(state, level, pos(pos));
    }

    @Override
    public void blockTickNow(BlockPos pos) {
        var level = loadedLevel(pos, "blockTickNow");
        Pos p = pos(pos);
        int state = level.getBlockState(p);
        org.domi.furnace.server.block.BlockBehaviors.of(state).tick(state, level, p, level.random());
    }

    @Override
    public void randomTickNow(BlockPos pos) {
        var level = loadedLevel(pos, "randomTickNow");
        Pos p = pos(pos);
        int state = level.getBlockState(p);
        org.domi.furnace.server.block.BlockBehaviors.of(state).randomTick(state, level, p, level.random());
    }

    @Override
    public void fluidTickNow(BlockPos pos) {
        var level = loadedLevel(pos, "fluidTickNow");
        Pos p = pos(pos);
        int f = level.getFluidState(p);
        if (!org.domi.furnace.server.block.Fluids.isEmpty(f)) org.domi.furnace.server.block.FluidTicker.tick(level, p, f);
    }

    @Override
    public Optional<String> computedBiomeNow(BlockPos pos) {
        loadedLevel(pos, "computedBiomeNow");
        // 바닐라 Level.getBiome(pos): 확대 지터로 고른 quart(이웃 청크일 수 있다). 그 청크를 이 스레드가 읽을 수 있으면 저장 바이옴, 아니면 생성 바이옴(ServerCore 와 같다)
        int[] q = org.domi.furnace.server.world.BiomeZoom.quart(core().biomeZoomSeed(world), pos.x(), pos.y(), pos.z());
        int cx = q[0] >> 2, cz = q[2] >> 2;
        List<String> names = biomeNames();
        if (world.ownsChunkOnCurrentThread(cx, cz)) {
            int id = world.regionizer().ownerOf(cx, cz).biomeIdAtQuart(q[0], q[1], q[2]);
            if (id >= 0) return Optional.ofNullable(id < names.size() ? names.get(id) : null);
        }
        return Optional.ofNullable(org.domi.furnace.server.ServerCore.generatorBiome(world, q[0], q[1], q[2], names));
    }

    /** CraftBlockData.isPreferredTool: 도구가 필요 없는 블록이거나 맞는 도구. */
    private static boolean preferredTool(int state, org.domi.furnace.server.entity.ItemStack tool) {
        return !org.domi.furnace.server.block.BlockInfo.get().requiresCorrectToolForDrops(org.domi.furnace.server.block.Blocks.get().blockOf(state))
                || org.domi.furnace.server.item.ItemTools.isCorrectToolForDrops(tool, state);
    }

    private org.domi.furnace.server.entity.ItemStack serverTool(org.domi.furnace.api.item.ItemStack tool) {
        return tool == null ? org.domi.furnace.server.entity.ItemStack.EMPTY : ApiConvert.item(tool, world.itemRegistry());
    }

    @Override
    public List<org.domi.furnace.api.item.ItemStack> dropsNow(BlockPos pos, org.domi.furnace.api.item.ItemStack tool) { return dropsNow(pos, tool, null); }

    /** 전리품 문맥의 엔티티(this_entity) — 플레이어는 플레이어 행위자, 다른 엔티티는 위치·시선만 있는 행위자(Paper Block.getDrops(…, entity)). */
    private static org.domi.furnace.server.block.BlockActor lootActor(Entity entity) {
        if (entity == null) return null;
        if (entity instanceof PlayerHandle ph) return new org.domi.furnace.server.block.PlayerActor(ph.handle());
        if (entity instanceof EntityHandle eh && eh.tasks().owner() instanceof org.domi.furnace.server.entity.Entity e) {
            return new org.domi.furnace.server.block.BlockActor() {
                public float yRot() { return e.yRot(); }
                public float xRot() { return e.xRot(); }
                public double x() { return e.x(); }
                public double y() { return e.y(); }
                public double z() { return e.z(); }
                public double eyeHeight() { return e.eyeHeight(); }
                public boolean isSecondaryUseActive() { return false; }
                public boolean mayBuild() { return false; }
                public boolean instabuild() { return false; }
                public boolean isSpectator() { return false; }
                public boolean isCreative() { return false; }
                public int permissionLevel() { return 0; }
                public org.domi.furnace.server.entity.ItemStack itemInHand(int hand) { return org.domi.furnace.server.entity.ItemStack.EMPTY; }
                public void setItemInHand(int hand, org.domi.furnace.server.entity.ItemStack stack) {}
                public Object handle() { return e; }
            };
        }
        throw new IllegalArgumentException("not a server entity: " + entity);
    }

    @Override
    public List<org.domi.furnace.api.item.ItemStack> dropsNow(BlockPos pos, org.domi.furnace.api.item.ItemStack tool, Entity entity) {
        var actor = lootActor(entity);
        var level = loadedLevel(pos, "dropsNow");
        Pos p = new Pos(pos.x(), pos.y(), pos.z());
        int state = level.getBlockState(p);
        var nms = serverTool(tool);
        if (tool != null && !preferredTool(state, nms)) return List.of();
        var drops = org.domi.furnace.server.block.BlockBehaviors.of(state).getDrops(state, level, p, level.getBlockEntity(p), actor, nms);
        List<org.domi.furnace.api.item.ItemStack> out = new ArrayList<>(drops.size());
        for (var d : drops) out.add(ApiConvert.item(d, world.itemRegistry()));
        return out;
    }

    @Override
    public boolean applyBoneMealNow(BlockPos pos, String face) {
        var level = loadedLevel(pos, "applyBoneMealNow");
        return org.domi.furnace.server.block.ItemUse.applyBoneMeal(level, new org.domi.furnace.server.block.Pos(pos.x(), pos.y(), pos.z()), face);
    }

    /**
     * Paper 1.21.1 CraftBlock#breakNaturally(item, triggerEffect, dropExperience) 순서 그대로: 드롭(경험치 빼고) → 효과 → 경험치 →
     * removeBlock → destroy → 얼음·거북알 뒷처리. 드롭 조건의 "공기"는 minecraft:air 하나뿐이다(동굴 공기는 조건을 통과한다).
     */
    @Override
    public boolean breakNaturallyNow(BlockPos pos, org.domi.furnace.api.item.ItemStack tool, boolean triggerEffect, boolean dropExperience) {
        var level = loadedLevel(pos, "breakNaturallyNow");
        Pos p = new Pos(pos.x(), pos.y(), pos.z());
        int state = level.getBlockState(p);
        var behavior = org.domi.furnace.server.block.BlockBehaviors.of(state);
        var nms = serverTool(tool);
        boolean result = false;
        if (org.domi.furnace.server.block.Blocks.get().blockOf(state) != AIR_BLOCK && (tool == null || preferredTool(state, nms))) {
            level.dropResources(state, p, level.getBlockEntity(p), null, nms, false);
            if (triggerEffect) {
                if (behavior instanceof org.domi.furnace.server.block.types.BaseFireBlock) level.levelEvent(null, 1009, p, 0);   // SOUND_EXTINGUISH_FIRE
                else level.levelEvent(null, 2001, p, state);                                                                  // PARTICLES_DESTROY_BLOCK
            }
            if (dropExperience) level.popExperience(p, behavior.expDrop(state, level, p, nms));
            result = true;
        }
        boolean destroyed = level.removeBlock(p, false);
        if (destroyed) behavior.destroy(level, p, state);
        if (result) {
            if (behavior instanceof org.domi.furnace.server.block.types.IceBlock ice) ice.afterDestroy(level, p, nms);
            else if (behavior instanceof org.domi.furnace.server.block.types.TurtleEggBlock egg) egg.decreaseEggs(level, p, state);
        }
        return destroyed && result;
    }

    // ------------------------------------------------------------------ 나무 생성(T-141 E5, Paper CraftRegionAccessor#generateTree)

    @Override
    public org.domi.furnace.api.world.FeaturePlacement placeFeatureNow(String configuredFeature, BlockPos pos, java.util.Random random, boolean apply) {
        java.util.Objects.requireNonNull(configuredFeature, "configuredFeature");
        var level = loadedLevel(pos, "placeFeatureNow");
        var r = level.placeFeatureWith(configuredFeature, new Pos(pos.x(), pos.y(), pos.z()),
                new org.domi.furnace.server.world.JavaRandomWorldgen(random), apply);
        if (r == null) throw new IllegalArgumentException("unknown configured feature: " + configuredFeature);
        return placement(r);
    }

    @Override
    public org.domi.furnace.api.world.FeaturePlacement growChorusPlantNow(BlockPos pos, java.util.Random random, boolean apply) {
        var level = loadedLevel(pos, "growChorusPlantNow");
        return placement(level.chorusPlantWith(new Pos(pos.x(), pos.y(), pos.z()), new org.domi.furnace.server.world.JavaRandomWorldgen(random), apply));
    }

    private org.domi.furnace.api.world.FeaturePlacement placement(org.domi.furnace.server.world.LiveFeatures.Placement r) {
        List<BlockSnapshot> out = new ArrayList<>(r.writes().size());
        for (long[] w : r.writes()) {
            out.add(new BlockSnapshot(world.dimension(), new BlockPos((int) w[0], (int) w[1], (int) w[2]),
                    ApiConvert.block((int) w[3], world.blockRegistry())));
        }
        return new org.domi.furnace.api.world.FeaturePlacement(r.placed(), out);
    }

    private static final int AIR_BLOCK = org.domi.furnace.server.block.Blocks.get().block("minecraft:air");
}
