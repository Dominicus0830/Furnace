// region 하나의 블록 레벨: 그 region 구역의 로드된 청크만 다룬다. 다른 region 의 칸은 로드되지 않은 것으로 본다(합쳐지기 전 1~2틱만 생길 수 있다).
// 블록 변경 방송은 청크 구독(전달 전이면 청크 뒤로 보류)을 따르고, 블록 요청 ack 는 틱 끝 방송 뒤에 보낸다(바닐라 순서).
package org.domi.furnace.server.world;

import org.domi.furnace.server.i18n.Lang;
import java.util.LinkedHashMap;
import java.util.Map;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.LevelServices;
import org.domi.furnace.server.block.RandomSeeds;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.play.BlockChangedAck;

public final class RegionLevel extends ChunkLevel {

    private final Region region;
    private final World world;
    private final int chest, trappedChest;
    /** 이번 틱에 ack 할 플레이어 → 가장 큰 sequence(바닐라 ackBlockChangesUpTo). */
    private final Map<Player, Integer> pendingAcks = new LinkedHashMap<>();
    // 같은 청크 연속 조회를 싸게(퇴출·주인 변경 때 비운다)
    // 1024칸 직접 사상 캐시 — 충돌·경로·스폰이 이웃 청크를 번갈아 읽으므로 한 칸짜리로는 해시 맵(소유 확인 + 로드 맵)을 두 번씩 타게 된다.
    // 좀비의 마을 거리(sectionsToVillage)는 13×13 청크를 훑으므로 64칸·약한 해시로는 거의 다 빗나갔다(perf-entity-2026-11-06).
    // 한 변 2^cacheBits 청크 안에서는 칸이 겹치지 않는다. 틱하는 청크가 많은 region(플레이어 수십 명)은 64×64 로 키운다 — 1024칸으로는
    // 청크 3천여 개를 차례로 훑을 때 서로 밀어내 거의 다 빗나갔다.
    // 흩어진 플레이어 60명이면 틱하는 청크가 1만 개 안팎이라 128×128 로 한 번 더 키운다.
    private static final int SMALL_BITS = 5, LARGE_BITS = 6, LARGE_FROM = 512, HUGE_BITS = 7, HUGE_FROM = 2048;
    private int cacheBits = SMALL_BITS;
    private int[] cacheX = new int[1 << 2 * SMALL_BITS], cacheZ = new int[1 << 2 * SMALL_BITS];
    private ChunkColumn[] cacheCol = new ChunkColumn[1 << 2 * SMALL_BITS];
    /** 마지막으로 비운 뒤 채운 칸 번호(겹칠 수 있다)와 그 횟수 — 횟수가 배열보다 크면 번호를 다 적지 못한 것이다. */
    private final int[] cacheSlots = new int[32];
    private int cacheFilled;

    RegionLevel(Region region, World world) {
        super(world.levelServices().maxChainedNeighborUpdates(), RandomSeeds.world(world.dimension(), world.levelName()));
        this.region = region;
        this.world = world;
        this.minY = world.dimensionType().minY();
        this.maxY = world.dimensionType().maxY();
        this.voidAir = blocks.defaultState("minecraft:void_air");
        this.chest = blocks.block("minecraft:chest");
        this.trappedChest = blocks.block("minecraft:trapped_chest");
        poiManager().watch((pos, record) -> {
            var d = debug();
            if (d != null) d.poiChanged(pos, record, true);
        });
    }

    @Override
    public org.domi.furnace.server.world.raid.RaidStore raidStore() { return world.raidStore(); }

    @Override
    public org.domi.furnace.server.light.VirtualLights virtualLights() { return world.virtualLights(); }

    @Override
    public boolean isOwnerThread() { return region.isOwnerThread(); }

    /** 엔티티 틱 청크(바닐라 canPositionTick): 이 region 이 가진 로드된 청크이고 서버 시야 거리·엔티티 틱 티켓 안(Region.naturalSpawningAllowed)이며 둘레 2 청크가 올라와 그 단계에 올랐다. */
    @Override
    public boolean isNaturalSpawningAllowed(int chunkX, int chunkZ) {
        return chunk(chunkX, chunkZ) != null && region.naturalSpawningAllowed(chunkX, chunkZ) && region.readyLevel(chunkX, chunkZ) >= 3;
    }

    /** 조회 캐시 칸: 2^bits 정사각형 안의 자리에 정사각형 번호를 섞은 값을 XOR 한다(정사각형 안에서는 겹치지 않는다). */
    static int cacheSlot(int chunkX, int chunkZ, int bits) {
        int m = (1 << bits) - 1;
        return ((chunkX & m) << bits | chunkZ & m) ^ ((chunkX >> bits) * 0x9E3779B9 + (chunkZ >> bits)) * 0x85EBCA6B >>> 32 - 2 * bits;
    }

    @Override
    protected ChunkColumn chunk(int chunkX, int chunkZ) {
        int i = cacheSlot(chunkX, chunkZ, cacheBits);
        ChunkColumn hit = cacheCol[i];
        if (hit != null && cacheX[i] == chunkX && cacheZ[i] == chunkZ) {
            assert region.ownedChunk(chunkX, chunkZ) == hit : "청크 조회 캐시가 낡았다: " + chunkX + "," + chunkZ;
            return hit;
        }
        ChunkColumn c = region.ownedChunk(chunkX, chunkZ);
        if (c != null) {
            cacheX[i] = chunkX;
            cacheZ[i] = chunkZ;
            cacheCol[i] = c;
            if (cacheFilled < cacheSlots.length) cacheSlots[cacheFilled] = i;
            cacheFilled++;
        }
        return c;
    }

    @Override
    protected AntiXray antiXray() { return world.antiXray(); }

    /**
     * 엑스레이 막기: 청크가 올라왔다(또는 통째로 바뀌었다 — all). 이 청크를 없는 것으로 보고 막힌 셈 쳐 보낸 이웃 청크들의 맞닿은 칸 가운데
     * 실제로는 뚫려 있는 칸을 다시 보낸다.
     */
    void antiXrayChunkArrived(int cx, int cz, boolean all) {
        if (world.antiXray() == null) return;
        for (int d = 0; d < 4; d++) {
            int nx = cx + AntiXray.DX[d], nz = cz + AntiXray.DZ[d], side = d ^ 1;
            if (world.loadedChunk(nx, nz) == null) continue;
            if (chunk(nx, nz) != null) antiXrayEdge(nx, nz, side, all);
            else world.submitAtChunk(new ChunkPos(nx, nz), r -> { r.level().antiXrayEdge(nx, nz, side, all); return null; });   // 합쳐지기를 기다리는 region
        }
    }

    /** (cx, cz) 의 side 쪽 맨 바깥 겹에서 가릴 블록이면서 이웃 칸이 뚫린 것을 다시 보낸다. 이웃을 읽을 수 없으면 뚫린 것으로 본다. */
    private void antiXrayEdge(int cx, int cz, int side, boolean all) {
        AntiXray x = world.antiXray();
        ChunkColumn c = chunk(cx, cz);
        AntiXrayColumn a = c == null ? null : c.antiXray();
        if (x == null || a == null || !all && (a.assumed & 1 << side) == 0) return;   // 가려 보낸 적이 없다
        a.assumed &= ~(1 << side);
        ChunkColumn n = chunk(cx + AntiXray.DX[side], cz + AntiXray.DZ[side]);
        long[] open = n == null ? AntiXray.FACE_OPEN : n.antiXrayOrCreate().face(x, n, side ^ 1);
        int top = x.topSection(c.minY(), c.sectionCount());
        for (int si = 0; si <= top; si++) {
            ChunkSection s = c.sectionForRead(si);
            if (!x.mayHide(s)) continue;
            for (int i = 0; i < 256; i++) {
                if (open != AntiXray.FACE_OPEN && (open[si * 4 + (i >> 6)] >>> (i & 63) & 1L) != 0) continue;
                int k = i & 15, lx = side == AntiXray.WEST ? 0 : side == AntiXray.EAST ? 15 : k, lz = side == AntiXray.NORTH ? 0 : side == AntiXray.SOUTH ? 15 : k;
                if (x.hides(s.blockAt(i >> 4 << 8 | lz << 4 | lx))) markChanged(new org.domi.furnace.server.block.Pos((cx << 4) + lx, c.minY() + (si << 4) + (i >> 4), (cz << 4) + lz));
            }
        }
    }

    /** 그 청크가 이 region 에 올라와 있는가(칸 조회 캐시를 쓴다 — 소유 스레드 전용). */
    public boolean hasChunk(int chunkX, int chunkZ) { return chunk(chunkX, chunkZ) != null; }

    /** {@link #hasChunk} 의 컬럼(없거나 다른 region 것이면 null). */
    public ChunkColumn ownedColumn(int chunkX, int chunkZ) { return chunk(chunkX, chunkZ); }

    @Override
    public int getBlockState(int x, int y, int z) {
        ChunkColumn c = y < minY || y >= maxY ? null : chunk(x >> 4, z >> 4);
        return c == null ? voidAir : c.getBlock(x & 15, y, z & 15);
    }

    /** 청크를 한 번만 찾는다(기본 구현은 있는지 묻고 읽느라 두 번 찾는다). */
    @Override
    public int getBlockStateIfLoaded(Pos pos) {
        int y = pos.y();
        if (y < minY || y >= maxY) return voidAir;
        ChunkColumn c = chunk(pos.x() >> 4, pos.z() >> 4);
        return c == null ? -1 : c.getBlock(pos.x() & 15, y, pos.z() & 15);
    }

    /** Region 이 쓰는 같은 조회(캐시 경유) — 이 region 소유 로드 청크, 아니면 null. */
    ChunkColumn chunkCached(int chunkX, int chunkZ) { return chunk(chunkX, chunkZ); }

    /** 주인이 바뀌었을 수 있으면 조회 캐시를 비운다. */
    void chunkUnloaded() { clearChunkCache(); }

    /** 이 청크가 내려가거나 다른 객체로 바뀌었다 — 조회 캐시에서 그 칸만 비운다(다른 청크의 주인은 그대로다). */
    void chunkUnloaded(int chunkX, int chunkZ) { cacheCol[cacheSlot(chunkX, chunkZ, cacheBits)] = null; }

    /** 채운 칸만 비운다(많이 채웠으면 통째로) — 명령 하나마다 비워지므로(Region.runIdleTask) 1024칸을 매번 쓸면 setblock 한 줄 값의 17% 였다. */
    private void clearChunkCache() {
        if (cacheFilled > cacheSlots.length) java.util.Arrays.fill(cacheCol, null);
        else for (int i = 0; i < cacheFilled; i++) cacheCol[cacheSlots[i]] = null;
        cacheFilled = 0;
    }

    @Override
    protected void markDirty(int chunkX, int chunkZ) {
        ChunkPos cp = lastDirty;   // 깔때기 수천 개가 같은 청크를 거듭 표시한다 — 좌표 객체를 다시 쓴다
        if (cp.x() != chunkX || cp.z() != chunkZ) lastDirty = cp = new ChunkPos(chunkX, chunkZ);
        region.markChunkDirty(cp);
    }

    private ChunkPos lastDirty = new ChunkPos(0, 0);

    @Override
    protected void saveSoon(int chunkX, int chunkZ) {
        ChunkPos cp = lastDirty;
        region.saveSoon(cp.x() == chunkX && cp.z() == chunkZ ? cp : new ChunkPos(chunkX, chunkZ));
    }

    @Override
    protected LightStaleChunks lightStale() { return world.lightStale(); }

    @Override
    protected void broadcastToChunk(int chunkX, int chunkZ, Packet packet) { world.broadcastBlockUpdate(new ChunkPos(chunkX, chunkZ), packet); }

    @Override
    protected void broadcastLightToChunk(int chunkX, int chunkZ, Packet packet) { world.broadcastLightUpdate(new ChunkPos(chunkX, chunkZ), packet); }

    @Override
    protected void broadcastFullLightToChunk(int chunkX, int chunkZ, Packet packet) { world.broadcastFullLightUpdate(new ChunkPos(chunkX, chunkZ), packet); }

    @Override
    protected org.domi.furnace.server.light.LevelLight.Hold relightHold() { return world.relight().hold; }

    @Override
    protected LevelServices services() { return world.levelServices(); }

    @Override
    public DimensionType dimensionType() { return world.dimensionType(); }

    // 월드의 차원 타입은 만들 때 정해지고 바뀌지 않는다 — 블록 읽기마다 world → 타입 → 값을 따라가지 않도록 높이 범위를 들고 있는다(X1).
    private final int minY, maxY;
    private final int voidAir;

    @Override public int minBuildHeight() { return minY; }

    @Override public int maxBuildHeight() { return maxY; }

    @Override
    protected org.domi.furnace.server.world.gen.feature.BiomeFeatureData featureData() {
        var gen = org.domi.furnace.server.world.gen.NoiseWorldSource.of(world.worldSource());
        if (gen != null && gen.featurePlacer() != null) return gen.featurePlacer().biomeData();
        return super.featureData();
    }

    @Override
    protected long featureSeed() {
        var gen = org.domi.furnace.server.world.gen.NoiseWorldSource.of(world.worldSource());
        return gen != null ? gen.seed() : 0L;
    }

    /** 이 레벨의 월드. */
    public World world() { return world; }

    @Override
    public org.domi.furnace.server.world.waypoint.Waypoints waypoints() { return world.waypoints(); }

    /** 틱 범위 밖 청크에서 한 틱에 흘릴 후처리 유체 칸 수 — 넓은 시야로 새 땅이 한꺼번에 올라와도 틱이 밀리지 않게 나눈다. */
    private static final int FAR_POST_FLUIDS = 8192;

    /** 틱 받는 청크는 바로, 시야 안의 나머지는 {@link #FAR_POST_FLUIDS} 칸씩 — 시뮬레이션 거리까지 미루면 칸마다 예약 객체가 남아 메모리를 쓴다. */
    @Override
    protected java.util.function.LongPredicate postProcessRange(java.util.function.LongPredicate chunkTicking) {
        int[] left = {FAR_POST_FLUIDS};
        return k -> {
            if (chunkTicking.test(k)) return true;
            if (left[0] <= 0 || !region.postProcessing(k)) return false;
            left[0] -= postFluidCount(k);
            return true;
        };
    }

    /** 이 레벨을 가진 region. */
    Region region() { return region; }

    private RegionDebug debug;

    /** 서버 없이 쓰는 레벨·구독자가 없는 서버면 null. */
    RegionDebug debug() {
        if (debug == null) {
            var subs = services().debugSubscribers();
            if (subs != null) debug = new RegionDebug(region.world(), this, subs);
        }
        return debug;
    }

    @Override
    public boolean debugWants(org.domi.furnace.server.debug.DebugKind kind) {
        var d = debug();
        return d != null && d.subscribers().wants(kind);
    }

    @Override
    public void debugBlockValue(Pos pos, org.domi.furnace.server.debug.DebugKind kind, org.domi.furnace.server.debug.DebugValues.Value value) {
        var d = debug();
        if (d != null) d.blockValue(pos, kind, value);
    }

    @Override
    public void debugEntityValue(org.domi.furnace.server.entity.Entity e, org.domi.furnace.server.debug.DebugKind kind,
                                 org.domi.furnace.server.debug.DebugValues.Value value) {
        var d = debug();
        if (d != null) d.entityValue(e, kind, value);
    }

    @Override
    public void debugEvent(Pos pos, org.domi.furnace.server.debug.DebugKind kind, org.domi.furnace.server.debug.DebugValues.Value value) {
        var d = debug();
        if (d != null) d.event(pos, kind, value);
    }

    @Override
    public void debugPoiChanged(Pos pos) {
        var d = debug();
        if (d == null || d.subscribers().enabled() == 0) return;
        var record = poiManager().record(pos);
        if (record != null) d.poiChanged(pos, record, false);
    }

    /**
     * 그 칸의 소유 region 스레드에서 실행: 지금이 이 region 스레드이고 칸의 청크를 이 region 이 가졌으면 바로, 아니면 소유 region 큐로
     * (주인이 없으면 region 을 만들지 않고 버린다). 전역 스레드의 명령 결과가 블록·엔티티 상태를 바꿀 때 쓴다.
     */
    @Override
    public void runOnOwner(Pos pos, java.util.function.Consumer<org.domi.furnace.server.block.BlockLevel> task) {
        ChunkPos cp = new ChunkPos(pos.x() >> 4, pos.z() >> 4);
        if (region.isOwnerThread() && chunk(cp.x(), cp.z()) != null) {
            task.accept(this);
            return;
        }
        world.submitAtOwnedChunk(cp, r -> {
            try {
                task.accept(r.level());
            } catch (RuntimeException e) {
                org.slf4j.LoggerFactory.getLogger(RegionLevel.class).error(Lang.t("cmdblock.task-failed", pos), e);
            }
            return null;
        });
    }

    @Override
    public void runAtEntityOwner(double x, double z, java.util.function.Consumer<org.domi.furnace.server.block.ChunkLevel> task) {
        world.runAt(x, z, region -> {
            var lvl = region.level();
            if (lvl != null) task.accept(lvl);
        });
    }

    @Override
    public boolean awaitCommand(java.util.function.BooleanSupplier done) { return region.awaitUrgent(done); }

    @Override
    public void updateSleepingPlayerList() { world.updateSleepingPlayerList(); }

    @Override
    public void afterDimensionTransition(org.domi.furnace.server.entity.TeleportTransition t) {
        if (t.ticketPos() != null) world.placePortalTicket(t.ticketPos().x(), t.ticketPos().z());
    }

    @Override
    public void resetEmptyTime() { world.resetEmptyTime(); }

    // ------------------------------------------------------------------ 엔티티

    @Override
    protected void indexEntity(org.domi.furnace.server.entity.Entity e, boolean add) {
        if (add) {
            world.entityIndex().put(e.id(), e);
            world.entityUuidIndex().put(e.uuid(), e);
        } else {
            world.entityIndex().remove(e.id(), e);
            world.entityUuidIndex().remove(e.uuid(), e);
        }
    }

    @Override
    protected boolean claimUuid(org.domi.furnace.server.entity.Entity e, boolean adopting) {
        var index = world.entityUuidIndex();
        while (true) {
            var prev = index.putIfAbsent(e.uuid(), e);
            if (prev == null) return true;
            if (prev == e) return adopting;   // 넘어오는 중인 같은 객체만 통과 — 새로 넣는 객체가 이미 색인에 있으면 어딘가에 살아 있다(바닐라 knownUuids)
            // 지워진 엔티티가 남긴 칸은 갈아 끼운다(경쟁에 졌으면 다시 본다)
            if (!prev.isRemoved()) return false;
            if (index.replace(e.uuid(), prev, e)) return true;
        }
    }

    @Override
    protected boolean uuidTakenElsewhere(org.domi.furnace.server.entity.Entity e) {
        var prev = world.entityUuidIndex().get(e.uuid());
        return prev != null && !prev.isRemoved();   // 새로 넣는 쪽: 같은 객체가 이미 색인에 있어도 중복(claimUuid(e,false) 와 같은 기준)
    }

    @Override
    public int nextEntityId() {
        int forced = takeForcedEntityId(1);
        return forced != 0 ? forced : world.entityIds().next();
    }

    @Override
    public int nextEntityIds(int count) {
        int forced = takeForcedEntityId(count);
        return forced != 0 ? forced : world.entityIds().reserve(count);
    }

    @Override
    protected Iterable<Player> trackingPlayers() { return region.players().values(); }

    @Override
    protected int viewDistanceFor(Player p) { return Math.clamp(p.viewDistance(), 2, world.ticketView(p)); }

    @Override
    protected int simulationDistance() { return world.simulationDistance(); }

    @Override
    protected boolean chunkTrackedBy(Player p, int chunkX, int chunkZ) { return world.chunkReady(new ChunkPos(chunkX, chunkZ), p); }

    @Override
    protected void appendEntitiesToDisk(int cx, int cz, java.util.List<org.domi.furnace.server.net.io.nbt.NbtCompound> tags) {
        world.appendEntitiesAsync(cx, cz, tags);
    }

    @Override
    protected void createBlockEntity(ChunkColumn col, Pos p, int state) {
        // 상자는 아직 자기 틀(ChestBlockEntity)로 — 나머지는 블록의 newBlockEntity
        if (blocks.blockOf(state) == chest || blocks.blockOf(state) == trappedChest) {
            if (col.chestAt(p.x(), p.y(), p.z()) == null) {
                col.putChest(ChestBlockEntity.empty(blocks.blockOf(state) == chest ? "minecraft:chest" : "minecraft:trapped_chest", p.x(), p.y(), p.z()));
            }
            return;
        }
        super.createBlockEntity(col, p, state);
    }

    @Override
    protected void removeBlockEntity(ChunkColumn col, Pos p) {
        ChestBlockEntity chest = col.chestAt(p.x(), p.y(), p.z());
        boolean hive = col.blockEntityAt(p.x(), p.y(), p.z()) instanceof org.domi.furnace.server.block.entity.BeehiveBlockEntity;
        super.removeBlockEntity(col, p);   // 바닐라 LevelChunk.removeBlockEntity: 게임 이벤트 리스너도 뗀다(스컬크 감지기 등)
        if (hive) debugBlockValue(p, org.domi.furnace.server.debug.DebugKind.BEE_HIVES, null);   // dropBlockEntity
        if (chest != null) chest.setRemoved();   // 다른 region 의 플레이어가 연 메뉴도 stillValid 에서 걸러진다
        region.closeChestScreens(p.x(), p.y(), p.z());
    }

    /** 이 칸 용기를 열어 둔 플레이어 수 — 이 region 소속 플레이어 중 그 용기의 창을 가졌고 몸이 칸 상자 ± radius 안에 걸치는 사람. */
    @Override
    public int countContainerOpeners(Pos pos, double radius, Object container, java.util.function.DoubleConsumer ranges) {
        int n = 0;
        double x0 = pos.x() - radius, x1 = pos.x() + 1 + radius, y0 = pos.y() - radius, y1 = pos.y() + 1 + radius,
                z0 = pos.z() - radius, z1 = pos.z() + 1 + radius;
        for (var pl : region.playersView()) {
            if (!(pl.containerMenu() instanceof org.domi.furnace.server.menu.ContainerBackedMenu m) || !owns(m.container(), container)) continue;
            if (pl.isSpectator() || !pl.boundingBox().intersects(x0, y0, z0, x1, y1, z1)) continue;
            ranges.accept(pl.blockInteractionRange());
            n++;
        }
        return n;
    }

    private static boolean owns(org.domi.furnace.server.menu.Container c, Object be) {
        if (c instanceof OpenableContainer b) return b.opener() == be;
        return c instanceof org.domi.furnace.server.menu.CompoundContainer cc && (owns(cc.first(), be) || owns(cc.second(), be));
    }

    // ------------------------------------------------------------------ 합치기·나누기

    @Override
    protected boolean hasPlayer(Player p) { return region.ownsPlayer(p); }

    void absorbFrom(RegionLevel o) {
        absorb(o);
        for (var e : o.pendingAcks.entrySet()) pendingAcks.merge(e.getKey(), e.getValue(), Math::max);
        o.pendingAcks.clear();
        clearChunkCache();
    }

    void splitInto(RegionLevel target, ChunkFilter inTarget) {
        splitTo(target, inTarget);
        for (var it = pendingAcks.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            ChunkPos c = e.getKey().chunkPos();
            if (inTarget.test(c.x(), c.z())) {
                target.pendingAcks.merge(e.getKey(), e.getValue(), Math::max);
                it.remove();
            }
        }
        clearChunkCache();
    }

    // ------------------------------------------------------------------ ack

    /** 블록 요청의 sequence 를 받아 둔다 — 이번 틱 방송 뒤에 한 번(가장 큰 값). 음수는 호출 쪽에서 거른다. */
    public void ackBlockChangesUpTo(Player p, int sequence) { pendingAcks.merge(p, sequence, Math::max); }

    boolean hasPendingAcks() { return !pendingAcks.isEmpty(); }

    void flushAcks() {
        if (pendingAcks.isEmpty()) return;
        for (var e : pendingAcks.entrySet()) e.getKey().send(new BlockChangedAck(e.getValue()));
        pendingAcks.clear();
    }

    /**
     * 레벨 틱(바닐라 ServerLevel.tick 의 블록 부분): 예약 틱 → 청크 틱(무작위 틱·날씨 — 섞은 순서로) → 변경 방송 → 블록 이벤트.
     * tickingChunks 는 무작위 틱을 받을 청크 키(Regionizer.chunkKey).
     */
    /**
     * ServerLevel.tickCustomSpawners. 바닐라 MinecraftServer.createLevels 는 특수 스포너 다섯(팬텀 → 순찰 → 고양이 → 포위 → 상인,
     * 이 순서로 돈다)을 오버월드에만 주고 다른 차원에는 빈 목록을 준다 — 네더·엔드에서는 아무것도 돌지 않고 레벨 난수도 쓰지 않는다.
     * 다섯 모두 차원에 하나만 두고 전역 틱이 돌린다(DimensionSpawners) — 여기서는 포위를 정할 플레이어 후보만 알린다.
     */
    void tickCustomSpawners(java.util.List<Player> here) {
        var dim = world.dimensionSpawners();   // 오버월드가 아니면 null
        if (dim != null) dim.report(this, here);
    }

    /** 엔티티 활성 범위(설정이 켜져 있을 때만 일한다): 이 region 의 플레이어 둘레(Folia 처럼 region 단위). */
    private void activateRange(Iterable<Player> regionPlayers) {
        if (!game().activation().enabled()) {
            activation().off();
            return;
        }
        activateEntities(regionPlayers);   // 순서는 상관없다(표시만 한다)
    }

    /**
     * @param spawnCount 앞쪽 몇 청크가 자연 스폰 대상(플레이어 근처)인가. 나머지(count 까지)는 /forceload 청크라 무작위 틱만 받는다.
     * @param capChunkCount 전역 상한의 청크 수(바닐라 getNaturalSpawnChunkCount — Region.naturalSpawnChunkCount)
     * @param randomTicking 그 청크(키 Regionizer.chunkKey)가 무작위 틱을 받는가(바닐라 shouldTickBlocksAt)
     * @param blockTicking 청크(키 x << 32 | z)가 블록 틱을 받는가 — 바닐라 블록 틱 범위(TickingTracker 레벨 ≤ 32)이면서 청크가 BLOCK_TICKING
     *                     단계이고 엔티티가 불러와졌다. 예약 틱·블록 엔티티가 이 판정을 따른다.
     * @param blockEventTicking 청크가 블록 이벤트를 처리하는가 — 바닐라 shouldTickBlocksAt(TickingTracker 레벨 ≤ 32 만, 청크 단계·엔티티 로드는 보지 않는다).
     * @param entitySectionTicking 그 청크의 엔티티 섹션이 ENTITY_TICKING(시야 거리)인가 — 엔티티 버리기·사라짐 검사
     * @param entityTicking 그 청크의 엔티티가 tick 을 받는가(inEntityTickingRange — 시뮬레이션 거리) — 엔티티 tick·추적
     * @param regionPlayers 이 region 의 플레이어(inRegion 을 만족하는 것과 같다) — 엔티티 활성 범위
     * @param zones 플러그인 틱 구역(없으면 null): 얼린 구역은 예약 틱·블록 엔티티·엔티티가 /tick freeze 처럼 멈추고(청크 틱은 Region 이 이미 뺐다),
     *              무작위 틱 속도는 구역 값을 쓴다
     */
    void tickBlocks(long[] tickingChunks, int count, int spawnCount, int capChunkCount, java.util.function.LongPredicate randomTicking,
                    java.util.function.LongPredicate blockTicking, java.util.function.LongPredicate blockEventTicking,
                    java.util.function.LongPredicate entitySectionTicking,
                    java.util.function.LongPredicate entityTicking, java.util.function.Predicate<Player> inRegion, Iterable<Player> regionPlayers, boolean frozen,
                    TickZoneSet zones) {
        int owned = region.presentChunkCount();   // 틱하는 청크만 세면 모자란다 — 엔티티·예약 틱은 시야 안 청크를 모두 훑는다
        int bits = owned >= HUGE_FROM ? HUGE_BITS : owned >= LARGE_FROM ? LARGE_BITS : SMALL_BITS;
        if (bits > cacheBits) {
            cacheBits = bits;
            cacheX = new int[1 << 2 * bits];
            cacheZ = new int[1 << 2 * bits];
            cacheCol = new ChunkColumn[1 << 2 * bits];
            cacheFilled = 0;
        }   // 캐시는 틱을 넘겨 쓴다 — 합치기(absorbFrom)·나누기(splitInto)·빌림·청크 내리기가 저마다 비운다
        java.util.function.LongPredicate zoneFrozen = null;
        if (zones != null && zones.anyFrozen()) {   // 얼린 구역의 청크는 블록 틱 범위 밖처럼 — 예약은 남아 있다가 풀리면 돈다
            zoneFrozen = zones::frozenAt;
            java.util.function.LongPredicate inRange = blockTicking, frozenZone = zoneFrozen;
            blockTicking = k -> inRange.test(k) && !frozenZone.test(k);
        }
        java.util.function.LongPredicate blockTickingZ = blockTicking;
        // 예약 틱(·아래 블록 이벤트): 이 region 이 갖지 않은(내려간) 청크의 것은 예전처럼 그대로 돌려 버린다(블록이 달라 아무 일도 없다) — 남겨 두면 쌓이기만 한다.
        java.util.function.LongPredicate runHere = k -> chunk((int) (k >> 32), (int) k) == null || blockTickingZ.test(k);
        if (!frozen) {   // /tick freeze: 예약 틱·습격·청크 틱·스폰은 멈춘다(count 도 0 으로 온다)
            // 틱 구역은 틱마다 얼고 풀릴 수 있어 세대로 견주지 못한다
            runScheduledTicks(runHere, zones == null ? region.rangeEpoch() : org.domi.furnace.server.block.BlockTicks.NO_EPOCH);
            raids().tick();   // 바닐라 ServerLevel.tick: 예약 틱 → 습격 → 청크(스폰·무작위 틱)
        }
        if (count > 0) {
            shuffle(tickingChunks, spawnCount);
            int speed = gameRuleInt("randomTickSpeed");
            // ServerChunkCache.tickChunks: 몹 수를 세고, 청크마다 자연 스폰(doMobSpawning)한 뒤 무작위 틱
            boolean spawnMonsters = spawnMonstersAllowed() && difficulty() != 0, spawnAnimals = spawnAnimalsAllowed();
            org.domi.furnace.server.entity.spawn.NaturalSpawner.SpawnState spawnState = null;
            if (spawnCount > 0 && gameRule("doMobSpawning") && (spawnMonsters || spawnAnimals)) {
                spawnState = org.domi.furnace.server.entity.spawn.NaturalSpawner.createState(capChunkCount, entities().tickSnapshot(), this, world.spawnPolicy());
            }
            boolean spawnPassives = gameTime() % 400L == 0L;
            java.util.List<org.domi.furnace.server.entity.spawn.MobCategory> spawnCategories = spawnState == null ? java.util.List.of()
                    : org.domi.furnace.server.entity.spawn.NaturalSpawner.spawningCategories(this, spawnState, spawnAnimals, spawnMonsters, spawnPassives);
            java.util.function.LongPredicate spawnNear = frozen || !gameEvents().listensNaturalSpawn() && game().i(org.domi.furnace.server.config.game.GameKeys.SPAWN_RANGE) >= 8 ? null
                    : naturalSpawnNear(gameEvents(), regionPlayers, world.viewDistance(), game().i(org.domi.furnace.server.config.game.GameKeys.SPAWN_RANGE));
            for (int i = 0; i < spawnCount; i++) {   // tickSpawningChunk: 천둥 → 자연 스폰
                long k = tickingChunks[i];
                int cx = Regionizer.chunkX(k), cz = Regionizer.chunkZ(k);
                if (entityTicking.test(k)) tickThunder(cx, cz);
                if (!spawnCategories.isEmpty() && (spawnNear == null || spawnNear.test(k)) && withinBorder(new org.domi.furnace.server.block.Pos(cx * 16 + 8, 64, cz * 16 + 8))) {
                    org.domi.furnace.server.entity.spawn.NaturalSpawner.spawnForChunk(this, cx, cz, spawnState, spawnCategories);
                }
            }
            for (int i = spawnCount; i < count; i++) {   // 블록 틱 청크: 얼음·눈과 무작위 틱
                long k = tickingChunks[i];
                int cx = Regionizer.chunkX(k), cz = Regionizer.chunkZ(k);
                tickChunk(cx, cz, zones == null ? speed : zones.randomTickSpeedAt(cx, cz, speed));
            }
            // ServerLevel.tickCustomSpawners: 청크 스폰·틱 뒤 팬텀 등 특수 스포너(doMobSpawning 일 때)
            if (spawnCount > 0 && gameRule("doMobSpawning")) {
                java.util.List<Player> here = new java.util.ArrayList<>();
                services().forEachPlayer(pl -> { if (inRegion.test(pl)) here.add(pl); });
                tickCustomSpawners(here);
            }
        }
        broadcastChanges();
        // 엔티티 판정은 이 region 이 가진 로드된 청크만
        java.util.function.LongPredicate entityTick = k -> chunk((int) (k >> 32), (int) k) != null && entityTicking.test(k);
        java.util.function.LongPredicate entitySection = k -> chunk((int) (k >> 32), (int) k) != null && entitySectionTicking.test(k);
        followTrackingSettings();
        region.refreshTickRanges();
        trackEntities(entityTick, inRegion);   // 바닐라 ChunkMap.tick — 청크 틱 끝 방송 뒤
        runBlockEvents(k -> chunk((int) (k >> 32), (int) k) == null || blockEventTicking.test(k));
        runEntityTasks();   // 플러그인 EntityScheduler — /tick freeze 중에도 돈다(플러그인 논리는 게임 틱 정지와 무관)
        if (frozen) return;   // 정지 중에는 엔티티·블록 엔티티·드래곤 전투를 틱하지 않는다
        if (world.emptyIdle()) return;   // 바닐라 emptyTime: 플레이어·/forceload 없이 300 틱이 지난 차원은 이 셋을 쉰다(위 예약 틱·블록 이벤트는 돈다)
        world.tickDragonFight(region, this);   // 바닐라 ServerLevel.tick: 엔티티 틱 바로 앞
        activateRange(regionPlayers);   // Spigot ActivationRange.activateEntities(드래곤 전투 뒤, 엔티티 틱 앞)
        region.refreshTickRanges();
        tickEntities(entitySection, entityTick, zoneFrozen);
        region.refreshTickRanges();
        tickBlockEntities(blockTicking);
    }

    /**
     * Paper ServerChunkCache.tickChunks: 플레이어마다 PlayerNaturallySpawnCreaturesEvent 를 부르고, 청크 가운데가 그 반경 안인 플레이어가 있을 때만
     * 스폰한다. 아무도 바꾸지 않았으면 null(늘 하던 128 블록 판정 그대로). range 는 furnace.yml mob-spawning.range-chunks(8 이면 바닐라).
     */
    static java.util.function.LongPredicate naturalSpawnNear(org.domi.furnace.server.plugin.GameEvents events, Iterable<Player> players, int viewDistance, int range) {
        int radius = Math.min(range, viewDistance);
        java.util.List<double[]> near = new java.util.ArrayList<>();
        boolean changed = range < 8;
        for (Player p : players) {
            int r = events.naturalSpawnRadius(p, radius);
            changed |= r != radius;
            if (r < 0 || p.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR) continue;
            double blocks = r == radius && range >= 8 ? 128.0 : r * 16.0;
            near.add(new double[] {p.x(), p.z(), blocks * blocks});
        }
        if (!changed) return null;
        return k -> {
            double mx = Regionizer.chunkX(k) * 16 + 8, mz = Regionizer.chunkZ(k) * 16 + 8;
            for (double[] n : near) if ((mx - n[0]) * (mx - n[0]) + (mz - n[1]) * (mz - n[1]) < n[2]) return true;
            return false;
        };
    }
}
