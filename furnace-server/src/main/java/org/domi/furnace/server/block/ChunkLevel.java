// BlockLevel 구현의 뼈대 — 바닐라 Level.setBlock / LevelChunk.setBlockState / 이웃 갱신 / 신호 / 소리·이벤트 방송을 청크 열 위에서.
// 청크를 어디서 얻는지(소유 region 의 로드된 청크)와 변경 방송·저장 표시는 하위 클래스가 정한다.
package org.domi.furnace.server.block;

import org.domi.furnace.server.config.game.GameKeys;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.world.StateIds;
import org.domi.furnace.server.i18n.Lang;
import java.util.TreeMap;
import org.domi.furnace.server.block.entity.BlockEntity;
import org.domi.furnace.server.entity.AABB;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.EntityStore;
import org.domi.furnace.server.entity.EntityTracker;
import org.domi.furnace.server.entity.ItemEntity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.Rider;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.play.BlockEventPacket;
import org.domi.furnace.server.net.protocol.play.BlockUpdate;
import org.domi.furnace.server.net.protocol.play.LevelEventPacket;
import org.domi.furnace.server.net.protocol.play.SectionBlocksUpdate;
import org.domi.furnace.server.net.protocol.play.SoundPacket;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.ChunkSection;

@VanillaPort({
    "net.minecraft.world.level.Level",
    "net.minecraft.world.level.chunk.LevelChunk"
})
public abstract class ChunkLevel implements BlockLevel {

    protected final Blocks blocks = Blocks.get();
    protected final BlockInfo info = BlockInfo.get();
    private final NeighborUpdater neighborUpdater;
    private final RandomSource random;
    private final RandomSource soundRandom;
    private final BlockTicks blockTicks = new BlockTicks();
    private final BlockTicks fluidTicks = new BlockTicks();
    /** 후처리할 칸(LevelChunk.postProcessGeneration): 새로 만든 청크의 유체 칸과 바닐라·Paper 저장본의 PostProcessing 표시 — 그 청크가 처음 틱 범위에 들 때 어느 예약보다 먼저, 그 자리에서 한 번 흘린다. */
    private final PostFluidCells postFluids = new PostFluidCells();
    /** 후처리 유체 칸을 fluid_ticks 에 적을 때의 t — 바닐라가 읽어도 가장 먼저 도는, 진짜 예약에는 나오지 않는 값. */
    public static final int POST_PROCESS_T = -2_000_000_000;
    private long subTickCount;
    /** Level.randValue — 무작위 칸 고르기 LCG(getBlockRandomPos). 바닐라처럼 처음 값은 임의. */
    private int randValue;
    /** 지역 틱 시계(예약 틱 기준 — Folia 의 redstoneTime 처럼 region 마다 따로 간다. 월드 시간은 gameTime()). */
    private long levelTime;
    /** 레드스톤 횃불 과열 기록(바닐라 정적 RECENT_TOGGLES 대신 레벨마다 — region 스레드끼리 겹치지 않고 합치기·나누기 때 옮긴다). */
    private final RedstoneTorchToggles torchToggles = new RedstoneTorchToggles();
    /** ServerLevel.handlingTick — 예약 틱을 돌리는 동안 참. */
    private boolean handlingTick;
    /** 방송할 변경: 구역 키(청크 x,z,구역 y) → 구역 안 칸 번호 집합(바닐라 ChunkHolder.changedBlocksPerSection). */
    private final TreeMap<Long, SectionChanges> changed = new TreeMap<>();

    /**
     * 한 구역의 바뀐 칸 번호 집합. 번호 오름차순으로 돈다(예전 TreeSet<Short> 과 같은 순서, 칸마다 상자를 만들지 않는다).
     * 한 칸뿐인 흔한 경우(무작위 틱·레드스톤)는 필드 하나, 둘째 칸부터 4096비트 배열.
     */
    static final class SectionChanges {
        private long[] bits;
        private int single = -1;
        int count;

        void add(int local) {
            if (bits == null) {
                if (count == 0) {
                    single = local;
                    count = 1;
                    return;
                }
                if (single == local) return;
                bits = new long[64];
                bits[single >>> 6] |= 1L << single;
            }
            long m = 1L << local;
            int w = local >>> 6;
            if ((bits[w] & m) == 0) {
                bits[w] |= m;
                count++;
            }
        }

        void addAll(SectionChanges o) {
            if (o.bits == null) {
                if (o.count > 0) add(o.single);
                return;
            }
            for (short l : o.toArray()) add(l);
        }

        /** 오름차순 칸 번호. */
        short[] toArray() {
            if (bits == null) return count == 0 ? new short[0] : new short[] {(short) single};
            short[] out = new short[count];
            int k = 0;
            for (int w = 0; w < 64; w++) {
                long b = bits[w];
                while (b != 0) {
                    out[k++] = (short) (w << 6 | Long.numberOfTrailingZeros(b));
                    b &= b - 1;
                }
            }
            return out;
        }
    }
    /** 바닐라 ObjectLinkedOpenHashSet<BlockEventData>: 넣은 순서대로, 같은 이벤트가 큐에 있으면 다시 넣지 않는다. */
    private final java.util.LinkedHashSet<BlockEventData> blockEvents = new java.util.LinkedHashSet<>();

    private record BlockEventData(int x, int y, int z, int block, int type, int data) {}

    protected ChunkLevel(int maxChainedNeighborUpdates) { this(maxChainedNeighborUpdates, 0L); }

    /** ownerKey: 이 레벨의 난수 주인 열쇠(RandomSeeds.world). 시험 JVM 에서 같은 열쇠면 같은 난수열을 얻는다. */
    protected ChunkLevel(int maxChainedNeighborUpdates, long ownerKey) {
        this.random = RandomSource.createFor(ownerKey, RandomSeeds.Purpose.LEVEL);
        this.soundRandom = RandomSource.createFor(ownerKey, RandomSeeds.Purpose.LEVEL_SOUND);
        this.randValue = RandomSource.createFor(ownerKey, RandomSeeds.Purpose.LEVEL_RAND_VALUE).nextInt();
        this.neighborUpdater = new NeighborUpdater(this, maxChainedNeighborUpdates);
    }

    // ------------------------------------------------------------------ POI(바닐라 ServerLevel.getPoiManager)

    /** POI 는 청크(ChunkColumn.poi)에 붙어 다닌다. 아직 맞추지 않은 청크(동기 로드 경로)는 처음 볼 때 블록에서 복구한다. */
    private final org.domi.furnace.server.world.poi.PoiManager poiManager = new org.domi.furnace.server.world.poi.PoiManager((cx, cz) -> {
        ChunkColumn col = chunk(cx, cz);
        if (col == null) return null;
        var p = col.poi();
        if (p == null) col.poi(p = org.domi.furnace.server.world.poi.PoiManager.restore(col, cx, cz, col.poiNbt()));
        return p;
    });

    public org.domi.furnace.server.world.poi.PoiManager poiManager() { return poiManager; }

    private final org.domi.furnace.server.world.raid.Raids raids = new org.domi.furnace.server.world.raid.Raids(this);

    private org.domi.furnace.server.world.raid.RaidStore detachedRaidStore;

    /** 습격 번호·저장소(region 레벨은 월드 것). 단독 레벨은 파일 없는 저장소. */
    public org.domi.furnace.server.world.raid.RaidStore raidStore() {
        if (detachedRaidStore == null) detachedRaidStore = org.domi.furnace.server.world.raid.RaidStore.detached();
        return detachedRaidStore;
    }

    /** ServerLevel.getRaids. */
    public org.domi.furnace.server.world.raid.Raids raids() { return raids; }

    /** ServerLevel.isCloseToVillage(pos, i). */
    public boolean isCloseToVillage(Pos pos, int i) { return poiManager.isCloseToVillage(pos, i); }

    /** ServerLevel.isVillage(pos). */
    public boolean isVillage(Pos pos) { return poiManager.isVillage(pos); }

    // ------------------------------------------------------------------ 하위 클래스가 정할 것

    /** 이 레벨이 다룰 수 있는(로드돼 있고 소유한) 청크. 아니면 null. */
    protected abstract ChunkColumn chunk(int chunkX, int chunkZ);

    /** 청크가 바뀌었음(저장 대상). */
    protected abstract void markDirty(int chunkX, int chunkZ);

    /** 방송: 그 청크를 받은 플레이어들에게. */
    protected abstract void broadcastToChunk(int chunkX, int chunkZ, Packet packet);

    protected abstract LevelServices services();

    /** 플러그인 이벤트 입구(엔티티·Region 코드용). */
    public org.domi.furnace.server.plugin.GameEvents gameEvents() { return services().gameEvents(); }

    /** 어느 레벨에 있든 접속해 있는 그 UUID 의 플레이어(services 위임). 없으면 null. */
    public org.domi.furnace.server.entity.Player onlinePlayer(java.util.UUID id) { return services().onlinePlayer(id); }

    @Override
    public org.domi.furnace.server.config.game.GameValues game() { return services().game(); }

    /**
     * LevelChunk.setBlockState 의 블록 엔티티 부분: 있던 것이 이 상태에 맞지 않으면 지우고, 없으면 블록이 새로 만들고(newBlockEntity),
     * 있으면 상태만 바꾼다.
     */
    protected void createBlockEntity(ChunkColumn col, Pos pos, int state) {
        BlockEntity be = col.blockEntityAt(pos.x(), pos.y(), pos.z());
        if (be != null && !be.isValid(state)) {
            removeBlockEntity(col, pos);
            be = null;
        }
        if (be == null) {
            be = BlockBehaviors.of(state).newBlockEntity(pos, state);
            if (be != null) addBlockEntity(col, be);
        } else {
            be.setBlockState(state);
        }
    }

    /** addAndRegisterBlockEntity: 청크에 두고 틱을 받는 종류면 틱 목록에. */
    protected void addBlockEntity(ChunkColumn col, BlockEntity be) {
        BlockEntity old = col.blockEntityAt(be.pos().x(), be.pos().y(), be.pos().z());
        if (old != null && old != be) {
            removeGameEventListener(col, old);
            old.setRemoved();   // 바닐라 LevelChunk.setBlockEntity: 바뀐 옛 것은 지운다(틱 목록에서 빠진다)
        }
        be.clearRemoved();
        be.attachLevel(this);
        col.putBlockEntity(be);
        if (old != be) addGameEventListener(col, be);
        if (be.ticking()) addTicker(be);
    }

    protected void removeBlockEntity(ChunkColumn col, Pos pos) {
        BlockEntity old = col.blockEntityAt(pos.x(), pos.y(), pos.z());
        if (old != null) {
            removeGameEventListener(col, old);
            saveSoon(pos.x() >> 4, pos.z() >> 4);
        }
        col.removeBlockEntityAt(pos.x(), pos.y(), pos.z());
    }

    /** LevelChunk.addGameEventListener: 리스너를 가진 블록 엔티티는 그 칸 구역 리스너 목록에. */
    private static void addGameEventListener(ChunkColumn col, BlockEntity be) {
        if (be instanceof org.domi.furnace.server.world.gameevent.GameEventListener.Provider p && p.getListener() != null) {
            org.domi.furnace.server.world.gameevent.GameEventDispatcher.registerBlockListener(col, be.pos().y(), p.getListener());
        }
    }

    private static void removeGameEventListener(ChunkColumn col, BlockEntity be) {
        if (be instanceof org.domi.furnace.server.world.gameevent.GameEventListener.Provider p && p.getListener() != null) {
            org.domi.furnace.server.world.gameevent.GameEventDispatcher.unregisterBlockListener(col, be.pos().y(), p.getListener());
        }
    }

    /** 게임 이벤트가 볼 청크(getChunkNow) — 이 레벨이 가진 로드된 청크만. */
    public ChunkColumn listenerChunk(int chunkX, int chunkZ) { return chunk(chunkX, chunkZ); }

    protected Object blockEntity(ChunkColumn col, Pos pos) {
        BlockEntity be = col.blockEntityAt(pos.x(), pos.y(), pos.z());
        return be != null ? be : col.chestAt(pos.x(), pos.y(), pos.z());
    }

    // ------------------------------------------------------------------ 블록 엔티티 틱(Level.tickBlockEntities)

    private final java.util.ArrayList<BlockEntity> blockEntityTickers = new java.util.ArrayList<>();
    private final java.util.ArrayList<BlockEntity> pendingTickers = new java.util.ArrayList<>();
    private boolean tickingBlockEntities;
    private final long[] tickMemoKey = new long[64];
    private final boolean[] tickMemoVal = new boolean[64], tickMemoUsed = new boolean[64];

    /** 블록 엔티티 말고 틱 목록에 든 것(바닐라 addBlockEntityTicker 는 아무 TickingBlockEntity 나 받는다 — 플러그인이 넣는다). */
    public interface ExtraTicker {
        Pos pos();

        boolean removed();

        void tick();
    }

    private final java.util.ArrayList<ExtraTicker> extraTickers = new java.util.ArrayList<>();

    /** 다음 블록 엔티티 틱부터 블록 엔티티들 뒤에 돈다. 이 레벨의 소유 스레드에서. */
    public void addExtraTicker(ExtraTicker t) { extraTickers.add(java.util.Objects.requireNonNull(t)); }

    /** 바닐라 Level.blockEntityTickers.size() — 틱 목록의 크기(Paper getTickableTileEntityCount). 이 레벨의 소유 스레드에서. */
    public int tickerCount() { return blockEntityTickers.size() + extraTickers.size(); }

    /** 틱 목록에 든 것을 도는 순서로 훑는다(지워졌지만 아직 안 빠진 것도 — 바닐라 목록과 같다). 이 레벨의 소유 스레드에서. */
    public void forEachTicker(java.util.function.Consumer<BlockEntity> blockEntities, java.util.function.Consumer<ExtraTicker> extras) {
        blockEntityTickers.forEach(blockEntities);
        extraTickers.forEach(extras);
    }

    /** addBlockEntityTicker: 틱 도중에 생긴 것은 다음 틱부터. */
    protected void addTicker(BlockEntity be) {
        (tickingBlockEntities ? pendingTickers : blockEntityTickers).add(be);
    }

    /** 불러온 청크의 블록 엔티티를 틱 목록에(registerAllBlockEntitiesAfterLevelLoad). */
    public void registerBlockEntities(ChunkColumn col) {
        for (BlockEntity be : col.blockEntities().values()) {
            if (be.isRemoved()) continue;
            addGameEventListener(col, be);
            if (be.ticking()) addTicker(be);
            be.onAddedToLevel(this);   // 머리 프로필·상자 속 머리 스킨 확인(바닐라 loadAdditional 의 setOwner·ItemStack 생성)
        }
    }

    /**
     * tickBlockEntities: 지워진 것은 빼고, 틱 받는 청크에 있고 보더 안이며 칸의 상태가 그 종류에 맞는 것만 tick.
     * ticking 은 그 칸의 청크가 이번 틱에 블록 틱을 받는가(바닐라 shouldTickBlocksAt + LevelChunk.isTicking 의 청크 부분).
     */
    public void tickBlockEntities(java.util.function.LongPredicate ticking) {
        tickingBlockEntities = true;
        if (!pendingTickers.isEmpty()) {
            blockEntityTickers.addAll(pendingTickers);
            pendingTickers.clear();
        }
        int w = 0;
        // 청크별 "블록 엔티티 틱을 받는가" 판정을 이번 호출 안에서 기억한다(X1): 깔때기 수천 개가 같은 청크에 있어도 판정(강제 로드·티켓·플레이어 거리)은 청크당 한 번.
        // 바닐라의 청크 틱 단계도 청크 맵 틱에서만 바뀌어, 블록 엔티티를 도는 동안에는 고정이다.
        java.util.Arrays.fill(tickMemoUsed, false);
        double[] border = null;
        for (int i = 0; i < blockEntityTickers.size(); i++) {
            BlockEntity be = blockEntityTickers.get(i);
            if (be.isRemoved()) continue;
            blockEntityTickers.set(w++, be);
            Pos p = be.pos();
            long ckey = (long) (p.x() >> 4) << 32 | (p.z() >> 4) & 0xFFFFFFFFL;
            int slot = (int) ((ckey * 0x9E3779B97F4A7C15L) >>> 58);
            boolean chunkTicks;
            if (tickMemoUsed[slot] && tickMemoKey[slot] == ckey) chunkTicks = tickMemoVal[slot];
            else {
                chunkTicks = ticking.test(ckey);
                tickMemoUsed[slot] = true;
                tickMemoKey[slot] = ckey;
                tickMemoVal[slot] = chunkTicks;
            }
            if (!chunkTicks) continue;
            // LevelChunk.isTicking 의 보더 판정(WorldBorder.isWithinBounds(BlockPos)). 보더는 틱 사이에만 움직이므로 이 호출 처음 값으로 본다
            // (보더 객체 잠금을 블록 엔티티마다 잡지 않게).
            if (border == null) border = borderBounds();
            if (p.x() < border[0] || p.x() >= border[2] || p.z() < border[1] || p.z() >= border[3]) continue;
            int s = getBlockState(p);
            if (!be.isValid(s)) continue;
            try {
                be.tick(this);
            } catch (RuntimeException | LinkageError | StackOverflowError ex) {   // Paper: 그 블록 엔티티만 빼고 틱은 계속한다
                org.slf4j.LoggerFactory.getLogger(ChunkLevel.class).error(Lang.t("level.block-entity-tick-failed", be.getClass().getSimpleName(), p), ex);
                gameEvents().internalError("BlockEntity threw exception at " + dimension() + ":" + p.x() + "," + p.y() + "," + p.z(), ex, false);
                removeBlockEntity(p);
            }
        }
        while (blockEntityTickers.size() > w) blockEntityTickers.remove(blockEntityTickers.size() - 1);
        tickingBlockEntities = false;
        if (!extraTickers.isEmpty()) tickExtras(ticking);
    }

    /** 플러그인이 넣은 것들: 블록 엔티티와 같은 조건(틱 받는 청크, 보더 안). 도는 동안 넣은 것은 다음 틱부터, 예외를 던진 것은 뺀다. */
    private void tickExtras(java.util.function.LongPredicate ticking) {
        double[] border = borderBounds();
        var now = java.util.List.copyOf(extraTickers);
        java.util.Set<ExtraTicker> gone = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (ExtraTicker t : now) {
            try {
                if (t.removed()) {
                    gone.add(t);
                    continue;
                }
                Pos p = t.pos();
                if (!ticking.test((long) (p.x() >> 4) << 32 | (p.z() >> 4) & 0xFFFFFFFFL)) continue;
                if (p.x() < border[0] || p.x() >= border[2] || p.z() < border[1] || p.z() >= border[3]) continue;
                t.tick();
            } catch (RuntimeException | LinkageError | StackOverflowError ex) {
                gone.add(t);
                org.slf4j.LoggerFactory.getLogger(ChunkLevel.class).error(Lang.t("level.plugin-ticker-failed", t), ex);
            }
        }
        if (!gone.isEmpty()) extraTickers.removeIf(gone::contains);
    }

    // ------------------------------------------------------------------ 읽기

    private ChunkColumn chunkAt(Pos pos) { return chunk(pos.x() >> 4, pos.z() >> 4); }

    /** 폭발이 돌려 쓰는 둘레 비트판(쓰는 동안 null — 폭발 안의 폭발은 새 것을 받는다). */
    private ExplosionGrid explosionGrid, bigExplosionGrid;

    final ExplosionGrid takeExplosionGrid(boolean big) {
        ExplosionGrid g = big ? bigExplosionGrid : explosionGrid;
        if (big) bigExplosionGrid = null;
        else explosionGrid = null;
        return g != null ? g : new ExplosionGrid(big);
    }

    final void giveBackExplosionGrid(ExplosionGrid g) {
        if (g.size > 32) bigExplosionGrid = g;
        else explosionGrid = g;
    }

    /** 블록 읽기가 청크 그대로인가 — {@link #getBlockState} 를 바꿔 끼운 레벨(시험)은 거짓을 돌려 폭발이 비트판 없이 칸마다 묻게 한다. */
    protected boolean readsChunkBlocks() { return true; }

    @Override
    public CustomBlockEntry customBlockAt(Pos pos) {
        if (isOutsideBuildHeight(pos.y())) return null;
        ChunkColumn col = chunkAt(pos);
        return col == null ? null : col.customBlockAt(pos.x() & 15, pos.y(), pos.z() & 15);
    }

    /** setCustomBlock 이 쓰는 동안 달 표시와 그 칸(setBlockStateInChunk 가 칸을 쓴 바로 뒤 단다). */
    private CustomBlockEntry attachEntry;
    private Pos attachPos;

    @Override
    public boolean setCustomBlock(Pos pos, int state, CustomBlockEntry entry, int flags) {
        if (capture != null || isOutsideBuildHeight(pos.y())) return false;
        ChunkColumn col = chunkAt(pos);
        if (col == null) return false;
        int lx = pos.x() & 15, lz = pos.z() & 15;
        if (col.getBlock(lx, pos.y(), lz) == state) {
            CustomBlockEntry old = col.customBlockAt(lx, pos.y(), lz);
            boolean same = old != null && old.samePlacement(entry);   // 데이터만 바꾸기 — 클라이언트에 보이는 것이 없다
            if (old != null && !same) {   // 다른 사용자 블록으로 덮는다: 앞의 것은 빠진다
                col.putCustomBlock(lx, pos.y(), lz, null);
                customBlockRemoved(pos, old, state);
                col = chunkAt(pos);   // 빠진 걸개가 칸을 바꿨으면 놓지 않는다
                if (col == null || col.getBlock(lx, pos.y(), lz) != state || col.customBlockAt(lx, pos.y(), lz) != null) return false;
            }
            col.putCustomBlock(lx, pos.y(), lz, entry);
            markDirty(pos.x() >> 4, pos.z() >> 4);
            if (!same) {
                attachCustomBlockEntity(col, pos, entry, CustomBlockHooks.get());
                if ((flags & UPDATE_CLIENTS) != 0) markChanged(pos);   // 보이는 모양이 바뀔 수 있다(다른 모양 종류)
            }
            return true;
        }
        attachEntry = entry;
        attachPos = pos;
        try {
            setBlock(pos, state, flags, UPDATE_LIMIT);
        } finally {
            attachEntry = null;
            attachPos = null;
        }
        ChunkColumn now = chunkAt(pos);   // 빛 작업 모드에서는 쓰는 동안 컬럼이 사본으로 바뀔 수 있다
        return now != null && entry.samePlacement(now.customBlockAt(lx, pos.y(), lz));
    }

    /** 표시가 빠진 뒤의 반응(내용물 쏟기 포함). 등록된 종류라 플러그인이 맡았으면 true — 아니면 보관하던 내용물만 쏟고 바닐라 반응으로 넘긴다. */
    private boolean customBlockRemoved(Pos pos, CustomBlockEntry gone, int oldState) {
        CustomBlockHooks.Handler h = CustomBlockHooks.get();
        if (h != null && h.removed(this, pos, gone, oldState)) return true;
        ItemStack[] left = null;
        if (gone.cell().entity() instanceof org.domi.furnace.server.block.entity.CustomContainerBlockEntity c) left = c.takeAll();
        else if (gone.cell().stored() != null) left = org.domi.furnace.server.block.entity.CustomContainerBlockEntity.storedItems(pos, oldState, gone.cell().stored());
        if (left != null) for (ItemStack s : left) if (s != null && !s.isEmpty()) dropItemStack(pos.x(), pos.y(), pos.z(), s);
        return false;
    }

    /** 표시의 종류가 블록 엔티티를 가지면 만들어 칸에 둔다(저장된 내용이 있으면 읽는다). h 는 지금 처리기(null 이면 등록 없음). */
    private void attachCustomBlockEntity(ChunkColumn col, Pos pos, CustomBlockEntry entry, CustomBlockHooks.Handler h) {
        BlockEntity be = h == null ? null : h.newBlockEntity(entry, pos, col.getBlock(pos.x() & 15, pos.y(), pos.z() & 15));
        if (be == null) return;
        var stored = entry.cell().stored();
        boolean load = stored != null && be instanceof org.domi.furnace.server.block.entity.ContainerBlockEntity;
        if (load) {
            be.loadWithBukkitValues(stored);
            be.loadComponents(stored);
        }
        entry.cell().attach(be, load);
        addBlockEntity(col, be);
        if (load) be.onAddedToLevel(this);
    }

    /**
     * 이 청크의 사용자 블록 칸마다 블록 엔티티를 지금 등록에 맞춘다: 빠진 종류의 것은 내려 저장 꼴로 표시에 두고(열린 창은 닫힌다), 등록된 종류의 것은 올린다.
     * 청크를 불러온 뒤와 등록이 바뀐 뒤에 부른다(여러 번 불러도 같다).
     */
    public void syncCustomBlockEntities(ChunkColumn col, int cx, int cz, CustomBlockHooks.Handler h) {
        col.forEachCustomBlock((lx, y, lz, e) -> {
            Pos pos = new Pos(cx << 4 | lx, y, cz << 4 | lz);
            BlockEntity be = e.cell().entity();
            if (be != null) {
                if (h != null && h.current(e, ((org.domi.furnace.server.block.entity.CustomBlockEntity) be).logic())) return;
                e.cell().detach();
                removeBlockEntity(col, pos);
            }
            attachCustomBlockEntity(col, pos, e, h);
        });
    }

    /**
     * 청크 생성 중 구조물이 놓은 사용자 블록 칸에 copied 걸개를 부른다(칸마다 한 번 — 종류가 아직 등록되지 않았으면 등록될 때까지 미룬다).
     * 청크가 레벨에 붙은 뒤와 종류가 등록된 뒤에 부른다.
     */
    public void notifyGeneratedCustomBlocks(ChunkColumn col, int cx, int cz) {
        if (CustomBlockHooks.get() == null) return;
        col.forEachCustomBlock((lx, y, lz, seen) -> {
            if (!seen.cell().awaitingCopied()) return;
            CustomBlockEntry e = col.customBlockAt(lx, y, lz);   // 앞 칸의 걸개가 바꿨을 수 있다
            if (e == null || !e.cell().awaitingCopied() || !CustomBlockHooks.active(e, col.getBlock(lx, y, lz))) return;
            e.cell().awaitingCopied(false);
            markDirty(cx, cz);
            CustomBlockHooks.notifyCopied(this, new Pos(cx << 4 | lx, y, cz << 4 | lz), e);
        });
    }

    // ------------------------------------------------------------------ 구조물 질의(StructureManager)

    private static final org.domi.furnace.server.world.gen.structure.ChunkStructures.Ref[] NO_REFS = new org.domi.furnace.server.world.gen.structure.ChunkStructures.Ref[0];

    /** pos 의 청크가 참조하는 시작점들(참조 순서, 그 청크에 걸치는 조각만). 시작 청크가 로드 안 됐으면 빠진다. */
    public org.domi.furnace.server.world.gen.structure.ChunkStructures.Ref[] structuresAt(Pos pos) {
        int cx = pos.x() >> 4, cz = pos.z() >> 4;
        ChunkColumn c = chunk(cx, cz);
        if (c == null) return NO_REFS;
        return c.structures().referenced(key -> {
            ChunkColumn s = chunk((int) key, (int) (key >>> 32));
            return s == null ? null : s.structures();
        }, cx, cz);
    }

    /**
     * StructureManager.startsForStructure(chunkPos, 전부): 그 청크가 참조하는 시작점 전체(조각 포함, 참조 순서). 그 청크나 시작 청크가 이 레벨에서
     * 로드돼 있지 않으면 null(바닐라는 그 청크를 불러온다 — 부르는 쪽이 불러 온 뒤 다시 묻는다).
     */
    public java.util.List<org.domi.furnace.server.world.gen.structure.ChunkStructures.Ref> structureStartsIn(int cx, int cz) {
        ChunkColumn c = chunk(cx, cz);
        if (c == null) return null;
        java.util.List<org.domi.furnace.server.world.gen.structure.ChunkStructures.Ref> out = new java.util.ArrayList<>();
        for (var e : c.structures().references().entrySet()) {
            for (long key : e.getValue()) {
                ChunkColumn s = chunk((int) key, (int) (key >>> 32));
                if (s == null) return null;
                for (var r : s.structures().ownStarts()) if (r.id().equals(e.getKey())) out.add(r);
            }
        }
        return out;
    }

    /** 그 청크의 참조(구조물 id → 시작 청크 ChunkPos.asLong, 참조 순서). 로드 안 됐으면 null. */
    public java.util.Map<String, long[]> structureReferencesOf(int cx, int cz) {
        ChunkColumn c = chunk(cx, cz);
        return c == null ? null : c.structures().references();
    }

    /** 그 청크가 시작점인 것들(조각 포함). 로드 안 됐으면 null. */
    public org.domi.furnace.server.world.gen.structure.ChunkStructures.Ref[] structureOwnStartsOf(int cx, int cz) {
        ChunkColumn c = chunk(cx, cz);
        return c == null ? null : c.structures().ownStarts();
    }

    /** 그 청크의 블록 엔티티 칸(월드 좌표 x,y,z). 로드 안 됐으면 null. */
    public java.util.List<int[]> blockEntityCellsOf(int cx, int cz) {
        ChunkColumn c = chunk(cx, cz);
        if (c == null) return null;
        long[] ks = c.blockEntityPositions(cx, cz);
        java.util.List<int[]> out = new java.util.ArrayList<>(ks.length);
        for (long k : ks) out.add(new int[] {(int) (k >> 38), (int) (k << 52 >> 52), (int) (k << 26 >> 38)});
        return out;
    }

    /** 청크 NBT 의 ChunkBukkitValues(Paper 와 같은 키)를 고친다. 로드되지 않았으면 false, 바뀌면 저장 표시. */
    public boolean editChunkValues(int cx, int cz, java.util.function.Consumer<org.domi.furnace.server.net.io.nbt.NbtCompound> edit) {
        ChunkColumn c = chunk(cx, cz);
        if (c == null) return false;
        var extra = c.extraNbt();
        var cur = extra != null && extra.tags().get("ChunkBukkitValues") instanceof org.domi.furnace.server.net.io.nbt.NbtCompound t ? t : null;
        var work = cur == null ? new org.domi.furnace.server.net.io.nbt.NbtCompound() : cur.copy();
        edit.accept(work);   // 예외가 나면 원본은 그대로
        if (cur != null && org.domi.furnace.server.net.io.nbt.NbtTags.equal(work, cur)) return true;
        if (cur == null && work.tags().isEmpty()) return true;
        if (extra == null) c.extraNbt(extra = new org.domi.furnace.server.net.io.nbt.NbtCompound());
        if (work.tags().isEmpty()) extra.tags().remove("ChunkBukkitValues");
        else extra.putCompound("ChunkBukkitValues", work);
        markDirty(cx, cz);
        return true;
    }

    /** 그 청크가 시작점인 구조물의 BukkitValues 를 고친다(바뀌면 청크를 저장 대상으로). 그 시작점이 없으면 false. */
    public boolean editStructureValues(int cx, int cz, String structureId, java.util.function.Consumer<org.domi.furnace.server.net.io.nbt.NbtCompound> edit) {
        ChunkColumn c = chunk(cx, cz);
        var tag = c == null ? null : c.structures().bukkitValuesOf(structureId);
        if (tag == null) return false;
        var before = tag.copy();
        try {
            edit.accept(tag);
        } finally {
            if (!org.domi.furnace.server.net.io.nbt.NbtTags.equal(tag, before)) markDirty(cx, cz);
        }
        return true;
    }

    /** StructureManager.getStructureAt(pos, structure): 전체 상자에 pos 가 드는 첫 시작점(없으면 null). */
    public org.domi.furnace.server.world.gen.structure.ChunkStructures.Ref structureAt(Pos pos, String structureId) {
        for (var r : structuresAt(pos)) if (r.id().equals(structureId) && r.isInside(pos.x(), pos.y(), pos.z())) return r;
        return null;
    }

    /** StructureManager.getStructureWithPieceAt(pos, structure): 조각 하나에 pos 가 드는 첫 시작점(없으면 null). */
    public org.domi.furnace.server.world.gen.structure.ChunkStructures.Ref structureWithPieceAt(Pos pos, String structureId) {
        for (var r : structuresAt(pos)) if (r.id().equals(structureId) && r.hasPieceAt(pos.x(), pos.y(), pos.z())) return r;
        return null;
    }

    /** (x, y, z) 를 둘러싼 3×3×3 칸에 p 를 만족하는 블록이 있을 수도 있는가(구역 팔레트만 본다). 거짓이면 확실히 없다. p 는 {@link org.domi.furnace.server.world.ChunkSection#maybeDangerous} 의 것 하나. */
    public final boolean maybeDangerousAround(int x, int y, int z, java.util.function.IntPredicate p) {
        int min = minBuildHeight(), y0 = Math.max(y - 1, min) - min >> 4, y1 = Math.min(y + 1, maxBuildHeight() - 1) - min >> 4;
        for (int cx = x - 1 >> 4, cx1 = x + 1 >> 4; cx <= cx1; cx++) {
            for (int cz = z - 1 >> 4, cz1 = z + 1 >> 4; cz <= cz1; cz++) {
                ChunkColumn c = chunk(cx, cz);
                if (c == null) continue;   // void_air
                for (int s = y0; s <= y1; s++) if (c.sectionForRead(s).maybeDangerous(p)) return true;
            }
        }
        return false;
    }

    @Override
    public int getBlockState(Pos pos) {
        if (isOutsideBuildHeight(pos.y())) return blocks.defaultState("minecraft:void_air");
        ChunkColumn c = chunkAt(pos);
        return c == null ? blocks.defaultState("minecraft:void_air") : c.getBlock(pos.x() & 15, pos.y(), pos.z() & 15);
    }

    @Override
    public int getFluidState(Pos pos) {
        if (isOutsideBuildHeight(pos.y())) return Fluids.EMPTY;
        int s = getBlockState(pos);
        return BlockBehaviors.of(s).getFluidState(s);
    }

    @Override
    public int minBuildHeight() { return dimensionType().minY(); }

    @Override
    public int maxBuildHeight() { return dimensionType().maxY(); }

    /** 차원 이동 도착 뒤 처리(포털 티켓). 서버 레벨이 티켓을 건다 — 시험 레벨은 아무것도. */
    public void afterDimensionTransition(org.domi.furnace.server.entity.TeleportTransition t) {}

    /** 바닐라 ServerLevel.resetEmptyTime: 엔티티가 차원을 넘으면(changeDimension) 떠난·닿은 차원이 다시 300 틱 엔티티를 돌린다. 시험 레벨은 아무것도. */
    public void resetEmptyTime() {}

    /** 다른 스레드 소유 차원으로 옮기는 경로(시험 레벨이면 null). */
    public LevelServices.DimensionTravel dimensionTravel() { return services().dimensionTravel(); }

    /** 이 레벨의 차원 타입. */
    public org.domi.furnace.server.world.DimensionType dimensionType() { return services().dimensionType(); }

    /**
     * 상자(블록 좌표, 양 끝 포함)가 닿는 구역마다 조건을 만족하는 상태가 있을 수도 있는가를 팔레트로 본다. 어느 구역에도 없으면 null — 상자 안에 그런 칸이
     * 확실히 없다. 이 레벨이 다루지 않는 청크와 세계 높이 밖은 "있을 수도 있음"으로 두어 부른 쪽이 예전처럼 칸을 읽게 한다.
     */
    public SectionMask sectionsMaybeHaving(java.util.function.IntPredicate state, int x0, int y0, int z0, int x1, int y1, int z1) {
        int sx0 = x0 >> 4, sy0 = y0 >> 4, sz0 = z0 >> 4, ny = (y1 >> 4) - sy0 + 1, nz = (z1 >> 4) - sz0 + 1, nx = (x1 >> 4) - sx0 + 1;
        boolean[] maybe = new boolean[nx * ny * nz];
        boolean any = false;
        for (int cx = 0, i = 0; cx < nx; cx++) for (int cz = 0; cz < nz; cz++) {
            ChunkColumn c = chunk(sx0 + cx, sz0 + cz);
            for (int cy = 0; cy < ny; cy++, i++) {
                int sec = c == null ? -1 : sy0 + cy - (c.minY() >> 4);
                any |= maybe[i] = sec < 0 || sec >= c.sections().length || c.sectionMaybeHas(sec, state);
            }
        }
        return any ? new SectionMask(sx0, sy0, sz0, ny, nz, maybe) : null;
    }

    @Override
    public boolean hasChunkAt(Pos pos) { return chunkAt(pos) != null; }

    /** Level.getSeaLevel: 오버월드 63. */
    public int seaLevel() { return 63; }

    // ------------------------------------------------------------------ setBlock(바닐라 Level.setBlock + LevelChunk.setBlockState)

    /**
     * Paper Level.preventPoiUpdated: 켜져 있으면 setBlock 끝의 관심 지점 갱신(onBlockStateChange)만 건너뛴다. 호환 계층 NMS shim 이 플러그인이 켠 표지를
     * 이 레벨의 주인 스레드에서 쓰기 동안만 켠다(ChunkInternals.withoutPoiUpdatesNow). 서버 자신은 켜지 않는다.
     */
    public boolean preventPoiUpdated;

    /** 뼛가루 기록 중이면 상자(그동안 setBlock 은 월드에 쓰지 않는다). */
    public BlockCapture capture;

    @Override
    public BlockCapture blockCapture() { return capture; }

    @Override
    public boolean captureInto(BlockCapture c) { capture = c; return true; }

    @Override
    public boolean setBlock(Pos pos, int state, int flags, int recursionLeft) {
        if (capture != null) return capture.record(this, pos, state, flags);
        if (isOutsideBuildHeight(pos.y())) return false;
        ChunkColumn col = chunkAt(pos);
        if (col == null) return false;
        int old = setBlockStateInChunk(col, pos, state, flags);
        if (old < 0) return false;
        int now = getBlockState(pos);
        if (now == state) {
            if ((flags & UPDATE_CLIENTS) != 0) sendBlockUpdated(pos, old, state);
            boolean shapes = (flags & UPDATE_KNOWN_SHAPE) == 0 && recursionLeft > 0;
            // 둘레가 모두 반응 없는 블록이면 이웃 갱신도 모양 갱신도 아무 일을 하지 않는다. 그 사이에 다른 칸을 건드릴 수 있는 것(비교기 알림, 옛 블록의
            // 대각 모양 갱신)이 끼면 모양 갱신은 원래대로 한다.
            boolean still = ((flags & UPDATE_NEIGHBORS) != 0 || shapes) && neighborUpdater.nothingAround(pos);
            if ((flags & UPDATE_NEIGHBORS) != 0) {
                if (!still) blockUpdated(pos, blocks.blockOf(old));
                if (BlockBehaviors.at(this, pos, state).hasAnalogOutputSignal(state)) {
                    updateNeighbourForOutputSignal(pos, blocks.blockOf(state));
                    still = false;
                }
            }
            if (shapes) {
                int f = flags & ~(UPDATE_NEIGHBORS | UPDATE_SUPPRESS_DROPS);
                if ((BlockBehaviors.inert(old) & BlockBehaviors.SHAPE_INERT) == 0) {
                    BlockBehaviors.of(old).updateIndirectNeighbourShapes(old, this, pos, f, recursionLeft - 1);
                    still = false;
                }
                if (!still) neighborUpdater.updateNeighbourShapes(state, pos, f, recursionLeft - 1);
                BlockBehaviors.of(state).updateIndirectNeighbourShapes(state, this, pos, f, recursionLeft - 1);
            }
            if (!preventPoiUpdated) poiManager.onBlockStateChange(pos, old, now);   // 바닐라 onBlockStateChange(server.execute 로 미루지 않고 바로)
        }
        return true;
    }

    /**
     * ServerLevel.sendBlockUpdated(pos, old, new, flags): 변경 방송(ServerChunkCache.blockChanged — 청크가 없으면 아무것도) + 길찾기 부분.
     * setBlock 과 호환 계층의 쪼갠 호출(T-204)이 같이 쓴다.
     */
    public void sendBlockUpdated(Pos pos, int old, int now) {
        if (hasChunkAt(pos)) markChanged(pos);
        updateNavigations(pos, old, now);
    }

    /** ServerLevel.isUpdatingNavigations: 길 다시 찾기 도중 다시 들어오면 바닐라는 오류만 남기고 계속한다. */
    private boolean updatingNavigations;

    /**
     * ServerLevel.sendBlockUpdated(pos, old, new, flags) 의 길찾기 부분: 충돌 모양(문맥 없음)이 바뀌었으면 navigatingMobs 마다
     * shouldRecomputePath(pos) 인 길찾기를 모두 모은 뒤 차례로 recomputePath(). 같은 길찾기가 두 번 모이면(탈것을 조종하는 몹과 그 탈것 몹 —
     * getNavigation 이 탈것 것을 준다) 두 번 부른다: 두 번째는 20틱 안이라 미룬 다시 찾기 표시만 남는다(바닐라 그대로).
     * 바닐라처럼 모양을 먼저 비교한다 — 충돌 모양은 표의 공유 객체라 같은 모양이면 바로 끝나고(레드스톤 선 세기 변경 등), 몹 훑기는 모양이 바뀐 때만.
     * 가정: 바닐라는 청크 단계가 BLOCK_TICKING 이상일 때만 sendBlockUpdated 를 부른다(Level.setBlock). Furnace 는 변경 방송(markChanged)과 같이
     * 이 조건을 보지 않는다 — 보더 청크에서 블록이 바뀌는 드문 경우만 다르다.
     */
    private void updateNavigations(Pos pos, int old, int now) {
        var mobs = entities.mobs();
        if (mobs.isEmpty() || !game().bool(org.domi.furnace.server.config.game.GameKeys.PATHFIND_ON_BLOCK_UPDATE)) return;   // Paper misc(기본 켬)
        Shape before = BlockBehaviors.of(old).getCollisionShape(old, this, pos, CollisionContext.EMPTY);
        Shape after = BlockBehaviors.of(now).getCollisionShape(now, this, pos, CollisionContext.EMPTY);
        if (!Shape.differs(before, after) || !entities.mayRecomputePath(pos)) return;
        java.util.ArrayList<org.domi.furnace.server.entity.ai.navigation.PathNavigation> list = null;
        for (var mob : mobs) {
            var nav = mob.getNavigation();
            if (nav != null && nav.shouldRecomputePath(pos)) {
                if (list == null) list = new java.util.ArrayList<>(4);
                list.add(nav);
            }
        }
        if (list == null) return;
        if (updatingNavigations) {
            org.slf4j.LoggerFactory.getLogger(ChunkLevel.class).error("recursive call to sendBlockUpdated", new IllegalStateException("recursive call to sendBlockUpdated"));
        }
        updatingNavigations = true;
        try {
            for (var nav : list) nav.recomputePath();
        } finally {
            updatingNavigations = false;
        }
    }

    /**
     * 바닐라 LevelChunk.setBlockState 만(이웃·모양 갱신, 클라이언트 알림, POI 없음) — 호환 계층 NMS shim 용. 높이 밖·로드돼 있지 않음·
     * 바뀌지 않음·onRemove 가 갈아 치움이면 -1, 아니면 이전 상태.
     */
    public int setBlockStateInChunkOnly(Pos pos, int state, boolean moved) { return setBlockStateInChunkOnly(pos, state, moved, true); }

    /** Paper LevelChunk.setBlockState(pos, state, moved, doPlace) — doPlace 가 거짓이면 놓기 반응(onPlace)을 건너뛴다(T-204). */
    public int setBlockStateInChunkOnly(Pos pos, int state, boolean moved, boolean doPlace) {
        if (isOutsideBuildHeight(pos.y())) return -1;
        ChunkColumn col = chunkAt(pos);
        return col == null ? -1 : setBlockStateInChunk(col, pos, state, UPDATE_NEIGHBORS | (moved ? UPDATE_MOVE_BY_PISTON : 0) | (doPlace ? 0 : UPDATE_SKIP_PLACE));
    }

    /** LevelChunk.setBlockState — 바뀌지 않았거나 빠지는 반응이 블록을 갈아 치웠으면 -1, 아니면 이전 상태. */
    private int setBlockStateInChunk(ChunkColumn col, Pos pos, int state, int flags) {
        boolean moved = (flags & UPDATE_MOVE_BY_PISTON) != 0;
        int lx = pos.x() & 15, lz = pos.z() & 15;
        int old = col.getBlock(lx, pos.y(), lz);
        if (old == state) return -1;
        CustomBlockEntry gone = col.customBlockAt(lx, pos.y(), lz);   // 칸을 쓰면 컬럼이 표시를 지운다 — 빠지는 반응(onRemove)에 넘길 것
        // 바닐라 hasOnlyAir 는 nonEmptyBlockCount == 0 — 읽은 섹션에서 물을 지워 공기뿐이어도 거짓일 수 있고, NMS 컨테이너 원시 쓰기로 블록이 있어도 참일 수 있다(N2b-2)
        if (info.isAir(state) && col.sectionVanillaHasOnlyAir(pos.y())) return -1;
        col.setBlock(lx, pos.y(), lz, state);
        if (attachEntry != null && pos.equals(attachPos)) {   // setCustomBlock: 놓기 반응·이웃 갱신보다 먼저 표시를 단다
            col.putCustomBlock(lx, pos.y(), lz, attachEntry);
            attachCustomBlockEntity(col, pos, attachEntry, CustomBlockHooks.get());
            attachEntry = null;
        }
        var xray = antiXray();
        if (xray != null) antiXrayBlockChanged(xray, col, pos, old, state);
        markDirty(pos.x() >> 4, pos.z() >> 4);
        if (col.light() != null && org.domi.furnace.server.light.LightTables.hasDifferentLightProperties(old, state)) {
            lightEngine().blockChanged(pos.x(), pos.y(), pos.z());   // 하늘빛 원천을 고치고 검사를 건다(계산은 틱 끝 runLightUpdates)
        }
        if (gone == null || !customBlockRemoved(pos, gone, old)) {
            boolean changed = blocks.blockOf(old) != blocks.blockOf(state);
            if (changed && info.hasBlockEntity(old)) {
                if ((flags & UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS) == 0) {
                    BlockEntity be = col.blockEntityAt(pos.x(), pos.y(), pos.z());
                    if (be != null) be.preRemoveSideEffects(this, pos, old);
                }
                removeBlockEntity(col, pos);
            }
            if ((flags & UPDATE_NEIGHBORS) != 0 || moved) {
                if (changed || BlockBehaviors.of(state) instanceof org.domi.furnace.server.block.types.BaseRailBlock) {
                    BlockBehaviors.of(old).affectNeighborsAfterRemoval(old, this, pos, moved);
                }
            }
        }
        if (blocks.blockOf(col.getBlock(lx, pos.y(), lz)) != blocks.blockOf(state)) return -1;
        if ((flags & UPDATE_SKIP_PLACE) == 0) BlockBehaviors.at(this, pos, state).onPlace(state, this, pos, old, moved);
        if (info.hasBlockEntity(state)) createBlockEntity(col, pos, state);
        return old;
    }

    @Override
    public boolean destroyBlock(Pos pos, boolean dropBlock, BlockActor breaker, int recursionLeft) {
        return destroyBlock(pos, dropBlock, breaker, breaker, recursionLeft);
    }

    /** 투사체처럼 BlockActor 가 아닌 엔티티가 부술 때: 전리품의 this 엔티티는 비우고(TODO(전리품): 엔티티를 싣기) 게임 이벤트 원인은 그 엔티티. */
    @Override
    public boolean destroyBlockByEntity(Pos pos, boolean dropBlock, Object entity) { return destroyBlock(pos, dropBlock, null, entity, UPDATE_LIMIT); }

    /** {@link #destroyBlockByEntity(Pos, boolean, Object)} 에 쓰기 깊이를 준다(호환 계층 Level#destroyBlock 4인자). */
    public boolean destroyBlockByEntity(Pos pos, boolean dropBlock, Object entity, int recursionLeft) {
        return destroyBlock(pos, dropBlock, null, entity, recursionLeft);
    }

    /**
     * Level#destroyBlock. BlockDestroyEvent 구독자가 없으면 바닐라 순서(효과 → 떨굼, 경험치는 떨굼 안 spawnAfterBreak 에서 뽑는다).
     * 구독자가 있으면 Paper 순서(T-224, 설계 compat-nms-t211 9.2): 경험치를 먼저 뽑고(떨굼이 꺼져 있어도) 이벤트 → 효과 블록 → 떨굼(경험치 없이)
     * → 뽑아 둔 경험치. 경험치 블록의 레벨 난수 차례가 바닐라와 달라지는 것은 Paper 와 같게 하려는 것이라 구독자가 있을 때만이다.
     */
    private boolean destroyBlock(Pos pos, boolean dropBlock, BlockActor breaker, Object eventSource, int recursionLeft) {
        int s = getBlockState(pos);
        if (info.isAir(s)) return false;
        int leftover = Fluids.createLegacyBlock(getFluidState(pos));
        var events = gameEvents();
        if (events.wantsBlockDestroy()) {
            int xp = BlockBehaviors.at(this, pos, s).expDrop(s, this, pos, ItemStack.EMPTY);   // Paper getExpDrop(state, level, pos, EMPTY, true)
            var out = events.blockDestroy(dimension(), pos, s, leftover, xp, dropBlock);
            if (out == null) return false;   // 취소: 블록·효과·떨굼 모두 그대로
            if (out.playEffect() && !B.isTag(out.effectState(), "minecraft:fire")) levelEvent(null, 2001, pos, out.effectState());
            if (out.willDrop()) {
                dropResources(s, pos, info.hasBlockEntity(s) ? getBlockEntity(pos) : null, breaker, ItemStack.EMPTY, false);
                if (out.expToDrop() > 0) popExperience(pos, out.expToDrop());   // Paper popExperience → ExperienceOrb.award(양이 0 이하면 아무것도 없다)
            }
        } else {
            if (!B.isTag(s, "minecraft:fire")) levelEvent(null, 2001, pos, s);
            if (dropBlock) dropResources(s, pos, info.hasBlockEntity(s) ? getBlockEntity(pos) : null, breaker, ItemStack.EMPTY);
        }
        boolean ok = setBlock(pos, leftover, UPDATE_ALL, recursionLeft);
        if (ok) gameEventFrom("minecraft:block_destroy", pos, eventSource, s);
        return ok;
    }

    @Override
    public java.util.List<ItemStack> lootDrops(String lootTable, int state, Pos pos, BlockActor entity, ItemStack tool, Float explosionRadius,
                                            java.util.Map<String, Object> blockEntity) {
        return services().blockDrops(lootTable, state, pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5, tool,
                entity == null ? null : entity.handle(), explosionRadius, blockEntity);
    }

    /** Paper Level.captureDrops: null 이 아니면 월드에 들어가려는 아이템 엔티티를 여기에 모으기만 한다(소유 스레드만 읽고 쓴다). */
    private java.util.List<org.domi.furnace.server.entity.ItemEntity> captureDrops;

    @Override
    public java.util.List<org.domi.furnace.server.entity.ItemEntity> setCaptureDrops(java.util.List<org.domi.furnace.server.entity.ItemEntity> list) {
        var prev = captureDrops;
        captureDrops = list;
        return prev;
    }

    @Override
    public void addCapturedDrop(org.domi.furnace.server.entity.ItemEntity e) { addFreshEntity(e); }

    /** 플레이어 파괴 중인 원인(소유 스레드만 읽고 쓴다). */
    private java.util.UUID experienceTrigger;

    @Override
    public java.util.UUID experienceTrigger() { return experienceTrigger; }

    @Override
    public java.util.UUID setExperienceTrigger(java.util.UUID trigger) {
        java.util.UUID prev = experienceTrigger;
        experienceTrigger = trigger;
        return prev;
    }

    @Override
    public void popExperience(Pos pos, int amount, java.util.UUID trigger) {
        if (!gameRule("doTileDrops")) return;
        awardExperience(pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5, amount, org.domi.furnace.server.entity.ExperienceOrb.BLOCK_BREAK, trigger, null);
    }

    @Override
    public void destroyBlockProgress(int breakerId, Pos pos, int progress) {
        if (gameEvents().wantsBlockBreakProgress()) {
            // Paper: 부수는 엔티티를 찾을 수 있을 때만, 패킷을 보내기 전에
            Object[] breaker = {entities.get(breakerId)};
            if (breaker[0] == null) services().forEachConnectedPlayer(p -> { if (p.entityId() == breakerId) breaker[0] = p; });
            if (breaker[0] != null) gameEvents().blockBreakProgress(dimension(), pos, Math.clamp(progress, 0, 10) / 10.0F, breaker[0]);
        }
        var pkt = new org.domi.furnace.server.net.protocol.play.BlockDestruction(breakerId, pos.x(), pos.y(), pos.z(), progress);
        services().forEachConnectedPlayer(p -> {
            if (p.entityId() == breakerId) return;
            double dx = pos.x() - p.x(), dy = pos.y() - p.y(), dz = pos.z() - p.z();
            if (dx * dx + dy * dy + dz * dz < 1024.0) p.send(pkt);
        });
    }

    // ------------------------------------------------------------------ 이웃 갱신

    @Override
    public void updateNeighborsAt(Pos pos, int sourceBlock, Orientation orientation) {
        neighborUpdater.updateNeighborsAtExceptFromFacing(pos, sourceBlock, -1, orientation);
    }

    /** 그 칸 둘레 여섯 칸 모두 모양 갱신에 반응이 없고 지켜보는 플러그인도 없는가(연쇄 도중이면 거짓). */
    public boolean neighbourShapesQuiet(int x, int y, int z) { return neighborUpdater.quietShapesAround(x, y, z); }

    @Override
    public void updateNeighborsAtExceptFromFacing(Pos pos, int sourceBlock, int skipDir, Orientation orientation) {
        neighborUpdater.updateNeighborsAtExceptFromFacing(pos, sourceBlock, skipDir, orientation);
    }

    @Override
    public void neighborChanged(Pos pos, int sourceBlock, Orientation orientation) { neighborUpdater.neighborChanged(pos, sourceBlock, orientation); }

    @Override
    public void neighborChanged(int state, Pos pos, int sourceBlock, Orientation orientation, boolean moved) {
        neighborUpdater.neighborChanged(state, pos, sourceBlock, orientation, moved);
    }

    @Override
    public void neighborShapeChanged(int dir, int neighborState, Pos pos, Pos neighborPos, int flags, int recursionLeft) {
        neighborUpdater.shapeUpdate(dir, neighborState, pos, neighborPos, flags, recursionLeft);
    }

    @Override
    public void updateNeighbourForOutputSignal(Pos pos, int block) {
        int comparator = blocks.block("minecraft:comparator");
        for (int d : Dir.HORIZONTAL) {
            Pos p = pos.relative(d);
            if (!hasChunkAt(p)) continue;
            int s = getBlockState(p);
            if (blocks.blockOf(s) == comparator) {
                neighborChanged(s, p, block, null, false);
            } else if (BlockBehaviors.of(s).isRedstoneConductor(s, this, p)) {
                p = p.relative(d);
                s = getBlockState(p);
                if (blocks.blockOf(s) == comparator) neighborChanged(s, p, block, null, false);
            }
        }
    }

    // ------------------------------------------------------------------ 예약 틱

    /**
     * 바닐라 LevelAccessor.scheduleTick → createTick(nextSubTickCount) → LevelTicks.schedule: 순번은 먼저 하나 쓰고, 그 칸의 청크(컨테이너)가
     * 로드돼 있지 않으면 예약을 버린다(바닐라 Util.pauseInIde 뒤 return). 그래서 버린 예약도 뒤 예약들의 순번을 하나 민다.
     */
    @Override
    public void scheduleTick(Pos pos, int block, int delay, int priority) {
        long order = subTickCount++;
        int cx = pos.x() >> 4, cz = pos.z() >> 4;
        if (chunk(cx, cz) == null) return;
        blockTicks.schedule(pos, block, levelTime + delay, priority, order);
        markDirty(cx, cz);   // 예약도 청크와 함께 저장한다
    }

    @Override
    public void scheduleFluidTick(Pos pos, int fluidType, int delay) { scheduleFluidTick(pos, fluidType, delay, 0); }

    /** 우선순위 판(바닐라 scheduleTick(pos, Fluid, delay, priority) — 플러그인 NMS 호출, T-204). 서버 유체 코드는 늘 NORMAL(0)이다. */
    public void scheduleFluidTick(Pos pos, int fluidType, int delay, int priority) {
        long order = subTickCount++;
        int cx = pos.x() >> 4, cz = pos.z() >> 4;
        if (chunk(cx, cz) == null) return;
        fluidTicks.schedule(pos, fluidType, levelTime + delay, priority, order);
        markDirty(cx, cz);
    }

    // ------------------------------------------------------------------ 예약 틱 저장(청크 NBT block_ticks·fluid_ticks — SavedTick)

    private static final String[] FLUID_NAMES = {"minecraft:empty", "minecraft:flowing_water", "minecraft:water", "minecraft:flowing_lava", "minecraft:lava"};

    /** 그 청크에 예약이 있는가. */
    public boolean hasChunkTicks(int chunkX, int chunkZ) {
        return blockTicks.hasChunkTicks(chunkX, chunkZ) || fluidTicks.hasChunkTicks(chunkX, chunkZ) || postFluids.count(ChunkPredicateMemo.chunkKey(chunkX, chunkZ)) > 0;
    }

    /**
     * 바뀐 것이 없어도 저장해야 하는 예약이 있는가. 읽거나 저장한 뒤로 넣지도 돌지도 않은 예약은 저장본에 이미 있다. 그런 예약의 남은 틱은
     * 저장본에 적힌 값으로 돌아간다 — 바닐라도 예약만 남은 청크는 저장하지 않고(ChunkMap.save 의 isUnsaved), 틱 범위에 든 적 없는 청크의 남은 틱은
     * 줄지 않는다(LevelChunkTicks.pendingTicks). 읽은 채로 남은 후처리 표시도 저장본에 이미 있다.
     */
    public boolean hasUnsavedTicks(int chunkX, int chunkZ) {
        return blockTicks.hasUnsavedTicks(chunkX, chunkZ) || fluidTicks.hasUnsavedTicks(chunkX, chunkZ) || postFluids.hasUnsaved(ChunkPredicateMemo.chunkKey(chunkX, chunkZ));
    }

    /** 그 청크의 예약이 지금 저장본에 있는 그대로다 — 저장본을 떠 넘긴 직후에 부른다(저장이 실패하면 청크가 다시 dirty 가 된다). */
    public void markTicksStored(int chunkX, int chunkZ) {
        blockTicks.markStored(chunkX, chunkZ);
        fluidTicks.markStored(chunkX, chunkZ);
        postFluids.markStored(ChunkPredicateMemo.chunkKey(chunkX, chunkZ));
    }

    /**
     * 그 청크의 예약을 NBT 목록 둘(block_ticks, fluid_ticks)로 쓴다 — 칸마다 {i: 종류 id, x, y, z, t: 남은 틱, p: 우선순위}.
     * 아직 돌리지 않은 바닐라 후처리 표시는 읽은 모양 그대로 PostProcessing 에 쓴다.
     * remove 면 예약을 꺼낸다(청크를 내릴 때).
     */
    public void saveChunkTicks(int chunkX, int chunkZ, org.domi.furnace.server.net.io.nbt.NbtCompound root, boolean remove) {
        var bt = remove ? blockTicks.removeChunk(chunkX, chunkZ) : blockTicks.chunkTicks(chunkX, chunkZ);
        var ft = remove ? fluidTicks.removeChunk(chunkX, chunkZ) : fluidTicks.chunkTicks(chunkX, chunkZ);
        var post = postFluids.cells(chunkX, chunkZ, levelTime + POST_PROCESS_T);
        var marks = postFluids.rawMarks(chunkX, chunkZ, minBuildHeight() >> 4, maxBuildHeight() - minBuildHeight() >> 4);
        if (remove) postFluids.removeChunk(chunkX, chunkZ);
        if (!post.isEmpty()) {
            var all = new java.util.ArrayList<BlockTicks.Scheduled>(post.size() + ft.size());
            all.addAll(post);
            all.addAll(ft);
            ft = all;
        }
        root.putList("block_ticks", tickList(bt, false));
        root.putList("fluid_ticks", tickList(ft, true));
        if (marks != null) root.putList(POST_PROCESSING, marks);
        else root.tags().remove(POST_PROCESSING);
    }

    /** 청크 NBT 의 후처리 표시. 표시가 남은 청크에만 있다(빈 목록은 저장할 때 코덱이 채운다). */
    public static final String POST_PROCESSING = "PostProcessing";

    /** 그 청크 NBT 에 레벨로 옮길 예약·후처리 표시가 있는가. */
    public static boolean hasStoredTicks(org.domi.furnace.server.net.io.nbt.NbtCompound root) {
        return root != null && (root.contains("block_ticks") || root.contains("fluid_ticks") || root.contains(POST_PROCESSING));
    }

    /** 청크 NBT 에서 예약·후처리 표시를 뺀다. */
    public static void dropStoredTicks(org.domi.furnace.server.net.io.nbt.NbtCompound root) {
        root.tags().remove("block_ticks");
        root.tags().remove("fluid_ticks");
        root.tags().remove(POST_PROCESSING);
    }

    /** 청크 NBT 의 예약 자리인가. */
    public static boolean isTickList(String key) { return key.equals("block_ticks") || key.equals("fluid_ticks") || key.equals(POST_PROCESSING); }

    /** 저장본에 이미 실은 그 청크의 예약을 버린다(청크를 내릴 때). */
    public void dropChunkTicks(int chunkX, int chunkZ) {
        blockTicks.removeChunk(chunkX, chunkZ);
        fluidTicks.removeChunk(chunkX, chunkZ);
        postFluids.removeChunk(chunkX, chunkZ);
    }

    private org.domi.furnace.server.net.io.nbt.NbtList tickList(java.util.List<BlockTicks.Scheduled> ticks, boolean fluid) {
        var list = new org.domi.furnace.server.net.io.nbt.NbtList(ticks.isEmpty() ? org.domi.furnace.server.net.io.nbt.NbtIo.TAG_END
                : org.domi.furnace.server.net.io.nbt.NbtIo.TAG_COMPOUND);
        for (BlockTicks.Scheduled s : ticks) {
            Pos p = Pos.of(s.pos());
            var e = new org.domi.furnace.server.net.io.nbt.NbtCompound();
            e.putString("i", fluid ? FLUID_NAMES[s.type()] : blocks.name(s.type()));
            e.putInt("x", p.x());
            e.putInt("y", p.y());
            e.putInt("z", p.z());
            e.putInt("t", (int) (s.triggerTick() - levelTime));
            e.putInt("p", s.priority());
            list.add(e);
        }
        return list;
    }

    /**
     * 불러온 청크 NBT 의 예약을 다시 건다 — 모르는 종류는 건너뛴다. 읽은 목록은 지운다.
     * 적재 중인 청크의 것이라 로드 여부를 보지 않고 바로 건다(scheduleTick 의 "청크가 없으면 버림"을 타지 않는다).
     * 순번은 바닐라 LevelChunkTicks.unpack 그대로 목록마다 -n, -n+1, …, -1(n = 읽은 예약 수)이고 레벨 순번 카운터는 쓰지 않는다 —
     * 같은 (시각, 우선순위)이면 불러온 예약이 이미 있던 예약보다 먼저 돈다. 바닐라 SavedTick.loadTickList·loadTick 처럼 그 청크 밖 칸의 예약은 버리고,
     * 우선순위는 TickPriority.byValue 로 -3..3 에 가둔다.
     */
    public void loadChunkTicks(org.domi.furnace.server.net.io.nbt.NbtCompound root, int chunkX, int chunkZ) {
        if (root == null) return;
        for (String key : new String[] {"block_ticks", "fluid_ticks"}) {
            if (!(root.tags().get(key) instanceof org.domi.furnace.server.net.io.nbt.NbtList list)) continue;
            boolean fluid = key.equals("fluid_ticks");
            java.util.List<Object[]> read = new java.util.ArrayList<>();   // SavedTick.loadTickList: 종류를 아는 것만
            for (Object o : list.items()) {
                if (!(o instanceof org.domi.furnace.server.net.io.nbt.NbtCompound e)) continue;
                String id = e.contains("i") ? e.getString("i") : null;
                int type = -1;
                if (fluid) {
                    for (int i = 1; i < FLUID_NAMES.length; i++) if (FLUID_NAMES[i].equals(id)) type = i;
                } else if (id != null) {
                    type = blocks.block(id);
                }
                if (type < 0) continue;
                Pos p = new Pos(e.getIntOr0("x"), e.getIntOr0("y"), e.getIntOr0("z"));
                if (p.x() >> 4 != chunkX || p.z() >> 4 != chunkZ) continue;
                if (fluid && e.getIntOr0("t") == POST_PROCESS_T) {
                    postFluids.add(p, type);
                    continue;
                }
                read.add(new Object[] {p, type, e.getIntOr0("t"), Math.max(-3, Math.min(3, e.getIntOr0("p")))});
            }
            long order = -read.size();
            for (Object[] r : read) {
                (fluid ? fluidTicks : blockTicks).schedule((Pos) r[0], (int) r[1], levelTime + (int) r[2], (int) r[3], order++);
            }
            root.tags().remove(key);
        }
        if (root.tags().remove(POST_PROCESSING) instanceof org.domi.furnace.server.net.io.nbt.NbtList sections) loadPostProcessing(sections, chunkX, chunkZ);
        markTicksStored(chunkX, chunkZ);   // 새로 만든 청크는 그 자체가 저장 대상이다
    }

    /** ChunkSerializer.read 의 PostProcessing: i 번째 목록이 아래에서 i 번째 구역, 값은 x | y << 4 | z << 8 (ProtoChunk.unpackOffsetCoordinates). */
    private void loadPostProcessing(org.domi.furnace.server.net.io.nbt.NbtList sections, int chunkX, int chunkZ) {
        int y0 = minBuildHeight(), n = Math.min(sections.size(), maxBuildHeight() - y0 >> 4);
        for (int i = 0; i < n; i++) {
            if (!(sections.items().get(i) instanceof org.domi.furnace.server.net.io.nbt.NbtList marks)) continue;
            for (Object o : marks.items()) {
                if (!(o instanceof Short s)) continue;
                postFluids.add(new Pos((chunkX << 4) + (s & 15), y0 + (i << 4) + (s >> 4 & 15), (chunkZ << 4) + (s >> 8 & 15)), PostFluidCells.RAW);
            }
        }
    }

    /**
     * LevelChunk.postProcessGeneration 의 한 칸: 유체가 있으면 흘리고, 유체 블록이 아니면 이웃에 맞춰 모양을 고친다(깃발 20).
     * 바닐라는 이 일을 마친 청크만 클라이언트에 보내지만 여기서는 이미 보냈을 수 있어, 바뀐 칸은 변경 방송에 넣는다.
     */
    private void postProcessMark(Pos pos) {
        int s = getBlockState(pos), f = getFluidState(pos);
        if (Fluids.type(f) != 0) FluidTicker.tick(this, pos, f);
        if (B.behavior(s) instanceof org.domi.furnace.server.block.types.LiquidBlock) return;
        int shaped = B.updateFromNeighbourShapes(s, this, pos), before = getBlockState(pos);
        setBlock(pos, shaped, UPDATE_KNOWN_SHAPE | UPDATE_INVISIBLE);
        if (getBlockState(pos) != before) markChanged(pos);
    }

    @Override
    public boolean hasScheduledTick(Pos pos, int block) { return blockTicks.hasScheduledTick(pos, block); }

    @Override
    public boolean willTickThisTick(Pos pos, int block) { return blockTicks.willTickThisTick(pos, block); }

    /** 유체 예약이 있는가(바닐라 getFluidTicks().hasScheduledTick — 종류는 유체 종류 0..4). */
    public boolean hasScheduledFluidTick(Pos pos, int fluidType) { return fluidTicks.hasScheduledTick(pos, fluidType); }

    /** 이번 틱에 돌 유체 예약인가(바닐라 getFluidTicks().willTickThisTick). */
    public boolean willFluidTickThisTick(Pos pos, int fluidType) { return fluidTicks.willTickThisTick(pos, fluidType); }

    /** 그 청크의 예약 가운데 술어가 참인 것을 버린다(바닐라 LevelChunkTicks.removeIf). */
    public int removeChunkTicks(int chunkX, int chunkZ, boolean fluid, java.util.function.Predicate<BlockTicks.Scheduled> remove) {
        int n = (fluid ? fluidTicks : blockTicks).removeIf(chunkX, chunkZ, remove);
        if (n > 0) markDirty(chunkX, chunkZ);
        return n;
    }

    /** 유체 예약 틱 저장소(블록은 {@link #blockTicks()}). */
    public BlockTicks fluidTicks() { return fluidTicks; }

    /** 이 레벨의 예약 틱 수(바닐라 LevelTicks#count) — 주인 스레드. */
    public int scheduledTickCount(boolean fluid) { return (fluid ? fluidTicks : blockTicks).size(); }

    /** 레벨 틱의 블록 틱 → 유체 틱(바닐라 ServerLevel.tick 순서). 지역 시계를 한 틱 진행한다. 모든 청크가 틱 범위다. */
    public void runScheduledTicks() { runScheduledTicks(null); }

    /**
     * chunkTicking(청크 키 (x << 32 | z), null 이면 모두)이 참인 청크의 예약만 돌린다 — 바닐라 LevelTicks 의 술어
     * ServerLevel.isPositionTickingWithEntitiesLoaded. 범위 밖 청크의 예약은 남아 있다가 범위에 들면 돈다.
     */
    public void runScheduledTicks(java.util.function.LongPredicate chunkTicking) { runScheduledTicks(chunkTicking, BlockTicks.NO_EPOCH); }

    /** rangeEpoch: chunkTicking 의 세대({@link BlockTicks#tick(long, int, java.util.function.LongPredicate, long, BlockTicks.Ticker)}). */
    protected void runScheduledTicks(java.util.function.LongPredicate chunkTicking, long rangeEpoch) {
        long now = ++levelTime;
        BlockTicks.Ticker flow = (pos, type) -> {
            int f = getFluidState(pos);
            if (Fluids.type(f) == type) FluidTicker.tick(this, pos, f);
        };
        // 바닐라는 청크가 틱을 받기 직전에 후처리를 끝낸다 — 받침 모래·자갈이 떨어지기 전에 흘러야 무한 수원이 같은 자리에 생긴다
        if (!postFluids.isEmpty()) postFluids.run(chunkTicking == null ? null : postProcessRange(chunkTicking), rangeEpoch, (pos, type) -> {
            if (type == PostFluidCells.RAW) postProcessMark(pos);
            else flow.tick(pos, type);
        });
        handlingTick = true;
        blockTicks.tick(now, 65536, chunkTicking, rangeEpoch, (pos, type) -> {
            int s = getBlockState(pos);
            if (blocks.blockOf(s) != type) return;
            BlockBehavior b = BlockBehaviors.at(this, pos, s);
            var hook = VanillaBlockHooks.of(b, s);   // 플러그인 BlockHooks(등록이 없으면 null)
            if (hook == null || !hook.scheduledTick(this, pos, s)) b.tick(s, this, pos, random);
        });
        fluidTicks.tick(now, 65536, chunkTicking, rangeEpoch, flow);
        handlingTick = false;
    }

    public BlockTicks blockTicks() { return blockTicks; }

    /**
     * 후처리할 칸을 돌릴 청크. 바닐라는 청크가 BLOCK_TICKING 단계에 오를 때 흘리고, 그 단계는 시야가 정한다(시뮬레이션 거리와 무관) — 레벨이
     * 범위를 아는 {@link org.domi.furnace.server.world.RegionLevel} 이 바꾼다.
     */
    protected java.util.function.LongPredicate postProcessRange(java.util.function.LongPredicate chunkTicking) { return chunkTicking; }

    /** 그 청크(키 x << 32 | z)에 남은 후처리 칸 수. */
    protected int postFluidCount(long chunkKey) { return postFluids.count(chunkKey); }

    // ------------------------------------------------------------------ 무작위 틱·날씨(바닐라 ServerLevel.tickChunk)

    /** Util.shuffle(list, level.random): 뒤에서부터 nextInt(i) 자리와 바꾼다(ServerChunkCache.tickChunks 의 청크 순서). */
    protected void shuffle(long[] a, int n) {
        for (int i = n; i > 1; i--) {
            int j = random.nextInt(i);
            long t = a[i - 1];
            a[i - 1] = a[j];
            a[j] = t;
        }
    }

    /** 피뢰침 POI 찾기 반경(바닐라 128). region 한정 읽기라 기본 region 띠(129블록) 안이어야 한다 — RegionBandRadiusTest. */
    public static final int LIGHTNING_ROD_SEARCH_RADIUS = 128;

    /**
     * ServerLevel.findLightningTargetAround: 피뢰침 → 하늘이 보이는 생물 하나 → 지표.
     * 피뢰침: findLightningRod — 반경 128 의 LIGHTNING_ROD POI 중 WORLD_SURFACE 바로 아래 칸인 가장 가까운 것의 위 칸.
     */
    private Pos findLightningTargetAround(Pos pos) { return findLightningTargetAround(pos, false); }

    /** ServerLevel.findLightningRod(pos): pos 의 열 MOTION_BLOCKING 높이 칸에서 찾은 피뢰침의 위 칸, 없으면 null(Paper World#findLightningRod). */
    public Pos findLightningRod(Pos pos) {
        Pos top = new Pos(pos.x(), getMotionBlockingHeight(pos.x(), pos.z()), pos.z());
        return findLightningRodAt(top);
    }

    private Pos findLightningRodAt(Pos top) {
        Pos rod = poiManager.findClosest(t -> t == org.domi.furnace.server.world.poi.PoiTypes.LIGHTNING_ROD,
                p -> p.y() == getWorldSurfaceHeight(p.x(), p.z()) - 1, top, LIGHTNING_ROD_SEARCH_RADIUS, org.domi.furnace.server.world.poi.PoiManager.Occupancy.ANY);
        return rod == null ? null : rod.above(1);
    }

    /** ServerLevel.findLightningTargetAround(pos, noFallback): noFallback 이면 피뢰침·생물이 없을 때 지표 대신 null. */
    public Pos findLightningTargetAround(Pos pos, boolean noFallback) {
        Pos top = new Pos(pos.x(), getMotionBlockingHeight(pos.x(), pos.z()), pos.z());
        Pos rod = findLightningRodAt(top);
        if (rod != null) return rod;
        org.domi.furnace.server.entity.AABB box = new org.domi.furnace.server.entity.AABB(top.x(), top.y(), top.z(), top.x() + 1, maxBuildHeight() + 1, top.z() + 1).inflate(3.0);
        var list = new java.util.ArrayList<Pos>();
        for (var e : getEntitiesOfClass(org.domi.furnace.server.entity.LivingEntity.class, box, t -> t.isAlive() && canSeeSky(t.blockPosition()))) list.add(e.blockPosition());
        forEachPlayerIn(box, p -> { if (p.isAlive() && canSeeSky(p.blockPosition())) list.add(p.blockPosition()); });
        if (!list.isEmpty()) return list.get(random.nextInt(list.size()));
        if (noFallback) return null;
        if (top.y() == minBuildHeight() - 1) top = top.above(2);
        return top;
    }

    /** Level.getBlockRandomPos(x, y, z, 15): randValue = randValue·3 + 1013904223, 그 >> 2 의 비트로 칸 안 위치. */
    Pos blockRandomPos(int x, int y, int z) {
        randValue = randValue * 3 + 1013904223;
        int i = randValue >> 2;
        return new Pos(x + (i & 15), y + (i >> 16 & 15), z + (i >> 8 & 15));
    }

    /** ServerLevel.tickThunder(chunk): 천둥 치는 비에서 드물게 번개(때로 해골 말 덫). */
    public void tickThunder(int chunkX, int chunkZ) {
        int x0 = chunkX << 4, z0 = chunkZ << 4;
        boolean raining = isRaining();
        var values = game();
        int thunder = values.bool(GameKeys.DISABLE_THUNDER) ? 0 : values.i(GameKeys.THUNDER_CHANCE);
        if (raining && isThundering() && thunder > 0 && random.nextInt(thunder) == 0) {
            Pos strike = findLightningTargetAround(blockRandomPos(x0, 0, z0));
            if (isRainingAt(strike)) {
                var diff = getCurrentDifficultyAt(strike);
                double horseChance = game().d(org.domi.furnace.server.config.game.GameKeys.SKELETON_HORSE_CHANCE);   // -1 = 바닐라 0.01
                boolean trap = gameRule("doMobSpawning") && random.nextDouble() < diff.effectiveDifficulty() * (horseChance < 0 ? 0.01 : horseChance)
                        && !B.is(getBlockState(strike.below()), "lightning_rod");
                if (trap) {
                    var horse = new org.domi.furnace.server.entity.SkeletonHorse(this, nextEntityId());
                    horse.setTrap(true);
                    horse.setAge(0);
                    horse.setPos(strike.x(), strike.y(), strike.z());
                    addFreshEntity(horse.spawnReason("LIGHTNING"));
                }
                var bolt = new org.domi.furnace.server.entity.LightningBolt(this, nextEntityId());
                bolt.moveTo(strike.x() + 0.5, strike.y(), strike.z() + 0.5, 0.0F, 0.0F);
                bolt.setVisualOnly(trap);
                strikeLightning(bolt, org.domi.furnace.server.plugin.GameEvents.LIGHTNING_WEATHER);
            }
        }
    }

    /**
     * ServerLevel.tickChunk(chunk, randomTickSpeed): 얼음·눈(randomTickSpeed 번, 1/48 로 강수 칸 하나) →
     * 무작위 틱(무작위 틱 받는 섹션마다 randomTickSpeed 칸: 블록 randomTick, 그 유체 randomTick).
     */
    public void tickChunk(int chunkX, int chunkZ, int randomTickSpeed) {
        ChunkColumn col = chunk(chunkX, chunkZ);
        if (col == null) return;
        int x0 = chunkX << 4, z0 = chunkZ << 4;
        var values = game();
        if (!values.bool(GameKeys.DISABLE_ICE_AND_SNOW)) {   // Paper environment.disable-ice-and-snow
            for (int l = 0; l < randomTickSpeed; l++) {
                if (random.nextInt(48) == 0) tickPrecipitation(col, blockRandomPos(x0, 0, z0));
            }
        }
        if (randomTickSpeed <= 0) return;
        randomTickSections(col, x0, z0, randomTickSpeed);
        if (col.hasCustomBlocks()) {   // 사용자 블록 무작위 틱: 레벨 난수를 쓰지 않는 따로 된 길(바닐라 난수 차례는 그대로)
            var custom = CustomBlockHooks.get();
            if (custom != null) custom.randomTicks(this, col, x0, z0, randomTickSpeed);
        }
    }

    /**
     * tickChunk 의 구역 무작위 틱: 무작위 틱 받는 구역마다 randomTickSpeed 칸. 컬럼 마스크(T-053)로 꺼진 구역(센 값 0 — 원래도
     * isRandomlyTicking 이 거짓)을 건너뛰고, 구역 안에서는 덩어리 비트(ChunkColumn.randomTickCells)로 틱 받을 칸이 없는 자리를 블록을 읽지 않고 넘긴다. 마스크는 구역마다 새로 읽어 앞 구역의 틱이 켠 뒤 구역도 같은 틱에 돈다(옛 루프와 같음).
     */
    void randomTickSections(ChunkColumn col, int x0, int z0, int randomTickSpeed) {
        ChunkSection[] sections = col.sections();
        var game = game();
        boolean scaled = RandomTickRates.scaled(game);
        assert col.randomTickMaskCovers() : "무작위 틱 구역 마스크가 무작위 틱 받는 구역을 놓침";
        for (int si = col.nextRandomTickingSection(0); si < sections.length; si = col.nextRandomTickingSection(si + 1)) {
            if (!col.randomTickCellsKnown(si) && (sections[si] == null || !sections[si].isRandomlyTicking())) continue;   // 아는 구역은 마스크 비트가 곧 답이다
            int y0 = col.minY() + (si << 4);
            for (int n = 0; n < randomTickSpeed; n++) {
                randValue = randValue * 3 + 1013904223;   // blockRandomPos 와 같은 칸 — 칸을 만들기 전에 거른다
                int i = randValue >> 2;
                // 앞 칸의 틱이 이 구역에 블록을 놓을 수 있어 칸마다 다시 읽는다
                if ((col.randomTickCells(si) >>> ((i >> 18 & 3) << 4 | (i >> 10 & 3) << 2 | i >> 2 & 3) & 1) == 0) {
                    assert !ticksRandomly(col, sections[si], new Pos(x0 + (i & 15), y0 + (i >> 16 & 15), z0 + (i >> 8 & 15))) : "덩어리 비트가 무작위 틱 받는 칸을 놓침";
                    continue;
                }
                Pos p = new Pos(x0 + (i & 15), y0 + (i >> 16 & 15), z0 + (i >> 8 & 15));
                // 칸마다 다시 읽는다: 빛 작업 모드(T-064)에서 앞 칸의 randomTick 이 얼린 구역에 쓰면 컬럼은 복사본으로 갈아 끼운다 — 옛 객체는 낡았다
                // (바닐라는 같은 객체가 그 자리에서 바뀐다)
                int st = sections[si].getBlock(p.x() - x0, p.y() - y0, p.z() - z0);
                BlockBehavior b = BlockBehaviors.at(this, p, st);   // 사용자 블록(바탕 상태가 무작위 틱 받는 블록이어도)은 바닐라 무작위 틱을 받지 않는다
                if (!scaled) {
                    randomTickCell(p, st, b);
                    continue;
                }
                if (!b.isRandomlyTicking(st) && !Fluids.isLava(b.getFluidState(st))) continue;
                for (int left = RandomTickRates.runs(game, st, random), block = B.block(st); left > 0; left--) {
                    randomTickCell(p, st, b);
                    if (left == 1) break;
                    st = sections[si].getBlock(p.x() - x0, p.y() - y0, p.z() - z0);   // 자란 만큼 상태가 바뀐다. 다른 블록이 됐으면 그만
                    if (B.block(st) != block) break;
                    b = BlockBehaviors.at(this, p, st);
                }
            }
        }
    }

    /** 단언용: 그 칸이 무작위 틱(블록 또는 용암)을 받는가. */
    private boolean ticksRandomly(ChunkColumn col, ChunkSection sec, Pos p) {
        int st = sec.getBlock(p.x() & 15, p.y() - col.minY() & 15, p.z() & 15);
        BlockBehavior b = BlockBehaviors.at(this, p, st);
        return b.isRandomlyTicking(st) || Fluids.isLava(b.getFluidState(st));
    }

    private void randomTickCell(Pos p, int st, BlockBehavior b) {
        if (b.isRandomlyTicking(st)) {
            var hook = VanillaBlockHooks.of(b, st);
            if (hook == null || !hook.randomTick(this, p, st)) b.randomTick(st, this, p, random);
        }
        int f = b.getFluidState(st);
        if (Fluids.isLava(f)) FluidTicker.randomTick(this, p, f, random);
    }

    /**
     * ServerLevel.tickPrecipitation(pos): MOTION_BLOCKING 높이 칸(위)·그 아래 칸 — 아래가 얼 수 있으면 얼음, 비가 오면 위에 눈을 쌓고
     * (게임룰 snowAccumulationHeight 까지), 아래 칸 블록에 그 강수를 알린다(가마솥).
     */
    void tickPrecipitation(ChunkColumn col, Pos pos) {
        Pos top = new Pos(pos.x(), col.motionBlockingBlockY(pos.x() & 15, pos.z() & 15) + 1, pos.z());
        Pos below = top.below();
        var climate = org.domi.furnace.server.world.BiomeWeather.of(services().biomeAt(top.x(), top.y(), top.z()));
        if (shouldFreeze(climate, below)) B.form(this, below, blocks.defaultState("minecraft:ice"), UPDATE_ALL);   // 플러그인 BlockFormEvent
        if (isRaining()) {
            int max = gameRuleInt("snowAccumulationHeight");
            if (max > 0 && shouldSnow(climate, top)) {
                int s = getBlockState(top);
                if (blocks.blockOf(s) == SNOW) {
                    Prop layers = blocks.prop("layers");
                    int j = layers.intValue(s);
                    if (j < Math.min(max, 8)) {
                        int more = layers.withInt(s, j + 1);
                        pushEntitiesUp(s, more, top);
                        B.form(this, top, more, UPDATE_ALL);   // 플러그인 BlockFormEvent
                    }
                } else {
                    B.form(this, top, blocks.defaultState(SNOW), UPDATE_ALL);   // 플러그인 BlockFormEvent
                }
            }
            String precip = climate.precipitationAt(below.x(), below.y(), below.z(), seaLevel());
            if (!precip.equals(org.domi.furnace.server.world.BiomeWeather.NONE)) {
                int s = getBlockState(below);
                BlockBehaviors.of(s).handlePrecipitation(s, this, below, precip);
            }
        }
    }

    private final int SNOW = blocks.block("minecraft:snow"), WATER_BLOCK = blocks.block("minecraft:water");

    /** Biome.shouldFreeze(level, pos, true): 따뜻하지 않고 블록빛 < 10, 물 원천 블록이며 네 옆이 모두 물은 아님(가장자리). */
    private boolean shouldFreeze(org.domi.furnace.server.world.BiomeWeather.Climate c, Pos pos) {
        if (c.warmEnoughToRain(pos.x(), pos.y(), pos.z(), seaLevel())) return false;
        if (pos.y() < minBuildHeight() || pos.y() >= maxBuildHeight() || getBlockLight(pos) >= 10) return false;
        int s = getBlockState(pos);
        if (blocks.blockOf(s) != WATER_BLOCK || !Fluids.isWaterSource(getFluidState(pos))) return false;
        boolean surrounded = isWaterAt(pos.west()) && isWaterAt(pos.east()) && isWaterAt(pos.north()) && isWaterAt(pos.south());
        return !surrounded;
    }

    /** Biome.shouldSnow(level, pos): 따뜻하지 않고 블록빛 < 10, 공기나 눈이며 눈이 살 수 있는 칸. */
    private boolean shouldSnow(org.domi.furnace.server.world.BiomeWeather.Climate c, Pos pos) {
        if (c.warmEnoughToRain(pos.x(), pos.y(), pos.z(), seaLevel())) return false;
        if (pos.y() < minBuildHeight() || pos.y() >= maxBuildHeight() || getBlockLight(pos) >= 10) return false;
        int s = getBlockState(pos);
        if (!info.isAir(s) && blocks.blockOf(s) != SNOW) return false;
        int snow = blocks.defaultState(SNOW);
        return BlockBehaviors.of(snow).canSurvive(snow, this, pos);
    }

    public long levelTime() { return levelTime; }

    @Override
    public RedstoneTorchToggles redstoneTorchToggles() { return torchToggles; }

    // ------------------------------------------------------------------ region 합치기·나누기

    /** 다른 레벨의 자료를 모두 흡수한다(그 레벨은 버려진다). 예약 틱은 두 지역 시계 차이만큼 보정한다. */
    public void absorb(ChunkLevel other) {
        long offset = levelTime - other.levelTime;
        other.blockTicks.moveTo(blockTicks, k -> true, offset);
        other.fluidTicks.moveTo(fluidTicks, k -> true, offset);
        other.postFluids.moveTo(postFluids, k -> true);
        subTickCount = Math.max(subTickCount, other.subTickCount);
        for (var e : other.changed.entrySet()) changed.computeIfAbsent(e.getKey(), k -> new SectionChanges()).addAll(e.getValue());
        other.changed.clear();
        other.lastChanged = null;
        blockEvents.addAll(other.blockEvents);
        other.blockEvents.clear();
        blockEntityTickers.addAll(other.blockEntityTickers);
        blockEntityTickers.addAll(other.pendingTickers);
        other.blockEntityTickers.clear();
        extraTickers.addAll(other.extraTickers);
        other.extraTickers.clear();
        other.pendingTickers.clear();
        for (Entity e : other.entities.all()) e.setLevel(this);
        entities.absorb(other.entities);
        absorbSeenIndex(other);
        raids.absorb(other.raids, this);
        torchToggles.absorb(other.torchToggles);
        // 빛: 틱 사이에 놓인 블록의 미처리 검사와 방송 전 빛 변경은 합친 쪽이 이어받는다(안 옮기면 빛이 계산·방송되지 않는다).
        // 빛 작업 모드면 둘 다 먼저 끝까지 계산한다(도는 묶음은 옮기지 않는다 — 아직 각자 청크를 가진 지금).
        if (asyncLight()) {
            drainLight();
            other.drainLight();
        }
        if (other.lightEngine != null && other.lightEngine.hasWork()) other.lightEngine.moveChecksTo(lightEngine(), p -> true);
        if (other.lightEngine != null) other.lightEngine.moveHeldTo(lightEngine(), p -> true);   // 붙잡힌 검사(T-197)도 함께
        for (var e : other.lightChanges.entrySet()) {
            lightChanges.merge(e.getKey(), e.getValue(), org.domi.furnace.server.light.LightMarks::or);
        }
        other.lightChanges.clear();
        lightWorld.resetLast();
    }

    /** 청크 조건(청크 x, z)에 맞는 자료를 target 으로 옮긴다. target 은 이 레벨의 시계를 이어받는다. */
    public void splitTo(ChunkLevel target, ChunkFilter inTarget) {
        target.levelTime = levelTime;
        target.subTickCount = subTickCount;
        java.util.function.LongPredicate byPos = packed -> {
            Pos p = Pos.of(packed);
            return inTarget.test(p.x() >> 4, p.z() >> 4);
        };
        java.util.function.LongPredicate byChunk = key -> inTarget.test((int) (key >> 32), (int) key);   // ChunkPredicateMemo.chunkKey
        blockTicks.moveTo(target.blockTicks, byChunk, 0);
        fluidTicks.moveTo(target.fluidTicks, byChunk, 0);
        postFluids.moveTo(target.postFluids, byChunk);
        lastChanged = null;
        var it = changed.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            long key = e.getKey();
            int cx = (int) (key >> 42), cz = (int) (key << 22 >> 42);
            if (inTarget.test(cx, cz)) {
                target.changed.put(key, e.getValue());
                it.remove();
            }
        }
        for (var list : java.util.List.of(blockEntityTickers, pendingTickers)) {
            var tit = list.iterator();
            while (tit.hasNext()) {
                BlockEntity be = tit.next();
                if (inTarget.test(be.pos().x() >> 4, be.pos().z() >> 4)) {
                    target.blockEntityTickers.add(be);
                    tit.remove();
                }
            }
        }
        extraTickers.removeIf(t -> {
            Pos p = t.pos();
            if (!inTarget.test(p.x() >> 4, p.z() >> 4)) return false;
            target.extraTickers.add(t);
            return true;
        });
        for (Entity e : entities.splitTo(target.entities, inTarget::test)) {
            e.setLevel(target);
            if (e.tracker != null) target.adoptTracker(e);
        }
        raids.splitTo(target.raids, target, inTarget);
        torchToggles.splitTo(target.torchToggles, byPos);
        var bit = blockEvents.iterator();
        while (bit.hasNext()) {
            BlockEventData ev = bit.next();
            if (inTarget.test(ev.x() >> 4, ev.z() >> 4)) {
                target.blockEvents.add(ev);
                bit.remove();
            }
        }
        // 빛: 청크가 target 쪽인 미처리 검사와 방송 전 빛 변경(키 = sx<<32 | sz). 빛 작업 모드면 나누기 전에(주인을 바꾸기 전에)
        // settleLightBeforeSplit 으로 끝까지 계산해 두었다 — 도는 묶음·새 청크 빛 켜기는 남아 있지 않다.
        assert lightBatch == null : "빛 작업이 남은 채 나눔";
        if (lightEngine != null && lightEngine.hasWork()) {
            lightEngine.moveChecksTo(target.lightEngine(),
                    p -> inTarget.test(org.domi.furnace.server.light.LightEngine.px(p) >> 4, org.domi.furnace.server.light.LightEngine.pz(p) >> 4));
        }
        if (lightEngine != null) {
            lightEngine.moveHeldTo(target.lightEngine(),
                    p -> inTarget.test(org.domi.furnace.server.light.LightEngine.px(p) >> 4, org.domi.furnace.server.light.LightEngine.pz(p) >> 4));
        }
        var lit = lightChanges.entrySet().iterator();
        while (lit.hasNext()) {
            var e = lit.next();
            if (inTarget.test((int) (e.getKey() >> 32), (int) (long) e.getKey())) {
                target.lightChanges.merge(e.getKey(), e.getValue(), org.domi.furnace.server.light.LightMarks::or);
                lit.remove();
            }
        }
        lightWorld.resetLast();   // 옮겨 비운 lightChanges 때문에 방송이 안 돌면 섹션 기억이 낡는다
    }

    /** 청크 좌표 조건. */
    @FunctionalInterface
    public interface ChunkFilter {
        boolean test(int chunkX, int chunkZ);
    }

    // ------------------------------------------------------------------ 엑스레이 막기(드러난 칸 다시 보내기)

    /** 이 월드의 엑스레이 막기(꺼져 있으면 null). */
    protected org.domi.furnace.server.world.AntiXray antiXray() { return null; }

    /** 칸이 막힌 블록에서 뚫린 블록으로 바뀌었으면 둘레의 가려 보낸 칸을 틱 끝에 진짜로 다시 보낸다(Paper onBlockChange). */
    private void antiXrayBlockChanged(org.domi.furnace.server.world.AntiXray x, ChunkColumn col, Pos pos, int old, int state) {
        if (pos.y() > x.updateMaxY()) return;
        if (org.domi.furnace.server.world.AntiXray.looksActive()) {
            // 옛 칸이 어떻게 보였는지는 이미 모른다 — 막혀 있던 것으로 본다
            if (x.solid(CustomBlockHooks.clientState(col, pos.x() & 15, pos.y(), pos.z() & 15, state))) return;
        } else if (!x.solid(old) || x.solid(state)) {
            return;
        }
        antiXrayReveal(x, pos);
    }

    /** 플레이어가 칸을 때리기 시작·그만뒀다(Paper onPlayerLeftClickBlock): 부수기 전에 둘레를 미리 진짜로 보낸다. */
    @Override
    public void antiXrayLeftClick(Pos pos) {
        var x = antiXray();
        if (x != null && pos.y() <= x.updateMaxY()) antiXrayReveal(x, pos);
    }

    private void antiXrayReveal(org.domi.furnace.server.world.AntiXray x, Pos pos) {
        int r = x.radius();
        for (int dy = -r; dy <= r; dy++) {
            int y = pos.y() + dy;
            if (isOutsideBuildHeight(y)) continue;
            int rz = r - Math.abs(dy);
            for (int dz = -rz; dz <= rz; dz++) {
                int rx = rz - Math.abs(dz);
                for (int dx = -rx; dx <= rx; dx++) {
                    if ((dx | dy | dz) == 0) continue;
                    int bx = pos.x() + dx, bz = pos.z() + dz;
                    ChunkColumn col = chunk(bx >> 4, bz >> 4);
                    if (col != null && x.hides(col.getBlock(bx & 15, y, bz & 15))) markChanged(new Pos(bx, y, bz));
                }
            }
        }
    }

    // ------------------------------------------------------------------ 변경 방송(바닐라 ChunkHolder.blockChanged / broadcastChanges)

    /** 마지막에 표시한 구역 — 한 번에 많은 칸이 바뀌면 거의 늘 같은 구역이다. changed 에서 무엇이든 빠지면 비운다. */
    private SectionChanges lastChanged;
    private long lastChangedKey;

    protected final void markChanged(Pos pos) {
        int cx = pos.x() >> 4, cz = pos.z() >> 4, sy = pos.y() >> 4;
        long key = ((long) cx & 0x3FFFFF) << 42 | ((long) cz & 0x3FFFFF) << 20 | (long) sy & 0xFFFFF;
        short local = (short) ((pos.x() & 15) << 8 | (pos.z() & 15) << 4 | pos.y() & 15);
        SectionChanges c = lastChanged;
        if (c == null || key != lastChangedKey) {
            c = changed.computeIfAbsent(key, k -> new SectionChanges());
            lastChanged = c;
            lastChangedKey = key;
        }
        c.add(local);
    }

    /** 청크 키 → 바뀐 빛 섹션 표시(ChunkHolder.sectionLightChanged — {@link org.domi.furnace.server.light.LightMarks}, 번호 = 섹션 y − 맨 아래 빛 섹션). */
    private final java.util.HashMap<Long, long[]> lightChanges = new java.util.HashMap<>();

    /** 처음 빛을 만드는 청크(lightNewChunk 동안): 아직 안 보낸 청크라 변경을 표시하지 않는다(바닐라 sectionLightChanged 는 보낸 청크만). */
    private long initialLightChunk = Long.MIN_VALUE;

    /** lightNewChunk 동안 그 청크 자신의 빛이 바뀌었다(저장 빛이 이웃과 어긋나 가장자리 맞추기가 고쳤다). */
    private boolean initialLightChanged;

    /** 바닐라 ChunkHolder.sectionLightChanged(플러그인이 부른다): 이 구역의 빛을 틱 끝에 다시 보낸다. */
    public void markSectionLight(int sx, int sy, int sz, boolean sky) { markLightChanged(sx, sy, sz, sky); }

    private void markLightChanged(int sx, int sy, int sz, boolean sky) {
        if (initialLightChunk != Long.MIN_VALUE && initialLightChunk == ((long) sx << 32 | (sz & 0xFFFFFFFFL))) {
            initialLightChanged = true;
            return;
        }
        int idx = sy - ((minBuildHeight() >> 4) - 1);
        int count = ((maxBuildHeight() - minBuildHeight()) >> 4) + 2;
        if (idx < 0 || idx >= count || lightWorld.alreadyMarked(sx, sy, sz, sky)) return;
        long key = (long) sx << 32 | (sz & 0xFFFFFFFFL);
        org.domi.furnace.server.light.LightMarks.set(lightChanges.computeIfAbsent(key, k -> org.domi.furnace.server.light.LightMarks.create(count)), idx, sky);
        // 나중에 이 청크를 처음 받는 플레이어가 캐시된 옛 빛을 받지 않게(바닐라는 청크 패킷을 보낼 때의 빛을 담는다)
        ChunkColumn col = chunk(sx, sz);
        if (col != null) {
            col.lightTouched();
            // 바닐라 ChunkHolder.sectionLightChanged: 빛이 바뀐 청크는 저장 대상(setUnsaved). 디스크 빛을 읽으므로(T-012) 바뀐 빛도 써야 한다
            if (col.markLightDirty()) markDirty(sx, sz);
        }
    }

    /** 빛 다시 계산(T-197)의 전 섹션 빛 갱신을 그 청크를 받은 플레이어 모두에게(Paper getPlayers(false)). 기본은 버린다. */
    protected void broadcastFullLightToChunk(int chunkX, int chunkZ, Packet packet) {}

    /** 빛 다시 계산의 검사 붙잡기 판정(세계 단위). 기본은 없음. */
    protected org.domi.furnace.server.light.LevelLight.Hold relightHold() { return null; }

    /**
     * 빛 다시 계산(T-197) 결과를 끼운다 — 주인 스레드. fresh 는 얼린 블록으로 그 청크와 둘레 1칸을 빈 빛에서 계산한 그 청크의 빛(다른 데서 안 쓴다).
     * 층을 갈아 끼우고, 하늘빛 원천은 지금 블록에서 센 값으로 둔다 — 얼린 뒤 그 청크가 바뀌지 않았으면(freezeStamp == 지금 내용 판 번호) 계산한 값을 그대로,
     * 아니면 다시 센다(얼린 뒤 바뀐 칸의 검사는 붙잡혀 있다가 풀린 뒤 이 위에서 계산된다). 바닐라 sectionLightChanged 처럼 저장 대상으로 두고,
     * Paper 처럼 그 청크를 받은 모두에게 전 섹션 빛 갱신을 보낸다.
     */
    public void installRelight(int cx, int cz, org.domi.furnace.server.light.ChunkLight fresh, long freezeStamp) {
        ChunkColumn col = chunk(cx, cz);
        if (col == null || col.light() == null) return;
        awaitLightIdle();   // 빛 작업 모드: 보이는 빛은 묶음이 쉴 때만 고친다(T-064)
        col.light().adoptLayersFrom(fresh);
        if (col.modCount() == freezeStamp) col.light().adoptSourcesFrom(fresh);   // 블록이 계산 때 그대로(빛 작업 게시도 판 번호를 올려 다시 세는 쪽으로 간다)
        else lightEngine().recomputeSources(cx, cz);
        col.lightTouched();
        if (col.markLightDirty()) markDirty(cx, cz);
        int lightBase = org.domi.furnace.server.light.ChunkLight.baseIndex(minBuildHeight(), maxBuildHeight());
        int count = ((maxBuildHeight() - minBuildHeight()) >> 4) + 2;
        long[] all = org.domi.furnace.server.light.LightMarks.all(count, hasSkyLight());
        broadcastFullLightToChunk(cx, cz, org.domi.furnace.server.net.protocol.play.LightUpdate.of(cx, cz, col.light(), all, lightBase, count));
    }

    /** 빛 갱신 패킷을 그 청크를 보는 플레이어 중 시야 가장자리인 사람에게(바닐라 getPlayers(pos, true)). 기본은 버린다. */
    protected void broadcastLightToChunk(int chunkX, int chunkZ, Packet packet) {}

    /** ChunkHolder.broadcastChanges 앞부분: 바뀐 빛 섹션이 있으면 그 섹션만 담은 빛 갱신(블록 변경보다 먼저). */
    private void broadcastLightChanges() {
        int lightBase = org.domi.furnace.server.light.ChunkLight.baseIndex(minBuildHeight(), maxBuildHeight());
        int count = ((maxBuildHeight() - minBuildHeight()) >> 4) + 2;
        for (var e : lightChanges.entrySet()) {
            int cx = (int) (e.getKey() >> 32), cz = (int) (long) e.getKey();
            ChunkColumn col = chunk(cx, cz);
            if (col == null || col.light() == null) continue;
            broadcastLightToChunk(cx, cz, org.domi.furnace.server.net.protocol.play.LightUpdate.of(cx, cz, col.light(), e.getValue(), lightBase, count));
        }
        lightChanges.clear();
        lightWorld.resetLast();
    }

    /** 그 청크의 아직 안 보낸 칸 변경을 버린다 — 청크를 통째로 다시 보낼 때(빠른 블록 쓰기 CHUNKS). 빛 변경은 남긴다. */
    public void discardChanges(int chunkX, int chunkZ) {
        if (changed.isEmpty()) return;
        lastChanged = null;
        int lo = (minBuildHeight() >> 4), hi = (maxBuildHeight() - 1) >> 4;
        for (int sy = lo; sy <= hi; sy++) {
            changed.remove(((long) chunkX & 0x3FFFFF) << 42 | ((long) chunkZ & 0x3FFFFF) << 20 | (long) sy & 0xFFFFF);
        }
    }

    /** 틱 끝에 모아 둔 변경을 보낸다: 칸 하나면 블록 갱신, 여럿이면 구역 갱신(그때의 상태로). */
    public void broadcastChanges() {
        if (!lightChanges.isEmpty()) broadcastLightChanges();
        if (changed.isEmpty()) return;
        lastChanged = null;
        for (var e : changed.entrySet()) {
            long key = e.getKey();
            int cx = (int) (key >> 42), cz = (int) (key << 22 >> 42), sy = (int) (key << 44 >> 44);
            ChunkColumn col = chunk(cx, cz);
            if (col == null) continue;
            short[] pos = e.getValue().toArray();
            if (pos.length == 1) {
                short l = pos[0];
                int x = cx << 4 | l >> 8 & 15, z = cz << 4 | l >> 4 & 15, y = sy << 4 | l & 15;
                broadcastToChunk(cx, cz, new BlockUpdate(x, y, z, CustomBlockHooks.clientState(col, x & 15, y, z & 15, getBlockState(new Pos(x, y, z)))));
                broadcastBlockEntityIfNeeded(cx, cz, new Pos(x, y, z));
            } else {
                int[] states = new int[pos.length];
                // 블록 엔티티가 하나도 없는 청크(생성 상자 NBT 도 없음)는 칸마다 찾지 않는다 — 있으면 예전처럼 칸마다(생성 상자 입양 포함)
                boolean anyBlockEntity = !col.blockEntities().isEmpty() || !col.generatedBlockEntities().isEmpty();
                for (int i = 0; i < pos.length; i++) {
                    short l = pos[i];
                    int lx = l >> 8 & 15, y = sy << 4 | l & 15, lz = l >> 4 & 15;   // 구역 안 칸 — 높이 안, 그 청크
                    states[i] = CustomBlockHooks.clientState(col, lx, y, lz, col.getBlock(lx, y, lz));
                }
                broadcastToChunk(cx, cz, new SectionBlocksUpdate(cx, sy, cz, pos, states));
                if (anyBlockEntity) {
                    for (short l : pos) broadcastBlockEntityIfNeeded(cx, cz, new Pos(cx << 4 | l >> 8 & 15, sy << 4 | l & 15, cz << 4 | l >> 4 & 15));
                }
            }
        }
        changed.clear();
    }

    /** ChunkHolder.broadcastBlockEntityIfNeeded: 그 칸의 블록 엔티티가 갱신 패킷(getUpdatePacket)을 내면 보낸다. */
    private void broadcastBlockEntityIfNeeded(int cx, int cz, Pos p) {
        if (!(getBlockEntity(p) instanceof BlockEntity be) || !be.hasUpdatePacket()) return;
        broadcastToChunk(cx, cz, new org.domi.furnace.server.net.protocol.play.BlockEntityDataPacket(p.x(), p.y(), p.z(), be.typeId(), be.sentUpdateTag()));
    }

    // ------------------------------------------------------------------ 소리·이벤트

    @Override
    public void playSound(BlockActor except, Pos pos, String sound, String source, float volume, float pitch) {
        playSound(except, pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5, sound, source, volume, pitch);
    }

    @Override
    public void playSound(BlockActor except, double x, double y, double z, String sound, String source, float volume, float pitch) {
        playSeededSound(except, x, y, z, sound, source, volume, pitch, soundRandom.nextLong());
    }

    /** Level.playSeededSound: 씨앗을 부르는 쪽이 정한다(엔티티 난수 등). */
    @Override
    public void playSeededSound(BlockActor except, double x, double y, double z, String sound, String source, float volume, float pitch, long seed) {
        Integer id = ItemContext.installed() ? ItemContext.id("minecraft:sound_event", sound) : null;
        double range = volume > 1.0F ? 16.0 * volume : 16.0;
        SoundPacket pkt = new SoundPacket(id == null ? -1 : id, sound, SoundPacket.source(source), x, y, z, volume, pitch, seed);
        Object skip = except == null ? null : except.handle();
        services().forEachConnectedPlayer(p -> {
            if (p == skip || hiddenSource(p, skip)) return;
            double dx = x - p.x(), dy = y - p.y(), dz = z - p.z();
            if (dx * dx + dy * dy + dz * dz < range * range) p.send(pkt);
        });
    }

    /** CraftBukkit PlayerList.broadcast: 소리를 낸 플레이어(except)를 볼 수 없게 숨긴 사람에게는 보내지 않는다. */
    private static boolean hiddenSource(Player listener, Object source) {
        return source instanceof Player s && !org.domi.furnace.server.entity.view.EntityViewRules.canSee(listener, s.uuid());
    }

    /**
     * Level.playSound(except, entity, 소리, 분류, 크기, 높이) → ServerLevel.playSeededSound 엔티티 변형: sound_entity 를 보낸다.
     * 클라이언트가 소리를 그 엔티티에 붙여 따라 움직인다. 받는 범위·씨앗은 위치 변형과 같다(엔티티의 지금 위치 기준).
     */
    public void playSound(BlockActor except, Entity entity, String sound, String source, float volume, float pitch) {
        playSeededSound(except, entity.id(), entity.x(), entity.y(), entity.z(), sound, source, volume, pitch, soundRandom.nextLong());
    }

    /** 플레이어(엔티티 계층 밖)에 붙는 소리 — 위와 같다. */
    public void playSound(BlockActor except, Player player, String sound, String source, float volume, float pitch) {
        playSeededSound(except, player.entityId(), player.x(), player.y(), player.z(), sound, source, volume, pitch, soundRandom.nextLong());
    }

    /** BlockActor 의 손잡이가 엔티티나 플레이어면 거기에 붙이고, 아니면 그 위치에서 낸다. */
    public void playSoundOn(BlockActor except, BlockActor on, String sound, String source, float volume, float pitch) {
        switch (on.handle()) {
            case Entity e -> playSound(except, e, sound, source, volume, pitch);
            case Player p -> playSound(except, p, sound, source, volume, pitch);
            case null, default -> playSound(except, on.x(), on.y(), on.z(), sound, source, volume, pitch);
        }
    }

    public void playSeededSound(BlockActor except, int entityId, double x, double y, double z, String sound, String source,
                                float volume, float pitch, long seed) {
        Integer id = ItemContext.installed() ? ItemContext.id("minecraft:sound_event", sound) : null;
        double range = volume > 1.0F ? 16.0 * volume : 16.0;
        org.domi.furnace.server.net.protocol.play.SoundEntity pkt = new org.domi.furnace.server.net.protocol.play.SoundEntity(
                id == null ? -1 : id, sound, SoundPacket.source(source), entityId, volume, pitch, seed);
        Object skip = except == null ? null : except.handle();
        services().forEachConnectedPlayer(p -> {
            if (p == skip || hiddenSource(p, skip)) return;
            double dx = x - p.x(), dy = y - p.y(), dz = z - p.z();
            if (dx * dx + dy * dy + dz * dz < range * range) p.send(pkt);
        });
    }

    @Override
    public void levelEvent(BlockActor except, int type, Pos pos, int data) {
        if (type == 2001) data = CustomBlockHooks.clientState(this, pos, data);   // 부수기 입자·소리는 클라이언트가 보는 모양으로
        LevelEventPacket pkt = new LevelEventPacket(type, pos.x(), pos.y(), pos.z(), data, false);
        Object skip = except == null ? null : except.handle();
        services().forEachConnectedPlayer(p -> {
            if (p == skip) return;
            double dx = pos.x() - p.x(), dy = pos.y() - p.y(), dz = pos.z() - p.z();
            if (dx * dx + dy * dy + dz * dz < 64.0 * 64.0) p.send(pkt);
        });
    }

    @Override
    public void globalLevelEvent(int type, Pos pos, int data) {
        if (!gameRule("globalSoundEvents")) {
            levelEvent(null, type, pos, data);
            return;
        }
        // 서버의 모든 플레이어에게, 저마다 듣는 자리로: 32칸 안이면 그 칸, 멀면 그쪽으로 32칸 떨어진 자리, 다른 차원이면 제자리
        String here = dimension();
        int radius = switch (type) {   // Spigot *-sound-radius(0 = 온 월드, 바닐라)
            case 1023 -> game().i(org.domi.furnace.server.config.game.GameKeys.WITHER_SOUND_RADIUS);
            case 1038 -> game().i(org.domi.furnace.server.config.game.GameKeys.PORTAL_SOUND_RADIUS);
            case 1028 -> game().i(org.domi.furnace.server.config.game.GameKeys.DRAGON_SOUND_RADIUS);
            default -> 0;
        };
        services().forEachServerPlayer(p -> {
            if (radius > 0) {   // 켠 때만: 같은 차원에서 가로 거리가 반경 안인 사람
                double dx = pos.x() - p.x(), dz = pos.z() - p.z();
                if (!dimension().equals(p.dimension()) || dx * dx + dz * dz > (double) radius * radius) return;
            }
            org.domi.furnace.server.entity.Vec3 self = new org.domi.furnace.server.entity.Vec3(p.x(), p.y(), p.z()), at = self;
            if (here.equals(p.dimension())) {
                org.domi.furnace.server.entity.Vec3 source = new org.domi.furnace.server.entity.Vec3(pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5);
                at = self.distanceToSqr(source.x(), source.y(), source.z()) < 32.0 * 32.0 ? source : self.add(source.subtract(self.x(), self.y(), self.z()).normalize().scale(32.0));
            }
            p.send(new LevelEventPacket(type, Entity.floor(at.x()), Entity.floor(at.y()), Entity.floor(at.z()), data, true));
        });
    }

    @Override
    public void blockEvent(Pos pos, int block, int type, int data) {
        blockEvents.add(new BlockEventData(pos.x(), pos.y(), pos.z(), block, type, data));
    }

    /** 틱 끝 블록 이벤트 처리(바닐라 runBlockEvents): 블록이 그대로면 triggerEvent, 참이면 64칸 안에 방송. 모든 청크가 틱 범위다. */
    public void runBlockEvents() { runBlockEvents(null); }

    /** 바닐라 clearBlockEvents: 상자 안 칸의 기다리는 블록 이벤트를 버린다. */
    public void clearBlockEvents(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        blockEvents.removeIf(e -> e.x() >= minX && e.x() <= maxX && e.y() >= minY && e.y() <= maxY && e.z() >= minZ && e.z() <= maxZ);
    }

    private final java.util.ArrayList<BlockEventData> blockEventsToReschedule = new java.util.ArrayList<>();
    private final ChunkPredicateMemo blockEventMemo = new ChunkPredicateMemo();

    /**
     * 바닐라 ServerLevel.runBlockEvents: shouldTickBlocksAt 이 거짓인 칸의 이벤트는 처리하지 않고 모아 두었다가 끝에 큐로 되돌린다(다음 틱에 다시 본다).
     * chunkTicking 은 청크 키 (x << 32 | z), null 이면 모든 청크.
     */
    public void runBlockEvents(java.util.function.LongPredicate chunkTicking) {
        java.util.function.LongPredicate ticking = chunkTicking == null ? null : blockEventMemo.reset(chunkTicking);
        blockEventsToReschedule.clear();
        while (!blockEvents.isEmpty()) {
            var first = blockEvents.iterator();
            BlockEventData e = first.next();
            first.remove();
            if (ticking != null && !ticking.test(ChunkPredicateMemo.chunkKey(e.x() >> 4, e.z() >> 4))) {
                blockEventsToReschedule.add(e);
                continue;
            }
            Pos pos = new Pos(e.x(), e.y(), e.z());
            int s = getBlockState(pos);
            if (blocks.blockOf(s) != e.block()) continue;
            if (BlockBehaviors.at(this, pos, s).triggerEvent(s, this, pos, e.type(), e.data())) {
                BlockEventPacket pkt = new BlockEventPacket(e.x(), e.y(), e.z(), e.type(), e.data(), e.block());
                services().forEachConnectedPlayer(p -> {
                    double dx = e.x() - p.x(), dy = e.y() - p.y(), dz = e.z() - p.z();
                    if (dx * dx + dy * dy + dz * dz < 64.0 * 64.0) p.send(pkt);
                });
            }
        }
        if (!blockEventsToReschedule.isEmpty()) {
            blockEvents.addAll(blockEventsToReschedule);
            blockEventsToReschedule.clear();
        }
    }

    @Override
    public void gameEvent(String event, Pos pos, BlockActor source, int state) {
        gameEventFrom(event, pos, source, state);
    }

    /** Level.gameEvent(holder, BlockPos, Context.of(entity, state)) — 칸 가운데에서. entity 는 Entity·Player·BlockActor(또는 null). */
    @Override
    public void gameEventFrom(String event, Pos pos, Object entity, int state) {
        org.domi.furnace.server.world.gameevent.GameEvent e = org.domi.furnace.server.world.gameevent.GameEvent.byName(event);
        if (e == null) return;
        gameEvent(e, new org.domi.furnace.server.entity.Vec3(pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5),
                org.domi.furnace.server.world.gameevent.GameEventContext.of(entity, state));
    }

    /** ServerLevel.gameEvent(holder, Vec3, Context) → GameEventDispatcher.post. */
    public void gameEvent(org.domi.furnace.server.world.gameevent.GameEvent event, org.domi.furnace.server.entity.Vec3 pos,
            org.domi.furnace.server.world.gameevent.GameEventContext ctx) {
        org.domi.furnace.server.world.gameevent.GameEventDispatcher.post(this, event, pos, ctx);
    }

    /**
     * ServerLevel.sendParticles 의 반환값: 이 레벨 플레이어 중 칸 가운데가 (x,y,z)에서 32 미만인 수.
     * 패킷 없이 세기만 한다(진동 입자의 재전송 표시 상태).
     */
    public int countParticleViewers(double x, double y, double z) {
        return sendParticlePacket(null, false, x, y, z);
    }

    @Override
    public int sendParticles(org.domi.furnace.server.net.protocol.play.ParticleOptions p, double x, double y, double z,
            int count, double dx, double dy, double dz, double speed) {
        return sendParticles(p, false, x, y, z, count, dx, dy, dz, speed);
    }

    /** force(overrideLimiter)면 512 칸까지. 패킷은 (float) 로 줄인 퍼짐·속도를 싣는다. */
    public int sendParticles(org.domi.furnace.server.net.protocol.play.ParticleOptions p, boolean force, double x, double y, double z,
            int count, double dx, double dy, double dz, double speed) {
        return sendParticles(p, force, false, x, y, z, count, dx, dy, dz, speed);
    }

    /** always 면 클라이언트의 입자 설정(최소)과 상관없이 보인다. */
    public int sendParticles(org.domi.furnace.server.net.protocol.play.ParticleOptions p, boolean force, boolean always, double x, double y, double z,
            int count, double dx, double dy, double dz, double speed) {
        var pkt = new org.domi.furnace.server.net.protocol.play.LevelParticles(force, always, x, y, z, (float) dx, (float) dy, (float) dz, (float) speed, count, p);
        return sendParticlePacket(pkt, force, x, y, z);
    }

    /** closerToCenterThan: 플레이어 칸 가운데가 (x,y,z)에서 (force ? 512 : 32) 미만. */
    public static boolean particleInRange(org.domi.furnace.server.entity.Player p, boolean force, double x, double y, double z) {
        double range = force ? 512.0 : 32.0;
        double dx = Math.floor(p.x()) + 0.5 - x, dy = Math.floor(p.y()) + 0.5 - y, dz = Math.floor(p.z()) + 0.5 - z;
        return dx * dx + dy * dy + dz * dz < range * range;
    }

    /** 칸 가운데가 (x,y,z)에서 (force ? 512 : 32) 미만인 플레이어에게 보낸다(pkt 가 null 이면 세기만). */
    private int sendParticlePacket(org.domi.furnace.server.net.protocol.play.LevelParticles pkt, boolean force, double x, double y, double z) {
        int[] n = {0};
        services().forEachPlayer(p -> {
            if (p.isDisconnected()) return;
            if (particleInRange(p, force, x, y, z)) {
                n[0]++;
                if (pkt != null) p.send(pkt);
            }
        });
        return n[0];
    }

    // ------------------------------------------------------------------ 기타

    @Override
    public boolean isUnobstructed(Shape worldShape) {
        if (worldShape.isEmpty()) return true;
        double[] b = worldShape.bounds();
        boolean[] blocked = {false};
        services().forEachPlayer(p -> {
            if (blocked[0] || p.isDisconnected() || p.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR) return;
            double hw = p.bbWidth() / 2.0F;
            double x0 = p.x() - hw, y0 = p.y(), z0 = p.z() - hw, x1 = p.x() + hw, y1 = p.y() + p.bbHeight(), z1 = p.z() + hw;
            // getEntities(bounds) 는 상자끼리 겹침(경계 제외)으로 먼저 거른 뒤 모양과 맞대 본다
            if (x1 <= b[0] || x0 >= b[3] || y1 <= b[1] || y0 >= b[4] || z1 <= b[2] || z0 >= b[5]) return;
            if (worldShape.intersects(x0, y0, z0, x1, y1, z1)) blocked[0] = true;
        });
        return !blocked[0];
    }

    @Override
    public RandomSource random() { return random; }

    @Override
    public long gameTime() { return services().gameTime(); }

    @Override
    public long dayTime() { return services().dayTime(); }

    @Override
    public boolean isRaining() { return services().isRaining(); }

    @Override
    public boolean isThundering() { return services().isThundering(); }

    @Override
    public float rainLevel() { return services().rainLevel(); }

    @Override
    public float thunderLevel() { return services().thunderLevel(); }

    @Override
    public boolean gameRule(String name) { return services().gameRule(name); }

    /** 이 레벨의 위치 표시 막대(월드가 없는 시험 레벨은 null). */
    public org.domi.furnace.server.world.waypoint.Waypoints waypoints() { return null; }

    /** MinecraftServer.isFlightAllowed(allow-flight). */
    public boolean flightAllowed() { return services().flightAllowed(); }

    /** ServerTickRateManager.runsNormally. */
    public boolean tickRunsNormally() { return services().tickRunsNormally(); }

    /** 팀 조회용 점수판(없으면 null). */
    public org.domi.furnace.server.scores.Scoreboard scoreboard() { return services().scoreboard(); }

    /** 엔티티 밀기가 쓰는 재사용 작업 공간(레벨은 한 번에 한 region 스레드만 돌린다). */
    public final org.domi.furnace.server.entity.PushScratch pushScratch = new org.domi.furnace.server.entity.PushScratch();

    @Override
    public int gameRuleInt(String name) { return services().gameRuleInt(name); }

    /** ServerLevel.canSleepThroughNights: playersSleepingPercentage ≤ 100. */
    public boolean canSleepThroughNights() { return gameRuleInt("playersSleepingPercentage") <= 100; }

    /** ServerLevel.updateSleepingPlayerList(차원 전체 — 월드가 없는 레벨은 아무것도 안 한다). */
    public void updateSleepingPlayerList() {}

    @Override
    public int difficulty() { return services().difficulty(); }

    /** 서버 설정 pvp(바닐라 MinecraftServer.isPvpAllowed). */
    public boolean pvp() { return services().pvp(); }

    public org.domi.furnace.server.world.WorldToggles toggles() { return services().toggles(); }

    @Override
    public String dimension() { return services().dimension(); }

    /** DimensionType.piglinSafe(바닐라 타입 중 네더만 참). */
    public boolean piglinSafe() { return dimensionType().piglinSafe(); }

    @Override
    public boolean biomeIs(Pos pos, String tag) { return services().biomeIs(pos.x(), pos.y(), pos.z(), tag); }

    @Override
    public boolean ultraWarm() { return services().ultraWarm(); }

    @Override
    public boolean hasSkyLight() { return services().hasSkyLight(); }

    @Override
    public boolean withinBorder(Pos pos) { return services().withinBorder(pos.x(), pos.z()); }

    public boolean withinBorder(int x, int z) { return services().withinBorder(x, z); }

    /** 보더 {minX, minZ, maxX, maxZ}. */
    public double[] borderBounds() { return services().borderBounds(); }

    /** WorldBorder.clampToBounds(x, y, z): BlockPos.containing(clamp(x, minX, maxX − 1.0E-5F), y, clamp(z, minZ, maxZ − 1.0E-5F)). */
    public Pos clampToBorder(double x, double y, double z) {
        double[] b = borderBounds();
        return new Pos(Entity.floor(Math.clamp(x, b[0], b[2] - (double) 1.0E-5F)), Entity.floor(y), Entity.floor(Math.clamp(z, b[1], b[3] - (double) 1.0E-5F)));
    }

    public Pos clampToBorder(Pos p) { return clampToBorder(p.x(), p.y(), p.z()); }

    /** 다른 차원 레벨 보더의 clampToBounds(지옥문: 목적 레벨 보더로 출구를 자른다). 그 차원이 이 레벨이면 clampToBorder 와 같다. */
    public Pos clampToBorderOf(String dimension, double x, double y, double z) {
        double[] b = dimension.equals(dimension()) ? borderBounds() : services().borderBoundsOf(dimension);
        return new Pos(Entity.floor(Math.clamp(x, b[0], b[2] - (double) 1.0E-5F)), Entity.floor(y), Entity.floor(Math.clamp(z, b[1], b[3] - (double) 1.0E-5F)));
    }

    /** 다른 차원 레벨의 furnace.yml 값. */
    public org.domi.furnace.server.config.game.GameValues gameOf(String dimension) { return dimension.equals(dimension()) ? game() : services().gameOf(dimension); }

    /** 다른 차원 레벨의 차원 타입(지옥문의 좌표 비). 모르는 이름이면 null. */
    public org.domi.furnace.server.world.DimensionType dimensionTypeOf(String dimension) {
        return dimension.equals(dimension()) ? dimensionType() : services().dimensionTypeOf(dimension);
    }

    @Override
    public void setBlockEntity(BlockEntity be) {
        Pos pos = be.pos();
        if (isOutsideBuildHeight(pos.y())) return;
        ChunkColumn col = chunkAt(pos);
        if (col == null || !info.hasBlockEntity(getBlockState(pos))) return;   // 바닐라는 경고 후 무시
        addBlockEntity(col, be);
    }

    @Override
    public boolean isHandlingTick() { return handlingTick; }

    /**
     * EntityGetter.hasNearbyAlivePlayer: 관전자 아니고 살아 있는 플레이어가 (x,y,z) 에서 range 안(< range²). 바닐라처럼 range 가 음수면 거리와
     * 무관하게 그런 플레이어가 하나라도 있으면 참이다(스포너 RequiredPlayerRange 음수 = 늘 켜짐).
     */
    public boolean hasNearbyAlivePlayer(double x, double y, double z, double range) {
        return hasNearbyAlivePlayer(x, y, z, range, false);
    }

    /** EntityGetter.hasNearbyAlivePlayerThatAffectsSpawning(Paper): hasNearbyAlivePlayer 에서 affectsSpawning 이 거짓인 플레이어는 뺀다. */
    public boolean hasNearbyAlivePlayerThatAffectsSpawning(double x, double y, double z, double range) {
        return hasNearbyAlivePlayer(x, y, z, range, true);
    }

    private boolean hasNearbyAlivePlayer(double x, double y, double z, double range, boolean affectsSpawningOnly) {
        boolean[] found = {false};
        boolean anyDistance = range < 0.0;
        java.util.function.Consumer<Player> scan = p -> {
            if (found[0] || p.isDisconnected() || p.isSpectator() || !p.isAlive() || affectsSpawningOnly && !p.affectsSpawning()) return;
            if (anyDistance) {
                found[0] = true;
                return;
            }
            double dx = p.x() - x, dy = p.y() - y, dz = p.z() - z;
            if (dx * dx + dy * dy + dz * dz < range * range) found[0] = true;
        };
        if (anyDistance) {
            services().forEachPlayer(scan);
        } else {
            double r = range + NEAR_MARGIN;
            forEachPlayerNear(x - r, z - r, x + r, z + r, scan);
        }
        return found[0];
    }

    @Override
    public boolean anyPlayerCloseEnoughForSpawning(Pos pos) {
        int cx = pos.x() >> 4, cz = pos.z() >> 4;
        double mx = cx * 16 + 8, mz = cz * 16 + 8, r = 128 + NEAR_MARGIN;
        boolean[] found = {false};
        forEachPlayerNear(mx - r, mz - r, mx + r, mz + r, p -> {
            if (found[0] || p.isDisconnected() || p.isSpectator()) return;
            double dx = p.x() - mx, dz = p.z() - mz;
            if (dx * dx + dz * dz < 128.0 * 128.0 && Math.abs(((int) Math.floor(p.x()) >> 4) - cx) <= 8 && Math.abs(((int) Math.floor(p.z()) >> 4) - cz) <= 8) found[0] = true;
        });
        return found[0];
    }

    @Override
    public void sendBlockUpdated(Pos pos) {
        if (hasChunkAt(pos)) markChanged(pos);
    }

    @Override
    public Player playerByUuid(java.util.UUID uuid) {
        Player[] found = new Player[1];
        services().forEachPlayer(p -> { if (!p.isDisconnected() && uuid.equals(p.uuid())) found[0] = p; });
        return found[0];
    }

    @Override
    public boolean commandBlockEnabled() { return services().commandBlockEnabled(); }

    @Override
    public void runBlockCommand(BlockCommandSink sink, String command, java.util.function.IntConsumer done) {
        services().runBlockCommand(sink, command, done);
    }

    @Override
    public void resolveLecternBook(Pos pos, ItemStack book, java.util.function.BiConsumer<BlockLevel, ItemStack> apply) {
        services().resolveLecternBook(this, pos.x(), pos.y(), pos.z(), book, apply);
    }

    @Override
    public void resolveSignLines(Pos pos, java.util.List<org.domi.furnace.api.text.Text> lines,
                                 java.util.function.BiConsumer<BlockLevel, java.util.List<org.domi.furnace.api.text.Text>> apply) {
        services().resolveSignLines(this, pos.x(), pos.y(), pos.z(), lines, apply);
    }

    @Override
    public void runSignCommand(BlockActor player, Pos pos, String command) { runSignCommand(player, pos, true, command); }

    @Override
    public boolean runSignCommand(BlockActor player, Pos pos, boolean front, String command) {
        Player p = player != null && player.handle() instanceof Player pl ? pl : null;
        return services().runSignCommand(p, pos.x(), pos.y(), pos.z(), front, command);
    }

    @Override
    public void blockEntityChanged(Pos pos) {
        ChunkColumn col = chunkAt(pos);
        if (col == null) return;
        col.markDirty();   // 바닐라 LevelChunk.setUnsaved(true): 청크 자체를 저장 대상으로(저장 목록에만 올리면 dirty 가 아닌 청크는 건너뛴다)
        markDirty(pos.x() >> 4, pos.z() >> 4);
        saveSoon(pos.x() >> 4, pos.z() >> 4);
    }

    /**
     * 블록 엔티티 내용이 바뀌었거나 빠진 청크는 자동 저장을 기다리지 않고 곧 저장한다(바닐라는 바뀐 청크를 10초 안에 쓴다). 아이템이 청크를 건너
     * 흐를 때 한쪽만 새로 저장되면 서버가 강제로 꺼진 뒤 개수가 어긋나므로, 플레이어가 만지지 않은 쪽도 같이 쓴다.
     */
    protected void saveSoon(int chunkX, int chunkZ) { }

    /**
     * 바닐라 Level.getBlockEntity(pos) = LevelChunk.getBlockEntity(pos, IMMEDIATE): 없고 그 칸 블록이 블록 엔티티를 가지는 종류면 블록이 새로 만들어
     * 청크에 둔다(addAndRegisterBlockEntity — 틱·게임 이벤트 등록, 저장 표시 없음). 보통은 블록을 놓을 때 이미 만들어져 있어 만들 일이 없다 — 플러그인이
     * 섹션을 통째로 바꿨거나(NMS 들여오기, T-198) 블록 엔티티 없이 저장된 청크에서만 생긴다. 아직 해석하지 않은 생성 NBT 가 있는 칸은 만들지 않는다.
     */
    @Override
    public Object getBlockEntity(Pos pos) {
        ChunkColumn c = chunkAt(pos);
        if (c == null) return null;
        Object be = blockEntity(c, pos);
        return be != null ? be : createMissingBlockEntity(c, pos);
    }

    /** 바닐라 LevelChunk.getBlockEntity(pos, CHECK): 있는 것만(생성 상자 NBT 는 바닐라 promotePendingBlockEntity 처럼 상자로 바꾼다). */
    public Object getBlockEntityIfPresent(Pos pos) {
        ChunkColumn c = chunkAt(pos);
        return c == null ? null : blockEntity(c, pos);
    }

    /** LevelChunk.getBlockEntity 의 IMMEDIATE 부분(createBlockEntity + addAndRegisterBlockEntity). */
    private Object createMissingBlockEntity(ChunkColumn c, Pos pos) {
        if (isOutsideBuildHeight(pos.y())) return null;
        int state = c.getBlock(pos.x() & 15, pos.y(), pos.z() & 15);
        if (!info.hasBlockEntity(state)) return null;
        if (c.generatedBlockEntity(pos.x() & 15, pos.y(), pos.z() & 15) != null) return null;   // 아직 해석하지 않은 생성 NBT(종류를 모르는 것)
        createBlockEntity(c, pos, state);
        return blockEntity(c, pos);
    }

    @Override
    public void removeBlockEntity(Pos pos) {
        ChunkColumn c = chunkAt(pos);
        if (c != null) removeBlockEntity(c, pos);
    }

    @Override
    public void sendActionBar(BlockActor actor, org.domi.furnace.api.text.Text text) {
        if (actor != null && actor.handle() instanceof Player p) p.sendSystemMessage(text, true);
    }

    /** Block.popResource(level, pos, stack): 칸 가운데 ±0.25(높이는 아이템 반만큼 내림)에 기본 속도로. 흩뿌림 난수는 게임룰과 무관하게 먼저 뽑는다. */
    @Override
    public void popResource(Pos pos, ItemStack stack) {
        RandomSource r = random();
        double half = EntityType_ITEM_HEIGHT / 2.0;
        double x = pos.x() + 0.5 + nextDouble(r, -0.25, 0.25);
        double y = pos.y() + 0.5 + nextDouble(r, -0.25, 0.25) - half;
        double z = pos.z() + 0.5 + nextDouble(r, -0.25, 0.25);
        if (stack.isEmpty() || !gameRule("doTileDrops")) return;
        ItemEntity e = new ItemEntity(this, nextEntityId(), x, y, z, stack);
        e.setDefaultPickUpDelay();
        addFreshEntity(e);
    }

    /** Block.popResourceFromFace: 그 면 바깥(아이템 반 폭)에서 면 쪽 0.1(위쪽이면 +0.1) 속도로. */
    @Override
    public void popResourceFromFace(Pos pos, int dir, ItemStack stack) {
        RandomSource r = random();
        int i = Dir.DX[dir], j = Dir.DY[dir], k = Dir.DZ[dir];
        double hw = EntityType_ITEM_WIDTH / 2.0, hh = EntityType_ITEM_HEIGHT / 2.0;
        double x = pos.x() + 0.5 + (i == 0 ? nextDouble(r, -0.25, 0.25) : i * (0.5 + hw));
        double y = pos.y() + 0.5 + (j == 0 ? nextDouble(r, -0.25, 0.25) : j * (0.5 + hh)) - hh;
        double z = pos.z() + 0.5 + (k == 0 ? nextDouble(r, -0.25, 0.25) : k * (0.5 + hw));
        double vx = i == 0 ? nextDouble(r, -0.1, 0.1) : i * 0.1;
        double vy = j == 0 ? nextDouble(r, 0.0, 0.1) : j * 0.1 + 0.1;
        double vz = k == 0 ? nextDouble(r, -0.1, 0.1) : k * 0.1;
        if (stack.isEmpty() || !gameRule("doTileDrops")) return;
        ItemEntity e = new ItemEntity(this, nextEntityId(), x, y, z, stack, vx, vy, vz);
        e.setDefaultPickUpDelay();
        addFreshEntity(e);
    }

    private static final double EntityType_ITEM_WIDTH = 0.25F, EntityType_ITEM_HEIGHT = 0.25F;

    @Override
    public void dropContents(Pos pos, ItemStack[] items) {
        for (int i = 0; i < items.length; i++) {
            dropItemStack(pos.x(), pos.y(), pos.z(), items[i] == null ? ItemStack.EMPTY : items[i]);
            items[i] = ItemStack.EMPTY;
        }
    }

    @Override
    public void unpackContainerLoot(Object container) { services().unpackContainerLoot(container); }

    @Override
    public void unpackContainerLootForced(Object container) { services().unpackContainerLootForced(container); }

    @Override
    public Object recipes() { return services().recipes(); }

    /**
     * Containers.dropItemStack(level, x, y, z, stack): 칸 안 임의 위치(아이템 폭만큼 안쪽)에서 10~30 개씩 나눠, 속도는 삼각 분포
     * (0, 0.2, 0) ± 0.11485.
     */
    @Override
    public void spawnItemEntity(double x, double y, double z, ItemStack stack) {
        ItemEntity e = new ItemEntity(this, nextEntityId(), x, y, z, stack);
        e.setDefaultPickUpDelay();
        addFreshEntity(e);
    }

    @Override
    public void dropItemStack(double x, double y, double z, ItemStack stack) {
        RandomSource r = random();
        double w = EntityType_ITEM_WIDTH, e = 1.0 - w, f = w / 2.0;
        double gx = Math.floor(x) + r.nextDouble() * e + f;
        double gy = Math.floor(y) + r.nextDouble() * e;
        double gz = Math.floor(z) + r.nextDouble() * e + f;
        while (!stack.isEmpty()) {
            int n = Math.min(stack.count(), r.nextInt(21) + 10);
            ItemStack part = stack.withCount(n);
            stack = stack.withCount(stack.count() - n);
            ItemEntity ie = new ItemEntity(this, nextEntityId(), gx, gy, gz, part);
            ie.setDeltaMovement(r.triangle(0.0, 0.11485000171139836), r.triangle(0.2, 0.11485000171139836), r.triangle(0.0, 0.11485000171139836));
            addFreshEntity(ie);
        }
    }

    private static double nextDouble(RandomSource r, double min, double max) { return min >= max ? min : r.nextDouble() * (max - min) + min; }

    // ------------------------------------------------------------------ 엔티티

    private final EntityStore entities = new EntityStore();
    private static final java.util.concurrent.atomic.AtomicInteger FALLBACK_IDS = new java.util.concurrent.atomic.AtomicInteger(1 << 24);

    public EntityStore entities() { return entities; }

    /** 이 레벨(region)의 엔티티를 UUID 로 찾는다(없으면 null). 모두 훑으므로 드문 일에만 쓴다. */
    public org.domi.furnace.server.entity.Entity entityByUuid(java.util.UUID id) {
        for (var e : entities.tickSnapshot()) if (id.equals(e.uuid()) && !e.isRemoved()) return e;
        return null;
    }

    /**
     * (x, z) 칸의 청크를 가진 region 스레드에서 task 를 돌린다(주인이 없으면 region 을 만든다). task 가 받는 것은 그 region 의 레벨이다 — 엔티티가 그새 다른 region 으로
     * 넘어갔을 수 있으니 받은 쪽이 {@code entities().contains(e)} 로 확인한다. region 이 없는 레벨(시험용)은 곧바로 이 레벨로 돌린다.
     */
    public void runAtEntityOwner(double x, double z, java.util.function.Consumer<ChunkLevel> task) { task.accept(this); }

    /** 지금 스레드가 이 레벨을 가진 스레드인가(region 레벨은 region 틱 스레드, 시험용 레벨은 늘 그렇다고 본다). */
    public boolean isOwnerThread() { return true; }

    /** 엔티티 사망 전리품 평가(services 위임). */
    public java.util.List<ItemStack> entityDrops(String lootTable, org.domi.furnace.server.loot.LootEntity self, double x, double y, double z,
            org.domi.furnace.server.loot.LootDamageSource source, Player lastPlayer, long seed) {
        return services().entityDrops(lootTable, self, x, y, z, source, lastPlayer, seed);
    }

    /** 낚시 전리품 평가(services 위임). */
    public java.util.List<ItemStack> giftLoot(String lootTable, org.domi.furnace.server.loot.LootEntity self, double x, double y, double z) {
        return services().giftLoot(lootTable, self, x, y, z);
    }

    /** 가위질 전리품 평가(services 위임). */
    public java.util.List<ItemStack> shearingLoot(String lootTable, org.domi.furnace.server.loot.LootEntity self, double x, double y, double z, ItemStack tool) {
        return services().shearingLoot(lootTable, self, x, y, z, tool);
    }

    /** 서명된 책 쪽 글 풀기(services 위임). */
    public java.util.concurrent.CompletableFuture<org.domi.furnace.api.text.Text> resolveBookText(Object player, org.domi.furnace.api.text.Text text) {
        return services().resolveBookText(player, text);
    }

    /** 고고학 전리품 평가(services 위임). */
    public java.util.List<ItemStack> archaeologyLoot(String lootTable, long seed, double x, double y, double z, Object player, float luck, ItemStack tool) {
        return services().archaeologyLoot(lootTable, seed, x, y, z, player, luck, tool);
    }

    public java.util.List<ItemStack> fishingLoot(org.domi.furnace.server.loot.LootEntity hook, double x, double y, double z, ItemStack tool, float luck) {
        return services().fishingLoot(hook, x, y, z, tool, luck);
    }

    /** 일반 전리품 평가(services 위임): origin·this_entity·luck, 난수는 seed → random → 표 순. */
    public java.util.List<ItemStack> lootItems(String lootTable, double[] origin, org.domi.furnace.server.loot.LootEntity thisEntity, float luck,
            long seed, RandomSource random) {
        return services().lootItems(lootTable, origin, thisEntity, luck, seed, random);
    }

    /** 금고 보상(VAULT 문맥: origin·this_entity·tool=열쇠·luck). */
    public java.util.List<ItemStack> vaultLoot(String lootTable, double[] origin, org.domi.furnace.server.loot.LootEntity thisEntity, float luck, ItemStack tool) {
        return services().vaultLoot(lootTable, origin, thisEntity, luck, tool);
    }

    /** 데이터 팩 전리품 데이터(인챈트 정의·마법 부여 제공자). 데이터 팩이 없으면 null. */
    public org.domi.furnace.server.loot.LootData lootData() { return services().loot(); }

    /** 탐험 지도 지원(없으면 null). */
    public org.domi.furnace.server.map.ExplorerMaps.Backend explorerMaps() { return services().explorerMaps(); }

    /** ExperienceOrb.award(level, 위치, amount). */
    @Override
    public void awardExperience(double x, double y, double z, int amount, String reason, java.util.UUID trigger, java.util.UUID source) {
        org.domi.furnace.server.entity.ExperienceOrb.award(this, x, y, z, amount, reason, trigger, source);
    }

    public long worldSeed() { return services().seed(); }

    public int[] sharedSpawnPos() { return services().sharedSpawnPos(); }

    public float sharedSpawnAngle() { return services().sharedSpawnAngle(); }

    public int[] sharedSpawnPosOf(String dimension) { return services().sharedSpawnPosOf(dimension); }

    public boolean spawnMonstersAllowed() { return services().spawnMonsters(); }

    public boolean spawnAnimalsAllowed() { return services().spawnAnimals(); }

    /** Level.getNearestPlayer(x, y, z, 거리, ignoreCreativeAndSpectators): 관전자(옵션으로 크리에이티브도) 제외 가장 가까운 플레이어. 거리가 음수면 제한 없음. */
    public Player getNearestPlayer(double x, double y, double z, double dist, boolean ignoreCreative) {
        Player[] best = new Player[1];
        double[] bestD = new double[1];
        java.util.function.Consumer<Player> scan = p -> {
            if (p.isDisconnected() || p.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR) return;
            if (ignoreCreative && p.gameMode() == org.domi.furnace.server.world.GameMode.CREATIVE) return;
            double dx = p.x() - x, dy = p.y() - y, dz = p.z() - z;
            double d = dx * dx + dy * dy + dz * dz;
            if (d < bestD[0]) {
                bestD[0] = d;
                best[0] = p;
            }
        };
        nearestScan(x, z, dist, best, bestD, scan);
        return best[0];
    }

    /** Level.getNearestPlayer(entity, 거리): 관전자가 아닌 가장 가까운 플레이어(거리 안에서), 없으면 null. */
    public Player getNearestPlayer(Entity from, double dist) {
        return getNearestPlayer(from, dist, false);
    }

    /** Level.findNearbyPlayer(entity, 거리, EntitySelector.PLAYER_AFFECTS_SPAWNING)(Paper): 산·관전자 아닌·affectsSpawning 인 가장 가까운 플레이어. */
    public Player getNearestPlayerAffectingSpawning(Entity from, double dist) {
        return getNearestPlayer(from, dist, true);
    }

    /** p 가 이 레벨의 {@link #getNearestPlayerAffectingSpawning} 후보이고 from 에서 dist 보다 가까운가. 근접 색인이 없는 레벨은 늘 거짓. */
    public boolean affectsSpawningWithin(Player p, Entity from, double dist) {
        var idx = services().playerIndex();
        if (idx == null || p.rosterLevel() != idx || p.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR || p.isDisconnected()) return false;
        if (!p.isAlive() || !p.affectsSpawning()) return false;
        double dx = p.x() - from.x(), dy = p.y() - from.y(), dz = p.z() - from.z();
        return dx * dx + dy * dy + dz * dz < dist * dist;
    }

    private Player getNearestPlayer(Entity from, double dist, boolean affectsSpawningOnly) {
        Player[] best = new Player[1];
        double[] bestD = new double[1];
        double fx = from.x(), fy = from.y(), fz = from.z();
        java.util.function.Consumer<Player> scan = p -> {
            if (p.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR || p.isDisconnected()) return;
            if (affectsSpawningOnly && (!p.isAlive() || !p.affectsSpawning())) return;
            double dx = p.x() - fx, dy = p.y() - fy, dz = p.z() - fz;
            double d = dx * dx + dy * dy + dz * dz;
            if (d < bestD[0]) {
                bestD[0] = d;
                best[0] = p;
            }
        };
        nearestScan(fx, fz, dist, best, bestD, scan);
        return best[0];
    }

    /** 근접 후보의 상자 여유(블록) — 거리 비교의 반올림·플레이어 몸 반폭을 덮는다. 격자 칸이 128 이라 거의 공짜다. */
    static final double NEAR_MARGIN = 2.0;

    /**
     * 근접 조회 후보: [x0,x1]×[z0,z1] 와 겹칠 수 있는 플레이어를 forEachPlayer 와 같은 순서로(상위 집합 — 부르는 쪽이 원래 판정을
     * 다시 한다). 색인이 없는 레벨(시험 등)은 forEachPlayer 그대로.
     */
    protected final void forEachPlayerNear(double x0, double z0, double x1, double z1, java.util.function.Consumer<Player> c) {
        var idx = services().playerIndex();
        if (idx == null) services().forEachPlayer(c);
        else idx.forEachNear(x0, z0, x1, z1, c);
    }

    /**
     * "가장 가까운 플레이어"(엄격한 &lt; 로 먼저 찾은 쪽) 훑기를 전체 훑기와 같은 결과로 줄인다. scan 은 bestD 보다 가까울 때만 고른다.
     * 거리 제한이 있으면 그 반경 상자 후보만. 없으면(음수) 먼저 반경 128, 다음 256 상자 후보만 보고, 그 안(≤ 반경²)에서 찾았으면 그것이 전체의
     * 답이다 — 상자 밖 플레이어는 모두 반경² 보다 멀어 이길 수도 비길 수도 없다. 못 찾았으면 전체를 다시 훑는다.
     */
    private void nearestScan(double x, double z, double dist, Player[] best, double[] bestD, java.util.function.Consumer<Player> scan) {
        if (!(dist < 0.0)) {   // NaN 도 여기(옛 코드처럼 bestD = NaN 이라 아무도 못 고른다 — 상자도 NaN 이라 전부 훑는다)
            bestD[0] = dist * dist;
            double r = dist + NEAR_MARGIN;
            forEachPlayerNear(x - r, z - r, x + r, z + r, scan);
            return;
        }
        bestD[0] = Double.MAX_VALUE;
        var idx = services().playerIndex();
        if (idx != null && idx.gridActive()) {
            // 128 안에 없으면 256 으로 한 번 더 — 흩어진 서버에서 시뮬레이션 거리 끝의 몹이 접속자 전부를 훑지 않게
            for (double r0 = org.domi.furnace.server.world.PlayerRoster.NEAREST_FIRST_RADIUS, end = r0 * 2; r0 <= end; r0 *= 2) {
                double r = r0 + NEAR_MARGIN;
                forEachPlayerNear(x - r, z - r, x + r, z + r, scan);
                if (best[0] != null && bestD[0] <= r0 * r0) return;
                best[0] = null;
                bestD[0] = Double.MAX_VALUE;
            }
        }
        services().forEachPlayer(scan);
    }

    /** Level.getNearestEntity(class, 조건, 출처, x, y, z, 상자): 조건에 맞는 것 중 (x,y,z)에 가장 가까운 엔티티(같은 거리면 먼저 찾은 것). */
    public <T extends org.domi.furnace.server.entity.LivingEntity> T getNearestEntity(Class<T> cls,
            org.domi.furnace.server.entity.ai.targeting.TargetingConditions conditions, org.domi.furnace.server.entity.Mob source, double x, double y, double z, AABB box) {
        double best = -1.0;
        T result = null;
        for (T e : getEntitiesOfClass(cls, box, t -> true)) {
            if (!conditions.test(source, e)) continue;
            double dx = e.x() - x, dy = e.y() - y, dz = e.z() - z;
            double d = dx * dx + dy * dy + dz * dz;
            if (best == -1.0 || d < best) {
                best = d;
                result = e;
            }
        }
        return result;
    }

    @Override
    public String biomeAt(int x, int y, int z) { return services().biomeAt(x, y, z); }

    /** NaturalSpawner.getRoughBiome(pos, chunk): 확대 지터 없는 quart 바이옴. */
    public String roughBiomeAt(int x, int y, int z) { return services().roughBiomeAt(x, y, z); }

    // ------------------------------------------------------------------ 지형 생성 기능(묘목·뼛가루)

    /** 이 레벨이 쓰는 feature 표. 기본은 내장 1.21.1 데이터(노이즈 생성기가 있는 월드는 RegionLevel 이 그 표를 준다). */
    protected org.domi.furnace.server.world.gen.feature.BiomeFeatureData featureData() {
        return org.domi.furnace.server.world.LiveFeatures.fallbackData();
    }

    /** 바이옴 확대 지터 시드(feature 안의 바이옴 조회용). */
    protected long featureSeed() { return 0L; }

    @Override
    public LevelFeature configuredFeature(String id) { return org.domi.furnace.server.world.LiveFeatures.configured(featureData(), id); }

    @Override
    public LevelFeature placedFeature(String id) { return org.domi.furnace.server.world.LiveFeatures.placed(featureData(), id); }

    @Override
    public LevelFeature biomeFlowerFeature(String biome, RandomSource random) { return org.domi.furnace.server.world.LiveFeatures.flower(featureData(), biome, random); }

    @Override
    public boolean placeFeature(LevelFeature feature, Pos pos, RandomSource random) {
        return feature instanceof org.domi.furnace.server.world.LiveFeatures.Handle h
                && org.domi.furnace.server.world.LiveFeatures.place(this, h, pos, random, featureSeed());
    }

    @Override
    public boolean placeFeature(LevelFeature feature, Pos pos, RandomSource random, java.util.function.UnaryOperator<java.util.List<long[]>> gate) {
        return feature instanceof org.domi.furnace.server.world.LiveFeatures.Handle h
                && org.domi.furnace.server.world.LiveFeatures.placeGated(this, h, pos, random, featureSeed(), gate);
    }

    /**
     * 플러그인 나무 생성(Paper generateTree): configured feature 를 주어진 난수로 놓는다. 모르는 id 면 null,
     * 구현되지 않은(Noop) feature 면 UnsupportedOperationException. apply 가 거짓이면 쓴 칸만 돌려준다.
     */
    public org.domi.furnace.server.world.LiveFeatures.Placement placeFeatureWith(String id, Pos pos,
            org.domi.furnace.server.world.gen.carver.WorldgenRandom random, boolean apply) {
        var h = org.domi.furnace.server.world.LiveFeatures.configured(featureData(), id);
        if (h == null) return null;
        if (!h.supported()) throw new UnsupportedOperationException("feature not implemented yet: " + id);
        return org.domi.furnace.server.world.LiveFeatures.placeWith(this, h, pos, random, featureSeed(), apply);
    }

    /**
     * 플러그인이 부른 바닐라 ConfiguredFeature/PlacedFeature#place(T-211): {@link org.domi.furnace.server.world.LiveFeatures#placeThrough}. 모르는 id 면 null.
     * sink 가 null 이면 이 레벨에 바로 놓는다.
     */
    public Boolean placeFeatureThrough(String id, boolean placed, Pos pos, org.domi.furnace.server.world.gen.carver.WorldgenRandom random,
            org.domi.furnace.server.world.gen.feature.FeatureWorldView.WriteSink sink) {
        var data = featureData();
        var h = placed ? org.domi.furnace.server.world.LiveFeatures.placed(data, id) : org.domi.furnace.server.world.LiveFeatures.configured(data, id);
        if (h == null) return null;
        if (!h.supported()) throw new UnsupportedOperationException("feature not implemented yet: " + id);
        return org.domi.furnace.server.world.LiveFeatures.placeThrough(this, h, pos, random, featureSeed(), sink);
    }

    /** ChorusFlowerBlock.generatePlant(level, pos, random, 8)(Paper generateTree CHORUS_PLANT). */
    public org.domi.furnace.server.world.LiveFeatures.Placement chorusPlantWith(Pos pos,
            org.domi.furnace.server.world.gen.carver.WorldgenRandom random, boolean apply) {
        return org.domi.furnace.server.world.LiveFeatures.chorusPlant(this, featureData(), pos, random, featureSeed(), apply);
    }

    public void forEachPlayer(java.util.function.Consumer<Player> c) { services().forEachPlayer(c); }

    /** Level.isInWorldBounds: 높이 안이고 -30000000 <= x,z < 30000000(바닐라 isInWorldBoundsHorizontal — 음수 쪽 경계 칸은 안). */
    public boolean isInWorldBounds(Pos pos) {
        return pos.y() >= minBuildHeight() && pos.y() < maxBuildHeight()
                && pos.x() >= -30000000 && pos.z() >= -30000000 && pos.x() < 30000000 && pos.z() < 30000000;
    }

    @Override
    public boolean spawnGolem(boolean iron, Pos bottom, Runnable clear) {
        org.domi.furnace.server.entity.Entity golem;
        if (iron) {
            var g = new org.domi.furnace.server.entity.IronGolem(this, nextEntityId());
            g.setPlayerCreated(true);
            golem = g;
        } else {
            golem = new org.domi.furnace.server.entity.SnowGolem(this, nextEntityId());
        }
        golem.moveTo(bottom.x() + 0.5, bottom.y() + 0.05, bottom.z() + 0.5, 0.0F, 0.0F);
        if (!addFreshEntity(golem.spawnReason(iron ? "BUILD_IRONGOLEM" : "BUILD_SNOWMAN"))) return false;   // 막히면 블록은 그대로(Paper)
        clear.run();
        org.domi.furnace.server.entity.AdvTriggers.summonedNear(this, golem, 5.0);   // 바닐라: 골렘 상자 5칸 안 플레이어에게 summoned_entity
        return true;
    }

    @Override
    public void spawnBabyTurtle(Pos pos, int index) {
        var turtle = new org.domi.furnace.server.entity.Turtle(this, nextEntityId());
        turtle.setAge(-24000);
        turtle.setHomePos(pos);
        turtle.moveTo(pos.x() + 0.3 * index + 0.2, pos.y(), pos.z() + 0.3, 0.0F, 0.0F);
        addFreshEntity(turtle.spawnReason("EGG"));
    }

    /** FrogspawnBlock.spawnTadpoles 의 한 마리: 위치는 칸 + 오프셋, y 는 칸 y − 0.5. persistenceRequired 를 건다. */
    @Override
    public void spawnTadpole(Pos pos, double xOffset, double zOffset, float yRot) {
        var tadpole = new org.domi.furnace.server.entity.Tadpole(this, nextEntityId());
        tadpole.moveTo(pos.x() + xOffset, pos.y() - 0.5, pos.z() + zOffset, yRot, 0.0F);
        tadpole.setPersistenceRequired();
        addFreshEntity(tadpole);
    }

    /** SnifferEggBlock.hatchSniffer: 아기 스니퍼를 칸 가운데(+0.5, +0.5, +0.5)에 만든다. */
    @Override
    public void spawnBabySniffer(Pos pos, float yRot) {
        var sniffer = new org.domi.furnace.server.entity.Sniffer(this, nextEntityId());
        sniffer.setBaby(true);
        sniffer.moveTo(pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5, yRot, 0.0F);
        addFreshEntity(sniffer);
    }

    @Override
    public void spawnGhastling(Pos pos, float yRot) {
        var ghast = new org.domi.furnace.server.entity.HappyGhast(this, nextEntityId());
        ghast.setBaby(true);
        ghast.yHeadRotField(yRot);
        ghast.moveTo(pos.x() + 0.5, pos.y(), pos.z() + 0.5, yRot, 0.0F);
        addFreshEntity(ghast);
        playSound(null, ghast.x(), ghast.y(), ghast.z(), "minecraft:entity.ghastling.spawn", "blocks", 1.0F, 1.0F);
    }

    @Override
    public void angerNearbyPiglins(BlockActor player, boolean requireLineOfSight) {
        if (requireLineOfSight && !game().bool(GameKeys.PIGLINS_GUARD_CHESTS)) return;   // 용기를 열 때(블록을 캘 때는 태그대로)
        if (player != null && player.handle() instanceof org.domi.furnace.server.entity.Player p) {
            org.domi.furnace.server.entity.PiglinAi.angerNearbyPiglins(this, p, requireLineOfSight);
        }
    }

    @Override
    public void spawnSilverfishAt(Pos pos) {
        var sf = new org.domi.furnace.server.entity.Silverfish(this, nextEntityId());
        sf.moveTo(pos.x() + 0.5, pos.y(), pos.z() + 0.5, 0.0F, 0.0F);
        addFreshEntity(sf.spawnReason("SILVERFISH_BLOCK"));
        sf.spawnAnim();
    }

    @Override
    public Object spawnFallingBlock(Pos pos, int state) { return org.domi.furnace.server.entity.FallingBlockEntity.fall(this, pos, state); }

    @Override
    public boolean spawnWither(Pos bottomCenter, boolean axisX, Runnable clear) {
        var wither = new org.domi.furnace.server.entity.WitherBoss(this, nextEntityId());
        float yaw = axisX ? 0.0F : 90.0F;
        wither.moveTo(bottomCenter.x() + 0.5, bottomCenter.y() + 0.55, bottomCenter.z() + 0.5, yaw, 0.0F);
        wither.setYBodyRot(yaw);
        wither.makeInvulnerable();
        if (!addFreshEntity(wither.spawnReason("BUILD_WITHER"))) return false;
        clear.run();
        org.domi.furnace.server.entity.AdvTriggers.summonedNear(this, wither, 50.0);   // 상자 50칸 안 플레이어에게 summoned_entity
        return true;
    }

    /** TntBlock.explode: 점화된 TNT 엔티티를 칸 가운데 윗부분에 만든다(owner 는 점화한 생물). */
    @Override
    public void spawnPrimedTnt(Pos pos, BlockActor igniter, int fuse, org.domi.furnace.api.event.cause.CauseChain why) {
        spawnPrimedTntOwned(pos, igniter != null && igniter.handle() instanceof Player p ? p : null, fuse, why);
    }

    /** 점화한 생물(Targetable — 투사체를 쏜 몹 포함)을 바로 주인으로. */
    @Override
    public void spawnPrimedTntOwned(Pos pos, org.domi.furnace.server.entity.Targetable owner, int fuse, org.domi.furnace.api.event.cause.CauseChain why) {
        var tnt = new org.domi.furnace.server.entity.PrimedTnt(this, nextEntityId(), pos.x() + 0.5, pos.y(), pos.z() + 0.5, owner);
        if (why != null) tnt.setOrigin(why);   // 넣기 전에 — EntitySpawnEvent 도 원인을 본다
        if (fuse >= 0) tnt.setFuse(fuse);
        else if (fuse == -2) tnt.setFuse(random().nextInt(tnt.getFuse() / 4) + tnt.getFuse() / 8);   // 폭발에 휘말린 TNT: 생성 난수 다음에 도화선 난수
        addFreshEntity(tnt);
    }

    /** Level.explode(source, x, y, z, radius, fire, interaction): 폭발 계산 → 소리·패킷·블록 부수기. 만든 Explosion 을 돌려준다. */
    public Explosion explode(Entity source, double x, double y, double z, float radius, boolean fire, Explosion.BlockInteraction interaction) {
        Explosion e = new Explosion(this, source, x, y, z, radius, fire, interaction);
        e.explode();
        return e;
    }

    /** explode 에 피해 원인 엔티티(causing)를 따로 준 것: 불화살로 터진 TNT 수레처럼 폭발 엔티티와 원인이 다를 때. */
    public Explosion explode(Entity source, org.domi.furnace.server.entity.Targetable causing, double x, double y, double z, float radius, boolean fire, Explosion.BlockInteraction interaction) {
        Explosion e = new Explosion(this, source, x, y, z, radius, fire, interaction).withCausing(causing);
        e.explode();
        return e;
    }

    /**
     * 리스폰 지점 폭발(침대·정박기의 level.explode(null, badRespawnPointExplosion(center), 계산기, center, 5.0, 불, BLOCK)).
     * overridePos 가 null 이 아니면 그 칸의 폭발 저항을 resistance 로(정박기 옆 물).
     */
    public Explosion explodeBadRespawnPoint(double x, double y, double z, Pos overridePos, float resistance, int explodedState) {
        return explodeBadRespawnPoint(x, y, z, overridePos, resistance, explodedState, null);
    }

    /** causedBy: 블록을 터뜨린 쪽(쓴 플레이어 — 원인 사슬에만 쓰고 피해·게임 이벤트의 원인은 바닐라처럼 없음). */
    public Explosion explodeBadRespawnPoint(double x, double y, double z, Pos overridePos, float resistance, int explodedState,
                                            org.domi.furnace.api.event.cause.CauseChain causedBy) {
        Explosion e = new Explosion(this, null, x, y, z, 5.0F, true, destroyType("BLOCK")).badRespawnPoint(overridePos, resistance).explodedBlock(explodedState)
                .causedBy(causedBy);
        e.explode();
        return e;
    }

    /** 계산기·입자·소리를 지정한 폭발(윈드 차지). */
    public Explosion explode(Entity source, double x, double y, double z, float radius, Explosion.Calculator calc, int small, int large, String sound) {
        Explosion e = new Explosion(this, source, x, y, z, radius, false, Explosion.BlockInteraction.TRIGGER_BLOCK).withCalculator(calc, small, large, sound);
        e.explode();
        return e;
    }

    /** ExplosionInteraction → BlockInteraction (게임 규칙 반영). kind: NONE, BLOCK, MOB, TNT, TRIGGER. */
    public Explosion.BlockInteraction destroyType(String kind) { return destroyType(kind, this::gameRule); }

    /** {@link #destroyType(String)} 의 몸통: gameRule 은 참거짓 게임 규칙 읽기(NMS Level#explode 다리가 서버 규칙으로 부른다). */
    public static Explosion.BlockInteraction destroyType(String kind, java.util.function.Predicate<String> gameRule) {
        return switch (kind) {
            case "NONE" -> Explosion.BlockInteraction.KEEP;
            case "BLOCK" -> gameRule.test("blockExplosionDropDecay") ? Explosion.BlockInteraction.DESTROY_WITH_DECAY : Explosion.BlockInteraction.DESTROY;
            case "MOB" -> gameRule.test("mobGriefing")
                    ? (gameRule.test("mobExplosionDropDecay") ? Explosion.BlockInteraction.DESTROY_WITH_DECAY : Explosion.BlockInteraction.DESTROY)
                    : Explosion.BlockInteraction.KEEP;
            case "STANDARD" -> Explosion.BlockInteraction.DESTROY;
            case "TNT" -> gameRule.test("tntExplosionDropDecay") ? Explosion.BlockInteraction.DESTROY_WITH_DECAY : Explosion.BlockInteraction.DESTROY;
            default -> Explosion.BlockInteraction.TRIGGER_BLOCK;
        };
    }

    /** UUID 로 엔티티·플레이어를 찾는다(없으면 null). 플레이어는 이 region 이 보는 범위 밖이면 못 찾는다. */
    public org.domi.furnace.server.entity.Targetable getTargetableByUuid(java.util.UUID uuid) {
        var e = entities.get(uuid);
        if (e instanceof org.domi.furnace.server.entity.Targetable t) return t;
        org.domi.furnace.server.entity.Player[] found = new org.domi.furnace.server.entity.Player[1];
        services().forEachPlayer(p -> { if (uuid.equals(p.uuid())) found[0] = p; });
        return found[0];
    }

    /**
     * Block.pushEntitiesUp: joinUnoptimized(from 충돌, to 충돌, ONLY_SECOND) 을 칸으로 옮긴 모양이 비면 끝. 아니면 그 경계 상자와 겹치는
     * 관전자 아닌 엔티티마다 상자를 1 올려 모양 쪽으로 -1 만큼 내린 충돌 거리 d 를 구해 teleportRelative(0, 1 + d, 0).
     * 엔티티는 모양이 아니라 경계 상자와만 겹치면 된다(바닐라 getEntities(null, shape.bounds())).
     */
    @Override
    public int pushEntitiesUp(int from, int to, Pos pos) {
        Shape s = Shape.joinOnlySecond(B.behavior(from).getCollisionShape(from, this, pos, CollisionContext.EMPTY),
                B.behavior(to).getCollisionShape(to, this, pos, CollisionContext.EMPTY)).move(pos.x(), pos.y(), pos.z());
        if (s.isEmpty()) return to;
        double[] b = s.bounds();
        org.domi.furnace.server.entity.AABB box = new org.domi.furnace.server.entity.AABB(b[0], b[1], b[2], b[3], b[4], b[5]);
        for (Entity e : getEntities(null, box, t -> !t.isSpectator())) {
            double d = s.collide(1, e.boundingBox().move(0.0, 1.0, 0.0), -1.0);
            e.teleportRelative(0.0, 1.0 + d, 0.0);
        }
        forEachPlayerIn(box, p -> {
            if (p.isSpectator()) return;
            double d = s.collide(1, p.boundingBox().move(0.0, 1.0, 0.0), -1.0);
            p.teleportRelative(0.0, 1.0 + d, 0.0);
        });
        return to;
    }

    /** 상자와 겹치는 플레이어들(Level.getEntitiesOfClass(Player.class, box) 의 플레이어 쪽). */
    @Override
    public void forEachPlayerIn(org.domi.furnace.server.entity.AABB box, java.util.function.Consumer<Player> c) {
        forEachPlayerNear(box.minX() - NEAR_MARGIN, box.minZ() - NEAR_MARGIN, box.maxX() + NEAR_MARGIN, box.maxZ() + NEAR_MARGIN, p -> {
            if (!p.isDisconnected() && p.boundingBox().intersects(box)) c.accept(p);
        });
    }

    /** Level.getNearestPlayer(조건, 출처, x, y, z): 조건에 맞는 플레이어 중 (x,y,z)에 가장 가까운 것. */
    public Player getNearestPlayer(org.domi.furnace.server.entity.ai.targeting.TargetingConditions conditions, org.domi.furnace.server.entity.Mob source,
            double x, double y, double z) {
        Player[] best = new Player[1];
        double[] bestD = {-1.0};
        // 사거리 밖(조건 검사가 어차피 거짓)인 플레이어는 조건을 부르지 않고 건너뛴다 — 검사 순서의 조건들은 모두 부수 효과 없는 판정이다(X1).
        final double far = source == null ? Double.POSITIVE_INFINITY : conditions.farLimitSqr();
        java.util.function.Consumer<Player> scan = p -> {
            if (p.isDisconnected()) return;
            if (far != Double.POSITIVE_INFINITY) {
                double fx = source.x() - p.x(), fy = source.y() - p.y(), fz = source.z() - p.z();
                if (fx * fx + fy * fy + fz * fz > far) return;
            }
            if (!conditions.test(source, p)) return;
            double dx = p.x() - x, dy = p.y() - y, dz = p.z() - z;
            double d = dx * dx + dy * dy + dz * dz;
            if (bestD[0] == -1.0 || d < bestD[0]) {
                bestD[0] = d;
                best[0] = p;
            }
        };
        if (far != Double.POSITIVE_INFINITY && far >= 0.0) {   // 사거리 밖은 위에서 어차피 건너뛴다 — 그 상자 후보만
            double r = Math.sqrt(far) + NEAR_MARGIN, sx = source.x(), sz = source.z();
            forEachPlayerNear(sx - r, sz - r, sx + r, sz + r, scan);
        } else {
            services().forEachPlayer(scan);
        }
        return best[0];
    }

    /**
     * EntityType.spawn(egg): create → moveTo(무작위 방향) → 머리·몸통 방향 → finalizeSpawn → 추가 → 주변 소리.
     * snapToGround 면 칸 위에서 충돌 모양에 닿을 때까지 내려놓는다(getYOffset).
     */
    @Override
    public boolean spawnMobFromEgg(String entityType, Pos pos, boolean snapToGround, boolean extendDown) {
        return spawnMobFromEgg(entityType, pos, snapToGround, extendDown, org.domi.furnace.server.entity.spawn.SpawnReason.SPAWN_EGG);
    }

    @Override
    public boolean spawnMobFromEgg(String entityType, Pos pos, boolean snapToGround, boolean extendDown,
            org.domi.furnace.server.entity.spawn.SpawnReason reason) {
        return spawnMob(entityType, pos, snapToGround, extendDown, reason) != null;
    }

    /** EntityType.spawn(level, pos, reason, snapToGround, extendDown) — 만든 몹(몹이 아니면 null). */
    public org.domi.furnace.server.entity.Mob spawnMob(String entityType, Pos pos, boolean snapToGround, boolean extendDown,
            org.domi.furnace.server.entity.spawn.SpawnReason reason) {
        return spawnMob(entityType, pos, snapToGround, extendDown, reason,
                reason == org.domi.furnace.server.entity.spawn.SpawnReason.DISPENSER ? "DISPENSE_EGG" : "SPAWNER_EGG");
    }

    /** pluginReason: 플러그인 CreatureSpawnEvent 의 원인 이름(바닐라 동작에는 영향 없음). */
    public org.domi.furnace.server.entity.Mob spawnMob(String entityType, Pos pos, boolean snapToGround, boolean extendDown,
            org.domi.furnace.server.entity.spawn.SpawnReason reason, String pluginReason) {
        return spawnEntityFromStack(entityType, pos, snapToGround, extendDown, reason, pluginReason, null, null) instanceof
                org.domi.furnace.server.entity.Mob mob ? mob : null;
    }

    @Override
    public boolean spawnMobFromEgg(String entityType, Pos pos, boolean snapToGround, boolean extendDown,
            org.domi.furnace.server.entity.spawn.SpawnReason reason, ItemStack stack, BlockActor player) {
        return spawnEntityFromStack(entityType, pos, snapToGround, extendDown, reason,
                reason == org.domi.furnace.server.entity.spawn.SpawnReason.DISPENSER ? "DISPENSE_EGG" : "SPAWNER_EGG", stack, player) != null;
    }

    /** EntityType.getYOffset: 칸 위에서 아래로 떨어뜨려 바닥에 맞출 높이(extendDown 이면 한 칸 아래까지). 충돌은 getCollisions(null, 칸) — 단단한 엔티티 몸 포함. */
    public double snapOffset(Entity e, Pos pos, boolean extendDown) {
        e.setPos(pos.x() + 0.5, pos.y() + 1, pos.z() + 0.5);
        AABB box = new AABB(pos.x(), pos.y(), pos.z(), pos.x() + 1.0, pos.y() + 1.0, pos.z() + 1.0);
        if (extendDown) box = box.expandTowards(0.0, -1.0, 0.0);
        return 1.0 + Entity.collideWithShapes(0.0, extendDown ? -2.0 : -1.0, 0.0, e.boundingBox(), collisions(null, box))[1];
    }

    /**
     * EntityType.spawn(level, stack, player, pos, reason, snapToGround, extendDown): create → 바닥에 맞춤 → moveTo(무작위 방향) → (몹이면) 머리·몸통 방향·finalizeSpawn →
     * 아이템 설정(이름·entity_data, createDefaultStackConfig) → 추가 → (몹이면) 주변 소리. stack 이 없으면 몹만 만든다(몹이 아니면 null).
     * 알의 entity_data 가 몹이 아닌 종류(배·수레 등)를 가리키면 그것도 만든다.
     */
    public Entity spawnEntityFromStack(String entityType, Pos pos, boolean snapToGround, boolean extendDown,
            org.domi.furnace.server.entity.spawn.SpawnReason reason, String pluginReason, ItemStack stack, BlockActor player) {
        if (gameEvents().preCreatureSpawn(dimension(), pos.x(), pos.y(), pos.z(), entityType, pluginReason) != org.domi.furnace.server.plugin.GameEvents.PreSpawn.GO) return null;
        Entity e = org.domi.furnace.server.entity.Entities.create(this, entityType);
        if (e == null) return null;
        org.domi.furnace.server.entity.Mob mob = e instanceof org.domi.furnace.server.entity.Mob m ? m : null;
        if (mob == null && stack == null) return null;
        double d0 = snapToGround ? snapOffset(e, pos, extendDown) : 0.0;
        e.moveTo(pos.x() + 0.5, pos.y() + d0, pos.z() + 0.5, org.domi.furnace.server.entity.ai.control.Mth.wrapDegrees(random.nextFloat() * 360.0F), 0.0F);
        if (mob != null) {
            mob.setYHeadRot(mob.yRot());
            mob.setYBodyRot(mob.yRot());
            if (mob instanceof org.domi.furnace.server.entity.Villager v) v.setFinalizeReason(reason);
            if (mob instanceof org.domi.furnace.server.entity.Raider r) r.setFinalizeReason(reason);   // 알·발사기 마녀도 습격에 참여
            mob.finalizeSpawnGroup(random, getCurrentDifficultyAt(mob.blockPosition()), null);   // 무리 데이터 경로(AgeableMob·말 능력치)
        }
        org.domi.furnace.server.entity.EntityStackConfig.apply(this, stack, player, e);
        addFreshEntityWithPassengers(mob != null ? mob.spawnReason(pluginReason) : e);
        if (mob != null && !mob.isRemoved()) mob.playAmbientSound();   // 1.21.4 spawn: 더한 뒤에(entity_data 의 Silent 가 먼저 먹는다)
        return e;
    }

    /**
     * MobBucketItem.spawn → EntityType.spawn(level, 양동이, null, pos, BUCKET, true, false): create → 칸 위에서 바닥에 맞춰 내림 → moveTo(무작위 방향) →
     * 머리·몸통 방향 → finalizeSpawn(BUCKET) → 이름(custom_name) → loadFromBucketTag → setFromBucket(true) → 추가 → 주변 소리.
     * 이름과 entity_data 는 createDefaultStackConfig 가 입힌다(EntityStackConfig).
     */
    public org.domi.furnace.server.entity.Mob spawnMobFromBucket(String entityType, ItemStack bucket, Pos pos) {
        if (gameEvents().preCreatureSpawn(dimension(), pos.x(), pos.y(), pos.z(), entityType, "SPAWNER_EGG") != org.domi.furnace.server.plugin.GameEvents.PreSpawn.GO) return null;
        Entity e = org.domi.furnace.server.entity.Entities.create(this, entityType);
        if (!(e instanceof org.domi.furnace.server.entity.Mob mob)) return null;
        mob.setPos(pos.x() + 0.5, pos.y() + 1, pos.z() + 0.5);
        AABB box = new AABB(pos.x(), pos.y(), pos.z(), pos.x() + 1.0, pos.y() + 1.0, pos.z() + 1.0);
        double d0 = 1.0 + Entity.collideWithShapes(0.0, -1.0, 0.0, mob.boundingBox(), collisions(null, box))[1];   // getYOffset 과 같다
        mob.moveTo(pos.x() + 0.5, pos.y() + d0, pos.z() + 0.5, org.domi.furnace.server.entity.ai.control.Mth.wrapDegrees(random.nextFloat() * 360.0F), 0.0F);
        mob.setYHeadRot(mob.yRot());
        mob.setYBodyRot(mob.yRot());
        mob.finalizeSpawnGroup(random, getCurrentDifficultyAt(mob.blockPosition()), null, org.domi.furnace.server.entity.spawn.SpawnReason.BUCKET);
        org.domi.furnace.server.entity.EntityStackConfig.apply(this, bucket, null, mob);
        mob.spawnReason("SPAWNER_EGG");   // Paper EntityType.spawn(양동이): 발사기가 아니면 이유는 모두 SPAWNER_EGG
        if (mob instanceof org.domi.furnace.server.entity.Bucketable b) {
            b.loadFromBucketTag(org.domi.furnace.server.entity.Bucketable.bucketTag(bucket));
            b.setFromBucket(true);
        }
        addFreshEntityWithPassengers(mob);
        mob.playAmbientSound();   // 1.21.4: 울음소리는 월드에 넣은 뒤(EntityType.create 에서 빠졌다)
        return mob;
    }

    // ------------------------------------------------------------------ 빛

    private org.domi.furnace.server.light.LevelLight lightEngine;

    private final LightWorldImpl lightWorld = new LightWorldImpl();

    private final class LightWorldImpl implements org.domi.furnace.server.light.LightWorld {
        // 빛 계산은 이웃 청크 칸을 번갈아 읽는다 — 한 계산 동안만 쓰는 8×8 직접 사상 캐시(청크 조회는 해시 맵이라 비싸다).
        private final int[] cacheX = new int[64], cacheZ = new int[64];
        private final ChunkColumn[] cacheCol = new ChunkColumn[64];
        // 이번 계산에서 이미 "빛이 바뀜"으로 적은 섹션(직접 사상). 섹션 경계의 칸은 둘레 섹션을 최대 8개씩 적어 같은 것을 수없이 다시 적는다.
        // 한 계산 안에서는 적은 표시를 걷어 가거나 청크를 직렬화·저장하는 일이 없으므로 두 번째부터는 하는 일이 없다.
        private final long[] marked = new long[128];

        boolean alreadyMarked(int sx, int sy, int sz, boolean sky) {
            if (depth == 0) return false;
            int i = sx & 3 | (sz & 3) << 2 | (sy & 3) << 4 | (sky ? 64 : 0);
            long k = org.domi.furnace.server.light.LightEngine.pack(sx, sy, sz);
            if (marked[i] == k) return true;
            marked[i] = k;
            return false;
        }

        private int depth;   // lightChunk 안에서 runUpdates 를 다시 부르므로 중첩 횟수로 센다

        private ChunkColumn col(int cx, int cz) {
            if (depth == 0) return chunk(cx, cz);
            int i = cx & 7 | (cz & 7) << 3;
            ChunkColumn c = cacheCol[i];
            if (c != null && cacheX[i] == cx && cacheZ[i] == cz) return c;
            c = chunk(cx, cz);
            if (c != null) {
                cacheX[i] = cx;
                cacheZ[i] = cz;
                cacheCol[i] = c;
            }
            return c;
        }

        public void begin() {
            if (depth++ == 0) {
                java.util.Arrays.fill(cacheCol, null);
                java.util.Arrays.fill(marked, Long.MIN_VALUE);
                lastBlockedX = Integer.MIN_VALUE;
            }
        }

        public void end() {
            if (--depth == 0) java.util.Arrays.fill(cacheCol, null);
        }

        public org.domi.furnace.server.light.ChunkLight light(int cx, int cz) {
            ChunkColumn c = col(cx, cz);
            return c == null ? null : c.light();
        }

        public int state(int x, int y, int z) {
            if (y < minBuildHeight() || y >= maxBuildHeight()) return StateIds.VOID_AIR;
            return col(x >> 4, z >> 4).getBlock(x & 15, y, z & 15);
        }

        public int unloadedState() { return bedrockState; }

        @Override
        public int uniformSectionState(int cx, int sy, int cz) {
            ChunkColumn c = col(cx, cz);
            int i = c == null ? -1 : sy - (c.minY() >> 4);
            return i < 0 || i >= c.sectionCount() ? -1 : c.sectionUniformBlock(i);
        }

        @Override
        public boolean sectionMayEmit(int cx, int sy, int cz) {
            ChunkColumn c = col(cx, cz);
            int i = c == null ? -1 : sy - (c.minY() >> 4);
            return i < 0 || i >= c.sectionCount() || c.sectionMaybeHas(i, org.domi.furnace.server.light.LightTables.EMITS);
        }

        @Override
        public boolean sectionHasOnlyAir(int cx, int sy, int cz) {
            ChunkColumn c = col(cx, cz);
            int i = c == null ? -1 : sy - (c.minY() >> 4);
            if (c == null) return org.domi.furnace.server.light.LightWorld.super.sectionHasOnlyAir(cx, sy, cz);
            return i < 0 || i >= c.sectionCount() || c.sectionOnlyAirExact(i);   // 월드 높이 밖 구역은 없다(void_air) — computeSources 는 묻지 않는다
        }

        public int extraEmission(int x, int y, int z) { return virtualLights().emission(x, y, z); }

        // 같은 섹션 연속 기록은 건너뛴다(전파 중 매 칸 불린다)
        private int lastX = Integer.MIN_VALUE, lastY, lastZ;
        private boolean lastSky;

        public void lightChanged(int x, int y, int z, boolean sky) {
            // SectionPos.aroundAndAtBlockPos: (x±1, y±1, z±1) 상자가 걸친 섹션 전부
            int x0 = (x - 1) >> 4, x1 = (x + 1) >> 4, y0 = (y - 1) >> 4, y1 = (y + 1) >> 4, z0 = (z - 1) >> 4, z1 = (z + 1) >> 4;
            if (x0 == x1 && y0 == y1 && z0 == z1) {
                if (x0 == lastX && y0 == lastY && z0 == lastZ && sky == lastSky) return;
                lastX = x0; lastY = y0; lastZ = z0; lastSky = sky;
            }
            for (int sx = x0; sx <= x1; sx++) for (int sy = y0; sy <= y1; sy++) for (int sz = z0; sz <= z1; sz++) markLightChanged(sx, sy, sz, sky);
        }

        void resetLast() {
            lastX = Integer.MIN_VALUE;
            java.util.Arrays.fill(marked, Long.MIN_VALUE);
        }

        private int lastBlockedX = Integer.MIN_VALUE, lastBlockedZ;

        /**
         * 감소 전파가 안 올라온 청크 U 의 칸에서 멈췄다: U 와, U 를 거쳐 빛이 닿았을 수 있는(그 칸에서 14칸 안) 안 올라온 이웃을 "저장 빛을
         * 믿지 말 것"으로 적는다. 올라온 이웃은 고칠 길이 없다(지금도 그렇다 — 감소가 U 를 건너가지 못한다).
         */
        @Override
        public void decreaseBlocked(int x, int y, int z) {
            if (x == lastBlockedX && z == lastBlockedZ) return;   // 같은 열의 높이만 다른 칸은 같은 표시
            lastBlockedX = x;
            lastBlockedZ = z;
            var stale = lightStale();
            int ux = x >> 4, uz = z >> 4;
            stale.mark(ux, uz);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    int nx = ux + dx, nz = uz + dz;
                    int ddx = Math.max(0, Math.max(nx * 16 - x, x - (nx * 16 + 15)));
                    int ddz = Math.max(0, Math.max(nz * 16 - z, z - (nz * 16 + 15)));
                    if (ddx + ddz > 14) continue;   // 그 칸의 빛은 많아야 14 — 14칸 넘게는 못 간다
                    // 올라와 있는 이웃도 표시한다: 내려간 U 를 돌아 들어온 빛은 그 이웃에서도 줄지 않는다 — 다음에 올릴 때 다시 계산해야
                    // 지워진다(옛 경로는 올릴 때마다 다시 계산해 지웠다. PR #304 검토 R1)
                    stale.mark(nx, nz);
                }
            }
        }

        public int minY() { return minBuildHeight(); }

        public int maxY() { return maxBuildHeight(); }
    }
    private final int bedrockState = blocks.defaultState("minecraft:bedrock");

    public org.domi.furnace.server.light.LevelLight lightEngine() {
        if (lightEngine == null) {
            lightEngine = new org.domi.furnace.server.light.LevelLight(lightWorld, hasSkyLight());
            if (asyncLight()) lightEngine.deferSources(true);   // 빛 작업 모드: 원천 높이는 빛 작업이 고친다
            lightEngine.hold(relightHold());   // 빛 다시 계산(T-197) 중인 둘레의 검사는 끼운 뒤로 붙잡는다
        }
        return lightEngine;
    }

    /** 새로 올라온 청크의 빛을 만든다(ThreadedLevelLightEngine.lightChunk). 이미 빛이 있으면 가장자리만 이웃과 맞춘다. */
    public void lightNewChunk(int cx, int cz) {
        ChunkColumn col = chunk(cx, cz);
        if (col == null) return;
        awaitLightIdle();   // 빛 작업 모드: 그 자리 계산은 빛 작업이 쉴 때만(보이는 빛 배열을 그 자리에서 고친다)
        // 내려가 있는 동안 이웃에서 빛을 줄이는 전파가 이 청크에서 막혔다 → 디스크 빛은 낡았을 수 있어 믿지 않고 다시 계산한다
        // 표시 번호를 잡아 두고, 고친 빛이 디스크에 써지면 지운다(World.saveChunkAsync — 그 전에 죽어도 표시가 남는다)
        var staleSet = lightStale();
        boolean stale = staleSet.contains(cx, cz);
        long staleSeq = stale ? staleSet.markSeq(cx, cz) : 0;
        boolean stored = col.lightStored();
        col.lightStored(false);
        if (stored && stale) {
            // 옛 디스크 경로와 똑같이: 고립 계산 + 가장자리 맞추기(이 청크 칸을 처음부터 다시 쓰는 lightChunk 는 이웃 섹션까지 바뀜으로
            // 표시해 빛 갱신 패킷이 옛 경로보다 많아진다)
            col.light(null);
            col.lightPrecomputed(false);
            stored = false;
            precomputeLight(col, cx, cz, bedrockState, hasSkyLight());
        } else if (stored && !col.lightPrecomputed()) {
            precomputeLight(col, cx, cz, bedrockState, hasSkyLight());   // 동기 경로(생성 풀을 안 거침): 하늘빛 원천만 센다
        }
        boolean precomputed = col.lightPrecomputed();
        col.lightPrecomputed(false);
        lightNewChunk0(col, cx, cz, precomputed, stored, staleSeq);
    }

    private void lightNewChunk0(ChunkColumn col, int cx, int cz, boolean precomputed, boolean stored, long staleSeq) {
        initialLightChunk = (long) cx << 32 | (cz & 0xFFFFFFFFL);
        initialLightChanged = false;
        try {
            if (precomputed) {   // 생성 스레드가 청크 안쪽 빛을 이미 계산했다 — 이웃과 가장자리만 맞춘다
                lightEngine().attachPrecomputed(cx, cz);
            } else {
                if (col.light() == null) col.light(new org.domi.furnace.server.light.ChunkLight());
                lightEngine().lightChunk(cx, cz);
            }
        } finally {
            initialLightChunk = Long.MIN_VALUE;
        }
        // 표시 때문에 다시 계산했거나(낡은 디스크 빛) 저장 빛을 가장자리 맞추기가 고쳤으면 디스크도 고치게 저장 대상으로
        if (staleSeq != 0) col.lightStaleSeq(staleSeq);
        if ((staleSeq != 0 || stored && initialLightChanged) && col.markLightDirty()) markDirty(cx, cz);
        reapplyVirtualLights(cx, cz);
    }

    private final org.domi.furnace.server.world.LightStaleChunks ownLightStale = org.domi.furnace.server.world.LightStaleChunks.detached();

    /** 저장 빛을 믿으면 안 되는 청크 표(region 레벨은 월드가 가진 하나 — 디스크에 남는다). */
    protected org.domi.furnace.server.world.LightStaleChunks lightStale() { return ownLightStale; }

    /** 다시 올라온 청크의 가짜 광원을 빛 엔진에 다시 건다(생성 스레드의 미리 계산은 그것을 모른다). 이웃으로 번지는 빛은 방송한다. */
    private void reapplyVirtualLights(int cx, int cz) {
        var vl = virtualLights();
        if (vl.isEmpty()) return;
        long[] src = vl.sourcesIn(cx, cz);
        if (src.length == 0) return;
        initialLightChunk = (long) cx << 32 | (cz & 0xFFFFFFFFL);
        try {
            for (long p : src) {
                lightEngine().emissionChanged(org.domi.furnace.server.light.LightEngine.px(p), org.domi.furnace.server.light.LightEngine.py(p),
                        org.domi.furnace.server.light.LightEngine.pz(p));
            }
            lightEngine().runUpdates();
            // 내려가 있는 동안 지운 광원: 빛을 다 맞춘 지금 지운다 — 감소 전파가 로드된 이웃 청크에 남은 낡은 빛까지 정리한다
            long[] retired = vl.retiredIn(cx, cz);
            for (long p : retired) {
                int x = org.domi.furnace.server.light.LightEngine.px(p), y = org.domi.furnace.server.light.LightEngine.py(p),
                        z = org.domi.furnace.server.light.LightEngine.pz(p);
                if (vl.set(org.domi.furnace.server.light.VirtualLights.RETIRED, x, y, z, 0)) lightEngine().emissionChanged(x, y, z);
            }
            if (retired.length > 0) lightEngine().runUpdates();
        } finally {
            initialLightChunk = Long.MIN_VALUE;
        }
    }

    /** 생성 스레드에서 청크 안쪽 빛을 미리 계산한다(월드 상태를 읽지 않는다). 올릴 때 lightNewChunk 가 가장자리를 맞춘다. */
    public static void precomputeLight(ChunkColumn col, int cx, int cz, int bedrockState, boolean hasSkyLight) {
        col.motionBlockingHeightmap();   // 높이 지도도 첫 사용 때 틱 스레드에서 열마다 훑지 않게 미리 채운다
        final int base = col.minY() >> 4;
        var reader = new org.domi.furnace.server.light.LevelLight.StateReader() {
            @Override public int state(int x, int y, int z) { return col.getBlock(x & 15, y, z & 15); }

            @Override public int uniformSectionState(int sectionY) { return col.sectionUniformBlock(sectionY - base); }

            @Override public boolean sectionMayEmit(int sectionY) {
                return col.sectionMaybeHas(sectionY - base, org.domi.furnace.server.light.LightTables.EMITS);
            }

            @Override public boolean sectionHasOnlyAir(int chunkX, int sectionY, int chunkZ) { return col.sectionOnlyAirExact(sectionY - base); }
        };
        if (col.light() != null) {
            // 디스크에서 읽은 빛(T-012): 고립 계산은 건너뛰고 하늘빛 원천만 센다(바닐라 initializeLightSources). 가장자리는 올릴 때 맞춘다
            if (col.lightStored() && !col.lightPrecomputed()) {
                org.domi.furnace.server.light.LevelLight.computeStoredSources(col.light(), cx, cz, reader, col.minY(), col.maxY() + 1, hasSkyLight);
                if (col.light().foreign()) {   // Paper 가 쓴 빛
                    org.domi.furnace.server.light.LevelLight.respreadEmitters(col.light(), cx, cz, reader, bedrockState, col.minY(), col.maxY() + 1);
                    col.light().foreign(false);
                }
                col.lightPrecomputed(true);
            }
            return;
        }
        col.light(org.domi.furnace.server.light.LevelLight.computeIsolated(cx, cz, reader, bedrockState, col.minY(), col.maxY() + 1, hasSkyLight));
        col.lightPrecomputed(true);
    }

    public int lightBedrockState() { return bedrockState; }

    /**
     * 그 칸의 빛 검사를 건다(Paper LevelLightEngine#checkBlock, T-205): 하늘빛 원천을 지금 블록으로 고치고 두 빛에 검사를 건다(Starlight 의 검사는 원천까지
     * 다시 본다). 계산은 다음 runLightUpdates(틱 끝) — 빛 다시 계산이 둘레를 계산하는 동안이면 끼운 뒤로 붙잡힌다. 소유 스레드에서. 높이 밖이거나 청크가
     * 없거나 빛이 켜지지 않았으면 false(Paper 처럼 버린다).
     */
    public boolean checkLightAt(int x, int y, int z) {
        if (y < minBuildHeight() || y >= maxBuildHeight()) return false;
        ChunkColumn col = chunk(x >> 4, z >> 4);
        if (col == null || col.light() == null || !col.light().lightEnabled) return false;
        lightEngine().blockChanged(x, y, z);
        return true;
    }

    /** 그 청크가 로드돼 있고 빛이 만들어져 있는가. */
    public boolean hasLight(int cx, int cz) {
        ChunkColumn col = chunk(cx, cz);
        return col != null && col.light() != null;
    }

    private org.domi.furnace.server.light.VirtualLights ownVirtualLights;

    /** 이 차원의 가짜 광원 표(region 레벨은 월드가 가진 하나를 함께 쓴다 — region 이 합쳐지고 나뉘어도 따라간다). */
    public org.domi.furnace.server.light.VirtualLights virtualLights() {
        var v = ownVirtualLights;
        if (v == null) ownVirtualLights = v = new org.domi.furnace.server.light.VirtualLights();
        return v;
    }

    /**
     * 그 주인의 가짜 광원을 level(0 이면 지움)로 두고, 실제 발광이 바뀌었으면 바로 빛을 다시 계산한다(바뀐 섹션은 다음 방송에 실린다).
     * 소유 스레드에서. 청크가 없거나 빛이 아직 없거나 높이 밖이면 false. 실제 발광이 바뀌었으면 true.
     */
    public boolean setVirtualLight(Object owner, int x, int y, int z, int level) {
        if (y < minBuildHeight() || y >= maxBuildHeight()) return false;
        ChunkColumn col = chunk(x >> 4, z >> 4);
        if (col == null) return false;
        if (!virtualLights().set(owner, x, y, z, level)) return false;
        if (col.light() != null) {
            lightEngine().emissionChanged(x, y, z);
            runLightUpdates();
        }
        return true;
    }

    /**
     * 쌓인 빛 갱신을 지금 이 스레드에서 끝까지 실행(LevelLightEngine.runLightUpdates). 빛 작업 모드면 도는 묶음을 기다려 게시하고 밀린 일까지
     * 여기서 한다 — 빛을 곧바로 봐야 하는 경로(새 청크, 가짜 광원 API, 청크째 다시 보내기, 재생성, 시험)용. 틱 끝은 {@link #lightTickEnd}.
     */
    public void runLightUpdates() {
        awaitLightIdle();
        if (lightEngine != null && lightEngine.hasWork()) lightEngine.runUpdates();
    }

    // ------------------------------------------------------------------ 빛 작업 모드(T-064, furnace.properties light.async)
    //
    // 바닐라 ThreadedLevelLightEngine 처럼 region 은 블록 변경의 빛 검사를 모으기만 하고, 틱 끝에 한 묶음으로 빛 스레드에 넘긴다.
    // 빛 스레드는 넘길 때의 블록(얼린 구역 — 이후 region 의 쓰기는 구역을 복사해서 한다)과 보이는 빛의 쓰기 사본 위에서 계산하고,
    // region 스레드가 다음 틱 시작(또는 틱 끝)에 결과를 보이는 빛으로 바꿔 건다(게시). 한 레벨에 도는 묶음은 하나뿐이고, 그 동안 보이는
    // 빛 배열·원천 높이는 아무도 고치지 않는다 — 그 자리 계산이 필요한 경로(새 청크 빛 켜기 포함)는 먼저 awaitLightIdle 로 기다린다.
    // 새 청크 빛은 늘 그 자리에서 한다: 바닐라는 빛이 끝나야 청크가 FULL(틱·전송 대상)이 되므로, 빛 전의 청크가 틱·스폰·전송에 쓰이지 않게.
    // 끈 동안(기본)은 lightBatch 가 늘 null 이라 지금과 같다.

    /** 한 묶음이 다룰 청크 범위(칸 검사에서 체비셰프 거리, 청크). 빛은 15 칸 안에서 퍼지고 이웃 칸을 하나 더 읽어 2 면 넉넉하다. */
    private static final int LIGHT_BATCH_REACH = 2;

    private org.domi.furnace.server.light.LightBatch lightBatch;
    private java.util.concurrent.CompletableFuture<Void> lightBatchDone;
    /** 도는 묶음에 넘긴 미처리 일의 칸(실패하면 그 자리에서 다시 검사한다). */
    private long[] lightBatchSeeds;
    private final java.util.ArrayList<ChunkColumn.LightBlocks> lightFrozen = new java.util.ArrayList<>();
    private final java.util.HashSet<Long> lightBatchChunks = new java.util.HashSet<>();

    /** 빛 작업 묶음이 아직 계산 중인가(끝났지만 게시 전이면 false — 게시는 기다림 없이 된다). 주인 스레드. */
    public boolean lightBatchRunning() { return lightBatch != null && !lightBatchDone.isDone(); }

    /** 빛 작업 모드인가(빛 계산 풀이 있는가). */
    public boolean asyncLight() { return services().lightExecutor() != null; }

    /** region 틱 시작: 끝난 묶음이 있으면 게시한다(그 틱의 무작위 틱·방송이 새 빛을 본다). */
    public void pollLight() {
        if (lightBatch != null && lightBatchDone.isDone()) publishLight();
    }

    /** region 틱 끝(바닐라 runLightUpdates 자리): 끈 동안은 그 자리에서 계산, 켜면 끝난 묶음을 게시하고 쉬고 있으면 밀린 일을 넘긴다. */
    public void lightTickEnd() {
        if (!asyncLight()) {
            runLightUpdates();
            return;
        }
        pollLight();
        if (lightBatch == null && lightEngine != null && lightEngine.hasWork()) dispatchLight();
    }

    /**
     * 도는 묶음이 있으면 끝날 때까지 기다려 게시한다(이 스레드를 막는다). 빛 스레드가 아직 시작하지 않았으면(공유 풀에서 남의 묶음 뒤에
     * 줄 서 있으면) 빼앗아 이 스레드에서 돌린다. 끝나면 보이는 빛을 그 자리에서 고쳐도 된다.
     */
    public void awaitLightIdle() {
        if (lightBatch != null) publishLight();
    }

    /** 도는 묶음을 기다려 게시하고, 밀린 일(원천 고치기·칸 검사)을 이 스레드에서 끝까지 계산한다. */
    public void drainLight() {
        runLightUpdates();
    }

    /**
     * 저장 스냅샷 전에: 이 청크의 빛을 바꿀 수 있는 밀린 빛 일(도는 묶음이 다루는 청크이거나, 밀린 칸 검사가 가까움)이 있으면 끝까지
     * 계산한다 — 옛 빛이 디스크에 굳지 않게(바닐라는 기다리지 않아 굳을 수 있다 — 그 결함은 따르지 않는다). 끈 동안은 아무것도 안 한다.
     */
    public void settleLightForSave(int cx, int cz) {
        markHeldLightStale(cx, cz);
        if (lightBatch == null && (lightEngine == null || !lightEngine.hasWork())) return;
        if (!asyncLight()) return;
        boolean near = lightBatch != null && lightBatchChunks.contains((long) cx << 32 | (cz & 0xFFFFFFFFL));
        if (!near && lightEngine != null) {
            boolean[] hit = {false};
            lightEngine.forEachPendingPos(p -> {
                if (Math.abs((org.domi.furnace.server.light.LightEngine.px(p) >> 4) - cx) <= LIGHT_BATCH_REACH
                        && Math.abs((org.domi.furnace.server.light.LightEngine.pz(p) >> 4) - cz) <= LIGHT_BATCH_REACH) hit[0] = true;
            });
            near = hit[0];
        }
        if (near) drainLight();
    }

    /**
     * 저장 전: 빛 다시 계산(T-197) 때문에 붙잡힌 검사가 그 청크의 체비셰프 1 안에 있으면, 그 검사가 풀릴 때 바뀔 빛(그 청크 또는 이웃이 번진 빛)이
     * 아직 옛 값이다 — 저장 빛을 믿지 않게 표시해 다음에 올릴 때 다시 계산한다(T-012 안전장치, 검토 R1). 계속 로드돼 있으면 풀린 검사가 고친 빛이
     * 다음 저장에 써진다.
     */
    private void markHeldLightStale(int cx, int cz) {
        if (lightEngine == null) return;
        // 통에는 방금 풀렸지만 아직 안 돈 검사도 있다 — 꺼내기 전에 본다(꺼내면 보통 밀린 검사가 되어 빛 작업 끔에서는 저장 전에 안 돈다, 검토 F4)
        boolean near = lightEngine.heldNear(cx, cz);
        lightEngine.applyHold();
        if (near || lightEngine.heldNear(cx, cz)) lightStale().mark(cx, cz);
    }

    /**
     * 빛 다시 계산이 새로 붙잡기 전에: 곧 붙잡힐 자리(inArea, 묶은 칸 좌표)에 밀린 검사(앞 relight 가 풀어 둔 것 포함)가 있을 때만 그 검사를 먼저
     * 돌린다 — 같은 자리를 곧바로 다시 붙잡아 그 근처 빛 갱신이 끝없이 밀리지 않게(검토 R4). 빛 작업 끔이면 틱 끝 일을 당겨 그 자리에서, 켬이면
     * 빛 작업 한 묶음으로 넘긴다(region 스레드에서 밀린 일 전부를 계산하지 않게, 검토 F2). 넘긴 묶음은 설치 전 {@link #awaitLightIdle} 로 게시된다.
     * 켬에서 아직 안 끝난 묶음이 돌고 있으면 기다리지 않고 false — 부른 쪽이 다음 틱에 다시 한다(wait 이면 기다린다). 주인 스레드.
     */
    public boolean settleChecksBeforeHold(java.util.function.LongPredicate inArea, boolean wait) {
        if (lightEngine == null) return true;
        lightEngine.applyHold();
        if (!lightEngine.anyCheck(inArea)) return true;
        if (!asyncLight()) {
            runLightUpdates();
            return true;
        }
        if (!wait && lightBatchRunning()) return false;
        awaitLightIdle();   // 끝난 묶음 게시(wait 가 아니면 기다림 없음)
        if (lightEngine.hasWork()) dispatchLight();
        return true;
    }

    /** 밀린 일을 한 묶음으로 빛 스레드에 넘긴다(도는 묶음이 없을 때만). */
    private void dispatchLight() {
        var executor = services().lightExecutor();
        var batch = new org.domi.furnace.server.light.LightBatch(minBuildHeight(), maxBuildHeight(), bedrockState, hasSkyLight(), virtualLights());
        long[][] seedPos = {new long[64]};
        int[] seedCount = {0};
        java.util.LinkedHashSet<Long> seeds = new java.util.LinkedHashSet<>();
        lightEngine.applyHold();   // 빛 다시 계산 중인 둘레의 검사는 넘기지 않는다(T-197)
        lightEngine.forEachPendingPos(p -> {
            if (seedCount[0] == seedPos[0].length) seedPos[0] = java.util.Arrays.copyOf(seedPos[0], seedCount[0] * 2);
            seedPos[0][seedCount[0]++] = p;
            seeds.add((long) (org.domi.furnace.server.light.LightEngine.px(p) >> 4) << 32
                    | ((org.domi.furnace.server.light.LightEngine.pz(p) >> 4) & 0xFFFFFFFFL));
        });
        for (long seed : seeds) {
            int sx = (int) (seed >> 32), sz = (int) seed;
            for (int dx = -LIGHT_BATCH_REACH; dx <= LIGHT_BATCH_REACH; dx++) {
                for (int dz = -LIGHT_BATCH_REACH; dz <= LIGHT_BATCH_REACH; dz++) {
                    int cx = sx + dx, cz = sz + dz;
                    if (batch.hasColumn(cx, cz)) continue;
                    ChunkColumn col = chunk(cx, cz);
                    if (col == null || col.light() == null) continue;
                    ChunkColumn.LightBlocks blocks = col.freezeForLight();
                    lightFrozen.add(blocks);
                    batch.addColumn(cx, cz, blocks, col.light());
                    lightBatchChunks.add((long) cx << 32 | (cz & 0xFFFFFFFFL));
                }
            }
        }
        lightEngine.moveWorkTo(batch.engine());
        lightBatch = batch;
        lightBatchSeeds = java.util.Arrays.copyOf(seedPos[0], seedCount[0]);
        var done = new java.util.concurrent.CompletableFuture<Void>();
        lightBatchDone = done;
        try {
            executor.execute(() -> {
                if (!batch.claim()) {   // region 스레드가 빼앗아 이미 돌렸다
                    done.complete(null);
                    return;
                }
                try {
                    runLightBatch(batch);
                    done.complete(null);
                } catch (Throwable t) {
                    done.completeExceptionally(t);
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException e) {
            // 풀이 닫히는 중 — 이 스레드에서 곧바로 돌려 끝낸다(다음 pollLight 가 게시하고, 다음 넘기기도 막히지 않는다)
            if (batch.claim()) {
                try {
                    runLightBatch(batch);
                    done.complete(null);
                } catch (Throwable t) {
                    done.completeExceptionally(t);
                }
            }
        }
    }

    /** 묶음 계산(빛 스레드 또는 빼앗은 region 스레드에서). 시험이 실패를 흉내 낼 자리. */
    void runLightBatch(org.domi.furnace.server.light.LightBatch batch) { batch.run(); }

    /** 묶음이 끝나길 기다려(시작 전이면 빼앗아 이 스레드에서 돌려) 결과를 보이는 빛에 넣고 얼린 구역을 녹인다. 주인 스레드에서. */
    private void publishLight() {
        var batch = lightBatch;
        Throwable failed = null;
        if (batch.claim()) {   // 빛 스레드가 아직 집지 않았다 — 기다리지 않고 여기서
            try {
                runLightBatch(batch);
            } catch (RuntimeException | Error e) {
                failed = e;
            }
        } else {
            try {
                lightBatchDone.join();
            } catch (RuntimeException e) {
                failed = e;
            }
        }
        long[] seeds = lightBatchSeeds;
        lightBatch = null;
        lightBatchDone = null;
        lightBatchSeeds = null;
        if (failed == null) {
            batch.publish((key, marks) -> {
                lightChanges.merge(key, marks, org.domi.furnace.server.light.LightMarks::or);
                int sx = (int) (key >> 32), sz = (int) key;
                ChunkColumn col = chunk(sx, sz);
                if (col != null) {
                    col.lightTouched();
                    if (col.markLightDirty()) markDirty(sx, sz);   // markLightChanged 와 같이(바닐라 sectionLightChanged → setUnsaved, T-012)
                }
            });
            // 묶음 안에서 안 올라온 청크에 막힌 감소 — 저장 빛을 믿지 않게 표시(T-012). 표시 표는 region 스레드 것이라 여기서
            batch.forEachBlocked(p -> lightWorld.decreaseBlocked(org.domi.furnace.server.light.LightEngine.px(p),
                    org.domi.furnace.server.light.LightEngine.py(p), org.domi.furnace.server.light.LightEngine.pz(p)));
        }
        for (ChunkColumn.LightBlocks b : lightFrozen) b.thaw();
        lightFrozen.clear();
        lightBatchChunks.clear();
        if (failed != null) {
            // 묶음의 사본을 버렸으니 보이는 빛은 넘기기 전 그대로다 — 넘겼던 칸을 다시 걸고 그 자리에서 계산한다(끈 것과 같은 결과)
            org.slf4j.LoggerFactory.getLogger(ChunkLevel.class).error(Lang.t("level.light-task-failed"), failed);
            var engine = lightEngine();
            for (long p : seeds) {
                engine.blockChanged(org.domi.furnace.server.light.LightEngine.px(p), org.domi.furnace.server.light.LightEngine.py(p),
                        org.domi.furnace.server.light.LightEngine.pz(p));
            }
            engine.runUpdates();
        }
    }

    @Override
    public int getRawBrightness(Pos pos, int skyDarken) {
        ChunkColumn col = chunkAt(pos);
        if (col == null || col.light() == null) return BlockLevel.super.getRawBrightness(pos, skyDarken);
        int sky = hasSkyLight() ? getSkyLight(pos) - skyDarken : 0;
        return Math.max(getBlockLight(pos), sky);
    }

    @Override
    public int getSkyLight(Pos pos) {
        if (!hasSkyLight()) return 0;   // 바닐라: 하늘이 없는 차원(네더·엔드)은 하늘빛 층이 DUMMY 라 늘 0
        ChunkColumn col = chunkAt(pos);
        if (col == null || col.light() == null) return BlockLevel.super.getSkyLight(pos);
        if (pos.y() >= col.light().maxY) return 15;
        return lightEngine().skyLight(pos.x(), pos.y(), pos.z());
    }

    @Override
    public int getBlockLight(Pos pos) {
        ChunkColumn col = chunkAt(pos);
        if (col == null || col.light() == null) return BlockLevel.super.getBlockLight(pos);
        return lightEngine().blockLight(pos.x(), pos.y(), pos.z());
    }

    private static final float[] MOON_BRIGHTNESS_PER_PHASE = {1.0F, 0.75F, 0.5F, 0.25F, 0.0F, 0.25F, 0.5F, 0.75F};

    /** Level.getHeight(MOTION_BLOCKING, x, z): 움직임을 막는 가장 높은 블록 바로 위 y(청크가 없으면 최저 높이). */
    public int getMotionBlockingHeight(int x, int z) {
        ChunkColumn col = chunk(x >> 4, z >> 4);
        return col == null ? minBuildHeight() : col.motionBlockingBlockY(x & 15, z & 15) + 1;
    }

    /** Level.getHeight(MOTION_BLOCKING_NO_LEAVES, x, z): 잎을 뺀 움직임을 막는 가장 높은 블록 바로 위 y(청크가 없으면 최저 높이). */
    public int getMotionBlockingNoLeavesHeight(int x, int z) {
        ChunkColumn col = chunk(x >> 4, z >> 4);
        return col == null ? minBuildHeight() : col.motionBlockingNoLeavesBlockY(x & 15, z & 15) + 1;
    }

    /**
     * ServerLevel.isNaturalSpawningAllowed(BlockPos): 그 청크가 엔티티 틱(PersistentEntitySectionManager.canPositionTick)인가.
     * 엔티티 틱 개념이 없는 레벨(시험)은 청크가 올라와 있으면 참. RegionLevel 이 시야 거리·티켓으로 덮어쓴다.
     */
    public boolean isNaturalSpawningAllowed(int chunkX, int chunkZ) { return chunk(chunkX, chunkZ) != null; }

    /** Level.getHeight(WORLD_SURFACE, x, z): 가장 높은 블록 바로 위 y(청크가 없으면 최저 높이). */
    public int getWorldSurfaceHeight(int x, int z) {
        ChunkColumn col = chunk(x >> 4, z >> 4);
        return col == null ? minBuildHeight() : col.surfaceBlockY(x & 15, z & 15) + 1;
    }

    @Override public int worldSurfaceHeight(int x, int z) { return getWorldSurfaceHeight(x, z); }

    /**
     * Level.isRainingAt(pos): 비가 오고(isRaining), 하늘이 보이고(canSeeSky), MOTION_BLOCKING 높이 칸 위이며,
     * 그 바이옴의 강수 종류(Biome.getPrecipitationAt)가 RAIN 이다.
     */
    @Override
    public boolean isRainingAt(Pos pos) {
        if (!isRaining()) return false;
        if (!canSeeSky(pos)) return false;
        if (getMotionBlockingHeight(pos.x(), pos.z()) > pos.y()) return false;
        return org.domi.furnace.server.world.BiomeWeather.RAIN.equals(
                org.domi.furnace.server.world.BiomeWeather.of(services().biomeAt(pos.x(), pos.y(), pos.z())).precipitationAt(pos.x(), pos.y(), pos.z(), seaLevel()));
    }

    /** 그 칸 바이옴의 강수 종류(Biome.getPrecipitationAt). */
    public String precipitationAt(Pos pos) {
        return org.domi.furnace.server.world.BiomeWeather.of(services().biomeAt(pos.x(), pos.y(), pos.z())).precipitationAt(pos.x(), pos.y(), pos.z(), seaLevel());
    }

    /** BlockAndTintGetter.canSeeSky(pos): 하늘빛이 15 다(유리 밑은 참, 하늘 없는 차원은 거짓). 빛 자료가 없는 칸은 높이로 본다. */
    public boolean canSeeSky(Pos pos) {
        ChunkColumn col = chunkAt(pos);
        if (col == null || col.light() == null) return hasSkyLight() && getMotionBlockingHeight(pos.x(), pos.z()) <= pos.y();
        return getSkyLight(pos) >= 15;
    }

    /**
     * LevelReader.canSeeSkyFromBelowWater(pos)(Paper 1.21.1 소스): 바다 높이 위면 canSeeSky, 아래면 바다 높이 칸에서 하늘이 보이고 그 사이 칸마다
     * 빛을 막는(lightBlock &gt; 0) 블록이 액체(물·용암·거품 기둥 — 바닐라 .liquid() 속성)일 때만 지나간다.
     */
    public boolean canSeeSkyFromBelowWater(Pos pos) {
        int sea = seaLevel();
        if (pos.y() >= sea) return canSeeSky(pos);
        Pos top = new Pos(pos.x(), sea, pos.z());
        if (!canSeeSky(top)) return false;
        for (int y = sea - 1; y > pos.y(); y--) {
            int st = getBlockState(new Pos(pos.x(), y, pos.z()));
            if (org.domi.furnace.server.light.LightTables.lightBlock(st) > 0 && !isLiquidProperty(st)) return false;
        }
        return true;
    }

    /** 바닐라 BlockState.liquid(): Blocks 에서 .liquid() 를 단 블록 — 물·용암·거품 기둥. */
    private static boolean isLiquidProperty(int state) {
        int b = B.block(state);
        return b == LIQUID_WATER || b == LIQUID_LAVA || b == LIQUID_BUBBLE_COLUMN;
    }

    private static final int LIQUID_WATER = B.id("water"), LIQUID_LAVA = B.id("lava"), LIQUID_BUBBLE_COLUMN = B.id("bubble_column");

    /** Level.isDay(): 낮(skyDarken < 4)이고 고정 시간 차원이 아니다. */
    public boolean isDay() { return dimensionType().fixedTime() < 0 && skyDarken() < 4; }

    /** 바닐라 Level.skyDarken 칸(틱마다 updateSkyBrightness 로 정한 값). 저장 칸이 없는 서비스는 그때그때 계산한다. */
    @Override
    public int skyDarken() {
        int cached = services().skyDarken();
        return cached >= 0 ? cached : BlockLevel.super.skyDarken();
    }

    /** Level.isNight: 고정 시간이 아니고 하늘 어둠이 4 이상. */
    public boolean isNight() { return dimensionType().fixedTime() < 0 && !isDay(); }

    public float moonBrightness() { return MOON_BRIGHTNESS_PER_PHASE[(int) (dayTime() / 24000L % 8L + 8L) % 8]; }

    /** getCurrentDifficultyAt(pos): 청크가 있으면 그 청크의 머문 시간·달 밝기를 반영한다. */
    public org.domi.furnace.server.entity.DifficultyInstance getCurrentDifficultyAt(Pos pos) {
        long inhabited = 0L;
        float moon = 0.0F;
        ChunkColumn col = chunk(pos.x() >> 4, pos.z() >> 4);
        if (col != null) {
            moon = MOON_BRIGHTNESS_PER_PHASE[(int) (dayTime() / 24000L % 8L + 8L) % 8];
            int fixed = game().i(org.domi.furnace.server.config.game.GameKeys.FIXED_INHABITED_TIME);
            inhabited = fixed < 0 ? col.inhabitedTime() : fixed;
        }
        return new org.domi.furnace.server.entity.DifficultyInstance(difficulty(), dayTime(), inhabited, moon,
                org.domi.furnace.server.world.DifficultyModifiers.local());
    }

    private long tntBudgetTick = Long.MIN_VALUE;
    private int tntBudgetUsed;

    /** Spigot max-tnt-per-tick(0 이하 = 제한 없음): 이번 틱에 점화된 TNT 하나를 더 움직여도 되는가. 수는 region 마다 센다. */
    public boolean takeTntTick() {
        int max = game().i(org.domi.furnace.server.config.game.GameKeys.MAX_TNT_PER_TICK);
        if (max <= 0) return true;
        long now = gameTime();
        if (now != tntBudgetTick) {
            tntBudgetTick = now;
            tntBudgetUsed = 0;
        }
        return ++tntBudgetUsed <= max;
    }

    /** 새 엔티티 id(서버 전역 — 플레이어와 같은 발급기). 기본은 테스트용 따로 센 값. */
    public int nextEntityId() {
        int forced = takeForcedEntityId(1);
        return forced != 0 ? forced : FALLBACK_IDS.incrementAndGet();
    }

    private static final ThreadLocal<int[]> FORCED_ENTITY_ID = new ThreadLocal<>();

    /**
     * make 가 처음 만드는 엔티티의 번호를 id 로 만든다(NMS {@code EntityType#create} 로 만든 엔티티가 만들 때 받은 번호 — 바닐라는 생성자에서 번호를 받아
     * 넣은 뒤에도 같은 번호). {@link #nextEntityId} 가 (또는 {@code nextEntityIds(count)} 가 count 개 묶음의 첫 번호를) 한 번 돌려주고 비운다. count 는 예약한 개수와 같아야 한다(생성자 안에서 만드는 다른 엔티티는 평소대로).
     */
    public static <T> T withEntityId(int id, int count, java.util.function.Supplier<T> make) {
        FORCED_ENTITY_ID.set(new int[] {id, count});
        try {
            return make.get();
        } finally {
            FORCED_ENTITY_ID.remove();
        }
    }

    /** {@link #withEntityId} 의 번호(없으면 0 — 번호는 1부터라 0 은 "없음"). 한 번만 준다. */
    protected static int takeForcedEntityId(int count) {
        int[] f = FORCED_ENTITY_ID.get();
        if (f == null) return 0;
        FORCED_ENTITY_ID.remove();
        if (f[1] != count) throw new IllegalStateException("reserved " + f[1] + " entity id(s) but the entity takes " + count);
        return f[0];
    }

    /** 연달은 id count 개를 한꺼번에 잡고 첫 id 를 돌려준다(엔더 드래곤: 본체 + 파트 8 — 클라이언트가 id+1.. 을 파트에 쓴다). */
    public int nextEntityIds(int count) {
        int forced = takeForcedEntityId(count);
        return forced != 0 ? forced : FALLBACK_IDS.getAndAdd(count) + 1;
    }

    private org.domi.furnace.server.entity.EndDragonFight dragonFight;

    /** ServerLevel.getDragonFight: 엔드 레벨의 드래곤 전투(없으면 null). */
    public org.domi.furnace.server.entity.EndDragonFight dragonFight() { return dragonFight; }

    public void setDragonFight(org.domi.furnace.server.entity.EndDragonFight f) { dragonFight = f; }

    /** 차원 이름으로 레벨: 자기 자신이거나 서버가 띄운 다른 차원(없으면 null). */
    public ChunkLevel levelFor(String dimension) { return dimension.equals(dimension()) ? this : services().otherLevel(dimension); }

    /** 추적 대상 플레이어(이 레벨을 돌리는 region 의 플레이어). 기본은 서비스의 접속자. */
    protected Iterable<Player> trackingPlayers() {
        java.util.List<Player> out = new java.util.ArrayList<>();
        services().forEachConnectedPlayer(out::add);
        return out;
    }

    /** ChunkMap.getPlayerViewDistance: clamp(요청 시야, 2, 서버 시야). */
    protected int viewDistanceFor(Player p) { return Math.max(2, p.viewDistance()); }

    /** ChunkMap.isChunkTracked: 그 플레이어가 그 청크를 받았는가. */
    protected boolean chunkTrackedBy(Player p, int chunkX, int chunkZ) { return true; }

    /** 이 레벨의 시뮬레이션 거리(월드별로 정한 값이 있으면 그것). */
    protected int simulationDistance() { return services().simulationDistance(); }

    private final EntityTracker.Viewers viewers = new EntityTracker.Viewers() {
        public int viewDistance(Player p) { return viewDistanceFor(p); }

        public boolean chunkTracked(Player p, int cx, int cz) { return chunkTrackedBy(p, cx, cz); }

        @Override
        public void startedSeeing(Player p, Entity e) { noteSeen(p, e); }

        @Override
        public boolean held(Player p, Entity e) { return p.trackHeld(e.id(), false, () -> trackHoldKey(e)); }
    };

    /** 엔티티 청크의 주변 플레이어 표지(플러그인 removePlayer 붙잡기 — {@link Player#holdTrack}). */
    public long trackHoldKey(Entity e) { return EntityTracker.nearbyKey(e.chunkX(), e.chunkZ(), trackingPlayers(), this::viewDistanceFor); }

    /** 붙잡힌 추적 가운데 주변이 바뀐 것은 풀고 다시 본다(Paper 추적 틱이 주변 변화 때 updatePlayers 하는 것). */
    private void recheckHeldTracks(Iterable<Player> players) {
        for (Player p : players) {
            for (int eid : p.heldEntityTracks()) {
                Entity e = entities.get(eid);
                if (e == null || e.isRemoved() || e.tracker == null) {
                    p.releaseTrack(eid, false);   // 사라졌거나 다른 region 으로 건너갔다(청크가 바뀌면 Paper 도 다시 본다)
                    continue;
                }
                if (!p.trackHeld(eid, false, () -> trackHoldKey(e))) e.tracker.updatePlayer(p, viewers);
            }
        }
    }

    public EntityTracker.Viewers viewers() { return viewers; }

    /** addFreshEntity: 넣고(같은 UUID 가 있으면 거부) 추적을 시작한다 — 볼 수 있는 플레이어에게 바로 스폰. */
    public boolean addFreshEntity(Entity e) { return addFreshEntity(e, true, false) == ADDED; }

    /** ServerLevel.strikeLightning(entity, cause): LightningStrikeEvent 를 먼저 부르고, 취소되면 넣지 않는다. cause 는 GameEvents.LIGHTNING_*. */
    public boolean strikeLightning(org.domi.furnace.server.entity.LightningBolt bolt, int cause) {
        if (!gameEvents().lightningStrike(bolt, cause)) return false;
        return addFreshEntity(bolt);
    }

    /** {@link #addFreshEntityResult} 의 결과: 넣음, 넣기 전에 지워져 있음, 같은 UUID 가 있음, 스폰 이벤트 취소 또는 처리기가 지움. */
    public static final int ADDED = 0, ADD_REMOVED = 1, ADD_DUPLICATE = 2, ADD_CANCELLED = 3;

    /**
     * 넣고 결과를 알린다. fireEvent 가 거짓이면 Paper EntityLookup#addNewEntity(스폰 이벤트 없음, 같은 UUID 가 있으면 거부) — 플러그인이 NMS 로 만든
     * 엔티티(T-212)가 쓴다.
     */
    public int addFreshEntityResult(Entity e, boolean fireEvent) { return addFreshEntity(e, fireEvent, false); }

    /** claimed: 승객 묶음이 이미 UUID 를 잡아 둔 경우(여기서 다시 잡지 않고, 실패하면 놓는다). */
    private int addFreshEntity(Entity e, boolean fireEvent, boolean claimed) {
        if (e.isRemoved()) {
            if (claimed) indexEntity(e, false);
            return ADD_REMOVED;
        }
        if (captureDrops != null && e instanceof org.domi.furnace.server.entity.ItemEntity ie) {   // Paper ServerLevel.addEntity: 빈 아이템은 거르고, 모으는 중이면 목록에만(스폰 이벤트 앞)
            if (ie.getItem().isEmpty()) return ADD_REMOVED;
            captureDrops.add(ie);
            return ADDED;
        }
        ChunkLevel before = e.level();
        e.setLevel(this);
        long addedKey = e.sectionKey();
        if (!entities.add(e)) {
            if (claimed) indexEntity(e, false);
            return ADD_DUPLICATE;
        }
        if (!claimed && !claimUuid(e, false)) {   // 바닐라 "UUID of added entity already exists": 다른 region 이 같은 UUID 를 이미 쥐고 있다
            entities.remove(e);
            e.setLevel(before);
            return ADD_DUPLICATE;
        }
        e.markOrigin(dimension());   // Paper Entity#getOrigin(이미 있으면 그대로)
        Runnable afterInsert = e.afterInsert;
        if (afterInsert != null) {   // 호환 계층: 넣기 전 객체에 부른 설정자 재생(목록에 든 뒤라 핸들로 찾을 수 있다, 스폰 이벤트 전)
            e.afterInsert = null;
            try {
                afterInsert.run();
            } catch (RuntimeException | Error ex) {
                entities.remove(e);
                indexEntity(e, false);
                e.setLevel(before);
                retireApiTasks(e);
                throw ex;
            }
        }
        if (e.overrides == null && e.customTypeKey() != null) gameEvents().customEntityAdded(e);   // 사용자 엔티티 종류: 저장된 동작 다시 달기
        if (fireEvent && !spawnEvent(e)) {   // 플러그인 EntitySpawnEvent 취소: 추적·리스너 등록 전이라 목록과 레벨만 되돌린다
            entities.remove(e);
            indexEntity(e, false);   // 위에서 잡은 UUID 자리를 놓는다
            e.setLevel(before);
            retireApiTasks(e);
            return ADD_CANCELLED;
        }
        if (e.isRemoved()) {   // 스폰 이벤트 처리기가 지웠다: 이미 목록에서 빠졌으니 추적·리스너를 붙이지 않는다(유령 엔티티 방지)
            indexEntity(e, false);
            retireApiTasks(e);
            return ADD_CANCELLED;
        }
        // 처리기가 옮겼으면 구역 목록을 맞춘다 — 추적기가 없는 동안에는 setPosRaw 가 구역 이동을 알리지 않는다(Paper 도 이벤트 뒤 위치로 넣는다)
        if (e.sectionKey() != addedKey) entities.moved(e);
        if (e instanceof org.domi.furnace.server.entity.ExperienceOrb orb) {   // Spigot·Paper merge-radius.exp(T-122, 기본 끔 = 바닐라)
            double r = game().handles().expMerge();
            if (r > 0) orb.absorbNearbyOnSpawn(this, r);
        }
        // 번호 색인이 추적 시작(=보는 플레이어에게 스폰 묶음 보내기)보다 먼저다 — 바닐라·Paper 도 visibleEntityStorage(EntityLookup)에 넣은 뒤
        // onTrackingStart 로 추적한다. 거꾸로면 네트워크 스레드의 패킷 리스너(ProtocolLib getEntityFromID)가 막 생긴 엔티티를 못 찾는다(T-160).
        indexEntity(e, true);
        startTracking(e);
        for (var l : e.dynamicGameEventListeners()) l.add(this);
        e.worldKnown = true;
        gameEvents().entityInWorld(e, dimension(), true);   // Paper onTrackingStart 끝의 EntityAddToWorldEvent
        return ADDED;
    }

    private boolean spawnEvent(Entity e) {
        e.spawnPending = true;
        try {
            return gameEvents().entitySpawn(e);
        } finally {
            e.spawnPending = false;
        }
    }

    /** id → 엔티티 색인(월드마다 하나, 어느 스레드에서나 읽는다)에 넣거나 뺀다. 색인이 없는 레벨(시험 레벨)은 아무것도 안 한다. */
    protected void indexEntity(Entity e, boolean add) {}

    /**
     * adopting: region 사이를 넘어오는 같은 객체(이미 색인에 있음)는 통과, 새로 넣는 쪽은 거부.
     * 월드 전체에서 e 의 UUID 를 e 가 쥔다(바닐라 PersistentEntitySectionManager.knownUuids — 레벨 단위 중복 거부). 이미 다른 살아 있는 엔티티가 쥐고 있으면 거짓.
     * 성공하면 UUID 색인에 e 가 들어가 있다. 색인이 없는 레벨(시험 레벨)은 늘 참.
     */
    protected boolean claimUuid(Entity e, boolean adopting) { return true; }

    /** claimUuid 가 실패할 상태인가(넣지 않고 미리 보기만 — 승객 묶음 검사용). */
    protected boolean uuidTakenElsewhere(Entity e) { return false; }

    /** tryAddFreshEntityWithPassengers: 승객의 승객까지 하나라도 UUID 가 겹치면 아무것도 넣지 않는다. */
    public boolean addFreshEntityWithPassengers(Entity e) { return addFreshEntityGroupResult(e) == ADDED; }

    /** addFreshEntityWithPassengers 의 이유 구분판: ADDED, UUID 겹침 ADD_DUPLICATE(아무것도 안 넣음), 스폰 이벤트 취소 ADD_CANCELLED(아무것도 안 넣음). */
    public int addFreshEntityGroupResult(Entity e) {
        java.util.List<org.domi.furnace.server.entity.Rider> all = new java.util.ArrayList<>();
        all.add(e);
        e.collectIndirectPassengers(all);
        for (var r : all) if (r instanceof Entity x && (entities.containsUuid(x.uuid()) || uuidTakenElsewhere(x))) return ADD_DUPLICATE;
        // 이벤트 전에 전원의 UUID 를 월드에서 잡는다 — 하나라도 못 잡으면 전부 놓고 그만둔다(전부 아니면 전무, 다른 region 과의 경쟁 틈 없이)
        java.util.List<Entity> fired = new java.util.ArrayList<>();
        for (var r : all) {
            if (!(r instanceof Entity x)) continue;
            if (!claimUuid(x, false)) {
                for (Entity c : fired) indexEntity(c, false);
                return ADD_DUPLICATE;
            }
            fired.add(x);
        }
        // 플러그인 EntitySpawnEvent: 하나라도 취소하면 전부 넣지 않는다(전부 아니면 전무)
        java.util.List<Entity> eventsFired = new java.util.ArrayList<>();
        java.util.List<ChunkLevel> before = new java.util.ArrayList<>();
        for (Entity x : fired) {
            eventsFired.add(x);
            before.add(x.level());
            x.setLevel(this);
            x.markOrigin(dimension());   // Paper Entity#getOrigin
            if (!spawnEvent(x)) {
                for (int i = 0; i < eventsFired.size(); i++) {
                    eventsFired.get(i).setLevel(before.get(i));
                    retireApiTasks(eventsFired.get(i));
                }
                for (Entity c : fired) indexEntity(c, false);
                return ADD_CANCELLED;
            }
        }
        for (Entity x : fired) addFreshEntity(x, false, true);
        return ADDED;
    }

    /**
     * ChunkMap.addEntity: 추적 거리(종류 × 16 → Spigot·Paper TrackingRange(T-122, entity-tracking-range.*) → × 방송 비율)가 0 이면 추적하지 않는다.
     * 거리는 추적을 시작할 때 한 번 정한다(바닐라·Paper 와 같다).
     */
    protected void startTracking(Entity e) {
        int range = effectiveTrackingRange(e);
        if (range == 0) return;
        e.tracker = new EntityTracker(e, range);
        e.tracker.setVerticalRange(org.domi.furnace.server.entity.EntityTrackingRange.verticalOf(e, game()));
        entities.trackingChanged(e);
        maxTrackRange = Math.max(maxTrackRange, e.tracker.range());
        e.tracker.updatePlayers(trackingPlayers(), viewers);
    }

    /** 플러그인 값(있으면) 또는 종류·설정의 추적 거리에 방송 거리 비율을 적용한 것. */
    private int effectiveTrackingRange(Entity e) {
        var g = game();
        int vanilla = e.type().clientTrackingRange() * 16;
        int range = e.pluginTrackingRange;
        if (range < 0 && vanilla > 0) range = g.i(org.domi.furnace.server.config.game.GameKeys.TRACKING_RANGE, e.type().id());   // 바닐라가 추적하지 않는 종류는 켜지 않는다
        if (range < 0) range = org.domi.furnace.server.entity.EntityTrackingRange.of(e, vanilla, g.handles());
        return services().entityBroadcastRangePercentage() * range / 100;
    }

    /** 추적 거리를 마지막으로 맞춘 설정 한 벌. */
    private org.domi.furnace.server.config.game.GameValues trackedGame;

    /** 설정이 바뀌었으면(다시 읽기·명령·플러그인) 이미 있는 엔티티의 추적 거리도 맞춘다. 거리가 그대로인 엔티티는 건드리지 않는다. 틱마다 한 번, 주인 region 스레드. */
    public void followTrackingSettings() {
        var g = game();
        if (g == trackedGame) return;
        trackedGame = g;
        for (Entity e : entities.tickSnapshot()) {
            if (e.isRemoved()) continue;
            int range = effectiveTrackingRange(e);
            if (e.tracker != null) e.tracker.setVerticalRange(org.domi.furnace.server.entity.EntityTrackingRange.verticalOf(e, g));
            if (range != (e.tracker == null ? 0 : e.tracker.range())) setTrackingRange(e, e.pluginTrackingRange);
        }
    }

    /** 플러그인의 엔티티별 추적 거리(-1 = 기본): 이 레벨에 들어 있으면 곧바로 보임을 다시 정하고, 아니면 넣을 때 쓴다. 주인 region 스레드. */
    public void setTrackingRange(Entity e, int blocks) {
        e.pluginTrackingRange = blocks;
        if (e.isRemoved() || !entities.contains(e)) return;
        int range = effectiveTrackingRange(e);
        if (range == 0) {
            if (e.tracker != null) {
                e.tracker.broadcastRemoved();
                e.tracker = null;
                entities.trackingChanged(e);
            }
        } else if (e.tracker == null) {
            startTracking(e);
        } else {
            e.tracker.setRange(range);
            maxTrackRange = Math.max(maxTrackRange, range);
            e.tracker.updatePlayers(trackingPlayers(), viewers);
        }
    }

    /** 플러그인의 엔티티별 갱신 간격(0 = 종류 기본). 주인 region 스레드. */
    public void setTrackingInterval(Entity e, int ticks) {
        e.pluginTrackingInterval = ticks;
        if (e.tracker != null) e.tracker.setUpdateInterval(ticks > 0 ? ticks : e.type().updateInterval());
    }

    /** 스폰이 취소된 엔티티: 이벤트 처리기가 핸들로 예약한 플러그인 작업은 영영 돌 수 없으니 retired 로 끝낸다. */
    private static void retireApiTasks(Entity e) {
        var t = e.apiTasksOrNull();
        if (t != null) t.retire();
    }

    /** 다른 region 에서 넘어온 엔티티(추적 상태째). */
    public void adoptEntity(Entity e) {
        if (e.isRemoved()) return;
        e.setLevel(this);
        if (!entities.add(e)) {
            if (!entities.contains(e)) indexEntity(e, false);   // 같은 UUID 가 이미 있어 못 받았다 — 색인에 유령을 남기지 않는다
            return;
        }
        if (!claimUuid(e, true)) {   // 같은 UUID 의 다른 엔티티가 다른 region 에 살아 있다 — 받지 않는다(조건부 remove 라 그쪽 색인은 그대로)
            entities.remove(e);
            return;
        }
        indexEntity(e, true);   // 추적(스폰 묶음)보다 먼저 — addFreshEntity 와 같다(T-160)
        if (e.tracker == null) startTracking(e);
        else adoptTracker(e);
        for (var l : e.dynamicGameEventListeners()) l.add(this);
    }

    /** 엔티티가 지워졌다(setRemoved) — 저장소에서 빼고 보는 사람에게 지운다. */
    public void entityRemoved(Entity e) {
        if (e instanceof org.domi.furnace.server.entity.LivingEntity living && living.waypoints != null) {
            living.waypoints.remove(living.uuid());
            living.waypoints = null;
        }
        indexEntity(e, false);   // region 사이를 넘어가는 중(저장소에서만 빠진 상태)에 지워져도 색인이 남지 않게 먼저
        if (entities.remove(e)) {
            for (var l : e.dynamicGameEventListeners()) l.remove(this);
            if (e.tracker != null) {
                e.tracker.broadcastRemoved();
                e.tracker = null;
                entities.trackingChanged(e);
            }
        }
        if (e.worldKnown) {   // 넣은 적 없는 것(스폰 이벤트에서 지움)은 알리지 않는다
            e.worldKnown = false;
            gameEvents().entityInWorld(e, dimension(), false);   // Paper onTrackingEnd 끝의 EntityRemoveFromWorldEvent
        }
    }

    /**
     * 엔티티의 구역이 바뀌었다(setPosRaw). 구역 목록은 추적 여부와 상관없이 맞춘다(바닐라 onMove — 추적 거리 0 인 마커도 옮기면 목록이 따라간다).
     * 게임 이벤트 리스너는 추적을 시작해 리스너를 단 뒤에만 옮긴다(스폰 이벤트 처리기가 옮기는 동안 미리 등록되지 않게).
     */
    public void entitySectionChanged(Entity e) {
        entities.moved(e);
        if (e.tracker != null) for (var l : e.dynamicGameEventListeners()) l.move(this);   // onSectionChange
    }

    public java.util.List<Entity> getEntities(Entity except, AABB box, java.util.function.Predicate<? super Entity> filter) {
        return entities.getEntities(except, box, filter);
    }

    /** getEntities 와 같은 결과를 그 종류(인터페이스 포함)만 훑어서. */
    public java.util.List<Entity> getEntitiesOfType(Class<?> cls, AABB box, java.util.function.Predicate<? super Entity> filter) {
        return entities.getEntitiesOfType(cls, box, filter);
    }
    public <T extends Entity> java.util.List<T> getEntitiesOfClass(Class<T> cls, AABB box, java.util.function.Predicate<? super T> filter) {
        return entities.getEntitiesOfClass(cls, box, filter);
    }

    /**
     * 플러그인 EntityScheduler 작업(Folia 처럼 엔티티 틱과 별개로, 이 레벨이 가진 모든 엔티티 — 틱 청크 밖이어도).
     * 대기 작업이 있는 엔티티가 서버 어디에도 없으면 훑지 않는다.
     */
    public void runEntityTasks() {
        if (entities.isEmpty() || !org.domi.furnace.server.entity.EntityTasks.anyPending()) return;
        for (Entity e : entities.tickSnapshot()) {
            var t = e.apiTasksOrNull();
            if (t != null && !e.isRemoved()) t.tick();
        }
    }

    /**
     * 엔티티 틱(바닐라 ServerLevel.tick 의 entityTickList.forEach): 지워진 것은 건너뛰고, 엔티티 틱 청크(ticking — 청크 키
     * (x << 32 | z))에 있는 것만 setOldPosAndRot · tickCount++ · tick.
     */
    public void tickEntities(java.util.function.LongPredicate ticking) { tickEntities(ticking, ticking); }

    /** 엔티티 활성 범위 상태(Spigot·Paper EAR). 이 레벨의 주인 스레드만. */
    private final org.domi.furnace.server.entity.EntityActivation.LevelState activation = new org.domi.furnace.server.entity.EntityActivation.LevelState();

    public org.domi.furnace.server.entity.EntityActivation.LevelState activation() { return activation; }

    /**
     * Spigot ActivationRange.activateEntities(ServerLevel.tick 의 엔티티 틱 바로 앞): 설정이 켜져 있으면 players 둘레의 엔티티를 이번 틱 활성으로
     * 표시하고, 이번 tickEntities 가 범위 밖 엔티티에 inactiveTick 을 돌리게 한다. 꺼져 있으면 엔티티 틱은 바닐라 그대로다.
     */
    public void activateEntities(Iterable<org.domi.furnace.server.entity.Player> players) {
        org.domi.furnace.server.entity.EntityActivation.activate(this, activation, players, simulationDistance());
    }

    /**
     * ServerLevel.tick 의 엔티티 람다(aqu.a(brc,bnf,bsr)): entityTickList(섹션이 ENTITY_TICKING — sectionTicking)의 엔티티마다
     * checkDespawn → inEntityTickingRange(ticking)일 때만 탈것 처리·tick. 그래서 시뮬레이션 거리 밖·시야 안의
     * 얼어붙은 몹도 사라짐 검사는 받는다(A10 검토 R1). 키는 (x << 32 | z).
     */
    public void tickEntities(java.util.function.LongPredicate sectionTicking, java.util.function.LongPredicate ticking) {
        tickEntities(sectionTicking, ticking, null);
    }

    /**
     * zoneFrozen(null 이면 없음): 플러그인 틱 구역이 얼린 청크 — 바닐라 TickRateManager.isEntityFrozen 처럼 플레이어를 태우지 않은 엔티티는
     * 사라짐 검사·틱을 모두 건너뛴다(엔티티 자리의 청크로 본다).
     */
    public void tickEntities(java.util.function.LongPredicate sectionTicking, java.util.function.LongPredicate ticking,
                             java.util.function.LongPredicate zoneFrozen) {
        if (entities.isEmpty()) return;
        int turn = 0;
        for (Entity e : entities.tickSnapshot()) {
            if ((++turn & 15) == 0) org.domi.furnace.server.net.LoopWakes.poll();
            if (e.isRemoved()) continue;
            long key = (long) e.chunkX() << 32 | e.chunkZ() & 0xFFFFFFFFL;
            if (!sectionTicking.test(key)) continue;
            if (zoneFrozen != null && zoneFrozen.test(key) && !e.carriesPlayer()) continue;
            try {
                e.checkDespawn();   // 바닐라도 범위 검사 앞에서 부르고, 지워져도 그 틱의 tick 은 그대로 간다
            } catch (RuntimeException | LinkageError | StackOverflowError ex) {
                org.slf4j.LoggerFactory.getLogger(ChunkLevel.class).error(Lang.t("level.entity-check-failed", e), ex);
                reportEntityError(e.x(), e.y(), e.z(), ex);
                e.discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DISCARD);
                continue;
            }
            if (!ticking.test(key)) {
                if (e instanceof org.domi.furnace.server.entity.ThrownEnderpearl pearl && pearl.tickCount > 0) pearl.forgetOwner();
                continue;
            }
            org.domi.furnace.server.entity.Rider v = e.vehicle();
            if (v != null) {   // 탄 것은 탈것이 틱한다
                if (!v.isRemoved() && v.hasPassenger(e)) continue;
                Entity.stopRidingForced(e);
            }
            try {
                // Paper EAR: tickCount 를 올리기 전에 정한다. 비활성이면 tick 대신 inactiveTick
                boolean active = !activation.on() || org.domi.furnace.server.entity.EntityActivation.checkIfActive(e, activation);
                e.setOldPosAndRot();
                e.tickCount++;
                if (active) e.tickEntry();   // 플러그인 하위 클래스면 그 재정의(T-237)
                else e.inactiveTick();
                if (e.isVehicle()) for (var r : e.passengers()) tickPassenger(e, r);
            } catch (RuntimeException | LinkageError | StackOverflowError ex) {
                org.slf4j.LoggerFactory.getLogger(ChunkLevel.class).error(Lang.t("level.entity-tick-failed", e), ex);
                reportEntityError(e.x(), e.y(), e.z(), ex);
                e.discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DISCARD);
            }
        }
    }

    /** Paper Level.guardEntityTick 의 문구로 알린다(지우기 전에). */
    private void reportEntityError(double x, double y, double z, Throwable error) {
        gameEvents().internalError("Entity threw exception at " + dimension() + ":" + x + "," + y + "," + z, error, false);
    }

    /**
     * 뿌리 탈것이 플레이어인 묶음의 탑승 틱(바닐라 ServerLevel.tick: 플레이어를 틱한 뒤 그 승객마다 tickPassenger). Region 이 플레이어 틱 뒤에 부른다.
     * 플레이어는 /tick freeze·얼린 구역에서도 멈추지 않으므로(isEntityFrozen) 그 승객도 언제나 틱한다.
     */
    public void tickPlayerRiders(Player vehicle) {
        for (var r : vehicle.passengers()) {
            try {
                tickPassenger(vehicle, r);
            } catch (RuntimeException | LinkageError | StackOverflowError ex) {
                org.slf4j.LoggerFactory.getLogger(ChunkLevel.class).error(Lang.t("level.entity-tick-failed", r), ex);
                reportEntityError(r.x(), r.y(), r.z(), ex);
                if (r instanceof Entity e) e.discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DISCARD);   // 뿌리는 플레이어라 지우지 않는다
            }
        }
    }

    /** 이 레벨(region)이 그 플레이어를 갖고 있는가 — 넘어오는 중인 승객을 다른 스레드에서 만지지 않게. 기본은 참(시험용 레벨). */
    protected boolean hasPlayer(Player p) { return true; }

    /** ServerLevel.tickPassenger: 지워졌거나 다른 것에 탔으면 내리고, 아니면 rideTick 뒤 그 승객의 승객. 플레이어는 자기 틱 대신 탑승 처리만. */
    private void tickPassenger(org.domi.furnace.server.entity.Rider vehicle, org.domi.furnace.server.entity.Rider r) {
        if (r instanceof Player p) {
            // 끊긴 플레이어는 주인 region 이 퇴장 처리에서 탈것을 저장하고 내린다(PlayerVehicleSave) — 그전에 내리면 탈것이 저장되지 않는다
            if (p.isDisconnected() || !hasPlayer(p)) return;
            if (p.vehicle() != vehicle) Entity.stopRidingForced(p);
            else {
                p.rideTick();
                if (p.isVehicle()) for (var r2 : p.passengers()) tickPassenger(p, r2);
            }
            return;
        }
        Entity e = (Entity) r;
        if (e.isRemoved() || e.vehicle() != vehicle) {
            Entity.stopRidingForced(e);
        } else if (entities.contains(e)) {
            boolean active = !activation.on() || org.domi.furnace.server.entity.EntityActivation.checkIfActive(e, activation);   // Paper EAR(승객은 따로)
            e.setOldPosAndRot();
            e.tickCount++;
            if (active) e.rideTickEntry();   // 플러그인 하위 클래스면 그 재정의(T-237)
            else {   // Paper: 멈추고 inactiveTick, 자리만 탈것에 맞춘다
                e.setDeltaMovement(0.0, 0.0, 0.0);
                e.inactiveTick();
                vehicle.positionRider(e);
            }
            if (e.isVehicle()) for (var r2 : e.passengers()) tickPassenger(e, r2);
        }
    }

    /**
     * 추적 갱신(ChunkMap.tick 의 엔티티 부분): 구역이 바뀐 엔티티는 모든 플레이어에 대해 다시 보고, 바뀌었거나 엔티티 틱 청크면 변화를 보낸다.
     * present 는 이 region 에 있는 플레이어인가(없는 보는 사람은 grace 뒤 뺀다).
     */
    public void trackEntities(java.util.function.LongPredicate ticking, java.util.function.Predicate<Player> present) {
        if (entities.isEmpty()) {
            seenIndex.clear();
            entities.pruneTrackSlots(p -> false);
            return;
        }
        // 보는 사람이 모두 이 region 에 있고 지난 틱에도 그랬으면(없던 틱 수가 모두 0) 엔티티마다 보는 사람을 훑을 것이 없다
        boolean absent = false;
        for (Player p : seenIndex.keySet()) {
            if (p.isDisconnected() || !present.test(p)) {
                absent = true;
                break;
            }
        }
        boolean checkAbsent = absent || graceOpen;
        graceOpen = absent;
        // 사람마다 이번 순회의 패킷을 모아 이벤트 루프 작업 하나로 보낸다. 다른 region 으로 넘어가는 중인 사람은 그쪽 스레드가 모으므로 건드리지 않는다
        java.util.List<Player> gathering = new java.util.ArrayList<>(seenIndex.size());
        for (Player p : seenIndex.keySet()) if (present.test(p) && !p.isDisconnected()) gathering.add(p);
        for (Player p : gathering) p.beginGather();
        try {
            trackEach(ticking, present, checkAbsent);
        } finally {
            for (Player p : gathering) p.endGather();
        }
    }

    private void trackEach(java.util.function.LongPredicate ticking, java.util.function.Predicate<Player> present, boolean checkAbsent) {
        Iterable<Player> players = null;
        for (Entity e : entities.tickSnapshot()) {
            EntityTracker t = e.tracker;
            if (t == null || e.isRemoved()) continue;
            if (checkAbsent) t.dropAbsent(present, 3);
            boolean changed = t.lastSectionKey != e.sectionKey();
            if (changed) {
                if (players == null) players = trackingPlayers();
                t.updatePlayers(players, viewers);
                t.lastSectionKey = e.sectionKey();
            }
            if (changed || ticking.test((long) e.chunkX() << 32 | e.chunkZ() & 0xFFFFFFFFL)) t.sendChanges();
        }
        pruneAbsentSeen(present);
        entities.pruneTrackSlots(p -> present.test(p) && !p.isDisconnected());
        recheckHeldTracks(players == null ? trackingPlayers() : players);
    }

    /**
     * ChunkMap.move(player): 플레이어가 움직였다 — 엔티티마다 그 플레이어를 다시 본다(바닐라는 모든 엔티티를 돈다).
     * 결과가 바뀔 수 있는 엔티티는 (a) 지금 p 를 보는 것과 (b) p 에서 추적 거리 안에 있는 것뿐이다 — 둘 다 아니면 updatePlayer 는
     * 거리 판정에서 "안 보임"이 되고 seenBy 에 p 가 없어 아무것도 하지 않는다. 그래서 엔티티가 많으면
     * (a)∪(b) 가운데 달라질 수 있는 것만 틱 목록 순서로 돈다(T-017). 보내는 패킷·순서·seenBy 는 전체 훑기와 같다(EntityTrackerCandidatesIdentityTest).
     */
    public void playerMoved(Player p) {
        if (VERIFY_TRACK_CANDIDATES && !seenIndexCovers(p)) throw new AssertionError("tracking reverse index is missing an entity: " + p);
        int n = entities.size();
        // 높이 추적 거리가 켜지면 위아래 이동만으로 보임이 바뀌어 후보 계산(가로 거리)이 놓친다 — 다 돈다
        if (n < CANDIDATE_MIN_ENTITIES || game().bool(org.domi.furnace.server.config.game.GameKeys.TRACKING_Y) || !playerMovedCandidates(p)) playerMovedFullScan(p);
    }

    /**
     * 시험(단언 켬)에서 역색인·후보가 빠짐없는지 매번 전체로 확인한다(O(엔티티)). 운영(단언 꺼짐)과 벤치(furnace.bench — 단언은 켜고 돈다)에서는 끈다.
     */
    private static final boolean VERIFY_TRACK_CANDIDATES = assertionsOn() && !Boolean.getBoolean("furnace.bench");

    @SuppressWarnings("AssertWithSideEffects")
    private static boolean assertionsOn() {
        boolean on = false;
        assert on = true;
        return on;
    }

    /** 엔티티가 이보다 적으면 후보를 모으는 것보다 다 도는 편이 싸다. */
    private static final int CANDIDATE_MIN_ENTITIES = 64;

    /**
     * 옛 길(바닐라 그대로): 이 레벨의 모든 엔티티를 틱 목록 순서로. 후보 길의 비교 기준(시험)이기도 하다.
     * 도는 김에 p 의 역색인을 정확히 다시 만든다(틱 목록 순서·겹침 없음).
     */
    public void playerMovedFullScan(Player p) {
        SeenList fresh = takeSeenList(p);
        fresh.size = 0;   // 옛 칸은 덮어쓴다(전체를 도니 옛 목록은 필요 없다)
        boolean done = false;
        try {
            passPlayer = p;
            for (Entity e : entities.all()) {
                passEntity = e;
                if (e.tracker != null && !e.isRemoved() && e.tracker.updatePlayer(p, viewers)) fresh.add(e);
            }
            done = true;
        } finally {
            passPlayer = null;
            passEntity = null;
            if (!done) {   // 도중 예외: 아직 안 본 것 중 p 를 보던 것도 빠짐없이
                fresh.size = 0;
                for (Entity e : entities.all()) if (e.tracker != null && e.tracker.isSeenBy(p)) fresh.add(e);
            }
            putSeenList(p, fresh);
        }
    }

    /**
     * 후보 길: updatePlayer 가 무엇이든 바꿀 수 있는 엔티티만({@link org.domi.furnace.server.entity.EntityStore.Section#changesFor}) 틱 목록 순서로 늘어놓아 updatePlayer.
     * 구역마다 "누가 무엇을 보는가"를 비트로 들고 있어, 사람과 엔티티가 함께 몰린 곳에서도 거리 비교 몇 번과 비트 비교로 끝나고 엔티티 객체는 바뀌는 것만 만진다.
     * 추적 거리가 닿는 열 밖에 남은 보던 엔티티는, 열이 적으면 모든 열을 보고 많으면 역색인에서 찾는다.
     * 끊긴 플레이어이거나 범위가 너무 넓으면(좌표가 유한하지 않거나 열이 아주 많음) 아무것도 하지 않고 거짓 — 부른 쪽이 전체를 훑는다.
     */
    public boolean playerMovedCandidates(Player p) {
        double px = p.x(), pz = p.z();
        int vd = viewDistanceFor(p);
        // updatePlayer 의 거리 r = min(엔티티 추적 거리, 시야 × 16) ≤ 이 값. 1 블록은 부동소수 경계 여유
        double reach = Math.min(vd * 16.0, maxTrackRange) + 1.0;
        if (p.isDisconnected() || !(Math.abs(px) < 3.0E7) || !(Math.abs(pz) < 3.0E7)) return false;
        int cx0 = Entity.floor(px - reach) >> 4, cx1 = Entity.floor(px + reach) >> 4;
        int cz0 = Entity.floor(pz - reach) >> 4, cz1 = Entity.floor(pz + reach) >> 4;
        if (cx1 - cx0 > MAX_CANDIDATE_COLUMNS || cz1 - cz0 > MAX_CANDIDATE_COLUMNS) return false;
        int rules = org.domi.furnace.server.entity.view.EntityViewRules.version();
        if (rules != viewRulesVersion) {
            viewRulesVersion = rules;
            entities.forgetAllSeen();
        }
        int slot = entities.trackSlot(p), viewBlocks = vd * 16;
        boolean blind = p.chunkUntracked();
        var chunk = new org.domi.furnace.server.entity.EntityStore.Section.ChunkTracked() {
            private int lastX, lastZ;
            private byte last;   // 마지막으로 물은 열: 0 아직 없음, 1 받음, 2 안 받음(같은 열의 구역은 잇달아 온다)

            @Override
            public boolean test(int cx, int cz) {
                if (last == 0 || cx != lastX || cz != lastZ) {
                    lastX = cx;
                    lastZ = cz;
                    last = (byte) (chunkTrackedBy(p, cx, cz) ? 1 : 2);
                }
                return last == 1;
            }
        };
        java.util.function.Consumer<org.domi.furnace.server.entity.EntityStore.Section> each = s -> s.changesFor(slot, px, pz, viewBlocks, blind, chunk, candidateSink);
        candN = 0;
        int outside = 0;
        if (entities.columnCount() <= 2 * (cx1 - cx0 + 1) * (cz1 - cz0 + 1)) {
            entities.forEachSection(each);
        } else {
            SeenList list = seenIndex.get(p);
            if (list != null) {   // 범위 안의 것은 열 훑기가 맡으니 목록에 남기고, 밖의 것만 떼어 후보로
                int m = 0;
                for (int i = 0; i < list.size; i++) {
                    Entity e = list.items[i];
                    if (e.tracker == null || e.isRemoved() || !entities.holds(e)) continue;
                    int ecx = e.chunkX(), ecz = e.chunkZ();
                    if (ecx >= cx0 && ecx <= cx1 && ecz >= cz0 && ecz <= cz1) list.items[m++] = e;
                    else addCandidate(e);
                }
                java.util.Arrays.fill(list.items, m, list.size, null);
                list.size = m;
            }
            outside = candN;
            entities.forEachSectionInColumns(cx0, cx1, cz0, cz1, each);
        }
        Entity[] buf = candBuf;
        int n = entities.orderAndDedupe(buf, candN);
        candN = 0;
        if (VERIFY_TRACK_CANDIDATES && !candidatesComplete(p, buf, n)) throw new AssertionError("tracking candidates are missing an entity: " + p);
        try {
            long mods = entities.modCount();
            for (int i = 0; i < n; i++) {
                Entity e = buf[i];
                if (e.tracker != null && !e.isRemoved()) {
                    e.tracker.updatePlayer(p, viewers);
                    entities.judged(e, slot);
                }
                // 판정 도중 처리기(플러그인 PlayerTrackEntityEvent·onStartSeenBy)가 엔티티를 넣고 빼거나 옮겼거나 p 를 옮겼으면
                // 미리 정한 후보가 더는 맞지 않는다 — 옛 길처럼 이 엔티티 뒤(틱 목록 순서)를 모두 돈다
                if (entities.modCount() != mods || p.x() != px || p.z() != pz || viewDistanceFor(p) != vd) {
                    long after = org.domi.furnace.server.entity.EntityStore.orderKey(e);
                    for (Entity x : entities.all()) {
                        if (org.domi.furnace.server.entity.EntityStore.orderKey(x) <= after) continue;
                        if (x.tracker != null && !x.isRemoved()) x.tracker.updatePlayer(p, viewers);
                    }
                    break;
                }
            }
        } finally {
            // 떼어 냈던 범위 밖 엔티티 가운데 아직 보는 것(처리기가 p 를 옮겼거나 도중 예외)은 색인에 돌려놓는다
            if (outside > 0) for (int i = 0; i < n; i++) {
                Entity e = buf[i];
                if (e.tracker != null && e.tracker.isSeenBy(p)) noteSeen(p, e);
            }
            java.util.Arrays.fill(buf, 0, n, null);
        }
        return true;
    }

    private int viewRulesVersion = org.domi.furnace.server.entity.view.EntityViewRules.version();

    /** 시야 32 청크(512 블록) × 2 를 넉넉히 넘는 열 수 — 이보다 넓으면 전체 훑기. */
    private static final int MAX_CANDIDATE_COLUMNS = 80;

    private Entity[] candBuf = new Entity[64];
    private int candN;
    private final java.util.function.Consumer<Entity> candidateSink = e -> {
        if (e.tracker != null && !e.isRemoved()) addCandidate(e);
    };

    private void addCandidate(Entity e) {
        if (candN == candBuf.length) candBuf = java.util.Arrays.copyOf(candBuf, candN * 2);
        candBuf[candN++] = e;
    }

    // ---- 플레이어별 "보는 엔티티" 역색인(T-017)

    /** 플레이어 → 그 플레이어를 seenBy 에 넣은 이 레벨 엔티티(상위 집합 — 지금은 안 보거나 다른 레벨로 간 것이 섞일 수 있어 쓸 때 거른다). */
    private final java.util.IdentityHashMap<Player, SeenList> seenIndex = new java.util.IdentityHashMap<>();
    /** 지금 판정 중인 (플레이어, 엔티티) — 그 쌍의 콜백은 판정 결과가 대신한다. */
    private Player passPlayer;
    private Entity passEntity;
    /** 이 레벨에 들어온 추적기 거리의 최댓값(블록). 줄지 않는다 — 후보 범위의 상한으로만 쓴다. */
    private int maxTrackRange;

    /** 없던 틱 수가 0 이 아닌 보는 사람이 있을 수 있다(지난 틱에 없던 사람이 있었거나 다른 레벨에서 추적 상태째 왔다). */
    private boolean graceOpen = true;

    private static final class SeenList {
        Entity[] items = new Entity[8];
        int size;
        int compactAt = 32;

        void add(Entity e) {
            if (size == items.length) items = java.util.Arrays.copyOf(items, size * 2);
            items[size++] = e;
        }
    }

    /** p 의 목록을 떼어 온다(없으면 새로). 판정 중 새로 보기 시작한 것은 noteSeen 이 임시 목록에 붙이고, putSeenList 가 갈아 끼운다. */
    private SeenList takeSeenList(Player p) {
        SeenList l = seenIndex.remove(p);
        return l != null ? l : new SeenList();
    }

    /**
     * 판정이 만든 목록을 단다(비었으면 뺀다). 판정 도중 다른 길(플러그인 처리기가 부른 refreshViews 등)로 p 를 보기 시작한 엔티티는
     * noteSeen 이 임시 목록에 붙였으니 합친다(상위 집합이어도 된다). 쓰지 않는 칸은 비워 엔티티를 붙잡지 않는다.
     */
    private void putSeenList(Player p, SeenList l) {
        SeenList during = seenIndex.get(p);
        if (during != null) for (int i = 0; i < during.size; i++) l.add(during.items[i]);
        int cap = l.items.length;
        if (cap > 64 && l.size * 4 < cap) l.items = java.util.Arrays.copyOf(l.items, Math.max(8, l.size * 2));
        else java.util.Arrays.fill(l.items, l.size, cap, null);
        l.compactAt = Math.max(32, l.size * 2);
        if (l.size == 0) seenIndex.remove(p);
        else seenIndex.put(p, l);
    }

    /** p 가 e 를 보기 시작했다. 목록이 쌓이면(안 움직이는 플레이어 곁을 몹이 드나듦) 지금 보는 것만 남긴다. */
    private void noteSeen(Player p, Entity e) {
        if (p == passPlayer && e == passEntity) return;   // 판정 중인 바로 그 쌍 — 판정이 결과로 올린다
        SeenList l = seenIndex.computeIfAbsent(p, k -> new SeenList());
        l.add(e);
        if (l.size >= l.compactAt) compactSeen(p, l);
    }

    /** 지금 이 저장소에 있고 p 를 보는 것만, 겹치지 않게 남긴다. */
    private void compactSeen(Player p, SeenList l) {
        int m = 0;
        for (int i = 0; i < l.size; i++) {
            Entity e = l.items[i];
            if (e.tracker != null && e.tracker.isSeenBy(p) && entities.holds(e)) l.items[m++] = e;
        }
        m = entities.orderAndDedupe(l.items, m);
        java.util.Arrays.fill(l.items, m, l.size, null);
        l.size = m;
        l.compactAt = Math.max(32, m * 2);
    }

    /** 다른 레벨에서 추적 상태째 들어온 엔티티: 보는 사람을 이 레벨 색인에 올린다. */
    private void adoptTracker(Entity e) {
        graceOpen = true;
        maxTrackRange = Math.max(maxTrackRange, e.tracker.range());
        e.tracker.forEachViewer(p -> noteSeen(p, e));
    }

    private void absorbSeenIndex(ChunkLevel other) {
        graceOpen = true;
        maxTrackRange = Math.max(maxTrackRange, other.maxTrackRange);
        for (var en : other.seenIndex.entrySet()) {
            SeenList src = en.getValue();
            for (int i = 0; i < src.size; i++) noteSeen(en.getKey(), src.items[i]);
        }
        other.seenIndex.clear();
    }

    /** 이 region 에 없는 플레이어의 목록: grace 동안은 남기고(돌아오면 그대로 쓴다), 아무도 안 보게 되면 지운다. */
    private void pruneAbsentSeen(java.util.function.Predicate<Player> present) {
        if (seenIndex.isEmpty()) return;
        for (var it = seenIndex.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            Player p = en.getKey();
            if (present.test(p) && !p.isDisconnected()) continue;
            compactSeen(p, en.getValue());
            if (en.getValue().size == 0) it.remove();
        }
    }

    /** 단언용: 이 저장소에서 p 를 보는 엔티티가 모두 역색인에 있는가. */
    private boolean seenIndexCovers(Player p) {
        SeenList l = seenIndex.get(p);
        java.util.Set<Entity> in = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        if (l != null) for (int i = 0; i < l.size; i++) in.add(l.items[i]);
        for (Entity e : entities.all()) {
            if (e.tracker != null && !e.isRemoved() && e.tracker.isSeenBy(p) && !in.contains(e)) return false;
        }
        return true;
    }

    /** 단언용: updatePlayer 가 보임을 바꿀 엔티티가 모두 후보(순서대로 정렬됨)에 있는가. */
    private boolean candidatesComplete(Player p, Entity[] buf, int n) {
        long[] keys = new long[n];
        for (int i = 0; i < n; i++) keys[i] = org.domi.furnace.server.entity.EntityStore.orderKey(buf[i]);
        for (int i = 1; i < n; i++) if (keys[i] <= keys[i - 1]) return false;
        for (Entity e : entities.all()) {
            if (e.tracker == null || e.isRemoved()) continue;
            boolean mayChange = e.tracker.isSeenBy(p) != e.tracker.visibleTo(p, viewers);
            if (mayChange && java.util.Arrays.binarySearch(keys, org.domi.furnace.server.entity.EntityStore.orderKey(e)) < 0) return false;
        }
        return true;
    }

    /**
     * 플러그인 보이기·변장 규칙이 바뀌었다(엔티티를 가진 region 스레드에서): viewer(null 이면 모두)에 대해 보임을 다시 정하고,
     * respawn 이면 지금 보는 사람에게 지웠다 다시 스폰해 새 모습을 보낸다.
     */
    public void refreshViews(Entity e, Player viewer, boolean respawn) {
        EntityTracker t = e.tracker;
        if (t == null || e.isRemoved() || e.level() != this) return;
        if (respawn) {
            for (Player p : t.viewersSnapshot()) if (viewer == null || viewer == p) t.removePlayer(p);
        }
        for (Player p : trackingPlayers()) if (viewer == null || viewer == p) t.updatePlayer(p, viewers);   // 이 region 의 플레이어만(다른 차원 좌표와 섞이지 않게)
    }

    /** 바닐라 ChunkMap.removeEntity(플레이어): 죽고 20틱 뒤 그 플레이어가 보던 엔티티를 모두 지우라고 보낸다. */
    public void playerUntracked(Player p) {
        p.releaseAllTracks();
        for (Entity e : entities.all()) if (e.tracker != null) e.tracker.removePlayer(p);
        seenIndex.remove(p);
    }

    /** 플레이어가 나갔다 — 보는 목록에서 뺀다(패킷 없이). */
    public void playerLeft(Player p) {
        for (Entity e : entities.all()) if (e.tracker != null) e.tracker.removePlayer(p);
        seenIndex.remove(p);
    }

    /** 플레이어를 이 레벨에서 뗐다(차원 이동·엔드 관문) — 추적을 지우고, 보이던 것은 지우라고 보낼 목록에 둔다(보내는 때는 {@link Player#takeLeftBehind}). */
    public void playerChangedDimension(Player p) {
        p.releaseAllTracks();
        java.util.List<Integer> seen = new java.util.ArrayList<>();
        for (Entity e : entities.all()) if (e.tracker != null && e.tracker.forgetPlayer(p)) seen.add(e.id());
        p.leaveBehind(seen);
        seenIndex.remove(p);
    }

    // ------------------------------------------------------------------ 엔티티 저장(entities/ — 바닐라 EntityStorage)

    /** 불러온 엔티티 묶음을 넣는다(addLegacyChunkEntities). 다루지 못하는 종류는 원본 NBT 로 청크에 둔다. */
    /**
     * ChunkMap.postLoadProtoChunk → ServerLevel.addWorldGenChunkEntities: 월드젠(구조물 템플릿·지형 지물)이 청크 NBT 로 남긴 엔티티를
     * 청크를 올릴 때 한 번 실제 엔티티로 넣고 목록을 비운다(옛 저장의 chunk "entities" 도 같은 길 — 바닐라 postLoadChunk).
     * 모르는 종류는 버리지 않고 엔티티 묶음 저장으로 넘긴다. 넣었으면 참(청크를 저장 대상으로).
     */
    public boolean addWorldGenChunkEntities(ChunkColumn col) {
        var list = col.generatedEntities();
        if (list.isEmpty()) return false;
        var copy = new java.util.ArrayList<>(list);
        col.clearGeneratedEntities();
        // 청크 파일을 다시 써야 "entities" 가 지워진다 — 아니면 디스크 청크를 올릴 때마다 또 넣어 복제된다(넣은 것은 entities/ 에 저장된다)
        col.markDirty();
        for (var tag : copy) {
            Entity e = org.domi.furnace.server.entity.Entities.load(this, tag);
            if (e == null) col.foreignEntities().add(tag);
            else addFreshEntityWithPassengers(e);
        }
        return true;
    }

    public void loadChunkEntities(ChunkColumn col, org.domi.furnace.server.net.io.nbt.NbtCompound root) {
        col.entitiesLoaded(true);
        if (root == null || !(root.tags().get("Entities") instanceof org.domi.furnace.server.net.io.nbt.NbtList list) || list.size() == 0) return;
        col.entitiesOnDisk(true);
        var limit = EntitySaveLimit.of(game());
        for (Object o : list.items()) {
            if (!(o instanceof org.domi.furnace.server.net.io.nbt.NbtCompound tag)) continue;
            Entity e = org.domi.furnace.server.entity.Entities.load(this, tag);
            if (e == null) col.foreignEntities().add(tag);
            else if (limit == null || limit.take(e)) addFreshEntityWithPassengers(e);
        }
    }

    /**
     * 그 청크의 엔티티를 저장할 묶음({DataVersion, Position, Entities}). 비었고 디스크에도 없으면 null(쓸 것 없음).
     * unload 면 저장한 뒤 엔티티를 UNLOADED_TO_CHUNK 로 뺀다. 디스크의 것을 아직 못 불러왔으면 덮어쓰지 않게 null.
     */
    public org.domi.furnace.server.net.io.nbt.NbtCompound chunkEntitiesForSave(ChunkColumn col, int cx, int cz, boolean unload) {
        if (!col.entitiesLoaded()) {
            // 디스크 것을 아직 못 읽었다 — 덮어쓰지 않는다. 내리는 중이면 그사이 생긴 엔티티는 디스크 묶음에 덧붙인다
            if (unload) {
                java.util.List<org.domi.furnace.server.net.io.nbt.NbtCompound> orphans = new java.util.ArrayList<>();
                java.util.List<Entity> all = entities.inChunk(cx, cz);
                for (Entity e : all) {
                    var tag = e.savedWithChunk() ? e.save() : null;
                    if (tag != null) orphans.add(tag);
                }
                if (!orphans.isEmpty()) appendEntitiesToDisk(cx, cz, orphans);
                for (Entity e : all) e.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK, org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.UNLOAD);
            }
            return null;
        }
        var list = new org.domi.furnace.server.net.io.nbt.NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_COMPOUND);
        java.util.List<Entity> in = entities.inChunk(cx, cz);
        var limit = EntitySaveLimit.of(game());
        for (Entity e : in) {
            if (limit != null && e.savedWithChunk() && !limit.take(e)) continue;
            var tag = e.savedWithChunk() ? e.save() : null;   // 플레이어 하나만 태운 탈것은 그 플레이어 데이터에(RootVehicle)
            if (tag != null) list.add(tag);
        }
        for (var tag : col.foreignEntities()) list.add(tag);
        // 묶음을 다 만든 뒤에 뺀다 — 메모리가 모자라 만들다 실패하면 엔티티가 그대로 남아 다음에 다시 저장한다
        var root = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        root.putInt("DataVersion", org.domi.furnace.server.world.anvil.AnvilChunkCodec.DATA_VERSION);
        root.putIntArray("Position", new int[] {cx, cz});
        root.putList("Entities", list);
        if (unload) for (Entity e : in) e.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK, org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.UNLOAD);
        if (list.size() == 0) {
            if (!col.entitiesOnDisk()) return null;
            col.entitiesOnDisk(false);
        } else {
            col.entitiesOnDisk(true);
        }
        return root;
    }

    /** 로드되지 않은 청크의 디스크 엔티티 묶음에 덧붙인다(기본: 저장소 없음 — 버린다). */
    protected void appendEntitiesToDisk(int cx, int cz, java.util.List<org.domi.furnace.server.net.io.nbt.NbtCompound> tags) {}

    /**
     * 아무 region 도 로드하지 않은 청크로 들어간 엔티티: 저장해 그 청크의 디스크 묶음에 덧붙이고 뺀다(바닐라는 숨은 구역에 두었다가
     * 청크와 함께 저장한다 — 여기서는 주인이 없는 청크를 들 수 없다).
     */
    public void evictToDisk(Entity e) {
        if (e.isPassenger()) return;   // 뿌리 탈것이 승객째 저장한다
        var tag = e.save();
        if (e.isVehicle()) {
            java.util.List<org.domi.furnace.server.entity.Rider> riders = new java.util.ArrayList<>();
            e.collectIndirectPassengers(riders);
            for (int i = riders.size() - 1; i >= 0; i--) if (riders.get(i) instanceof Entity pe) pe.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK, org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.UNLOAD);
        }
        e.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK, org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.UNLOAD);
        if (tag != null) appendEntitiesToDisk(e.chunkX(), e.chunkZ(), java.util.List.of(tag));
    }

    // ------------------------------------------------------------------ 엔티티 충돌(바닐라 BlockCollisions)

    /**
     * 칸 하나의 충돌 결과를 받는다. shape 는 칸 원점 기준(옮기지 않은) 모양이고 (x, y, z)만큼 옮긴 것이 월드 모양이다 — 모양 객체를 칸마다
     * 새로 만들지 않으려고 옮기지 않은 채 넘긴다. false 면 수집을 멈춘다.
     */
    @FunctionalInterface
    public interface CollisionSink {
        boolean accept(int x, int y, int z, Shape shape);
    }

    /**
     * 상태별 충돌 분류(T-018). 블록 동작이 getCollisionShape(문맥) 를 덮어쓰지 않으면 모양은 상태만으로 정해진다
     * (BlockBehavior 기본 = BlockInfo.collisionShape) — 그 모양을 미리 들고, 비었으면 칸을 읽자마자 건너뛴다(공기·동굴 공기·풀·물 등).
     * 덮어쓰는 동작(움직이는 피스톤, 가루눈, 비계, 물·용암)만 칸마다 동작을 부른다. 동작 표는 처음 만든 뒤 바뀌지 않는다(BlockBehaviors).
     * 액체(FLUID)는 유체 위에 설 수 있는 문맥(스트라이더)에서만 모양이 생기므로 그 밖의 문맥은 동작을 부르지 않고 건너뛴다.
     */
    static final class CollisionTable {
        static final byte NONE = 0, STATIC = 1, DYNAMIC = 2, KIND = 3, LARGE = 4, PISTON = 8, FLUID = 16;
        static final byte[] FLAGS;
        static final Shape[] SHAPES;

        static {
            Blocks blocks = Blocks.get();
            BlockInfo info = BlockInfo.get();
            int n = blocks.stateCount;
            byte[] f = new byte[n];
            Shape[] s = new Shape[n];
            int piston = B.id("moving_piston");
            // 덮어쓰기 판정은 블록마다 한 번(동작 클래스가 같으면 리플렉션도 한 번) — 상태마다 하면 표 만들기가 0.2초 걸렸다(T-018 R2)
            java.util.Map<Class<?>, Boolean> byClass = new java.util.IdentityHashMap<>();
            boolean[] ctxBlock = new boolean[blocks.blockCount()];
            for (int b = 0; b < ctxBlock.length; b++) ctxBlock[b] = byClass.computeIfAbsent(BlockBehaviors.ofBlock(b).getClass(), CollisionTable::contextual);
            for (int st = 0; st < n; st++) {
                int block = blocks.blockOf(st);
                Shape shape = info.collisionShape(st);
                // hasLargeCollisionShape: 충돌 모양이 칸 밖으로 나가거나 모양이 바뀌는 블록
                boolean large = info.dynamicShape(block);
                double[] b = shape.bounds();
                if (b != null) large |= b[0] < 0 || b[1] < 0 || b[2] < 0 || b[3] > 1 || b[4] > 1 || b[5] > 1;
                int v;
                if (ctxBlock[block]) v = BlockBehaviors.ofBlock(block) instanceof org.domi.furnace.server.block.types.LiquidBlock ? DYNAMIC | FLUID : DYNAMIC;
                else if (shape.isEmpty()) v = NONE;
                else { v = STATIC; s[st] = shape; }
                if (large) v |= LARGE;
                if (block == piston) v |= PISTON;
                f[st] = (byte) v;
            }
            FLAGS = f;
            SHAPES = s;
        }

        /** 충돌 모양을 칸·문맥에 따라 정하는 동작인가(BlockBehavior 기본 구현을 덮어썼는가). */
        static boolean contextual(Class<?> c) {
            try {
                return c.getMethod("getCollisionShape", int.class, BlockLevel.class, Pos.class, CollisionContext.class).getDeclaringClass() != BlockBehavior.class;
            } catch (NoSuchMethodException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    /** 충돌 상태 표를 지금 만든다(서버 시작 때 — 블록 동작 표와 아이템 번호표가 깔린 뒤). */
    public static void warmCollisionTable() {
        if (CollisionTable.FLAGS.length == 0) throw new IllegalStateException("the collision state table is empty");
    }

    /**
     * BlockCollisions(바닐라 Cursor3D: x 가 가장 빨리, 그다음 y, z) 순서로 몸통과 겹치는 칸 충돌 모양을 넘긴다. 모서리 칸(세 축 끝)은 건너뛰고,
     * 면 칸은 큰 모양 블록만, 변 칸은 움직이는 피스톤만 본다. 문맥에 따라 모양이 다른 블록(비계·액체·가루눈)은 self 의 문맥
     * (바닐라 BlockCollisions 의 CollisionContext.of(entity), self 가 없으면 empty)으로 묻는다. 문맥은 그런 칸을 처음 만날 때 만든다.
     * 칸 순서·판정은 칸마다 읽던 예전 구현(T-018 전)과 같고, 구역 단위로 읽어 공기뿐인 구역은 통째로 건너뛴다.
     */
    public void scanCollisions(AABB box, Rider self, CollisionSink out) { scanCollisions(box, self, Double.NaN, out); }

    /**
     * scanCollisions 이되 문맥의 발 높이를 selfBottom 으로(NaN 이면 self.y()) — 바닐라가 엔티티를 옮긴 뒤 묻는 곳(플레이어 이동 검증)용.
     */
    public void scanCollisions(AABB box, Rider self, double selfBottom, CollisionSink out) {
        scanCollisions(box, self, selfBottom, self == null ? CollisionContext.EMPTY : null, out);   // self 가 있으면 문맥 블록을 처음 만날 때 만든다
    }

    /** scanCollisions 이되 이미 만든 문맥으로(다른 스레드에서 떠 온 스냅샷 — 포털 출구 자리 찾기). */
    public void scanCollisionsWith(AABB box, CollisionContext ctx, CollisionSink out) { scanCollisions(box, null, Double.NaN, ctx, out); }

    /**
     * 칸 상자(양 끝 포함)가 모두 공기인가. 세계 높이 밖과 다룰 수 없는 청크는 {@link #getBlockState} 처럼 공기로 친다. sectionsOnly 면 칸은 읽지 않고
     * 구역이 통째로 비었는지만 본다(그래서 거짓이어도 공기뿐일 수 있다).
     */
    public boolean onlyAir(int x0, int y0, int z0, int x1, int y1, int z1, boolean sectionsOnly) {
        y0 = Math.max(y0, minBuildHeight());
        y1 = Math.min(y1, maxBuildHeight() - 1);
        if (y0 > y1) return true;
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) {
            for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
                ChunkColumn c = chunk(cx, cz);
                if (c == null) continue;
                int minY = c.minY();
                for (int si = y0 - minY >> 4; si <= y1 - minY >> 4; si++) {
                    var sec = c.sectionForRead(si);
                    if (sec.hasOnlyAir() && !sec.scratchOpen()) continue;   // scratch 가 열린 구역은 비공기 수가 낡았을 수 있다(scanCollisions 와 같다)
                    if (sectionsOnly) return false;
                    int bx = cx << 4, by = minY + (si << 4), bz = cz << 4;
                    for (int y = Math.max(y0, by); y <= Math.min(y1, by + 15); y++) {
                        for (int z = Math.max(z0, bz); z <= Math.min(z1, bz + 15); z++) {
                            for (int x = Math.max(x0, bx); x <= Math.min(x1, bx + 15); x++) if (!B.isAir(sec.getBlock(x & 15, y & 15, z & 15))) return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    /** ctx 가 null 이면 self 로 처음 쓸 때 만든다(그때 self 는 null 이 아니다). */
    private void scanCollisions(AABB box, Rider self, double selfBottom, CollisionContext ctx, CollisionSink out) {
        // 액체는 원천 유체 위에 설 수 있는 문맥(스트라이더)에서만 모양이 생긴다 — 나머지(물속 몹·배·플레이어·문맥 없음)는 액체 칸을 공기처럼
        // 첫 검사에서 건너뛴다(문맥도 만들지 않는다). CollisionContext.of 와 같은 판정(Mob.canStandOnFluid(원천))
        boolean standsOnFluid = ctx != null ? ctx.standsOnAnyFluid()
                : self instanceof org.domi.furnace.server.entity.Mob m && (m.canStandOnFluid(Fluids.WATER_SOURCE) || m.canStandOnFluid(Fluids.LAVA_SOURCE));
        Pos[] ignored = self instanceof org.domi.furnace.server.entity.AbstractMinecart cart ? cart.ignoredCollisionBlocks() : null;
        int x0 = Entity.floor(box.minX() - 1.0E-7) - 1, x1 = Entity.floor(box.maxX() + 1.0E-7) + 1;
        int y0 = Entity.floor(box.minY() - 1.0E-7) - 1, y1 = Entity.floor(box.maxY() + 1.0E-7) + 1;
        int z0 = Entity.floor(box.minZ() - 1.0E-7) - 1, z1 = Entity.floor(box.maxZ() + 1.0E-7) + 1;
        int minY = minBuildHeight(), maxY = maxBuildHeight();
        byte[] flags = CollisionTable.FLAGS;
        Shape[] shapes = CollisionTable.SHAPES;
        int cx0 = x0 >> 4, nCols = (x1 >> 4) - cx0 + 1;
        ChunkColumn c0 = null, c1 = null;              // 흔한 경우(청크 두 개 이하)는 배열 없이
        ChunkColumn[] cols = nCols > 2 ? new ChunkColumn[nCols] : null;
        int fetched = 0;                               // 지금 z 청크에서 찾아본 열 수(앞에서부터) — 예전처럼 처음 닿을 때 찾는다
        int colsCz = Integer.MIN_VALUE;
        for (int z = z0; z <= z1; z++) {
            int cz = z >> 4;
            if (cz != colsCz) {
                colsCz = cz;
                fetched = 0;
            }
            int lz = z & 15;
            int zEdge = z == z0 || z == z1 ? 1 : 0;
            for (int y = y0; y <= y1; y++) {
                int yzEdges = zEdge + (y == y0 || y == y1 ? 1 : 0);
                boolean inWorld = y >= minY && y < maxY;
                for (int ci = 0; ci < nCols; ci++) {
                    ChunkColumn c;
                    if (ci < fetched) {
                        c = cols != null ? cols[ci] : ci == 0 ? c0 : c1;
                    } else {
                        c = chunk(cx0 + ci, cz);
                        if (cols != null) cols[ci] = c;
                        else if (ci == 0) c0 = c;
                        else c1 = c;
                        fetched = ci + 1;
                    }
                    if (c == null || !inWorld) continue;   // 세계 높이 밖은 공기(충돌 없음)
                    int local = y - c.minY();
                    org.domi.furnace.server.world.ChunkSection sec = c.sectionForRead(local >> 4);
                    // 공기·동굴 공기·빈 공간 공기뿐 — 충돌 모양이 하나도 없다. scratch 가 열린 구역(월드젠 표면 단계)은 비공기 수가 낡았을 수 있어 칸을 읽는다(T-018 R3)
                    if (sec.hasOnlyAir() && !sec.scratchOpen()) continue;
                    int ly = local & 15;
                    int bx = (cx0 + ci) << 4;
                    int xs = Math.max(x0, bx), xe = Math.min(x1, bx + 15);
                    if (!sec.maybeOverhangs(flags, CollisionTable.LARGE | CollisionTable.PISTON)) {   // 가장자리 칸은 칸 밖으로 나가는 모양만 본다 — 이 구역엔 없다
                        if (yzEdges > 0) continue;
                        xs = Math.max(xs, x0 + 1);
                        xe = Math.min(xe, x1 - 1);
                    }
                    for (int x = xs; x <= xe; x++) {
                        int edges = yzEdges + (x == x0 || x == x1 ? 1 : 0);
                        if (edges == 3) continue;
                        int state = sec.getBlock(x & 15, ly, lz);
                        int f = flags[state];
                        int kind = f & CollisionTable.KIND;
                        if (kind == CollisionTable.NONE || (f & CollisionTable.FLUID) != 0 && !standsOnFluid) continue;
                        if (edges == 1 && (f & CollisionTable.LARGE) == 0 || edges == 2 && (f & CollisionTable.PISTON) == 0) continue;
                        if (ignored != null && ignores(ignored, x, y, z)) continue;
                        Shape shape;
                        if (kind == CollisionTable.STATIC) {
                            shape = shapes[state];
                        } else {
                            if (ctx == null) ctx = CollisionContext.of(self, Double.isNaN(selfBottom) ? self.y() : selfBottom);
                            shape = BlockBehaviors.of(state).getCollisionShape(state, this, new Pos(x, y, z), ctx);
                            if (shape.isEmpty()) continue;
                        }
                        if (shape == Shape.BLOCK) {
                            if (!box.intersects(x, y, z, x + 1.0, y + 1.0, z + 1.0)) continue;
                        } else if (!shape.overlaps(box, x, y, z)) {
                            continue;
                        }
                        if (!out.accept(x, y, z, shape)) return;
                    }
                }
            }
        }
    }

    private static boolean ignores(Pos[] blocks, int x, int y, int z) {
        for (Pos p : blocks) if (p.x() == x && p.y() == y && p.z() == z) return true;
        return false;
    }

    /** getBlockCollisions(entity, box): 몸통과 겹치는 블록 충돌 모양들. */
    public java.util.List<Shape> blockCollisions(AABB box) { return blockCollisions(null, box); }

    /** getBlockCollisions(entity, box): 문맥 엔티티가 있으면 그 엔티티 기준 충돌 모양(비계·가루눈 등). 월드 좌표로 옮긴 모양 목록. */
    public java.util.List<Shape> blockCollisions(Rider entity, AABB box) { return blockCollisions(entity, Double.NaN, box); }

    /** blockCollisions 이되 문맥 발 높이를 selfBottom 으로(NaN 이면 entity.y()). */
    public java.util.List<Shape> blockCollisions(Rider entity, double selfBottom, AABB box) {
        java.util.List<Shape> out = new java.util.ArrayList<>();
        scanCollisions(box, entity, selfBottom, (x, y, z, s) -> out.add(s.move(x, y, z)));
        return out;
    }

    /** getBlockCollisions 를 이미 만든 문맥으로(포털 출구 자리 찾기 — 떠나는 엔티티의 출발 쪽 문맥 스냅샷). */
    public java.util.List<Shape> blockCollisionsWith(CollisionContext ctx, AABB box) {
        java.util.List<Shape> out = new java.util.ArrayList<>();
        scanCollisionsWith(box, ctx, (x, y, z, s) -> out.add(s.move(x, y, z)));
        return out;
    }

    /** blockCollisions 를 모양 객체 없이 충돌 목록(옮기지 않은 모양 + 칸)에 덧붙인다 — 엔티티 이동(collide)이 쓴다. */
    public void blockCollisions(Rider entity, AABB box, Colliders out) {
        scanCollisions(box, entity, out);
    }

    /** BlockGetter.containsAnyLiquid(box): 상자가 유체 칸과 겹치나. */
    public boolean containsAnyLiquid(AABB box) {
        int x0 = Entity.floor(box.minX()), x1 = (int) Math.ceil(box.maxX());
        int y0 = Entity.floor(box.minY()), y1 = (int) Math.ceil(box.maxY());
        int z0 = Entity.floor(box.minZ()), z1 = (int) Math.ceil(box.maxZ());
        for (int x = x0; x < x1; x++) for (int y = y0; y < y1; y++) for (int z = z0; z < z1; z++) {
            if (!Fluids.isEmpty(getFluidState(new Pos(x, y, z)))) return true;
        }
        return false;
    }

    /** CollisionGetter.noCollision(box) = noCollision(null, box): 블록 충돌과 단단한 엔티티(배·셜커) 몸이 없는가. 월드 보더는 보지 않는다. */
    public boolean noCollision(AABB box) { return noCollision(null, box); }

    /** CollisionGetter.noCollision(self, box): 블록(self 문맥) → 엔티티(self.canCollideWith) → self 가 있으면 월드 보더(self 위치 기준). */
    public boolean noCollision(org.domi.furnace.server.entity.Rider self, AABB box) {
        return self == null ? noCollisionAt(null, 0.0, Double.NaN, 0.0, box, true) : noCollisionAt(self, self.x(), Double.NaN, self.z(), box, true);
    }

    /**
     * noCollision(self, box) 이되 self 가 (sx, sy, sz) 에 있는 것으로 본다 — 보더 가까움(isInsideCloseToBorder)과 블록 문맥의 발 높이(비계·가루눈).
     * 바닐라가 self 를 이미 옮긴 뒤 부르는 곳(플레이어 이동 검증)에서 Furnace 는 옮기기 전에 계산하기 때문.
     */
    public boolean noCollision(org.domi.furnace.server.entity.Rider self, double sx, double sy, double sz, AABB box) {
        return noCollisionAt(self, sx, sy, sz, box, true);
    }

    /**
     * 길찾기의 noCollision(mob, box): 바닐라는 PathNavigationRegion 위에서 부르고, 그 getEntityCollisions 는 언제나 빈 목록이다 —
     * 블록(mob 문맥)과 월드 보더만 본다.
     */
    public boolean noCollisionIgnoringEntities(Entity self, AABB box) { return noCollisionAt(self, self.x(), Double.NaN, self.z(), box, false); }

    /**
     * noCollision(플레이어, box) 를 Player 객체 없이: 블록은 플레이어 문맥(ctx — 떠 둔 스냅샷·갓 만든 플레이어), 탈것에 타지 않은 플레이어는
     * canCollideWith 가 canBeCollidedWith 와 같아 엔티티 몫은 noCollision(null, box) 와 같다. 보더 가까움은 (sx, sz) 로 본다(스폰 자리 흩뿌리기).
     */
    public boolean noCollisionForUnmountedPlayer(CollisionContext ctx, double sx, double sz, AABB box) {
        boolean[] hit = {false};
        scanCollisionsWith(box, ctx, (x, y, z, s) -> {
            hit[0] = true;
            return false;
        });
        if (hit[0] || !entityCollisions(null, box).isEmpty()) return false;
        return borderClear(sx, sz, box);
    }

    private boolean noCollisionAt(org.domi.furnace.server.entity.Rider self, double sx, double sy, double sz, AABB box, boolean withEntities) {
        if (!noBlockCollision(self, sy, box)) return false;
        if (withEntities && !entityCollisions(self, box).isEmpty()) return false;
        return self == null || borderClear(sx, sz, box);
    }

    private boolean borderClear(double sx, double sz, AABB box) {
        Shape border = borderCollision(sx, sz, box);
        // Shapes.joinIsNotEmpty(border, Shapes.create(box), AND) — 한 변이 1e-7 미만인 상자는 빈 모양이라 겹치지 않는다
        return border == null || Shape.box(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()).isEmpty()
                || !border.overlaps(box, 0.0, 0.0, 0.0);
    }

    /** CollisionGetter.noBlockCollision(self, box): 블록 충돌 모양(self 가 있으면 그 문맥 — 비계·가루눈 등)이 없는가. 엔티티·보더는 보지 않는다. */
    public boolean noBlockCollision(Rider self, AABB box) { return noBlockCollision(self, Double.NaN, box); }

    /** noBlockCollision 이되 문맥 발 높이를 selfBottom 으로(NaN 이면 self.y()). */
    public boolean noBlockCollision(Rider self, double selfBottom, AABB box) {
        boolean[] hit = {false};
        scanCollisions(box, self, selfBottom, (x, y, z, s) -> {
            hit[0] = true;
            return false;
        });
        return !hit[0];
    }

    /** CollisionGetter.getCollisions(self, box): 엔티티 충돌 모양 다음 블록 충돌 모양(보더 없음). */
    public java.util.List<Shape> collisions(org.domi.furnace.server.entity.Rider self, AABB box) { return collisions(self, Double.NaN, box); }

    /** collisions 이되 블록 문맥의 발 높이를 selfBottom 으로(NaN 이면 self.y()) — 플레이어 이동 검증이 옮긴 자리에서 묻는다. */
    public java.util.List<Shape> collisions(org.domi.furnace.server.entity.Rider self, double selfBottom, AABB box) {
        java.util.List<Shape> ents = entityCollisions(self, box);
        java.util.List<Shape> blocks = blockCollisions(self, selfBottom, box);
        if (ents.isEmpty()) return blocks;
        java.util.List<Shape> out = new java.util.ArrayList<>(ents.size() + blocks.size());
        out.addAll(ents);
        out.addAll(blocks);
        return out;
    }

    /**
     * EntityGetter.getEntityCollisions(self, box): 상자 크기(세 변 평균)가 1e-7 미만이면 빈 목록. 아니면 1e-7 넓힌 상자와 겹치는 관전자 아닌 엔티티 중
     * self 가 없으면 canBeCollidedWith, 있으면 self.canCollideWith(그것)인 것의 몸 모양(Shapes.create — 빈 모양도 목록에 든다).
     * 순서는 바닐라 getEntities 의 구역 순·넣은 순이고, 플레이어(배·수레만 부딪힌다)는 Furnace 에서 따로 들고 있어 엔티티 뒤에 온다.
     * self 가 상대의 canBeCollidedWith 만 보는 경우(배·수레 말고 전부)는 HardCollider 구역 목록만 훑는다(같은 결과·같은 순서).
     */
    public java.util.List<Shape> entityCollisions(org.domi.furnace.server.entity.Rider self, AABB box) {
        if (box.size() < 1.0E-7) return java.util.List.of();
        AABB q = box.inflate(1.0E-7);
        Entity selfEntity = self instanceof Entity e ? e : null;
        boolean hardOnly = selfEntity == null || selfEntity.collidesOnlyWithHardColliders();
        if (hardOnly) {
            // 몹·투사체 등 대부분: 단단한 엔티티(배·셜커) 구역 목록만, 목록은 찾았을 때만 만든다(getEntitiesOfType 과 같은 순서·조건)
            if (entities.isEmpty()) return java.util.List.of();
            java.util.ArrayList<Shape>[] hit = new java.util.ArrayList[1];
            entities.forEachIn(q, org.domi.furnace.server.entity.HardCollider.class, e -> {
                if (e instanceof org.domi.furnace.server.entity.HardCollider && e != self && !e.isSpectator() && canCollide(self, e)) {
                    AABB b = e.boundingBox();
                    (hit[0] == null ? hit[0] = new java.util.ArrayList<>(2) : hit[0]).add(Shape.box(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()));
                }
            });
            return hit[0] == null ? java.util.List.of() : hit[0];
        }
        java.util.List<Shape> out = new java.util.ArrayList<>(2);
        if (!entities.isEmpty()) {
            java.util.function.Predicate<Entity> ok = e -> e != self && !e.isSpectator() && canCollide(self, e);
            for (Entity e : entities.getEntities(selfEntity, q, ok)) {
                AABB b = e.boundingBox();
                out.add(Shape.box(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()));
            }
        }
        {
            forEachPlayerIn(q, p -> {
                if (p != self && !p.isSpectator() && selfEntity.canCollideWithPlayer(p)) {
                    AABB b = p.boundingBox();
                    out.add(Shape.box(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()));
                }
            });
        }
        return out.isEmpty() ? java.util.List.of() : out;
    }

    /**
     * entityCollisions(self, q) 와 같은 조건·차례의 엔티티 자체(모양 대신) — 호환 계층 CollisionUtil 이 술어를 엔티티에 묻는다. q 를 넓히지 않는다(부르는 쪽 기준).
     * 플레이어는 out 에 서버 Player 로, 나머지는 서버 Entity 로 넘긴다.
     */
    public void entityColliders(org.domi.furnace.server.entity.Rider self, AABB q, java.util.function.Consumer<Object> out) {
        Entity selfEntity = self instanceof Entity e ? e : null;
        if (selfEntity == null || selfEntity.collidesOnlyWithHardColliders()) {
            if (!entities.isEmpty()) {
                entities.forEachIn(q, org.domi.furnace.server.entity.HardCollider.class, e -> {
                    if (e instanceof org.domi.furnace.server.entity.HardCollider && e != self && !e.isSpectator() && canCollide(self, e)) out.accept(e);
                });
            }
            return;
        }
        if (!entities.isEmpty()) {
            for (Entity e : entities.getEntities(selfEntity, q, e -> e != self && !e.isSpectator() && canCollide(self, e))) out.accept(e);
        }
        forEachPlayerIn(q, p -> {
            if (p != self && !p.isSpectator() && selfEntity.canCollideWithPlayer(p)) out.accept(p);
        });
    }

    /** self.canCollideWith(e): self 없음 = canBeCollidedWith, 엔티티 = 그 덮어쓰기, 플레이어 = Entity 기본(단단하고 같은 탈것 무리가 아님). */
    private static boolean canCollide(org.domi.furnace.server.entity.Rider self, Entity e) {
        if (self == null) return e.canBeCollidedWith();
        if (self instanceof Entity s) return s.canCollideWith(e);
        return e.canBeCollidedWith() && !e.isPassengerOfSameVehicle(self);
    }

    /** 마지막 보더 모양과 그 정수 경계. 여러 region 스레드가 읽으므로 한 객체로 바꿔 끼운다. */
    private record BorderShapeMemo(double x0, double z0, double x1, double z1, Shape shape) {}
    private volatile BorderShapeMemo borderShapeMemo;

    /**
     * CollisionGetter.borderCollision → WorldBorder.isInsideCloseToBorder(self, box): d = max(|가로 길이|, |세로 길이|, 1) 일 때
     * self 위치 (sx, sz)가 보더까지 2d 미만이고 보더를 d 만큼 넓힌 안이면 보더 바깥 모양(정수로 넓힌 보더 기둥 밖), 아니면 null.
     */
    public Shape borderCollision(double sx, double sz, AABB box) {
        double[] b = borderBounds();
        double d = Math.max(Math.max(Math.abs(box.getXsize()), Math.abs(box.getZsize())), 1.0);
        double dist = Math.min(Math.min(Math.min(sx - b[0], b[2] - sx), sz - b[1]), b[3] - sz);
        if (!(dist < d * 2.0) || !(sx >= b[0] - d && sx < b[2] + d && sz >= b[1] - d && sz < b[3] + d)) return null;
        double x0 = Math.floor(b[0]), z0 = Math.floor(b[1]), x1 = Math.ceil(b[2]), z1 = Math.ceil(b[3]);
        BorderShapeMemo m = borderShapeMemo;
        // -0.0 과 0.0 을 가른다(Math.ceil(-0.3) = -0.0 이 모양 좌표에 그대로 남아 collide 결과의 부호가 된다).
        if (m == null || !same(m.x0, x0) || !same(m.z0, z0) || !same(m.x1, x1) || !same(m.z1, z1)) {
            borderShapeMemo = m = new BorderShapeMemo(x0, z0, x1, z1, Shape.outsideBorder(x0, z0, x1, z1));
        }
        return m.shape;
    }

    /** Paper collidingWithWorldBorder: 상자가 보더 선에 걸쳐(또는 닿아) 있는가. */
    public boolean touchesBorderEdge(AABB box) {
        double[] b = borderBounds();
        double x0 = Math.floor(b[0]) + 1.0E-7, z0 = Math.floor(b[1]) + 1.0E-7, x1 = Math.ceil(b[2]) - 1.0E-7, z1 = Math.ceil(b[3]) - 1.0E-7;
        boolean inside = box.minX() > x0 && box.maxX() < x1 && box.minZ() > z0 && box.maxZ() < z1;
        return !inside && box.maxX() >= x0 - 2.0E-7 && box.minX() <= x1 + 2.0E-7 && box.maxZ() >= z0 - 2.0E-7 && box.minZ() <= z1 + 2.0E-7;
    }

    private static boolean same(double a, double b) { return Double.doubleToRawLongBits(a) == Double.doubleToRawLongBits(b); }

    /** findSupportingBlock(entity, box): 겹치는 충돌 블록 중 엔티티 위치에서 가운데가 가장 가까운 것(같으면 compareTo 가 큰 쪽). */
    public Pos findSupportingBlock(AABB box, double ex, double ey, double ez) { return findSupportingBlock(null, box, ex, ey, ez); }

    public Pos findSupportingBlock(Rider entity, AABB box, double ex, double ey, double ez) {
        SupportSearch s = new SupportSearch(ex, ey, ez);
        scanCollisions(box, entity, s);
        return s.found ? new Pos(s.bx, s.by, s.bz) : null;
    }

    /** findSupportingBlock 의 가장 가까운 칸 찾기(칸 객체 없이). 거리가 같으면 Vec3i.compareTo(y, z, x 순)가 큰 쪽. */
    private static final class SupportSearch implements CollisionSink {
        final double ex, ey, ez;
        boolean found;
        int bx, by, bz;
        double bestDist = Double.MAX_VALUE;

        SupportSearch(double ex, double ey, double ez) {
            this.ex = ex;
            this.ey = ey;
            this.ez = ez;
        }

        @Override
        public boolean accept(int x, int y, int z, Shape shape) {
            double dx = x + 0.5 - ex, dy = y + 0.5 - ey, dz = z + 0.5 - ez;
            double d = dx * dx + dy * dy + dz * dz;
            if (d < bestDist || d == bestDist && (!found || compareVec(bx, by, bz, x, y, z) < 0)) {
                found = true;
                bx = x;
                by = y;
                bz = z;
                bestDist = d;
            }
            return true;
        }
    }

    /** Vec3i.compareTo: y, z, x 순. */
    private static int compareVec(int ax, int ay, int az, int bx, int by, int bz) {
        if (ay != by) return Integer.compare(ay, by);
        if (az != bz) return Integer.compare(az, bz);
        return Integer.compare(ax, bx);
    }

    @Override
    public int itemFrameAnalogOutput(Pos pos, int facing) {
        var l = entities.getEntitiesOfClass(org.domi.furnace.server.entity.ItemFrame.class,
                new AABB(pos.x(), pos.y(), pos.z(), pos.x() + 1.0, pos.y() + 1.0, pos.z() + 1.0), f -> f != null && f.direction() == facing);
        return l.size() == 1 ? l.get(0).getAnalogOutput() : Integer.MIN_VALUE;
    }

    @Override
    public Object firstArrowIn(double x0, double y0, double z0, double x1, double y1, double z1) {
        var l = entities.getEntitiesOfClass(org.domi.furnace.server.entity.AbstractArrow.class, new AABB(x0, y0, z0, x1, y1, z1), e -> !e.isSpectator());
        return l.isEmpty() ? null : l.get(0);
    }

    @Override
    public boolean isCatSittingAbove(Pos pos) {
        if (game().bool(GameKeys.NO_CHEST_CATS)) return false;
        var l = entities.getEntitiesOfClass(org.domi.furnace.server.entity.Cat.class,
                new AABB(pos.x(), pos.y() + 1, pos.z(), pos.x() + 1, pos.y() + 2, pos.z() + 1), c -> c.isInSittingPose());
        return !l.isEmpty();
    }

    @Override
    public int countTriggeringEntities(double x0, double y0, double z0, double x1, double y1, double z1, boolean livingOnly) {
        AABB box = new AABB(x0, y0, z0, x1, y1, z1);
        int[] n = {entities.getEntities(null, box, e -> !e.isIgnoringBlockTriggers() && !e.isSpectator() && (!livingOnly || e.isLiving())).size()};
        services().forEachPlayer(p -> {
            if (p.isDisconnected() || p.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR) return;
            if (box.intersects(p.boundingBox())) n[0]++;
        });
        return n[0];
    }

    @Override
    public int countTriggeringEntities(double x0, double y0, double z0, double x1, double y1, double z1, boolean livingOnly, Pos plate, int plateState, boolean stopAtFirst) {
        if (plate == null) return countTriggeringEntities(x0, y0, z0, x1, y1, z1, livingOnly);
        AABB box = new AABB(x0, y0, z0, x1, y1, z1);
        var events = gameEvents();
        int n = 0;
        for (var e : entities.getEntities(null, box, en -> !en.isIgnoringBlockTriggers() && !en.isSpectator() && (!livingOnly || en.isLiving()))) {
            if (!events.entityInteract(dimension(), e, plate)) continue;
            n++;
            if (stopAtFirst) return n;
        }
        var players = new java.util.ArrayList<org.domi.furnace.server.entity.Player>();
        services().forEachPlayer(p -> {
            if (p.isDisconnected() || p.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR) return;
            if (box.intersects(p.boundingBox())) players.add(p);
        });
        for (var p : players) {
            if (!events.playerPhysicalInteract(p, plate, plateState)) continue;
            n++;
            if (stopAtFirst) return n;
        }
        return n;
    }

    /** hasChunksAt(minX, minZ, maxX, maxZ) — 블록 좌표. */
    public boolean hasChunksAt(int minX, int minZ, int maxX, int maxZ) {
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) if (chunk(cx, cz) == null) return false;
        }
        return true;
    }
}
