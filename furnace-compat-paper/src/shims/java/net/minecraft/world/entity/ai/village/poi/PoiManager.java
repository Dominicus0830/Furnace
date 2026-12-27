package net.minecraft.world.entity.ai.village.poi;

import io.papermc.paper.chunk.system.io.RegionFileIOThread;
import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.domi.furnace.api.internal.ChunkInternals;
import org.domi.furnace.compat.nms.NmsChunks;
import org.domi.furnace.compat.nms.NmsEffects;
import org.domi.furnace.compat.nms.NmsLevelStorages;
import org.domi.furnace.compat.nms.NmsOwner;
import org.domi.furnace.compat.nms.NmsPoiTypes;

/**
 * 레벨의 관심 지점 저장소(NMS shim 5d, 2026-12-18 계층 맞춤). 바닐라처럼 {@code SectionStorage} 를 상속하지만 칸 데이터는 서버가 청크마다 들고 있다 — 조회·티켓은
 * 서버의 같은 코드(PoiManager)를 그 칸의 주인 스레드에서 부르고({@link ChunkInternals#poiQueryNow}), 종류·칸 조건은 껍데기 쪽에서 평가한다(플러그인 조건자를 그대로 쓴다).
 * 결과 기록({@link PoiRecord})은 조회 때의 값이다(티켓은 기록 메서드가 아니라 이 보기의 {@code take}/{@code release} 가 서버에서 바꾼다). Paper 는 틱 스레드가 아니면
 * "Accessing poi chunk off-main" 예외이고, 여기서는 칸의 주인 작업으로 넘긴다. 청크가 로드돼 있지 않으면 빈 결과.
 * 디스크 저장·구역 불러오기·정합성 검사({@code tick}·{@code setDirty}·{@code ensureLoadedAndValid}·{@code checkConsistencyWithBlocks})는 서버가 이미 하므로 아무것도 하지 않는다.
 */
class PoiManager {

    /** Paper: 마을 중심까지의 거리 표를 그 구역만 고친다. 거리는 서버의 저장소가 세므로 여기 표는 없다. */
    private void updateDistanceTracking(long section) {}

    /** Paper {@code PoiManager.Occupancy}. */
    public enum Occupancy {
        HAS_SPACE(PoiRecord::hasSpace), IS_OCCUPIED(PoiRecord::isOccupied), ANY(r -> true);

        private final Predicate<? super PoiRecord> test;

        Occupancy(Predicate<? super PoiRecord> test) { this.test = test; }

        public Predicate<? super PoiRecord> getTest() { return test; }
    }

    private final ServerLevel level;

    private PoiManager(ServerLevel level) {
        super(NmsLevelStorages.folder(level, ChunkInternals.STORED_POI), PoiSection::codec, PoiSection::new, net.minecraft.util.datafix.DataFixers.getDataFixer(),
                net.minecraft.util.datafix.DataFixTypes.POI_CHUNK, NmsLevelStorages.sync(), level.registryAccess(), level);
        NmsLevelStorages.bind(this, level, ChunkInternals.STORED_POI);
        this.level = level;
    }

    /** 호환 모듈 전용 — {@link ServerLevel} 이 하나 만들어 쥔다. */
    public static PoiManager furnaceFor(ServerLevel level) { return new PoiManager(level); }

    /** 호환 모듈 전용(필드 리다이렉트 {@code world}): 이 저장소가 속한 레벨. */
    public ServerLevel furnaceLevel() { return level; }

    // ------------------------------------------------------------------ 디스크(서버 월드의 poi/ 폴더 — 서버 저장 차례로)

    /** Paper: 서버 월드의 것은 서버 저장 줄에서 읽는다(따로 떨어진 레벨은 제 지역 파일에서). */
    @Override
    public net.minecraft.nbt.CompoundTag read(ChunkPos pos) throws java.io.IOException {
        if (level.furnaceScratch()) return super.read(pos);
        return RegionFileIOThread.loadData(level, pos.x, pos.z, RegionFileIOThread.RegionFileType.POI_DATA, RegionFileIOThread.getIOBlockingPriorityForCurrentThread());
    }

    @Override
    public void write(ChunkPos pos, net.minecraft.nbt.CompoundTag tag) throws java.io.IOException {
        if (level.furnaceScratch()) super.write(pos, tag);
        else RegionFileIOThread.scheduleSave(level, pos.x, pos.z, tag, RegionFileIOThread.RegionFileType.POI_DATA);
    }

    // ------------------------------------------------------------------ 서버 조회

    private Object query(String what, int op, int x, int y, int z, int radius, Occupancy occ, Predicate<Holder<PoiType>> types, ChunkInternals.PoiTest test) {
        var w = NmsEffects.world(level, what);
        int cx = op == ChunkInternals.POI_CHUNK || op == ChunkInternals.POI_SECTIONS_TO_VILLAGE ? x << 4 : x, cz = op == ChunkInternals.POI_CHUNK || op == ChunkInternals.POI_SECTIONS_TO_VILLAGE ? z << 4 : z;
        var br = NmsChunks.bridge();
        java.util.function.IntPredicate tp = types == null ? null : i -> types.test(NmsPoiTypes.holder(i));
        int o = occ == null ? 2 : occ.ordinal();
        return NmsOwner.call(w, cx, y, cz, what, () -> br.poiQueryNow(w, op, x, y, z, radius, o, tp, test));
    }

    private List<PoiRecord> records(String what, int op, BlockPos pos, int radius, Occupancy occ, Predicate<Holder<PoiType>> types) {
        return rows(what, (int[][]) query(what, op, pos.getX(), pos.getY(), pos.getZ(), radius, occ, types, null));
    }

    private static List<PoiRecord> rows(String what, int[][] rows) {
        List<PoiRecord> out = new ArrayList<>(rows.length);
        for (int[] r : rows) {
            Holder<PoiType> type = NmsPoiTypes.holder(r[3]);
            PoiRecord rec = new PoiRecord(new BlockPos(r[0], r[1], r[2]), type, () -> { });
            furnaceUse(rec, type.value().maxTickets() - r[4]);
            out.add(rec);
        }
        return out;
    }

    /** 호환 모듈 전용: 기록에 자리 used 개를 잡아 둔다. */
    public static void furnaceUse(PoiRecord rec, int used) {
        for (; used > 0; used--) rec.acquireTicket();
    }

    /** 그 구역의 관심 지점: 안 올라온 청크는 저장된 것을 읽는다(청크를 올리지 않는다). Paper 처럼 틱 스레드가 아니면 예외, 틱 스레드면 어느 청크든 된다. */
    public Optional<PoiSection> getOrLoad(long section) {
        if (!io.papermc.paper.util.TickThread.isTickThread()) io.papermc.paper.util.TickThread.ensureTickThread("Accessing poi chunk off-main");
        int y = SectionPos.y(section);
        if (y < io.papermc.paper.util.WorldUtil.getMinSection(level) || y > io.papermc.paper.util.WorldUtil.getMaxSection(level)) return Optional.empty();
        PoiSection s = org.domi.furnace.compat.nms.NmsPoiChunks.of(level, SectionPos.x(section), SectionPos.z(section)).getSection(y);
        return s == null || s.getRecords(t -> true, Occupancy.ANY).findAny().isEmpty() ? Optional.empty() : Optional.of(s);
    }

    // ------------------------------------------------------------------ Paper 의 공개 메서드

    public void add(BlockPos pos, Holder<PoiType> type) {
        NmsEffects.run(level, pos, NmsEffects.POI_ADD, NmsPoiTypes.indexOf(type, "PoiManager#add"), 0, 0, 0L, "PoiManager#add");
    }

    public void remove(BlockPos pos) {
        NmsEffects.run(level, pos, NmsEffects.POI_REMOVE, 0, 0, 0, 0L, "PoiManager#remove");
    }

    public long getCountInRange(Predicate<Holder<PoiType>> types, BlockPos pos, int radius, Occupancy occ) {
        return getInRange(types, pos, radius, occ).count();
    }

    public boolean existsAtPosition(ResourceKey<PoiType> type, BlockPos pos) {
        return exists(pos, holder -> holder.is(type));
    }

    public Stream<PoiRecord> getInSquare(Predicate<Holder<PoiType>> types, BlockPos pos, int radius, Occupancy occ) {
        return records("PoiManager#getInSquare", ChunkInternals.POI_SQUARE, pos, radius, occ, types).stream();
    }

    public Stream<PoiRecord> getInRange(Predicate<Holder<PoiType>> types, BlockPos pos, int radius, Occupancy occ) {
        return records("PoiManager#getInRange", ChunkInternals.POI_RANGE, pos, radius, occ, types).stream();
    }

    public Stream<PoiRecord> getInChunk(Predicate<Holder<PoiType>> types, ChunkPos pos, Occupancy occ) {
        return rows("PoiManager#getInChunk", (int[][]) query("PoiManager#getInChunk", ChunkInternals.POI_CHUNK, pos.x, 0, pos.z, 0, occ, types, null)).stream();
    }

    public Stream<BlockPos> findAll(Predicate<Holder<PoiType>> types, Predicate<BlockPos> posTest, BlockPos pos, int radius, Occupancy occ) {
        return getInRange(types, pos, radius, occ).map(PoiRecord::getPos).filter(posTest);
    }

    public Stream<Pair<Holder<PoiType>, BlockPos>> findAllWithType(Predicate<Holder<PoiType>> types, Predicate<BlockPos> posTest, BlockPos pos, int radius, Occupancy occ) {
        return getInRange(types, pos, radius, occ).map(rec -> Pair.of(rec.getPoiType(), rec.getPos())).filter(pair -> posTest.test(pair.getSecond()));
    }

    public Stream<Pair<Holder<PoiType>, BlockPos>> findAllClosestFirstWithType(Predicate<Holder<PoiType>> types, Predicate<BlockPos> posTest, BlockPos pos, int radius, Occupancy occ) {
        return findAllWithType(types, posTest, pos, radius, occ).sorted(Comparator.comparingDouble(pair -> pair.getSecond().distSqr(pos)));
    }

    public Optional<BlockPos> find(Predicate<Holder<PoiType>> types, Predicate<BlockPos> posTest, BlockPos pos, int radius, Occupancy occ) {
        return findAll(types, posTest, pos, radius, occ).findFirst();
    }

    public Optional<BlockPos> findClosest(Predicate<Holder<PoiType>> types, BlockPos pos, int radius, Occupancy occ) {
        return getInRange(types, pos, radius, occ).map(PoiRecord::getPos).min(Comparator.comparingDouble(p -> p.distSqr(pos)));
    }

    public Optional<Pair<Holder<PoiType>, BlockPos>> findClosestWithType(Predicate<Holder<PoiType>> types, BlockPos pos, int radius, Occupancy occ) {
        return getInRange(types, pos, radius, occ).map(rec -> Pair.of(rec.getPoiType(), rec.getPos())).min(Comparator.comparingDouble(pair -> pair.getSecond().distSqr(pos)));
    }

    public Optional<BlockPos> findClosest(Predicate<Holder<PoiType>> types, Predicate<BlockPos> posTest, BlockPos pos, int radius, Occupancy occ) {
        return getInRange(types, pos, radius, occ).map(PoiRecord::getPos).filter(posTest).min(Comparator.comparingDouble(p -> p.distSqr(pos)));
    }

    public Optional<BlockPos> take(Predicate<Holder<PoiType>> types, BiPredicate<Holder<PoiType>, BlockPos> combined, BlockPos pos, int radius) {
        int[] got = (int[]) query("PoiManager#take", ChunkInternals.POI_TAKE, pos.getX(), pos.getY(), pos.getZ(), radius, Occupancy.HAS_SPACE, types,
                (type, x, y, z) -> combined.test(NmsPoiTypes.holder(type), new BlockPos(x, y, z)));
        return got == null ? Optional.empty() : Optional.of(new BlockPos(got[0], got[1], got[2]));
    }

    public Optional<BlockPos> getRandom(Predicate<Holder<PoiType>> types, Predicate<BlockPos> posTest, Occupancy occ, BlockPos pos, int radius, RandomSource random) {
        List<PoiRecord> list = new ArrayList<>(records("PoiManager#getRandom", ChunkInternals.POI_RANGE, pos, radius, occ, types));
        for (int j = list.size(); j > 1; j--) {   // Util.shuffle: 뒤에서부터 nextInt(j) 와 맞바꾼다
            int k = random.nextInt(j);
            list.set(j - 1, list.set(k, list.get(j - 1)));
        }
        return list.stream().map(PoiRecord::getPos).filter(posTest).findFirst();
    }

    public boolean release(BlockPos pos) {
        return (Boolean) query("PoiManager#release", ChunkInternals.POI_RELEASE, pos.getX(), pos.getY(), pos.getZ(), 0, null, null, null);
    }

    public boolean exists(BlockPos pos, Predicate<Holder<PoiType>> types) {
        return (Boolean) query("PoiManager#exists", ChunkInternals.POI_EXISTS, pos.getX(), pos.getY(), pos.getZ(), 0, null, types, null);
    }

    public Optional<Holder<PoiType>> getType(BlockPos pos) {
        int i = (Integer) query("PoiManager#getType", ChunkInternals.POI_TYPE, pos.getX(), pos.getY(), pos.getZ(), 0, null, null, null);
        return i < 0 ? Optional.empty() : Optional.of(NmsPoiTypes.holder(i));
    }

    public int getFreeTickets(BlockPos pos) {
        return (Integer) query("PoiManager#getFreeTickets", ChunkInternals.POI_FREE_TICKETS, pos.getX(), pos.getY(), pos.getZ(), 0, null, null, null);
    }

    public int sectionsToVillage(SectionPos pos) {
        return (Integer) query("PoiManager#sectionsToVillage", ChunkInternals.POI_SECTIONS_TO_VILLAGE, pos.x(), pos.y(), pos.z(), 0, null, null, null);
    }

    public void tick(BooleanSupplier hasTime) {
        // 서버가 저장한다
    }

    public void setDirty(long sectionKey) {
        // 서버가 저장한다
    }

    public void ensureLoadedAndValid(LevelReader reader, BlockPos pos, int radius) {
        // 서버는 로드된 청크의 관심 지점을 이미 들고 있다
    }

    public void checkConsistencyWithBlocks(SectionPos pos, LevelChunkSection section) {
        // 서버가 블록 변경 때마다 맞춘다
    }
}
