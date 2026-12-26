// 실제 청크 복사본 격자: 월드젠 코드는 복사본(view)에만 쓰고, commit 이 바뀐 칸·블록 엔티티·엔티티를 실제 월드로 옮긴다(/place 와 구조물 블록이 쓴다).
package org.domi.furnace.server.world;

import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.BlockEntities;
import org.domi.furnace.server.entity.Entities;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.world.gen.feature.FeatureWorldView;

/**
 * 실제 청크의 복사본 격자. 월드젠 코드는 복사본(view)에만 쓰고, commit 이 바뀐 칸을 실제 월드에 옮긴다.
 * 반경 안에서 이 region 에 없는 청크는 null(읽으면 공기, 쓰면 버려진다).
 */
public final class LiveGrid {
    /** 격자를 만들거나 마칠 수 없다: tooLarge 면 청크 범위가 너무 크고, 아니면 로드 안 된 청크를 건드렸다. */
    public static final class GridException extends RuntimeException {
        public final boolean tooLarge;

        public GridException(boolean tooLarge) {
            super(tooLarge ? "grid too large" : "chunk not loaded", null, false, false);
            this.tooLarge = tooLarge;
        }
    }

    private final RegionLevel level;
    private final int centerX, centerZ, radius, size;
    private final ChunkColumn[] live, copy;
    /** 사본을 뜬 때의 구역 객체와 바뀜 표(칸마다 {실제, 사본}) — 둘 다 그대로인 구역은 옮길 칸이 없다. */
    private final ChunkSection[][] taken;
    private final int[][] takenVersions;
    public final FeatureWorldView view;
    /** 구조물 몹(T-221): 배치 중 마무리한 몹 — 사본을 반영할 때 레벨에 넣는다. */
    private final java.util.List<Entity> pendingMobs = new java.util.ArrayList<>();
    /** 템플릿에서 옮겨 올 사용자 블록 칸(보통 비어 있다). */
    private final java.util.List<CustomCell> customCells = new java.util.ArrayList<>();

    private record CustomCell(Pos pos, int state, NbtCompound row) {}

    public LiveGrid(RegionLevel level, int centerX, int centerZ, int radius, long seed) {
        this.level = level;
        this.centerX = centerX;
        this.centerZ = centerZ;
        this.radius = radius;
        this.size = 2 * radius + 1;
        live = new ChunkColumn[size * size];
        copy = new ChunkColumn[size * size];
        taken = new ChunkSection[size * size][];
        takenVersions = new int[size * size][];
        int[][] biomes = new int[size * size][];
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                int i = (dz + radius) * size + (dx + radius);
                ChunkColumn col = level.listenerChunk(centerX + dx, centerZ + dz);
                if (col == null) continue;
                live[i] = col;
                copy[i] = col.copy();   // blockEntities 는 얕은 복사(같은 BE 객체) — 월드젠 코드는 BE 를 고치지 않고 생성 NBT 만 남긴다는 전제
                biomes[i] = biomeIds(col);
                remember(i);
            }
        }
        view = FeatureWorldView.liveGrid(copy, biomes, centerX, centerZ, radius, seed);
        view.customBlocks((x, y, z, state, row) -> customCells.add(new CustomCell(new Pos(x, y, z), state, row)));
    }

    private void remember(int i) {
        int n = live[i].sectionCount();
        ChunkSection[] sec = taken[i] = new ChunkSection[n * 2];
        int[] ver = takenVersions[i] = new int[n * 2];
        for (int s = 0; s < n; s++) {
            sec[s * 2] = live[i].sectionForRead(s);
            sec[s * 2 + 1] = copy[i].sectionForRead(s);
            ver[s * 2] = sec[s * 2].version();
            ver[s * 2 + 1] = sec[s * 2 + 1].version();
        }
    }

    /** 사본을 뜬 뒤 실제 구역도 사본 구역도 쓰인 적이 없는가 — 그러면 두 쪽 칸이 모두 같다. */
    private boolean untouched(int i, int s) {
        ChunkSection a = live[i].sectionForRead(s), b = copy[i].sectionForRead(s);
        return a == taken[i][s * 2] && b == taken[i][s * 2 + 1] && a.version() == takenVersions[i][s * 2] && b.version() == takenVersions[i][s * 2 + 1]
                && !a.scratchOpen() && !b.scratchOpen();
    }

    /**
     * 구조물 몹을 이 레벨에서 만들고 random 으로 마무리하게 한다(바닐라 /place 의 world = 서버 레벨, 난수 = 배치에 넘긴 레벨 난수). 몹이 생길 수 있는
     * 배치(구조물·직소) 전에 부른다.
     */
    public void mobsWith(org.domi.furnace.server.world.gen.noise.NoiseRandom random) {
        view.setMobEnv(org.domi.furnace.server.world.gen.structure.StructureMobs.live(level, random, pendingMobs));
    }

    /** 청크 범위를 덮는 가장 작은 정사각 격자. */
    public static final int MAX_GRID_RADIUS = 9;

    public static LiveGrid covering(RegionLevel level, int minCx, int minCz, int maxCx, int maxCz, long seed)  {
        int cx = Math.floorDiv(minCx + maxCx, 2), cz = Math.floorDiv(minCz + maxCz, 2);
        int r = Math.max(Math.max(cx - minCx, maxCx - cx), Math.max(cz - minCz, maxCz - cz));
        // 상한: 19x19 청크(사본 약 361개). jigsaw(최대 거리 128 → 약 17x17)까지 들어간다. 넘으면 실패.
        if (r > MAX_GRID_RADIUS) throw new GridException(true);
        return new LiveGrid(level, cx, cz, Math.max(r, 1), seed);
    }

    /** FeatureWorldView 의 biome 배열 형식: (quartY * 4 + quartZ) * 4 + quartX, quartY 는 열 전체 기준. */
    private static int[] biomeIds(ChunkColumn col) {
        ChunkSection[] sections = col.sections();
        int[] ids = new int[sections.length * 64];
        for (int s = 0; s < sections.length; s++) {
            for (int qy = 0; qy < 4; qy++) {
                for (int qz = 0; qz < 4; qz++) {
                    for (int qx = 0; qx < 4; qx++) ids[((s * 4 + qy) * 4 + qz) * 4 + qx] = sections[s].getBiome(qx, qy, qz);
                }
            }
        }
        return ids;
    }

    /** 바뀐 칸을 실제 월드에 놓는다(flag 2). 생성된 블록 엔티티 NBT 를 붙이고 엔티티를 세계에 넣는다. 바뀐 칸 수. */
    /** 범위 밖·로드 안 된 청크를 읽거나 썼으면 일부만 놓인 결과다 — 옮기지 않고 실패한다. */
    public void checkComplete()  {
        if (view.missingAccess() > 0) throw new GridException(false);
    }

    public int commit(int flags) {
        int changed = 0;
        // 바닐라 템플릿의 NBT 칸처럼(placeInWorld 의 Clearable.tryClear) 사용자 블록을 놓을 칸은 먼저 비워 쏟지 않게 한다
        for (CustomCell c : customCells) org.domi.furnace.server.block.entity.Clearables.clearAt(level, c.pos());
        for (int i = 0; i < live.length; i++) {
            ChunkColumn l = live[i], cp = copy[i];
            if (l == null) continue;
            int ox = (centerX + (i % size) - radius) * 16, oz = (centerZ + (i / size) - radius) * 16;
            for (int y = l.minY(); y <= l.maxY(); y++) {
                // 작은 구조물은 격자의 거의 모든 구역을 건드리지 않는다. 앞 구역을 옮기다 이웃 갱신이 이 구역을 바꿨으면 원래대로 칸마다 본다
                if ((y - l.minY() & 15) == 0 && untouched(i, y - l.minY() >> 4)) {
                    y += 15;
                    continue;
                }
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        int s = cp.getBlock(x, y, z);
                        if (s == l.getBlock(x, y, z)) continue;
                        level.setBlock(new Pos(ox + x, y, oz + z), s, flags);
                        changed++;
                    }
                }
            }
        }
        for (int i = 0; i < live.length; i++) {
            ChunkColumn l = live[i], cp = copy[i];
            if (l == null) continue;
            int ox = (centerX + (i % size) - radius) * 16, oz = (centerZ + (i / size) - radius) * 16;
            cp.forEachGeneratedBlockEntity((lx, y, lz, nbt) -> adoptBlockEntity(l, ox + lx, y, oz + lz, nbt));
            for (NbtCompound e : cp.generatedEntities()) spawn(e);
            // 실제 레벨에서는 바닐라 level.scheduleTick(pos, 유체, 지연) 이 바로 예약된다(샘·구조물 조각의 물·용암, 침수)
            for (int[] t : cp.generatedFluidTicks()) level.scheduleFluidTick(new Pos(ox + t[0], t[1], oz + t[2]), t[3], t[4]);
            cp.clearGeneratedFluidTicks();
            // 실제 레벨에 놓는 지형지물이 거는 블록 틱(simple_block 의 schedule_tick — 지연 1)
            for (int[] t : cp.generatedBlockTicks()) level.scheduleTick(new Pos(ox + t[0], t[1], oz + t[2]), t[3], 1);
            cp.clearGeneratedBlockTicks();
        }
        for (Entity e : pendingMobs) level.addFreshEntity(e);   // 구조물 몹: 바닐라 addFreshEntityWithPassengers 가 자신·승객마다 부른 차례(스폰 이유는 마무리 때)
        pendingMobs.clear();
        for (CustomCell c : customCells) {
            var entry = org.domi.furnace.server.block.CustomBlockEntry.read(c.row());
            if (entry != null) org.domi.furnace.server.block.CustomBlockHooks.finishCopy(level, c.pos(), c.state(), entry, flags);
        }
        customCells.clear();
        return changed;
    }

    private void adoptBlockEntity(ChunkColumn col, int x, int y, int z, NbtCompound nbt) {
        Pos pos = new Pos(x, y, z);
        NbtCompound tag = nbt.copy();
        tag.putInt("x", x);
        tag.putInt("y", y);
        tag.putInt("z", z);
        String id = tag.tags().get("id") instanceof String s ? s : null;
        if (id != null && BlockEntities.known(id)) {
            var be = BlockEntities.loadStatic(pos, level.getBlockState(pos), tag);
            if (be != null) {
                level.setBlockEntity(be);
                be.afterLoad(level);   // 바닐라는 실제 레벨에 놓은 블록 엔티티에 loadWithComponents(레벨 있음)
            }
            return;
        }
        // 아이템이 든 상자(구조물 템플릿): 생성 상자와 달리 바로 상자 블록 엔티티로 — 안 그러면 청크를 다시 읽기 전까지 열 수 없다
        if (("minecraft:chest".equals(id) || "minecraft:trapped_chest".equals(id)) && tag.contains("Items") && tag.getList("Items").size() > 0
                && id.equals(org.domi.furnace.server.block.Blocks.get().nameOfState(level.getBlockState(pos)))) {
            var chest = ChestBlockEntity.empty(id, x, y, z);
            chest.loadWithBukkitValues(tag);
            chest.loadComponents(tag);
            level.setBlockEntity(chest);
            return;
        }
        // 상자·아직 모르는 종류: 청크 로드 때와 같이 생성 NBT 로 남긴다(상자는 처음 열 때 loot table 상자가 된다)
        col.removeBlockEntityAt(x, y, z);
        col.putGeneratedBlockEntity(x & 15, y, z & 15, tag);
    }

    private void spawn(NbtCompound nbt) {
        Entity e = Entities.load(level, nbt.copy());
        if (e instanceof org.domi.furnace.server.entity.HangingEntity h) h.keepPlacedYaw(nbt);
        if (e != null) level.addFreshEntityWithPassengers(e);
    }
}
