// 청크 내부 읽기 다리(N2a) 구현 — 호환 계층의 NMS 청크 shim 이 서버 청크를 번호 단위로 읽는다(N2b-2 부터 주인 스레드 원시 쓰기도). 소유 검사는 WorldHandle.ownedRegion
// (전역 빌림 구간이면 그 region 을 빌린다)과 같다. 공유 구역을 복사하지 않는 읽기 길(sectionForRead)만 쓴다.
package org.domi.furnace.server.plugin;

import java.util.List;
import org.domi.furnace.api.internal.ChunkInternals;
import org.domi.furnace.api.internal.ChunkInternals.EntityOp;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.ChunkSection;
import org.domi.furnace.server.world.HeightmapType;
import org.domi.furnace.server.world.Region;
import org.domi.furnace.server.world.RegionLevel;
import org.domi.furnace.server.block.Pos;
import java.util.ArrayList;
import java.util.function.Consumer;
import org.domi.furnace.api.internal.ChunkInternals.AdvancementTriggerArgs;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.advancement.Criterion;
import org.domi.furnace.server.advancement.PlayerAdvancements;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.KillCredit;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.Rider;
import org.domi.furnace.server.loot.LootBlockState;
import org.domi.furnace.server.loot.LootDamageSource;
import org.domi.furnace.server.loot.LootEntity;
import org.domi.furnace.server.loot.LootStack;

final class ChunkInternalsImpl implements ChunkInternals {

    private final PluginHost host;

    ChunkInternalsImpl(PluginHost host) { this.host = host; }

    // 거울(N2b-4)을 서버 청크가 부르는 훅 — 서버 핵심은 거울을 형 없이 들고 이것만 부른다(어댑터 분리 3단계). 거울은 이 다리로만 붙으므로 클래스가 올라올 때 꽂으면 늘 먼저다.
    static {
        installMirrorOps();
    }

    /** 거울 훅을 꽂는다(여러 번 불러도 된다). 다리를 거치지 않고 거울을 붙이는 시험·벤치가 부른다. */
    static void installMirrorOps() { ChunkColumn.installMirrorOps(MirrorOps.INSTANCE); }

    private enum MirrorOps implements org.domi.furnace.server.world.ChunkMirrorOps {
        INSTANCE;

        @Override
        public boolean sync(Object mirror) { return ((ChunkMirror) mirror).sync(); }

        @Override
        public void published(Object mirror, org.domi.furnace.server.world.ChunkReadView view) { ((ChunkMirror) mirror).published(view); }

        @Override
        public void unloaded(Object mirror) { ((ChunkMirror) mirror).unloaded(); }
    }

    @Override
    public java.util.List<org.domi.furnace.api.entity.Entity> entitiesInChunkAnyThread(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        return handle(world).entitiesInChunkAnyThread(chunkX, chunkZ);
    }

    @Override
    public java.util.List<org.domi.furnace.api.entity.Entity> entitiesInBoxAnyThread(org.domi.furnace.api.world.World world, org.domi.furnace.api.world.Aabb box) {
        return handle(world).entitiesInBoxAnyThread(box);
    }

    private static WorldHandle handle(org.domi.furnace.api.world.World w) {
        if (w instanceof WorldHandle wh) return wh;
        throw new IllegalArgumentException("not a world handle created by the Furnace server: " + w);
    }

    @Override
    public int transformState(int state, int mirror, int rotation) {
        java.util.Objects.checkIndex(mirror, 3);
        java.util.Objects.checkIndex(rotation, 4);
        return org.domi.furnace.server.world.gen.structure.template.BlockStateTable.of(org.domi.furnace.server.world.BlockRegistry.load(
            "blocks/" + org.domi.furnace.api.GameVersion.RESOURCE_TAG + ".txt")).transform(state, mirror, rotation);
    }

    @Override
    public int noiseBiome(org.domi.furnace.api.world.World world, int quartX, int quartY, int quartZ) {
        return handle(world).handle().worldSource().noiseBiome(quartX, quartY, quartZ);
    }

    private org.domi.furnace.server.world.gen.WorldSource vanillaSource(org.domi.furnace.api.world.World world) {
        var source = handle(world).handle().worldSource();
        return source instanceof org.domi.furnace.server.world.gen.NoiseWorldSource n ? n.vanillaBiomeSource() : source;
    }

    @Override
    public int vanillaNoiseBiome(org.domi.furnace.api.world.World world, int quartX, int quartY, int quartZ) {
        return vanillaSource(world).noiseBiome(quartX, quartY, quartZ);
    }

    @Override
    public java.util.Set<Integer> vanillaBiomeIds(org.domi.furnace.api.world.World world) {
        var source = vanillaSource(world);
        if (source instanceof org.domi.furnace.server.world.gen.NoiseWorldSource n) return n.possibleBiomeIds();
        return java.util.Set.of(source.noiseBiome(0, 0, 0));   // 평지·디버그: 바이옴 하나
    }

    @Override
    public int minY(org.domi.furnace.api.world.World world) { return handle(world).handle().dimensionType().minY(); }

    @Override
    public int height(org.domi.furnace.api.world.World world) {
        var t = handle(world).handle().dimensionType();
        return t.maxY() - t.minY();
    }

    @Override
    public boolean isLoaded(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        return loadedAny(world, chunkX, chunkZ) != null;
    }

    @Override
    public java.util.concurrent.CompletableFuture<org.domi.furnace.api.nbt.NbtCompound> storedNbt(org.domi.furnace.api.world.World world, int kind, int chunkX, int chunkZ) {
        return handle(world).handle().readStoredAsync(storedKind(kind), chunkX, chunkZ).thenApply(t -> t == null ? null : ApiNbt.toApi(t));
    }

    private static int storedKind(int kind) {
        return switch (kind) {
            case STORED_CHUNK -> org.domi.furnace.server.world.World.STORED_CHUNK;
            case STORED_POI -> org.domi.furnace.server.world.World.STORED_POI;
            case STORED_ENTITIES -> org.domi.furnace.server.world.World.STORED_ENTITIES;
            default -> throw new IllegalArgumentException("stored kind " + kind);
        };
    }

    @Override
    public java.util.concurrent.CompletableFuture<byte[]> storedBytes(org.domi.furnace.api.world.World world, int kind, int chunkX, int chunkZ) {
        return handle(world).handle().readStoredBytesAsync(storedKind(kind), chunkX, chunkZ);
    }

    @Override
    public java.util.concurrent.CompletableFuture<Void> writeStoredBytes(org.domi.furnace.api.world.World world, int kind, int chunkX, int chunkZ, byte[] nbt) {
        return handle(world).handle().writeStoredAsync(storedKind(kind), chunkX, chunkZ, nbt);
    }

    @Override
    public boolean hasStored(org.domi.furnace.api.world.World world, int kind, int chunkX, int chunkZ) throws java.io.IOException {
        return handle(world).handle().hasStored(storedKind(kind), chunkX, chunkZ);
    }

    @Override
    public java.nio.file.Path storedRegionFile(org.domi.furnace.api.world.World world, int kind, int chunkX, int chunkZ) {
        return handle(world).handle().storedRegionFile(storedKind(kind), chunkX, chunkZ);
    }

    @Override
    public java.util.concurrent.CompletableFuture<Void> storedBarrier(org.domi.furnace.api.world.World world) {
        return handle(world).handle().ioBarrier();
    }

    @Override
    public java.util.concurrent.CompletableFuture<Void> flushStored(org.domi.furnace.api.world.World world, int kind) {
        return handle(world).handle().flushStoredAsync(storedKind(kind));
    }

    @Override
    public java.util.concurrent.CompletableFuture<StoredChunk> storedChunk(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        return handle(world).handle().readStoredViewAsync(chunkX, chunkZ).thenApply(s -> new StoredChunk(s.loaded(), s.view()));
    }

    @Override
    public boolean ownsChunk(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        WorldHandle h = handle(world);
        return h.ownedFast(chunkX, chunkZ) != null || org.domi.furnace.server.world.RegionBorrow.claimChunk(h.handle(), chunkX, chunkZ);
    }

    /**
     * 그 청크를 가진 region(로드돼 있지 않으면 null — 소유 검사 전에 본다: region 이 없는 청크에서 "다른 스레드"로 오해하지 않게).
     * 로드돼 있는데 소유 스레드가 아니면 ThreadOwnershipException.
     */
    private static Region ownedLoaded(org.domi.furnace.api.world.World world, int cx, int cz, String what) {
        WorldHandle h = handle(world);
        Region fast = h.ownedLoadedFast(cx, cz);
        if (fast != null) return fast;
        if (!h.handle().isChunkLoaded(cx, cz)) return null;
        return h.ownedRegion(new BlockPos(cx << 4, 0, cz << 4), what);
    }

    /** 소유 스레드 확인(아니면 ThreadOwnershipException) 뒤 그 청크(로드돼 있지 않으면 null). */
    private static ChunkColumn column(org.domi.furnace.api.world.World world, int cx, int cz, String what) {
        Region r = ownedLoaded(world, cx, cz, what);
        return r == null ? null : r.level().ownedColumn(cx, cz);
    }

    private static ChunkSection section(org.domi.furnace.api.world.World world, int cx, int index, int cz, String what) {
        ChunkColumn col = column(world, cx, cz, what);
        if (col == null) return null;
        int count = col.sectionCount();
        if (index < 0 || index >= count) throw new IndexOutOfBoundsException("section index " + index + " (0.." + (count - 1) + ")");
        return col.sectionForRead(index);
    }

    @Override
    public boolean stateRandomlyTicking(int stateId) {
        if (stateId < 0 || stateId >= org.domi.furnace.server.block.Blocks.get().stateCount()) return false;
        return org.domi.furnace.server.block.BlockBehaviors.of(stateId).isRandomlyTicking(stateId);
    }

    @Override
    public Object loadedChunkToken(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        return handle(world).handle().loadedChunkToken(chunkX, chunkZ);
    }

    @Override
    public int stateIdNow(org.domi.furnace.api.world.World world, int x, int y, int z) {
        ChunkColumn col = column(world, x >> 4, z >> 4, "LevelChunk#getBlockState");
        return col == null ? -1 : col.getBlock(x & 15, y, z & 15);
    }

    @Override
    public int[] sectionStatesNow(org.domi.furnace.api.world.World world, int chunkX, int sectionIndex, int chunkZ) {
        ChunkSection s = section(world, chunkX, sectionIndex, chunkZ, "LevelChunkSection#getStates");
        return s == null ? null : s.blocks();   // 새 배열(scratch 면 그 사본)
    }

    @Override
    public ChunkInternals.PackedStates sectionStatesPackedNow(org.domi.furnace.api.world.World world, int chunkX, int sectionIndex, int chunkZ) {
        ChunkSection s = section(world, chunkX, sectionIndex, chunkZ, "PalettedContainer.data");
        return s == null ? null : s.blocksPacked();   // 사본(scratch 가 열려 있으면 null)
    }

    @Override
    public int sectionNonAirNow(org.domi.furnace.api.world.World world, int chunkX, int sectionIndex, int chunkZ) {
        ChunkSection s = section(world, chunkX, sectionIndex, chunkZ, "LevelChunkSection#hasOnlyAir");
        if (s == null) return -1;
        if (!s.scratchOpen()) return s.nonAirCount();
        int n = 0;   // scratch 가 열린 동안은 센 값이 낡을 수 있다 — 칸을 센다
        for (int v : s.blocks()) if (!ChunkSection.isAir(v)) n++;
        return n;
    }

    @Override
    public boolean sectionRandomlyTickingNow(org.domi.furnace.api.world.World world, int chunkX, int sectionIndex, int chunkZ) {
        ChunkSection s = section(world, chunkX, sectionIndex, chunkZ, "LevelChunkSection#isRandomlyTicking");
        return s != null && s.isRandomlyTicking();
    }

    @Override
    public int sectionRandomTickingPartsNow(org.domi.furnace.api.world.World world, int chunkX, int sectionIndex, int chunkZ) {
        ChunkSection s = section(world, chunkX, sectionIndex, chunkZ, "LevelChunkSection#isRandomlyTickingBlocks/Fluids");
        return s == null ? 0 : s.randomTickingParts();
    }

    @Override
    public int[] sectionBiomesNow(org.domi.furnace.api.world.World world, int chunkX, int sectionIndex, int chunkZ) {
        ChunkSection s = section(world, chunkX, sectionIndex, chunkZ, "LevelChunkSection#getBiomes");
        return s == null ? null : s.biomes();
    }

    @Override
    public List<String> biomeKeys() {
        var w = host.core().worlds().isEmpty() ? null : host.core().worlds().get(0);
        WorldHandle h = w == null ? null : host.worldHandle(w.dimension());
        if (h != null) return h.biomeKeyList();
        // 월드 전(load: STARTUP 플러그인 — 바이옴 레지스트리를 늦게 고치는 Terra 등): 서버 동기화 레지스트리
        var regs = host.core().registries();
        return regs != null ? regs.entries(GameRegistryStore.BIOME_REGISTRY)
                : org.domi.furnace.server.net.registry.RegistrySet.current().entries(GameRegistryStore.BIOME_REGISTRY);
    }

    @Override
    public int firstAvailableNow(org.domi.furnace.api.world.World world, String heightmap, int x, int z) {
        HeightmapType type = HeightmapType.byKey(heightmap.toLowerCase(java.util.Locale.ROOT));
        if (type == null) throw new IllegalArgumentException("unknown heightmap: " + heightmap);
        Region r = ownedLoaded(world, x >> 4, z >> 4, "Heightmap#getFirstAvailable");
        return r == null ? Integer.MIN_VALUE : r.heightAt(type, x, z);
    }

    @Override
    public boolean markUnsavedNow(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        Region r = ownedLoaded(world, chunkX, chunkZ, "ChunkAccess#setUnsaved");
        ChunkPos cp = new ChunkPos(chunkX, chunkZ);
        if (r == null || !r.chunkLoaded(cp)) return false;
        r.markChunkChanged(cp);
        return true;
    }

    @Override
    public int fullChunkStatusNow(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        Region r = ownedLoaded(world, chunkX, chunkZ, "LevelChunk#getFullStatus");
        return r == null || !r.chunkLoaded(new ChunkPos(chunkX, chunkZ)) ? -1 : r.fullChunkStatus(chunkX, chunkZ);
    }

    @Override
    public boolean setBlockNow(org.domi.furnace.api.world.World world, int x, int y, int z, int stateId, int flags, int maxUpdateDepth) {
        Region fast = handle(world).ownedLoadedFast(x >> 4, z >> 4);
        if (fast != null) return fast.level().setBlock(new Pos(x, y, z), stateId, flags, maxUpdateDepth);
        org.domi.furnace.server.world.RegionBorrow.loadChunkForPrimary(handle(world).handle(), x >> 4, z >> 4);   // Paper: 주 스레드의 setBlock 은 안 올라온 청크를 올린다
        Region r = ownedLoaded(world, x >> 4, z >> 4, "Level#setBlock");
        RegionLevel lv = r == null || !r.chunkLoaded(new ChunkPos(x >> 4, z >> 4)) ? null : r.level();
        return lv != null && lv.setBlock(new Pos(x, y, z), stateId, flags, maxUpdateDepth);
    }

    /** 플러그인이 보내는 지옥문 이동의 계획(이벤트는 이미 끝났다). 갈 수 없는 월드면 null. */
    private static org.domi.furnace.server.entity.PortalTravel netherPlan(org.domi.furnace.server.block.ChunkLevel level, org.domi.furnace.server.entity.Traveler t, EntityEdit.NetherTravel n) {
        var travel = level.dimensionTravel();
        if (travel == null || !travel.isLevelEnabled(n.dimension())
                || !(org.domi.furnace.server.block.B.behavior(org.domi.furnace.server.block.B.defaultState(org.domi.furnace.server.block.B.id("nether_portal")))
                        instanceof org.domi.furnace.server.block.types.NetherPortalBlock portal)) return null;
        var plan = portal.prepareTravel(level, t, new Pos(n.entryX(), n.entryY(), n.entryZ()), n.dimension());
        if (plan == null) return null;
        return plan.redirect().apply(new org.domi.furnace.server.entity.PortalTravel.Exit(n.dimension(), n.x(), n.y(), n.z(), plan.exit().yaw(), plan.exit().pitch(),
                n.searchRadius(), n.canCreate(), n.creationRadius()));
    }

    /** 충돌 다리의 문맥 엔티티(서버 Entity·Player). null 이면 null(빈 문맥). */
    private static org.domi.furnace.server.entity.Rider rider(org.domi.furnace.api.entity.Entity entity, String what) {
        if (entity == null) return null;
        Object internal;
        try {
            internal = PluginHost.currentInternals().entityNow(entity, Object.class);
        } catch (IllegalStateException e) {
            throw new IllegalArgumentException(what + ": " + e.getMessage(), e);   // 사라진 엔티티
        }
        return internal instanceof org.domi.furnace.server.entity.Rider r ? r : null;
    }

    private static org.domi.furnace.server.entity.AABB aabb(double[] box) {
        return new org.domi.furnace.server.entity.AABB(box[0], box[1], box[2], box[3], box[4], box[5]);
    }

    @Override
    public void blockCollisionsNow(org.domi.furnace.api.world.World world, org.domi.furnace.api.entity.Entity entity, double[] box,
                                   BlockCollisionSink sink, java.util.function.LongConsumer unloaded) {
        WorldHandle h = handle(world);
        if (!Double.isFinite(box[0] + box[1] + box[2] + box[3] + box[4] + box[5])) return;
        // Paper CollisionUtil 과 같은 칸 범위(1e-7 넓힘 ±1)의 청크 — 높이 범위가 월드 밖이면 청크를 보지 않고 끝, 불러오지 않은 것은 먼저 알린다
        int x0 = (int) Math.floor(box[0] - 1.0E-7) - 1, x1 = (int) Math.floor(box[3] + 1.0E-7) + 1;
        int z0 = (int) Math.floor(box[2] - 1.0E-7) - 1, z1 = (int) Math.floor(box[5] + 1.0E-7) + 1;
        Region r = h.ownedRegion(new BlockPos(x0 + 1, 0, z0 + 1), "CollisionUtil#getCollisions");
        if (r == null || r.level() == null) return;
        var lv = r.level();
        int y0 = Math.max(lv.minBuildHeight() - 1, (int) Math.floor(box[1] - 1.0E-7) - 1);
        int y1 = Math.min(lv.maxBuildHeight(), (int) Math.floor(box[4] + 1.0E-7) + 1);
        if (y0 > y1) return;
        for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
            for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) {
                if (!h.handle().isChunkLoaded(cx, cz)) unloaded.accept((long) cx & 0xFFFFFFFFL | ((long) cz & 0xFFFFFFFFL) << 32);   // ChunkPos.asLong
            }
        }
        lv.scanCollisions(aabb(box), rider(entity, "CollisionUtil#getCollisions"), (x, y, z, shape) -> {
            org.domi.furnace.server.block.Shape moved = shape.move(x, y, z);
            double[] boxes = new double[moved.boxCount() * 6];
            for (int i = 0; i < boxes.length; i++) boxes[i] = moved.boxValue(i / 6, i % 6);
            return sink.accept(x, y, z, lv.getBlockState(new Pos(x, y, z)), boxes);
        });
    }

    @Override
    public List<org.domi.furnace.api.entity.Entity> entityCollidersNow(org.domi.furnace.api.world.World world, org.domi.furnace.api.entity.Entity self,
                                                                         double[] box) {
        WorldHandle h = handle(world);
        if (!Double.isFinite(box[0] + box[1] + box[2] + box[3] + box[4] + box[5])) return List.of();
        Region r = h.ownedRegion(new BlockPos((int) Math.floor(box[0]), 0, (int) Math.floor(box[2])), "CollisionUtil#getEntityHardCollisions");
        if (r == null || r.level() == null) return List.of();
        List<org.domi.furnace.api.entity.Entity> out = new java.util.ArrayList<>();
        r.level().entityColliders(rider(self, "CollisionUtil#getEntityHardCollisions"), aabb(box), o -> out.add(h.apiEntity(o)));
        return out;
    }

    @Override
    public org.domi.furnace.api.world.RaidInfo raidNearNow(org.domi.furnace.api.world.World world, int x, int y, int z, int distSqr) {
        return handle(world).raidNearNow(new BlockPos(x, y, z), distSqr);
    }

    @Override
    public Object raidCallNow(org.domi.furnace.api.world.RaidAccess raid, ChunkInternals.RaidCall c) {
        return RaidCalls.call(((RaidAccessImpl) raid).raid(), c);
    }

    @Override
    public Object dragonFightFieldNow(org.domi.furnace.api.world.DragonFightAccess fight, String field) { return DragonFightCalls.read(((DragonFightAccessImpl) fight).fight(), field); }

    @Override
    public void dragonFightFieldNow(org.domi.furnace.api.world.DragonFightAccess fight, String field, Object value) {
        DragonFightCalls.write(((DragonFightAccessImpl) fight).fight(), field, value);
    }

    @Override
    public Object dragonFightCallNow(org.domi.furnace.api.world.DragonFightAccess fight, ChunkInternals.DragonFightCall c) {
        return DragonFightCalls.call(((DragonFightAccessImpl) fight).fight(), c);
    }

    @Override
    public Object raidOutsideNow(org.domi.furnace.api.world.World world, int id, BlockPos center, org.domi.furnace.api.nbt.NbtCompound tag,
                                 java.util.concurrent.atomic.AtomicReference<Object> view) {
        return handle(world).raidOutsideNow(id, center, tag, view);
    }

    @Override
    public void raidOutsideEditNow(org.domi.furnace.api.world.World world, Object raid, java.util.function.Consumer<org.domi.furnace.api.world.RaidAccess> edit) {
        handle(world).raidOutsideEditNow((org.domi.furnace.server.world.raid.Raid) raid, edit);
    }

    @Override
    public Object raiderOutsideRaidNow(org.domi.furnace.api.entity.Entity raider) {
        var raid = PluginHost.currentInternals().entityNow(raider, org.domi.furnace.server.entity.Raider.class).getCurrentRaid();
        return raid == null || raid.outsideView() == null ? null : raid.outsideView().get();
    }

    @Override
    public Object raidsCallNow(org.domi.furnace.api.world.World world, String op) { return handle(world).raidsCallNow(op); }

    /** 플러그인이 넣은 틱 대상을 서버 틱 목록의 칸으로. */
    private record PluginTickerEntry(ChunkInternals.PluginTicker ticker) implements org.domi.furnace.server.block.ChunkLevel.ExtraTicker {
        @Override
        public Pos pos() { return new Pos(ticker.x(), ticker.y(), ticker.z()); }

        @Override
        public boolean removed() { return ticker.removed(); }

        @Override
        public void tick() { ticker.tick(); }

        @Override
        public String toString() { return ticker.toString(); }
    }

    @Override
    public java.util.concurrent.CompletableFuture<List<ChunkInternals.TickerInfo>> blockEntityTickers(org.domi.furnace.api.world.World world) {
        var parts = new java.util.concurrent.ConcurrentLinkedQueue<List<ChunkInternals.TickerInfo>>();
        var fs = handle(world).handle().forEachRegionOwnedNow(r -> {
            List<ChunkInternals.TickerInfo> mine = new java.util.ArrayList<>(r.level().tickerCount());
            r.level().forEachTicker(be -> mine.add(new ChunkInternals.TickerInfo(be.pos().x(), be.pos().y(), be.pos().z(), be.type(), null)),
                    t -> {
                        var plugin = ((PluginTickerEntry) t).ticker();
                        mine.add(new ChunkInternals.TickerInfo(plugin.x(), plugin.y(), plugin.z(), null, plugin));
                    });
            parts.add(mine);
        });
        return java.util.concurrent.CompletableFuture.allOf(fs.toArray(new java.util.concurrent.CompletableFuture[0]))
                .thenApply(v -> parts.stream().flatMap(List::stream).toList());
    }

    @Override
    public boolean addBlockEntityTickerNow(org.domi.furnace.api.world.World world, ChunkInternals.PluginTicker ticker) {
        Region r = ownedLoaded(world, ticker.x() >> 4, ticker.z() >> 4, "Level#addBlockEntityTicker");
        if (r == null) return false;
        r.level().addExtraTicker(new PluginTickerEntry(ticker));
        return true;
    }

    @Override
    public boolean markLightChangedNow(org.domi.furnace.api.world.World world, int chunkX, int sectionY, int chunkZ, boolean sky) {
        Region r = ownedLoaded(world, chunkX, chunkZ, "ChunkHolder#sectionLightChanged");
        if (r == null) return false;
        r.level().markSectionLight(chunkX, sectionY, chunkZ, sky);
        return true;
    }

    @Override
    public boolean pendingChangesNow(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        Region r = ownedLoaded(world, chunkX, chunkZ, "ChunkHolder#needsBroadcastChanges");
        return r != null && r.level().hasPendingChanges(chunkX, chunkZ);
    }

    @Override
    public org.domi.furnace.api.world.RaidInfo raidStartNow(org.domi.furnace.api.world.World world, java.util.UUID player, BlockPos pos) {
        return handle(world).raidStartNow(player, pos);
    }

    @Override
    public ChunkInternals.ChunkStructures chunkStructuresNow(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        ChunkColumn col = column(world, chunkX, chunkZ, "ChunkAccess#getAllStarts");
        if (col == null) return null;
        var cs = col.structures();
        var own = cs.ownStarts();
        List<org.domi.furnace.api.world.StructureStartInfo> starts = new java.util.ArrayList<>(own.length);
        int[] refs = new int[own.length];
        for (int i = 0; i < own.length; i++) {
            starts.add(WorldHandle.startInfo(own[i]));
            refs[i] = cs.referencesOf(own[i]);
        }
        java.util.Map<String, long[]> references = new java.util.LinkedHashMap<>();
        cs.references().forEach((k, v) -> references.put(k, v.clone()));
        return new ChunkInternals.ChunkStructures(starts, refs, references);
    }

    @Override
    public org.domi.furnace.api.nbt.NbtCompound structureStartNow(org.domi.furnace.api.world.World world, int chunkX, int chunkZ, String structure) {
        ChunkColumn col = column(world, chunkX, chunkZ, "StructureStart#getPieces");
        var tag = col == null ? null : col.structures().startNbt(structure);
        return tag == null ? null : ApiNbt.toApi(tag);
    }

    @Override
    public <T> T withoutPoiUpdatesNow(org.domi.furnace.api.world.World world, int x, int z, java.util.function.Supplier<T> action) {
        RegionLevel lv = ownedLevel(world, x, z, "Level#preventPoiUpdated");
        if (lv == null) return action.get();
        boolean before = lv.preventPoiUpdated;
        lv.preventPoiUpdated = true;
        try {
            return action.get();
        } finally {
            lv.preventPoiUpdated = before;
        }
    }

    @Override
    public boolean fluidTickNow(org.domi.furnace.api.world.World world, int x, int y, int z, org.domi.furnace.api.world.FluidData fluid) {
        int f = packedFluid(fluid);
        Region r = ownedLoaded(world, x >> 4, z >> 4, "FluidState#tick");
        RegionLevel lv = r == null || !r.chunkLoaded(new ChunkPos(x >> 4, z >> 4)) ? null : r.level();
        if (lv == null) return false;
        org.domi.furnace.server.block.FluidTicker.tick(lv, new Pos(x, y, z), f);
        return true;
    }

    /** API 유체 값 → 서버 유체 값(종류 | 양 << 3 | 떨어짐 << 7, Fluids 와 같은 꼴). */
    static int packedFluid(org.domi.furnace.api.world.FluidData fluid) {
        int t = switch (fluid.type()) {
            case "minecraft:empty" -> org.domi.furnace.server.block.Fluids.EMPTY;
            case "minecraft:flowing_water" -> org.domi.furnace.server.block.Fluids.T_FLOWING_WATER;
            case "minecraft:water" -> org.domi.furnace.server.block.Fluids.T_WATER;
            case "minecraft:flowing_lava" -> org.domi.furnace.server.block.Fluids.T_FLOWING_LAVA;
            case "minecraft:lava" -> org.domi.furnace.server.block.Fluids.T_LAVA;
            default -> throw new IllegalArgumentException("unknown fluid: " + fluid.type());
        };
        if (t == org.domi.furnace.server.block.Fluids.EMPTY) return org.domi.furnace.server.block.Fluids.EMPTY;
        if (fluid.amount() < 1 || fluid.amount() > 8) throw new IllegalArgumentException("fluid amount out of range: " + fluid.amount());
        return t | fluid.amount() << 3 | (fluid.falling() ? 1 << 7 : 0);
    }

    @Override
    public boolean blockTickNow(org.domi.furnace.api.world.World world, int x, int y, int z, int stateId, java.util.random.RandomGenerator random) {
        checkState(stateId);
        java.util.Objects.requireNonNull(random, "random");
        Region r = ownedLoaded(world, x >> 4, z >> 4, "BlockState#tick");
        RegionLevel lv = r == null || !r.chunkLoaded(new ChunkPos(x >> 4, z >> 4)) ? null : r.level();
        if (lv == null) return false;
        org.domi.furnace.server.block.BlockBehaviors.of(stateId).tick(stateId, lv, new Pos(x, y, z), new CallerRandom(random));
        return true;
    }

    /** 부른 쪽 난수를 서버 블록 동작의 난수로(값은 부른 쪽 난수열 그대로). */
    private record CallerRandom(java.util.random.RandomGenerator r) implements org.domi.furnace.server.block.RandomSource {
        public int nextInt() { return r.nextInt(); }

        public int nextInt(int bound) { return r.nextInt(bound); }

        public long nextLong() { return r.nextLong(); }

        public float nextFloat() { return r.nextFloat(); }

        public double nextDouble() { return r.nextDouble(); }

        public boolean nextBoolean() { return r.nextBoolean(); }

        public double nextGaussian() { return r.nextGaussian(); }
    }

    @Override
    public boolean dispenseNow(org.domi.furnace.api.world.World world, int x, int y, int z) {
        RegionLevel lv = ownedLevel(world, x, z, "Dispenser#dispense");
        if (lv == null) return false;
        Pos pos = new Pos(x, y, z);
        int state = lv.getBlockState(pos);
        if (!(org.domi.furnace.server.block.BlockBehaviors.of(state) instanceof org.domi.furnace.server.block.types.DispenserBlock dispenser)) return false;
        dispenser.dispenseFrom(lv, state, pos);
        return true;
    }

    @Override
    public boolean tryShriekNow(org.domi.furnace.api.world.World world, int x, int y, int z, org.domi.furnace.api.entity.Player player) {
        RegionLevel lv = ownedLevel(world, x, z, "SculkShrieker#tryShriek");
        if (lv == null || !(lv.getBlockEntity(new Pos(x, y, z)) instanceof org.domi.furnace.server.block.entity.SculkShriekerBlockEntity shrieker)) return false;
        if (player != null) shrieker.tryShriek(lv, (org.domi.furnace.server.entity.Player) ((PlayerHandle) player).handle());
        return true;
    }

    @Override
    public int signalWithoutWiresNow(org.domi.furnace.api.world.World world, int x, int y, int z) {
        RegionLevel lv = ownedLevel(world, x, z, "Level#getBestNeighborSignal");
        return lv == null ? 0 : org.domi.furnace.server.block.types.RedStoneWireBlock.signalWithoutWires(lv, new Pos(x, y, z));
    }

    @Override
    public boolean bloomNow(org.domi.furnace.api.world.World world, int x, int y, int z, int cx, int cy, int cz, int charge) {
        RegionLevel lv = ownedLevel(world, x, z, "SculkCatalyst#bloom");
        Pos pos = new Pos(x, y, z);
        if (lv == null || !(lv.getBlockEntity(pos) instanceof org.domi.furnace.server.block.entity.SculkCatalystBlockEntity catalyst)) return false;
        org.domi.furnace.server.block.entity.SculkCatalystBlockEntity.bloom(lv, pos, lv.getBlockState(pos), lv.random());
        catalyst.getSculkSpreader().addCursors(lv, new Pos(cx, cy, cz), charge);
        return true;
    }

    /** 월드 생성기마다 훅 없는 바닐라 사본 하나(만드는 값이 커서 다시 쓴다). */
    private final java.util.Map<org.domi.furnace.server.world.gen.NoiseWorldSource, org.domi.furnace.server.world.gen.NoiseWorldSource> vanillaCopies =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    @Override
    public java.util.Map<String, Long> featureSeeds(org.domi.furnace.api.world.World world) {
        var noise = org.domi.furnace.server.world.gen.NoiseWorldSource.of(handle(world).handle().worldSource());
        return noise == null ? java.util.Map.of() : noise.featureSeeds();
    }

    @Override
    public org.domi.furnace.api.world.BlockData[] vanillaChunkBlocks(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        WorldHandle h = handle(world);
        var src = h.handle().worldSource();
        if (src instanceof org.domi.furnace.server.world.gen.AnvilWorldSource a) src = a.base();
        if (src instanceof org.domi.furnace.server.world.gen.ScratchWorldSource t) src = t.base();
        var col = src instanceof org.domi.furnace.server.world.gen.NoiseWorldSource noise
                ? vanillaCopies.computeIfAbsent(noise, n -> {
                    var copy = n.freshCopy(n.seed());
                    copy.generationHooks(null);
                    return copy;
                }).generateDetached(chunkX, chunkZ)
                : src.generate(chunkX, chunkZ);
        int minY = minY(world), height = height(world);
        var out = new org.domi.furnace.api.world.BlockData[height * 256];
        var blocks = h.handle().blockRegistry();
        int top = Math.min(minY + height, col.maxY() + 1);
        for (int y = Math.max(minY, col.minY()); y < top; y++) {
            for (int i = 0; i < 256; i++) {
                int state = col.getBlock(i & 15, y, i >> 4);
                if (state != 0) out[(y - minY) << 8 | i] = ApiConvert.block(state, blocks);
            }
        }
        return out;
    }

    @Override
    public byte[] itemStackWireBytes(org.domi.furnace.api.item.ItemStack stack) {
        io.netty.buffer.ByteBuf b = io.netty.buffer.Unpooled.buffer();
        try {
            org.domi.furnace.server.item.ItemStackCodecs.writeStack(b, ApiConvert.item(stack));
            byte[] out = new byte[b.readableBytes()];
            b.readBytes(out);
            return out;
        } finally {
            b.release();
        }
    }

    @Override
    public ItemWire readItemStackWire(java.nio.ByteBuffer src) {
        io.netty.buffer.ByteBuf b = io.netty.buffer.Unpooled.wrappedBuffer(src.duplicate());
        org.domi.furnace.server.entity.ItemStack s = org.domi.furnace.server.item.ItemStackCodecs.readStack(b);
        return new ItemWire(apiItem(s), b.readerIndex());
    }

    private static HeightmapType heightmapType(String key) {
        HeightmapType type = HeightmapType.byKey(key.toLowerCase(java.util.Locale.ROOT));
        if (type == null) throw new IllegalArgumentException("unknown heightmap: " + key);
        return type;
    }

    private static void checkState(int stateId) {
        if (stateId < 0 || stateId >= org.domi.furnace.server.block.Blocks.get().stateCount()) {
            throw new IllegalArgumentException("block state id out of range: " + stateId);
        }
    }

    private static int checkSection(ChunkColumn col, int index) {
        int count = col.sectionCount();
        if (index < 0 || index >= count) throw new IndexOutOfBoundsException("section index " + index + " (0.." + (count - 1) + ")");
        return index;
    }

    @Override
    public int setSectionStateRawNow(org.domi.furnace.api.world.World world, int chunkX, int sectionIndex, int chunkZ, int cellIndex, int stateId,
                                     boolean vanillaCounts) {
        if (cellIndex < 0 || cellIndex >= 4096) throw new IllegalArgumentException("section cell index out of range: " + cellIndex);
        checkState(stateId);
        ChunkColumn col = column(world, chunkX, chunkZ, "LevelChunkSection#setBlockState");
        if (col == null) return -1;
        return col.setSectionStateRaw(checkSection(col, sectionIndex), cellIndex, stateId, vanillaCounts);
    }

    @Override
    public int setSectionBiomeRawNow(org.domi.furnace.api.world.World world, int chunkX, int sectionIndex, int chunkZ, int cellIndex, int biomeId) {
        if (cellIndex < 0 || cellIndex >= 64) throw new IllegalArgumentException("biome cell index out of range: " + cellIndex);
        int biomes = biomeKeys().size();
        if (biomeId < 0 || (biomes > 0 && biomeId >= biomes)) throw new IllegalArgumentException("biome id out of range: " + biomeId);
        ChunkColumn col = column(world, chunkX, chunkZ, "PalettedContainer#set (biomes)");
        if (col == null) return -1;
        return col.setSectionBiomeRaw(checkSection(col, sectionIndex), cellIndex, biomeId);
    }

    @Override
    public int[] sectionCountsNow(org.domi.furnace.api.world.World world, int chunkX, int sectionIndex, int chunkZ) {
        ChunkColumn col = column(world, chunkX, chunkZ, "LevelChunkSection count");
        return col == null ? null : col.sectionVanillaCounts(checkSection(col, sectionIndex));
    }

    @Override
    public long inhabitedTimeNow(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        ChunkColumn col = column(world, chunkX, chunkZ, "ChunkAccess#getInhabitedTime");
        return col == null ? -1L : col.inhabitedTime();
    }

    @Override
    public boolean setInhabitedTimeNow(org.domi.furnace.api.world.World world, int chunkX, int chunkZ, long ticks) {
        ChunkColumn col = column(world, chunkX, chunkZ, "ChunkAccess#setInhabitedTime");
        if (col == null) return false;
        col.setInhabitedTime(ticks);
        return true;
    }

    @Override
    public org.domi.furnace.api.nbt.NbtCompound loadedChunkNbtNow(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        ChunkColumn col = column(world, chunkX, chunkZ, "ChunkSerializer#write");
        if (col == null) return null;
        var t = handle(world).handle().serializeLoadedChunk(col, chunkX, chunkZ);
        return t == null ? null : ApiNbt.toApi(t);
    }

    @Override
    public boolean setSectionCountsNow(org.domi.furnace.api.world.World world, int chunkX, int sectionIndex, int chunkZ,
                                       int nonEmptyBlockCount, int tickingBlockCount, int tickingFluidCount) {
        ChunkColumn col = column(world, chunkX, chunkZ, "LevelChunkSection count assignment");
        if (col == null) return false;
        col.setSectionVanillaCounts(checkSection(col, sectionIndex), nonEmptyBlockCount, tickingBlockCount, tickingFluidCount);
        return true;
    }

    @Override
    public int setHeightmapRawNow(org.domi.furnace.api.world.World world, int chunkX, int chunkZ, String heightmap, long[] raw) {
        HeightmapType type = heightmapType(heightmap);
        java.util.Objects.requireNonNull(raw, "raw");
        ChunkColumn col = column(world, chunkX, chunkZ, "Heightmap#setRawData");
        if (col == null) return -1;
        boolean ok = col.setHeightmapRaw(type, raw.clone());
        if (!ok) {
            org.slf4j.LoggerFactory.getLogger(ChunkInternalsImpl.class).warn("Ignoring heightmap data for chunk [{}, {}], size does not match; expected: {}, got: {}",
                    chunkX, chunkZ, col.heightmapRawLength(), raw.length);
        }
        return ok ? 1 : 0;
    }

    @Override
    public int updateHeightmapNow(org.domi.furnace.api.world.World world, String heightmap, int x, int y, int z, int stateId) {
        HeightmapType type = heightmapType(heightmap);
        checkState(stateId);
        ChunkColumn col = column(world, x >> 4, z >> 4, "Heightmap#update");
        if (col == null) return -1;
        return col.heightmapUpdate(type, x & 15, y, z & 15, stateId) ? 1 : 0;
    }

    @Override
    public int setBlockStateNow(org.domi.furnace.api.world.World world, int x, int y, int z, int stateId, boolean moved) {
        return setBlockStateNow(world, x, y, z, stateId, moved, true);
    }

    @Override
    public int setBlockStateNow(org.domi.furnace.api.world.World world, int x, int y, int z, int stateId, boolean moved, boolean doPlace) {
        Region r = ownedLoaded(world, x >> 4, z >> 4, "LevelChunk#setBlockState");
        RegionLevel lv = r == null || !r.chunkLoaded(new ChunkPos(x >> 4, z >> 4)) ? null : r.level();
        return lv == null ? -1 : lv.setBlockStateInChunkOnly(new Pos(x, y, z), stateId, moved, doPlace);
    }

    private static final String[] EFFECT_NAMES = {"Level#sendBlockUpdated", "ServerChunkCache#blockChanged", "Level#updateNeighborsAt",
            "Level#updateNeighbourForOutputSignal", "Level#onBlockStateChange", "BlockState#onPlace", "BlockState#handleNeighborChanged",
            "BlockState#updateNeighbourShapes", "BlockState#updateIndirectNeighbourShapes", "BlockState#triggerEvent", "Block#updateFromNeighbourShapes",
            "Level#scheduleTick(Block)", "Level#scheduleTick(Fluid)",
            "PoiManager#add", "PoiManager#remove",
            "LevelTicks#hasScheduledTick(Block)", "LevelTicks#willTickThisTick(Block)", "LevelTicks#hasScheduledTick(Fluid)", "LevelTicks#willTickThisTick(Fluid)",
            "ServerLevel#blockEvent", "ServerLevel#clearBlockEvents",
            "NeighborUpdater#updateNeighborsAtExceptFromFacing", "NeighborUpdater#neighborChanged", "NeighborUpdater#neighborChanged(BlockState)", "NeighborUpdater#shapeUpdate"};

    /** T-204: 쪼갠 Level.setBlock 조각 — 서버 setBlock 과 같은 코드(ChunkLevel·BlockBehavior·B). */
    @Override
    public boolean blockEffectInert(int kind, int a, int b) {
        int bit = switch (kind) {
            case EFFECT_NEIGHBOR_CHANGED -> org.domi.furnace.server.block.BlockBehaviors.NEIGHBOR_INERT;
            case EFFECT_INDIRECT_SHAPES -> org.domi.furnace.server.block.BlockBehaviors.SHAPE_INERT;
            case EFFECT_ON_PLACE -> org.domi.furnace.server.block.BlockBehaviors.PLACE_INERT;
            case EFFECT_POI -> 0;
            default -> -1;
        };
        if (bit < 0) return false;
        int n = org.domi.furnace.server.block.Blocks.get().stateCount();
        if (a < 0 || a >= n || kind != EFFECT_INDIRECT_SHAPES && (b < 0 || b >= n)) return false;
        if (kind == EFFECT_POI) return org.domi.furnace.server.world.poi.PoiTypes.forState(a) == org.domi.furnace.server.world.poi.PoiTypes.forState(b);
        return (org.domi.furnace.server.block.BlockBehaviors.inert(a) & bit) != 0;
    }

    @Override
    public boolean neighbourShapesQuiet(org.domi.furnace.api.world.World world, int x, int y, int z) {
        Region r = handle(world).ownedFast(x >> 4, z >> 4);
        return r != null && r.level().neighbourShapesQuiet(x, y, z);
    }

    @Override
    public Object ownedChunkShim(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        ChunkColumn c = ownedColumnFast(world, chunkX, chunkZ);
        return c == null ? null : c.viewHolder();
    }

    @Override
    public Object ownedColumn(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) { return ownedColumnFast(world, chunkX, chunkZ); }

    @Override
    public int ownedBlockState(org.domi.furnace.api.world.World world, int x, int y, int z) {
        if (!(world instanceof WorldHandle h)) return -1;
        ChunkColumn c = h.hintedColumn(x >> 4, z >> 4);
        if (c != null && !c.mirrorPending() && h.inHeight(y)) return c.getBlock(x & 15, y, z & 15);   // 청크를 한 번만 찾는다
        Region r = h.ownedLoadedFast(x >> 4, z >> 4);
        return r == null ? -1 : r.level().getBlockState(x, y, z);
    }

    @Override
    public Object columnShim(Object column) { return ((ChunkColumn) column).viewHolder(); }

    @Override
    public int columnVanillaState(Object column, int x, int y, int z) {
        ChunkColumn c = (ChunkColumn) column;
        return c.sectionVanillaHasOnlyAir(y) ? 0 : c.getBlock(x & 15, y, z & 15);
    }

    /** 이 스레드가 가진 region 의 컬럼을 한 번만 찾아서(다른 region 이거나 안 올라왔으면 null). */
    private static ChunkColumn ownedColumnFast(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        WorldHandle h = handle(world);
        ChunkColumn c = h.hintedColumn(chunkX, chunkZ);
        if (c != null) return c;
        Region r = h.ownedFast(chunkX, chunkZ);
        return r == null ? null : r.level().ownedColumn(chunkX, chunkZ);
    }

    @Override
    public int ownedChunkShims(org.domi.furnace.api.world.World world, int chunkX, int chunkZ, int radius, Object[] out) {
        Region r = handle(world).ownedLoadedFast(chunkX, chunkZ);
        if (r == null) return -1;
        RegionLevel lv = r.level();
        int missing = 0, i = 0;
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++, i++) {
                ChunkColumn c = lv.ownedColumn(chunkX + dx, chunkZ + dz);
                if (c == null) missing |= 1 << i;
                else out[i] = c.viewHolder();
            }
        }
        return missing;
    }

    @Override
    public int blockEffectNow(org.domi.furnace.api.world.World world, int kind, int x, int y, int z, int a, int b, int c, long other) {
        if (kind < 0 || kind >= EFFECT_NAMES.length) throw new IllegalArgumentException("unknown block effect " + kind);
        RegionLevel lv = ownedLevel(world, x, z, EFFECT_NAMES[kind]);
        if (lv == null) return -1;
        if (kind == EFFECT_SCHEDULE_FLUID_TICK || kind == EFFECT_SCHEDULE_BLOCK_TICK) {
            if (c < -3 || c > 3) throw new IllegalArgumentException("tick priority out of range: " + c);
            Pos p = new Pos(x, y, z);
            if (kind == EFFECT_SCHEDULE_BLOCK_TICK) {
                checkState(a);
                lv.scheduleTick(p, org.domi.furnace.server.block.B.block(a), b, c);
            } else {
                if (a < 0 || a > 4) throw new IllegalArgumentException("unknown fluid type " + a);
                lv.scheduleFluidTick(p, a, b, c);
            }
            return 0;
        }
        if (kind >= EFFECT_HAS_BLOCK_TICK && kind <= EFFECT_WILL_FLUID_TICK) {
            Pos p = new Pos(x, y, z);
            boolean will = kind == EFFECT_WILL_BLOCK_TICK || kind == EFFECT_WILL_FLUID_TICK;
            if (kind == EFFECT_HAS_BLOCK_TICK || kind == EFFECT_WILL_BLOCK_TICK) {
                checkState(a);
                int block = org.domi.furnace.server.block.B.block(a);
                return (will ? lv.willTickThisTick(p, block) : lv.hasScheduledTick(p, block)) ? 1 : 0;
            }
            if (a < 0 || a > 4) throw new IllegalArgumentException("unknown fluid type " + a);
            return (will ? lv.willFluidTickThisTick(p, a) : lv.hasScheduledFluidTick(p, a)) ? 1 : 0;
        }
        if (kind == EFFECT_CLEAR_BLOCK_EVENTS) {
            if (a >> 4 != x >> 4 || c >> 4 != z >> 4) throw new IllegalArgumentException("the box must stay in one chunk");
            lv.clearBlockEvents(x, y, z, a, b, c);
            return 0;
        }
        if (kind == EFFECT_BLOCK_EVENT) {
            checkState(a);
            lv.blockEvent(new Pos(x, y, z), org.domi.furnace.server.block.B.block(a), b, c);
            return 0;
        }
        if (kind == EFFECT_POI_ADD || kind == EFFECT_POI_REMOVE) {
            Pos p = new Pos(x, y, z);
            if (kind == EFFECT_POI_REMOVE) lv.poiManager().remove(p);
            else {
                var types = org.domi.furnace.server.world.poi.PoiTypes.all();
                if (a < 0 || a >= types.size()) throw new IllegalArgumentException("unknown poi type " + a);
                lv.poiManager().add(p, types.get(a));
            }
            return 0;
        }
        if (kind != EFFECT_BLOCK_CHANGED) checkState(a);
        if (kind == EFFECT_SEND_BLOCK_UPDATED || kind == EFFECT_POI || kind == EFFECT_ON_PLACE || kind == EFFECT_NEIGHBOR_CHANGED || kind == EFFECT_UPDATER_NEIGHBOR_STATE) checkState(b);
        Pos p = new Pos(x, y, z);
        var beh = org.domi.furnace.server.block.BlockBehaviors.of(kind == EFFECT_BLOCK_CHANGED ? 0 : a);
        switch (kind) {
            case EFFECT_SEND_BLOCK_UPDATED -> lv.sendBlockUpdated(p, a, b);
            case EFFECT_BLOCK_CHANGED -> lv.sendBlockUpdated(p);
            case EFFECT_UPDATE_NEIGHBORS -> lv.updateNeighborsAt(p, org.domi.furnace.server.block.B.block(a));
            case EFFECT_OUTPUT_SIGNAL -> lv.updateNeighbourForOutputSignal(p, org.domi.furnace.server.block.B.block(a));
            case EFFECT_POI -> lv.poiManager().onBlockStateChange(p, a, b);
            case EFFECT_ON_PLACE -> beh.onPlace(a, lv, p, b, c != 0);
            case EFFECT_NEIGHBOR_CHANGED -> beh.neighborChanged(a, lv, p, org.domi.furnace.server.block.B.block(b), Pos.of(other), c != 0);
            case EFFECT_UPDATER_NEIGHBORS -> {
                if (b < -1 || b > 5) throw new IllegalArgumentException("unknown direction " + b);
                lv.updateNeighborsAtExceptFromFacing(p, org.domi.furnace.server.block.B.block(a), b);
            }
            case EFFECT_UPDATER_NEIGHBOR -> lv.neighborChanged(p, org.domi.furnace.server.block.B.block(a), Pos.of(other));
            case EFFECT_UPDATER_NEIGHBOR_STATE -> lv.neighborChanged(a, p, org.domi.furnace.server.block.B.block(b), Pos.of(other), c != 0);
            case EFFECT_UPDATER_SHAPE -> {
                int dir = Math.floorMod(c, 8);
                if (dir > 5) throw new IllegalArgumentException("unknown direction " + dir);
                lv.neighborShapeChanged(dir, a, p, Pos.of(other), b, Math.floorDiv(c, 8));
            }
            case EFFECT_NEIGHBOUR_SHAPES -> org.domi.furnace.server.block.B.updateNeighbourShapes(a, lv, p, b, c);
            case EFFECT_INDIRECT_SHAPES -> beh.updateIndirectNeighbourShapes(a, lv, p, b, c);
            case EFFECT_TRIGGER_EVENT -> { return beh.triggerEvent(a, lv, p, b, c) ? 1 : 0; }
            case EFFECT_FROM_NEIGHBOUR_SHAPES -> { return org.domi.furnace.server.block.B.updateFromNeighbourShapes(a, lv, p); }
            default -> throw new IllegalStateException();
        }
        return 0;
    }

    // ------------------------------------------------------------------ 다른 스레드 읽기(N2b-3)

    @Override
    public int vanillaStateIdNow(org.domi.furnace.api.world.World world, int x, int y, int z) {
        ChunkColumn col = column(world, x >> 4, z >> 4, "LevelChunk#getBlockState");
        if (col == null) return -1;
        return col.sectionVanillaHasOnlyAir(y) ? 0 : col.getBlock(x & 15, y, z & 15);
    }

    @Override
    public long[] blockEntityPositionsNow(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        ChunkColumn col = column(world, chunkX, chunkZ, "ChunkAccess#getBlockEntitiesPos");
        return col == null ? null : col.blockEntityPositions(chunkX, chunkZ);
    }

    /** 로드된 컬럼(아무 스레드, 최근 값 — 공개 스냅샷·shim 칸만 만진다). */
    private static ChunkColumn loadedAny(org.domi.furnace.api.world.World world, int cx, int cz) {
        WorldHandle h = handle(world);
        ChunkColumn hint = h.hintedColumn(cx, cz);
        return hint != null ? hint : h.handle().loadedChunkColumn(cx, cz);
    }

    @Override
    public ChunkView chunkView(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        ChunkColumn col = loadedAny(world, chunkX, chunkZ);
        if (col == null) return null;
        ChunkView v = col.readViewTouch();
        if (v == null) requestView(handle(world).handle(), col, chunkX, chunkZ);
        return v;
    }

    /** 주인에게 공개를 부탁한다(한 컬럼에 동시에 하나 — 작업이 돌면 그 자리에서 공개하고 틱 끝마다 이어 낸다). */
    private static void requestView(org.domi.furnace.server.world.World w, ChunkColumn col, int cx, int cz) {
        if (!col.claimViewRequest()) return;
        try {
            if (w.submitAtOwnedChunk(new ChunkPos(cx, cz), r -> r.publishReadViewNow(cx, cz)) == null) col.publishRequestFailed();   // 그 사이 내려감 — region 을 만들지 않는다(R4)
        } catch (java.util.concurrent.RejectedExecutionException e) {
            col.publishRequestFailed();   // 내린 월드 — 다음 부탁이 다시 보낼 수 있게
        }
    }

    @Override
    public ChunkView awaitChunkView(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        var w = handle(world).handle();
        if (org.domi.furnace.server.world.RegionBorrow.claimChunk(w, chunkX, chunkZ)) {
            Region r = w.regionizer().ownerOf(chunkX, chunkZ);
            return r == null ? null : r.publishReadViewNow(chunkX, chunkZ);
        }
        ChunkColumn col = loadedAny(world, chunkX, chunkZ);
        if (col == null) return null;
        ChunkView v = col.readViewTouch();
        if (v != null) return v;
        // region 스레드와 전역 스레드는 기다리지 않는다: region 이 전역을 기다리는 길(GlobalWait·전역이 쥔 잠금)이 있어 서로 기다리게 된다(PR #382 검토 R1).
        // 전역의 빌림 구간은 위 claimChunk 에서 이미 주인이 된다 — 여기 온 것은 빌림이 바로 그 교착을 알아채고 포기했거나 구간 밖인 경우다.
        if (org.domi.furnace.server.world.Regionizer.isRegionWorkerThread() || org.domi.furnace.server.sched.GlobalThread.isGlobalThread()) {
            requestView(w, col, chunkX, chunkZ);
            throw new IllegalStateException("chunk " + chunkX + ", " + chunkZ + " (" + w.dimension() + ") belongs to another region and has no published snapshot yet - "
                    + "region and global threads cannot wait for another region (deadlock). Publishing was requested, so it can be read from the next tick (check with getChunkNow)");
        }
        // region 이 아닌 스레드: 바닐라 getChunk 가 다른 스레드에서 주 스레드를 기다리는 것과 같은 간선. 주인이 없으면 region 을 만들지 않고(R4),
        // 종료 중 돌지 않을 작업을 영원히 기다리지 않게 상한을 둔다.
        var f = w.submitAtOwnedChunk(new ChunkPos(chunkX, chunkZ), r -> r.publishReadViewNow(chunkX, chunkZ));
        if (f == null) return null;
        try {
            return f.get(AWAIT_VIEW_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
        } catch (java.util.concurrent.TimeoutException e) {
            throw new IllegalStateException("the owning region of chunk " + chunkX + ", " + chunkZ + " (" + w.dimension() + ") did not publish it within " + AWAIT_VIEW_SECONDS
                    + " seconds (the server is stopping or the region is stuck)", e);
        } catch (java.util.concurrent.ExecutionException e) {
            if (e.getCause() instanceof RuntimeException re) throw re;
            throw new IllegalStateException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("waiting for the publication was interrupted", e);
        }
    }

    @Override
    public boolean loadChunkForPrimary(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        return org.domi.furnace.server.world.RegionBorrow.loadChunkForPrimary(handle(world).handle(), chunkX, chunkZ);
    }

    @Override
    public boolean runScratchTasks(org.domi.furnace.api.world.World scratch) {
        return org.domi.furnace.server.world.RegionBorrow.runScratchTasks(handle(scratch).handle());
    }

    // ------------------------------------------------------------------ 거울·들여오기(N2b-4)

    @Override
    public boolean requestMirrorSync(org.domi.furnace.api.world.World world, int chunkX, int chunkZ, ChunkMirror mirror) {
        java.util.Objects.requireNonNull(mirror, "mirror");
        var w = handle(world).handle();
        ChunkColumn col = loadedAny(world, chunkX, chunkZ);
        if (col == null) return false;
        boolean[] woke = {false};
        if (!col.markMirrorPending(mirror, woke)) return false;
        if (!woke[0]) return true;   // 이미 부탁이 가 있다
        w.mirrorPendingChunks.incrementAndGet();
        // 작업이 거울을 강하게 쥔다(돌 때까지 사라지지 않게). 주인이 없으면(그 사이 내려감) region 을 만들지 않고 표시를 거둔다(R4)
        boolean sent;
        try {
            sent = w.submitAtOwnedChunk(new ChunkPos(chunkX, chunkZ), r -> {
                r.syncMirrorTask(col, chunkX, chunkZ, mirror);
                return null;
            }) != null;
        } catch (java.util.concurrent.RejectedExecutionException e) {
            sent = false;   // 내린 월드
        }
        if (!sent && col.dropMirrorPending()) w.mirrorPendingChunks.decrementAndGet();
        return true;
    }

    @Override
    public boolean importSectionNow(org.domi.furnace.api.world.World world, int chunkX, int sectionIndex, int chunkZ, int[] states, int[] biomes, int[] counts) {
        if (states != null) {
            if (states.length != 4096) throw new IllegalArgumentException("there must be 4096 block cells: " + states.length);
            for (int id : states) checkState(id);
        }
        if (biomes != null) {
            if (biomes.length != 64) throw new IllegalArgumentException("there must be 64 biome cells: " + biomes.length);
            int n = biomeKeys().size();
            for (int id : biomes) if (id < 0 || (n > 0 && id >= n)) throw new IllegalArgumentException("biome id out of range: " + id);
        }
        if (counts != null && counts.length != 3) throw new IllegalArgumentException("there must be three counts: " + counts.length);
        ChunkColumn col = column(world, chunkX, chunkZ, "importing chunk sections");
        if (col == null) return false;
        col.importSection(checkSection(col, sectionIndex), states, biomes, counts);
        return true;
    }

    @Override
    public ChunkCells chunkCellsNow(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        WorldHandle h = handle(world);
        var view = h.captureViewNow(chunkX, chunkZ, "chunkCellsNow(" + chunkX + "," + chunkZ + ")");
        if (view == null) return null;
        var dim = h.handle().dimensionType();
        return new ChunkCells(view, dim.minY(), dim.maxY() - dim.minY(), dim.hasSkyLight(), h.biomeNames());
    }

    @Override
    public ChunkView publishChunkViewNow(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        Region r = ownedLoaded(world, chunkX, chunkZ, "publishing a chunk");
        return r == null ? null : r.publishReadViewNow(chunkX, chunkZ);
    }

    @Override
    public int relightChunks(org.domi.furnace.api.world.World world, int[] chunkX, int[] chunkZ, ChunkCallback chunkDone,
                             java.util.function.IntConsumer allDone) {
        if (chunkX.length != chunkZ.length) throw new IllegalArgumentException("chunkX/chunkZ length mismatch");
        long[] keys = new long[chunkX.length];
        for (int i = 0; i < keys.length; i++) keys[i] = org.domi.furnace.server.world.Regionizer.chunkKey(chunkX[i], chunkZ[i]);
        java.util.function.LongConsumer each = chunkDone == null ? null
                : k -> chunkDone.accept(org.domi.furnace.server.world.Regionizer.chunkX(k), org.domi.furnace.server.world.Regionizer.chunkZ(k));
        return handle(world).handle().relight().relight(keys, each, allDone);
    }

    // ------------------------------------------------------------------ 빛 읽기·검사(T-205)

    @Override
    public boolean hasSkyLight(org.domi.furnace.api.world.World world) { return handle(world).handle().dimensionType().hasSkyLight(); }

    @Override
    public boolean lightReadyNow(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        ChunkColumn col = column(world, chunkX, chunkZ, "chunk light");
        return col != null && col.light() != null && col.light().lightEnabled;
    }

    @Override
    public int lightNow(org.domi.furnace.api.world.World world, int x, int y, int z, boolean sky) {
        ChunkColumn col = column(world, x >> 4, z >> 4, "LayerLightEventListener#getLightValue");
        var cl = col == null ? null : col.light();
        if (cl == null) return -1;
        int i = cl.sectionIndex(y);
        if (i < 0 || i >= cl.sections) return -1;   // 빛 배열 밖 — 자료 없음
        return sky ? cl.skyAt(x, y, z) : cl.blockAt(x, y, z);
    }

    @Override
    public byte[] lightLayerNow(org.domi.furnace.api.world.World world, int chunkX, int sectionY, int chunkZ, boolean sky) {
        ChunkColumn col = column(world, chunkX, chunkZ, "LayerLightEventListener#getDataLayerData");
        var cl = col == null ? null : col.light();
        if (cl == null) return null;
        int i = sectionY - cl.minSection;
        if (i < 0 || i >= cl.sections) return null;
        return (sky ? cl.sky(i) : cl.block(i)).clone();
    }

    @Override
    public boolean checkLight(org.domi.furnace.api.world.World world, int x, int y, int z) {
        WorldHandle h = handle(world);
        var w = h.handle();
        var t = w.dimensionType();
        if (y < t.minY() || y >= t.maxY()) return false;
        int cx = x >> 4, cz = z >> 4;
        Region mine = h.ownedLoadedFast(cx, cz);
        if (mine != null) return mine.level().checkLightAt(x, y, z);
        if (!w.isChunkLoaded(cx, cz)) return false;
        if (org.domi.furnace.server.world.RegionBorrow.claimChunk(w, cx, cz)) {
            Region r = h.ownedRegion(new BlockPos(x, y, z), "LevelLightEngine#checkBlock");   // 거울 대기가 있으면 먼저 들여온다(맞춤 지점)
            return r != null && r.chunkLoaded(new ChunkPos(cx, cz)) && r.level().checkLightAt(x, y, z);
        }
        // 다른 스레드: 주인에게 보낸다(기다리지 않음). 주인은 그 청크의 거울 쓰기를 먼저 들여온 뒤 검사를 건다 — 검사가 플러그인이 방금 쓴 블록을 보게
        ChunkPos cp = new ChunkPos(cx, cz);
        java.util.concurrent.CompletableFuture<Boolean> f;
        try {
            f = w.submitAtOwnedChunk(cp, r -> {
                if (!r.chunkLoaded(cp)) return false;
                w.syncMirrorIfPending(r, cx, cz);
                return r.level().checkLightAt(x, y, z);
            });
        } catch (java.util.concurrent.RejectedExecutionException e) {
            return false;   // 내린 월드
        }
        return f != null && !f.isCompletedExceptionally();
    }

    @Override
    public long contentStampNow(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        ChunkColumn col = column(world, chunkX, chunkZ, "chunk content revision number");
        return col == null ? -1L : col.modCount();
    }

    /** 비 region 스레드가 주인의 공개를 기다리는 상한(초). 바닐라 getChunk 의 join 은 상한이 없지만 Furnace 는 종료 중 region 작업이 돌지 않는다. */
    private static final int AWAIT_VIEW_SECONDS = 30;

    @Override
    public Object chunkShim(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        ChunkColumn col = loadedAny(world, chunkX, chunkZ);
        return col == null ? null : col.viewHolder();
    }

    @Override
    public Object attachChunkShim(org.domi.furnace.api.world.World world, int chunkX, int chunkZ, Object shim) {
        return attachChunkShim(world, chunkX, chunkZ, shim, null);
    }

    @Override
    public Object attachChunkShim(org.domi.furnace.api.world.World world, int chunkX, int chunkZ, Object shim, ChunkMirror mirror) {
        var w = handle(world).handle();
        ChunkColumn col = loadedAny(world, chunkX, chunkZ);
        if (col == null) return null;
        Object won = col.attachViewHolder(shim, mirror);
        Region r = w.regionizer().ownerOf(chunkX, chunkZ);
        if (r != null && r.isOwnerThread()) {
            r.publishReadViewNow(chunkX, chunkZ);   // 주인 스레드면 그 자리에서 — 이 shim 이 곧바로 다른 스레드로 넘어가도 읽히게(R16)
        } else if (col.readView() == null) {
            requestView(w, col, chunkX, chunkZ);   // 공개본이 있으면 붙은 shim 을 주인이 틱 끝에 보고 이어 낸다
        }
        return won;
    }


    // ------------------------------------------------------------------ 블록 엔티티(T-198)

    /**
     * 아직 해석하지 않은 생성 블록 엔티티 NBT(서버에 틀이 없는 종류 — 바닐라의 pendingBlockEntities 자리)의 손잡이. 같은 열·같은 칸이면 같은 손잡이다
     * (호출마다 새 객체라도 equals) — 호환 계층이 같은 칸의 보기를 다시 쓰게. 그 칸의 생성 NBT 가 지워지면 지워진 것이고, 그 뒤에도 마지막 내용을 든다.
     */
    static final class GeneratedBlockEntityRef {
        private final ChunkColumn col;
        private final int x, y, z;
        private volatile org.domi.furnace.server.net.io.nbt.NbtCompound last;

        GeneratedBlockEntityRef(ChunkColumn col, int x, int y, int z, org.domi.furnace.server.net.io.nbt.NbtCompound nbt) {
            this.col = col;
            this.x = x;
            this.y = y;
            this.z = z;
            this.last = nbt;
        }

        int x() { return x; }
        int y() { return y; }
        int z() { return z; }

        /** 지금 내용(지워졌으면 마지막으로 본 내용). */
        org.domi.furnace.server.net.io.nbt.NbtCompound nbt() {
            var cur = col.generatedBlockEntity(x & 15, y, z & 15);
            if (cur != null) last = cur;
            return last;
        }

        boolean removed() { return col.generatedBlockEntity(x & 15, y, z & 15) == null; }

        @Override
        public boolean equals(Object o) {
            return o instanceof GeneratedBlockEntityRef g && g.col == col && g.x == x && g.y == y && g.z == z;
        }

        @Override
        public int hashCode() { return System.identityHashCode(col) * 31 + java.util.Objects.hash(x, y, z); }
    }

    /** 손잡이의 서버 엔티티·플레이어(그 주인 스레드만). */
    static Object serverEntity(org.domi.furnace.api.entity.Entity e) { return PluginHost.currentInternals().entityNow(e, Object.class); }

    /** 게임 이벤트의 원인: 이미 지워진 엔티티도 바닐라처럼 그대로 싣는다(부서진 갑옷 거치대의 entity_die). 서버 객체가 사라졌으면 원인 없이. */
    private static Object eventSource(org.domi.furnace.api.entity.Entity e) {
        if (e instanceof EntityHandle eh) {
            if (!(eh.tasks().owner() instanceof org.domi.furnace.server.entity.Entity now) || now.isRemoved()) return eh.lastServerEntity();
        }
        return serverEntity(e);
    }

    @Override
    public void gameEventNow(org.domi.furnace.api.world.World world, String event, double x, double y, double z,
            org.domi.furnace.api.entity.Entity source, int stateId) {
        var level = ownedLevel(world, (int) Math.floor(x), (int) Math.floor(z), "gameEventNow");
        if (level == null) return;   // 바닐라 배달원도 안 올라온 청크는 건너뛴다
        var e = org.domi.furnace.server.world.gameevent.GameEvent.byName(event.startsWith("minecraft:") ? event.substring("minecraft:".length()) : event);
        if (e == null) throw new IllegalArgumentException("unknown game event " + event);
        level.gameEvent(e, new org.domi.furnace.server.entity.Vec3(x, y, z),
                org.domi.furnace.server.world.gameevent.GameEventContext.of(source == null ? null : eventSource(source), stateId));
    }

    /** 주인 스레드의 로드된 그 칸 레벨(아니면 null — 소유 스레드가 아니면 ThreadOwnershipException). */
    static RegionLevel ownedLevel(org.domi.furnace.api.world.World world, int x, int z, String what) {
        Region r = ownedLoaded(world, x >> 4, z >> 4, what);
        return r == null || !r.level().hasChunk(x >> 4, z >> 4) ? null : r.level();
    }

    @Override
    public Object poiQueryNow(org.domi.furnace.api.world.World world, int op, int x, int y, int z, int radius, int occupancy,
                              java.util.function.IntPredicate typePred, PoiTest test) {
        boolean sectionOp = op == POI_SECTIONS_TO_VILLAGE;
        int cx = op == POI_CHUNK ? x : sectionOp ? x : x >> 4, cz = op == POI_CHUNK ? z : sectionOp ? z : z >> 4;
        RegionLevel lv = ownedLevel(world, cx << 4, cz << 4, "PoiManager#query");
        var types = org.domi.furnace.server.world.poi.PoiTypes.all();
        if (lv == null) {
            return switch (op) {
                case POI_RANGE, POI_SQUARE, POI_CHUNK -> new int[0][];
                case POI_TYPE -> -1;
                case POI_RELEASE, POI_EXISTS -> false;
                case POI_FREE_TICKETS -> 0;
                case POI_SECTIONS_TO_VILLAGE -> org.domi.furnace.server.world.poi.PoiManager.MAX_VILLAGE_DISTANCE + 1;
                default -> null;
            };
        }
        var poi = lv.poiManager();
        java.util.function.Predicate<org.domi.furnace.server.world.poi.PoiType> tp = typePred == null ? t -> true : t -> typePred.test(types.indexOf(t));
        var occ = org.domi.furnace.server.world.poi.PoiManager.Occupancy.values()[occupancy];
        Pos p = new Pos(x, y, z);
        switch (op) {
            case POI_RANGE, POI_SQUARE -> {
                var list = op == POI_RANGE ? poi.getInRange(tp, p, radius, occ) : poi.getInSquare(tp, p, radius, occ);
                return poiRows(list, types);
            }
            case POI_CHUNK -> {
                var list = new java.util.ArrayList<org.domi.furnace.server.world.poi.PoiRecord>();
                poi.getInChunk(tp, x, z, occ, list::add);
                return poiRows(list, types);
            }
            case POI_TAKE -> {
                var got = poi.take(tp, (t, q) -> test.test(types.indexOf(t), q.x(), q.y(), q.z()), p, radius);
                return got == null ? null : new int[] {got.x(), got.y(), got.z()};
            }
            case POI_RELEASE -> { return poi.release(p); }
            case POI_EXISTS -> { return poi.exists(p, tp); }
            case POI_TYPE -> {
                var t = poi.getType(p);
                return t == null ? -1 : types.indexOf(t);
            }
            case POI_FREE_TICKETS -> { return poi.getFreeTickets(p); }
            case POI_SECTIONS_TO_VILLAGE -> { return poi.sectionsToVillage(x, y, z); }
            default -> throw new IllegalArgumentException("unknown poi query " + op);
        }
    }

    private static int[][] poiRows(java.util.List<org.domi.furnace.server.world.poi.PoiRecord> list, java.util.List<org.domi.furnace.server.world.poi.PoiType> types) {
        int[][] rows = new int[list.size()][];
        for (int i = 0; i < rows.length; i++) {
            var r = list.get(i);
            rows[i] = new int[] {r.pos().x(), r.pos().y(), r.pos().z(), types.indexOf(r.type()), r.freeTickets()};
        }
        return rows;
    }

    @Override
    public Object blockEntityNow(org.domi.furnace.api.world.World world, int x, int y, int z, boolean create) {
        RegionLevel lv = ownedLevel(world, x, z, "LevelChunk#getBlockEntity");
        if (lv == null || lv.isOutsideBuildHeight(y)) return null;
        Pos p = new Pos(x, y, z);
        Object be = create ? lv.getBlockEntity(p) : lv.getBlockEntityIfPresent(p);
        if (be instanceof org.domi.furnace.server.block.entity.CustomBlockEntity) return null;   // 바닐라로는 블록 엔티티가 없는 블록이다
        if (be != null) return be;
        ChunkColumn col = column(world, x >> 4, z >> 4, "LevelChunk#getBlockEntity");
        var nbt = col == null ? null : col.generatedBlockEntity(x & 15, y, z & 15);
        return nbt == null ? null : new GeneratedBlockEntityRef(col, x, y, z, nbt);
    }

    @Override
    public Object removeBlockEntityNow(org.domi.furnace.api.world.World world, int x, int y, int z) {
        RegionLevel lv = ownedLevel(world, x, z, "LevelChunk#removeBlockEntity");
        if (lv == null || lv.isOutsideBuildHeight(y)) return null;
        Pos p = new Pos(x, y, z);
        ChunkColumn col = column(world, x >> 4, z >> 4, "LevelChunk#removeBlockEntity");
        Object be = col == null ? null : col.blockEntityAt(x, y, z);
        if (be instanceof org.domi.furnace.server.block.entity.CustomBlockEntity) return null;   // 사용자 블록의 것은 표시와 함께만 빠진다
        if (be == null && col != null) {
            var nbt = col.generatedBlockEntity(x & 15, y, z & 15);
            if (nbt != null) be = new GeneratedBlockEntityRef(col, x, y, z, nbt);
        }
        lv.removeBlockEntity(p);   // 서버의 바닐라 길: 게임 이벤트 리스너 빼기, 지움 표시(틱 목록은 지움 표시로 빠진다), 생성 NBT 도 지운다
        return be;
    }

    @Override
    public boolean blockEntityRemoved(Object blockEntity) {
        if (blockEntity instanceof org.domi.furnace.server.block.entity.BlockEntity be) return be.isRemoved();
        if (blockEntity instanceof GeneratedBlockEntityRef g) return g.removed();
        throw new IllegalArgumentException("not a block entity handle: " + blockEntity);
    }

    @Override
    public Object blockEntityNamedFieldNow(Object blockEntity, String key) { return NamedBlockEntityFields.read(serverBlockEntity(blockEntity, key), key); }

    @Override
    public void blockEntitySetNamedFieldNow(Object blockEntity, String key, Object value) {
        NamedBlockEntityFields.write(serverBlockEntity(blockEntity, key), key, value);
    }

    /** 필드 리다이렉트 대상: 해석한 서버 블록 엔티티만(생성 NBT 손잡이는 필드가 없다). */
    private static org.domi.furnace.server.block.entity.BlockEntity serverBlockEntity(Object blockEntity, String key) {
        if (blockEntity instanceof org.domi.furnace.server.block.entity.BlockEntity be) return be;
        if (blockEntity instanceof GeneratedBlockEntityRef) throw new IllegalArgumentException("a generated block entity that is not loaded yet has no field " + key);
        throw new IllegalArgumentException("not a block entity handle: " + blockEntity);
    }

    @Override
    public org.domi.furnace.api.nbt.NbtCompound blockEntitySaveNow(Object blockEntity) {
        org.domi.furnace.server.net.io.nbt.NbtCompound tag;
        if (blockEntity instanceof org.domi.furnace.server.block.entity.BlockEntity be) {
            tag = be.saveWithFullMetadata();
        } else if (blockEntity instanceof GeneratedBlockEntityRef g) {
            tag = (org.domi.furnace.server.net.io.nbt.NbtCompound) org.domi.furnace.server.net.io.nbt.NbtTags.copy(g.nbt());
            tag.putInt("x", g.x());
            tag.putInt("y", g.y());
            tag.putInt("z", g.z());
        } else {
            throw new IllegalArgumentException("not a block entity handle: " + blockEntity);
        }
        return ApiNbt.toApi((org.domi.furnace.server.net.io.nbt.NbtCompound) org.domi.furnace.server.net.io.nbt.NbtTags.thaw(org.domi.furnace.server.net.io.nbt.NbtTags.copy(tag)));
    }

    @Override
    public org.domi.furnace.api.nbt.NbtCompound blockEntityUpdateTagNow(Object blockEntity) {
        if (blockEntity instanceof org.domi.furnace.server.block.entity.BlockEntity be) return updateTagOf(be);
        if (blockEntity instanceof GeneratedBlockEntityRef) return null;   // 서버에 틀이 없는 종류 — 청크 패킷에도 싣지 않는다
        throw new IllegalArgumentException("not a block entity handle: " + blockEntity);
    }

    @Override
    public org.domi.furnace.api.nbt.NbtCompound detachedBlockEntityUpdateTag(int stateId, org.domi.furnace.api.nbt.NbtCompound tag) {
        checkState(stateId);
        var be = detachedBlockEntity(stateId, new Pos(0, 0, 0), tag);
        return be == null ? null : updateTagOf(be);
    }

    /** 갱신 패킷을 보내는 종류면 보내는 그대로의 태그(ChunkLevel 의 block_entity_data 와 같은 sentUpdateTag), 아니면 null. */
    private static org.domi.furnace.api.nbt.NbtCompound updateTagOf(org.domi.furnace.server.block.entity.BlockEntity be) {
        if (!be.hasUpdatePacket()) return null;
        var t = be.sentUpdateTag();
        return ApiNbt.toApi((org.domi.furnace.server.net.io.nbt.NbtCompound) org.domi.furnace.server.net.io.nbt.NbtTags.thaw(org.domi.furnace.server.net.io.nbt.NbtTags.copy(t)));
    }

    @Override
    public boolean blockEntitySetStateNow(org.domi.furnace.api.world.World world, Object blockEntity, int stateId) {
        if (!(blockEntity instanceof org.domi.furnace.server.block.entity.BlockEntity be)) return false;
        if (ownedLevel(world, be.pos().x(), be.pos().z(), "BlockEntity#setBlockState") == null || be.isRemoved()) return false;
        be.setBlockState(stateId);
        return true;
    }

    @Override
    public boolean blockEntityLoadNow(org.domi.furnace.api.world.World world, Object blockEntity, org.domi.furnace.api.nbt.NbtCompound tag) {
        java.util.Objects.requireNonNull(tag, "tag");
        if (blockEntity instanceof org.domi.furnace.server.block.entity.BlockEntity be) {
            RegionLevel lv = ownedLevel(world, be.pos().x(), be.pos().z(), "BlockEntity#loadWithComponents");
            if (lv == null) return false;
            be.loadInLevel(lv, (org.domi.furnace.server.net.io.nbt.NbtCompound) org.domi.furnace.server.net.io.nbt.NbtTags.freeze(ApiNbt.toServer(tag)));
            return true;
        }
        if (blockEntity instanceof GeneratedBlockEntityRef g) {
            // 서버가 해석하지 못하는 종류: 바닐라 loadAdditional 이 아는 키만 읽듯 고를 수 없어 실은 NBT 를 그대로 든다(id 는 그 종류 그대로)
            column(world, g.x() >> 4, g.z() >> 4, "BlockEntity#loadWithComponents");   // 소유 검사
            if (g.removed()) return false;
            var n = ApiNbt.toServer(tag);
            n.putString("id", (String) g.nbt().tags().get("id"));
            n.tags().remove("x");
            n.tags().remove("y");
            n.tags().remove("z");
            g.col.putGeneratedBlockEntity(g.x() & 15, g.y(), g.z() & 15, n);
            g.last = n;
            return true;
        }
        throw new IllegalArgumentException("not a block entity handle: " + blockEntity);
    }

    @Override
    public boolean blockEntityChangedNow(org.domi.furnace.api.world.World world, int x, int y, int z) {
        RegionLevel lv = ownedLevel(world, x, z, "BlockEntity#setChanged");
        if (lv == null) return false;
        Pos p = new Pos(x, y, z);
        lv.blockEntityChanged(p);
        int state = lv.getBlockState(p);
        if (!org.domi.furnace.server.block.B.isAir(state)) lv.updateNeighbourForOutputSignal(p, org.domi.furnace.server.block.B.block(state));
        return true;
    }

    // ------------------------------------------------------------------ 레벨 공통(T-211 3단계)

    @Override
    public List<String> enabledFeatureFlags() {
        List<String> out = new java.util.ArrayList<>();
        for (String f : org.domi.furnace.server.data.FeatureFlags.ALL) if (org.domi.furnace.server.data.FeatureFlags.isEnabled(f)) out.add(f);
        return out;
    }

    @Override
    public float[] currentDifficultyNow(org.domi.furnace.api.world.World world, int x, int y, int z) {
        RegionLevel lv = ownedLevel(world, x, z, "Level#getCurrentDifficultyAt");
        org.domi.furnace.server.entity.DifficultyInstance d;
        if (lv != null) {
            d = lv.getCurrentDifficultyAt(new Pos(x, y, z));
        } else {   // 바닐라 hasChunkAt 거짓: 머문 시간·달 밝기 0
            var services = handle(world).handle().levelServices();
            d = new org.domi.furnace.server.entity.DifficultyInstance(services.difficulty(), services.dayTime(), 0L, 0.0F,
                    org.domi.furnace.server.world.DifficultyModifiers.local());
        }
        return new float[] {d.difficulty(), d.effectiveDifficulty()};
    }

    @Override
    public boolean destroyBlockNow(org.domi.furnace.api.world.World world, int x, int y, int z, boolean drop, org.domi.furnace.api.entity.Entity breaker,
                                   int maxUpdateDepth) {
        RegionLevel lv = ownedLevel(world, x, z, "Level#destroyBlock");
        if (lv == null) return false;
        Pos p = new Pos(x, y, z);
        if (breaker == null) return lv.destroyBlock(p, drop, null, maxUpdateDepth);
        Object internal;
        try {
            internal = PluginHost.currentInternals().entityNow(breaker, Object.class);
        } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException e) {
            throw new IllegalArgumentException("the breaking entity is not owned by this thread: " + e.getMessage(), e);
        } catch (IllegalStateException e) {
            throw new IllegalArgumentException(e.getMessage(), e);   // 사라진 엔티티
        }
        if (internal instanceof org.domi.furnace.server.entity.Player pl) {
            return lv.destroyBlock(p, drop, new org.domi.furnace.server.block.PlayerActor(pl), maxUpdateDepth);
        }
        return lv.destroyBlockByEntity(p, drop, internal, maxUpdateDepth);
    }

    @Override
    public boolean clearBlockEntityContentNow(org.domi.furnace.api.world.World world, Object blockEntity) {
        if (blockEntity instanceof GeneratedBlockEntityRef g) {   // 아직 만들지 않은 생성 블록 엔티티: 바닐라 getBlockEntity 처럼 만든 뒤
            RegionLevel lv = ownedLevel(world, g.x(), g.z(), "Clearable#clearContent");
            if (lv == null || g.removed()) return false;
            blockEntity = lv.getBlockEntity(new Pos(g.x(), g.y(), g.z()));
        }
        if (!(blockEntity instanceof org.domi.furnace.server.block.entity.BlockEntity be)) return false;
        RegionLevel lv = ownedLevel(world, be.pos().x(), be.pos().z(), "Clearable#clearContent");
        if (lv == null) return false;
        return org.domi.furnace.server.block.entity.Clearables.tryClear(be, lv);
    }

    @Override
    public org.domi.furnace.api.nbt.NbtCompound entitySaveNow(org.domi.furnace.api.entity.Entity entity) {
        Object internal;
        try {
            internal = PluginHost.currentInternals().entityNow(entity, Object.class);
        } catch (IllegalStateException gone) {
            return null;   // 사라진 엔티티: 바닐라도 지움 이유가 저장하지 않는 것(DISCARDED·KILLED)이면 거짓
        }
        // 플레이어는 저장하지 않는 종류(EntityType.PLAYER noSave → getEncodeId null)
        if (!(internal instanceof org.domi.furnace.server.entity.Entity e)) return null;
        var tag = e.save();
        if (tag == null) return null;
        return ApiNbt.toApi((org.domi.furnace.server.net.io.nbt.NbtCompound) org.domi.furnace.server.net.io.nbt.NbtTags.thaw(org.domi.furnace.server.net.io.nbt.NbtTags.copy(tag)));
    }

    /**
     * 바닐라·Paper {@code Entity#saveWithoutId} 가 스스로 적는 키(Paper 1.21.1 바이트코드의 차례)와 서버가 더 붙이는 키 — 플레이어의 저장에서 이것을 빼면
     * {@code Player#addAdditionalSaveData} 가 적는 것이다(서버 플레이어는 한 번에 저장해 둘로 나뉘어 있지 않다).
     */
    private static final java.util.Set<String> ENTITY_KEYS = java.util.Set.of("Pos", "Motion", "Rotation", "FallDistance", "Fire", "Air", "OnGround", "Invulnerable",
            "PortalCooldown", "UUID", "WorldUUIDLeast", "WorldUUIDMost", "Bukkit.updateLevel", "Bukkit.persist", "Bukkit.visibleByDefault", "Bukkit.invisible",
            "Bukkit.MaxAirSupply", "Spigot.ticksLived", "CustomName", "CustomNameVisible", "Silent", "NoGravity", "Glowing", "TicksFrozen", "HasVisualFire", "Tags",
            "Passengers", "Paper.OriginWorld", "Paper.Origin", "Paper.SpawnReason", "Paper.FromMobSpawner", "Paper.FromNetherPortal", "Paper.FreezeLock", "BukkitValues",
            "SelectedItem");

    private static Object combat(EntityEdit.OnCombat c, java.util.function.Consumer<org.domi.furnace.api.internal.EntityOverrides.Hurt> record,
                                 java.util.function.Supplier<org.domi.furnace.api.text.Text> message, java.util.function.IntSupplier duration, Runnable recheck) {
        switch (c.op()) {
            case "recordDamage" -> record.accept(java.util.Objects.requireNonNull(c.source(), "source"));
            case "getDeathMessage" -> { return message.get(); }
            case "getCombatDuration" -> { return duration.getAsInt(); }
            case "recheckStatus" -> recheck.run();
            default -> throw new IllegalArgumentException("unknown combat op " + c.op());
        }
        return null;
    }


    @Override
    public Object entityEditNow(org.domi.furnace.api.entity.Entity entity, EntityEdit edit) {
        if (entity instanceof PlayerHandle ph) {
            if (edit instanceof EntityEdit.GetRandom) {   // 주인 검사(entityNow) 뒤 서버 플레이어 난수 그대로
                return new ServerEntityRandom(PluginHost.currentInternals().entityNow(entity, org.domi.furnace.server.entity.Player.class).random());
            }
            if (edit instanceof EntityEdit.PlayerTick t) {
                var sp = PluginHost.currentInternals().entityNow(entity, org.domi.furnace.server.entity.Player.class);
                var region = sp.ownerRegion;
                if (region == null) throw new IllegalStateException("the player is not in the world right now");
                region.extraPlayerTick(sp, t.method());
                return null;
            }
            if (edit instanceof EntityEdit.TeleportSameLevel t) {   // 바닐라 moveTo: 좌표·각도만 서버 쪽에서 바꾼다(클라이언트에 알리지 않음)
                var sp = PluginHost.currentInternals().entityNow(entity, org.domi.furnace.server.entity.Player.class);
                sp.setPosRaw(t.x(), t.y(), t.z());
                sp.setRotRaw(t.yRot(), Math.clamp(t.xRot(), -90.0F, 90.0F));
                return null;
            }
            // 자리·각도 쓰기: Paper 처럼 서버 값만 바꾼다(클라이언트에는 안 알림 — 다음 이동 패킷을 PlayerMoveValidator 가 이 자리와 견줘 받거나 되돌린다)
            if (edit instanceof EntityEdit.SetPos || edit instanceof EntityEdit.SetPosRaw || edit instanceof EntityEdit.SetRot
                    || edit instanceof EntityEdit.SetYHeadRot || edit instanceof EntityEdit.TeleportTo) {
                var sp = PluginHost.currentInternals().entityNow(entity, org.domi.furnace.server.entity.Player.class);
                if (edit instanceof EntityEdit.SetPos p) sp.setPosRaw(p.x(), p.y(), p.z());
                else if (edit instanceof EntityEdit.SetPosRaw p) sp.setPosRaw(p.x(), p.y(), p.z());
                else if (edit instanceof EntityEdit.SetRot r) sp.setRotRaw(r.yRot() != null ? r.yRot() : sp.yaw(), r.xRot() != null ? r.xRot() : sp.pitch());
                else if (edit instanceof EntityEdit.TeleportTo t) sp.teleportTo(t.x(), t.y(), t.z());   // Paper ServerPlayer.teleportTo: 클라이언트 보정
                else if (edit instanceof EntityEdit.SetYHeadRot h) sp.setHeadYaw(h.yHeadRot());   // 다음 틱에 yRot 로 덮인다(Paper Player.aiStep)
                return null;
            }
            if (edit instanceof EntityEdit.SetPose || edit instanceof EntityEdit.StartUsingItem || edit instanceof EntityEdit.StopUsingItem
                    || edit instanceof EntityEdit.AnimateHurt || edit instanceof EntityEdit.DefaultCall) {
                var sp = PluginHost.currentInternals().entityNow(entity, org.domi.furnace.server.entity.Player.class);
                if (edit instanceof EntityEdit.SetPose p) sp.nmsPose(p.pose());
                else if (edit instanceof EntityEdit.StartUsingItem u) {
                    var held = sp.equipment(u.hand() == 1 ? org.domi.furnace.server.entity.EquipmentSlot.OFFHAND : org.domi.furnace.server.entity.EquipmentSlot.MAINHAND);
                    if (u.force() || (!held.isEmpty() && sp.usingHand < 0)) sp.startUsingItem(u.hand(), org.domi.furnace.server.entity.MobItemUse.duration(held));
                } else if (edit instanceof EntityEdit.StopUsingItem) sp.stopUsingItem();
                else if (edit instanceof EntityEdit.AnimateHurt) sp.animateHurtSelf();
                else {
                    var c = (EntityEdit.DefaultCall) edit;
                    if (c.hook() == org.domi.furnace.server.entity.EntityHooks.MOVE && c.args().size() == 4) {   // Entity.move(type, x, y, z)
                        int type = (Integer) c.args().get(0);   // MoverType: SELF 0, PLAYER 1
                        sp.motion().pluginMove(sp.currentLevel, (Double) c.args().get(1), (Double) c.args().get(2), (Double) c.args().get(3), type <= 1);
                        return null;
                    }
                    if (c.hook() != org.domi.furnace.server.entity.EntityHooks.HURT || !(c.args().get(0) instanceof org.domi.furnace.api.internal.EntityOverrides.Hurt h)) {
                        throw new IllegalArgumentException("a connected player has no default body for hook " + c.hook());
                    }
                    if (sp instanceof org.domi.furnace.server.entity.DrivenPlayer d) {   // 재정의 안의 super.hurt
                        return d.hurtDefault(h.origin(), () -> damageSourceOf(sp.currentLevel, h), h.amount());
                    }
                    return sp.vitals().hurt(damageSourceOf(sp.currentLevel, h), h.amount());
                }
                return null;
            }
            if (edit instanceof EntityEdit.StartRiding || edit instanceof EntityEdit.StopRiding || edit instanceof EntityEdit.EjectPassengers) {   // 바닐라 탑승 3종(서버 엔티티의 같은 조작)
                var sp = PluginHost.currentInternals().entityNow(entity, org.domi.furnace.server.entity.Player.class);
                if (edit instanceof EntityEdit.StartRiding r) {
                    return sp.startRiding(PluginHost.currentInternals().entityNow(r.vehicle(), org.domi.furnace.server.entity.Rider.class), r.force());
                }
                if (edit instanceof EntityEdit.StopRiding s) org.domi.furnace.server.entity.Entity.leaveVehicle(sp, s.suppressCancellation(), s.unlinkOnly());
                else org.domi.furnace.server.entity.Entity.ejectPassengers(sp, org.domi.furnace.api.event.entity.DismountReason.PLUGIN);
                return null;
            }
            if (edit instanceof EntityEdit.NetherTravel n) {
                var sp = PluginHost.currentInternals().entityNow(entity, org.domi.furnace.server.entity.Player.class);
                if (sp.currentLevel == null) return false;
                var plan = netherPlan(sp.currentLevel, org.domi.furnace.server.entity.Traveler.of(sp), n);
                if (plan != null) sp.pluginPortal(plan, n.cause());
                return plan != null;
            }
            if (edit instanceof EntityEdit.OnCooldowns cd) {   // 아이템 재사용 대기 표(ItemCooldowns 보기)
                var sp = PluginHost.currentInternals().entityNow(entity, org.domi.furnace.server.entity.Player.class);
                var w = ph.serverWorldNow();
                return PlayerCooldownEdits.apply(cd, sp, (w != null ? w : host.core().world()).itemRegistry());
            }
            if (edit instanceof EntityEdit.OnCombat c) {   // 전투 기록(CombatTracker 보기)
                var sp = PluginHost.currentInternals().entityNow(entity, org.domi.furnace.server.entity.Player.class);
                var v = sp.vitals();
                return combat(c, h -> v.recordCombat(damageSourceOf(sp.currentLevel, h), c.amount()), v::combatDeathMessage, v::combatDuration, v::recheckCombat);
            }
            if (edit instanceof EntityEdit.Die d) {
                var sp = PluginHost.currentInternals().entityNow(entity, org.domi.furnace.server.entity.Player.class);
                sp.vitals().dieFrom(damageSourceOf(sp.currentLevel, d.source()));
                return null;
            }
            if (edit instanceof EntityEdit.OnPortal po) {   // 포털 처리 상태(플레이어 판 — 대기 시간은 플레이어 규칙)
                var sp = PluginHost.currentInternals().entityNow(entity, org.domi.furnace.server.entity.Player.class);
                return PortalEdits.apply(po, sp::portalProcess, sp::portalProcess,
                        (pp, can) -> pp.processPlayerPortalTeleportation(sp.currentLevel, sp.vitals().invulnerableAbility(), can));
            }
            if (edit instanceof EntityEdit.GetNamedField g) {
                Object v = PlayerNamedFields.read(PluginHost.currentInternals().entityNow(entity, org.domi.furnace.server.entity.Player.class), g.key());
                return v instanceof org.domi.furnace.server.entity.damage.DamageSource d ? hurtOf(host, d) : v;
            }
            if (edit instanceof EntityEdit.SetNamedField f) {
                var sp = PluginHost.currentInternals().entityNow(entity, org.domi.furnace.server.entity.Player.class);
                PlayerNamedFields.write(sp, f.key(), f.value() instanceof org.domi.furnace.api.internal.EntityOverrides.Hurt h ? damageSourceOf(sp.currentLevel, h) : f.value());
                return null;
            }
            if (edit instanceof EntityEdit.SetFlag || edit instanceof EntityEdit.SetDataFlag || edit instanceof EntityEdit.SetTicksFrozen || edit instanceof EntityOp.SetData) {
                var sp = PluginHost.currentInternals().entityNow(entity, org.domi.furnace.server.entity.Player.class);
                if (edit instanceof EntityEdit.SetFlag f) playerFlag(sp, f);
                else if (edit instanceof EntityEdit.SetDataFlag f) playerDataFlag(sp, f);
                else if (edit instanceof EntityEdit.SetTicksFrozen t) sp.vitals().setTicksFrozen(t.ticks());
                else return playerData(sp, (EntityOp.SetData) edit);
                return null;
            }
            if (edit instanceof EntityEdit.SaveAdditional) {
                var tag = org.domi.furnace.server.command.builtin.DataCommands.entityData(ph.handle());
                tag.tags().keySet().removeAll(ENTITY_KEYS);
                return ApiNbt.toApi(tag);
            }
            if (edit instanceof EntityEdit.ReadAdditional r) {
                var sp = PluginHost.currentInternals().entityNow(entity, org.domi.furnace.server.entity.Player.class);
                var now = org.domi.furnace.server.command.builtin.DataCommands.entityData(ph.handle());
                PlayerDataReload.additional(sp, ApiNbt.toServer(r.tag()), now, ENTITY_KEYS, host.core().recipes());
                return null;
            }
            if (!(edit instanceof EntityEdit.SaveWithoutId)) throw new IllegalArgumentException("not supported for a player: " + edit);
            var tag = org.domi.furnace.server.command.builtin.DataCommands.entityData(ph.handle());
            tag.tags().remove("SelectedItem");   // /data 비교용으로 붙이는 키 — 바닐라 Player#saveWithoutId 에는 없다
            return ApiNbt.toApi(tag);
        }
        var e = PluginHost.currentInternals().entityNow(entity, org.domi.furnace.server.entity.Entity.class);
        switch (edit) {
            case EntityEdit.PlayerTick t -> throw new IllegalArgumentException("only a player has this tick method: " + t.method());
            case EntityEdit.SaveWithoutId s -> {
                return ApiNbt.toApi(org.domi.furnace.server.command.builtin.DataCommands.entityData(e));
            }
            case EntityEdit.SaveAdditional s -> {
                return ApiNbt.toApi(e.additionalSaveData());
            }
            case EntityEdit.ReadAdditional r -> applySetter(e, r);
            case EntityEdit.VirtualCall v -> e.virtualCall(v.method());
            case EntityEdit.AddEffect a -> {
                return living(e, "addEffect").addEffect(EntityStateImpl.Living.toServer(a.effect()), a.cause(), a.fireEvent());
            }
            case EntityEdit.RemoveEffectNoUpdate r -> {
                var gone = living(e, "removeEffectNoUpdate").removeEffectNoUpdate(EntityStateImpl.Living.effectType(r.type()), r.cause());
                return gone == null ? null : EntityStateImpl.Living.toApi(gone);
            }
            case EntityEdit.DefaultCall c -> {
                if (c.hook() == org.domi.furnace.server.entity.EntityHooks.HURT) return defaultHurt(e, c.args());
                return e.defaultCall(c.hook(), c.args());
            }
            case EntityEdit.Load l -> {
                var tag = ApiNbt.toServer(l.tag());
                if (tag.tags().get("UUID") instanceof int[] u && u.length == 4
                        && !new java.util.UUID((long) u[0] << 32 | u[1] & 0xFFFFFFFFL, (long) u[2] << 32 | u[3] & 0xFFFFFFFFL).equals(e.uuid())) {
                    throw new IllegalArgumentException("the tag has another UUID - the UUID of an entity in a world is not changed");
                }
                org.domi.furnace.server.command.builtin.DataCommands.setEntityData(e, tag);   // 바닐라 load(같은 UUID 라 그대로)
            }
            case EntityEdit.SetPosRaw m -> e.setPosRaw(m.x(), m.y(), m.z(), m.force());
            case EntityEdit.TeleportSameLevel t -> {
                e.teleportSameLevel(t.x(), t.y(), t.z(), t.yRot(), t.xRot());
                if (e instanceof org.domi.furnace.server.entity.LivingEntity le) le.setYHeadRot(t.yRot());
            }
            case EntityEdit.SetRemoved r -> e.setRemoved(org.domi.furnace.server.entity.Entity.RemovalReason.valueOf(r.reason()),
                    r.cause() == null ? null : org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.valueOf(r.cause()));
            case EntityEdit.TeleportToLevel t -> {
                return e.teleportToDimension(t.dimension(), t.x(), t.y(), t.z(), t.yRot(), t.xRot(), null);
            }
            case EntityEdit.ChangeDimension t -> {
                if (!e.isAlive() || !(entity instanceof EntityHandle h)) return false;
                var tasks = e.apiTasks();
                String from = e.dimensionKey();
                Runnable done = () -> {   // 갈 곳이 없어 되돌아왔거나 넣지 못했으면 부르지 않는다
                    if (tasks.owner() instanceof org.domi.furnace.server.entity.Entity now && !now.isRemoved()
                            && (now == e || !from.equals(now.dimensionKey()))) t.arrived().run();
                };
                Boolean moved = h.changeDimension(e, new GameEvents.Arrival(t.dimension(), t.x(), t.y(), t.z(), t.yRot(), e.xRot(), t.vx(), t.vy(), t.vz()), done);
                return moved != null && moved;
            }
            case EntityEdit.NetherTravel n -> {
                if (!e.isAlive() || e.level() == null) return false;
                var plan = netherPlan(e.level(), org.domi.furnace.server.entity.Traveler.of(e), n);
                return plan != null && e.travelForPlugin(plan);
            }
            case EntityEdit.SetYHeadRot h -> {
                if (e instanceof org.domi.furnace.server.entity.LivingEntity le) le.setYHeadRot(h.yHeadRot());
            }
            case EntityEdit.StartRiding r -> {
                var v = PluginHost.currentInternals().entityNow(r.vehicle(), org.domi.furnace.server.entity.Rider.class);
                return e.startRiding(v, r.force());
            }
            case EntityEdit.StartRidingBeforeAdd r -> {
                return e.startRidingBeforeAdd(PluginHost.currentInternals().entityNow(r.vehicle(), org.domi.furnace.server.entity.Rider.class), r.force());
            }
            case EntityEdit.StopRiding s -> org.domi.furnace.server.entity.Entity.leaveVehicle(e, s.suppressCancellation(), s.unlinkOnly());
            case EntityEdit.EjectPassengers s -> e.ejectPassengers(org.domi.furnace.api.event.entity.DismountReason.PLUGIN);
            case EntityEdit.ClearContent s -> {
                // 바닐라 ContainerEntity#clearChestVehicleContent: unpackChestVehicleLootTable(null) 뒤 칸 비우기
                if (!(e instanceof org.domi.furnace.server.entity.ContainerEntity ce)) throw new IllegalArgumentException("not a container entity: " + e);
                ce.unpackLootTable();
                java.util.Arrays.fill(ce.chestVehicleItems(), org.domi.furnace.server.entity.ItemStack.EMPTY);
            }
            case EntityEdit.HangingDirection s -> {
                return hanging(e).direction();
            }
            case EntityEdit.HangingRotate r -> {
                return hanging(e).rotate(r.rotation());
            }
            case EntityEdit.ItemFrameRotation s -> {
                return itemFrame(e).rotation();
            }
            case EntityEdit.SetItemFrameRotation r -> itemFrame(e).setRotation(r.rotation());
            case EntityEdit.TeleportTo t -> e.teleportSameLevel(t.x(), t.y(), t.z(), e.yRot(), e.xRot());   // 바닐라 moveTo(지금 각도) + teleportPassengers
            case EntityEdit.SetPos p -> applySetter(e, p);
            case EntityEdit.SetRot r -> applySetter(e, r);
            case EntityEdit.SetFlag f -> applySetter(e, f);
            case EntityEdit.SetCustomName n -> applySetter(e, n);
            case EntityEdit.SetTicksFrozen t -> applySetter(e, t);
            case EntityEdit.StartUsingItem u -> applySetter(e, u);
            case EntityEdit.StopUsingItem u -> applySetter(e, u);
            case EntityEdit.AnimateHurt h -> applySetter(e, h);
            case EntityEdit.CamelPose c -> camelPose(e, c.action(), e.level().gameTime());   // 월드 안: 그 월드의 지금 시간
            case EntityEdit.SitPose sp -> sitPose(e, sp);
            case EntityEdit.MobCall mc -> mobCall(e, mc);
            case EntityEdit.OwnerCall oc -> ownerCall(e, oc);
            case EntityEdit.SetPose sp -> e.setPose(sp.pose());
            case EntityOp.SetData d -> {
                return setData(e, e.type().name(), d);   // 바뀌었는가(같은 값이면 바닐라처럼 아무것도 안 하고 거짓)
            }
            case EntityEdit.GetField g -> {
                return readField(e, g.field());
            }
            case EntityEdit.GetNamedField g -> {
                Object v = NamedEntityFields.read(e, g.key());
                return v instanceof org.domi.furnace.server.entity.damage.DamageSource d ? hurtOf(host, d) : v;
            }
            case EntityEdit.GetRandom g -> {
                return new ServerEntityRandom(e.random());
            }
            case EntityEdit.OnBrain b -> {
                if (!(e instanceof org.domi.furnace.server.entity.Mob mob)) throw new IllegalArgumentException("not a mob with a brain: " + e);
                return BrainBridge.apply(mob, b.edit());
            }
            case EntityEdit.OnNav n -> {
                return NavBridge.apply(mobOf(e), n.edit());
            }
            case EntityEdit.OnMalus m -> {
                if (!(e instanceof org.domi.furnace.server.entity.Mob mob)) throw new IllegalArgumentException("not a mob: " + e);
                var type = org.domi.furnace.server.entity.ai.navigation.PathType.valueOf(m.type());
                if (!m.set()) return mob.getPathfindingMalus(type);
                mob.setPathfindingMalus(type, m.value());
                return null;
            }
            case EntityEdit.OnSight sight -> {
                if (!(e instanceof org.domi.furnace.server.entity.Mob mob)) throw new IllegalArgumentException("not a mob: " + e);
                var other = mob.level().entities().get(sight.target());
                if (other != null && !other.isRemoved()) {
                    return other instanceof org.domi.furnace.server.entity.Targetable t ? mob.hasLineOfSight(t) : mob.hasLineOfSightToEntity(other);
                }
                var player = mob.level().playerByUuid(sight.target());
                if (player == null) throw new IllegalArgumentException("no entity " + sight.target() + " in the mob's level");
                return mob.hasLineOfSight(player);
            }
            case EntityEdit.OnSpawner sp -> {
                return spawnerOp(e, sp);
            }
            case EntityEdit.OnCommandBlock cb -> {
                return commandBlockOp(e, cb);
            }
            case EntityEdit.OnLootable lo -> {
                if (!(e instanceof org.domi.furnace.server.entity.ContainerEntity ce)) throw new IllegalArgumentException("not a lootable container entity: " + e.type().name());
                return lootableOp(ce.lootableData(), lo);
            }
            case EntityEdit.OnAnger a -> {
                if (!(e instanceof org.domi.furnace.server.entity.Warden warden)) throw new IllegalArgumentException("not a warden: " + e);
                var anger = warden.angerManagement();
                org.domi.furnace.server.entity.Targetable who = null;
                if (a.target() != null) {
                    var other = warden.level().entities().get(a.target());
                    if (other instanceof org.domi.furnace.server.entity.Targetable t && !other.isRemoved()) who = t;
                    else who = warden.level().playerByUuid(a.target());
                    if (who == null) throw new IllegalArgumentException("no entity " + a.target() + " in the warden's level");
                }
                return switch (a.op()) {
                    case "increase" -> anger.increaseAnger(who, a.amount());
                    case "clear" -> { anger.clearAnger(who); yield null; }
                    case "active" -> anger.getActiveAnger(who);
                    case "activeEntity" -> anger.getActiveEntity().map(org.domi.furnace.server.entity.AngerManagement::uuidOf).orElse(null);
                    case "tick" -> { warden.tickAnger(); yield null; }
                    default -> throw new IllegalArgumentException("unknown anger op " + a.op());
                };
            }
            case EntityEdit.OnDragonPhase d -> {
                if (!(e instanceof org.domi.furnace.server.entity.EnderDragon dragon)) throw new IllegalArgumentException("not an ender dragon: " + e);
                var phases = dragon.getPhaseManager();
                switch (d.op()) {   // 단계가 아니라 드래곤 자신의 조작
                    case "hasFight" -> { return dragon.getDragonFight() != null; }
                    case "setFight" -> {
                        var fight = d.id() == 0 ? null : dragon.level().dragonFight();
                        if (d.id() != 0 && fight == null) throw new IllegalArgumentException("the region of this dragon has no dragon fight");
                        dragon.setDragonFight(fight);
                        return null;
                    }
                    case "closestNode" -> { return d.vec() == null ? dragon.findClosestNode() : dragon.findClosestNode(d.vec()[0], d.vec()[1], d.vec()[2]); }
                    case "findPath" -> {
                        var end = d.vec().length == 1 ? null : new org.domi.furnace.server.entity.ai.navigation.Node((int) d.vec()[1], (int) d.vec()[2], (int) d.vec()[3]);
                        dragon.findClosestNode();   // 노드 24개가 아직이면 만든다(바닐라는 만들기 전이면 NullPointerException)
                        return NavBridge.toValue(dragon.findPath(d.id(), (int) d.vec()[0], end));
                    }
                    case "checkWalls" -> { return dragon.checkWalls(new org.domi.furnace.server.entity.AABB(d.vec()[0], d.vec()[1], d.vec()[2], d.vec()[3], d.vec()[4], d.vec()[5])); }
                    default -> { }
                }
                if (!d.op().equals("id") && (d.id() < 0 || d.id() >= org.domi.furnace.server.entity.DragonPhase.COUNT)) throw new IllegalArgumentException("no dragon phase " + d.id());
                return switch (d.op()) {
                    case "id" -> phases.getCurrentPhase().id();
                    case "sitting" -> phases.getPhase(d.id()).isSitting();
                    case "set" -> { phases.setPhase(d.id()); yield null; }
                    case "tick" -> { phases.getPhase(d.id()).doServerTick(); yield null; }
                    case "begin" -> { phases.getPhase(d.id()).begin(); yield null; }
                    case "end" -> { phases.getPhase(d.id()).end(); yield null; }
                    case "flySpeed" -> phases.getPhase(d.id()).getFlySpeed();
                    case "turnSpeed" -> phases.getPhase(d.id()).getTurnSpeed();
                    case "onHurt" -> {
                        var direct = d.target() == null ? null : dragon.level().entities().get(d.target());
                        yield phases.getPhase(d.id()).onHurt(ApiDamage.of(d.type(), null), direct, (float) d.vec()[0]);
                    }
                    case "setTarget" -> {
                        var other = dragon.level().entities().get(d.target());
                        org.domi.furnace.server.entity.Targetable who = other instanceof org.domi.furnace.server.entity.Targetable t && !other.isRemoved() ? t : dragon.level().playerByUuid(d.target());
                        if (who == null) throw new IllegalArgumentException("no entity " + d.target() + " in the dragon's level");
                        ((org.domi.furnace.server.entity.DragonPhase.StrafePlayer) phases.getPhase(d.id())).setTarget(who);
                        yield null;
                    }
                    case "setTargetVec" -> {
                        ((org.domi.furnace.server.entity.DragonPhase.ChargingPlayer) phases.getPhase(d.id())).setTarget(new org.domi.furnace.server.entity.Vec3(d.vec()[0], d.vec()[1], d.vec()[2]));
                        yield null;
                    }
                    case "resetFlames" -> { ((org.domi.furnace.server.entity.DragonPhase.SittingFlaming) phases.getPhase(d.id())).resetFlameCount(); yield null; }
                    case "flyTarget" -> {
                        var v = phases.getPhase(d.id()).getFlyTargetLocation();
                        yield v == null ? null : new double[] {v.x(), v.y(), v.z()};
                    }
                    default -> throw new IllegalArgumentException("unknown dragon phase op " + d.op());
                };
            }
            case EntityEdit.OnWalk w -> {
                if (!(e instanceof org.domi.furnace.server.entity.LivingEntity living)) throw new IllegalArgumentException("not a living entity: " + e);
                var walk = living.walkAnimation;
                return switch (w.op()) {
                    case "speed" -> walk.speed();
                    case "speedPartial" -> walk.speed(w.a());
                    case "position" -> walk.position();
                    case "positionPartial" -> walk.position(w.a());
                    case "moving" -> walk.isMoving();
                    case "setSpeed" -> { walk.setSpeed(w.a()); yield null; }
                    case "update" -> { walk.update(w.a(), w.b()); yield null; }
                    case "calc" -> { living.calculateEntityAnimation(w.a() != 0.0F); yield null; }
                    case "updateWalk" -> { living.updateWalkAnimationPublic(w.a()); yield null; }
                    default -> throw new IllegalArgumentException("unknown walk op " + w.op());
                };
            }
            case EntityEdit.OnBreed b -> {
                if (!(e instanceof org.domi.furnace.server.entity.Animal animal)) throw new IllegalArgumentException("not an animal: " + e);
                if (!b.op().equals("spawn") && !b.op().equals("finalize")) throw new IllegalArgumentException("unknown breed op " + b.op());
                var other = animal.level().entities().get(b.partner());
                if (!(other instanceof org.domi.furnace.server.entity.Animal partner) || other.isRemoved()) throw new IllegalArgumentException("no animal " + b.partner() + " in the animal's level");
                if (b.op().equals("spawn")) {
                    animal.spawnChildFromBreeding(animal.level(), partner);
                    return null;
                }
                // finalize: 새끼는 월드에 있으면 그 엔티티, 월드 밖이면 기록으로 버리는 엔티티를 만들어(레벨 번호를 쓰지 않는다) 통계·발전 과제에만 쓴다
                var inLevel = b.child() == null ? null : animal.level().entities().get(b.child());
                var child = inLevel != null && !inLevel.isRemoved() ? inLevel
                        : b.childKind() == null ? null : createNmsEntity(animal.level(), b.childKind(), b.childOps() == null ? List.of() : b.childOps(), true);
                if (!(child instanceof org.domi.furnace.server.entity.AgeableMob baby)) throw new IllegalArgumentException("the child is not a breedable mob: " + b.childKind());
                animal.finalizeBreeding(animal.level(), partner, baby, b.child(), b.xp());
                return null;
            }
            case EntityEdit.OnSteering st -> {
                return steeringOp(e, st);
            }
            case EntityEdit.Die d -> living(e, "die").dieFrom(damageSourceOf(e.level(), d.source()));
            case EntityEdit.OnCombat c -> {
                var le = living(e, "combat tracker");
                return combat(c, h -> le.recordCombat(damageSourceOf(e.level(), h), c.amount()), le::combatDeathMessage,
                        () -> le.getCombatTracker().combatDuration(le.tickCount), le::recheckCombat);
            }
            case EntityEdit.OnCooldowns cd -> throw new IllegalArgumentException("only players have item cooldowns: " + e);
            case EntityEdit.OnGossip go -> {
                return VillagerGossipEdits.apply(go, e);
            }
            case EntityEdit.OnPortal po -> {
                return PortalEdits.apply(po, e::portalProcess, e::portalProcess, (pp, can) -> pp.processPortalTeleportation(e.level(), e, can));
            }
            case EntityEdit.OnRaid ignored -> {
                if (!(e instanceof org.domi.furnace.server.entity.Raider raider)) throw new IllegalArgumentException("not a raider: " + e);
                var raid = raider.getCurrentRaid();
                return raid == null ? null : WorldHandle.raidInfo(e.level().dimension(), raid);
            }
            case EntityEdit.OnOffers o -> {
                if (!(e instanceof org.domi.furnace.server.trade.Merchant m)) throw new IllegalArgumentException("not a merchant: " + e);
                var items = host.core().world().itemRegistry();
                switch (o.op()) {
                    case "read" -> {
                        var out = new java.util.ArrayList<org.domi.furnace.api.entity.MerchantRecipe>();
                        for (var offer : m.offers()) out.add(EntityHandle.MerchantHandle.toApi(offer, items));
                        return out;
                    }
                    case "write" -> {
                        var offers = new org.domi.furnace.server.trade.MerchantOffers();
                        for (var r : o.recipes()) offers.add(EntityHandle.MerchantHandle.toServer(r, items));
                        if (e instanceof org.domi.furnace.server.entity.Villager v) v.setOffers(offers);
                        else if (e instanceof org.domi.furnace.server.entity.WanderingTrader t) t.setOffers(offers);
                    }
                    case "reset" -> {
                        if (e instanceof org.domi.furnace.server.entity.Villager v) { v.setOffers(null); v.offers(); }
                        else if (e instanceof org.domi.furnace.server.entity.WanderingTrader t) { t.setOffers(null); t.offers(); }
                    }
                    case "hook" -> m.setOffersPull(o.pull());
                    default -> throw new IllegalArgumentException("unknown offers op " + o.op());
                }
                return null;
            }
            case EntityEdit.OnControl c -> {
                if (!(e instanceof org.domi.furnace.server.entity.Mob mob)) throw new IllegalArgumentException("not a mob: " + e);
                return ControlBridge.apply(mob, c.which(), c.edit());
            }
            case EntityEdit.SetNamedField f -> applySetter(e, f);
            case EntityEdit.SetField f -> applySetter(e, f);
            case EntityEdit.SetDataFlag f -> {
                var d = e.entityData();
                if (f.index() < 0 || f.index() >= d.size() || d.serializer(f.index()) != org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_BYTE) {
                    throw new IllegalArgumentException(e.type().name() + " has no byte data slot " + f.index());
                }
                byte b = (Byte) d.get(f.index());
                return d.set(f.index(), (byte) (f.value() ? b | f.mask() : b & ~f.mask()), false);
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ 접속한 플레이어의 데이터 칸·깃발 쓰기
    // 서버 플레이어는 칸 객체 없이 제 상태에서 칸을 만들어 보내므로 그 칸이 비추는 상태를 바꾼다(다음 틱에 나간다). 비추는 상태가 없는 칸은 거절.

    private static final int BIT_FIRE = 1, BIT_SHIFT = 2, BIT_SPRINT = 8, BIT_SWIM = 0x10, BIT_INVISIBLE = 0x20, BIT_GLOW = 0x40, BIT_GLIDE = 0x80;

    private static void playerFlag(org.domi.furnace.server.entity.Player p, EntityEdit.SetFlag f) {
        switch (f.flag()) {
            case INVISIBLE -> p.vitals().setPersistentInvisibility(f.value());
            case GLOWING_TAG -> p.setGlowingTag(f.value());
            case ON_GROUND -> p.applyRotation(p.yaw(), p.pitch(), f.value());   // 바닐라처럼 다음 이동 패킷이 덮는다
            case SILENT -> p.vitals().setSilent(f.value());
            case CUSTOM_NAME_VISIBLE -> p.vitals().setCustomNameVisible(f.value());
            case ON_FIRE -> p.nmsFireFlag(f.value());
        }
    }

    /** 바이트 칸의 깃발 하나 — 0번(공유 깃발)만. */
    private static void playerDataFlag(org.domi.furnace.server.entity.Player p, EntityEdit.SetDataFlag f) {
        if (f.index() != 0) throw noPlayerSlot(f.index());
        int now = p.sharedFlags() & 0xFF;
        playerShared(p, now, f.value() ? now | f.mask() : now & ~f.mask());
    }

    /** 돌려줌: 바뀌었는가. */
    private static boolean playerData(org.domi.furnace.server.entity.Player p, EntityOp.SetData d) {
        Object v = d.value().asObject();
        switch (d.index()) {
            case 0 -> {
                int now = p.sharedFlags() & 0xFF, next = (Byte) v & 0xFF;
                playerShared(p, now, next);
                return now != next;
            }
            case 1 -> {
                int before = p.vitals().air();
                p.vitals().changeAir((Integer) v);
                return before != (Integer) v;
            }
            case 7 -> {
                int before = p.vitals().ticksFrozen();
                p.vitals().setTicksFrozen((Integer) v);
                return before != (Integer) v;
            }
            case 12 -> {
                int before = p.arrowCount();
                p.setArrowCount((Integer) v);
                return before != (Integer) v;
            }
            case 13 -> {
                int before = p.stingerCount();
                p.setStingerCount((Integer) v);
                return before != (Integer) v;
            }
            case 15 -> {
                float before = p.vitals().absorption();
                p.vitals().setAbsorption((Float) v);
                return before != p.vitals().absorption();
            }
            case 3 -> {
                boolean before = p.vitals().customNameVisible();
                p.vitals().setCustomNameVisible((Boolean) v);
                return before != (Boolean) v;
            }
            case 4 -> {
                boolean before = p.vitals().silent();
                p.vitals().setSilent((Boolean) v);
                return before != (Boolean) v;
            }
            case 5 -> {
                boolean before = p.vitals().noGravity();
                p.vitals().setNoGravity((Boolean) v);
                return before != (Boolean) v;
            }
            case 6 -> {
                int before = p.pose(), next = ((org.domi.furnace.api.entity.Pose) v).ordinal();
                p.nmsPose(next);
                return before != next;
            }
            case 8 -> {
                byte before = p.livingFlags();
                p.nmsLivingFlags((Byte) v);
                return before != (Byte) v;
            }
            case 14 -> {
                var before = p.sleepingPos();
                var at = (org.domi.furnace.api.world.BlockPos) ((java.util.Optional<?>) v).orElse(null);
                p.setSleepingPos(at == null ? null : new org.domi.furnace.server.block.Pos(at.x(), at.y(), at.z()));
                return !java.util.Objects.equals(before, p.sleepingPos());
            }
            case 16 -> {
                int before = p.vitals().score();
                p.vitals().setScore((Integer) v);
                return before != (Integer) v;
            }
            case 17 -> {
                byte before = p.skinParts();
                p.setSkinParts((Byte) v);
                return before != (Byte) v;
            }
            case 19, 20 -> {
                boolean left = d.index() == org.domi.furnace.server.entity.Player.DATA_SHOULDER_LEFT;
                var before = left ? p.shoulderLeft() : p.shoulderRight();
                var next = ApiNbt.toServer((org.domi.furnace.api.nbt.NbtCompound) v);
                p.nmsShoulder(left, next);
                return org.domi.furnace.server.entity.Player.shoulderDiffers(before, next);
            }
            case 18 -> {
                int before = p.mainArm(), next = ((Number) v).intValue();
                p.setMainArm(next);
                return before != next;
            }
            default -> throw noPlayerSlot(d.index());
        }
    }

    private static void playerShared(org.domi.furnace.server.entity.Player p, int now, int next) {
        int changed = now ^ next;
        if ((changed & BIT_FIRE) != 0) p.nmsFireFlag((next & BIT_FIRE) != 0);
        if ((changed & BIT_SHIFT) != 0) p.sneaking((next & BIT_SHIFT) != 0);
        if ((changed & BIT_SPRINT) != 0) p.sprinting((next & BIT_SPRINT) != 0);
        if ((changed & BIT_SWIM) != 0) p.swimming = (next & BIT_SWIM) != 0;
        if ((changed & BIT_INVISIBLE) != 0) p.vitals().setPersistentInvisibility((next & BIT_INVISIBLE) != 0);
        if ((changed & BIT_GLOW) != 0) p.setGlowingTag((next & BIT_GLOW) != 0);
        if ((changed & BIT_GLIDE) != 0) p.setFallFlying((next & BIT_GLIDE) != 0);
    }

    private static IllegalArgumentException noPlayerSlot(int index) {
        return new IllegalArgumentException("data slot " + index + " of a connected player cannot be written");
    }

    @Override
    public MobGoals mobGoals(org.domi.furnace.api.entity.Entity entity) {
        if (entity instanceof PlayerHandle) return null;
        var e = PluginHost.currentInternals().entityNow(entity, org.domi.furnace.server.entity.Entity.class);
        if (!(e instanceof org.domi.furnace.server.entity.Mob m)) return null;
        // 지워져 대기열까지 놓인 몹은 샌드박스 몹처럼 주인이 없다(entityNow 와 같은 판정) — 지운 뒤에 늦게 돈 비동기 작업도 읽고 쓴다
        return new MobGoalsImpl(m, m.isRemoved() && entity instanceof EntityHandle eh && !(eh.tasks().owner() instanceof org.domi.furnace.server.entity.Entity));
    }

    @Override
    public WatchedEntityData watchEntityData(org.domi.furnace.api.entity.Entity entity) {
        if (entity instanceof PlayerHandle ph) return new WatchedPlayer(ph.handle());
        var e = PluginHost.currentInternals().entityNow(entity, org.domi.furnace.server.entity.Entity.class);
        return e.entityData().watch(() -> new Watched(e.entityData()));
    }

    /**
     * 호환 계층 몹 목표(몹 목표 설계 M1): 서버 몹의 두 선택기를 불투명 객체로 다룬다. 몹 하나에 하나(MobAi 처럼 얇아 필요할 때마다 만든다).
     * 모든 호출은 그 몹의 주인 스레드에서만 — 호출마다 확인한다.
     */
    private static final class MobGoalsImpl implements MobGoals {

        private static final org.domi.furnace.server.entity.ai.Goal.Flag[] FLAGS = org.domi.furnace.server.entity.ai.Goal.Flag.values();   // GoalControl 과 같은 순서(MOVE·LOOK·JUMP·TARGET — 이름으로 확인은 시험)

        private final org.domi.furnace.server.entity.Mob mob;

        /** 샌드박스 몹(월드 밖 — 주인이 없다): 부르는 쪽이 샌드박스 잠금을 쥔다. 지워져 주인이 없는 몹도 참이다. */
        private final boolean sandbox;

        MobGoalsImpl(org.domi.furnace.server.entity.Mob mob) { this(mob, false); }

        MobGoalsImpl(org.domi.furnace.server.entity.Mob mob, boolean sandbox) {
            this.mob = mob;
            this.sandbox = sandbox;
        }

        private void check() {
            if (sandbox) return;
            if (!org.domi.furnace.server.world.RegionBorrow.claimEntity(mob) && !mob.level().isOwnerThread()) {
                throw new org.domi.furnace.api.concurrent.ThreadOwnershipException("mob goals of " + mob.uuid() + " can only be used from the region thread that owns the mob (current thread: "
                        + Thread.currentThread().getName() + ")");
            }
        }

        private org.domi.furnace.server.entity.ai.GoalSelector selector(boolean targets) {
            check();
            return targets ? mob.targetSelector() : mob.goalSelector();
        }

        private static org.domi.furnace.server.entity.ai.Goal goal0(Object o) {
            if (o instanceof org.domi.furnace.server.entity.ai.Goal g) return g;
            throw new IllegalArgumentException("not a server goal: " + o);
        }

        private static org.domi.furnace.server.entity.ai.WrappedGoal wrapped0(Object o) {
            if (o instanceof org.domi.furnace.server.entity.ai.WrappedGoal w) return w;
            throw new IllegalArgumentException("not a server wrapped goal: " + o);
        }

        @Override
        public java.util.List<Object> available(boolean targets) { return new java.util.ArrayList<>(selector(targets).visibleGoals()); }

        @Override
        public int availableSize(boolean targets) { return selector(targets).visibleSize(); }

        @Override
        public boolean inSet(boolean targets, Object wrapped) { return selector(targets).visibleContains(wrapped0(wrapped)); }

        @Override
        public void removeGoal(boolean targets, Object goal) {
            org.domi.furnace.server.entity.ai.GoalSelector s = selector(targets);
            if (goal instanceof org.domi.furnace.server.entity.ai.Goal g) {
                s.removeGoal(g);
                return;
            }
            // 플러그인 목표 객체: 그것을 감싼 서버 목표(바닐라는 같은 객체인지로 찾는다)
            for (org.domi.furnace.server.entity.ai.WrappedGoal w : s.visibleGoals()) {
                if (w.getGoal() instanceof CompatGoal c && c.target == goal) {
                    s.removeGoal(c);
                    return;
                }
            }
        }

        @Override
        public Object vanillaGoal(String vanillaClass, Object... args) {
            check();
            Object[] a = args.clone();
            for (int i = 0; i < a.length; i++) {
                a[i] = goalArg(a[i]);
            }
            return CompatVanillaGoals.create(mob, vanillaClass, a);
        }

        @Override
        public void configureGoal(Object goal, String call, Object... args) {
            check();
            Object[] a = args.clone();
            for (int i = 0; i < a.length; i++) a[i] = goalArg(a[i]);
            CompatVanillaGoals.configure((org.domi.furnace.server.entity.ai.Goal) goal, call, a);
        }

        @Override
        public Object adopt(GoalCallbacks callbacks) {
            check();
            return new CompatGoal(mob, callbacks);
        }

        @Override
        public void removeFromSet(boolean targets, java.util.function.Predicate<Object> wrapped) { selector(targets).removeFromSet(wrapped::test); }

        @Override
        public boolean addToSet(boolean targets, Object wrapped) {
            return selector(targets).addToSet(wrapped0(wrapped));
        }

        @Override
        public void addGoal(boolean targets, int priority, Object goal) { selector(targets).addGoal(priority, goal0(goal)); }

        @Override
        public boolean isNoAi() {
            check();
            return mob.isNoAi();
        }

        @Override
        public void setNoAi(boolean noAi) {
            check();
            mob.setNoAi(noAi);
        }

        @Override
        public boolean setTarget(java.util.UUID target, boolean plain, org.domi.furnace.api.event.entity.EntityTargetEvent.TargetReason reason,
                                 boolean fireEvent) {
            check();
            org.domi.furnace.server.entity.Targetable t = null;
            if (target != null) {
                var e = mob.level().entities().get(target);
                if (e instanceof org.domi.furnace.server.entity.Targetable te && !e.isRemoved()) t = te;
                else t = mob.level().playerByUuid(target);
                if (t == null) throw new IllegalArgumentException("no living entity " + target + " in the mob's level");
            }
            return plain ? mob.setTarget(t) : mob.setTarget(t, reason, fireEvent);
        }

        @Override
        public void tick(boolean targets) { selector(targets).tick(); }

        @Override
        public void tickRunningGoals(boolean targets, boolean force) { selector(targets).tickRunningGoals(force); }

        @Override
        public void setControlFlag(boolean targets, int control, boolean enabled) { selector(targets).setControlFlag(FLAGS[control], enabled); }

        @Override
        public void setNewGoalRate(boolean targets, int rate) { selector(targets).setNewGoalRate(rate); }

        @Override
        public boolean inactiveTick(boolean targets) { return selector(targets).inactiveTick(); }

        @Override
        public boolean hasTasks(boolean targets) { return selector(targets).hasTasks(); }

        @Override
        public int priority(Object wrapped) { return wrapped0(wrapped).getPriority(); }

        @Override
        public Object goal(Object wrapped) { return wrapped0(wrapped).getGoal(); }

        @Override
        public boolean isRunning(Object wrapped) {
            check();
            return wrapped0(wrapped).isRunning();
        }

        @Override
        public boolean canBeReplacedBy(Object wrapped, Object other) {
            check();
            return wrapped0(wrapped).canBeReplacedBy(wrapped0(other));
        }

        @Override
        public String vanillaClass(Object goal) { return GoalClasses.vanillaName(goal0(goal).getClass()); }

        @Override
        public Object heldGoal(String key) {
            check();
            return NamedEntityFields.goal(mob, key);
        }

        @Override
        public void holdGoal(String key, Object goal) {
            check();
            NamedEntityFields.goal(mob, key, goal == null ? null : goal0(goal));
        }

        @Override
        public String goalName(Object goal) {
            org.domi.furnace.server.entity.ai.Goal g = goal0(goal);
            if (g instanceof CompatGoal) return null;
            if (g instanceof PluginGoal p) return p.key().namespace() + ":" + p.key().name();
            return GoalClasses.exactName(g.getClass());
        }

        @Override
        public Object view(Object serverObject) {
            check();
            return serverObject instanceof org.domi.furnace.server.entity.ai.WrappedGoal w ? w.compatView : goal0(serverObject).compatView;
        }

        @Override
        public void setView(Object serverObject, Object view) {
            check();
            if (serverObject instanceof org.domi.furnace.server.entity.ai.WrappedGoal w) w.compatView = view;
            else goal0(serverObject).compatView = view;
        }

        @Override
        public boolean canUse(Object goal) {
            check();
            return goal0(goal).canUse();
        }

        @Override
        public boolean canContinueToUse(Object goal) {
            check();
            return goal0(goal).canContinueToUse();
        }

        @Override
        public boolean isInterruptable(Object goal) {
            check();
            return goal0(goal).isInterruptable();
        }

        @Override
        public void start(Object goal) {
            check();
            goal0(goal).start();
        }

        @Override
        public void stop(Object goal) {
            check();
            goal0(goal).stop();
        }

        @Override
        public boolean requiresUpdateEveryTick(Object goal) {
            check();
            return goal0(goal).requiresUpdateEveryTick();
        }

        @Override
        public void tickGoal(Object goal) {
            check();
            goal0(goal).tick();
        }

        @Override
        public int flags(Object goal) {
            check();
            int m = 0;
            for (org.domi.furnace.server.entity.ai.Goal.Flag f : goal0(goal).getFlags()) m |= 1 << f.ordinal();
            return m;
        }

        @Override
        public void setFlags(Object goal, int controls) {
            check();
            java.util.EnumSet<org.domi.furnace.server.entity.ai.Goal.Flag> set = java.util.EnumSet.noneOf(org.domi.furnace.server.entity.ai.Goal.Flag.class);
            for (org.domi.furnace.server.entity.ai.Goal.Flag f : FLAGS) if ((controls & 1 << f.ordinal()) != 0) set.add(f);
            goal0(goal).setFlags(set);
        }

        @Override
        public Object namedField(Object goal, String key) {
            check();
            return NamedGoalFields.read(goal0(goal), key);
        }

        @Override
        public Object namedObject(Object goal, String key) {
            check();
            Object v = NamedGoalFields.readObject(goal0(goal), key);
            if (v instanceof org.domi.furnace.server.block.Pos p) return new int[] {p.x(), p.y(), p.z()};
            if (v instanceof List<?> l) return l.stream().map(o -> (org.domi.furnace.server.block.Pos) o).map(p -> new int[] {p.x(), p.y(), p.z()}).toList();
            return v instanceof org.domi.furnace.server.entity.Entity e ? PluginHost.currentInternals().wrapEntity(e) : v;
        }

        @Override
        public void setNamedField(Object goal, String key, Object value) {
            check();
            NamedGoalFields.write(goal0(goal), key, value);
        }
    }

    /**
     * 플러그인이 만든 몹 목표를 서버 목표 자리에 끼우는 어댑터(몹 목표 설계 M2a). 몹 틱(주인 스레드)에서 불린다. 콜백이 예외를 던지면 로그 한 번 남기고
     * 다시 부르지 않으며(시작 조건이 거짓이 되어 선택기가 멈춘다), 플러그인이 꺼지면 두 선택기에서 스스로 빠진다. 깃발은 확인할 때마다 읽는다.
     */
    static final class CompatGoal extends org.domi.furnace.server.entity.ai.Goal {
        private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(CompatGoal.class);
        private static final Flag[] FLAGS = Flag.values();

        private final org.domi.furnace.server.entity.Mob mob;
        private final GoalCallbacks cb;
        final Object target;
        private final java.util.EnumSet<Flag> flags = java.util.EnumSet.noneOf(Flag.class);
        private int mask;
        private boolean broken;

        CompatGoal(org.domi.furnace.server.entity.Mob mob, GoalCallbacks cb) {
            this.mob = mob;
            this.cb = cb;
            this.target = java.util.Objects.requireNonNull(cb.target(), "target");
            this.compatView = target;
        }

        /** 계속 불러도 되는가(모든 콜백 앞에서). 플러그인이 꺼졌으면 두 선택기에서 뺀다(돌기 도중이면 끝난 뒤 빠진다 — 빼며 부르는 stop 은 여기서 걸러진다). */
        private boolean alive() {
            if (broken) return false;
            boolean on;
            try {
                on = cb.alive();
            } catch (RuntimeException | LinkageError t) {
                on = false;
            }
            if (on) return true;
            broken = true;   // 꺼진 플러그인의 코드는 다시 부르지 않는다(빼며 멈출 때의 stop 도)
            java.util.function.Predicate<org.domi.furnace.server.entity.ai.Goal> mine = g -> g instanceof CompatGoal c && c.target == target;
            mob.goalSelector().removeGoalsMatching(mine);
            mob.targetSelector().removeGoalsMatching(mine);
            return false;
        }

        private void fail(String where, Throwable t) {
            broken = true;
            LOG.warn(org.domi.furnace.server.i18n.Lang.t("goal.threw", cb.owner(), target.getClass().getName(), where), t);
        }

        @Override
        public boolean canUse() {
            if (!alive()) return false;
            try {
                return cb.canUse();
            } catch (RuntimeException | LinkageError t) {
                fail("canUse", t);
                return false;
            }
        }

        @Override
        public boolean canContinueToUse() {
            if (!alive()) return false;
            try {
                return cb.canContinueToUse();
            } catch (RuntimeException | LinkageError t) {
                fail("canContinueToUse", t);
                return false;
            }
        }

        @Override
        public boolean isInterruptable() {
            if (!alive()) return true;
            try {
                return cb.isInterruptable();
            } catch (RuntimeException | LinkageError t) {
                fail("isInterruptable", t);
                return true;
            }
        }

        @Override
        public void start() {
            if (!alive()) return;
            try {
                cb.start();
            } catch (RuntimeException | LinkageError t) {
                fail("start", t);
            }
        }

        @Override
        public void stop() {
            if (!alive()) return;
            try {
                cb.stop();
            } catch (RuntimeException | LinkageError t) {
                fail("stop", t);
            }
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            if (!alive()) return false;
            try {
                return cb.requiresUpdateEveryTick();
            } catch (RuntimeException | LinkageError t) {
                fail("requiresUpdateEveryTick", t);
                return false;
            }
        }

        @Override
        public void tick() {
            if (!alive()) return;
            try {
                cb.tick();
            } catch (RuntimeException | LinkageError t) {
                fail("tick", t);
            }
        }

        /** 플러그인 목표의 지금 깃발(바뀌었을 때만 집합을 고친다 — 확인마다 새 집합을 만들지 않는다). 고장 난 목표는 마지막 깃발. */
        @Override
        public java.util.EnumSet<Flag> getFlags() {
            if (alive()) {
                int m;
                try {
                    m = cb.flags();
                } catch (RuntimeException | LinkageError t) {
                    fail("getFlags", t);
                    return flags;
                }
                if (m != mask) {
                    mask = m;
                    flags.clear();
                    for (Flag f : FLAGS) if ((m & 1 << f.ordinal()) != 0) flags.add(f);
                }
            }
            return flags;
        }

        /** 플러그인 목표는 자기 깃발을 스스로 갖는다(서버 쪽에서 바꾸지 않는다). */
        @Override
        public void setFlags(java.util.EnumSet<Flag> f) {}

        /** 바닐라 감싼 목표의 같음은 안의 목표의 equals — 플러그인 목표 객체의 equals 를 따른다. */
        @Override
        public boolean equals(Object o) { return o instanceof CompatGoal c && target.equals(c.target); }

        @Override
        public int hashCode() { return target.hashCode(); }

        @Override
        public String toString() { return target.toString(); }
    }

    /**
     * 월드 엔티티 칸의 사본(D5). 주인 스레드만 {@link #accept} 로 칸 하나를 바꿔 새 목록을 volatile 로 내건다 — 읽는 쪽은 어느 스레드든 그 목록을 그대로 본다
     * (값은 API 값으로 바꾼 불변 사본이라 서버가 아이템 스택을 제자리에서 줄여도 읽는 쪽과 겹치지 않는다).
     */
    private static final class Watched implements WatchedEntityData, org.domi.furnace.server.entity.SynchedData.Watcher {
        /** 엔티티가 빠지면 null(주인 스레드만 읽고 쓴다) — 남은 보기가 서버 엔티티의 칸을 붙잡지 않게. */
        private org.domi.furnace.server.entity.SynchedData data;
        private final EntityDataSlot[] slots;
        private volatile List<EntityDataSlot> published;

        Watched(org.domi.furnace.server.entity.SynchedData data) {
            this.data = data;
            var conv = entityData();
            slots = new EntityDataSlot[data.size()];
            for (int i = 0; i < slots.length; i++) {
                slots[i] = new EntityDataSlot(i, conv.toApi(data.serializer(i), data.defaultValue(i)), conv.toApi(data.serializer(i), data.get(i)), false);
            }
            published = List.of(slots);
        }

        @Override
        public void accept(int i) {
            slots[i] = new EntityDataSlot(i, slots[i].definedValue(), entityData().toApi(data.serializer(i), data.get(i)), false);
            published = List.of(slots);
        }

        @Override
        public void release() { data = null; }

        @Override
        public List<EntityDataSlot> slots() { return published; }
    }

    /**
     * 플레이어 칸 보기: 서버 플레이어는 칸 객체가 없고 상태가 흩어져 있다 — 소유 스레드가 틱마다 갈아 끼우는 전체 사본
     * ({@link org.domi.furnace.server.entity.Player#watchedEntityData})을 칸으로 바꾼다. 같은 사본이면 같은 목록. 아무 스레드.
     */
    private static final class WatchedPlayer implements WatchedEntityData {
        private static volatile List<org.domi.furnace.api.packet.clientbound.ClientboundSetEntityDataPacket.Value> defaults;

        private final org.domi.furnace.server.entity.Player player;
        private org.domi.furnace.server.net.protocol.play.SetEntityData seen;
        private List<EntityDataSlot> slots;

        WatchedPlayer(org.domi.furnace.server.entity.Player player) { this.player = player; }

        @Override
        public synchronized List<EntityDataSlot> slots() {
            var now = player.watchedEntityData();
            if (now == seen) return slots;
            var conv = entityData();
            var def = defaults;
            if (def == null) {
                var l = new java.util.ArrayList<org.domi.furnace.api.packet.clientbound.ClientboundSetEntityDataPacket.Value>();
                for (var it : org.domi.furnace.server.entity.Player.defaultEntityData()) l.add(conv.toApi(it.serializer(), it.value()));
                defaults = def = List.copyOf(l);
            }
            var out = new EntityDataSlot[now.items().size()];
            for (var it : now.items()) out[it.index()] = new EntityDataSlot(it.index(), def.get(it.index()), conv.toApi(it.serializer(), it.value()), false);
            seen = now;
            return slots = List.of(out);
        }
    }

    /** 월드의 엔티티와 아직 월드에 없는 엔티티(재생)가 함께 쓰는 단순 설정({@link EntityEdit.SetPos} 등). */
    private static void applySetter(org.domi.furnace.server.entity.Entity e, EntityOp op) {
        switch (op) {
            case EntityEdit.SetPos p -> e.setPos(p.x(), p.y(), p.z());
            case EntityEdit.SetRot r -> {
                if (r.yRot() != null) e.setYRot(r.yRot());
                if (r.xRot() != null) e.setXRot(r.xRot());
            }
            case EntityEdit.SetFlag f -> {
                boolean v = f.value();
                switch (f.flag()) {
                    case INVISIBLE -> e.setInvisible(v);
                    case GLOWING_TAG -> e.setGlowingTag(v);
                    case ON_FIRE -> e.setSharedFlagOnFire(v);
                    case SILENT -> e.setSilent(v);
                    case ON_GROUND -> e.setOnGround(v);
                    case CUSTOM_NAME_VISIBLE -> e.setCustomNameVisible(v);
                }
            }
            case EntityEdit.SetCustomName n -> e.setCustomName(n.name());
            case EntityEdit.SetTicksFrozen t -> e.setTicksFrozen(t.ticks());
            case EntityEdit.StartUsingItem u -> living(e, "startUsingItem").startUsingItem(u.hand(), u.force());
            case EntityEdit.StopUsingItem u -> living(e, "stopUsingItem").stopUsingItem();
            case EntityEdit.AnimateHurt h -> living(e, "animateHurt").animateHurt();
            case EntityEdit.SetField f -> writeField(e, f);
            case EntityEdit.SetNamedField f -> NamedEntityFields.write(e, f.key(), f.value() instanceof org.domi.furnace.api.internal.EntityOverrides.Hurt h ? damageSourceOf(e.level(), h) : f.value());
            case EntityEdit.ReadAdditional r -> e.additionalSaveData((org.domi.furnace.server.net.io.nbt.NbtCompound) org.domi.furnace.server.net.io.nbt.NbtTags.freeze(ApiNbt.toServer(r.tag())));
            default -> throw new IllegalArgumentException("not a setter: " + op);
        }
    }

    private static org.domi.furnace.server.entity.HangingEntity hanging(org.domi.furnace.server.entity.Entity e) {
        if (!(e instanceof org.domi.furnace.server.entity.HangingEntity h)) throw new IllegalArgumentException("not a hanging entity: " + e);
        return h;
    }

    /** 필드 리다이렉트 읽기: 바닐라 필드 그대로(속도는 사본). */
    static Object readField(org.domi.furnace.server.entity.Entity e, org.domi.furnace.api.internal.ChunkInternals.EntityField f) {
        return switch (f) {
            case HURT_TIME -> living(e, "hurtTime").hurtTime;
            case HURT_DURATION -> living(e, "hurtDuration").hurtDuration;
            case HURT_MARKED -> e.hurtMarked;
            case DELTA_MOVEMENT -> new double[] {e.vx(), e.vy(), e.vz()};
            case SUPPORTING_BLOCK -> supportingBlock(e);
            case LAST_LAVA_CONTACT -> posArray(e.lastLavaContactPos());
            case LAST_CLIMBABLE_POS -> posArray(living(e, "lastClimbablePos").lastClimbablePos());
            case PATROL_TARGET -> posArray(raider(e).getPatrolTarget());
            case MOVING_TARGET -> posArray(pathfinder(e).movingTarget());
            case FRICTION_STATE -> living(e, "frictionState").frictionState;
            case INVULNERABLE_TIME -> e instanceof org.domi.furnace.server.entity.LivingEntity le ? le.invulnerableTime : 0;
            case EXP_SOURCE_ENTITY_ID -> {
                if (!(e instanceof org.domi.furnace.server.entity.ExperienceOrb o)) throw new IllegalArgumentException("not an experience orb: " + e);
                yield o.sourceEntityId();
            }
            case HAND_DROP_CHANCES -> mob(e).handDropChancesArray();
            case ARMOR_DROP_CHANCES -> mob(e).armorDropChancesArray();
            case EVOKER_WOLOLO_TARGET -> {
                if (!(e instanceof org.domi.furnace.server.entity.Evoker ev)) throw new IllegalArgumentException("not an evoker: " + e);
                var s = ev.getWololoTarget();
                yield s == null ? null : s.uuid();
            }
            case MAX_AIR -> e.maxAirSupplyNow();
            case FLUID_HEIGHT -> new double[] {e.fluidHeight(true), e.fluidHeight(false)};
            case FLUID_ON_EYES -> new boolean[] {e.isEyeInWater(), e.isEyeInLava()};
            case EXPERIENCE_LEVEL, EXPERIENCE_TOTAL, EXPERIENCE_PROGRESS -> throw new IllegalArgumentException("only a player has experience: " + e);
            case SLEEP_COUNTER -> throw new IllegalArgumentException("only a player has a sleep counter: " + e);
            case AFFECTS_SPAWNING -> throw new IllegalArgumentException("only a player has affectsSpawning: " + e);
            case SWINGING_ARM -> living(e, "swingingArm").swingingArmIndex();
            case BEE_HIVE_POS -> posArray(bee(e).getHivePos());
            case BEE_FLOWER_POS -> posArray(bee(e).getSavedFlowerPos());
            case USE_ITEM -> apiItem(living(e, "useItem").useItemRaw());
            case USE_ITEM_REMAINING -> living(e, "useItemRemaining").useItemRemaining;
            case TRIDENT_ITEM -> apiItem(trident(e).getPickupItem());
            case HOOKED_IN -> BrainValues.uuidOf(hook(e).hookedIn());
            case FIREWORK_ATTACHED_TO -> BrainValues.uuidOf(rocket(e).attachedTo());
            case BREED_ITEM -> {
                var b = animal(e).breedItem();
                yield b == null ? null : apiItem(b);
            }
            case TRADING_PLAYER -> {
                if (!(e instanceof org.domi.furnace.server.trade.Merchant m)) throw new IllegalArgumentException("not a merchant: " + e);
                var p = m.tradingPlayer();
                var ep = p == null ? null : p.entityPlayer();
                yield ep == null ? null : ep.uuid();
            }
            case OLD_X -> e.xo;
            case OLD_Y -> e.yo;
            case OLD_Z -> e.zo;
            case SHIELD_DELAY -> living(e, "shieldBlockingDelay").shieldDelay();
            case EYE_HEIGHT -> e.eyeHeight();
            case IN_BLOCK_STATE -> e.inBlockState();
            case ATTACHED_POS -> {
                var pos = hanging(e).attachedPos();
                yield new int[] {pos.x(), pos.y(), pos.z()};
            }
        };
    }

    /** 필드 리다이렉트 쓰기: 바닐라처럼 필드만 바꾼다(hurtMarked 는 다음 추적 때 속도 패킷 한 번 — EntityTracker). */
    static void writeField(org.domi.furnace.server.entity.Entity e, EntityEdit.SetField f) {
        switch (f.field()) {
            case HURT_TIME -> living(e, "hurtTime").hurtTime = (Integer) f.value();
            case HURT_DURATION -> living(e, "hurtDuration").hurtDuration = (Integer) f.value();
            case HURT_MARKED -> e.hurtMarked = (Boolean) f.value();
            case DELTA_MOVEMENT -> {
                double[] v = (double[]) f.value();
                e.setDeltaMovement(v[0], v[1], v[2]);
            }
            case MAX_AIR -> e.maxAirTicks = (Integer) f.value();
            case SUPPORTING_BLOCK -> throw new UnsupportedOperationException("mainSupportingBlockPos is read-only");
            case LAST_LAVA_CONTACT -> e.setLastLavaContactPos(posOf((int[]) f.value()));
            case LAST_CLIMBABLE_POS -> living(e, "lastClimbablePos").lastClimbablePos(posOf((int[]) f.value()));
            case PATROL_TARGET -> raider(e).setPatrolTargetRaw(posOf((int[]) f.value()));
            case MOVING_TARGET -> pathfinder(e).setMovingTarget(posOf((int[]) f.value()));
            case FRICTION_STATE -> living(e, "frictionState").frictionState = (Integer) f.value();
            case INVULNERABLE_TIME -> {
                if (e instanceof org.domi.furnace.server.entity.LivingEntity le) le.invulnerableTime = (Integer) f.value();
                else if ((Integer) f.value() != 0) throw new UnsupportedOperationException("only a living entity has an invulnerable time: " + e);
            }
            case EXP_SOURCE_ENTITY_ID -> {
                if (!(e instanceof org.domi.furnace.server.entity.ExperienceOrb o)) throw new IllegalArgumentException("not an experience orb: " + e);
                java.util.UUID id = (java.util.UUID) f.value();
                o.setSourceEntityId(new java.util.UUID(0L, 0L).equals(id) ? null : id);
            }
            case HAND_DROP_CHANCES, ARMOR_DROP_CHANCES -> throw new UnsupportedOperationException("the drop chance arrays are final");
            case EVOKER_WOLOLO_TARGET -> {
                if (!(e instanceof org.domi.furnace.server.entity.Evoker ev)) throw new IllegalArgumentException("not an evoker: " + e);
                Object s = f.value() == null || new java.util.UUID(0L, 0L).equals(f.value()) ? null : e.level().getTargetableByUuid((java.util.UUID) f.value());
                ev.setWololoTarget(s instanceof org.domi.furnace.server.entity.Sheep x ? x : null);
            }
            case FLUID_HEIGHT -> throw new UnsupportedOperationException("fluidHeight is read-only");
            case FLUID_ON_EYES -> throw new UnsupportedOperationException("fluidOnEyes is read-only");
            case OLD_X -> e.xo = (Double) f.value();
            case OLD_Y -> e.yo = (Double) f.value();
            case OLD_Z -> e.zo = (Double) f.value();
            case SHIELD_DELAY -> living(e, "shieldBlockingDelay").shieldBlockingDelay = (Integer) f.value();
            case EYE_HEIGHT -> throw new UnsupportedOperationException("eyeHeight follows the pose and size");
            case IN_BLOCK_STATE -> throw new UnsupportedOperationException("inBlockState is read-only");
            case ATTACHED_POS -> throw new UnsupportedOperationException("pos is read-only");
            case SWINGING_ARM -> throw new UnsupportedOperationException("swingingArm is read-only");
            case TRADING_PLAYER -> throw new UnsupportedOperationException("tradingPlayer is read-only");
            case EXPERIENCE_LEVEL, EXPERIENCE_TOTAL, EXPERIENCE_PROGRESS -> throw new IllegalArgumentException("only a player has experience: " + e);
            case SLEEP_COUNTER -> throw new IllegalArgumentException("only a player has a sleep counter: " + e);
            case AFFECTS_SPAWNING -> throw new IllegalArgumentException("only a player has affectsSpawning: " + e);
            case BEE_HIVE_POS -> bee(e).setHivePos(posOf((int[]) f.value()));
            case BEE_FLOWER_POS -> bee(e).setSavedFlowerPos(posOf((int[]) f.value()));
            case USE_ITEM -> living(e, "useItem").setUseItemRaw(ApiConvert.item((org.domi.furnace.api.item.ItemStack) f.value()));
            case USE_ITEM_REMAINING -> living(e, "useItemRemaining").useItemRemaining = (Integer) f.value();
            case TRIDENT_ITEM -> trident(e).setTridentItem(ApiConvert.item((org.domi.furnace.api.item.ItemStack) f.value()));
            case FIREWORK_ATTACHED_TO -> {
                java.util.UUID id = (java.util.UUID) f.value();
                Object t = null;
                if (!new java.util.UUID(0L, 0L).equals(id)) {
                    // 이 region 이 못 보는 생물(아직 월드 밖·다른 월드)은 붙지 않는다 — 서버는 다른 곳의 객체를 쥐지 않는다
                    t = e.level().getTargetableByUuid(id);
                    if (!(t instanceof org.domi.furnace.server.entity.Player) && !(t instanceof org.domi.furnace.server.entity.LivingEntity)) t = null;
                }
                rocket(e).setAttachedToField(t);
            }
            case HOOKED_IN -> {
                java.util.UUID id = (java.util.UUID) f.value();
                Object t = null;
                if (!new java.util.UUID(0L, 0L).equals(id)) {
                    t = e.level().getTargetableByUuid(id);   // 이 region 이 못 보는 엔티티는 null(위 로켓과 같다)
                }
                hook(e).setHookedInField(t);
            }
            case BREED_ITEM -> animal(e).setBreedItem(((org.domi.furnace.api.item.ItemStack) f.value()).isEmpty() ? null : ApiConvert.item((org.domi.furnace.api.item.ItemStack) f.value()));
        }
    }

    private static org.domi.furnace.server.entity.FireworkRocketEntity rocket(org.domi.furnace.server.entity.Entity e) {
        if (e instanceof org.domi.furnace.server.entity.FireworkRocketEntity r) return r;
        throw new IllegalArgumentException("not a firework rocket: " + e);
    }

    private static org.domi.furnace.server.entity.FishingHook hook(org.domi.furnace.server.entity.Entity e) {
        if (e instanceof org.domi.furnace.server.entity.FishingHook h) return h;
        throw new IllegalArgumentException("not a fishing hook: " + e);
    }

    private static org.domi.furnace.server.entity.Bee bee(org.domi.furnace.server.entity.Entity e) {
        if (e instanceof org.domi.furnace.server.entity.Bee b) return b;
        throw new IllegalArgumentException("not a bee: " + e);
    }

    private static int[] posArray(org.domi.furnace.server.block.Pos p) { return p == null ? null : new int[] {p.x(), p.y(), p.z()}; }

    /** 빈 배열은 없음(null). */
    private static org.domi.furnace.server.block.Pos posOf(int[] a) { return a == null || a.length == 0 ? null : new org.domi.furnace.server.block.Pos(a[0], a[1], a[2]); }

    private static org.domi.furnace.server.entity.ThrownTrident trident(org.domi.furnace.server.entity.Entity e) {
        if (e instanceof org.domi.furnace.server.entity.ThrownTrident t) return t;
        throw new IllegalArgumentException("not a thrown trident: " + e);
    }

    private static org.domi.furnace.server.entity.Mob mob(org.domi.furnace.server.entity.Entity e) {
        if (e instanceof org.domi.furnace.server.entity.Mob m) return m;
        throw new IllegalArgumentException("not a mob: " + e);
    }

    private static org.domi.furnace.server.entity.Animal animal(org.domi.furnace.server.entity.Entity e) {
        if (e instanceof org.domi.furnace.server.entity.Animal a) return a;
        throw new IllegalArgumentException("not an animal: " + e);
    }

    private static int[] supportingBlock(org.domi.furnace.server.entity.Entity e) {
        var p = e.supportingBlockPos();
        return p == null ? null : new int[] {p.x(), p.y(), p.z()};
    }

    private static org.domi.furnace.server.entity.ItemFrame itemFrame(org.domi.furnace.server.entity.Entity e) {
        if (!(e instanceof org.domi.furnace.server.entity.ItemFrame f)) throw new IllegalArgumentException("not an item frame: " + e);
        return f;
    }

    @Override
    public PlayerAbilities playerAbilities(org.domi.furnace.api.entity.Player player) {
        if (!(player instanceof PlayerHandle ph)) throw new IllegalArgumentException("not a server player: " + player);
        var a = ph.handle().vitals().abilitiesCopy();
        return new PlayerAbilities(a.invulnerable, a.flying, a.mayfly, a.instabuild, a.mayBuild, a.flyingSpeed, a.walkingSpeed);
    }

    @Override
    public void ackBlockChanges(org.domi.furnace.api.entity.Player player, int sequence) {
        if (sequence < 0) throw new IllegalArgumentException("Expected packet sequence nr >= 0");
        var p = serverPlayer(player, "ServerGamePacketListenerImpl#ackBlockChangesUpTo");
        var w = host.core().world(p.dimension());
        if (w == null) return;   // 월드를 옮기는 사이 — 그 플레이어의 블록 요청도 없다
        w.runAt(p.x(), p.z(), r -> r.level().ackBlockChangesUpTo(p, sequence));
    }

    @Override
    public int placeStepNow(org.domi.furnace.api.world.World world, int kind, int x, int y, int z, int state, org.domi.furnace.api.entity.Player placer,
                            org.domi.furnace.api.item.ItemStack item, boolean opData) {
        String what = switch (kind) {
            case PLACE_CUSTOM_DATA -> "BlockItem#updateCustomBlockEntityTag";
            case PLACE_SET_PLACED_BY -> "Block#setPlacedBy";
            default -> throw new IllegalArgumentException("unknown place step " + kind);
        };
        RegionLevel lv = ownedLevel(world, x, z, what);
        if (lv == null) return -1;
        var w = handle(world).handle();
        var stack = ApiConvert.item(item, w.itemRegistry());
        Pos p = new Pos(x, y, z);
        switch (kind) {
            case PLACE_CUSTOM_DATA -> {
                // 바닐라 updateCustomBlockEntityTag(서버 BlockPlacement 와 같은 판정 — 관리자 판정만 부르는 쪽이 Paper 규칙으로 넘긴다)
                var data = org.domi.furnace.server.item.ItemTools.blockEntityTag(stack);
                if (data == null) return 0;
                if (!(lv.getBlockEntity(p) instanceof org.domi.furnace.server.block.entity.BlockEntity be)) return 0;
                if (be.onlyOpCanSetNbt() && !opData) return 0;
                return be.loadCustomDataInto(lv, data) ? 1 : 0;
            }
            default -> {
                checkState(state);
                org.domi.furnace.server.block.BlockActor actor = null;
                if (placer != null) {
                    if (!(placer instanceof PlayerHandle ph)) throw new IllegalArgumentException(what + ": not a server player: " + placer);
                    var pl = ph.handle();
                    // setPlacedBy 는 넘긴 아이템을 쓴다 — 손은 비운 행위자(위치·시선·권한은 그 플레이어)
                    actor = new org.domi.furnace.server.block.PlayerActor(pl, org.domi.furnace.server.entity.ItemStack.EMPTY,
                            org.domi.furnace.server.entity.ItemStack.EMPTY, host.core().profilePermissions(org.domi.furnace.server.ServerCore.profileOf(pl)));
                }
                org.domi.furnace.server.block.BlockBehaviors.of(state).setPlacedBy(lv, p, state, actor, stack);
                return 0;
            }
        }
    }

    @Override
    public boolean underSpawnProtection(org.domi.furnace.api.world.World world, org.domi.furnace.api.entity.Player player, int x, int z) {
        if (!(player instanceof PlayerHandle ph)) throw new IllegalArgumentException("not a server player: " + player);
        return host.core().isUnderSpawnProtection(world.dimension(), x, z, ph.handle());
    }

    @Override
    public void setPlayerAbilities(org.domi.furnace.api.entity.Player player, PlayerAbilities v, boolean send) {
        if (!(player instanceof PlayerHandle ph)) throw new IllegalArgumentException("not a server player: " + player);
        var a = new org.domi.furnace.server.entity.Abilities();
        a.invulnerable = v.invulnerable();
        a.flying = v.flying();
        a.mayfly = v.mayfly();
        a.instabuild = v.instabuild();
        a.mayBuild = v.mayBuild();
        a.flyingSpeed = v.flyingSpeed();
        a.walkingSpeed = v.walkingSpeed();
        ph.handle().vitals().setAbilities(a, send);
    }

    @Override
    public org.domi.furnace.api.nbt.NbtCompound entitySaveAsPassengerNow(org.domi.furnace.api.entity.Entity entity) {
        Object internal;
        try {
            internal = PluginHost.currentInternals().entityNow(entity, Object.class);
        } catch (IllegalStateException gone) {
            return null;
        }
        if (!(internal instanceof org.domi.furnace.server.entity.Entity e)) return null;   // 플레이어는 저장하지 않는 종류
        var tag = e.saveAsPassenger();
        if (tag == null) return null;
        return ApiNbt.toApi((org.domi.furnace.server.net.io.nbt.NbtCompound) org.domi.furnace.server.net.io.nbt.NbtTags.thaw(org.domi.furnace.server.net.io.nbt.NbtTags.copy(tag)));
    }

    @Override
    public void entityRemoveNow(org.domi.furnace.api.entity.Entity entity, String reason) { entityRemoveNow(entity, reason, null); }

    @Override
    public void entityRemoveNow(org.domi.furnace.api.entity.Entity entity, String reason, String cause) {
        if (entity instanceof org.domi.furnace.api.entity.Player) throw new IllegalArgumentException("a player cannot be removed this way: " + entity.uniqueId());
        var why = org.domi.furnace.server.entity.Entity.RemovalReason.valueOf(reason);
        var because = cause == null ? null : org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.valueOf(cause);
        Object internal;
        try {
            internal = PluginHost.currentInternals().entityNow(entity, Object.class);
        } catch (IllegalStateException gone) {
            return;
        }
        if (internal instanceof org.domi.furnace.server.entity.Entity e) e.remove(why, because);
    }

    @Override
    public double entityPlaceNow(org.domi.furnace.api.entity.Entity entity, int what) {
        return entity instanceof EntityHandle h ? h.placeNow(what) : ChunkInternals.super.entityPlaceNow(entity, what);
    }

    @Override
    public boolean entityValidNow(org.domi.furnace.api.entity.Entity entity) { return entity instanceof EntityHandle h ? h.validNow() : entity.isValid(); }

    @Override
    public void entityDiscardNow(org.domi.furnace.api.entity.Entity entity) {
        if (entity instanceof org.domi.furnace.api.entity.Player) throw new IllegalArgumentException("a player cannot be discarded: " + entity.uniqueId());
        Object internal;
        try {
            internal = PluginHost.currentInternals().entityNow(entity, Object.class);
        } catch (IllegalStateException gone) {
            return;   // 이미 지워졌다 — 바닐라도 다시 지우면 아무 일 없다
        }
        if (internal instanceof org.domi.furnace.server.entity.Entity e) e.discard();
    }

    @Override
    public java.util.concurrent.atomic.AtomicInteger entityIdCounter() {
        return host.core().world().entityIds().counter();
    }

    @Override
    public int reserveEntityId(org.domi.furnace.api.world.World world, String kind) {
        String k = kind.indexOf(':') < 0 ? "minecraft:" + kind : kind;
        return handle(world).handle().entityIds().reserve(entityIdCount(k));
    }

    /** 엔티티 하나가 만들 때 잡는 번호 개수: 엔더 드래곤은 본체+파트 8(클라이언트가 id+1.. 을 파트에 쓴다), 나머지는 1. */
    private static int entityIdCount(String kind) {
        return "minecraft:ender_dragon".equals(kind) ? 9 : 1;
    }

    @Override
    public NmsEntityAdd addNmsEntityNow(org.domi.furnace.api.world.World world, int x, int z, String id, List<EntityOp> ops,
                                        String spawnReason, boolean fireEvents) {
        RegionLevel lv = ownedLevel(world, x, z, "ServerLevel#addFreshEntity");
        if (lv == null) return NmsEntityAdd.REFUSED;   // 청크가 로드되지 않았다
        var e = createNmsEntity(lv, id, ops);
        if (ownedLevel(world, (int) Math.floor(e.x()), (int) Math.floor(e.z()), "ServerLevel#addFreshEntity") != lv) {
            throw new org.domi.furnace.api.concurrent.ThreadOwnershipException("ServerLevel#addFreshEntity: the entity ended at " + e.x() + ", " + e.z()
                    + " but was routed to the region of " + x + ", " + z);
        }
        if (spawnReason != null) e.addingWithReason(spawnReason);
        // Paper ServerLevel#addEntity: 빈 아이템 엔티티는 넣지 않는다(이벤트 전에 거짓, 지우지 않음)
        if (fireEvents && e instanceof org.domi.furnace.server.entity.ItemEntity ie && ie.getItem().isEmpty()) return NmsEntityAdd.REFUSED;
        // 몹 목표 설계 M3: 넣기 전 객체를 진짜 엔티티로 옮긴다(스폰 이벤트 전 — 처리기가 넣기 전 객체를 써도 넣을 엔티티를 본다)
        var handle = EntityHandle.of(host, e);
        bindBeforeEvents(e, handle, ops);
        int r = lv.addFreshEntityResult(e, fireEvents);
        e.addedWithReason();
        if (r == org.domi.furnace.server.block.ChunkLevel.ADDED) return new NmsEntityAdd(handle, false, false);
        // Paper doEntityAddEventCalling: 이벤트를 취소했거나 처리기가 지웠으면 그 엔티티를 지운다. UUID 겹침은 지우지 않는다
        return new NmsEntityAdd(null, r == org.domi.furnace.server.block.ChunkLevel.ADD_CANCELLED, r == org.domi.furnace.server.block.ChunkLevel.ADD_DUPLICATE);
    }

    /** NMS 로 만든 엔티티 하나: 서버 엔티티를 만들고 기록한 조작을 차례로 재생한다. */
    private org.domi.furnace.server.entity.Entity createNmsEntity(org.domi.furnace.server.block.ChunkLevel lv, String id, List<EntityOp> ops) {
        return createNmsEntity(lv, id, ops, false);
    }

    /** throwaway 면 월드에 넣지 않을 엔티티라 번호를 레벨에서 받지 않는다(맨 앞에 번호 기록이 없으면 1 로 만든다). */
    private org.domi.furnace.server.entity.Entity createNmsEntity(org.domi.furnace.server.block.ChunkLevel lv, String id, List<EntityOp> ops, boolean throwaway) {
        // 맨 앞 묶음(EntityRandom·EntityId): 그 씨앗의 엔티티 난수·그 번호로 만든다(월드 밖에서 칸을 미리 본 엔티티 — 생성자 난수 선택·번호를 같게)
        int lead = 0;
        EntityOp.EntityRandom seed = null;
        EntityOp.EntityId fixedId = null;
        while (lead < ops.size()) {
            if (ops.get(lead) instanceof EntityOp.EntityRandom r && seed == null) seed = r;
            else if (ops.get(lead) instanceof EntityOp.EntityId i && fixedId == null) fixedId = i;
            else break;
            lead++;
        }
        final EntityOp.EntityRandom fseed = seed;
        // 낚시찌는 종류만으로는 못 만들지만(바닐라 공장이 null) 생성자는 공개다: new FishingHook(player, level, luck, lureSpeed) — 주인·자리·속도는 뒤따르는 조작이 정한다
        java.util.function.Supplier<org.domi.furnace.server.entity.Entity> make = id.equals("minecraft:fishing_bobber")
                ? () -> new org.domi.furnace.server.entity.FishingHook(lv, lv.nextEntityId()) : () -> org.domi.furnace.server.entity.Entities.create(lv, id);
        java.util.function.Supplier<org.domi.furnace.server.entity.Entity> withSeed = fseed == null ? make
                : () -> org.domi.furnace.server.entity.Entity.withRandomSeed(fseed.seed(), make);
        var e = fixedId != null ? org.domi.furnace.server.block.ChunkLevel.withEntityId(fixedId.id(), entityIdCount(id), withSeed)
                : throwaway ? org.domi.furnace.server.block.ChunkLevel.withEntityId(1, entityIdCount(id), withSeed) : withSeed.get();
        if (e == null) throw new IllegalArgumentException("entity type that cannot be created: " + id);
        for (int i = 0; i < ops.size(); i++) applyOp(e, id, ops.get(i), i < lead);
        return e;
    }

    /** Paper 앉은 자세(EntityEdit.SitPose): 길들인 동물·여우. */
    private static void sitPose(org.domi.furnace.server.entity.Entity e, EntityEdit.SitPose sp) {
        if (e instanceof org.domi.furnace.server.entity.TamableAnimal t) t.setInSittingPose(sp.sit(), sp.fireEvent());
        else if (e instanceof org.domi.furnace.server.entity.Fox f) f.setSitting(sp.sit(), sp.fireEvent());
        else throw new IllegalArgumentException("sit pose on an entity that cannot sit: " + e.type().name());
    }

    /** 스포너 수레 조작(EntityEdit.OnSpawner): 수레의 BaseSpawner 에 바닐라 같은 이름 메서드·필드. */
    private static Object spawnerOp(org.domi.furnace.server.entity.Entity e, EntityEdit.OnSpawner sp) {
        if (!(e instanceof org.domi.furnace.server.entity.MinecartSpawner cart)) throw new IllegalArgumentException("not a spawner minecart: " + e.type().name());
        var pos = new org.domi.furnace.server.block.Pos(sp.x(), sp.y(), sp.z());
        return spawnerBody(cart.spawner(), cart.level(), pos, v -> cart.broadcastEntityEvent((byte) v), sp);
    }

    /** 스포너 보기의 조작 하나(수레·스포너 블록 공통). 위치는 수레면 조작이 싣고, 블록이면 그 블록의 칸. */
    private static Object spawnerBody(org.domi.furnace.server.block.entity.BaseSpawner spawner, org.domi.furnace.server.block.ChunkLevel level,
                                      org.domi.furnace.server.block.Pos pos, java.util.function.IntConsumer broadcast, EntityEdit.OnSpawner sp) {
        switch (sp.op()) {
            case "getInt" -> { return spawner.intValue(sp.key()); }
            case "setInt" -> spawner.setIntValue(sp.key(), sp.value());
            case "near" -> { return spawner.isNearPlayer(level, pos); }
            case "setEntityId" -> spawner.setEntityId(sp.text(), level, level.random(), pos);
            case "delay" -> spawner.resetTimer(level, pos);
            case "tick" -> spawner.serverTick(level, pos);
            case "broadcast" -> broadcast.accept(sp.value());
            case "save" -> { return ApiNbt.toApi(spawner.save(new org.domi.furnace.server.net.io.nbt.NbtCompound())); }
            case "load" -> spawner.load(ApiNbt.toServer(sp.tag()));
            case "setNext" -> { return spawner.setNextSpawnDataTag(level, pos, ApiNbt.toServer(sp.tag())); }
            case "setPotentials" -> {
                var list = ApiNbt.toServer(sp.tag()).tags().get("SpawnPotentials");
                if (!(list instanceof org.domi.furnace.server.net.io.nbt.NbtList l)) throw new IllegalArgumentException("SpawnPotentials list missing");
                return spawner.setSpawnPotentialsTag(l);
            }
            default -> throw new IllegalArgumentException("spawner op " + sp.op());
        }
        return null;
    }

    /** 명령 블록 수레 조작(EntityEdit.OnCommandBlock): 수레의 BaseCommandBlock 필드 하나. */
    private static Object commandBlockOp(org.domi.furnace.server.entity.Entity e, EntityEdit.OnCommandBlock op) {
        if (!(e instanceof org.domi.furnace.server.entity.MinecartCommandBlock cart)) throw new IllegalArgumentException("not a command block minecart: " + e.type().name());
        if (op.key().equals("sync")) {   // MinecartCommandBase#onUpdated: 명령·마지막 출력 칸 데이터를 지금 값으로
            cart.syncCommandData();
            return null;
        }
        if (op.key().equals("perform")) return performCommandBlock(cart.commandBlock(), cart.level());
        return commandBlockField(cart.commandBlock(), op);
    }

    /**
     * BaseCommandBlock.performCommand 의 서버 위임(Paper 처럼 동기 결과): 소유 스레드에서 서버 performCommand 를 부르면 명령이 도는 동안 이 틱 안에서
     * 결과를 기다린다(예산을 넘기면 PENDING — 명령은 이미 시작됐으니 Paper 의 true 와 같게 true). 이미 이번 틱에 돌았거나(NOT_RUN)
     * 앞 실행이 아직 도는 중(BUSY)이면 false. 호출 스레드가 소유 스레드가 아니면 호출 쪽(ownedLevel·엔티티 편집 큐)이 주 스레드로 넘긴다.
     */
    private static Object performCommandBlock(org.domi.furnace.server.block.entity.BaseCommandBlock b, org.domi.furnace.server.block.BlockLevel level) {
        var r = b.performCommand(level, lv -> {});
        return r == org.domi.furnace.server.block.entity.BaseCommandBlock.Performed.RAN
                || r == org.domi.furnace.server.block.entity.BaseCommandBlock.Performed.PENDING;
    }

    /** BaseCommandBlock 필드 하나(수레·명령 블록 공통). 쓰기는 바닐라 필드 대입이라 명령을 바꿔도 성공 횟수는 그대로다. */
    private static Object commandBlockField(org.domi.furnace.server.block.entity.BaseCommandBlock b, EntityEdit.OnCommandBlock op) {
        Object v = op.value();
        switch (op.key()) {
            case "command" -> {
                if (!op.write()) return b.command();
                int count = b.successCount();
                b.setCommand((String) v);
                b.setSuccessCount(count);
            }
            case "name" -> {
                if (!op.write()) return b.name();
                b.setCustomName((org.domi.furnace.api.text.Text) v);
            }
            case "lastOutput" -> {
                if (!op.write()) return b.rawLastOutput();
                b.setLastOutput((org.domi.furnace.api.text.Text) v);
            }
            case "successCount" -> {
                if (!op.write()) return b.successCount();
                b.setSuccessCount((Integer) v);
            }
            case "trackOutput" -> {
                if (!op.write()) return b.isTrackOutput();
                b.setTrackOutput((Boolean) v);
            }
            case "updateLastExecution" -> {
                if (!op.write()) return b.updateLastExecution();
                b.setUpdateLastExecution((Boolean) v);
            }
            case "lastExecution" -> {
                if (!op.write()) return b.lastExecution();
                b.setLastExecution((Long) v);
            }
            default -> throw new IllegalArgumentException("command block field " + op.key());
        }
        return null;
    }

    @Override
    public Object blockEntityLootableNow(org.domi.furnace.api.world.World world, Object blockEntity, EntityEdit.OnLootable op) {
        if (!(blockEntity instanceof org.domi.furnace.server.block.entity.ContainerBlockEntity be) || be.lootableData() == null)
            throw new IllegalArgumentException("not a lootable container block entity: " + blockEntity);
        return lootableOp(be.lootableData(), op);
    }

    /** 전리품 용기 다시 채우기 기록 조작(EntityEdit.OnLootable) — 블록 엔티티·엔티티 공통. */
    private static Object lootableOp(org.domi.furnace.server.loot.LootableData d, EntityEdit.OnLootable op) {
        switch (op.op()) {
            case "get" -> {
                return switch (op.key()) {
                    case "lastFill" -> d.lastFill();
                    case "nextRefill" -> d.nextRefill();
                    case "numRefills" -> d.numRefills();
                    default -> throw new IllegalArgumentException("lootable field " + op.key());
                };
            }
            case "set" -> {
                switch (op.key()) {
                    case "lastFill" -> d.setLastFill((Long) op.value());
                    case "nextRefill" -> d.setNextRefill((Long) op.value());
                    case "numRefills" -> d.setNumRefills((Integer) op.value());
                    default -> throw new IllegalArgumentException("lootable field " + op.key());
                }
                return null;
            }
            case "hasLooted" -> { return d.hasPlayerLooted(op.player()); }
            case "lastLooted" -> { return d.getLastLooted(op.player()); }
            case "setLooted" -> {
                d.setPlayerLootedState(op.player(), Boolean.TRUE.equals(op.value()));
                return null;
            }
            case "load" -> {
                d.load(ApiNbt.toServer((org.domi.furnace.api.nbt.NbtCompound) op.value()));
                return null;
            }
            case "save" -> {
                var base = new org.domi.furnace.server.net.io.nbt.NbtCompound();
                d.save(base);
                return ApiNbt.toApi(base);
            }
            default -> throw new IllegalArgumentException("lootable op " + op.op());
        }
    }

    @Override
    public Object blockEntityCommandBlockNow(org.domi.furnace.api.world.World world, Object blockEntity, EntityEdit.OnCommandBlock op) {
        if (!(blockEntity instanceof org.domi.furnace.server.block.entity.CommandBlockEntity be))
            throw new IllegalArgumentException("not a command block entity: " + blockEntity);
        if (op.key().equals("perform")) {
            var pos = be.pos();
            return performCommandBlock(be.logic(), ownedLevel(world, pos.x(), pos.z(), "BaseCommandBlock#performCommand"));
        }
        return commandBlockField(be.logic(), op);
    }

    @Override
    public Object blockEntitySpawnerOpNow(org.domi.furnace.api.world.World world, Object blockEntity, EntityEdit.OnSpawner op) {
        if (!(blockEntity instanceof org.domi.furnace.server.block.entity.SpawnerBlockEntity be))
            throw new IllegalArgumentException("not a spawner block entity: " + blockEntity);
        RegionLevel lv = ownedLevel(world, be.pos().x(), be.pos().z(), "SpawnerBlockEntity#getSpawner");
        if (lv == null) throw new IllegalArgumentException("the spawner is not owned by this thread");
        return spawnerBody(be.spawner(), lv, be.pos(), v -> be.spawner().broadcastEvent(lv, be.pos(), v), op);
    }

    /** 몹 종류별 NMS 설정(EntityEdit.MobCall): 슬라임 크기·길들임·벌 구르기. */
    private static void mobCall(org.domi.furnace.server.entity.Entity e, EntityEdit.MobCall mc) {
        switch (mc.op()) {
            case "slimeSize" -> {
                if (!(e instanceof org.domi.furnace.server.entity.Slime s)) throw new IllegalArgumentException("slime size on a non-slime: " + e.type().name());
                s.setSize(mc.n(), mc.a());
            }
            case "tame" -> {
                if (!(e instanceof org.domi.furnace.server.entity.TamableAnimal t)) throw new IllegalArgumentException("tame on a non-tamable: " + e.type().name());
                t.setTame(mc.a());
            }
            case "beeRolling" -> {
                if (!(e instanceof org.domi.furnace.server.entity.Bee bee)) throw new IllegalArgumentException("rolling on a non-bee: " + e.type().name());
                bee.setRolling(mc.a());
            }
            case "dropLeash" -> {
                if (!(e instanceof org.domi.furnace.server.entity.Mob mob)) throw new IllegalArgumentException("leash on a non-mob: " + e.type().name());
                mob.dropLeash(mc.a(), mc.b());
            }
            case "refreshBrain" -> {
                if (!(e instanceof org.domi.furnace.server.entity.Villager v)) throw new IllegalArgumentException("villager brain on a non-villager: " + e.type().name());
                v.refreshBrain(v.level());
            }
            default -> throw new IllegalArgumentException("mob call " + mc.op());
        }
    }

    /** 발사체 주인(EntityEdit.OwnerCall): 레벨에서 UUID 로 찾아 바닐라 setOwner 를 부른다. 못 찾으면 UUID 만 적고 다음 틱에 서버가 다시 찾는다. */
    private static void ownerCall(org.domi.furnace.server.entity.Entity e, EntityEdit.OwnerCall oc) {
        if (!(e instanceof org.domi.furnace.server.entity.Projectile p)) throw new IllegalArgumentException("owner on a non-projectile: " + e.type().name());
        if (p.level().getTargetableByUuid(oc.owner()) instanceof org.domi.furnace.server.entity.Targetable t) {
            p.setOwner(t);
        } else {
            p.setOwnerUuid(oc.owner());
        }
    }

    private static org.domi.furnace.server.entity.Mob mobOf(org.domi.furnace.server.entity.Entity e) {
        if (!(e instanceof org.domi.furnace.server.entity.Mob mob)) throw new IllegalArgumentException("not a mob: " + e);
        return mob;
    }

    /** 낙타 자세 조작(EntityEdit.CamelPose). */
    private static void camelPose(org.domi.furnace.server.entity.Entity e, int action, long gameTime) {
        if (!(e instanceof org.domi.furnace.server.entity.Camel camel)) throw new IllegalArgumentException("camel pose on an entity that is not a camel: " + e.type().name());
        switch (action) {
            case 0 -> camel.sitDown(gameTime);
            case 1 -> camel.standUp(gameTime);
            case 2 -> camel.standUpInstantly(gameTime);
            default -> throw new IllegalArgumentException("camel pose action " + action);
        }
    }

    /** 막대 가속 상태의 조작 하나(EntityEdit.OnSteering). */
    private static Object steeringOp(org.domi.furnace.server.entity.Entity e, EntityEdit.OnSteering st) {
        org.domi.furnace.server.entity.ItemBasedSteering s = e instanceof org.domi.furnace.server.entity.Pig p ? p.steering()
                : e instanceof org.domi.furnace.server.entity.Strider sd ? sd.steering() : null;
        if (s == null) throw new IllegalArgumentException("not a pig or strider: " + e);
        return switch (st.op()) {
            case "boosting" -> s.isBoosting();
            case "setBoosting" -> { s.setBoosting(st.value() != 0); yield null; }
            case "boostTime" -> s.boostTime();
            case "setBoostTime" -> { s.setBoostTime(st.value()); yield null; }
            case "boost" -> s.boostWithTotal(st.value());
            case "tick" -> { s.tickBoost(); yield null; }
            case "factor" -> s.boostFactor();
            case "total" -> s.totalBoostTicks();
            case "setTicks" -> { s.setBoostTicks(st.value()); yield null; }
            case "saddle" -> s.hasSaddle();
            case "setSaddle" -> { s.setSaddle(st.value() != 0); yield null; }
            case "onSynced" -> { s.onSynced(); yield null; }
            default -> throw new IllegalArgumentException("unknown steering op " + st.op());
        };
    }

    /** 기록한 조작 하나를 재생한다(first = 맨 앞 묶음의 조작 — EntityRandom·EntityId 는 거기서만, 생성 때 이미 썼다). */
    private void applyOp(org.domi.furnace.server.entity.Entity e, String id, EntityOp op, boolean first) {
        switch (op) {
            case EntityOp.EntityRandom r -> {
                if (!first) throw new IllegalArgumentException("EntityRandom must be in the leading ops");
            }
            case EntityOp.EntityId r -> {
                if (!first) throw new IllegalArgumentException("EntityId must be in the leading ops");
            }
            case EntityOp.RandomState r -> ServerEntityRandom.restore(e, r);
            case EntityOp.SetPersistentData p -> e.replacePersistentData(ApiNbt.toServer(p.values()));
            case EntityOp.Load l -> e.load((org.domi.furnace.server.net.io.nbt.NbtCompound) org.domi.furnace.server.net.io.nbt.NbtTags.freeze(ApiNbt.toServer(l.tag())));
            case EntityOp.AbsMoveTo m -> e.absMoveTo(m.x(), m.y(), m.z(), m.yRot(), m.xRot());
            case EntityOp.MoveTo m -> e.moveTo(m.x(), m.y(), m.z(), m.yRot(), m.xRot());
            case EntityEdit.OnNav n -> {
                if (!NavBridge.setting(n.edit())) throw new IllegalArgumentException("navigation needs a world: " + n.edit());
                NavBridge.apply(mobOf(e), n.edit());
            }
            case EntityEdit.OnBrain b -> {
                if (!BrainBridge.setting(b.edit())) throw new IllegalArgumentException("the brain needs a world: " + b.edit());
                BrainBridge.apply(mobOf(e), b.edit());
            }
            case EntityEdit.OnSteering st -> steeringOp(e, st);
            case EntityOp.PortCall c -> c.call().apply(e);
            case EntityOp.SetUuid u -> e.setUuid(u.uuid());
            case EntityOp.SetYHeadRot h -> {
                if (e instanceof org.domi.furnace.server.entity.LivingEntity le) le.setYHeadRot(h.yHeadRot());
            }
            case EntityOp.HangingRotate r -> hanging(e).rotate(r.rotation());
            case EntityOp.SetItemFrameRotation r -> itemFrame(e).setRotation(r.rotation());
            case EntityEdit.SetPos p -> applySetter(e, p);
            case EntityEdit.SetRot r -> applySetter(e, r);
            case EntityEdit.SetFlag f -> applySetter(e, f);
            case EntityEdit.SetCustomName n -> applySetter(e, n);
            case EntityEdit.SetTicksFrozen t -> applySetter(e, t);
            case EntityEdit.StartUsingItem u -> applySetter(e, u);
            case EntityEdit.StopUsingItem u -> applySetter(e, u);
            case EntityEdit.AnimateHurt h -> applySetter(e, h);
            case EntityEdit.SetField f -> applySetter(e, f);
            case EntityEdit.ReadAdditional r -> applySetter(e, r);
            case EntityEdit.SetNamedField f -> applySetter(e, f);
            case EntityEdit.CamelPose c -> camelPose(e, c.action(), c.gameTime());   // 재생: 부른 때 월드의 시간(샌드박스 시간은 0)
            case EntityEdit.SitPose sp -> sitPose(e, sp);
            case EntityEdit.MobCall mc -> mobCall(e, mc);
            case EntityEdit.OwnerCall oc -> ownerCall(e, oc);
            case EntityEdit.OnSpawner sp -> spawnerOp(e, sp);
            case EntityEdit.OnCommandBlock cb -> commandBlockOp(e, cb);
            case EntityEdit.SetPose sp -> e.setPose(sp.pose());
            case EntityOp.SetData d -> setData(e, id, d);
            case EntityOp.GoalPin g -> goalOp(e, g);
            case EntityOp.GoalPinHeld g -> goalOp(e, g);
            case EntityOp.GoalSetField g -> goalOp(e, g);
            case EntityOp.GoalSetFlags g -> goalOp(e, g);
            case EntityOp.GoalCreate g -> goalOp(e, g);
            case EntityOp.GoalAdopt g -> goalOp(e, g);
            case EntityOp.GoalAdd g -> goalOp(e, g);
            case EntityOp.GoalAddWrapped g -> goalOp(e, g);
            case EntityOp.GoalRemove g -> goalOp(e, g);
            case EntityOp.GoalRemoveFromSet g -> goalOp(e, g);
            case EntityOp.GoalControlFlag g -> goalOp(e, g);
            case EntityOp.GoalSetNoAi g -> goalOp(e, g);
            case EntityOp.GoalConfigure g -> goalOp(e, g);
            case EntityOp.AddHook h -> { }   // 넣을 때만 — bindBeforeEvents
            case EntityOp.AfterInsert h -> { }   // 넣을 때만 — bindBeforeEvents 가 서버 엔티티에 단다
            case EntityOp.Overrides o -> { }   // 넣을 때만 — bindBeforeEvents
            // 다시 재생(샌드박스를 처음부터 열 때·넣을 때): 효과 이벤트는 부른 때 이미 났다 — 그때의 결정을 이벤트 없이 차례로 쓴다
            case EntityOp.StateCall c -> org.domi.furnace.server.entity.LivingEntity.withPotionReplay(c.potionDecisions(),
                    () -> StateCalls.invoke(EntityStateImpl.of(host, e), c.path()));
        }
    }

    /** 몹 목표 조작 하나(몹 목표 설계 M3) — 샌드박스와 넣을 때의 재생이 같은 길이다. ref 표는 그 몹에 붙는다. */
    private static void goalOp(org.domi.furnace.server.entity.Entity e, EntityOp op) {
        if (!(e instanceof org.domi.furnace.server.entity.Mob mob)) throw new IllegalArgumentException("goal edits on an entity that is not a mob: " + e.type().name());
        if (mob.compatGoalRefs == null) mob.compatGoalRefs = new java.util.IdentityHashMap<>();
        var refs = mob.compatGoalRefs;
        switch (op) {
            case EntityOp.GoalPin g -> {
                var list = sel(mob, g.targets()).visibleGoals();
                if (g.index() < 0 || g.index() >= list.size()) return;
                var w = list.get(g.index());
                var inner = w.getGoal();
                // 구조가 같을 때만 묶는다(바닐라 클래스·우선순위·깃발) — 다르면 그 ref 를 쓰는 뒤 조작이 실패한다
                if (!GoalClasses.vanillaName(inner.getClass()).equals(g.vanillaClass()) || w.getPriority() != g.priority() || (g.flags() >= 0 && flagMask(inner) != g.flags())) return;
                Object had = refs.get(g.goalRef());
                if (had != null && had != inner) return;
                refs.putIfAbsent(g.wrappedRef(), w);
                refs.put(g.goalRef(), inner);
            }
            case EntityOp.GoalPinHeld g -> {
                var inner = NamedEntityFields.goal(mob, g.key());
                if (inner == null || !GoalClasses.vanillaName(inner.getClass()).equals(g.vanillaClass())) return;
                Object had = refs.get(g.goalRef());
                if (had == null || had == inner) refs.put(g.goalRef(), inner);
            }
            case EntityOp.GoalSetField g -> new MobGoalsImpl(mob, true).setNamedField(ref(refs, g.goalRef(), org.domi.furnace.server.entity.ai.Goal.class), g.key(), g.value());
            case EntityOp.GoalSetFlags g -> new MobGoalsImpl(mob, true).setFlags(ref(refs, g.goalRef(), org.domi.furnace.server.entity.ai.Goal.class), g.flags());
            case EntityOp.GoalCreate g -> {
                Object[] a = g.args().toArray();
                for (int i = 0; i < a.length; i++) a[i] = goalArg(a[i]);
                var made = CompatVanillaGoals.create(mob, g.vanillaClass(), a);
                if (made == null) throw new UnsupportedOperationException("no vanilla goal constructor " + g.vanillaClass() + " for " + g.args());   // 호환 계층이 M2b-2 안내로 바꾼다
                refs.put(g.ref(), made);
            }
            case EntityOp.GoalAdopt g -> refs.put(g.ref(), new CompatGoal(mob, g.callbacks()));
            case EntityOp.GoalAdd g -> sel(mob, g.targets()).addGoal(g.priority(), ref(refs, g.goalRef(), org.domi.furnace.server.entity.ai.Goal.class));
            case EntityOp.GoalAddWrapped g -> sel(mob, g.targets()).addToSet(ref(refs, g.wrappedRef(), org.domi.furnace.server.entity.ai.WrappedGoal.class));
            case EntityOp.GoalRemove g -> {
                var s = sel(mob, g.targets());
                if (g.goalRef() instanceof GoalRef) {
                    s.removeGoal(ref(refs, g.goalRef(), org.domi.furnace.server.entity.ai.Goal.class));
                    return;
                }
                // 플러그인 목표 객체: 그것을 감싼 어댑터(바닐라는 같은 객체인지로 찾는다 — 없으면 아무것도 안 한다)
                for (org.domi.furnace.server.entity.ai.WrappedGoal w : s.visibleGoals()) {
                    if (w.getGoal() instanceof CompatGoal c && c.target == g.goalRef()) {
                        s.removeGoal(c);
                        return;
                    }
                }
            }
            case EntityOp.GoalRemoveFromSet g -> {
                java.util.Set<Object> hit = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
                for (Object r : g.wrappedRefs()) hit.add(ref(refs, r, org.domi.furnace.server.entity.ai.WrappedGoal.class));
                sel(mob, g.targets()).removeFromSet(hit::contains);
            }
            case EntityOp.GoalControlFlag g -> sel(mob, g.targets()).setControlFlag(org.domi.furnace.server.entity.ai.Goal.Flag.values()[g.control()], g.enabled());
            case EntityOp.GoalSetNoAi g -> mob.setNoAi(g.noAi());
            case EntityOp.GoalConfigure g -> {
                Object[] a = g.args().toArray();
                for (int i = 0; i < a.length; i++) a[i] = goalArg(a[i]);
                CompatVanillaGoals.configure(ref(refs, g.goalRef(), org.domi.furnace.server.entity.ai.Goal.class), g.call(), a);
            }
            default -> throw new IllegalArgumentException("not a goal edit: " + op);
        }
    }

    /** 바닐라 목표 생성자 매개변수: API 기록 → CompatVanillaGoals 의 서버 값(CompatVanillaGoals 는 api.internal 을 쓰지 않는다 — 어댑터 경계). */
    static Object goalArg(Object o) {
        if (o instanceof GoalTargets t) return new CompatVanillaGoals.Targets(t.playersOnly(), t.types());
        if (o instanceof GoalItems g) return new CompatVanillaGoals.Items(g.items(), g.test(), g.owner(), g.alive());
        if (o instanceof ChunkInternals.GoalEntities g) {
            var test = g.test();
            // 후보 → API 핸들(주인 스레드가 쥔 엔티티만 — 아니면 wrapEntity 가 ThreadOwnershipException, 그 후보만 거짓)
            java.util.function.Predicate<org.domi.furnace.server.entity.Targetable> server =
                    t -> test.test(PluginHost.currentInternals().wrapEntity(t));
            return new CompatVanillaGoals.Entities(server, test, g.owner(), g.alive());
        }
        if (o instanceof ChunkInternals.GoalClassList g) {
            java.util.List<CompatVanillaGoals.Targets> any = new java.util.ArrayList<>(g.any().size());
            for (GoalTargets t : g.any()) any.add(new CompatVanillaGoals.Targets(t.playersOnly(), t.types()));
            return new CompatVanillaGoals.Classes(java.util.List.copyOf(any));
        }
        return o;
    }

    private static boolean goalEdit(EntityOp op) {
        return op instanceof EntityOp.GoalPin || op instanceof EntityOp.GoalPinHeld || op instanceof EntityOp.GoalSetField || op instanceof EntityOp.GoalSetFlags || op instanceof EntityOp.GoalCreate || op instanceof EntityOp.GoalAdopt || op instanceof EntityOp.GoalAdd
                || op instanceof EntityOp.GoalAddWrapped || op instanceof EntityOp.GoalRemove || op instanceof EntityOp.GoalRemoveFromSet || op instanceof EntityOp.GoalControlFlag
                || op instanceof EntityOp.GoalSetNoAi || op instanceof EntityOp.GoalConfigure;
    }

    private static org.domi.furnace.server.entity.ai.GoalSelector sel(org.domi.furnace.server.entity.Mob mob, boolean targets) {
        return targets ? mob.targetSelector() : mob.goalSelector();
    }

    private static <T> T ref(java.util.Map<Object, Object> refs, Object ref, Class<T> type) {
        Object o = refs.get(ref);
        if (!type.isInstance(o)) throw new IllegalArgumentException("a goal made before the mob was added does not match the added mob (its goal list differs)");
        return type.cast(o);
    }

    /** 서버 깃발 비트(GoalControl 순서). */
    static int flagMask(org.domi.furnace.server.entity.ai.Goal goal) {
        int m = 0;
        for (org.domi.furnace.server.entity.ai.Goal.Flag f : goal.getFlags()) m |= 1 << f.ordinal();
        return m;
    }

    /**
     * 재생을 마친 엔티티를 넣기 전(스폰 이벤트 전, 주인 스레드): 목표 ref 를 진짜 서버 객체로 옮기고 보기 shim 을 붙인 뒤 ref 표를 뗀다(호환 객체를 서버 몹이
     * 붙잡지 않게), 그리고 {@link EntityOp.AddHook} 을 부른다.
     */
    private void bindBeforeEvents(org.domi.furnace.server.entity.Entity e, org.domi.furnace.api.entity.Entity handle, List<EntityOp> ops) {
        if (e instanceof org.domi.furnace.server.entity.Mob m && m.compatGoalRefs != null) {
            var refs = m.compatGoalRefs;
            m.compatGoalRefs = null;
            for (var en : refs.entrySet()) {
                if (!(en.getKey() instanceof GoalRef r)) continue;
                Object view = r.bindWorld(en.getValue());
                if (view == null) continue;
                if (en.getValue() instanceof org.domi.furnace.server.entity.ai.WrappedGoal w) w.compatView = view;
                else if (en.getValue() instanceof org.domi.furnace.server.entity.ai.Goal g) g.compatView = view;
            }
        }
        for (EntityOp op : ops) if (op instanceof EntityOp.Overrides o) e.overrides = new OverrideHooks(host, o.overrides());   // 첫 틱 전에(T-237)
        for (EntityOp op : ops) if (op instanceof EntityOp.AddHook h) h.beforeEvents().accept(handle);
        Runnable after = null;
        for (EntityOp op : ops) {
            if (!(op instanceof EntityOp.AfterInsert a)) continue;
            Runnable prev = after, next = () -> a.hook().accept(handle);
            after = prev == null ? next : () -> { prev.run(); next.run(); };
        }
        e.afterInsert = after;
    }

    /** 호환 계층의 재정의 걸개({@code api.internal.EntityOverrides})를 서버 엔티티가 아는 {@link org.domi.furnace.server.entity.EntityHooks} 로 감싼다(비트 값은 같다). */
    static final class OverrideHooks extends org.domi.furnace.server.entity.EntityHooks {
        private final PluginHost host;
        private final org.domi.furnace.api.internal.EntityOverrides o;

        OverrideHooks(PluginHost host, org.domi.furnace.api.internal.EntityOverrides o) {
            super(o.mask());
            this.host = host;
            this.o = o;
        }

        @Override public void tick() { o.tick(); }
        @Override public void rideTick() { o.rideTick(); }
        @Override public void move(int mover, double dx, double dy, double dz) { o.move(mover, dx, dy, dz); }
        @Override public void handlePortal() { o.handlePortal(); }
        @Override public boolean isAffectedByFluids() { return o.isAffectedByFluids(); }
        @Override public boolean dismountsUnderwater() { return o.dismountsUnderwater(); }
        @Override public boolean canChangeDimensions() { return o.canChangeDimensions(); }

        /**
         * 서버 피해 입구 값 → 바닐라 DamageSource 꼴: 위치 있는 출처면 그 원인·직접·위치, 아니면 원인 = 때린 쪽, 직접 = 직접 엔티티(없으면 때린 쪽 — 바닐라 근접 피해는
         * DamageSource(type, attacker) 로 둘이 같다). 원래 서버 값은 origin 으로 실어 같은 출처의 super.hurt 가 그대로 쓰게 한다.
         */
        @Override
        public boolean hurt(org.domi.furnace.server.entity.Entity.Damage source, float amount, org.domi.furnace.server.entity.Targetable attacker,
                            org.domi.furnace.server.entity.Entity direct, org.domi.furnace.server.entity.damage.DamageSource positioned) {
            String type = typeKey(source.type());
            org.domi.furnace.api.entity.Entity causing, dir;
            double[] pos = null;
            if (positioned != null) {
                causing = api(positioned.causing());
                dir = api(positioned.direct());
                pos = positioned.position() == null ? null : positioned.position().clone();
            } else {
                causing = api(attacker);
                dir = direct != null ? api(direct) : causing;
            }
            return o.hurt(new org.domi.furnace.api.internal.EntityOverrides.Hurt(type, amount, causing, dir, pos,
                    new HurtOrigin(type, source, attacker, direct, positioned)));
        }

        private org.domi.furnace.api.entity.Entity api(Object t) {
            return t instanceof org.domi.furnace.server.entity.Player p ? host.player(p)
                    : t instanceof org.domi.furnace.server.entity.Entity e ? EntityHandle.of(host, e) : null;
        }
    }

    /** 서버가 만든 피해의 원래 값(걸개 → 플러그인 → super.hurt 로 돌아올 때 그대로 쓴다). */
    private record HurtOrigin(String type, org.domi.furnace.server.entity.Entity.Damage source, org.domi.furnace.server.entity.Targetable attacker,
                              org.domi.furnace.server.entity.Entity direct, org.domi.furnace.server.entity.damage.DamageSource positioned) {}

    /** 서버 피해 원인 → 호환 계층이 바닐라 DamageSource 로 만들 재료(양은 없다). */
    private static org.domi.furnace.api.internal.EntityOverrides.Hurt hurtOf(PluginHost host, org.domi.furnace.server.entity.damage.DamageSource d) {
        return new org.domi.furnace.api.internal.EntityOverrides.Hurt(typeKey(d.type().key()), 0.0F, riderApi(host, d.causing()), riderApi(host, d.direct()),
                d.position() == null ? null : d.position().clone(), d);
    }

    /** {@link #hurtOf} 의 반대: 서버가 준 값이면 그 서버 값 그대로, 아니면 이 레벨에서 엔티티를 찾는다. */
    private static org.domi.furnace.server.entity.damage.DamageSource damageSourceOf(org.domi.furnace.server.block.ChunkLevel level, org.domi.furnace.api.internal.EntityOverrides.Hurt h) {
        if (h.origin() instanceof org.domi.furnace.server.entity.damage.DamageSource d) return d;
        return new org.domi.furnace.server.entity.damage.DamageSource(org.domi.furnace.server.entity.damage.DamageType.byKey(h.type()),
                riderIn(level, h.causing()), riderIn(level, h.direct()), h.position());
    }

    private static org.domi.furnace.server.entity.Rider riderIn(org.domi.furnace.server.block.ChunkLevel level, org.domi.furnace.api.entity.Entity who) {
        if (who == null) return null;
        Object t = level.getTargetableByUuid(who.uniqueId());
        if (t == null) t = level.entities().get(who.uniqueId());
        if (t instanceof org.domi.furnace.server.entity.Rider r) return r;
        throw new IllegalArgumentException("the damage source names entity " + who.uniqueId() + ", which is not in this region");
    }

    private static org.domi.furnace.api.entity.Entity riderApi(PluginHost host, org.domi.furnace.server.entity.Rider r) {
        return r instanceof org.domi.furnace.server.entity.Player p ? host.player(p) : r instanceof org.domi.furnace.server.entity.Entity e ? EntityHandle.of(host, e) : null;
    }

    private static String typeKey(String type) { return type.indexOf(':') < 0 ? "minecraft:" + type : type; }

    /**
     * 플러그인 재정의 안의 {@code super.hurt(source, amount)}(T-237 HURT): 서버가 만든 출처를 그대로 넘겼으면 원래 서버 값으로, 플러그인이 만든 출처면
     * Paper 피해 API 와 같은 길(ApiDamage — 엔티티는 그 레벨에서 uuid 로 찾는다)로 서버 피해를 걸개 없이 한 번 돈다. 주인 스레드(entityNow 가 봤다).
     */
    private static Object defaultHurt(org.domi.furnace.server.entity.Entity e, List<Object> args) {
        if (args.size() != 1 || !(args.get(0) instanceof org.domi.furnace.api.internal.EntityOverrides.Hurt h)) {
            throw new IllegalArgumentException("hurt takes one Hurt: " + args);
        }
        if (h.origin() instanceof HurtOrigin o && o.type().equals(typeKey(h.type()))) {
            return e.hurtDefault(o.source(), h.amount(), o.attacker(), o.direct(), o.positioned());
        }
        var level = e.level();
        if (level == null) return false;
        var src = ApiDamage.source(level, h.type(), h.causing() == null ? null : h.causing().uniqueId(),
                h.direct() == null ? null : h.direct().uniqueId(), h.position());
        var attacker = src.attacker();
        var direct = src.directEntity();
        if (direct == attacker) direct = null;   // 근접(직접 = 원인)은 때린 쪽만 있는 피해
        String path = h.type().startsWith("minecraft:") ? h.type().substring("minecraft:".length()) : h.type();
        return e.hurtDefault(ApiDamage.of(path, attacker), h.amount(), attacker, direct, h.position() != null ? src : null);
    }

    /** 바닐라 SynchedEntityData#set: 칸 번호·값 종류를 그 종류의 배치로 확인하고 서버 칸에 쓴다(값이 바뀌면 종류별 훅). */
    private static boolean setData(org.domi.furnace.server.entity.Entity e, String kind, EntityOp.SetData d) {
        var layout = org.domi.furnace.server.plugin.packet.EntityData767.layout(kind);
        var type = d.value().dataType();
        if (layout == null || d.index() < 0 || d.index() >= layout.length || layout[d.index()] != type) {
            throw new IllegalArgumentException(kind + " has no data slot " + d.index() + " of value kind " + (type == null ? null : type.name()));
        }
        return e.entityData().set(d.index(), entityData().toServer(d.value()), d.force());
    }

    /** 서버 칸 값 ↔ API 값 변환(블록·아이템 레지스트리는 리소스에서 읽은 1.21.1 표). */
    private static org.domi.furnace.server.plugin.packet.EntityData767 entityData() {
        return ENTITY_DATA.get();
    }

    private static final java.util.function.Supplier<org.domi.furnace.server.plugin.packet.EntityData767> ENTITY_DATA = new java.util.function.Supplier<>() {
        private volatile org.domi.furnace.server.plugin.packet.EntityData767 v;

        @Override
        public org.domi.furnace.server.plugin.packet.EntityData767 get() {
            var x = v;
            if (x == null) v = x = new org.domi.furnace.server.plugin.packet.ProtocolTable(() -> null, () -> null).entityData();
            return x;
        }
    };

    @Override
    public List<EntityDataSlot> entityDataDefaults(String kind) {
        String k = kind.indexOf(':') < 0 ? "minecraft:" + kind : kind;
        List<EntityDataSlot> l = DEFAULTS.get(k);
        if (l == null) {
            l = detachedEntityData(k, List.of());
            List<EntityDataSlot> prev = DEFAULTS.putIfAbsent(k, l);
            if (prev != null) l = prev;
        }
        return l;
    }

    private static final java.util.Map<String, List<EntityDataSlot>> DEFAULTS = new java.util.concurrent.ConcurrentHashMap<>();

    @Override
    public List<EntityDataSlot> detachedEntityData(String kind, List<EntityOp> ops) {
        String k = kind.indexOf(':') < 0 ? "minecraft:" + kind : kind;
        // 빈 레벨: 청크·저장·방송 없음, 엔티티 번호는 그 안에서만 센다(전역 번호 발급기·월드 난수를 건드리지 않는다)
        return slots(createNmsEntity(new org.domi.furnace.server.entity.SandboxLevel(), k, ops));
    }

    private static List<EntityDataSlot> slots(org.domi.furnace.server.entity.Entity e) {
        var d = e.entityData();
        var conv = entityData();
        List<EntityDataSlot> out = new java.util.ArrayList<>(d.size());
        for (int i = 0; i < d.size(); i++) {
            out.add(new EntityDataSlot(i, conv.toApi(d.serializer(i), d.defaultValue(i)), conv.toApi(d.serializer(i), d.get(i)), d.dirty(i)));
        }
        return List.copyOf(out);
    }

    @Override
    public DetachedEntityData openDetachedEntityData(String kind, List<EntityOp> ops) {
        String k = kind.indexOf(':') < 0 ? "minecraft:" + kind : kind;
        return new Detached(k, createNmsEntity(new org.domi.furnace.server.entity.SandboxLevel(), k, ops));
    }

    /** 빈 레벨의 엔티티 하나를 쥐고 조작을 하나씩 재생한다. 그 엔티티는 이 객체 밖으로 나가지 않는다(어느 region 소유도 아니다). */
    private final class Detached implements DetachedEntityData {
        private final String kind;
        private final org.domi.furnace.server.entity.Entity entity;
        private List<EntityDataSlot> slots;
        /** 실패한 조작의 예외. 뒤의 호출은 같은 객체를 다시 던진다(스택은 처음 실패한 자리 — 원인을 가리키도록 일부러 새로 만들지 않는다). */
        private Throwable failed;

        Detached(String kind, org.domi.furnace.server.entity.Entity entity) {
            this.kind = kind;
            this.entity = entity;
        }

        private void rethrowIfFailed() {
            if (failed instanceof RuntimeException r) throw r;
            if (failed instanceof Error e) throw e;
        }

        @Override
        public synchronized List<EntityDataSlot> slots() {
            rethrowIfFailed();
            if (slots == null) slots = ChunkInternalsImpl.slots(entity);
            return slots;
        }

        @Override
        public synchronized List<EntityDataSlot> apply(EntityOp op) {
            rethrowIfFailed();
            result = null;
            try {
                if (op instanceof EntityOp.StateCall sc) {
                    decisions = sc.potionDecisions();   // 이 호출이 샌드박스에서 돌며 낸 효과 이벤트의 결정이 여기 담긴다
                    try {
                        result = StateCalls.invoke(EntityStateImpl.of(host, entity), sc.path());
                    } finally {
                        decisions = null;
                    }
                } else if (op instanceof EntityOp.PortCall pc) {
                    result = pc.call().apply(entity);
                } else if (op instanceof EntityEdit.OnSteering st) {
                    result = steeringOp(entity, st);
                } else applyOp(entity, kind, op, false);
            } catch (RuntimeException ex) {
                // 몹 목표 조작의 거절은 몹을 바꾸기 전에 난다(생성자 검사·지원 안 하는 생성자·모르는 ref·몹이 아님) — 그 조작만 실패하고 재생 상태는 그대로 쓴다(몹 목표 설계 M3)
                // 상태 호출(StateCall)의 거절도 같다 — 인자 검사가 바꾸기 전에 난다(모르는 효과 이름·없는 속성·종류에 맞지 않는 호출)
                boolean rejected = (goalEdit(op) && (op instanceof EntityOp.GoalCreate || ex instanceof IllegalArgumentException || ex instanceof UnsupportedOperationException))
                        || op instanceof EntityOp.StateCall || op instanceof EntityEdit.OnNav && ex instanceof IllegalArgumentException   // 길찾기 조작의 거절도 바꾸기 전에 난다
                        || op instanceof EntityEdit.OnBrain && ex instanceof IllegalArgumentException   // 두뇌 조작도 값·이름을 먼저 바꿔 본다
                        || ex instanceof org.domi.furnace.api.internal.port.PortRefused;   // 이식 줄의 거절은 서버 메서드를 부르기 전에 난다
                if (!rejected) failed = ex;
                throw ex;
            } catch (Error ex) {
                failed = ex;   // 엔티티가 조작 도중 상태일 수 있다 — 처음부터 재생해도 여기서 늘 실패한다(Error 도 잠근다: 반쯤 바뀐 엔티티를 다시 쓰지 않는다)
                throw ex;
            }
            slots = null;
            return slots();
        }

        @Override
        public synchronized org.domi.furnace.api.nbt.NbtCompound saveAdditional() {
            rethrowIfFailed();
            return ApiNbt.toApi(entity.additionalSaveData());
        }

        @Override
        public synchronized org.domi.furnace.api.nbt.NbtCompound save(boolean withId) {
            rethrowIfFailed();
            if (withId) {
                var tag = entity.saveAsPassenger();   // 탄 엔티티의 save 거절(거짓)은 호환 계층이 한다 — 여기서는 승객까지 저장
                // 저장이 탑승 연결 변경(세션 잠금 없이 도는 거울)과 동시면 연결 변경 이전·이후 중 하나를 본다(승객 목록은 통째로 바뀌는 불변 목록이라 반쯤 바뀐 것은 보지 않는다)
                if (tag == null) return null;
                return ApiNbt.toApi((org.domi.furnace.server.net.io.nbt.NbtCompound) org.domi.furnace.server.net.io.nbt.NbtTags.thaw(org.domi.furnace.server.net.io.nbt.NbtTags.copy(tag)));
            }
            return ApiNbt.toApi(org.domi.furnace.server.command.builtin.DataCommands.entityData(entity));
        }

        @Override
        public synchronized Object field(org.domi.furnace.api.internal.ChunkInternals.EntityField field) {
            rethrowIfFailed();
            return readField(entity, field);
        }

        @Override
        public synchronized Object navigation(ChunkInternals.NavEdit read) {
            rethrowIfFailed();
            if (!NavBridge.reading(read)) throw new IllegalArgumentException("navigation needs a world: " + read);
            return NavBridge.apply(mobOf(entity), read);
        }

        @Override
        public synchronized Object readEdit(EntityEdit read) {
            rethrowIfFailed();
            if (read instanceof EntityEdit.OnBrain b && BrainBridge.reading(b.edit())) return BrainBridge.apply(mobOf(entity), b.edit());
            if (read instanceof EntityEdit.OnSteering st && st.reading()) return steeringOp(entity, st);
            throw new IllegalArgumentException("needs a world: " + read);
        }

        @Override
        public synchronized <T> T portRead(java.util.function.Function<Object, T> call) {
            rethrowIfFailed();
            return call.apply(entity);
        }

        @Override
        public synchronized Object namedField(String key) {
            rethrowIfFailed();
            return NamedEntityFields.read(entity, key);
        }

        @Override
        public synchronized ChunkInternals.EntityRandomView random() {
            rethrowIfFailed();
            return new ServerEntityRandom(entity.random());
        }

        @Override
        public synchronized org.domi.furnace.api.persistence.PersistentDataView persistentData() {
            rethrowIfFailed();
            return NbtPersistentData.snapshot(entity.persistentData(false));
        }

        @Override
        public synchronized org.domi.furnace.api.nbt.NbtCompound editPersistentData(java.util.function.Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
            rethrowIfFailed();
            var cur = entity.persistentData(false);
            var work = cur == null ? new org.domi.furnace.server.net.io.nbt.NbtCompound() : cur.copy();
            edit.accept(new NbtPersistentData(work, false));   // 던지면 샌드박스는 그대로(콜백은 사본에 돌린다)
            entity.replacePersistentData(work);
            return ApiNbt.toApi(work);
        }

        /** 가장 최근 StateCall 의 결과({@link #lastResult}). */
        private Object result;

        /** 지금 돌고 있는 StateCall 의 효과 이벤트 결정 목록(없으면 null). */
        private List<Integer> decisions;

        @Override
        public synchronized void potionHook(PotionHook hook) {
            rethrowIfFailed();
            if (!(entity.level() instanceof org.domi.furnace.server.entity.SandboxLevel sandbox)) throw new IllegalStateException("not a sandbox entity");
            sandbox.events(new org.domi.furnace.server.plugin.GameEvents() {
                @Override public boolean wantsPotionEffect() { return decisions != null; }

                @Override
                public int potionEffect(org.domi.furnace.server.entity.Rider who, org.domi.furnace.server.effect.MobEffectInstance oldEffect,
                                        org.domi.furnace.server.effect.MobEffectInstance newEffect,
                                        org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause,
                                        org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Action action, boolean override) {
                    int r;
                    try {
                        r = hook.decide(oldEffect == null ? null : EntityStateImpl.Living.toApi(oldEffect), newEffect == null ? null : EntityStateImpl.Living.toApi(newEffect),
                                cause, action, override);
                    } catch (Throwable t) {
                        // 처리기가 던지면 이 StateCall 은 효과를 쓰던 도중에 멈춘다 — 반쯤 바뀐 샌드박스를 다시 쓰지 않도록 세션을 잠근다(기록은 이 조작을 담지 않았다)
                        failed = t;
                        throw t;
                    }
                    if (decisions != null) decisions.add(r);
                    return r;
                }
            });
        }

        // 탑승 거울(ride·dismount·eject)은 세션 잠금을 잡지 않는다 — 호출하는 쪽(호환 계층의 LINKS)이 연결 변경을 직렬화한다. 세션 잠금은 플러그인 효과 처리기가 쥔 채
        // 돌 수 있어(potionHook) 여기서 그 잠금을 기다리면 처리기 안의 addPassenger 와 교착한다. 이 셋이 만지는 것(탈것·승객 목록·다시 타기 기다림·자세)은 StateCall 이 만지지 않는다.
        @Override
        public boolean ride(DetachedEntityData vehicle, boolean force) {
            rethrowIfFailed();
            return entity.mountInSandbox(((Detached) vehicle).entity, force);
        }

        @Override
        public boolean dismount() {
            rethrowIfFailed();
            return entity.dismountInSandbox();
        }

        @Override
        public boolean eject() {
            rethrowIfFailed();
            return entity.ejectInSandbox();
        }

        @Override
        public synchronized Object lastResult() {
            rethrowIfFailed();
            return result;
        }

        @Override
        public synchronized java.util.UUID entityUuid() {
            rethrowIfFailed();
            return entity.uuid();
        }

        @Override
        public synchronized List<Class<?>> stateTypes() {
            rethrowIfFailed();
            List<Class<?>> out = new java.util.ArrayList<>();
            for (Class<?> c = EntityStateImpl.of(host, entity).getClass(); c != null; c = c.getSuperclass()) {
                for (Class<?> i : c.getInterfaces()) if (org.domi.furnace.api.entity.EntityState.class.isAssignableFrom(i) && !out.contains(i)) out.add(i);
            }
            return List.copyOf(out);
        }

        @Override
        public synchronized Object read(List<ChunkInternals.Call> path) {
            rethrowIfFailed();
            return StateCalls.invoke(EntityStateImpl.of(host, entity), path);
        }

        private MobGoals goals;

        @Override
        public synchronized MobGoals mobGoals() {
            rethrowIfFailed();
            if (!(entity instanceof org.domi.furnace.server.entity.Mob m)) return null;
            if (goals == null) {
                // 읽기만 — 모든 호출을 이 객체의 잠금 안에서(플러그인 코드는 부르는 쪽이 잠금 밖에서 돌린다)
                MobGoals impl = new MobGoalsImpl(m, true);
                goals = (MobGoals) java.lang.reflect.Proxy.newProxyInstance(MobGoals.class.getClassLoader(), new Class<?>[] {MobGoals.class}, (proxy, method, args) -> {
                    if (method.getDeclaringClass() == Object.class) return method.invoke(impl, args);
                    synchronized (Detached.this) {
                        rethrowIfFailed();
                        try {
                            return method.invoke(impl, args);
                        } catch (java.lang.reflect.InvocationTargetException ex) {
                            throw ex.getCause();
                        }
                    }
                });
            }
            return goals;
        }

        @Override
        public synchronized float[] dimensions() {
            rethrowIfFailed();
            return new float[] {entity.bbWidth(), entity.bbHeight(), entity.eyeHeight()};
        }

        @Override
        public synchronized org.domi.furnace.api.world.Aabb boundingBox() {
            rethrowIfFailed();
            return ApiBoxes.of(entity.boundingBox());
        }

        @Override
        public synchronized Object goalRef(Object ref) {
            return entity instanceof org.domi.furnace.server.entity.Mob m && m.compatGoalRefs != null ? m.compatGoalRefs.get(ref) : null;
        }
    }

    @Override
    public NmsGroupAdd addNmsEntityWithPassengersNow(org.domi.furnace.api.world.World world, int x, int z, NmsEntitySpec root,
                                                                                  String spawnReason) {
        int count = countSpecs(root);
        List<org.domi.furnace.api.entity.Entity> out = new java.util.ArrayList<>(java.util.Collections.nCopies(count, null));
        RegionLevel lv = ownedLevel(world, x, z, "ServerLevel#tryAddFreshEntityWithPassengers");
        if (lv == null) return new NmsGroupAdd(out, GroupResult.NOT_LOADED);   // 청크가 로드되지 않았다
        List<org.domi.furnace.server.entity.Entity> made = new java.util.ArrayList<>(java.util.Collections.nCopies(count, null));
        var e = buildNms(lv, root, made, new int[1]);
        e.reapplyPosition();   // 바닐라는 첫 틱에 탈것이 승객을 제자리에 놓는다. 먼 Pos 로 저장된 승객이 다른 region 에 걸리지 않게 먼저 놓는다
        if (ownedLevel(world, (int) Math.floor(e.x()), (int) Math.floor(e.z()), "ServerLevel#tryAddFreshEntityWithPassengers") != lv) {
            throw new org.domi.furnace.api.concurrent.ThreadOwnershipException("ServerLevel#tryAddFreshEntityWithPassengers: the entity ended at " + e.x() + ", "
                    + e.z() + " but was routed to the region of " + x + ", " + z);
        }
        if (spawnReason != null) for (var m : made) if (m != null) m.addingWithReason(spawnReason);
        // 몹 목표 설계 M3: 스폰 이벤트 전에 넣기 전 객체를 진짜 엔티티로 옮긴다(태우지 못한 승객도 — 넣지 못하면 호환 계층이 되돌린다)
        List<NmsEntitySpec> specs = new java.util.ArrayList<>(count);
        flatten(root, specs);
        List<org.domi.furnace.api.entity.Entity> handles = new java.util.ArrayList<>(java.util.Collections.nCopies(count, null));
        for (int i = 0; i < count; i++) {
            var m = made.get(i);
            if (m == null) continue;
            handles.set(i, EntityHandle.of(host, m));
            bindBeforeEvents(m, handles.get(i), specs.get(i).ops());
        }
        int added = lv.addFreshEntityGroupResult(e);
        for (var m : made) if (m != null) m.addedWithReason();
        if (added != org.domi.furnace.server.block.ChunkLevel.ADDED) {
            return new NmsGroupAdd(out, added == org.domi.furnace.server.block.ChunkLevel.ADD_DUPLICATE ? GroupResult.UUID_TAKEN : GroupResult.CANCELLED);
        }
        for (int i = 0; i < count; i++) {
            var m = made.get(i);
            // 태우지 못한 승객은 넣지 않았다(바닐라도 그 승객은 월드에 들지 않는다)
            if (m != null && lv.entities().contains(m)) out.set(i, handles.get(i));
        }
        return new NmsGroupAdd(out, GroupResult.ADDED);
    }

    /** spec 을 깊이 우선 차례로({@link #buildNms} 의 made 와 같은 차례). */
    private static void flatten(NmsEntitySpec s, List<NmsEntitySpec> out) {
        out.add(s);
        for (var p : s.passengers()) flatten(p, out);
    }

    private static int countSpecs(NmsEntitySpec s) {
        int n = 1;
        for (var p : s.passengers()) n += countSpecs(p);
        return n;
    }

    /** 바닐라 loadEntityRecursive 의 뒷부분: 승객을 깊이 우선으로 만들어 강제로 태운다. made 의 자리는 spec 의 깊이 우선 차례. */
    private org.domi.furnace.server.entity.Entity buildNms(RegionLevel lv, NmsEntitySpec spec, List<org.domi.furnace.server.entity.Entity> made, int[] next) {
        int at = next[0]++;
        var e = createNmsEntity(lv, spec.id(), spec.ops());
        made.set(at, e);
        // 못 타면 그 승객은 함께 넣기에 들지 않는다. 아직 월드 밖이라 탑승 이벤트는 없다(Paper 와 같다 — 넣을 때 스폰 이벤트만)
        for (var ps : spec.passengers()) buildNms(lv, ps, made, next).startRidingBeforeAdd(e);
        return e;
    }

    @Override
    public org.domi.furnace.api.entity.Player detachedPlayer(org.domi.furnace.api.world.World world, java.util.UUID uuid, String name,
                                                             List<org.domi.furnace.api.entity.ProfileProperty> properties) {
        var w = handle(world).handle();
        var props = new java.util.ArrayList<org.domi.furnace.server.players.GameProfile.Property>(properties.size());
        for (var q : properties) props.add(new org.domi.furnace.server.players.GameProfile.Property(q.name(), q.value(), q.signature()));
        var p = org.domi.furnace.server.entity.Player.detached(w.entityIds().next(), java.util.Objects.requireNonNull(uuid, "uuid"),
                java.util.Objects.requireNonNull(name, "name"), props, w.dimension());
        var spawn = w.defaultSpawn();   // 바닐라 Player(level, sharedSpawnPos, sharedSpawnAngle, profile) → moveTo(x+0.5, y+1, z+0.5, angle, 0)
        p.moveDetached(spawn.x() + 0.5, spawn.y() + 1, spawn.z() + 0.5, spawn.yaw(), 0.0F);
        return host.player(p);
    }

    @Override
    public void renumberDetachedPlayer(org.domi.furnace.api.entity.Player player, int id) {
        if (!(player instanceof PlayerHandle ph) || !ph.handle().isDetached()) {
            throw new IllegalArgumentException("not a detached player made by detachedPlayer: " + player);
        }
        ph.handle().renumberDetached(id);
    }

    @Override
    public void tickDetachedPlayer(org.domi.furnace.api.entity.Player player, String method) {
        if (!(player instanceof PlayerHandle ph) || !ph.handle().isDetached()) {
            throw new IllegalArgumentException("not a detached player made by detachedPlayer: " + player);
        }
        ph.handle().tickDetached(method);
    }

    @Override
    public void moveDetachedPlayer(org.domi.furnace.api.entity.Player player, double x, double y, double z, float yRot, float xRot) {
        if (!(player instanceof PlayerHandle ph) || !ph.handle().isDetached()) {
            throw new IllegalArgumentException("not a detached player made by detachedPlayer: " + player);
        }
        ph.handle().moveDetached(x, y, z, yRot, xRot);
    }

    @Override
    public void sendSystemMessage(org.domi.furnace.api.entity.Player player, org.domi.furnace.api.text.Text message, boolean overlay) {
        if (!(player instanceof PlayerHandle ph)) throw new IllegalArgumentException("not a server player: " + player);
        ph.handle().sendSystemMessage(message, overlay);
    }

    @Override
    public org.domi.furnace.api.text.Text resolveText(org.domi.furnace.api.text.Text text, org.domi.furnace.api.command.CommandSourceView context,
                                                      org.domi.furnace.api.entity.Entity subject, boolean selectorsAllowed) {
        org.domi.furnace.server.command.CommandSource src = null;
        if (context != null) {
            src = VanillaArgs.source(host, context);
            // Paper bypassSelectorPermissions: 글 해석에서 권한을 보는 곳은 선택자(EntitySelector.checkPermissions — 단계 2)뿐이다
            src = selectorsAllowed ? src.withMaximumPermission(2) : src.withPermission(0);
        }
        try {
            return org.domi.furnace.server.command.ComponentUtils.resolveNow(src, text, subject == null ? null : PluginCommandNodes.rider(subject));
        } catch (org.domi.furnace.server.command.brigadier.CommandSyntaxException e) {
            throw VanillaArgs.error(e);
        }
    }

    @Override
    public int inventoryChangesNow(org.domi.furnace.api.entity.Player player) {
        return serverPlayer(player, "Inventory#getTimesChanged").inventory().changes();
    }

    @Override
    public String useItemOnAsPlayer(org.domi.furnace.api.world.World world, org.domi.furnace.api.entity.Player player, int hand, int x, int y, int z,
                                    int face, double hitX, double hitY, double hitZ, boolean inside) {
        String what = "ServerPlayerGameMode#useItemOn";
        if (!(player instanceof PlayerHandle ph)) throw new IllegalArgumentException("not a server player: " + player);
        Region r = ownedLoaded(world, x >> 4, z >> 4, what);
        if (r == null || !r.chunkLoaded(new ChunkPos(x >> 4, z >> 4))) {
            throw new IllegalStateException(what + ": the chunk at " + x + ", " + z + " is not loaded");
        }
        var p = ph.handle();
        if (p.isDetached()) throw new IllegalArgumentException(what + ": the player is not connected");
        var hit = new org.domi.furnace.server.block.Hit(new Pos(x, y, z), face, hitX, hitY, hitZ, inside);
        return r.useItemOnAsPlayer(p, hand, hit).name();
    }

    @Override
    public BlockDestroy destroyBlockAsPlayer(org.domi.furnace.api.world.World world, org.domi.furnace.api.entity.Player player, int x, int y, int z,
                                             org.domi.furnace.api.item.ItemStack main, org.domi.furnace.api.item.ItemStack off) {
        String what = "ServerPlayerGameMode#destroyBlock";
        if (!(player instanceof PlayerHandle ph)) throw new IllegalArgumentException("not a server player: " + player);
        Region r = ownedLoaded(world, x >> 4, z >> 4, what);
        if (r == null || !r.chunkLoaded(new ChunkPos(x >> 4, z >> 4))) {
            throw new IllegalStateException(what + ": the chunk at " + x + ", " + z + " is not loaded");
        }
        var p = ph.handle();
        Pos pos = new Pos(x, y, z);
        if (!p.isDetached()) return new BlockDestroy(r.destroyBlockAsPlayer(p, pos), null, null);
        // 월드에 없는 플레이어(T-212): 넘겨 받은 두 손으로, 접속한 플레이어와 같은 블록 부수기 이벤트(Paper 처럼 — 결정 S2)
        RegionLevel lv = r.level();
        var w = handle(world).handle();
        var core = host.core();
        var items = w.itemRegistry();
        var actor = new org.domi.furnace.server.block.BreakerActor(p, ApiConvert.item(main, items), ApiConvert.item(off, items), null,
                core.profilePermissions(org.domi.furnace.server.ServerCore.profileOf(p)), false, -1);
        var breakHost = new org.domi.furnace.server.block.BlockBreaking.Host() {
            public void sendBlockUpdate(org.domi.furnace.server.block.BlockLevel level, Pos at) {}   // 연결이 없다

            public boolean allowBreak(org.domi.furnace.server.block.BlockLevel level, Pos at, int state) { return decideBreak(level, at, state, 0).allowed(); }

            public boolean controlsBreak() {
                var bus = core.events();
                return bus.hasSubscribers(org.domi.furnace.api.event.block.BlockBreakEvent.class)
                        || bus.hasSubscribers(org.domi.furnace.api.event.block.BlockDropItemEvent.class);
            }

            public org.domi.furnace.server.block.BlockBreaking.BreakDecision decideBreak(org.domi.furnace.server.block.BlockLevel level, Pos at, int state, int exp) {
                var bus = core.events();
                if (!bus.hasSubscribers(org.domi.furnace.api.event.block.BlockBreakEvent.class)) {
                    return new org.domi.furnace.server.block.BlockBreaking.BreakDecision(true, true, exp);
                }
                var ev = bus.call(new org.domi.furnace.api.event.block.BlockBreakEvent(p.dimension(), new BlockPos(at.x(), at.y(), at.z()),
                        w.blockRegistry().nameOf(state), host.player(p), exp));
                return new org.domi.furnace.server.block.BlockBreaking.BreakDecision(!ev.isCancelled(), ev.dropItems(), ev.expToDrop());
            }

            public java.util.List<org.domi.furnace.server.entity.ItemEntity> dropItems(org.domi.furnace.server.block.BlockLevel level, Pos at, int oldState,
                    java.util.List<org.domi.furnace.server.entity.ItemEntity> items) {
                return lv.gameEvents().blockDropItem(p, p.dimension(), at, oldState, items);
            }

            public boolean owns(Pos at) { return ownsChunk(world, at.x() >> 4, at.z() >> 4); }
        };
        if (!p.beginDetachedUse()) {   // useItemNow 와 같다 — 같은 플레이어를 두 region 이 동시에 쓰지 않는다
            throw new IllegalStateException(what + ": the player " + p.name() + " is already used on another thread");
        }
        boolean destroyed;
        p.currentLevel = lv;
        try {
            destroyed = p.breaking().destroyBlock(lv, actor, breakHost, pos);
        } finally {
            p.currentLevel = null;
            p.endDetachedUse();
        }
        return new BlockDestroy(destroyed, ApiConvert.item(actor.itemInHand(0), items), ApiConvert.item(actor.itemInHand(1), items));
    }

    @Override
    public Object playerField(org.domi.furnace.api.entity.Player player, EntityField field) {
        var sp = anyServerPlayer(player, "playerField");
        var v = sp.vitals();
        return switch (field) {
            case HURT_TIME -> v.hurtTime();
            case HURT_DURATION -> v.hurtDuration();
            case HURT_MARKED -> sp.isHurtMarked();
            case DELTA_MOVEMENT -> sp.motion().velocity();   // 서버 물리 그림자의 공개 사본(어느 스레드에서든)
            case MAX_AIR -> sp.vitals().maxAir();
            case SUPPORTING_BLOCK -> {
                var pos = sp.motion().supportingBlockPos();
                yield pos == null ? null : new int[] {pos.x(), pos.y(), pos.z()};
            }
            case LAST_LAVA_CONTACT -> posArray(sp.lastLavaContactPos());
            case LAST_CLIMBABLE_POS -> throw new UnsupportedOperationException("a player does not track the last climbable position");
            case PATROL_TARGET -> throw new IllegalArgumentException("a player is not a patrolling monster");
            case MOVING_TARGET -> throw new IllegalArgumentException("a player is not a pathfinding mob");
            case FRICTION_STATE -> sp.vitals().frictionState();
            case EVOKER_WOLOLO_TARGET -> throw new IllegalArgumentException("a player is not an evoker");
            case INVULNERABLE_TIME -> v.invulnerableTime();
            case EXP_SOURCE_ENTITY_ID -> throw new IllegalArgumentException("a player is not an experience orb");
            case HAND_DROP_CHANCES, ARMOR_DROP_CHANCES -> throw new IllegalArgumentException("a player is not a mob");
            case FLUID_HEIGHT -> new double[] {sp.motion().fluidHeight(true), sp.motion().fluidHeight(false)};
            case FLUID_ON_EYES -> new boolean[] {sp.motion().eyeInWater(), sp.motion().eyeInLava()};
            case AFFECTS_SPAWNING -> sp.affectsSpawning();
            case BEE_HIVE_POS, BEE_FLOWER_POS -> throw new IllegalArgumentException("a player is not a bee");
            case USE_ITEM -> sp.usingHand < 0 ? org.domi.furnace.api.item.ItemStack.EMPTY : apiItem(sp.inventory().get(sp.usingHand == 0 ? sp.inventory().heldWindowSlot() : 45));
            case USE_ITEM_REMAINING -> sp.usingHand < 0 ? 0 : sp.usingTicks;
            case SLEEP_COUNTER -> sp.sleepCounter();
            case EXPERIENCE_LEVEL -> sp.vitals().xpLevel();
            case EXPERIENCE_TOTAL -> sp.vitals().xpTotal();
            case EXPERIENCE_PROGRESS -> sp.vitals().xpProgress();
            case OLD_X -> sp.motion().oldX();
            case OLD_Y -> sp.motion().oldY();
            case OLD_Z -> sp.motion().oldZ();
            case SHIELD_DELAY -> sp.vitals().shieldBlockingDelay();
            case EYE_HEIGHT -> sp.eyeHeight();
            case IN_BLOCK_STATE -> {
                // Paper getInBlockState 는 비어 있으면 그 자리에서 읽는다. 플러그인이 만든 접속자는 서버 물리가 돌지 않아 늘 그 자리에서 읽는다
                int id = sp instanceof org.domi.furnace.server.entity.DrivenPlayer d && d.body() != null ? -1 : sp.motion().inBlockState();
                var lvl = sp.currentLevel;
                if (id < 0 && lvl != null) {
                    id = lvl.getBlockState(new org.domi.furnace.server.block.Pos(org.domi.furnace.server.entity.Entity.floor(sp.x()),
                            org.domi.furnace.server.entity.Entity.floor(sp.y()), org.domi.furnace.server.entity.Entity.floor(sp.z())));
                }
                yield id;
            }
            case ATTACHED_POS -> throw new IllegalArgumentException("a player is not a block-attached entity");
            case SWINGING_ARM -> sp.swingingArmIndex();
            case TRADING_PLAYER -> throw new IllegalArgumentException("a player is not a merchant");
            case BREED_ITEM -> throw new IllegalArgumentException("a player is not an animal");
            case TRIDENT_ITEM -> throw new IllegalArgumentException("a player is not a trident");
            case HOOKED_IN -> throw new IllegalArgumentException("a player is not a fishing hook");
            case FIREWORK_ATTACHED_TO -> throw new IllegalArgumentException("a player is not a firework rocket");
        };
    }

    @Override
    public void setPlayerField(org.domi.furnace.api.entity.Player player, EntityField field, Object value) {
        var sp = anyServerPlayer(player, "setPlayerField");
        var v = sp.vitals();
        switch (field) {
            case HURT_TIME -> v.hurtTime((Integer) value);
            case HURT_DURATION -> v.hurtDuration((Integer) value);
            case HURT_MARKED -> sp.setHurtMarked((Boolean) value);
            case DELTA_MOVEMENT -> {
                double[] d = (double[]) value;
                sp.setDeltaMovement(d[0], d[1], d[2]);
            }
            case MAX_AIR -> sp.vitals().setMaxAir((Integer) value);
            case SUPPORTING_BLOCK -> throw new UnsupportedOperationException("mainSupportingBlockPos is read-only");
            case LAST_LAVA_CONTACT -> sp.setLastLavaContactPos(posOf((int[]) value));
            case LAST_CLIMBABLE_POS -> throw new UnsupportedOperationException("a player does not track the last climbable position");
            case PATROL_TARGET -> throw new IllegalArgumentException("a player is not a patrolling monster");
            case MOVING_TARGET -> throw new IllegalArgumentException("a player is not a pathfinding mob");
            case FRICTION_STATE -> sp.vitals().setFrictionState((Integer) value);
            case EVOKER_WOLOLO_TARGET -> throw new IllegalArgumentException("a player is not an evoker");
            case INVULNERABLE_TIME -> v.setInvulnerableTime((Integer) value);
            case EXP_SOURCE_ENTITY_ID -> throw new IllegalArgumentException("a player is not an experience orb");
            case HAND_DROP_CHANCES, ARMOR_DROP_CHANCES -> throw new IllegalArgumentException("a player is not a mob");
            case FLUID_HEIGHT -> throw new UnsupportedOperationException("fluidHeight is read-only");
            case FLUID_ON_EYES -> throw new UnsupportedOperationException("fluidOnEyes is read-only");
            case AFFECTS_SPAWNING -> sp.affectsSpawning((Boolean) value);
            case BEE_HIVE_POS, BEE_FLOWER_POS -> throw new IllegalArgumentException("a player is not a bee");
            case USE_ITEM -> { }   // 플레이어가 쓰는 아이템은 쓰는 손의 아이템이다(바닐라도 틱마다 손과 맞춘다)
            case USE_ITEM_REMAINING -> { if (sp.usingHand >= 0) sp.usingTicks = (Integer) value; }
            case SLEEP_COUNTER -> sp.sleepCounter((Integer) value);
            case EXPERIENCE_LEVEL -> v.setXpLevelRaw((Integer) value);
            case EXPERIENCE_TOTAL -> v.setXpTotalRaw((Integer) value);
            case EXPERIENCE_PROGRESS -> v.setXpProgressRaw((Float) value);
            case OLD_X -> sp.motion().setOldX((Double) value);
            case OLD_Y -> sp.motion().setOldY((Double) value);
            case OLD_Z -> sp.motion().setOldZ((Double) value);
            case SHIELD_DELAY -> sp.vitals().setShieldBlockingDelay((Integer) value);
            case EYE_HEIGHT -> throw new UnsupportedOperationException("eyeHeight follows the pose and size");
            case IN_BLOCK_STATE -> throw new UnsupportedOperationException("inBlockState is read-only");
            case ATTACHED_POS -> throw new UnsupportedOperationException("pos is read-only");
            case SWINGING_ARM -> throw new UnsupportedOperationException("swingingArm is read-only");
            case TRADING_PLAYER -> throw new UnsupportedOperationException("tradingPlayer is read-only");
            case BREED_ITEM -> throw new IllegalArgumentException("a player is not an animal");
            case TRIDENT_ITEM -> throw new IllegalArgumentException("a player is not a trident");
            case HOOKED_IN -> throw new IllegalArgumentException("a player is not a fishing hook");
            case FIREWORK_ATTACHED_TO -> throw new IllegalArgumentException("a player is not a firework rocket");
        }
    }

    @Override
    public void addPlayerDeltaMovement(org.domi.furnace.api.entity.Player player, double x, double y, double z) {
        anyServerPlayer(player, "addPlayerDeltaMovement").addVelocityNoImpulse(x, y, z);
    }

    /** 접속했거나 월드 밖(가짜) 서버 플레이어. */
    private static org.domi.furnace.server.entity.Player anyServerPlayer(org.domi.furnace.api.entity.Player player, String what) {
        if (!(player instanceof PlayerHandle ph)) throw new IllegalArgumentException(what + ": not a server player: " + player);
        return ph.handle();
    }

    private static org.domi.furnace.server.entity.Player serverPlayer(org.domi.furnace.api.entity.Player player, String what) {
        if (!(player instanceof PlayerHandle ph)) throw new IllegalArgumentException(what + ": not a server player: " + player);
        var p = ph.handle();
        if (p.isDetached() || p.inventoryHost() == null) throw new IllegalArgumentException(what + ": the player is not connected: " + p.name());
        return p;
    }

    /** 서버 스택 → API 값(세계·레지스트리 없이, 깔린 아이템 문맥의 이름으로). */
    static org.domi.furnace.api.item.ItemStack apiItem(org.domi.furnace.server.entity.ItemStack s) {
        if (s == null || s.isEmpty()) return org.domi.furnace.api.item.ItemStack.EMPTY;
        return ApiConvert.item(s);
    }

    @Override
    public HandSlot handSlotNow(org.domi.furnace.api.entity.Player player, boolean mainHand) {
        var p = serverPlayer(player, "getMainHandItem");
        var inv = p.inventoryHost();
        int ws = mainHand ? 36 + inv.selected() : 45;
        return new HandSlot(ws, apiItem(inv.slot(ws)));
    }

    @Override
    public org.domi.furnace.api.item.ItemStack windowSlotNow(org.domi.furnace.api.entity.Player player, int windowSlot) {
        return apiItem(serverPlayer(player, "getItemBySlot").inventoryHost().slot(windowSlot));
    }

    @Override
    public boolean replaceSlotNow(org.domi.furnace.api.entity.Player player, int windowSlot, org.domi.furnace.api.item.ItemStack expect,
                                  org.domi.furnace.api.item.ItemStack now) {
        var p = serverPlayer(player, "ItemStack#set");
        var inv = p.inventory();
        var next = ApiConvert.item(now);
        try (var slotsHeld = inv.holdSlots()) {   // PlayerInventory 의 get·replace 와 같은 잠금 — 읽기와 교체 사이에 다른 쓰기가 끼지 않는다
            if (!apiItem(inv.get(windowSlot)).equals(expect)) return false;
            inv.replace(windowSlot, inv.get(windowSlot), next);
        }
        p.inventoryHost().inventoryChanged(windowSlot);
        return true;
    }

    @Override
    public void setWindowSlotNow(org.domi.furnace.api.entity.Player player, int windowSlot, org.domi.furnace.api.item.ItemStack now) {
        var p = serverPlayer(player, "Inventory#setItem");
        p.inventory().set(windowSlot, ApiConvert.item(now));
        p.inventoryHost().inventoryChanged(windowSlot);
    }

    @Override
    public org.domi.furnace.api.item.ItemStack addToInventoryNow(org.domi.furnace.api.entity.Player player, org.domi.furnace.api.item.ItemStack stack) {
        var p = serverPlayer(player, "Inventory#add");
        var in = ApiConvert.item(stack);
        if (in == null || in.isEmpty()) return org.domi.furnace.api.item.ItemStack.EMPTY;
        var inv = p.inventory();
        org.domi.furnace.server.entity.ItemStack left;
        org.domi.furnace.server.entity.ItemStack[] before, after;
        try (var slotsHeld = inv.holdSlots()) {   // 넣기 전후 사본이 같은 순간의 것이어야 바뀐 칸만 알릴 수 있다
            before = inv.snapshot();
            left = inv.add(in, p.hasInfiniteMaterials(), org.domi.furnace.server.item.ItemStackCodecs.maxStackSize(in),
                    org.domi.furnace.server.item.ItemTools.damage(in) > 0);
            after = inv.snapshot();
        }
        for (int ws = 0; ws < after.length; ws++) if (before[ws] != after[ws]) p.inventoryHost().inventoryChanged(ws);
        return apiItem(left);
    }

    @Override
    public Object menuTokenNow(org.domi.furnace.api.entity.Player player) { return serverPlayer0(player).containerMenu(); }

    @Override
    public Integer anvilValueNow(Object menuToken, int field) {
        if (!(menuToken instanceof org.domi.furnace.server.menu.AnvilMenu anvil)) return null;
        return switch (field) {
            case ANVIL_COST -> anvil.cost();
            case ANVIL_MATERIAL_COUNT -> anvil.repairItemCountCost();
            case ANVIL_MAXIMUM_COST -> anvil.maximumRepairCost();
            case ANVIL_BYPASS -> anvil.bypassEnchantmentLevelRestriction ? 1 : 0;
            default -> throw new IllegalArgumentException("anvil field " + field);
        };
    }

    @Override
    public boolean anvilSetNow(Object menuToken, int field, int value) {
        if (!(menuToken instanceof org.domi.furnace.server.menu.AnvilMenu anvil)) return false;
        switch (field) {
            case ANVIL_COST -> anvil.setCost(value);
            case ANVIL_MATERIAL_COUNT -> anvil.setRepairItemCountCost(value);
            case ANVIL_MAXIMUM_COST -> anvil.setMaximumRepairCost(value);
            case ANVIL_BYPASS -> anvil.bypassEnchantmentLevelRestriction = value != 0;
            default -> throw new IllegalArgumentException("anvil field " + field);
        }
        return true;
    }

    @Override
    public String anvilNameNow(Object menuToken) { return menuToken instanceof org.domi.furnace.server.menu.AnvilMenu anvil ? anvil.itemName() : null; }

    @Override
    public int nextContainerCounterNow(org.domi.furnace.api.entity.Player player) {
        var p = serverPlayer0(player);
        try (var held = p.menuLock().hold()) {
            return p.nextContainerCounter();
        }
    }

    @Override
    public void playerResetPositionNow(org.domi.furnace.api.entity.Player player) {
        org.domi.furnace.server.entity.PlayerMoveValidator.resetPosition(serverPlayer0(player));
    }

    @Override
    public void playerCorrectNow(org.domi.furnace.api.entity.Player player, double x, double y, double z, float yaw, float pitch) {
        serverPlayer0(player).correctTo(x, y, z, yaw, pitch);   // 이벤트 없는 보정 텔레포트(바닐라 internalTeleport 와 같다)
    }

    @Override
    public void playerCorrectNow(org.domi.furnace.api.entity.Player player, double x, double y, double z, float yaw, float pitch, int relative) {
        serverPlayer0(player).relativeCorrectTo(x, y, z, yaw, pitch, relative);
    }

    @Override
    public double[] playerTeleportEventNow(org.domi.furnace.api.entity.Player player, double x, double y, double z, float yaw, float pitch, int relative, String cause) {
        var p = serverPlayer0(player);
        var t = p.vitals().env().gameEvents().playerTeleportTarget(p, p.dimension(), x, y, z, yaw, pitch, cause, relative);
        return t == null ? null : new double[] {t.x(), t.y(), t.z(), t.yaw(), t.pitch()};
    }

    @Override
    public MenuLook menuLookNow(org.domi.furnace.api.entity.Player player, int containerId) {
        var p = serverPlayer(player, "containerMenu");
        try (var menuHeld = p.menuLock().hold()) {
            var m = containerId == -1 ? p.containerMenu() : openMenu(p, containerId);
            if (m == null) throw new IllegalArgumentException("containerMenu: the player has no menu yet: " + p.name());
            int n = m.slots.size();
            int[] idx = new int[n], group = new int[n], inGroup = new int[n];
            var seen = new java.util.ArrayList<org.domi.furnace.server.menu.Container>();
            for (int i = 0; i < n; i++) {
                var s = m.slots.get(i);
                idx[i] = playerInventoryIndex(s);
                if (idx[i] >= 0) {
                    group[i] = inGroup[i] = -1;
                    continue;
                }
                int g = -1;
                for (int k = 0; k < seen.size() && g < 0; k++) if (seen.get(k) == s.container) g = k;   // 같은 객체(바닐라 Container 는 equals 를 재정의하지 않는다)
                if (g < 0) {
                    g = seen.size();
                    seen.add(s.container);
                }
                group[i] = g;
                inGroup[i] = s.containerIndex();
            }
            String type = m instanceof org.domi.furnace.server.menu.InventoryMenu ? null : m.menuType();
            return new MenuLook(m.containerId, type, m.getStateId(), apiItem(m.getCarried()), idx, group, inGroup);
        }
    }

    @Override
    public void closeMenuNow(org.domi.furnace.api.entity.Player player, String reason, boolean close, boolean packet, boolean removed, boolean skipIfImmobile) {
        var p = serverPlayer(player, "closeContainer");
        var host = p.inventoryHost();
        var why = reason == null ? null : org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.valueOf(reason);
        for (int attempt = 0; ; attempt++) {
            var m = p.containerMenu();
            if (m == null) return;   // 아직 창이 없다(접속 중)
            try {
                org.domi.furnace.server.port.PortGuards.onMenu(player, m.containerId, "ServerPlayer#closeContainer", menu -> {
                    host.nmsCloseContainer(menu, why, close, packet, removed, skipIfImmobile);
                    return null;
                });
                return;
            } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException crossRegion) {
                host.nmsCloseContainerLater(m, why, close, packet, removed, skipIfImmobile);   // 다른 region 의 틱 스레드는 기다릴 수 없다
                return;
            } catch (org.domi.furnace.api.internal.port.PortRefused changed) {
                if (attempt > 0 || p.containerMenu() == m) throw changed;   // 그새 창이 바뀌었으면 지금 창으로 한 번 더
            }
        }
    }

    /** 그 창 칸이 플레이어 인벤토리 칸이면 Inventory 번호(0..40), 아니면 -1. */
    private static int playerInventoryIndex(org.domi.furnace.server.menu.Slot s) {
        return s.container instanceof org.domi.furnace.server.menu.PlayerInventoryContainer ? s.containerIndex() : -1;
    }

    private static org.domi.furnace.server.menu.AbstractContainerMenu openMenu(org.domi.furnace.server.entity.Player p, int containerId) {
        if (containerId < -1) {   // 플러그인이 NMS 로 만든 창의 짝 열쇠(PluginMenus)
            var paired = org.domi.furnace.server.port.PluginMenus.byKey(p, containerId);
            if (paired == null) throw new IllegalStateException("the plugin-made window is gone");
            return paired;
        }
        var m = containerId == 0 ? p.inventoryMenu() : p.containerMenu();   // 인벤토리 창은 다른 창이 열려 있어도 있다
        if (m == null || m.containerId != containerId) throw new IllegalStateException("the window " + containerId + " is no longer open");
        return m;
    }

    @Override
    public FoodState foodNow(org.domi.furnace.api.entity.Player player) {
        var v = serverPlayer0(player).vitals();
        return new FoodState(v.foodLevel(), v.saturation(), v.exhaustion());
    }

    @Override
    public void setFoodFieldNow(org.domi.furnace.api.entity.Player player, int field, float value) {
        serverPlayer0(player).vitals().setFoodField(field, value);
    }

    @Override
    public void addExhaustionNow(org.domi.furnace.api.entity.Player player, float amount) {
        serverPlayer0(player).vitals().addExhaustion(amount);
    }

    @Override
    public void causeFoodExhaustionNow(org.domi.furnace.api.entity.Player player, float amount, org.domi.furnace.api.event.player.PlayerExhaustionEvent.Reason reason) {
        serverPlayer0(player).vitals().causeFoodExhaustion(amount, reason);
    }

    @Override
    public void resendItemInHandsNow(org.domi.furnace.api.entity.Player player) {
        ClientResync.hands(serverPlayer0(player));
    }

    private static org.domi.furnace.server.entity.Player serverPlayer0(org.domi.furnace.api.entity.Player player) {
        if (!(player instanceof PlayerHandle ph)) throw new IllegalArgumentException("not a server player: " + player);
        return ph.handle();
    }

    @Override
    public org.domi.furnace.api.entity.Entity dropItemNow(org.domi.furnace.api.world.World world, org.domi.furnace.api.entity.Player player,
                                                          org.domi.furnace.api.item.ItemStack stack, boolean dropAround, boolean includeThrower, boolean callEvent) {
        var p = serverPlayer(player, "Player#drop");
        Region r = ownedLoaded(world, (int) Math.floor(p.x()) >> 4, (int) Math.floor(p.z()) >> 4, "Player#drop");
        if (r == null) return null;
        var ie = r.playerDrop(p, ApiConvert.item(stack), dropAround, includeThrower, callEvent);
        return ie == null ? null : EntityHandle.of(host, ie);
    }

    @Override
    public float destroySpeed(org.domi.furnace.api.item.ItemStack tool, int stateId, boolean considerEnchants) {
        var stack = tool == null || tool.isEmpty() ? org.domi.furnace.server.entity.ItemStack.EMPTY : ApiConvert.item(tool);
        float f = stateId < 0 || stateId >= org.domi.furnace.server.block.Blocks.get().stateCount() ? 1.0F : org.domi.furnace.server.item.ItemTools.destroySpeed(stack, stateId);
        if (f > 1.0F && considerEnchants) {   // CraftItemStack.getDestroySpeed
            int l = org.domi.furnace.server.item.ItemTools.enchantmentLevel(stack, "minecraft:efficiency");
            if (l > 0) f += l * l + 1;
        }
        return f;
    }

    @Override
    public boolean correctToolForDrops(org.domi.furnace.api.item.ItemStack tool, int stateId) {
        if (tool == null || tool.isEmpty() || stateId < 0 || stateId >= org.domi.furnace.server.block.Blocks.get().stateCount()) return false;
        return org.domi.furnace.server.item.ItemTools.isCorrectToolForDrops(ApiConvert.item(tool), stateId);
    }

    @Override
    public java.util.List<org.domi.furnace.api.text.Text> tooltipLines(org.domi.furnace.api.item.ItemStack stack, boolean advanced, boolean creative,
                                                                      org.domi.furnace.api.entity.Player player) {
        var ctx = new org.domi.furnace.server.item.ItemTooltip.Context(id -> null);   // 월드 없이(지도 데이터는 모름)
        org.domi.furnace.server.entity.Player p = player instanceof PlayerHandle ph ? ph.handle() : null;
        return org.domi.furnace.server.item.ItemTooltip.lines(stack == null ? org.domi.furnace.server.entity.ItemStack.EMPTY : ApiConvert.item(stack), ctx, p,
                new org.domi.furnace.server.item.ItemTooltip.Flag(advanced, creative));
    }

    @Override
    public boolean stateRequiresCorrectTool(int stateId) {
        if (stateId < 0 || stateId >= org.domi.furnace.server.block.Blocks.get().stateCount()) return false;
        var blocks = org.domi.furnace.server.block.Blocks.get();
        return org.domi.furnace.server.block.BlockInfo.get().requiresCorrectToolForDrops(blocks.blockOf(stateId));
    }

    @Override
    public int expDropNow(org.domi.furnace.api.world.World world, int state, int x, int y, int z, org.domi.furnace.api.item.ItemStack tool) {
        RegionLevel lv = ownedLevel(world, x, z, "Block#getExpDrop");
        if (lv == null) throw new IllegalStateException("Block#getExpDrop: the chunk at " + x + ", " + z + " is not loaded");
        var items = handle(world).handle().itemRegistry();
        return org.domi.furnace.server.block.BlockBehaviors.of(state).expDrop(state, lv, new Pos(x, y, z), ApiConvert.item(tool, items));
    }

    @Override
    public ItemUse useItemNow(org.domi.furnace.api.world.World world, org.domi.furnace.api.entity.Player player, ItemUseKind kind, boolean mainHand,
                              org.domi.furnace.api.item.ItemStack main, org.domi.furnace.api.item.ItemStack off, org.domi.furnace.api.item.ItemStack stack,
                              int state, int x, int y, int z, int face, double hitX, double hitY, double hitZ, boolean inside) {
        if (!(player instanceof PlayerHandle ph) || !ph.handle().isDetached()) {
            throw new IllegalArgumentException("not a detached player made by detachedPlayer: " + player);
        }
        String what = switch (kind) {
            case USE_ON -> "ItemStack#useOn";
            case USE_ITEM_ON -> "BlockState#useItemOn";
            case USE -> "Item#use";
        };
        RegionLevel lv = ownedLevel(world, x, z, what);
        if (lv == null) throw new IllegalStateException(what + ": the chunk at " + x + ", " + z + " is not loaded");
        var p = ph.handle();
        var items = handle(world).handle().itemRegistry();
        var core = host.core();
        var events = core.gameEvents();
        int hand = mainHand ? org.domi.furnace.server.block.BlockActor.MAIN_HAND : org.domi.furnace.server.block.BlockActor.OFF_HAND;
        final var before = ApiConvert.item(mainHand ? main : off);
        // 접속한 플레이어의 블록 놓기와 같은 이벤트(ConnectionHandler#handleUseItemOn 의 allowPlace) — Paper ItemStack#useOn 의 BlockPlaceEvent
        var actor = new org.domi.furnace.server.block.PlayerActor(p, ApiConvert.item(main), ApiConvert.item(off),
                core.profilePermissions(org.domi.furnace.server.ServerCore.profileOf(p))) {
            @Override
            public boolean allowPlace(Pos at, int state, Pos against) {
                if (!events.wantsBlockPlace()) return true;
                return events.blockPlace(p, at, state, lv.getBlockState(at), against, before, mainHand);
            }
        };
        var pos = new Pos(x, y, z);
        var hit = new org.domi.furnace.server.block.Hit(pos, face, hitX, hitY, hitZ, inside);
        String result;
        org.domi.furnace.api.item.ItemStack used = null;
        if (!p.beginDetachedUse()) {   // 같은 플레이어를 두 region 이 동시에 쓰면 그 레벨(currentLevel)이 남의 스레드로 샌다
            throw new IllegalStateException(what + ": the player " + p.name() + " is already using an item on another thread");
        }
        p.currentLevel = lv;   // 쓰는 동안만 이 레벨에 있다(게임 이벤트·소리가 그 자리에서 난다 — 바닐라는 가짜 플레이어도 레벨을 가진다)
        try {
            switch (kind) {
                case USE_ON -> result = org.domi.furnace.server.block.BlockPlacement.useOn(lv, actor, hand, hit).name();
                case USE_ITEM_ON -> {   // 바닐라 BlockStateBase#useItemOn: 그 상태 객체의 블록으로(칸의 지금 상태가 아니라)
                    result = org.domi.furnace.server.block.BlockBehaviors.of(state).use(state, lv, pos, actor, hand, hit).name();
                }
                default -> {
                    var s = actor.itemInHand(hand);
                    if (org.domi.furnace.server.item.ItemTools.itemName(s).equals("minecraft:fishing_rod")) {   // 찌가 월드에 없는 플레이어에 묶여 남는다(설명서 6.6)
                        throw new UnsupportedOperationException("Item#use of " + org.domi.furnace.server.item.ItemTools.itemName(s)
                                + " is not available for a player that is not in a world");
                    }
                    String ranged = org.domi.furnace.server.entity.RangedWeapons.useResult(lv, actor, p, hand);   // 활·쇠뇌·삼지창
                    if (ranged != null) {
                        result = ranged;
                        used = ApiConvert.item(actor.itemInHand(hand), items);   // 바닐라: 손의 그 스택(쇠뇌는 쏘며 고친 것)
                    } else if (org.domi.furnace.server.entity.Consuming.tryStart(p, hand, s)) {   // 먹기·마시기·방패·망원경: startUsingItem → consume
                        result = "CONSUME";
                        used = ApiConvert.item(s, items);
                    } else if (org.domi.furnace.server.item.ItemProps.of(s).food() != null) {   // Item#use: 못 먹으면 fail
                        result = "FAIL";
                        used = ApiConvert.item(s, items);
                    } else {
                        var h = org.domi.furnace.server.block.ItemUse.use(lv, actor, hand, s);
                        result = h.result().name();
                        used = ApiConvert.item(h.stack(), items);
                    }
                }
            }
        } finally {
            p.currentLevel = null;
            p.endDetachedUse();
        }
        return new ItemUse(result, used, ApiConvert.item(actor.itemInHand(0), items), ApiConvert.item(actor.itemInHand(1), items));
    }

    /** 명령 범위 안에서 넣는다 — 주인이 쉬고 있으면 drain 차례로 곧바로 돈다(CommandDrainGate: 같은 예산·같은 끄기 옵션). */
    @Override
    public <T> java.util.concurrent.CompletableFuture<T> submitAwaited(org.domi.furnace.api.world.World world, int x, int y, int z, java.util.function.Supplier<T> task) {
        org.domi.furnace.server.world.CommandDrainGate.enterScope();
        try {
            return world.scheduler(new BlockPos(x, y, z)).submit(task);
        } finally {
            org.domi.furnace.server.world.CommandDrainGate.exitScope();
        }
    }

    /** 월드에 붙지 않은 서버 블록 엔티티(그 상태의 newBlockEntity + 저장 꼴 싣기). 블록 엔티티가 없는 상태면 null. */
    static org.domi.furnace.server.block.entity.BlockEntity detachedBlockEntity(int stateId, Pos pos, org.domi.furnace.api.nbt.NbtCompound tag) {
        String name = org.domi.furnace.server.block.Blocks.get().nameOfState(stateId);
        org.domi.furnace.server.block.entity.BlockEntity be = switch (name) {
            case "minecraft:chest", "minecraft:trapped_chest" -> org.domi.furnace.server.world.ChestBlockEntity.empty(name, pos.x(), pos.y(), pos.z());
            default -> org.domi.furnace.server.block.BlockBehaviors.of(stateId).newBlockEntity(pos, stateId);
        };
        if (be == null) return null;
        var t = (org.domi.furnace.server.net.io.nbt.NbtCompound) org.domi.furnace.server.net.io.nbt.NbtTags.freeze(ApiNbt.toServer(tag));
        be.loadWithBukkitValues(t);
        return be;
    }

    @Override
    public int scheduledTickCount(org.domi.furnace.api.world.World world, boolean fluid) {
        return handle(world).handle().regionizer().observedScheduledTicks(fluid);
    }

    @Override
    public boolean ultraWarm(org.domi.furnace.api.world.World world) { return handle(world).handle().dimensionType().ultraWarm(); }

    @Override
    public boolean hasCeiling(org.domi.furnace.api.world.World world) { return handle(world).handle().dimensionType().hasCeiling(); }

    @Override
    public DimensionTypeExtras dimensionTypeExtras(org.domi.furnace.api.world.World world) {
        var t = handle(world).handle().dimensionType();
        return new DimensionTypeExtras(t.fixedTime(), t.infiniburn(), effectsOf(t.typeKey()), t.piglinSafe(), t.hasRaids(),
                t.monsterSpawnLightMin(), t.monsterSpawnLightMax(), t.monsterSpawnBlockLightLimit());
    }

    @Override
    public void onSavedDataSave(org.domi.furnace.api.world.World world, Runnable save) { handle(world).handle().addSavedDataHook(save); }

    /** 차원 타입의 하늘 효과 키: 데이터 팩이 정의했으면 그 값, 바닐라 내장 타입은 그 JSON 값, 플러그인 타입은 등록한 정의, 모르면 바닐라 코덱 기본값(overworld). */
    private String effectsOf(String typeKey) {
        var packed = org.domi.furnace.server.world.PackDimensionTypes.definition(typeKey);
        if (packed != null) return packed.effects();
        switch (typeKey) {
            case "minecraft:the_nether": return org.domi.furnace.api.worldgen.DimensionTypeDefinition.EFFECTS_NETHER;
            case "minecraft:the_end": return org.domi.furnace.api.worldgen.DimensionTypeDefinition.EFFECTS_END;
            case "minecraft:overworld", "minecraft:overworld_caves": return org.domi.furnace.api.worldgen.DimensionTypeDefinition.EFFECTS_OVERWORLD;
            default: break;
        }
        GameRegistryStore store = host.pluginsImpl().gameRegistries();
        var custom = store == null ? null : store.dimensionType(typeKey);
        return custom != null ? custom.definition().effects() : org.domi.furnace.api.worldgen.DimensionTypeDefinition.EFFECTS_OVERWORLD;
    }

    @Override
    public double[] borderCenterAndSize(org.domi.furnace.api.world.World world) {
        var b = handle(world).handle().border();
        synchronized (b) { return new double[] {b.getCenterX(), b.getCenterZ(), b.getSize()}; }
    }

    @Override
    public Object newStandaloneBorder() { return new org.domi.furnace.server.world.WorldBorder(); }

    @Override
    public void setPlayerBorder(org.domi.furnace.api.entity.Player player, Object standaloneBorder) {
        if (!(player instanceof PlayerHandle ph)) throw new IllegalArgumentException("not a server player: " + player);
        if (standaloneBorder != null && !(standaloneBorder instanceof org.domi.furnace.server.world.WorldBorder)) throw new IllegalArgumentException("not a standalone border: " + standaloneBorder);
        ph.setClientBorder((org.domi.furnace.server.world.WorldBorder) standaloneBorder);
    }

    @Override
    public double[] borderSnapshot(Object standaloneBorder) {
        if (!(standaloneBorder instanceof org.domi.furnace.server.world.WorldBorder b)) throw new IllegalArgumentException("not a standalone border: " + standaloneBorder);
        return snapshotOf(b);
    }

    @Override
    public double[] borderSnapshot(org.domi.furnace.api.world.World world) { return snapshotOf(handle(world).handle().border()); }

    @Override
    public void addBorderListener(Object worldOrStandalone, BorderListener l) {
        java.util.Objects.requireNonNull(l, "listener");
        org.domi.furnace.server.world.WorldBorder border;
        if (worldOrStandalone instanceof org.domi.furnace.api.world.World w) border = handle(w).handle().border();
        else if (worldOrStandalone instanceof org.domi.furnace.server.world.WorldBorder b) border = b;
        else throw new IllegalArgumentException("not a border: " + worldOrStandalone);
        border.addListener(new org.domi.furnace.server.world.WorldBorder.Listener() {
            @Override public void onSizeSet(org.domi.furnace.server.world.WorldBorder b, double size) { l.changed(BorderListener.SIZE, size, 0, 0); }

            @Override public void onSizeLerping(org.domi.furnace.server.world.WorldBorder b, double from, double to, long ms) { l.changed(BorderListener.LERP, from, to, ms); }

            @Override public void onCenterSet(org.domi.furnace.server.world.WorldBorder b, double x, double z) { l.changed(BorderListener.CENTER, x, z, 0); }

            @Override public void onWarningTimeSet(org.domi.furnace.server.world.WorldBorder b, int seconds) { l.changed(BorderListener.WARNING_TIME, 0, 0, seconds); }

            @Override public void onWarningBlocksSet(org.domi.furnace.server.world.WorldBorder b, int blocks) { l.changed(BorderListener.WARNING_BLOCKS, 0, 0, blocks); }

            @Override public void onDamagePerBlockSet(org.domi.furnace.server.world.WorldBorder b, double damage) { l.changed(BorderListener.DAMAGE, damage, 0, 0); }

            @Override public void onDamageSafeZoneSet(org.domi.furnace.server.world.WorldBorder b, double zone) { l.changed(BorderListener.SAFE_ZONE, zone, 0, 0); }
        });
    }

    private static double[] snapshotOf(org.domi.furnace.server.world.WorldBorder b) {
        synchronized (b) {
            return new double[] {b.getCenterX(), b.getCenterZ(), b.getSize(), b.getMinX(), b.getMinZ(), b.getMaxX(), b.getMaxZ(),
                    b.getLerpTarget(), b.getLerpSpeed(), b.getDamagePerBlock(), b.getDamageSafeZone(), b.getWarningBlocks(), b.getWarningTime(),
                    b.getStatus().ordinal(), b.getAbsoluteMaxSize(), b.getLerpRemainingTime()};
        }
    }

    @Override
    public MapInfo mapInfo(int mapId) {
        var d = org.domi.furnace.server.map.MapStore.get(mapId);
        return d == null ? null : new MapInfo(d.centerX(), d.centerZ(), d.dimension(), d.scale(), d.trackingPosition(), d.unlimitedTracking(), d.locked());
    }

    @Override
    public List<org.domi.furnace.api.item.ItemStack> lootRoll(org.domi.furnace.api.world.World world, String tableId, LootRollParams p, long seed) {
        return lootRolled(world, tableId, p, seed, false);
    }

    @Override
    public void updateResources() {
        var core = host.core();
        core.scheduler().global().execute(() -> {
            var dp = core.dataPacks();
            if (dp != null) core.reloadPlayerResources(dp);
        });
    }

    /** 바닐라 ReloadCommand.reload: 선택된 팩 + 새로 찾은 팩으로 데이터를 다시 읽는다. */
    @Override
    public void reloadData() {
        var m = host.core().dataPacks();
        if (m == null) return;
        m.reload(m.discoverNewPacks(m.repository().selectedIds()), java.util.concurrent.ForkJoinPool.commonPool(),
                org.domi.furnace.api.event.server.DataPacksReloadedEvent.Cause.PLUGIN).exceptionally(e -> {
            org.slf4j.LoggerFactory.getLogger(ChunkInternalsImpl.class).warn("Failed to execute reload", e);
            return null;
        });
    }

    @Override
    public org.domi.furnace.api.item.ItemStack applyItemArguments(org.domi.furnace.api.item.ItemStack stack, String arguments) {
        var in = itemInput(arguments);
        var s = ApiConvert.item(stack);
        return s.isEmpty() ? stack : apiItem(s.withTag(in.tag() == null ? null : in.tag().copy()));
    }

    private static org.domi.furnace.server.command.arguments.ItemArgument.ItemInput itemInput(String text) {
        try {
            return org.domi.furnace.server.command.arguments.ItemArgument.item().parse(new org.domi.furnace.server.command.brigadier.StringReader(text));
        } catch (org.domi.furnace.server.command.brigadier.CommandSyntaxException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }

    @Override
    public org.domi.furnace.api.item.ItemStack parseItem(String input) {
        try {
            return apiItem(itemInput(input).createItemStack(1, false));
        } catch (org.domi.furnace.server.command.brigadier.CommandSyntaxException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }

    @Override
    public org.domi.furnace.api.item.ItemStack enchantWithLevels(org.domi.furnace.api.item.ItemStack stack, int levels, boolean treasure, java.util.Random random) {
        var bare = org.domi.furnace.server.ServerCore.toLootStack(ApiConvert.item(stack.editTag(t -> t.remove("Enchantments"))));
        var out = org.domi.furnace.server.loot.Enchantments.enchantItem(new org.domi.furnace.server.loot.LegacyNoiseRandom(new JavaRandomSource(random)), bare, levels, treasure, null);
        var made = new org.domi.furnace.server.entity.ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", out.item()), out.count());
        return apiItem(out.tag() == null ? made : made.withTag(out.tag().copy()));
    }

    @Override
    public org.domi.furnace.api.nbt.NbtCompound blockEntityFullNbt(String type, int stateId, int x, int y, int z, org.domi.furnace.api.nbt.NbtCompound tag) {
        var be = org.domi.furnace.server.block.entity.BlockEntities.create(type, new Pos(x, y, z), stateId);
        if (be != null) {
            if (tag != null) be.loadWithBukkitValues(ApiNbt.toServer(tag));
            return ApiNbt.toApi(be.saveWithFullMetadata());
        }
        var out = tag == null ? new org.domi.furnace.api.nbt.NbtCompound() : tag.copy();
        out.putString("id", type);
        out.putInt("x", x);
        out.putInt("y", y);
        out.putInt("z", z);
        return out;
    }

    @Override
    public void addPotionMix(String key, org.domi.furnace.api.item.ItemStack result, java.util.function.Predicate<org.domi.furnace.api.item.ItemStack> input,
                             java.util.function.Predicate<org.domi.furnace.api.item.ItemStack> ingredient) {
        org.domi.furnace.server.item.PotionBrewing.addCustomMix(key, ApiConvert.item(result), s -> input.test(apiItem(s)), s -> ingredient.test(apiItem(s)));
    }

    @Override
    public boolean brewingIngredient(org.domi.furnace.api.item.ItemStack ingredient) {
        return org.domi.furnace.server.item.PotionBrewing.isIngredient(ApiConvert.item(ingredient));
    }

    @Override
    public boolean hasPotionMix(org.domi.furnace.api.item.ItemStack bottle, org.domi.furnace.api.item.ItemStack ingredient) {
        return org.domi.furnace.server.item.PotionBrewing.hasMix(ApiConvert.item(bottle), ApiConvert.item(ingredient));
    }

    @Override
    public org.domi.furnace.api.item.ItemStack brew(org.domi.furnace.api.item.ItemStack ingredient, org.domi.furnace.api.item.ItemStack bottle) {
        var from = ApiConvert.item(bottle);
        var to = org.domi.furnace.server.item.PotionBrewing.mix(ApiConvert.item(ingredient), from);
        return to == from ? null : apiItem(to);
    }

    @Override
    public org.domi.furnace.api.nbt.NbtCompound itemToNbt(org.domi.furnace.api.item.ItemStack stack) {
        return ApiNbt.toApi(org.domi.furnace.server.entity.ItemStackNbt.write(ApiConvert.item(stack)));
    }

    @Override
    public org.domi.furnace.api.item.ItemStack itemFromNbt(org.domi.furnace.api.nbt.NbtCompound tag) {
        var s = org.domi.furnace.server.entity.ItemStackNbt.read(ApiNbt.toServer(tag));
        return s.isEmpty() ? null : apiItem(s);
    }

    @Override
    public boolean removePotionMix(String key) { return org.domi.furnace.server.item.PotionBrewing.removeCustomMix(key); }

    @Override
    public int[] recordItem(String item) {
        var d = org.domi.furnace.server.item.RecordItems.of(item);
        return d == null ? null : new int[] {d.analogOutput(), d.lengthInTicks()};
    }

    @Override
    public void resetPotionMixes() { org.domi.furnace.server.item.PotionBrewing.resetCustomMixes(); }

    @Override
    public boolean lootTableExists(String tableId) {
        var dp = host.core().dataPacks();
        return dp != null && dp.loot() != null && dp.loot().has(tableId);
    }

    @Override
    public String lootParamSet(String tableId) {
        var dp = host.core().dataPacks();
        if (dp == null || dp.loot() == null) return "minecraft:empty";
        var ps = dp.loot().table(tableId).paramSet();
        return ps == null ? "minecraft:empty" : ps;
    }

    @Override
    public List<org.domi.furnace.api.item.ItemStack> lootRollRaw(org.domi.furnace.api.world.World world, String tableId, LootRollParams p, long seed) {
        return lootRolled(world, tableId, p, seed, true);
    }

    private List<org.domi.furnace.api.item.ItemStack> lootRolled(org.domi.furnace.api.world.World world, String tableId, LootRollParams p, long seed, boolean raw) {
        return rollLoot(world, tableId, lootParamsOf(p), seed, raw);
    }

    /** 공개 API({@link LootTablesImpl})와 다리가 함께 쓰는 굴리기 — 서버 LootParams 를 받는다. */
    List<org.domi.furnace.api.item.ItemStack> rollLoot(org.domi.furnace.api.world.World world, String tableId, org.domi.furnace.server.loot.LootParams lp, long seed, boolean raw) {
        var core = host.core();
        var w = handle(world).handle();
        var dp = core.dataPacks();
        if (dp == null || dp.loot() == null) return List.of();
        var table = dp.loot().table(tableId);
        List<org.domi.furnace.api.item.ItemStack> out = new java.util.ArrayList<>();
        for (var st : raw ? core.rollLootRaw(w, table, lp, seed) : core.rollLoot(w, table, lp, seed)) out.add(apiItem(st));
        return out;
    }

    @Override
    public List<org.domi.furnace.api.item.ItemStack> lootFill(org.domi.furnace.api.world.World world, String tableId, LootRollParams p, long seed,
                                                              List<org.domi.furnace.api.item.ItemStack> contents, boolean plugin, Object holderToken) {
        return fillLoot(world, tableId, lootParamsOf(p), seed, contents, plugin, holderToken, p.thisEntity(), p.attackingEntity(), p.origin(), p.luck());
    }

    /** 공개 API({@link LootTablesImpl})와 다리가 함께 쓰는 채우기 — 이벤트에 실을 값(엔티티·위치·운)은 따로 받는다. */
    List<org.domi.furnace.api.item.ItemStack> fillLoot(org.domi.furnace.api.world.World world, String tableId, org.domi.furnace.server.loot.LootParams lp, long seed,
                                                       List<org.domi.furnace.api.item.ItemStack> contents, boolean plugin, Object holderToken,
                                                       org.domi.furnace.api.entity.Entity thisEntity, org.domi.furnace.api.entity.Entity attacker, double[] origin, float luck) {
        var core = host.core();
        var w = handle(world).handle();
        var dp = core.dataPacks();
        if (dp == null || dp.loot() == null) return contents;
        var table = dp.loot().table(tableId);
        var cells = new org.domi.furnace.server.loot.LootStack[contents.size()];
        for (int i = 0; i < cells.length; i++) {
            var c = contents.get(i);
            cells[i] = c == null || c.isEmpty() ? null : org.domi.furnace.server.ServerCore.toLootStack(org.domi.furnace.server.plugin.ApiConvert.item(c));
        }
        var before = cells.clone();
        core.fillLoot(w, table, lp, seed, cells, review -> host.core().gameEvents().lootGenerate(w.dimension(), tableId.indexOf(':') < 0 ? "minecraft:" + tableId : tableId,
                thisEntity, attacker instanceof org.domi.furnace.api.entity.Player ? attacker : null, null, null, holderToken,
                origin, luck, review, plugin));
        List<org.domi.furnace.api.item.ItemStack> out = new java.util.ArrayList<>(cells.length);
        for (int i = 0; i < cells.length; i++) {
            if (cells[i] == before[i]) { out.add(contents.get(i)); continue; }   // 건드리지 않은 칸은 받은 그대로
            var st = dp.network().toItemStack(cells[i]);
            out.add(st == null || st.isEmpty() ? org.domi.furnace.api.item.ItemStack.EMPTY : apiItem(st));
        }
        return out;
    }

    /** API 매개변수 → 서버 LootParams(엔티티는 호출 스레드가 주인이어야 한다). */
    private static org.domi.furnace.server.loot.LootParams lootParamsOf(LootRollParams p) {
        var lp = new org.domi.furnace.server.loot.LootParams();
        if (p.origin() != null) lp.with(org.domi.furnace.server.loot.LootParams.ORIGIN, p.origin().clone());
        if (p.tool() != null) {
            lp.with(org.domi.furnace.server.loot.LootParams.TOOL, org.domi.furnace.server.ServerCore.toLootStack(org.domi.furnace.server.plugin.ApiConvert.item(p.tool())));
        }
        lp.with(org.domi.furnace.server.loot.LootParams.THIS_ENTITY, lootEntity(p.thisEntity()));
        lp.with(org.domi.furnace.server.loot.LootParams.LAST_DAMAGE_PLAYER, lootEntity(p.lastDamagePlayer()));
        lp.with(org.domi.furnace.server.loot.LootParams.ATTACKING_ENTITY, lootEntity(p.attackingEntity()));
        lp.with(org.domi.furnace.server.loot.LootParams.DIRECT_ATTACKING_ENTITY, lootEntity(p.directAttackingEntity()));
        if (p.blockState() != null) lp.with(org.domi.furnace.server.loot.LootParams.BLOCK_STATE, org.domi.furnace.server.ServerCore.lootBlockState(p.blockState()));
        lp.with(org.domi.furnace.server.loot.LootParams.EXPLOSION_RADIUS, p.explosionRadius());
        lp.with(org.domi.furnace.server.loot.LootParams.LOOTING_MOD, p.lootingModifier());
        lp.luck(p.luck());
        if (p.damageType() != null) {
            String key = p.damageType().indexOf(':') < 0 ? "minecraft:" + p.damageType() : p.damageType();
            var causing = lootEntity(p.damageEntity());
            // is_direct 판정이 같은 객체 비교이므로, 원인과 직접 가해자가 같은 엔티티(UUID 가 같음)면 같은 LootEntity 를 준다
            boolean same = p.damageEntity() != null && p.damageDirectEntity() != null && p.damageEntity().uniqueId().equals(p.damageDirectEntity().uniqueId());
            var direct = same ? causing : lootEntity(p.damageDirectEntity());
            lp.with(org.domi.furnace.server.loot.LootParams.DAMAGE_SOURCE, new org.domi.furnace.server.loot.LootDamageSource() {
                public String type() { return key; }
                public boolean is(String tag) { return org.domi.furnace.server.entity.damage.DamageType.keyHasTag(key, tag); }
                public org.domi.furnace.server.loot.LootEntity entity() { return causing; }
                public org.domi.furnace.server.loot.LootEntity directEntity() { return direct; }
            });
        }
        if (p.blockEntity() != null && p.blockEntityStateId() != null) {
            checkState(p.blockEntityStateId());
            // 떨어진 블록 엔티티에 저장 꼴을 실어 다시 저장한다(BlockEntity.saveWithFullMetadata) — 월드의 블록 엔티티를 건드리지 않아 스레드 제약이 없다
            var be = detachedBlockEntity(p.blockEntityStateId(), new Pos(0, 0, 0), p.blockEntity());
            if (be != null) lp.with(org.domi.furnace.server.loot.LootParams.BLOCK_ENTITY, be.saveWithFullMetadata());
        }
        if (p.dynamicDrops() != null) {
            for (var e : p.dynamicDrops().entrySet()) {
                var cb = e.getValue();
                lp.dynamicDrop(e.getKey(), outStack -> cb.accept(api -> outStack.accept(
                        org.domi.furnace.server.ServerCore.toLootStack(org.domi.furnace.server.plugin.ApiConvert.item(api)))));
            }
        }
        return lp;
    }

    /** API 엔티티 → 전리품 엔티티 보기(주인 스레드만 — 아니면 ThreadOwnershipException). null 이면 null. */
    static org.domi.furnace.server.loot.LootEntity lootEntity(org.domi.furnace.api.entity.Entity e) {
        if (e == null) return null;
        Object internal;
        try {
            internal = PluginHost.currentInternals().entityNow(e, Object.class);
        } catch (IllegalStateException gone) {
            throw new IllegalArgumentException(gone.getMessage(), gone);   // 사라진 엔티티
        }
        return org.domi.furnace.server.entity.LootEntities.of((org.domi.furnace.server.entity.Rider) internal);
    }

    @Override
    public void advancementTrigger(org.domi.furnace.api.entity.Player player, String trigger, AdvancementTriggerArgs args) {
        if (!(player instanceof PlayerHandle ph)) throw new IllegalArgumentException("not a server player: " + player);
        AdvancementTriggerBridge.trigger(ph.handle(), trigger, args);
    }

    @Override
    public void advancementsFlush(org.domi.furnace.api.entity.Player player) {
        if (!(player instanceof PlayerHandle ph)) throw new IllegalArgumentException("not a server player: " + player);
        ph.handle().triggerAdvancement(org.domi.furnace.server.advancement.PlayerAdvancements::flushDirty);
    }

    @Override
    public void advancementsSelectTab(org.domi.furnace.api.entity.Player player, String id) {
        if (!(player instanceof PlayerHandle ph)) throw new IllegalArgumentException("not a server player: " + player);
        var tab = id == null ? null : org.domi.furnace.server.data.ResourceId.parse(id);
        ph.handle().triggerAdvancement(a -> a.setSelectedTab(tab));
    }

    @Override
    public void advancementsSave(org.domi.furnace.api.entity.Player player) {
        if (!(player instanceof PlayerHandle ph)) throw new IllegalArgumentException("not a server player: " + player);
        var a = ph.handle().advancements();
        if (a != null) a.save();
    }

    private static org.domi.furnace.server.advancement.PlayerAdvancements advancementsOf(org.domi.furnace.api.entity.Player player) {
        if (!(player instanceof PlayerHandle ph)) throw new IllegalArgumentException("not a server player: " + player);
        return ph.handle().advancements();
    }

    @Override
    public String advancementsData(org.domi.furnace.api.entity.Player player) {
        var a = advancementsOf(player);
        return a == null ? "{}" : a.progressJson();
    }

    @Override
    public void advancementsApply(org.domi.furnace.api.entity.Player player, String json) {
        var a = advancementsOf(player);
        if (a != null) a.applyJson(json);
    }

    @Override
    public void advancementsMarkVisibility(org.domi.furnace.api.entity.Player player, String id) {
        var a = advancementsOf(player);
        if (a != null) a.markVisibility(org.domi.furnace.server.data.ResourceId.parse(id));
    }

    @Override
    public java.util.Set<String> advancementsVisible(org.domi.furnace.api.entity.Player player) {
        var a = advancementsOf(player);
        return a == null ? java.util.Set.of() : a.visibleIds();
    }

    @Override
    public void advancementsReload(org.domi.furnace.api.entity.Player player) {
        if (!(player instanceof PlayerHandle ph)) throw new IllegalArgumentException("not a server player: " + player);
        var a = ph.handle().advancements();
        if (a != null) a.reload(a.manager());   // 바닐라 reload(manager): 저장한 파일을 지금 과제 표로 다시 읽는다(저장하지 않고)
    }

    @Override
    public void advancementsStopListening(org.domi.furnace.api.entity.Player player) {
        if (!(player instanceof PlayerHandle ph)) throw new IllegalArgumentException("not a server player: " + player);
        var a = ph.handle().advancements();
        if (a != null) a.stopListening();
    }

    @Override
    public byte[] mapColors(int mapId) {
        var d = org.domi.furnace.server.map.MapStore.get(mapId);
        return d == null ? null : d.colors();
    }

    @Override
    public void mapMarkColorsDirty(int mapId, int x, int y) {
        var d = org.domi.furnace.server.map.MapStore.get(mapId);
        if (d != null && x >= 0 && x < 128 && y >= 0 && y < 128) d.markColorsDirty(x, y);
    }

    @Override
    public void mapMarkDirty(int mapId) {
        var d = org.domi.furnace.server.map.MapStore.get(mapId);
        if (d != null) d.setDirty();
    }

    @Override
    public void mapPut(int mapId, MapInfo info, byte[] colors) {
        org.domi.furnace.server.map.MapStore.put(mapId, org.domi.furnace.server.map.MapData.adopt(info.centerX(), info.centerZ(), info.scale(),
                info.trackingPosition(), info.unlimitedTracking(), info.locked(), info.dimension(), colors));
    }

    @Override
    public void mapUpdate(int mapId, MapInfo info) {
        var d = org.domi.furnace.server.map.MapStore.get(mapId);
        if (d != null) d.update(info.centerX(), info.centerZ(), info.dimension(), info.scale(), info.trackingPosition(), info.unlimitedTracking(), info.locked());
    }

    private static MapCursorInfo cursorInfo(org.domi.furnace.server.map.MapData.Decoration d) {
        return new MapCursorInfo(d.type().name(), d.x(), d.y(), d.rot(), d.name());
    }

    private static org.domi.furnace.server.map.MapData.Decoration decoration(MapCursorInfo c) {
        return new org.domi.furnace.server.map.MapData.Decoration(org.domi.furnace.server.map.MapDecorationType.byName(c.type()), c.x(), c.y(),
                c.direction(), c.caption());
    }

    @Override
    public java.util.Map<String, MapCursorInfo> mapDecorations(int mapId) {
        var d = org.domi.furnace.server.map.MapStore.get(mapId);
        var out = new java.util.LinkedHashMap<String, MapCursorInfo>();
        if (d != null) for (var e : d.decorations().entrySet()) out.put(e.getKey(), cursorInfo(e.getValue()));
        return out;
    }

    @Override
    public Object mapEdit(int mapId, MapEdit edit) {
        var d = org.domi.furnace.server.map.MapStore.get(mapId);
        if (d == null) return null;
        switch (edit) {
            case MapEdit.PutRaw e -> {
                var old = d.putDecorationRaw(e.key(), decoration(e.decoration()));
                return old == null ? null : cursorInfo(old);
            }
            case MapEdit.RemoveRaw e -> {
                var old = d.removeDecorationRaw(e.key());
                return old == null ? null : cursorInfo(old);
            }
            case MapEdit.ClearRaw e -> d.clearDecorationsRaw();
            case MapEdit.Add e -> d.addDecoration(org.domi.furnace.server.map.MapDecorationType.byName(e.type()), e.dayTime(), e.key(), e.x(), e.z(),
                    e.rotation(), e.name());
            case MapEdit.Remove e -> d.removeDecoration(e.key());
            case MapEdit.DecorationsDirty e -> d.setDecorationsDirty();
            case MapEdit.ToggleBanner e -> {
                // 바닐라 toggleBanner: MapBanner.fromWorld(level, pos)(깃발 블록 엔티티가 없으면 null) + 레벨 시각
                var col = column(e.world(), e.x() >> 4, e.z() >> 4, "MapItemSavedData#toggleBanner");
                var banner = col == null ? null : mapBannerAt(col, e.x(), e.y(), e.z());
                return d.toggleBanner(e.x(), e.z(), banner, handle(e.world()).handle().dayTime());
            }
            case MapEdit.CheckBanners e -> {
                // 바닐라 checkBanners: 그 열의 깃발마다 MapBanner.fromWorld(level, pos) 와 같지 않으면 지운다(청크가 없으면 fromWorld 도 null)
                var w = e.world();
                d.checkBanners((pos, banner) -> {
                    var col = column(w, pos[0] >> 4, pos[2] >> 4, "MapItemSavedData#checkBanners");
                    return col != null && banner.equals(mapBannerAt(col, pos[0], pos[1], pos[2]));
                }, e.x(), e.z());
            }
            case MapEdit.RemovedFromFrame e -> d.removedFromFrame(e.x(), e.y(), e.z(), e.entityId());
            case MapEdit.TickCarriedBy e -> {
                var p = serverPlayer(e.player(), "MapItemSavedData#tickCarriedBy");
                var stack = ApiConvert.item(e.stack());
                int[] f = e.frame();
                var frame = f == null ? null : new org.domi.furnace.server.map.MapData.Frame(f[0], f[1], f[2], f[3], f[4]);
                var world = host.core().world(p.dimension());
                Long dayTime = world == null ? null : world.dayTime();   // 바닐라 addDecoration(…, player.level(), …) 의 레벨 시각
                d.tickCarriedBy(p, stack, frame, dayTime, org.domi.furnace.server.map.MapItems.markers(stack));
            }
            case MapEdit.Adopt e -> adoptMarkers(d, e.decorations(), e.banners(), e.frames(), e.trackedCount());
            case MapEdit.TrackedCount e -> d.trackedDecorationCount(e.count());
        }
        return null;
    }

    private static void adoptMarkers(org.domi.furnace.server.map.MapData d, java.util.Map<String, MapCursorInfo> decorations, List<MapBannerInfo> banners,
                                     List<MapFrameInfo> frames, int trackedCount) {
        var decos = new java.util.LinkedHashMap<String, org.domi.furnace.server.map.MapData.Decoration>();
        for (var en : decorations.entrySet()) decos.put(en.getKey(), decoration(en.getValue()));
        var bs = new java.util.ArrayList<org.domi.furnace.server.map.MapData.Banner>();
        for (var b : banners) {
            bs.add(new org.domi.furnace.server.map.MapData.Banner(b.x(), b.y(), b.z(), b.color(),
                    b.name() == null ? null : org.domi.furnace.server.item.FlatText.stable(b.name())));
        }
        var fs = new java.util.ArrayList<org.domi.furnace.server.map.MapData.Frame>();
        for (var f : frames) fs.add(new org.domi.furnace.server.map.MapData.Frame(f.x(), f.y(), f.z(), f.rotation(), f.entityId()));
        d.adoptMarkers(decos, bs, fs, trackedCount);
    }

    @Override
    public MapContents mapContents(int mapId) {
        var d = org.domi.furnace.server.map.MapStore.get(mapId);
        return d == null ? null : contents(d);
    }

    @Override
    public MapContents mapRead(org.domi.furnace.api.nbt.NbtCompound tag) { return contents(org.domi.furnace.server.map.MapData.load(ApiNbt.toServer(tag))); }

    @Override
    public org.domi.furnace.api.nbt.NbtCompound mapWrite(MapContents c) {
        var i = c.info();
        var d = org.domi.furnace.server.map.MapData.adopt(i.centerX(), i.centerZ(), i.scale(), i.trackingPosition(), i.unlimitedTracking(), i.locked(), i.dimension(), c.colors());
        adoptMarkers(d, c.decorations(), c.banners(), c.frames(), c.trackedCount());
        return ApiNbt.toApi(d.save());
    }

    private MapContents contents(org.domi.furnace.server.map.MapData d) {
        synchronized (d) {
            var decos = new java.util.LinkedHashMap<String, MapCursorInfo>();
            for (var e : d.decorations().entrySet()) decos.put(e.getKey(), cursorInfo(e.getValue()));
            var frames = new java.util.ArrayList<MapFrameInfo>();
            for (var f : d.frames()) frames.add(new MapFrameInfo(f.x(), f.y(), f.z(), f.rotation(), f.entityId()));
            var info = new MapInfo(d.centerX(), d.centerZ(), d.dimension(), d.scale(), d.trackingPosition(), d.unlimitedTracking(), d.locked());
            return new MapContents(info, d.colors(), decos, bannerInfos(d), frames, d.trackedDecorationCount());
        }
    }

    @Override
    public MapUpdate mapTakeUpdate(int mapId, org.domi.furnace.api.entity.Player player) {
        var d = org.domi.furnace.server.map.MapStore.get(mapId);
        var u = d == null ? null : d.getUpdatePacket(mapId, serverPlayer(player, "MapItemSavedData#getUpdatePacket"));
        if (u == null) return null;
        List<MapCursorInfo> decos = u.decorations() == null ? null : u.decorations().stream().map(ChunkInternalsImpl::cursorInfo).toList();
        var p = u.patch();
        return new MapUpdate(u.scale(), u.locked(), decos, p == null ? null : new int[] {p.startX(), p.startY(), p.width(), p.height()}, p == null ? null : p.colors());
    }

    /** 바닐라 MapBanner.fromWorld: 그 칸에 깃발 블록 엔티티가 있으면 그 색·이름의 깃발(없으면 null). */
    private static org.domi.furnace.server.map.MapData.Banner mapBannerAt(ChunkColumn col, int x, int y, int z) {
        if (y < col.minY() || y > col.maxY()) return null;
        return col.blockEntityAt(x, y, z) instanceof org.domi.furnace.server.block.entity.BannerBlockEntity be
                ? new org.domi.furnace.server.map.MapData.Banner(x, y, z, be.baseColor(), be.customName) : null;
    }

    @Override
    public int mapTrackedCount(int mapId) {
        var d = org.domi.furnace.server.map.MapStore.get(mapId);
        return d == null ? 0 : d.trackedDecorationCount();
    }

    @Override
    public List<org.domi.furnace.api.entity.Player> mapCarriers(int mapId) {
        var d = org.domi.furnace.server.map.MapStore.get(mapId);
        if (d == null) return List.of();
        var out = new java.util.ArrayList<org.domi.furnace.api.entity.Player>();
        for (var v : d.carriers()) if (v instanceof org.domi.furnace.server.entity.Player p) out.add(host.player(p));
        return out;
    }

    @Override
    public void mapHold(int mapId, org.domi.furnace.api.entity.Player player) {
        var d = org.domi.furnace.server.map.MapStore.get(mapId);
        if (d != null) d.holding(serverPlayer(player, "MapItemSavedData#getHoldingPlayer"));
    }

    @Override
    public void mapMarkHolder(int mapId, org.domi.furnace.api.entity.Player player, int x, int y) {
        var d = org.domi.furnace.server.map.MapStore.get(mapId);
        if (d != null) d.markHolderDirty(serverPlayer(player, "MapItemSavedData$HoldingPlayer"), x, y);
    }

    @Override
    public int[] mapHolderRect(int mapId, org.domi.furnace.api.entity.Player player) {
        var d = org.domi.furnace.server.map.MapStore.get(mapId);
        return d == null ? new int[] {0, 0, 128, 128} : d.holderDirtyRect(serverPlayer(player, "MapItemSavedData$HoldingPlayer"));
    }

    @Override
    public List<MapBannerInfo> mapBanners(int mapId) {
        var d = org.domi.furnace.server.map.MapStore.get(mapId);
        return d == null ? new java.util.ArrayList<>() : bannerInfos(d);
    }

    private static List<MapBannerInfo> bannerInfos(org.domi.furnace.server.map.MapData d) {
        var out = new java.util.ArrayList<MapBannerInfo>();
        for (var b : d.banners()) {
            out.add(new MapBannerInfo(b.x(), b.y(), b.z(), b.color(), b.nameJson() == null ? null : org.domi.furnace.server.item.FlatText.parse(b.nameJson())));
        }
        return out;
    }

    @Override
    public void mapSetRenderer(int mapId, MapRenderer renderer) {
        var d = org.domi.furnace.server.map.MapStore.get(mapId);
        if (d == null) return;
        if (renderer == null) {
            d.renderer(null);
            return;
        }
        d.renderer(viewer -> {
            var r = renderer.render(host.player((org.domi.furnace.server.entity.Player) viewer));
            var cursors = new java.util.ArrayList<org.domi.furnace.server.map.MapData.Decoration>();
            for (var c : r.cursors()) cursors.add(decoration(c));
            return new org.domi.furnace.server.map.MapData.Rendered(r.colors(), cursors);
        });
    }

    @Override
    public int mapCreate(String dimension, int x, int z, byte scale, boolean trackingPosition, boolean unlimitedTracking) {
        var data = org.domi.furnace.server.map.MapData.createFresh(x, z, scale, trackingPosition, unlimitedTracking, dimension);
        int id = org.domi.furnace.server.map.MapStore.nextId();
        org.domi.furnace.server.map.MapStore.put(id, data);
        return id;
    }

    @Override
    public void mapSend(org.domi.furnace.api.entity.Player player, int mapId, byte scale, boolean locked, MapRender render) {
        if (!(player instanceof PlayerHandle ph)) throw new IllegalArgumentException("sendMap: not a server player: " + player);
        var p = ph.handle();
        if (p.isDetached() || p.inventoryHost() == null) return;
        var decos = new java.util.ArrayList<org.domi.furnace.server.map.MapData.Decoration>();
        for (var c : render.cursors()) decos.add(decoration(c));
        p.send(new org.domi.furnace.server.net.protocol.play.MapItemData(mapId, scale, locked, decos,
                new org.domi.furnace.server.net.protocol.play.MapItemData.Patch(0, 0, 128, 128, render.colors())));
    }

    @Override
    public int mapFreeId() { return org.domi.furnace.server.map.MapStore.nextId(); }

    @Override
    public BiomeInfo biomeInfo(String biomeKey) {
        if (biomeKey == null) return null;
        var store = host.pluginsImpl().gameRegistries();
        var custom = store == null ? null : store.biome(biomeKey);
        if (custom != null) {
            var d = custom.definition();
            return new BiomeInfo(d.hasPrecipitation(), d.temperature(), d.temperatureModifier() == org.domi.furnace.api.worldgen.BiomeDefinition.TemperatureModifier.FROZEN,
                    d.downfall(), d.fogColor(), d.waterColor(), d.waterFogColor(), d.skyColor(), d.foliageColor().orElse(-1), d.grassColor().orElse(-1),
                    d.grassColorModifier().key());
        }
        try {
            var b = org.domi.furnace.server.world.gen.WorldgenData.load("worldgen/" + org.domi.furnace.api.GameVersion.RESOURCE_TAG).biome(biomeKey);
            var fx = b.has("effects") ? b.getAsJsonObject("effects") : new com.google.gson.JsonObject();
            return new BiomeInfo(!b.has("has_precipitation") || b.get("has_precipitation").getAsBoolean(), b.has("temperature") ? b.get("temperature").getAsFloat() : 0.5F,
                    b.has("temperature_modifier") && "frozen".equals(b.get("temperature_modifier").getAsString()), b.has("downfall") ? b.get("downfall").getAsFloat() : 0.5F,
                    intOr(fx, "fog_color"), intOr(fx, "water_color"), intOr(fx, "water_fog_color"), intOr(fx, "sky_color"), intOr(fx, "foliage_color"), intOr(fx, "grass_color"),
                    fx.has("grass_color_modifier") ? fx.get("grass_color_modifier").getAsString() : "none");
        } catch (RuntimeException unknown) {
            return null;
        }
    }

    private static int intOr(com.google.gson.JsonObject o, String key) { return o.has(key) ? o.get(key).getAsInt() : -1; }

    @Override
    public double biomeInfoNoise(double x, double z) { return org.domi.furnace.server.world.gen.BiomeClimate.biomeInfoNoise(x, z); }

    @Override
    public int stateForPlacement(int block, PlacementContext ctx) {
        checkState(block);
        return PlacementBridge.stateForPlacement(block, ctx);
    }

    @Override
    public boolean canBeReplaced(int state, PlacementContext ctx) {
        checkState(state);
        return PlacementBridge.canBeReplaced(state, ctx);
    }

    @Override
    public boolean canSurvive(int state, PlacementLevel level, int x, int y, int z) {
        checkState(state);
        return PlacementBridge.canSurvive(state, level, x, y, z);
    }

    @Override
    public double[] collisionBoxes(int state, PlacementLevel level, int x, int y, int z) {
        checkState(state);
        return BlockStateInternalsImpl.boxes(PlacementBridge.collisionShape(state, level, x, y, z));
    }

    @Override
    public boolean collisionFullBlock(int state, PlacementLevel level, int x, int y, int z) {
        checkState(state);
        return !org.domi.furnace.server.block.Shape.differs(org.domi.furnace.server.block.Shape.BLOCK, PlacementBridge.collisionShape(state, level, x, y, z));
    }

    @Override
    public boolean isFaceSturdy(int state, PlacementLevel level, int x, int y, int z, int dir, int type) {
        checkState(state);
        if (dir < 0 || dir > 5 || type < 0 || type > 2) throw new IllegalArgumentException("direction " + dir + ", support type " + type);
        return PlacementBridge.isFaceSturdy(state, level, x, y, z, dir, type);
    }

    @Override
    public org.domi.furnace.api.nbt.NbtCompound normalizeBlockEntityNbt(int stateId, org.domi.furnace.api.nbt.NbtCompound tag) {
        checkState(stateId);
        var be = detachedBlockEntity(stateId, new Pos(0, 0, 0), tag);
        if (be == null) return null;
        var out = be.saveWithoutMetadata();
        out.putString("id", be.type());
        return ApiNbt.toApi((org.domi.furnace.server.net.io.nbt.NbtCompound) org.domi.furnace.server.net.io.nbt.NbtTags.thaw(org.domi.furnace.server.net.io.nbt.NbtTags.copy(out)));
    }

    // ------------------------------------------------------------------ 지역 파일(T-247)

    @Override
    public RegionFileAccess openRegionFile(java.nio.file.Path path, boolean sync) throws java.io.IOException {
        var file = new org.domi.furnace.server.world.anvil.RegionFile(path, sync);
        return new RegionFileAccess() {
            @Override
            public byte[] read(int chunkX, int chunkZ) throws java.io.IOException { return file.readChunk(chunkX, chunkZ); }

            @Override
            public void write(int chunkX, int chunkZ, byte[] data, int compression) throws java.io.IOException {
                file.writeChunk(chunkX, chunkZ, data, compression);
            }

            @Override
            public boolean hasChunk(int chunkX, int chunkZ) { return file.hasChunk(chunkX, chunkZ); }

            @Override
            public void flush() throws java.io.IOException { file.flush(); }

            @Override
            public void close() throws java.io.IOException { file.close(); }
        };
    }

    @Override
    public int regionFileCompression() { return org.domi.furnace.server.world.anvil.Compression.writeType(); }

    @Override
    public byte[] lz4Stream(byte[] data, boolean compress) throws java.io.IOException {
        int lz4 = org.domi.furnace.server.world.anvil.Compression.LZ4;
        return compress ? org.domi.furnace.server.world.anvil.Compression.compress(lz4, data) : org.domi.furnace.server.world.anvil.Compression.decompress(lz4, data);
    }

    @Override
    public boolean syncChunkWrites() {
        var s = host.core().settings();
        return s != null && s.get().syncChunkWrites;   // server.properties 가 없는 시험 서버는 기본값(거짓)
    }

    private static org.domi.furnace.server.entity.PathfinderMob pathfinder(org.domi.furnace.server.entity.Entity e) {
        if (e instanceof org.domi.furnace.server.entity.PathfinderMob p) return p;
        throw new IllegalArgumentException("not a pathfinding mob: " + e.type().name());
    }

    private static org.domi.furnace.server.entity.Raider raider(org.domi.furnace.server.entity.Entity e) {
        if (e instanceof org.domi.furnace.server.entity.Raider r) return r;
        throw new IllegalArgumentException("not a patrolling monster: " + e.type().name());
    }

    private static org.domi.furnace.server.entity.LivingEntity living(org.domi.furnace.server.entity.Entity e, String what) {
        if (e instanceof org.domi.furnace.server.entity.LivingEntity le) return le;
        throw new IllegalArgumentException(what + " on an entity that is not living: " + e.type().name());
    }

    // ------------------------------------------------------------------ 엔티티 모습 읽기(NMS shim 5번 묶음)

    @Override
    public EntityLook entityLook(org.domi.furnace.api.entity.Entity entity) {
        if (entity instanceof PlayerHandle ph) {
            var p = ph.handle();
            double[] k = knownMovement(p);
            var v = p.vehicle();
            return new EntityLook(p.sharedFlags(), p.pose(), k[0], k[1], k[2], p.vitals().isFlying(),
                    p.isSpectator(), host.core().profilePermissions(org.domi.furnace.server.ServerCore.profileOf(p)), v == null ? null : v.uuid(), riderIds(p),
                    p.bbWidth(), p.bbHeight(), p.eyeHeight(), p.livingFlagsNow());
        }
        var e = PluginHost.currentInternals().entityNow(entity, org.domi.furnace.server.entity.Entity.class);
        double[] k = knownMovement(e);
        var v = e.vehicle();
        return new EntityLook(e.sharedFlagsByte(), e.getPose(), k[0], k[1], k[2], false, false, 0, v == null ? null : v.uuid(), riderIds(e),
                e.bbWidth(), e.bbHeight(), e.eyeHeight(), e instanceof org.domi.furnace.server.entity.LivingEntity le ? le.livingFlags() : (byte) 0);
    }

    private static List<java.util.UUID> riderIds(org.domi.furnace.server.entity.Rider v) {
        return v.passengers().stream().map(org.domi.furnace.server.entity.Rider::uuid).toList();
    }

    /**
     * 바닐라 getKnownMovement. 플레이어(ServerPlayer): 남이 조종하는 탈것에 탔으면 그 탈것의 것, 아니면 클라이언트가 마지막으로 알린 움직임.
     * 다른 엔티티(Entity): 살아 있고 조종하는 승객이 플레이어면 그 플레이어의 것, 아니면 지금 속도.
     */
    private static double[] knownMovement(org.domi.furnace.server.entity.Rider r) {
        if (r instanceof org.domi.furnace.server.entity.Player p) {
            var v = p.vehicle();
            return v != null && v.getControllingPassenger() != p ? knownMovement(v) : p.knownMovement();
        }
        var e = (org.domi.furnace.server.entity.Entity) r;
        if (e.getControllingPassenger() instanceof org.domi.furnace.server.entity.Player cp && e.isAlive()) return knownMovement(cp);
        return new double[] {e.vx(), e.vy(), e.vz()};
    }

    // ---- 월드 밖 엔티티 상태 호출 재생·서버 입구 오류(어댑터 경계: api.internal 을 쓰는 서버 클래스는 이 다리 하나)

    static final class StateCalls {
    
        private StateCalls() {}
    
        /** 이 메서드를 경로에 쓸 수 있는가 — org.domi.furnace.api.entity(와 하위) 인터페이스 또는 java.util.Optional 의 메서드. */
        static void check(java.lang.reflect.Method m) {
            Class<?> c = m.getDeclaringClass();
            boolean ok = c == java.util.Optional.class || (c.isInterface() && c.getName().startsWith("org.domi.furnace.api.entity."));
            if (!ok) throw new IllegalArgumentException("a state call must be a method of an interface in org.domi.furnace.api.entity: " + m);
        }
    
        /** 손잡이에서 시작해 경로를 차례로 부르고 마지막 결과를 돌려준다. */
        static Object invoke(Object root, List<ChunkInternals.Call> path) {
            Object cur = root;
            for (ChunkInternals.Call c : path) {
                java.lang.reflect.Method m = c.method();
                check(m);
                if (cur instanceof java.util.Optional<?> o && m.getDeclaringClass() != java.util.Optional.class) {
                    cur = o.orElseThrow(() -> new java.util.NoSuchElementException("state call on an empty " + m));
                }
                if (!m.getDeclaringClass().isInstance(cur)) {
                    throw new IllegalArgumentException("a state call " + m + " does not fit the entity state of this entity type: " + (cur == null ? null : cur.getClass().getName()));
                }
                try {
                    cur = m.invoke(cur, c.args().toArray());
                } catch (java.lang.reflect.InvocationTargetException ex) {
                    Throwable t = ex.getCause();
                    if (t instanceof RuntimeException r) throw r;
                    if (t instanceof Error e) throw e;
                    throw new IllegalStateException(t);
                } catch (IllegalAccessException ex) {
                    throw new IllegalStateException(ex);
                }
            }
            return cur;
        }
    }

    static final class ForeignEntity {
    
        private ForeignEntity() {}
    
        /** 던질 오류: 월드 밖 엔티티면 UnsupportedOperationException(분명한 이유), 그 밖은 IllegalArgumentException(서버가 만든 핸들이 아니다). */
        static RuntimeException reject(org.domi.furnace.api.entity.Entity e, String prefix) {
            if (e instanceof ChunkInternals.WorldlessEntity) {
                return new UnsupportedOperationException(prefix + ": the entity is not in a world yet (it was made with EntityType#create and not added) - add it to a world first: " + e.type());
            }
            return new IllegalArgumentException(prefix + ": " + e);
        }
    }

    /**
     * 호환 {@code Entity.random} 보기: 서버 엔티티의 난수 객체를 그대로 돌린다(사본이 아니라 호출 순서·수열이 바닐라와 같다).
     * 엔티티 난수는 바닐라처럼 {@code org.domi.furnace.server.block.LegacyRandomSource} 다(씨앗 있는 생성·플레이어 포함). 부르는 쪽(호환)이 주인 스레드·세션 잠금을 지킨다.
     */
    static final class ServerEntityRandom implements ChunkInternals.EntityRandomView {
        private final org.domi.furnace.server.block.RandomSource r;

        ServerEntityRandom(org.domi.furnace.server.block.RandomSource r) { this.r = r; }

        @Override public int nextInt() { return r.nextInt(); }
        @Override public int nextInt(int bound) { return r.nextInt(bound); }
        @Override public long nextLong() { return r.nextLong(); }
        @Override public float nextFloat() { return r.nextFloat(); }
        @Override public double nextDouble() { return r.nextDouble(); }
        @Override public boolean nextBoolean() { return r.nextBoolean(); }
        @Override public double nextGaussian() { return r.nextGaussian(); }

        @Override
        public void setSeed(long seed) { legacy(r).setSeed(seed); }

        @Override
        public ChunkInternals.EntityOp.RandomState state() {
            org.domi.furnace.server.block.LegacyRandomSource l = legacy(r);
            return new ChunkInternals.EntityOp.RandomState(l.rawState(), l.gaussianPending(), l.pendingGaussian());
        }

        /** 기록한 상태로 맞춘다(월드 밖에서 돌린 난수를 넣은 엔티티에 잇는다). */
        static void restore(org.domi.furnace.server.entity.Entity e, ChunkInternals.EntityOp.RandomState s) { legacy(e.random()).restoreState(s.raw(), s.haveGaussian(), s.gaussian()); }

        private static org.domi.furnace.server.block.LegacyRandomSource legacy(org.domi.furnace.server.block.RandomSource r) {
            if (r instanceof org.domi.furnace.server.block.LegacyRandomSource l) return l;
            throw new IllegalStateException("entity random is not a legacy random source: " + r.getClass().getName());
        }
    }

    /**
     * 호환 {@code LivingEntity.brain}(NMS {@code Brain}) 의 서버 쪽: 서버 몹 두뇌의 같은 이름 메서드를 중립 값({@link ChunkInternals.BrainValue})으로 부른다.
     * 주인 스레드에서만(entityEditNow 가 검사한 뒤).
     */
    // 플러그인이 NMS 두뇌에 넣은 행동(바닐라 BehaviorControl)을 서버 두뇌 자리에 끼우는 어댑터. 두뇌 틱(소유 region 스레드)에서 바닐라 행동과 같은 순서로 불린다.
    // 같은 플러그인 객체는 같은 행동(equals 가 그 객체의 정체성) — 여러 활동에 넣어도 상태를 함께 쓴다. 예외를 던지면 로그 한 번 남기고 두뇌에서 뗀다.
    static final class ForeignBehaviorAdapter implements org.domi.furnace.server.entity.ai.behavior.BehaviorControl<org.domi.furnace.server.entity.Mob> {
        final ChunkInternals.ForeignBehavior behavior;
        private boolean broken;

        ForeignBehaviorAdapter(ChunkInternals.ForeignBehavior behavior) { this.behavior = behavior; }

        private void fail(String where, Throwable t, org.domi.furnace.server.block.ChunkLevel level, org.domi.furnace.server.entity.Mob mob) {
            if (broken) return;
            broken = true;
            org.slf4j.LoggerFactory.getLogger(ForeignBehaviorAdapter.class).warn(org.domi.furnace.server.i18n.Lang.t("plugin.nms-brain-behavior-threw", name(), where), t);
            @SuppressWarnings("unchecked") org.domi.furnace.server.entity.ai.brain.Brain<org.domi.furnace.server.entity.Mob> b = (org.domi.furnace.server.entity.ai.brain.Brain<org.domi.furnace.server.entity.Mob>) mob.getBrain();
            b.removeBehaviors((a, x) -> x.equals(this), level, mob);
        }

        private String name() {
            try {
                return behavior.debugString();
            } catch (Throwable t) {
                return behavior.getClass().getName();
            }
        }

        @Override
        public Status getStatus() {
            if (broken) return Status.STOPPED;
            try {
                return behavior.running() ? Status.RUNNING : Status.STOPPED;
            } catch (Throwable t) {
                broken = true;   // 두뇌 순회 중이라 여기서 떼지 않는다 — 다음 tryStart·tickOrStop 이 뗀다
                org.slf4j.LoggerFactory.getLogger(ForeignBehaviorAdapter.class).warn(org.domi.furnace.server.i18n.Lang.t("plugin.nms-brain-behavior-threw", name(), "getStatus"), t);
                return Status.STOPPED;
            }
        }

        @Override
        public boolean tryStart(org.domi.furnace.server.block.ChunkLevel level, org.domi.furnace.server.entity.Mob entity, long gameTime) {
            if (broken) {
                detach(level, entity);
                return false;
            }
            try {
                return behavior.tryStart(gameTime);
            } catch (Throwable t) {
                fail("tryStart", t, level, entity);
                return false;
            }
        }

        @Override
        public void tickOrStop(org.domi.furnace.server.block.ChunkLevel level, org.domi.furnace.server.entity.Mob entity, long gameTime) {
            if (broken) {
                detach(level, entity);
                return;
            }
            try {
                behavior.tickOrStop(gameTime);
            } catch (Throwable t) {
                fail("tickOrStop", t, level, entity);
            }
        }

        @Override
        public void doStop(org.domi.furnace.server.block.ChunkLevel level, org.domi.furnace.server.entity.Mob entity, long gameTime) {
            if (broken) return;
            try {
                behavior.doStop(gameTime);
            } catch (Throwable t) {
                fail("doStop", t, level, entity);
            }
        }

        private void detach(org.domi.furnace.server.block.ChunkLevel level, org.domi.furnace.server.entity.Mob mob) {
            @SuppressWarnings("unchecked") org.domi.furnace.server.entity.ai.brain.Brain<org.domi.furnace.server.entity.Mob> b = (org.domi.furnace.server.entity.ai.brain.Brain<org.domi.furnace.server.entity.Mob>) mob.getBrain();
            b.removeBehaviors((a, x) -> x.equals(this), level, mob);
        }

        @Override
        public String debugString() { return name(); }

        @Override
        public boolean equals(Object o) { return o instanceof ForeignBehaviorAdapter f && f.behavior == behavior; }

        @Override
        public int hashCode() { return System.identityHashCode(behavior); }
    }

    /**
     * 몹 제어 조작(ControlEdit — 호환 {@code Mob.getMoveControl} 등의 묶인 보기, 2026-12-16): 서버 몹의 지금 제어 객체(바닐라 필드)에서.
     * 메서드는 서버 제어의 같은 메서드 그대로(몹마다 재정의된 것 포함).
     */
    static final class ControlBridge {
        private ControlBridge() {}

        static Object apply(org.domi.furnace.server.entity.Mob mob, int which, ChunkInternals.ControlEdit edit) {
            Object control = switch (which) {
                case ChunkInternals.ControlEdit.MOVE -> mob.moveControlField();
                case ChunkInternals.ControlEdit.LOOK -> mob.getLookControl();
                case ChunkInternals.ControlEdit.JUMP -> mob.getJumpControl();
                default -> mob.bodyRotationControlField();
            };
            if (control == null) throw new IllegalArgumentException("mob has no such control: " + mob.type().name());
            switch (edit) {
                case ChunkInternals.ControlEdit.Kind k -> { return kind(control); }
                case ChunkInternals.ControlEdit.GetNamedField g -> { return NamedFields.read(control, g.key()); }
                case ChunkInternals.ControlEdit.SetNamedField f -> {
                    NamedFields.write(control, f.key(), f.value());
                    return null;
                }
                default -> { }
            }
            return switch (control) {
                case org.domi.furnace.server.entity.ai.control.MoveControl m -> move(m, edit);
                case org.domi.furnace.server.entity.ai.control.LookControl l -> look(l, edit);
                case org.domi.furnace.server.entity.ai.control.JumpControl j -> {
                    if (edit instanceof ChunkInternals.ControlEdit.Run r && r.what().equals("jump")) j.jump();
                    else if (edit instanceof ChunkInternals.ControlEdit.Run r && r.what().equals("tick")) j.tick();
                    else throw new IllegalArgumentException("jump control " + edit);
                    yield null;
                }
                case org.domi.furnace.server.entity.ai.control.BodyRotationControl b -> {
                    if (edit instanceof ChunkInternals.ControlEdit.Run r && r.what().equals("clientTick")) b.clientTick();
                    else throw new IllegalArgumentException("body rotation control " + edit);
                    yield null;
                }
                default -> throw new IllegalArgumentException("control " + control.getClass().getSimpleName());
            };
        }

        /** 사슬에서 처음 만나는 공개 바닐라 제어 클래스 이름(몹마다 다른 안쪽 클래스는 그 위 이름으로). */
        private static String kind(Object control) {
            for (Class<?> c = control.getClass(); c != null; c = c.getSuperclass()) {
                switch (c.getSimpleName()) {
                    case "SmoothSwimmingMoveControl", "FlyingMoveControl", "MoveControl", "SmoothSwimmingLookControl", "LookControl", "JumpControl", "BodyRotationControl" -> {
                        if (c.getPackageName().equals("org.domi.furnace.server.entity.ai.control")) return c.getSimpleName();
                    }
                    default -> { }
                }
            }
            throw new IllegalArgumentException("control kind " + control.getClass().getName());
        }

        private static Object move(org.domi.furnace.server.entity.ai.control.MoveControl m, ChunkInternals.ControlEdit edit) {
            switch (edit) {
                case ChunkInternals.ControlEdit.Run r -> {
                    if (!r.what().equals("tick")) throw new IllegalArgumentException("move control run " + r.what());
                    m.tick();
                    return null;
                }
                case ChunkInternals.ControlEdit.Test t -> {
                    if (!t.what().equals("hasWanted")) throw new IllegalArgumentException("move control test " + t.what());
                    return m.hasWanted();
                }
                case ChunkInternals.ControlEdit.Get g -> {
                    return switch (g.what()) {
                        case "getSpeedModifier" -> m.getSpeedModifier();
                        case "getWantedX" -> m.getWantedX();
                        case "getWantedY" -> m.getWantedY();
                        case "getWantedZ" -> m.getWantedZ();
                        default -> throw new IllegalArgumentException("move control get " + g.what());
                    };
                }
                case ChunkInternals.ControlEdit.SetWanted w -> {
                    m.setWantedPosition(w.x(), w.y(), w.z(), w.speed());
                    return null;
                }
                case ChunkInternals.ControlEdit.Strafe s -> {
                    m.strafe(s.forward(), s.right());
                    return null;
                }
                default -> throw new IllegalArgumentException("move control " + edit);
            }
        }

        private static Object look(org.domi.furnace.server.entity.ai.control.LookControl l, ChunkInternals.ControlEdit edit) {
            switch (edit) {
                case ChunkInternals.ControlEdit.Run r -> {
                    if (!r.what().equals("tick")) throw new IllegalArgumentException("look control run " + r.what());
                    l.tick();
                    return null;
                }
                case ChunkInternals.ControlEdit.Test t -> {
                    if (!t.what().equals("isLookingAtTarget")) throw new IllegalArgumentException("look control test " + t.what());
                    return l.isLookingAtTarget();
                }
                case ChunkInternals.ControlEdit.Get g -> {
                    return switch (g.what()) {
                        case "getWantedX" -> l.getWantedX();
                        case "getWantedY" -> l.getWantedY();
                        case "getWantedZ" -> l.getWantedZ();
                        default -> throw new IllegalArgumentException("look control get " + g.what());
                    };
                }
                case ChunkInternals.ControlEdit.LookAt a -> {
                    if (a.yMax() == null) l.setLookAt(a.x(), a.y(), a.z());
                    else l.setLookAt(a.x(), a.y(), a.z(), a.yMax(), a.xMax());
                    return null;
                }
                default -> throw new IllegalArgumentException("look control " + edit);
            }
        }
    }

    /** 몹 길찾기 조작(NavEdit — 호환 {@code Mob.navigation}): 서버 몹의 지금 길찾기 객체(바닐라 navigation 필드)에서. */
    static final class NavBridge {
        private NavBridge() {}

        /** 월드 없이 되는 읽기(길찾기 자신의 값만 본다). */
        static boolean reading(ChunkInternals.NavEdit edit) {
            return switch (edit) {
                case ChunkInternals.NavEdit.Kind k -> true;
                case ChunkInternals.NavEdit.Held h -> true;
                case ChunkInternals.NavEdit.Test t -> true;
                case ChunkInternals.NavEdit.Get g -> true;
                case ChunkInternals.NavEdit.GetPath g -> true;
                case ChunkInternals.NavEdit.GetNamedField g -> true;
                case ChunkInternals.NavEdit.On on -> reading(on.edit());
                default -> false;
            };
        }

        /** 월드 없이 되는 쓰기(길찾기 자신의 값만 바꾼다). */
        static boolean setting(ChunkInternals.NavEdit edit) {
            return switch (edit) {
                case ChunkInternals.NavEdit.SetFlag f -> true;
                case ChunkInternals.NavEdit.SetNumber n -> true;
                case ChunkInternals.NavEdit.SetNamedField f -> true;
                case ChunkInternals.NavEdit.Select f -> true;
                case ChunkInternals.NavEdit.On on -> setting(on.edit());
                default -> false;
            };
        }

        static Object apply(org.domi.furnace.server.entity.Mob mob, ChunkInternals.NavEdit edit) {
            return edit instanceof ChunkInternals.NavEdit.On on ? apply(mob, mob.heldNavigation(on.field()), on.edit()) : apply(mob, mob.navigationField(), edit);
        }

        private static Object apply(org.domi.furnace.server.entity.Mob mob, org.domi.furnace.server.entity.ai.navigation.PathNavigation nav, ChunkInternals.NavEdit edit) {
            if (nav == null) throw new IllegalArgumentException("mob has no navigation: " + mob.type().name());
            var ground = nav instanceof org.domi.furnace.server.entity.ai.navigation.GroundPathNavigation g ? g : null;
            switch (edit) {
                case ChunkInternals.NavEdit.Kind k -> {
                    return switch (nav) {
                        case org.domi.furnace.server.entity.ai.navigation.WallClimberNavigation w -> "wall_climber";
                        case org.domi.furnace.server.entity.ai.navigation.GroundPathNavigation g -> "ground";
                        case org.domi.furnace.server.entity.ai.navigation.FlyingPathNavigation f -> "flying";
                        case org.domi.furnace.server.entity.ai.navigation.WaterBoundPathNavigation w -> "water";
                        case org.domi.furnace.server.entity.ai.navigation.AmphibiousPathNavigation a -> "amphibious";
                        default -> throw new IllegalArgumentException("navigation kind " + nav.getClass().getSimpleName());
                    };
                }
                case ChunkInternals.NavEdit.Held h -> {
                    for (String f : mob.heldNavigations()) if (mob.heldNavigation(f) == nav) return f;
                    return null;
                }
                case ChunkInternals.NavEdit.Select s -> {
                    mob.useNavigation(s.field());
                    return null;
                }
                case ChunkInternals.NavEdit.On on -> throw new IllegalArgumentException("nested navigation " + on.field());
                case ChunkInternals.NavEdit.MoveTo m -> { return nav.moveTo(m.x(), m.y(), m.z(), m.accuracy(), m.speed()); }
                case ChunkInternals.NavEdit.MoveToEntity m -> { return nav.moveTo(target(mob, m.target()), m.speed()); }
                case ChunkInternals.NavEdit.MoveToPath m -> { return nav.moveTo(fromValue(m.path()), m.speed()); }
                case ChunkInternals.NavEdit.CreatePath c -> {
                    var targets = c.targets().stream().map(p -> new org.domi.furnace.server.block.Pos(p.x(), p.y(), p.z())).toList();
                    return toValue(switch (c.form()) {
                        case 0 -> nav.createPath(targets.get(0), c.accuracy());
                        case 1 -> nav.createPath(targets.get(0), c.range(), c.accuracy());
                        case 2 -> nav.createPath(new java.util.LinkedHashSet<>(targets), c.accuracy());
                        default -> throw new IllegalArgumentException("createPath form " + c.form());
                    });
                }
                case ChunkInternals.NavEdit.CreatePathToEntity c -> { return toValue(nav.createPath(target(mob, c.target()), c.accuracy())); }
                case ChunkInternals.NavEdit.GetPath g -> { return toValue(nav.getPath()); }
                case ChunkInternals.NavEdit.Run r -> {
                    switch (r.what()) {
                        case "stop" -> nav.stop();
                        case "tick" -> nav.tick();
                        case "recomputePath" -> nav.recomputePath();
                        case "resetMaxVisitedNodesMultiplier" -> nav.resetMaxVisitedNodesMultiplier();
                        default -> throw new IllegalArgumentException("navigation run " + r.what());
                    }
                    return null;
                }
                case ChunkInternals.NavEdit.Test t -> {
                    return switch (t.what()) {
                        case "isDone" -> nav.isDone();
                        case "isInProgress" -> nav.isInProgress();
                        case "canFloat" -> nav.canFloat();
                        case "isStuck" -> nav.isStuck();
                        case "canOpenDoors" -> nav.getNodeEvaluator().canOpenDoors();   // 땅·날기(바닐라는 둘 다 길찾기 평가기의 값)
                        case "canPassDoors" -> nav.getNodeEvaluator().canPassDoors();
                        default -> throw new IllegalArgumentException("navigation test " + t.what());
                    };
                }
                case ChunkInternals.NavEdit.SetFlag f -> {
                    switch (f.what()) {
                        case "setCanFloat" -> nav.setCanFloat(f.value());
                        case "setCanOpenDoors" -> nav.getNodeEvaluator().setCanOpenDoors(f.value());
                        case "setCanPassDoors" -> nav.getNodeEvaluator().setCanPassDoors(f.value());
                        case "setAvoidSun" -> groundOnly(ground, f.what()).setAvoidSun(f.value());
                        case "setCanWalkOverFences" -> groundOnly(ground, f.what()).setCanWalkOverFences(f.value());
                        default -> throw new IllegalArgumentException("navigation flag " + f.what());
                    }
                    return null;
                }
                case ChunkInternals.NavEdit.SetNumber n -> {
                    switch (n.what()) {
                        case "setSpeedModifier" -> nav.setSpeedModifier(n.value());
                        case "setMaxVisitedNodesMultiplier" -> nav.setMaxVisitedNodesMultiplier((float) n.value());
                        default -> throw new IllegalArgumentException("navigation number " + n.what());
                    }
                    return null;
                }
                case ChunkInternals.NavEdit.Get g -> {
                    return switch (g.what()) {
                        case "getTargetPos" -> {
                            var p = nav.getTargetPos();
                            yield p == null ? null : new org.domi.furnace.api.world.BlockPos(p.x(), p.y(), p.z());
                        }
                        case "getMaxDistanceToWaypoint" -> nav.getMaxDistanceToWaypoint();
                        // 바닐라 getNavigation 의 첫 줄: 조종하는 탈것이 몹이면 그 몹의 길찾기
                        case "controlledMobVehicle" -> mob.getControlledVehicle() instanceof org.domi.furnace.server.entity.Mob v ? v.uuid() : null;
                        default -> throw new IllegalArgumentException("navigation get " + g.what());
                    };
                }
                case ChunkInternals.NavEdit.TestPos t -> {
                    var p = new org.domi.furnace.server.block.Pos(t.pos().x(), t.pos().y(), t.pos().z());
                    return switch (t.what()) {
                        case "isStableDestination" -> nav.isStableDestination(p);
                        case "shouldRecomputePath" -> nav.shouldRecomputePath(p);
                        default -> throw new IllegalArgumentException("navigation test " + t.what());
                    };
                }
                case ChunkInternals.NavEdit.GetNamedField g -> { return NamedFields.read(nav, g.key()); }
                case ChunkInternals.NavEdit.SetNamedField f -> {
                    NamedFields.write(nav, f.key(), f.value());
                    return null;
                }
            }
        }

        private static org.domi.furnace.server.entity.ai.navigation.GroundPathNavigation groundOnly(org.domi.furnace.server.entity.ai.navigation.GroundPathNavigation g, String what) {
            if (g == null) throw new IllegalArgumentException(what + " needs a ground navigation");
            return g;
        }

        private static org.domi.furnace.server.entity.Targetable target(org.domi.furnace.server.entity.Mob mob, java.util.UUID id) {
            var e = mob.level().entities().get(id);
            if (e instanceof org.domi.furnace.server.entity.Targetable t && !e.isRemoved()) return t;
            var p = mob.level().playerByUuid(id);
            if (p == null) throw new IllegalArgumentException("no entity " + id + " in the mob's level");
            return p;
        }

        /** 서버 길 → 값(노드는 사본, token 은 그 길 객체). */
        static ChunkInternals.PathValue toValue(org.domi.furnace.server.entity.ai.navigation.Path p) {
            if (p == null) return null;
            var nodes = new java.util.ArrayList<ChunkInternals.PathNode>(p.getNodeCount());
            for (int i = 0; i < p.getNodeCount(); i++) {
                var n = p.getNode(i);
                nodes.add(new ChunkInternals.PathNode(n.x, n.y, n.z, n.walkedDistance, n.costMalus, n.closed, n.type.ordinal(), n.g, n.h, n.f));
            }
            var t = p.getTarget();
            return new ChunkInternals.PathValue(p, nodes, new org.domi.furnace.api.world.BlockPos(t.x(), t.y(), t.z()), p.canReach(), p.getNextNodeIndex());
        }

        /** 값 → 서버 길: 서버가 준 길(token)이면 그 객체(다음 노드 번호만 맞춘다), 아니면 노드로 새 길. */
        static org.domi.furnace.server.entity.ai.navigation.Path fromValue(ChunkInternals.PathValue v) {
            if (v == null) return null;
            if (v.token() instanceof org.domi.furnace.server.entity.ai.navigation.Path p && p.getNodeCount() == v.nodes().size()) {
                p.setNextNodeIndex(v.nextNodeIndex());
                return p;
            }
            var types = org.domi.furnace.server.entity.ai.navigation.PathType.values();
            var nodes = new java.util.ArrayList<org.domi.furnace.server.entity.ai.navigation.Node>(v.nodes().size());
            for (var n : v.nodes()) {
                var s = new org.domi.furnace.server.entity.ai.navigation.Node(n.x(), n.y(), n.z());
                s.walkedDistance = n.walkedDistance();
                s.costMalus = n.costMalus();
                s.closed = n.closed();
                s.type = types[n.type()];
                s.g = n.g();
                s.h = n.h();
                s.f = n.f();
                nodes.add(s);
            }
            var p = new org.domi.furnace.server.entity.ai.navigation.Path(nodes, new org.domi.furnace.server.block.Pos(v.target().x(), v.target().y(), v.target().z()), v.reached());
            p.setNextNodeIndex(v.nextNodeIndex());
            return p;
        }
    }

    static final class BrainBridge {
        private BrainBridge() {}

        /** 월드 없이 읽을 수 있는가: 기억·활동·일정·저장 값(행동·감지기 객체는 샌드박스 밖으로 내지 않는다 — 넣은 뒤의 몹 것이 아니다). */
        static boolean reading(ChunkInternals.BrainEdit edit) {
            return edit instanceof ChunkInternals.BrainEdit.GetMemory || edit instanceof ChunkInternals.BrainEdit.MemoryNames
                    || edit instanceof ChunkInternals.BrainEdit.GetActivities || edit instanceof ChunkInternals.BrainEdit.GetSchedule
                    || edit instanceof ChunkInternals.BrainEdit.SensorNames || edit instanceof ChunkInternals.BrainEdit.Save;
        }

        /** 월드 없이 바꿀 수 있고 넣을 때 다시 돌려 같은 결과가 나오는가(플러그인 행동을 넣는 AddActivity 도 행동을 부르지 않아 된다). */
        static boolean setting(ChunkInternals.BrainEdit edit) {
            return edit instanceof ChunkInternals.BrainEdit.SetMemory || edit instanceof ChunkInternals.BrainEdit.ClearMemories
                    || edit instanceof ChunkInternals.BrainEdit.SetSchedule || edit instanceof ChunkInternals.BrainEdit.AddActivity
                    || edit instanceof ChunkInternals.BrainEdit.RemoveAllBehaviors
                    || edit instanceof ChunkInternals.BrainEdit.SetActivity;
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        static Object apply(org.domi.furnace.server.entity.Mob mob, ChunkInternals.BrainEdit edit) {
            var brain = (org.domi.furnace.server.entity.ai.brain.Brain<org.domi.furnace.server.entity.Mob>) mob.getBrain();
            if (brain == null) {   // 두뇌를 안 쓰는 몹(소·크리퍼): 바닐라는 등록된 기억이 하나도 없는 두뇌를 준다 — 읽으면 없음, 쓰기는 무시
                switch (edit) {
                    case ChunkInternals.BrainEdit.GetMemory g -> { return null; }
                    case ChunkInternals.BrainEdit.SetMemory m -> { return null; }
                    case ChunkInternals.BrainEdit.ClearMemories c -> { return null; }
                    case ChunkInternals.BrainEdit.MemoryNames n -> { return List.of(); }
                    default -> { }
                }
            }
            switch (edit) {
                case ChunkInternals.BrainEdit.GetMemory g -> {
                    var t = memory(g.memory());
                    if (t == null || !brain.isMemoryRegistered(t)) return null;
                    var v = brain.memoryValue(t);
                    if (v == null) return new ChunkInternals.BrainSlot(false, null, 0L);
                    return new ChunkInternals.BrainSlot(true, toNeutral(BrainValues.shape(t), v.getValue()), v.getTimeToLive(), v);
                }
                case ChunkInternals.BrainEdit.SetMemory m -> {
                    var t = memory(m.memory());
                    if (t == null || !brain.isMemoryRegistered(t)) return null;   // 바닐라 setMemoryInternal: 등록 안 된 기억은 그대로
                    brain.setMemoryRaw(t, fromNeutral(mob, BrainValues.shape(t), m.value()), m.ttl());
                    return null;
                }
                case ChunkInternals.BrainEdit.ClearMemories c -> {
                    brain.clearMemories();
                    return null;
                }
                case ChunkInternals.BrainEdit.MemoryNames n -> {
                    List<String> out = new java.util.ArrayList<>();
                    for (var t : brain.memoryEntries().keySet()) out.add(t.toString());
                    return List.copyOf(out);
                }
                case ChunkInternals.BrainEdit.GetActivities a -> {
                    return new ChunkInternals.BrainActivities(keys(brain.getActiveActivities()), keys(brain.coreActivities()), brain.defaultActivity().key());
                }
                case ChunkInternals.BrainEdit.AddActivity a -> {
                    var act = activity(a.activity());
                    java.util.Set<java.util.Map.Entry<org.domi.furnace.server.entity.ai.brain.MemoryModuleType<?>, org.domi.furnace.server.entity.ai.brain.MemoryStatus>> cond =
                            new java.util.HashSet<>();
                    for (var e : a.conditions().entrySet()) {
                        cond.add(java.util.Map.entry(knownMemory(e.getKey()), org.domi.furnace.server.entity.ai.brain.MemoryStatus.valueOf(e.getValue())));
                    }
                    java.util.Set<org.domi.furnace.server.entity.ai.brain.MemoryModuleType<?>> erase = new java.util.HashSet<>();
                    for (String m : a.eraseWhenStopped()) erase.add(knownMemory(m));
                    List<java.util.Map.Entry<Integer, org.domi.furnace.server.entity.ai.behavior.BehaviorControl<? super org.domi.furnace.server.entity.Mob>>> list =
                            new java.util.ArrayList<>();
                    for (var b : a.behaviors()) list.add(java.util.Map.entry(b.priority(), new ForeignBehaviorAdapter(b.behavior())));
                    brain.outsideTick(() -> brain.addActivityAndRemoveMemoriesWhenStopped(act, list, cond, erase));
                    return null;
                }
                case ChunkInternals.BrainEdit.RemoveAllBehaviors r -> {
                    brain.removeAllBehaviors();
                    return null;
                }
                case ChunkInternals.BrainEdit.RunningBehaviors r -> {
                    List<Object> out = new java.util.ArrayList<>();
                    for (var b : brain.getRunningBehaviors()) {
                        out.add(b instanceof ForeignBehaviorAdapter f ? f.behavior : new ChunkInternals.ServerBehavior(b, b.debugString()));
                    }
                    return out;
                }
                case ChunkInternals.BrainEdit.OnServerBehavior o -> {
                    var b = (org.domi.furnace.server.entity.ai.behavior.BehaviorControl<org.domi.furnace.server.entity.Mob>) o.token();
                    return switch (o.op()) {
                        case STATUS -> b.getStatus() == org.domi.furnace.server.entity.ai.behavior.BehaviorControl.Status.RUNNING;
                        case TRY_START -> b.tryStart(mob.level(), mob, o.gameTime());
                        case TICK_OR_STOP -> {
                            b.tickOrStop(mob.level(), mob, o.gameTime());
                            yield null;
                        }
                        case DO_STOP -> {
                            b.doStop(mob.level(), mob, o.gameTime());
                            yield null;
                        }
                        case DEBUG_STRING -> b.debugString();
                    };
                }
                case ChunkInternals.BrainEdit.GetServerField g -> { return NamedFields.read(g.token(), g.key()); }
                case ChunkInternals.BrainEdit.SetServerField f -> {
                    NamedFields.write(f.token(), f.key(), f.value());
                    return null;
                }
                case ChunkInternals.BrainEdit.Tick t -> {
                    brain.tick(mob.level(), mob);
                    return null;
                }
                case ChunkInternals.BrainEdit.StopAll t -> {
                    brain.stopAll(mob.level(), mob);
                    return null;
                }
                case ChunkInternals.BrainEdit.GetSchedule g -> {
                    return scheduleValue(brain.getSchedule());
                }
                case ChunkInternals.BrainEdit.SetSchedule ss -> {
                    brain.setSchedule(schedule(ss.schedule()));
                    return null;
                }
                case ChunkInternals.BrainEdit.Save sv -> {
                    return ApiNbt.toApi(brain.save());
                }
                case ChunkInternals.BrainEdit.GetBrainField g -> { return NamedFields.read(brain, g.key()); }
                case ChunkInternals.BrainEdit.SetBrainField f -> {
                    NamedFields.write(brain, f.key(), f.value());
                    return null;
                }
                case ChunkInternals.BrainEdit.Sensors ss -> {
                    List<Object> out = new java.util.ArrayList<>();
                    brain.vanillaSensors().forEach((k, v) -> out.add(new ChunkInternals.ServerSensor(v, k)));
                    return out;
                }
                case ChunkInternals.BrainEdit.TickServerSensor ts -> {
                    ((org.domi.furnace.server.entity.ai.brain.Sensor<org.domi.furnace.server.entity.Mob>) ts.token()).tick(mob.level(), mob);
                    return null;
                }
                case ChunkInternals.BrainEdit.SensorNames sn -> {
                    return List.copyOf(brain.vanillaSensorKeys());
                }
                case ChunkInternals.BrainEdit.Targetable t -> {
                    if (!(BrainValues.find(mob, t.target()) instanceof org.domi.furnace.server.entity.Targetable target)) return false;
                    return switch (t.test()) {
                        case TARGETABLE -> org.domi.furnace.server.entity.ai.brain.Sensor.isEntityTargetable(mob, target);
                        case ATTACKABLE -> org.domi.furnace.server.entity.ai.brain.Sensor.isEntityAttackable(mob, target);
                        case ATTACKABLE_IGNORING_LINE_OF_SIGHT -> org.domi.furnace.server.entity.ai.brain.Sensor.isEntityAttackableIgnoringLineOfSight(mob, target);
                    };
                }
                case ChunkInternals.BrainEdit.SetActivity a -> {
                    List<org.domi.furnace.server.entity.ai.brain.Activity> acts = new java.util.ArrayList<>();
                    for (String k : a.activities()) acts.add(activity(k));
                    switch (a.op()) {
                        case IF_POSSIBLE -> brain.setActiveActivityIfPossible(one(acts));
                        case FIRST_VALID -> brain.setActiveActivityToFirstValid(acts);
                        case USE_DEFAULT -> brain.useDefaultActivity();
                        case SET_DEFAULT -> brain.setDefaultActivity(one(acts));
                        case SET_CORE -> brain.setCoreActivities(new java.util.LinkedHashSet<>(acts));
                        case FROM_SCHEDULE -> brain.updateActivityFromSchedule(a.dayTime(), a.gameTime());
                    }
                    return null;
                }
            }
        }

        private static org.domi.furnace.server.entity.ai.brain.MemoryModuleType<?> knownMemory(String key) {
            var t = memory(key);
            if (t == null) throw new IllegalArgumentException("no such memory in this version: " + key);
            return t;
        }

        /** 바닐라 등록 일정 네 개(Schedule.EMPTY·SIMPLE·VILLAGER_BABY·VILLAGER_DEFAULT)와 그 등록 이름. */
        private static final List<java.util.Map.Entry<String, org.domi.furnace.server.entity.ai.brain.Schedule>> SCHEDULES = List.of(
                java.util.Map.entry("empty", org.domi.furnace.server.entity.ai.brain.Schedule.EMPTY),
                java.util.Map.entry("simple", org.domi.furnace.server.entity.ai.brain.Schedule.SIMPLE),
                java.util.Map.entry("villager_baby", org.domi.furnace.server.entity.ai.brain.Schedule.VILLAGER_BABY),
                java.util.Map.entry("villager_default", org.domi.furnace.server.entity.ai.brain.Schedule.VILLAGER_DEFAULT));

        /** 서버 일정 → 중립: 등록 일정이면 이름, 아니면 하루 24000 틱의 활동이 바뀌는 자리(getActivityAt 과 같은 일정). */
        static ChunkInternals.ScheduleValue scheduleValue(org.domi.furnace.server.entity.ai.brain.Schedule s) {
            for (var e : SCHEDULES) if (e.getValue() == s) return new ChunkInternals.ScheduleValue(e.getKey(), null);
            List<ChunkInternals.ScheduleChange> out = new java.util.ArrayList<>();
            org.domi.furnace.server.entity.ai.brain.Activity last = null;
            for (int t = 0; t < 24000; t++) {
                var a = s.getActivityAt(t);
                if (a != last) out.add(new ChunkInternals.ScheduleChange(t, a.key()));
                last = a;
            }
            return new ChunkInternals.ScheduleValue(null, out);
        }

        static org.domi.furnace.server.entity.ai.brain.Schedule schedule(ChunkInternals.ScheduleValue v) {
            if (v.key() != null) {
                for (var e : SCHEDULES) if (e.getKey().equals(v.key())) return e.getValue();
                throw new IllegalArgumentException("no such schedule in this version: " + v.key());
            }
            var b = org.domi.furnace.server.entity.ai.brain.Schedule.builder();
            for (var c : v.changes()) b.changeActivityAt(c.tick(), activity(c.activity()));
            return b.build();
        }

        private static org.domi.furnace.server.entity.ai.brain.Activity one(List<org.domi.furnace.server.entity.ai.brain.Activity> acts) {
            if (acts.size() != 1) throw new IllegalArgumentException("one activity expected: " + acts);
            return acts.get(0);
        }

        private static List<String> keys(java.util.Set<org.domi.furnace.server.entity.ai.brain.Activity> set) {
            List<String> out = new java.util.ArrayList<>(set.size());
            for (var a : set) out.add(a.key());
            return List.copyOf(out);
        }

        private static org.domi.furnace.server.entity.ai.brain.MemoryModuleType<?> memory(String key) {
            return key.startsWith("minecraft:") ? org.domi.furnace.server.entity.ai.brain.MemoryModuleType.byName(key.substring("minecraft:".length())) : null;
        }

        private static org.domi.furnace.server.entity.ai.brain.Activity activity(String key) {
            var a = org.domi.furnace.server.entity.ai.brain.Activity.byKey(key);
            if (a == null) throw new IllegalArgumentException("no such activity in this version: " + key);
            return a;
        }

        // ---------------------------------------------------------------- 서버 값 → 중립

        static Object toNeutral(BrainValues.Shape s, Object v) {
            return switch (s.kind()) {
                case FLAG -> new ChunkInternals.BrainValue.Flag();
                case BOOLEAN, INTEGER, LONG, UUID -> v;
                case UUID_LIST -> List.copyOf((java.util.Collection<java.util.UUID>) v);
                case ENTITY -> new ChunkInternals.BrainValue.EntityRef(BrainValues.uuidOf(v));
                case ENTITY_LIST -> new ChunkInternals.BrainValue.Entities(uuids((java.util.Collection<?>) v), null);
                case VISIBLE_ENTITIES -> {
                    var n = (org.domi.furnace.server.entity.ai.brain.NearestVisibleLivingEntities) v;
                    List<Object> visible = new java.util.ArrayList<>();
                    n.findAll(t -> true).forEach(visible::add);
                    yield new ChunkInternals.BrainValue.Entities(uuids(n.nearby()), uuids(visible));
                }
                case BLOCK_POS -> pos((Pos) v);
                case GLOBAL_POS -> globalPos((org.domi.furnace.server.entity.ai.brain.GlobalPos) v);
                case GLOBAL_POS_LIST, GLOBAL_POS_SET -> {
                    List<ChunkInternals.BrainValue.GlobalPos> out = new java.util.ArrayList<>();
                    for (Object o : (java.util.Collection<?>) v) out.add(globalPos((org.domi.furnace.server.entity.ai.brain.GlobalPos) o));
                    yield new ChunkInternals.BrainValue.GlobalPositions(out, s.kind() == BrainValues.Kind.GLOBAL_POS_SET);
                }
                case WALK_TARGET -> {
                    var w = (org.domi.furnace.server.entity.ai.brain.WalkTarget) v;
                    yield new ChunkInternals.BrainValue.Walk(tracker(w.getTarget()), w.getSpeedModifier(), w.getCloseEnoughDist());
                }
                case LOOK_TARGET -> tracker((org.domi.furnace.server.entity.ai.brain.PositionTracker) v);
                case OPAQUE -> new ChunkInternals.BrainValue.Opaque(v.getClass().getSimpleName());
            };
        }

        private static List<java.util.UUID> uuids(java.util.Collection<?> c) {
            List<java.util.UUID> out = new java.util.ArrayList<>(c.size());
            for (Object o : c) out.add(BrainValues.uuidOf(o));
            return out;
        }

        private static ChunkInternals.BrainValue.Pos pos(Pos p) { return new ChunkInternals.BrainValue.Pos(p.x(), p.y(), p.z()); }

        private static ChunkInternals.BrainValue.GlobalPos globalPos(org.domi.furnace.server.entity.ai.brain.GlobalPos g) {
            return new ChunkInternals.BrainValue.GlobalPos(g.dimension(), g.pos().x(), g.pos().y(), g.pos().z());
        }

        private static ChunkInternals.BrainValue.Tracker tracker(org.domi.furnace.server.entity.ai.brain.PositionTracker t) {
            double[] at = t.currentPosition();
            return switch (t) {
                case org.domi.furnace.server.entity.ai.brain.EntityTracker e -> new ChunkInternals.BrainValue.Tracker(BrainValues.uuidOf(e.getEntity()), e.tracksEyeHeight(), at[0], at[1], at[2]);
                case org.domi.furnace.server.entity.ai.brain.ItemEntityTracker e -> new ChunkInternals.BrainValue.Tracker(e.getEntity().uuid(), e.tracksEyeHeight(), at[0], at[1], at[2]);
                default -> new ChunkInternals.BrainValue.Tracker(null, false, at[0], at[1], at[2]);
            };
        }

        // ---------------------------------------------------------------- 중립 → 서버 값

        static Object fromNeutral(org.domi.furnace.server.entity.Mob mob, BrainValues.Shape s, Object v) {
            if (v == null) return null;
            switch (s.kind()) {
                case FLAG -> {
                    if (!(v instanceof ChunkInternals.BrainValue.Flag)) throw wrong(s, v);
                    return org.domi.furnace.server.entity.ai.brain.Unit.INSTANCE;
                }
                case BOOLEAN, INTEGER, LONG, UUID -> {
                    if (!s.api().javaType().isInstance(v)) throw wrong(s, v);
                    return v;
                }
                case UUID_LIST -> {
                    List<java.util.UUID> out = new java.util.ArrayList<>();
                    for (Object o : (java.util.Collection<?>) v) out.add((java.util.UUID) java.util.Objects.requireNonNull(o, "a list cannot contain null"));
                    return out;
                }
                case ENTITY -> {
                    if (!(v instanceof ChunkInternals.BrainValue.EntityRef r)) throw wrong(s, v);
                    return entity(mob, s, r.id());
                }
                case ENTITY_LIST, VISIBLE_ENTITIES -> {
                    if (!(v instanceof ChunkInternals.BrainValue.Entities es)) throw wrong(s, v);
                    List<Object> out = new java.util.ArrayList<>();
                    for (java.util.UUID id : es.nearby()) out.add(entity(mob, s, id));
                    if (s.kind() == BrainValues.Kind.ENTITY_LIST) return out;
                    // 보이는지는 서버가 바닐라 Sensor.isEntityTargetable 로 다시 본다(같은 틱이면 같은 답)
                    return new org.domi.furnace.server.entity.ai.brain.NearestVisibleLivingEntities(mob, (List<org.domi.furnace.server.entity.Targetable>) (List<?>) out);
                }
                case BLOCK_POS -> {
                    if (!(v instanceof ChunkInternals.BrainValue.Pos p)) throw wrong(s, v);
                    return new Pos(p.x(), p.y(), p.z());
                }
                case GLOBAL_POS -> {
                    if (!(v instanceof ChunkInternals.BrainValue.GlobalPos g)) throw wrong(s, v);
                    return globalPos(g);
                }
                case GLOBAL_POS_LIST, GLOBAL_POS_SET -> {
                    if (!(v instanceof ChunkInternals.BrainValue.GlobalPositions gs)) throw wrong(s, v);
                    java.util.Collection<Object> out = s.kind() == BrainValues.Kind.GLOBAL_POS_SET ? new java.util.LinkedHashSet<>() : new java.util.ArrayList<>();
                    for (var g : gs.positions()) out.add(globalPos(g));
                    return out;
                }
                case WALK_TARGET -> {
                    if (!(v instanceof ChunkInternals.BrainValue.Walk w)) throw wrong(s, v);
                    return new org.domi.furnace.server.entity.ai.brain.WalkTarget(tracker(mob, w.target()), w.speed(), w.closeEnough());
                }
                case LOOK_TARGET -> {
                    if (!(v instanceof ChunkInternals.BrainValue.Tracker t)) throw wrong(s, v);
                    return tracker(mob, t);
                }
                default -> throw new IllegalArgumentException("this memory holds a server-internal value that cannot be written from a plugin");
            }
        }

        private static IllegalArgumentException wrong(BrainValues.Shape s, Object v) {
            return new IllegalArgumentException("a " + s.kind() + " memory cannot take " + v.getClass().getName());
        }

        private static Object entity(org.domi.furnace.server.entity.Mob mob, BrainValues.Shape s, java.util.UUID id) {
            Object e = BrainValues.find(mob, id);
            if (e == null) throw new IllegalArgumentException("the entity " + id + " is not in this mob's level");
            if (!s.entityClass().isInstance(e)) throw new IllegalArgumentException("the entity " + id + " is not a " + s.entityClass().getSimpleName());
            return e;
        }

        private static org.domi.furnace.server.entity.ai.brain.GlobalPos globalPos(ChunkInternals.BrainValue.GlobalPos g) {
            return new org.domi.furnace.server.entity.ai.brain.GlobalPos(g.dimension(), new Pos(g.x(), g.y(), g.z()));
        }

        /** 바닐라처럼: 엔티티면 EntityTracker(눈높이 표시 그대로), 생물이 아닌 엔티티(떨어진 아이템 등)는 ItemEntityTracker, 아니면 그 자리 BlockPosTracker. */
        private static org.domi.furnace.server.entity.ai.brain.PositionTracker tracker(org.domi.furnace.server.entity.Mob mob, ChunkInternals.BrainValue.Tracker t) {
            if (t.entity() == null) return new org.domi.furnace.server.entity.ai.brain.BlockPosTracker(t.x(), t.y(), t.z());
            Object e = BrainValues.find(mob, t.entity());
            if (e instanceof org.domi.furnace.server.entity.Targetable tg) return new org.domi.furnace.server.entity.ai.brain.EntityTracker(tg, t.eyes());
            if (e instanceof org.domi.furnace.server.entity.Entity en) return new org.domi.furnace.server.entity.ai.brain.ItemEntityTracker(en, t.eyes());
            throw new IllegalArgumentException("the entity " + t.entity() + " is not in this mob's level");
        }
    }

    static final class AdvancementTriggerBridge {   // 어댑터 경계: 다리 서버 쪽은 ChunkInternalsImpl 안에 둔다(허용 목록을 늘리지 않음)

        private AdvancementTriggerBridge() {}

        /** 트리거 이름 → 서버 PlayerAdvancements 부르기. 모르는 이름(플러그인이 등록한 트리거)은 서버에 기준이 없으므로 아무것도 안 한다. */
        static void trigger(Player p, String trigger, AdvancementTriggerArgs a) {
            if (p.advancements() == null) return;
            String t = trigger.indexOf(':') < 0 ? "minecraft:" + trigger : trigger;
            Consumer<PlayerAdvancements> f = switch (t) {
                case "minecraft:location", "minecraft:slept_in_bed", "minecraft:tick", "minecraft:hero_of_the_village", "minecraft:voluntary_exile",
                     "minecraft:avoid_vibration", "minecraft:started_riding" -> adv -> adv.triggerPlayerOnly(t);
                case "minecraft:player_killed_entity", "minecraft:entity_killed_player", "minecraft:kill_mob_near_sculk_catalyst" -> {
                    LootEntity e = entity(a.entity());
                    LootDamageSource d = damage(a);
                    yield adv -> adv.triggerKill(t, e, d);
                }
                case "minecraft:enter_block", "minecraft:slide_down_block" -> {
                    LootBlockState s = state(a.blockState());
                    yield adv -> adv.triggerBlockState(t, s);
                }
                case "minecraft:inventory_changed" -> {
                    List<LootStack> all = stacks(a.items());
                    LootStack changed = stack(a.item());
                    yield adv -> adv.trigger(t, new Criterion.InventoryEvent(all.toArray(LootStack[]::new), changed));
                }
                case "minecraft:recipe_unlocked" -> {
                    ResourceId id = ResourceId.parse(a.id());
                    yield adv -> adv.trigger(t, id);
                }
                case "minecraft:recipe_crafted", "minecraft:crafter_recipe_crafted" -> {
                    var ev = new Criterion.RecipeCraftedEvent(ResourceId.parse(a.id()), stacks(a.items()));
                    yield adv -> adv.trigger(t, ev);
                }
                case "minecraft:player_hurt_entity" -> {
                    LootEntity e = entity(a.entity());
                    LootDamageSource d = damage(a);
                    yield adv -> adv.triggerHurtEntity(e, d, a.dealt(), a.taken(), a.blocked());
                }
                case "minecraft:entity_hurt_player" -> {
                    LootDamageSource d = damage(a);
                    yield adv -> adv.triggerEntityHurtPlayer(d, a.dealt(), a.taken(), a.blocked());
                }
                case "minecraft:enchanted_item" -> {
                    LootStack s = stack(a.item());
                    yield adv -> adv.triggerEnchanted(s, a.value());
                }
                case "minecraft:item_durability_changed" -> {
                    LootStack s = stack(a.item());
                    yield adv -> adv.triggerDurability(s, a.value());
                }
                case "minecraft:filled_bucket", "minecraft:consume_item", "minecraft:using_item", "minecraft:used_totem", "minecraft:shot_crossbow" -> {
                    LootStack s = stack(a.item());
                    yield adv -> adv.triggerItem(t, s);
                }
                case "minecraft:brewed_potion" -> adv -> adv.triggerBrewed(a.id());
                case "minecraft:construct_beacon" -> adv -> adv.triggerConstructBeacon(a.value());
                case "minecraft:used_ender_eye" -> {
                    Double sq = a.distanceSqr();
                    yield adv -> adv.trigger(t, sq);
                }
                case "minecraft:summoned_entity" -> {
                    LootEntity e = entity(a.entity());
                    yield adv -> adv.triggerSummoned(e);
                }
                case "minecraft:tame_animal" -> {
                    LootEntity e = entity(a.entity());
                    yield adv -> adv.triggerTame(e);
                }
                case "minecraft:bred_animals" -> {
                    LootEntity parent = entity(a.entity()), partner = entity(a.entity2()), child = entity(a.entity3());
                    yield adv -> adv.triggerBred(parent, partner, child);
                }
                case "minecraft:cured_zombie_villager" -> {
                    LootEntity zombie = entity(a.entity()), villager = entity(a.entity2());
                    yield adv -> adv.triggerCured(zombie, villager);
                }
                case "minecraft:villager_trade" -> {
                    LootEntity v = entity(a.entity());
                    LootStack s = stack(a.item());
                    yield adv -> adv.triggerTrade(v, s);
                }
                case "minecraft:changed_dimension" -> {
                    String[] dims = {a.id(), a.id2()};
                    yield adv -> adv.trigger(t, dims);
                }
                case "minecraft:placed_block", "minecraft:item_used_on_block", "minecraft:allay_drop_item_on_block" -> {
                    int[] at = a.blockPos();
                    LootBlockState s = state(a.blockState());
                    LootStack tool = a.item() == null ? null : stack(a.item());
                    yield adv -> adv.triggerLocation(t, at[0], at[1], at[2], s, tool);
                }
                case "minecraft:effects_changed" -> {
                    LootEntity src = entity(a.entity());
                    yield adv -> adv.triggerEffectsChanged(src);
                }
                case "minecraft:levitation", "minecraft:nether_travel", "minecraft:fall_from_height", "minecraft:ride_entity_in_lava" -> {
                    // 바닐라는 부르는 순간의 플레이어 위치(player.position())를 끝점으로 본다
                    double[] start = a.position().clone(), now = {p.x(), p.y(), p.z()};
                    yield adv -> adv.triggerMoved(t, start, now, a.value());
                }
                case "minecraft:fishing_rod_hooked" -> {
                    LootStack rod = stack(a.item());
                    // entity 는 낚시찌 — 바닐라처럼 걸린 엔티티가 있으면 그것, 없으면 낚시찌 자신이 문맥 엔티티
                    Rider hook = rider(a.entity());
                    Rider hooked = hook instanceof org.domi.furnace.server.entity.FishingHook fh && fh.hookedIn() instanceof Rider in ? in : hook;
                    LootEntity e = hooked == null ? null : KillCredit.lootOf(hooked);
                    // 바닐라 FishingRodHookedTrigger 의 item 조건: 걸린 것이 아이템 엔티티면 그 아이템도 본다
                    LootStack hookedItem = hooked instanceof org.domi.furnace.server.entity.ItemEntity ie ? ServerCore.lootStackOf(ie.getItem()) : null;
                    List<LootStack> loot = stacks(a.items());
                    yield adv -> adv.triggerFishing(rod, e, hookedItem, loot);
                }
                case "minecraft:channeled_lightning", "minecraft:killed_by_crossbow" -> {
                    List<LootEntity> victims = entities(a.entities());
                    yield adv -> adv.triggerVictims(t, victims);
                }
                case "minecraft:bee_nest_destroyed" -> {
                    LootBlockState s = state(a.blockState());
                    LootStack tool = stack(a.item());
                    yield adv -> adv.triggerBeeNest(s, tool, a.value());
                }
                case "minecraft:target_hit" -> {
                    LootEntity projectile = entity(a.entity());
                    yield adv -> adv.triggerTargetHit(projectile, a.value());
                }
                case "minecraft:player_generates_container_loot" -> adv -> adv.triggerContainerLoot(a.id());
                case "minecraft:thrown_item_picked_up_by_entity", "minecraft:thrown_item_picked_up_by_player", "minecraft:player_interacted_with_entity" -> {
                    LootStack s = stack(a.item());
                    LootEntity e = entity(a.entity());
                    yield adv -> adv.triggerItemEntity(t, s, e);
                }
                case "minecraft:lightning_strike" -> {
                    LootEntity bolt = entity(a.entity());
                    List<LootEntity> bystanders = entities(a.entities());
                    yield adv -> adv.triggerLightning(bolt, bystanders);
                }
                default -> null;
            };
            if (f != null) p.triggerAdvancement(f);
        }

        /**
         * API 엔티티 → 서버 엔티티. 플레이어는 어느 스레드든(값 뜨기는 Paper 처럼 경쟁 읽기 — 서버 KillCredit 과 같다),
         * 다른 엔티티는 이 스레드가 주인이어야 한다(아니면 ThreadOwnershipException).
         */
        private static Rider rider(org.domi.furnace.api.entity.Entity e) {
            if (e == null) return null;
            if (e instanceof PlayerHandle ph) return ph.handle();
            return (Rider) PluginHost.currentInternals().entityNow(e, Object.class);
        }

        private static LootEntity entity(org.domi.furnace.api.entity.Entity e) {
            Rider r = rider(e);
            return r == null ? null : KillCredit.lootOf(r);
        }

        private static List<LootEntity> entities(List<org.domi.furnace.api.entity.Entity> es) {
            List<LootEntity> out = new ArrayList<>();
            if (es != null) for (var e : es) out.add(entity(e));
            return out;
        }

        private static LootStack stack(org.domi.furnace.api.item.ItemStack s) {
            if (s == null || s.isEmpty()) return LootStack.empty();
            return ServerCore.toLootStack(ApiConvert.item(s));
        }

        private static List<LootStack> stacks(List<org.domi.furnace.api.item.ItemStack> ss) {
            List<LootStack> out = new ArrayList<>();
            if (ss != null) for (var s : ss) out.add(stack(s));
            return out;
        }

        private static LootBlockState state(Integer id) { return id == null ? null : ServerCore.lootBlockState(id); }

        /** 피해 원인(종류·원인·직접 가해자). 원인과 직접 가해자가 같은 엔티티면 같은 값(바닐라 is_direct 판정이 같은 객체 비교). 종류가 없으면 null. */
        private static LootDamageSource damage(AdvancementTriggerArgs a) {
            if (a.damageType() == null) return null;
            String key = a.damageType().indexOf(':') < 0 ? "minecraft:" + a.damageType() : a.damageType();
            LootEntity causing = entity(a.damageEntity());
            boolean same = a.damageEntity() != null && a.damageDirect() != null && a.damageEntity().uniqueId().equals(a.damageDirect().uniqueId());
            LootEntity direct = same ? causing : entity(a.damageDirect());
            return new LootDamageSource() {
                public String type() { return key; }
                public boolean is(String tag) { return org.domi.furnace.server.entity.damage.DamageType.keyHasTag(key, tag); }
                public LootEntity entity() { return causing; }
                public LootEntity directEntity() { return direct; }
            };
        }
    }

    // ---- 폭발 결과 다리(NMS Level#explode — 2026-12-20) ----

    @Override
    public String explosionBlockInteraction(org.domi.furnace.api.world.World world, String interaction) {
        handle(world);   // Furnace 월드인지 확인
        var rules = host.core().rulesOf(world.dimension());
        return org.domi.furnace.server.block.ChunkLevel.destroyType(interaction, rules::getBoolean).name();
    }

    @Override
    public ExplosionResult explodeNow(org.domi.furnace.api.world.World world, ExplosionRequest q) {
        int bx = (int) Math.floor(q.x()), bz = (int) Math.floor(q.z());
        RegionLevel lv = ownedLevel(world, bx, bz, "Level#explode");
        if (lv == null) throw new IllegalStateException("Level#explode: the chunk at " + bx + ", " + bz + " is not loaded");
        org.domi.furnace.server.entity.Entity srcEntity = null;
        Player srcPlayer = null;
        if (q.source() != null) {
            Object internal = host.internalsQuiet().entityNow(q.source(), Object.class);
            if (internal instanceof Player p) srcPlayer = p;
            else srcEntity = (org.domi.furnace.server.entity.Entity) internal;
        }
        var e = new org.domi.furnace.server.block.Explosion(lv, srcEntity, q.x(), q.y(), q.z(), q.radius(), q.fire(),
                org.domi.furnace.server.block.Explosion.BlockInteraction.valueOf(q.blockInteraction()))
                .excludeSourceFromDamage(q.excludeSourceFromDamage());
        if (srcPlayer != null) e.withSourcePlayer(srcPlayer);
        if (q.causingSet()) {
            org.domi.furnace.server.entity.Targetable causing = null;
            if (q.causing() != null && host.internalsQuiet().entityNow(q.causing(), Object.class) instanceof org.domi.furnace.server.entity.Targetable t) causing = t;
            e.withCausingExact(causing);
        }
        if (q.damage() != null) {
            var d = q.damage();
            var src = new org.domi.furnace.server.entity.damage.DamageSource(explosionDamageType(d.type()),
                    rider(d.causing(), "Level#explode"), rider(d.direct(), "Level#explode"), d.position());
            int state = d.state() == null ? 0 : ApiConvert.stateId(d.state(), lv.world().blockRegistry());
            Pos block = d.block() == null ? null : new Pos(d.block().x(), d.block().y(), d.block().z());
            Pos statePos = d.statePos() == null ? null : new Pos(d.statePos().x(), d.statePos().y(), d.statePos().z());
            var damager = d.customDamager() == null ? null : host.internalsQuiet().entityNow(d.customDamager(), Object.class) instanceof org.domi.furnace.server.entity.Entity en ? en : null;
            // DamageCommand.hurt 처럼 직접 엔티티·명시 위치도 피해 이벤트에 싣는다(생물이 아닌 대상은 hurt 가 받지 못한다)
            e.withDamageSource(src, new org.domi.furnace.server.entity.damage.DamageContext.Extras(block, state == 0 ? null : statePos, state, damager,
                    src.direct(), d.flags(), false, d.position()));
        } else {
            switch (q.damageType()) {
                case "minecraft:explosion", "minecraft:player_explosion" -> { }
                case "minecraft:bad_respawn_point" -> e.badRespawnPoint(null, 0.0F);
                default -> throw new IllegalArgumentException("Level#explode: explosion damage type " + q.damageType());
            }
        }
        var calc = q.calculator() == null ? null : explosionCalculator(q.calculator());
        if (q.sendPackets() && q.smallParticle() != null) {   // 1.20.1 explode 는 입자·소리를 받지 않는다(null) — 서버 기본
            var blocks = lv.world().blockRegistry();
            var items = lv.world().itemRegistry();
            var small = ApiEffects.particleOf(q.smallParticle(), blocks, items);
            var large = ApiEffects.particleOf(q.largeParticle(), blocks, items);
            var snd = q.sound();
            if (!snd.direct() && org.domi.furnace.server.item.ItemContext.id("minecraft:sound_event", snd.name()) == null) {
                throw new IllegalArgumentException("Level#explode: unregistered sound event " + snd.name());
            }
            e.withCalculator(calc, small, large, snd.name(), snd.direct(), snd.fixedRange());
        } else {
            if (calc != null) e.withCalculator(calc);
            if (!q.sendPackets()) e.levelExplodeOnly();
        }
        e.explode();
        e.finalizeExplosion(false);
        List<BlockPos> toBlow = new ArrayList<>(e.toBlow().size());
        for (Pos p : e.toBlow()) toBlow.add(new BlockPos(p.x(), p.y(), p.z()));
        var hit = new java.util.LinkedHashMap<org.domi.furnace.api.entity.Player, double[]>();
        e.hitPlayers().forEach((p, v) -> hit.put(host.player(p), v.clone()));
        return new ExplosionResult(e.wasCanceled(), toBlow, hit);
    }

    /** 피해 종류 이름 → 서버 피해 종류(모르는 이름이면 바닐라 레지스트리처럼 실패). */
    private static org.domi.furnace.server.entity.damage.DamageType explosionDamageType(String key) {
        var t = org.domi.furnace.server.entity.damage.DamageType.find(key);
        if (t == null) throw new IllegalArgumentException("Level#explode: unknown damage type " + key);
        return t;
    }

    /** 플러그인 계산기 되부르기 → 서버 계산기(바닐라 계산기 몸통을 그대로 — 덮지 않은 것은 바닐라 기본). */
    private org.domi.furnace.server.block.Explosion.Calculator explosionCalculator(ExplosionCalculator c) {
        int o = c.overrides();
        return new org.domi.furnace.server.block.Explosion.Calculator() {
            @Override public boolean full() { return true; }

            @Override
            public float resistanceAt(Pos pos, int state, int fluid) {
                if ((o & ExplosionCalculator.RESISTANCE) == 0) return org.domi.furnace.server.block.Explosion.baseResistance(state, fluid);
                Float r = c.blockResistance(pos.x(), pos.y(), pos.z());
                return r == null ? Float.NaN : r;
            }

            @Override
            public boolean shouldBlockExplode(Pos pos, int state, float power) {
                return (o & ExplosionCalculator.BLOCK_EXPLODE) == 0 || c.shouldBlockExplode(pos.x(), pos.y(), pos.z(), power);
            }

            @Override
            public boolean shouldDamageTarget(Object target) {
                return (o & ExplosionCalculator.DAMAGE_ENTITY) == 0 || c.shouldDamageEntity(explosionTarget(target));
            }

            @Override
            public float knockbackMultiplier(Object target) {
                return (o & ExplosionCalculator.KNOCKBACK) == 0 ? 1.0F : c.knockbackMultiplier(explosionTarget(target));
            }

            @Override
            public float damageAmount(Object target, int part, float vanilla) {
                return (o & ExplosionCalculator.DAMAGE_AMOUNT) == 0 ? vanilla : c.entityDamageAmount(explosionTarget(target), part);
            }
        };
    }

    private org.domi.furnace.api.entity.Entity explosionTarget(Object target) {
        return target instanceof Player p ? host.player(p) : EntityHandle.of(host, (org.domi.furnace.server.entity.Entity) target);
    }

    // ------------------------------------------------------------------ 발사기 동작(호환 계층 DISPENSER_REGISTRY 다리)

    @Override
    public void registerDispense(String itemKey, DispenseHook hook) {
        org.domi.furnace.server.block.dispenser.DispenseBehaviors.registerPlugin(itemKey, (source, stack) -> {
            WorldHandle h = host.worldHandle(source.level().dimension());
            var pos = source.pos();
            var items = h.handle().itemRegistry();
            var out = hook.dispense(h, new BlockPos(pos.x(), pos.y(), pos.z()), source.slot(), ApiConvert.item(stack, items));
            return out == null ? stack : ApiConvert.item(out, items);
        });
    }

    @Override
    public void unregisterDispense(String itemKey) { org.domi.furnace.server.block.dispenser.DispenseBehaviors.unregisterPlugin(itemKey); }

    @Override
    public org.domi.furnace.api.item.ItemStack dispenseNow(org.domi.furnace.api.world.World world, BlockPos pos, int slot, org.domi.furnace.api.item.ItemStack stack) {
        Region r = ownedLoaded(world, pos.x() >> 4, pos.z() >> 4, "DispenseItemBehavior#dispense");
        if (r == null) throw new IllegalStateException("chunk not loaded: " + pos);
        var level = r.level();
        Pos p = new Pos(pos.x(), pos.y(), pos.z());
        if (!(level.getBlockEntity(p) instanceof org.domi.furnace.server.block.entity.DispenserBlockEntity be)) throw new UnsupportedOperationException("not a dispenser: " + pos);
        var items = handle(world).handle().itemRegistry();
        var in = ApiConvert.item(stack, items);
        int s = slot;
        if (s < 0) for (int i = 0; i < be.items.length; i++) if (be.items[i].equals(in)) { s = i; break; }
        var source = new org.domi.furnace.server.block.dispenser.BlockSource(level, p, level.getBlockState(p), be, s);
        var out = org.domi.furnace.server.block.dispenser.DispenseBehaviors.get(in).dispense(source, in);
        return ApiConvert.item(out, items);
    }
}
