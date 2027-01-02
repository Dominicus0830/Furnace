package org.domi.furnace.server.world.gen.feature;

import org.domi.furnace.server.world.BlockAttrs;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.ChunkSection;
import org.domi.furnace.server.world.StateIds;

public final class FeatureWorldView implements org.domi.furnace.server.world.block.ShapeLevel {
    private final ChunkColumn col;
    private final ChunkColumn[] gridCols;
    private final int cx;
    private final int cz;
    private final int[] biomeIds;
    private final int[][] biomeIdsGrid;
    private final boolean writeCenterOnly;
    private final long worldSeed;
    /** obfuscateSeed(worldSeed) — SHA-256 이라 view 마다 한 번만 계산한다. */
    private final long biomeZoomSeed;
    /** 차원 높이(중심 청크 열 기준) — 오버월드 -64..319, 네더·엔드 0..255. */
    private final int minY, maxY;
    // 조회(read) 범위 — oracle의 OracleWorldGenLevel.getChunk와 동일하게, 쓰기 범위(origin ±1)보다 넓게
    // 파이프라인 grid center 기준 ±gridReadRadius까지 볼 수 있어야 한다(fancy oak makeLimb의 isFree 판정 등).
    private final int gridCenterX;
    private final int gridCenterZ;
    private final int gridReadRadius;
    /** 쓰기 범위(origin ±writeRadius 청크). 월드젠은 oracle 과 같은 1 고정, /place 의 라이브 격자만 넓힌다. */
    private int writeRadius = 1;
    private boolean live;
    private int missingAccess;
    private int debugSetBlockCalls;
    /** LevelHeightAccessor.getMinBuildHeight(). */
    public int minBuildHeight() { return minY; }
    /** LevelHeightAccessor.getMaxBuildHeight() (배타적 상한). */
    public int maxBuildHeight() { return maxY + 1; }

    public FeatureWorldView(ChunkColumn col, int cx, int cz, int[] biomeIds) {
        this(col, cx, cz, biomeIds, 0L);
    }

    public FeatureWorldView(ChunkColumn col, int cx, int cz, int[] biomeIds, long worldSeed) {
        this.col = col;
        this.gridCols = null;
        this.cx = cx;
        this.cz = cz;
        this.biomeIds = biomeIds;
        this.biomeIdsGrid = null;
        this.writeCenterOnly = false;
        this.worldSeed = worldSeed;
        this.biomeZoomSeed = obfuscateSeed(worldSeed);
        this.minY = col != null ? col.minY() : ChunkColumn.MIN_Y;
        this.maxY = col != null ? col.maxY() : ChunkColumn.MAX_Y;
        this.gridCenterX = cx;
        this.gridCenterZ = cz;
        this.gridReadRadius = 1;
    }

    public FeatureWorldView(ChunkColumn[] grid, int[][] biomeIdsGrid, int cx, int cz) {
        this(grid, biomeIdsGrid, cx, cz, false, 0L);
    }

    public FeatureWorldView(ChunkColumn[] grid, int[][] biomeIdsGrid, int cx, int cz, boolean writeCenterOnly) {
        this(grid, biomeIdsGrid, cx, cz, writeCenterOnly, 0L);
    }

    public int cx() { return cx; }
    public int cz() { return cz; }

    public FeatureWorldView(ChunkColumn[] grid, int[][] biomeIdsGrid, int cx, int cz, boolean writeCenterOnly, long worldSeed) {
        this(grid, biomeIdsGrid, cx, cz, cx, cz, 1, writeCenterOnly, worldSeed);
    }

    /**
     * ChunkPipeline 전용 — grid는 gridCenter 기준 ±gridReadRadius 크기(예: 5x5, radius=2)이고, 이 view가
     * 나타내는 origin(cx,cz)은 grid 내부의 한 청크다. 읽기는 gridCenter±gridReadRadius 전체를 허용하되,
     * 쓰기는 oracle(OracleWorldGenLevel writeRadius=1 고정)과 동일하게 origin(cx,cz) ±1로 제한한다.
     */
    public FeatureWorldView(
            ChunkColumn[] grid, int[][] biomeIdsGrid, int cx, int cz,
            int gridCenterX, int gridCenterZ, int gridReadRadius,
            boolean writeCenterOnly, long worldSeed) {
        this.col = null;
        this.gridCols = grid;
        this.cx = cx;
        this.cz = cz;
        this.biomeIds = null;
        this.biomeIdsGrid = biomeIdsGrid;
        this.writeCenterOnly = writeCenterOnly;
        this.worldSeed = worldSeed;
        this.biomeZoomSeed = obfuscateSeed(worldSeed);
        ChunkColumn ref = null;
        for (ChunkColumn c : grid) if (c != null) { ref = c; break; }
        this.minY = ref != null ? ref.minY() : ChunkColumn.MIN_Y;
        this.maxY = ref != null ? ref.maxY() : ChunkColumn.MAX_Y;
        this.gridCenterX = gridCenterX;
        this.gridCenterZ = gridCenterZ;
        this.gridReadRadius = gridReadRadius;
    }

    /**
     * 명령(/place)용: 실제 월드 청크 복사본 격자(center ±radius) 전체를 읽고 쓰는 view. 없는 칸(null)은 읽으면 공기, 쓰면 무시된다.
     * 월드젠 경로는 쓰지 않는다(쓰기 범위가 oracle 과 달라진다).
     */
    public static FeatureWorldView liveGrid(ChunkColumn[] grid, int[][] biomeIdsGrid, int centerX, int centerZ, int radius, long worldSeed) {
        FeatureWorldView v = new FeatureWorldView(grid, biomeIdsGrid, centerX, centerZ, centerX, centerZ, radius, false, worldSeed);
        v.writeRadius = radius;
        v.live = true;
        return v;
    }

    public int getBlock(int worldX, int worldY, int worldZ) {
        if (gridCols != null) return getGridBlock(worldX, worldY, worldZ);
        if (!inCenterChunk(worldX, worldZ) || !inWorldY(worldY)) return ChunkSection.AIR;
        return col.getBlock(worldX - cx * 16, worldY, worldZ - cz * 16);
    }

    // 디버그: -Dfurnace.watch=x,y,z 를 주면 해당 칸에 쓰는 setBlock을 RandomTrace로 남긴다(호출 스택 1줄 포함).
    /** 디버그: 마지막으로 배치를 시작한 placed feature의 origin(watch 출력용). */
    static volatile String debugOrigin = "";
    private static final int[] WATCH = parseWatch(System.getProperty("furnace.watch"));
    static final boolean WATCHING = WATCH != null;

    private static int[] parseWatch(String v) {
        if (v == null) return null;
        String[] p = v.split(",");
        return new int[]{Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim()), Integer.parseInt(p[2].trim())};
    }

    /** vanilla WorldGenLevel.setBlock의 성공 여부 — 쓰기 범위·월드 높이 안이면 true. */
    public boolean trySetBlock(int worldX, int worldY, int worldZ, int stateId) {
        if (placeHook != null && placeHook.transformsBlocks()) return setTransformed(worldX, worldY, worldZ, stateId, null);
        if (!inWorldY(worldY)) return false;
        if (gridCols != null) {
            int nx = Math.floorDiv(worldX, 16);
            int nz = Math.floorDiv(worldZ, 16);
            if (writeCenterOnly && (nx != cx || nz != cz)) return false;
            if (!inWriteRange(nx, nz) || cell(nx, nz) == null) return false;
        } else if (!inCenterChunk(worldX, worldZ)) {
            return false;
        }
        if (sink != null) {   // 통로 모드: 그 레벨이 받아들였는가가 setBlock 의 답(바닐라 WorldGenLevel.setBlock 의 반환값)
            int count = debugSetBlockCalls;
            setBlock(worldX, worldY, worldZ, stateId);
            return debugSetBlockCalls != count;
        }
        setBlock(worldX, worldY, worldZ, stateId);
        return true;
    }

    /**
     * 생성 중 블록 엔티티 NBT(상자 loot table 등)를 해당 칸의 청크에 남긴다. 통로 모드는 바닐라·Paper 의 "그 칸 getBlockEntity 가 있으면 내용을 넣는다" 자리라
     * 그 레벨에 블록 엔티티가 있으면 {@link UnsupportedOperationException}, 없으면 아무것도 하지 않는다({@link #requireNoBlockEntity}).
     */
    public void putGeneratedBlockEntity(int worldX, int worldY, int worldZ, org.domi.furnace.server.net.io.nbt.NbtCompound nbt) {
        if (sink != null) {
            requireNoBlockEntity(worldX, worldY, worldZ);
            return;
        }
        ChunkColumn target;
        int lx, lz;
        if (gridCols != null) {
            int nx = Math.floorDiv(worldX, 16);
            int nz = Math.floorDiv(worldZ, 16);
            if (!inWriteRange(nx, nz) || cell(nx, nz) == null) return;
            target = cell(nx, nz);
            lx = worldX - nx * 16;
            lz = worldZ - nz * 16;
        } else {
            if (!inCenterChunk(worldX, worldZ)) return;
            target = col;
            lx = worldX - cx * 16;
            lz = worldZ - cz * 16;
        }
        target.putGeneratedBlockEntity(lx, worldY, lz, nbt);
    }

    /**
     * 엔티티 스폰 요청(구조물 마커 등) — 위치가 속한 청크에 NBT 로 남긴다. 월드 좌표 정확 위치. fill 은 더하기 전에 나머지 값을 채운다(없으면 null).
     * 몹(finalizeSpawn)은 {@link #addStructureMob}.
     */
    public void addEntity(String id, double x, double y, double z, float yaw, float pitch, java.util.function.Consumer<org.domi.furnace.server.net.io.nbt.NbtCompound> fill) {
        org.domi.furnace.server.net.io.nbt.NbtCompound nbt = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        nbt.putString("id", id);
        org.domi.furnace.server.net.io.nbt.NbtList pos = new org.domi.furnace.server.net.io.nbt.NbtList((byte) 6);
        pos.add(x); pos.add(y); pos.add(z);
        nbt.put("Pos", pos);
        org.domi.furnace.server.net.io.nbt.NbtList rot = new org.domi.furnace.server.net.io.nbt.NbtList((byte) 5);
        rot.add(yaw); rot.add(pitch);
        nbt.put("Rotation", rot);
        if (fill != null) fill.accept(nbt);
        addTemplateEntity(nbt, id, x, y, z);
    }

    // ------------------------------------------------------------------ 배치 갈고리(구조물 변형기)

    /**
     * 구조물을 놓는 동안 이 보기의 쓰기를 가로채는 갈고리(Paper 는 조각에 TransformerGeneratorAccess 로 감싼 레벨을 준다) — 없으면 null.
     * 갈고리가 도는 동안과 템플릿 본문({@code TemplatePlacer})에서는 떼어 둔다.
     */
    private org.domi.furnace.server.world.gen.structure.template.PlaceHook placeHook;

    /** 걸고 옛 갈고리를 돌려준다. */
    public org.domi.furnace.server.world.gen.structure.template.PlaceHook placeHook(org.domi.furnace.server.world.gen.structure.template.PlaceHook hook) {
        var old = placeHook;
        placeHook = hook;
        return old;
    }

    /** 지금 놓는 칸이 변형기를 거치는가 — 거치면 유체 예약·후처리 표시까지 {@link #setBlockEntity}·setBlock 이 한다. */
    public boolean transformsBlocks() { return placeHook != null && placeHook.transformsBlocks(); }

    /** 블록 엔티티가 있는 블록을 내용과 함께 놓는다(바닐라: setBlock 뒤 getBlockEntity 에 내용 — Paper placeCraftBlockEntity). */
    public void setBlockEntity(int x, int y, int z, int state, org.domi.furnace.server.net.io.nbt.NbtCompound nbt) {
        if (transformsBlocks()) {
            setTransformed(x, y, z, state, nbt);
            return;
        }
        setBlock(x, y, z, state);
        putGeneratedBlockEntity(x, y, z, nbt);
    }

    /** Paper TransformerGeneratorAccess.setCraftBlock: 변형 → 놓기 → 놓인 유체 예약 → 모양 검사 표시 → 블록 엔티티 내용. */
    private boolean setTransformed(int x, int y, int z, int state, org.domi.furnace.server.net.io.nbt.NbtCompound nbt) {
        var hook = placeHook(null);
        try {
            var to = hook.block(new org.domi.furnace.server.world.gen.structure.template.StructureTemplate.BlockInfo(x, y, z, state, nbt));
            if (!trySetBlock(x, y, z, to.state())) return false;
            scheduleFluidTickIfFluid(x, y, z, 0);
            if (org.domi.furnace.server.world.gen.structure.StructurePiece.shapeChecked(to.state())) markPosForPostprocessing(x, y, z);
            if (to.nbt() != null) {
                to.nbt().putInt("x", x); to.nbt().putInt("y", y); to.nbt().putInt("z", z);
                putGeneratedBlockEntity(x, y, z, to.nbt());
            }
            return true;
        } finally {
            placeHook(hook);
        }
    }

    /** 엔티티를 넣기 직전의 갈고리(없으면 받은 그대로). null 이면 넣지 않는다. */
    private org.domi.furnace.server.net.io.nbt.NbtCompound transformEntity(org.domi.furnace.server.net.io.nbt.NbtCompound nbt) {
        if (placeHook == null) return nbt;
        var hook = placeHook(null);
        try {
            return hook.entity(nbt);
        } finally {
            placeHook(hook);
        }
    }

    // ------------------------------------------------------------------ 구조물 몹(T-221)

    /** 템플릿이 놓은 사용자 블록 칸(표시까지 옮길 것) — 실제 레벨에 반영하는 격자와 청크 생성 view 가 받는다. */
    @FunctionalInterface
    public interface CustomBlockSink {
        /** state: 돌리지 않은 바탕 상태. row: CustomBlockEntry.write 꼴(고치지 않는다). */
        void put(int x, int y, int z, int state, org.domi.furnace.server.net.io.nbt.NbtCompound row);
    }

    private CustomBlockSink customBlocks;

    public void customBlocks(CustomBlockSink s) { this.customBlocks = s; }

    /** null 이면 이 배치는 표시를 옮기지 않는다(플러그인 레벨 통로). */
    public CustomBlockSink customBlocks() { return customBlocks; }

    private boolean generating;

    /** 청크 생성 view 인가(아니면 명령·플러그인이 실제 레벨에 놓는 것). */
    public boolean isGenerating() { return generating; }

    /** 청크 생성(장식·후처리) view 로 쓴다: 템플릿의 사용자 블록 표시를 생성 중인 청크에 바로 단다. */
    public FeatureWorldView generating() {
        generating = true;
        customBlocks = this::putGeneratedCustomBlock;
        return this;
    }

    private void putGeneratedCustomBlock(int x, int y, int z, int state, org.domi.furnace.server.net.io.nbt.NbtCompound row) {
        int nx = Math.floorDiv(x, 16), nz = Math.floorDiv(z, 16);
        ChunkColumn c = !inWorldY(y) ? null : gridCols == null ? (inCenterChunk(x, z) ? col : null) : inWriteRange(nx, nz) ? cell(nx, nz) : null;
        if (c == null) return;
        var entry = org.domi.furnace.server.block.CustomBlockEntry.read(row);
        if (entry == null) return;
        entry.cell().awaitingCopied(true);   // copied 걸개는 청크가 레벨에 붙은 뒤 region 스레드에서
        c.setBlock(x - nx * 16, y, z - nz * 16, state);
        c.putCustomBlock(x - nx * 16, y, z - nz * 16, entry);
    }

    /**
     * 생성 중 이웃 모양 갱신이 바꾸지 않을 칸인가: 이미 표시를 단 사용자 블록 칸(바탕 상태가 바뀌면 표시가 빠진다). 다른 블록으로 덮어쓰는 것은 막지 않는다.
     * 모양이 실제로 바뀔 때만 묻는다.
     */
    public boolean keepsShape(int x, int y, int z) {
        if (!generating || !inWorldY(y)) return false;
        int nx = Math.floorDiv(x, 16), nz = Math.floorDiv(z, 16);
        ChunkColumn c = gridCols == null ? (inCenterChunk(x, z) ? col : null) : inReadRange(nx, nz) ? cell(nx, nz) : null;
        return c != null && c.customBlockAt(x - nx * 16, y, z - nz * 16) != null;
    }

    /** 몹을 만들고 마무리할 world(배치 길마다 — 월드젠 장식·실제 레벨·플러그인 레벨). */
    private org.domi.furnace.server.world.gen.structure.StructureMobs.Env mobEnv;

    /** WorldGenLevel.getRandom() — 장식 중인 청크의 region 난수. 없으면(살아 있는 배치) null 이고 부른 쪽이 지형지물 난수를 쓴다. */
    private org.domi.furnace.server.world.gen.noise.NoiseRandom regionRandom;

    public void setRegionRandom(org.domi.furnace.server.world.gen.noise.NoiseRandom random) { this.regionRandom = random; }

    public org.domi.furnace.server.world.gen.noise.NoiseRandom regionRandom() { return regionRandom; }

    public void setMobEnv(org.domi.furnace.server.world.gen.structure.StructureMobs.Env env) { this.mobEnv = env; }

    public org.domi.furnace.server.world.gen.structure.StructureMobs.Env mobEnv() { return mobEnv; }

    private org.domi.furnace.server.world.gen.structure.StructureMobs.Env requireMobEnv() {
        if (mobEnv == null) throw new IllegalStateException("structure mobs need a placement world (setMobEnv) - this placement path does not set one");
        return placeHook == null ? mobEnv : org.domi.furnace.server.world.gen.structure.StructureMobs.transforming(mobEnv, this::transformEntity);
    }

    /**
     * 조각이 코드로 만드는 몹(바닐라 EntityType.create(world.getLevel()) → before → moveTo(x, y, z, 0, 0) → finalizeSpawn(STRUCTURE) →
     * addFreshEntityWithPassengers). reason 은 플러그인 스폰 이유(CraftBukkit 이름).
     */
    public void addStructureMob(String id, double x, double y, double z, java.util.function.Consumer<org.domi.furnace.server.entity.Mob> before, String reason) {
        org.domi.furnace.server.world.gen.structure.StructureMobs.spawn(requireMobEnv(), id, x, y, z, before, reason);
    }

    /** 여러 몹을 모두 만든 뒤 하나씩 마무리(저택 표시). after 는 몹마다 더한 뒤. */
    public void addStructureMobs(java.util.List<String> ids, double x, double y, double z,
                                 java.util.function.Consumer<org.domi.furnace.server.entity.Mob> before, String reason, Runnable after) {
        org.domi.furnace.server.world.gen.structure.StructureMobs.spawnGroup(requireMobEnv(), ids, x, y, z, before, reason, after);
    }

    /**
     * 템플릿 몹(바닐라 placeEntities, finalizeEntities): NBT 로 만들어 moveTo → finalizeSpawn(STRUCTURE) → addFreshEntityWithPassengers.
     * 서버가 만들 수 없는 종류면 거짓(월드젠·/place 는 NBT 를 그대로 남긴다; 플러그인 레벨 통로는 같은 결과를 낼 수 없어 오류).
     */
    public boolean addTemplateMob(org.domi.furnace.server.net.io.nbt.NbtCompound nbt, double x, double y, double z, float yRot, float xRot) {
        var env = requireMobEnv();
        if (org.domi.furnace.server.world.gen.structure.StructureMobs.spawnTemplate(env, nbt, x, y, z, yRot, xRot, true) != null) return true;
        if (sink != null) throw new UnsupportedOperationException("template mob " + nbt.tags().get("id") + " is not an entity the server can make");
        return false;
    }

    /** 완성된 엔티티 NBT(Pos 포함)를 그 위치의 청크에 남긴다(구조물 템플릿 엔티티). */
    public void addEntityNbt(org.domi.furnace.server.net.io.nbt.NbtCompound nbt, double x, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        int nx = Math.floorDiv(bx, 16), nz = Math.floorDiv(bz, 16);
        if (gridCols != null) {
            if (!inWriteRange(nx, nz) || cell(nx, nz) == null) return;
            cell(nx, nz).addGeneratedEntity(nbt);
        } else if (inCenterChunk(bx, bz)) {
            col.addGeneratedEntity(nbt);
        }
    }

    /** 바닐라 Feature.markAboveForPostProcessing: 위 두 칸을 공기를 만날 때까지 표시한다(받침이 바뀐 식물이 후처리에서 사라진다). */
    public void markAboveForPostProcessing(int x, int y, int z) {
        for (int up = y + 1; up <= y + 2; up++) {
            if (BlockAttrs.get().isAir(getBlock(x, up, z))) return;
            markPosForPostprocessing(x, up, z);
        }
    }

    /** 바닐라 level.getChunk(pos).markPosForPostprocessing(pos). */
    public void markPosForPostprocessing(int worldX, int worldY, int worldZ) {
        if (gridCols != null) {
            int nx = Math.floorDiv(worldX, 16);
            int nz = Math.floorDiv(worldZ, 16);
            if (!inWriteRange(nx, nz) || cell(nx, nz) == null) return;
            cell(nx, nz).markPosForPostprocessing(worldX - nx * 16, worldY, worldZ - nz * 16);
            return;
        }
        if (!inCenterChunk(worldX, worldZ)) return;
        col.markPosForPostprocessing(worldX - cx * 16, worldY, worldZ - cz * 16);
    }

    /**
     * 바닐라 level.scheduleTick(pos, fluid, delay) — 생성 중(WorldGenRegion)에는 그 칸 청크의 ProtoChunkTicks 에 지연 0 으로 남고
     * (ProtoChunkTicks.schedule 이 지연을 버린다) 청크가 레벨에 붙을 때 예약 틱이 된다. /place 같은 실제 월드 격자에서는 지연을 그대로 둔다.
     * fluidType = Fluids.T_*(0 이면 무시).
     */
    public void scheduleFluidTick(int worldX, int worldY, int worldZ, int fluidType, int delay) {
        if (fluidType == 0 || !inWorldY(worldY)) return;
        int d = live ? delay : 0;
        if (gridCols != null) {
            int nx = Math.floorDiv(worldX, 16);
            int nz = Math.floorDiv(worldZ, 16);
            if (!inWriteRange(nx, nz) || cell(nx, nz) == null) return;
            cell(nx, nz).scheduleGeneratedFluidTick(worldX - nx * 16, worldY, worldZ - nz * 16, fluidType, d);
            return;
        }
        if (!inCenterChunk(worldX, worldZ)) return;
        col.scheduleGeneratedFluidTick(worldX - cx * 16, worldY, worldZ - cz * 16, fluidType, d);
    }

    /** 바닐라 level.scheduleTick(pos, 그 칸의 블록, 1) — 생성 중에는 청크의 예약 틱으로 남고, 실제 월드 격자(/place·뼛가루)에서는 옮겨 심을 때 예약한다. */
    public boolean scheduleBlockTick(int worldX, int worldY, int worldZ) {
        ChunkColumn c = writable(worldX, worldZ);
        if (c == null || !inWorldY(worldY)) return false;
        c.scheduleGeneratedBlockTick(worldX & 15, worldY, worldZ & 15, c.getBlock(worldX & 15, worldY, worldZ & 15));
        return true;
    }

    /** 생성 중 updateShape 가 예약하는 블록 틱(나뭇잎·떨어지는 블록)과 유체 틱. 실제 월드에 심을 때는 그 레벨의 가장자리 갱신이 따로 예약한다. */
    public void scheduleShapeTicks(org.domi.furnace.server.world.block.BlockShapes shapes, int state, int neighbor, int worldX, int worldY, int worldZ) {
        if (!generating || gridCols == null || !inWorldY(worldY)) return;
        if (shapes.ticksFluidOnShape(state, neighbor)) scheduleFluidTickIfFluid(worldX, worldY, worldZ, 0);
        if (!shapes.ticksOnShape(state, neighbor)) return;
        int nx = Math.floorDiv(worldX, 16), nz = Math.floorDiv(worldZ, 16);
        // 예약은 쓰기 범위(±1) 밖 이웃에도 걸린다 — 범위 끝에 놓인 잎이 그 너머 잎을 건드린다
        if (inReadRange(nx, nz) && cell(nx, nz) != null) cell(nx, nz).scheduleGeneratedBlockTick(worldX - nx * 16, worldY, worldZ - nz * 16, state);
    }

    /** 그 칸 블록 상태의 유체 종류(Fluids.T_*, 없으면 0) — 바닐라 BlockState.getFluidState().getType(). */
    public static int fluidTypeOf(int state) { return FluidKinds.shared().of(state).fluidType(); }

    /** 바닐라 level.getFluidState(pos) 가 비어 있지 않으면 scheduleTick(pos, 그 유체, delay). */
    public void scheduleFluidTickIfFluid(int worldX, int worldY, int worldZ, int delay) {
        scheduleFluidTick(worldX, worldY, worldZ, fluidTypeOf(getBlock(worldX, worldY, worldZ)), delay);
    }

    /** putGeneratedBlockEntity로 남겨 둔 NBT 조회(없으면 null). */
    public org.domi.furnace.server.net.io.nbt.NbtCompound generatedBlockEntity(int worldX, int worldY, int worldZ) {
        if (gridCols != null) {
            int nx = Math.floorDiv(worldX, 16);
            int nz = Math.floorDiv(worldZ, 16);
            if (!inReadRange(nx, nz) || cell(nx, nz) == null) return null;
            return cell(nx, nz).generatedBlockEntity(worldX - nx * 16, worldY, worldZ - nz * 16);
        }
        if (!inCenterChunk(worldX, worldZ)) return null;
        return col.generatedBlockEntity(worldX - cx * 16, worldY, worldZ - cz * 16);
    }

    String debugCenter() { return cx + "," + cz; }

    public void setBlock(int worldX, int worldY, int worldZ, int stateId) {
        if (WATCH != null && WATCH[0] == worldX && WATCH[1] == worldY && WATCH[2] == worldZ) {
            StackTraceElement[] st = new Throwable().getStackTrace();
            System.out.println("FURNACE_WATCH set " + worldX + " " + worldY + " " + worldZ + " state=" + stateId + " viewCenter=" + cx + "," + cz
                + " origin=" + debugOrigin + " by " + (st.length > 1 ? st[1] : "?") + " <- " + (st.length > 2 ? st[2] : "?") + " <- " + (st.length > 3 ? st[3] : "?"));
        }
        if (placeHook != null && placeHook.transformsBlocks()) {
            setTransformed(worldX, worldY, worldZ, stateId, null);
            return;
        }
        if (gridCols != null) {
            setGridBlock(worldX, worldY, worldZ, stateId);
            return;
        }
        if (!inCenterChunk(worldX, worldZ) || !inWorldY(worldY)) return;
        debugSetBlockCalls++;
        col.setBlock(worldX - cx * 16, worldY, worldZ - cz * 16, stateId);
    }

    public int getSurfaceY(int worldX, int worldZ) {
        if (gridCols != null) return getGridSurfaceY(worldX, worldZ);
        if (!inCenterChunk(worldX, worldZ)) return minY - 1;
        return col.surfaceBlockY(worldX - cx * 16, worldZ - cz * 16);
    }

    /**
     * 생성 중 LevelReader.getRawBrightness(pos, 0) 이 밝은가(15). MushroomBlock.canSurvive 가 묻는다.
     * 바닐라 빛 엔진은 아직 빛을 안 채운 청크를, 둘레 3×3 가운데 하나라도 빛 자료가 생겼으면(= 이미 장식됐으면) 어디나 0,
     * 아니면 땅속까지 어디나 15 로 답한다. 그래서 열린 하늘 아래에도 버섯이 놓였다가 후처리에서 밝기로 걸러진다.
     * 하늘빛이 없는 차원은 늘 어둡다. 장식 차례를 모르는 독립 경로는 깎은 뒤의 땅 위를 밝다고 본다.
     */
    public boolean brightWhileGenerating(int worldX, int worldY, int worldZ) {
        if (!skyLight) return false;
        if (lightKnown == null) return getWorldSurfaceWgY(worldX, worldZ) < worldY;
        int dx = Math.floorDiv(worldX, 16) - cx + 1, dz = Math.floorDiv(worldZ, 16) - cz + 1;
        return dx < 0 || dx > 2 || dz < 0 || dz > 2 || !lightKnown[dz * 3 + dx];
    }

    private boolean[] lightKnown;

    /** 쓰는 범위(3×3 청크, dz·dx 차례)마다 둘레에 이미 장식된 청크가 있는가. */
    public void lightKnown(boolean[] v) { lightKnown = v; }

    private boolean skyLight = true;

    /** 하늘빛이 있는 차원인가(DimensionType.hasSkyLight). 기본 참. */
    public void skyLight(boolean v) { skyLight = v; }

    public boolean skyLight() { return skyLight; }

    /** WORLD_SURFACE_WG 전용 — carve 완료 이후 값이 얼어붙는다(getSurfaceY의 MOTION_BLOCKING류와 대응). */
    public int getWorldSurfaceWgY(int worldX, int worldZ) {
        if (gridCols != null) return getGridWorldSurfaceWgY(worldX, worldZ);
        if (!inCenterChunk(worldX, worldZ)) return minY - 1;
        return col.worldSurfaceWgBlockY(worldX - cx * 16, worldZ - cz * 16);
    }

    /** MOTION_BLOCKING(blocksMotion || 유체) 라이브 최상단 블록 y. 없으면 MIN_Y-1. */
    public int getMotionBlockingY(int worldX, int worldZ) {
        if (gridCols != null) {
            int nx = Math.floorDiv(worldX, 16);
            int nz = Math.floorDiv(worldZ, 16);
            if (!inReadRange(nx, nz)) return minY - 1;
            ChunkColumn neighbor = heightCell(nx, nz);
            if (neighbor == null) return minY - 1;
            return neighbor.motionBlockingBlockY(worldX - nx * 16, worldZ - nz * 16);
        }
        if (!inCenterChunk(worldX, worldZ)) return minY - 1;
        return col.motionBlockingBlockY(worldX - cx * 16, worldZ - cz * 16);
    }

    /** MOTION_BLOCKING_NO_LEAVES 라이브 최상단 블록 y. 없으면 MIN_Y-1. */
    public int getMotionBlockingNoLeavesY(int worldX, int worldZ) {
        if (gridCols != null) {
            int nx = Math.floorDiv(worldX, 16);
            int nz = Math.floorDiv(worldZ, 16);
            ChunkColumn neighbor = inReadRange(nx, nz) ? heightCell(nx, nz) : null;
            if (neighbor == null) return minY - 1;
            return neighbor.motionBlockingNoLeavesBlockY(worldX - nx * 16, worldZ - nz * 16);
        }
        if (!inCenterChunk(worldX, worldZ)) return minY - 1;
        return col.motionBlockingNoLeavesBlockY(worldX - cx * 16, worldZ - cz * 16);
    }

    public int getOceanFloorY(int worldX, int worldZ) {
        if (gridCols != null) return getGridOceanFloorY(worldX, worldZ);
        if (!inCenterChunk(worldX, worldZ)) return minY - 1;
        return col.oceanFloorBlockY(worldX - cx * 16, worldZ - cz * 16);
    }

    public int getWgOceanFloorHeight(int worldX, int worldZ) {
        if (gridCols != null) return getGridWgOceanFloorHeight(worldX, worldZ);
        if (!inCenterChunk(worldX, worldZ)) return minY;
        return col.wgOceanFloorHeight(worldX - cx * 16, worldZ - cz * 16);
    }

    /** 플러그인 장식 영역의 바이옴 바꾸기: 그 칸이 든 4×4×4 바이옴 칸을 이 view 가 읽는 배열과 청크 섹션에 함께 적는다. 쓰기 범위 밖이면 false. */
    public boolean setBiome(int worldX, int worldY, int worldZ, int biomeId) {
        int nx = Math.floorDiv(worldX, 16), nz = Math.floorDiv(worldZ, 16);
        ChunkColumn c;
        int[] ids;
        if (gridCols != null) {
            if (!inWriteRange(nx, nz) || cell(nx, nz) == null) return false;
            c = cell(nx, nz);
            ids = biomeIdsGrid[gridIndex(nx, nz)];
        } else {
            if (!inCenterChunk(worldX, worldZ)) return false;
            c = col;
            ids = biomeIds;
        }
        int qy = clampQuartY(Math.floorDiv(worldY - minY, 4)), qx = (worldX - nx * 16) >> 2, qz = (worldZ - nz * 16) >> 2;
        c.setBiome(qx, qy, qz, biomeId);
        if (ids != null) ids[(qy * 4 + qz) * 4 + qx] = biomeId;
        return true;
    }

    /** 그 칸이 쓰기 범위 안이면 그 청크(아니면 null). */
    private ChunkColumn writable(int worldX, int worldZ) {
        int nx = Math.floorDiv(worldX, 16), nz = Math.floorDiv(worldZ, 16);
        if (gridCols == null) return inCenterChunk(worldX, worldZ) ? col : null;
        return inWriteRange(nx, nz) ? cell(nx, nz) : null;
    }

    /** 쓰기 범위 청크에 담긴 생성 엔티티를 꺼낸다. */
    public java.util.List<org.domi.furnace.server.net.io.nbt.NbtCompound> takeGeneratedEntities() {
        java.util.List<org.domi.furnace.server.net.io.nbt.NbtCompound> out = new java.util.ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                ChunkColumn c = writable((cx + dx) << 4, (cz + dz) << 4);
                if (c == null) continue;
                out.addAll(c.generatedEntities());
                c.clearGeneratedEntities();
            }
        }
        return out;
    }

    /** 이 view 가 가진 청크의 사본 위에 놓아 보는 view(원본은 바뀌지 않는다). 쓴 칸은 writes 에 쌓인다. */
    public FeatureWorldView dryRun(long worldSeed, java.util.List<long[]> writes) {
        int radius = Math.max(1, gridReadRadius);
        int size = 2 * radius + 1;
        ChunkColumn[] copy = new ChunkColumn[size * size];
        int[][] ids = new int[size * size][];
        java.util.function.IntConsumer fill = i -> {
            if (copy[i] != null) return;
            int nx = cx + (i % size) - radius, nz = cz + (i / size) - radius;
            if (!hasCell(nx, nz)) return;
            ChunkColumn from = gridCols == null ? col : cell(nx, nz);
            if (from == null) return;
            copy[i] = from.copy();
            int[] b = gridCols == null ? biomeIds : biomeIdsGrid[gridIndex(nx, nz)];
            ids[i] = b == null ? null : b.clone();
        };
        fill.accept(radius * size + radius);
        return lazyLiveGrid(copy, ids, cx, cz, radius, worldSeed, fill, writes, new java.util.ArrayList<>());
    }

    public int getBiomeId(int worldX, int worldY, int worldZ) {
        if (gridCols != null) return getGridBiomeId(worldX, worldY, worldZ);
        int qx = (worldX - cx * 16) >> 2;
        int qz = (worldZ - cz * 16) >> 2;
        // vanilla ChunkAccess.getNoiseBiome — 월드 높이 밖 quart Y는 [min,max]로 clamp해 최상/최하단
        // quart의 biome을 돌려준다(0 반환이 아님). ore_emerald(트라페조이드 상한 y=480)처럼 월드 밖 후보의
        // biome 게이트 판정이 vanilla와 일치해야 한다(mega-tree-placers task에서 수정).
        int qy = clampQuartY(Math.floorDiv(worldY - minY, 4));
        if (qx < 0 || qx >= 4 || qz < 0 || qz >= 4) {
            return 0;
        }
        return biomeIds[(qy * 4 + qz) * 4 + qx];
    }

    private int clampQuartY(int qy) {
        if (qy < 0) return 0;
        return Math.min(qy, ((maxY - minY + 1) / 4 - 1));
    }

    /**
     * vanilla BiomeManager.getBiome(pos) 미러 — 단순 quart 조회(getBiomeId)가 아니라, 8개 인접 quart를
     * 결정론적 "biome zoom" 지터(fiddledDistance, SurfaceSystem.biomeManagerQuart와 동일 알고리즘)로 블렌딩한
     * 결과다. 실제 vanilla의 BiomeFilter(placement modifier "biome")·FreezeTopLayer 등 게임플레이 biome
     * 질의는 전부 이 블렌딩된 값을 쓴다 — 청크에 저장되는 raw quart biome과는 다른 값일 수 있다(biome 경계
     * 근처에서 특히 그렇다). tree-overlap-residual task round4에서 확정: origin(4,4)의 birch_tall이
     * old_growth_birch_forest/forest 경계 근처 후보에서 raw quart(old_growth_birch_forest, birch_tall
     * 서식지)와 블렌딩 결과(forest, 서식지 아님)가 달라 vanilla가 스킵하는데 Furnace(raw 조회)는 통과시켜
     * RNG 소비 순서가 어긋났었다.
     */
    public int getBlendedBiomeId(int worldX, int worldY, int worldZ) {
        int x = worldX - 2;
        int y = worldY - 2;
        int z = worldZ - 2;
        int qx = x >> 2;
        int qy = y >> 2;
        int qz = z >> 2;
        double fx = (x & 3) / 4.0;
        double fy = (y & 3) / 4.0;
        double fz = (z & 3) / 4.0;
        int bestQx = qx;
        int bestQy = qy;
        int bestQz = qz;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (int i = 0; i < 8; i++) {
            boolean useX0 = (i & 4) == 0;
            boolean useY0 = (i & 2) == 0;
            boolean useZ0 = (i & 1) == 0;
            int cqx = useX0 ? qx : qx + 1;
            int cqy = useY0 ? qy : qy + 1;
            int cqz = useZ0 ? qz : qz + 1;
            double dx = useX0 ? fx : fx - 1.0;
            double dy = useY0 ? fy : fy - 1.0;
            double dz = useZ0 ? fz : fz - 1.0;
            double distance = fiddledDistance(biomeZoomSeed, cqx, cqy, cqz, dx, dy, dz);
            if (bestDistance > distance) {
                bestDistance = distance;
                bestQx = cqx;
                bestQy = cqy;
                bestQz = cqz;
            }
        }
        // bestQy는 절대 quart 좌표(world y >> 2)이므로 world block y = bestQy*4. 이전의 "+ MIN_Y"는
        // 64블록 아래의 quart를 읽는 오프셋 버그 — 지표 위 조회는 대개 같은 biome 기둥이라 티가 안 났지만,
        // 아래에 동굴 biome(deep_dark·dripstone_caves 등)이 있는 지역에서는 biome 게이트가 어긋나
        // ore_infested/ore_emerald 등의 후보가 잘못 기각됐다(mega-tree-placers task에서 수정).
        int rx = bestQx * 4;
        int rz = bestQz * 4;
        int ry = bestQy * 4;
        return getBiomeId(rx, ry, rz);
    }

    private static double fiddledDistance(long seed, int x, int y, int z, double dx, double dy, double dz) {
        long mixed = lcgNext(seed, x);
        mixed = lcgNext(mixed, y);
        mixed = lcgNext(mixed, z);
        mixed = lcgNext(mixed, x);
        mixed = lcgNext(mixed, y);
        mixed = lcgNext(mixed, z);
        double xFiddle = fiddle(mixed);
        mixed = lcgNext(mixed, seed);
        double yFiddle = fiddle(mixed);
        mixed = lcgNext(mixed, seed);
        double zFiddle = fiddle(mixed);
        return (dz + zFiddle) * (dz + zFiddle) + (dy + yFiddle) * (dy + yFiddle) + (dx + xFiddle) * (dx + xFiddle);
    }

    private static long lcgNext(long seed, long salt) {
        seed *= seed * 6364136223846793005L + 1442695040888963407L;
        return seed + salt;
    }

    private static double fiddle(long seed) {
        double d = Math.floorMod(seed >> 24, 1024) / 1024.0;
        return (d - 0.5) * 0.9;
    }

    // SurfaceSystem.obfuscateSeed와 동일 알고리즘(리틀엔디안 바이트 순서) — vanilla
    // Hashing.sha256().hashLong(seed).asLong()의 실제 바이트 순서와 일치시킨 것을 그대로 재사용한다.
    private static long obfuscateSeed(long seed) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] input = new byte[Long.BYTES];
            for (int i = 0; i < Long.BYTES; i++) {
                input[i] = (byte) (seed >>> (i * 8));
            }
            byte[] hash = digest.digest(input);
            long result = 0L;
            for (int i = 0; i < Long.BYTES; i++) {
                result |= (hash[i] & 0xFFL) << (i * 8);
            }
            return result;
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    /** 차원 최저 블록 y(WorldGenLevel.getMinBuildHeight). */
    public int minY() { return minY; }

    /** 차원 최고 블록 y(포함, getMaxBuildHeight-1). */
    public int maxY() { return maxY; }

    public long worldSeed() {
        return worldSeed;
    }

    public void resetDebugSetBlockCalls() {
        debugSetBlockCalls = 0;
    }

    public int debugSetBlockCalls() {
        return debugSetBlockCalls;
    }

    private boolean inCenterChunk(int worldX, int worldZ) {
        int minX = cx * 16;
        int minZ = cz * 16;
        return worldX >= minX && worldX < minX + 16 && worldZ >= minZ && worldZ < minZ + 16;
    }

    private int getGridBlock(int worldX, int worldY, int worldZ) {
        int nx = Math.floorDiv(worldX, 16);
        int nz = Math.floorDiv(worldZ, 16);
        if (!inReadRange(nx, nz) || !inWorldY(worldY)) return ChunkSection.AIR;
        ChunkColumn neighbor = cell(nx, nz);
        if (neighbor == null) return ChunkSection.AIR;
        return neighbor.getBlock(worldX - nx * 16, worldY, worldZ - nz * 16);
    }

    private void setGridBlock(int worldX, int worldY, int worldZ, int stateId) {
        int nx = Math.floorDiv(worldX, 16);
        int nz = Math.floorDiv(worldZ, 16);
        if (writeCenterOnly && (nx != cx || nz != cz)) return;
        if (!inWriteRange(nx, nz) || !inWorldY(worldY)) return;
        ChunkColumn neighbor = cell(nx, nz);
        if (neighbor == null) return;
        // 통로 모드(T-211): 그 레벨이 거절하면(Paper 나무 기록의 부술 수 없는 블록 등) 사본에도 쓰지 않는다 — 다음 읽기가 거절을 그대로 본다
        if (sink != null && !sinkSetBlock(worldX, worldY, worldZ, stateId)) return;
        debugSetBlockCalls++;
        neighbor.setBlock(worldX - nx * 16, worldY, worldZ - nz * 16, stateId);
        // 바닐라 WorldGenRegion.setBlock: hasPostProcess 인 상태(마그마·버섯)는 후처리 표시. 1.21.5+ 는 flags 16(UPDATE_KNOWN_SHAPE) 쓰기를 빼므로
        // 나무 장식이 쓰러진 통나무에 붙인 버섯은 빛이 밝아도 뽑히지 않는다
        if (generating && !knownShapeWrite && (stateId == StateIds.MAGMA_BLOCK || stateId == StateIds.BROWN_MUSHROOM || stateId == StateIds.RED_MUSHROOM)) {
            neighbor.markPosForPostprocessing(worldX - nx * 16, worldY, worldZ - nz * 16);
        }
        if (writeLog != null) writeLog.add(new long[]{worldX, worldY, worldZ, liveWriteFlags});
    }

    private int getGridSurfaceY(int worldX, int worldZ) {
        int nx = Math.floorDiv(worldX, 16);
        int nz = Math.floorDiv(worldZ, 16);
        if (!inReadRange(nx, nz)) return minY - 1;
        ChunkColumn neighbor = heightCell(nx, nz);
        if (neighbor == null) return minY - 1;
        return neighbor.surfaceBlockY(worldX - nx * 16, worldZ - nz * 16);
    }

    private int getGridWorldSurfaceWgY(int worldX, int worldZ) {
        int nx = Math.floorDiv(worldX, 16);
        int nz = Math.floorDiv(worldZ, 16);
        if (!inReadRange(nx, nz)) return minY - 1;
        ChunkColumn neighbor = heightCell(nx, nz);
        if (neighbor == null) return minY - 1;
        return neighbor.worldSurfaceWgBlockY(worldX - nx * 16, worldZ - nz * 16);
    }

    private int getGridOceanFloorY(int worldX, int worldZ) {
        int nx = Math.floorDiv(worldX, 16);
        int nz = Math.floorDiv(worldZ, 16);
        if (!inReadRange(nx, nz)) return minY - 1;
        ChunkColumn neighbor = heightCell(nx, nz);
        if (neighbor == null) return minY - 1;
        return neighbor.oceanFloorBlockY(worldX - nx * 16, worldZ - nz * 16);
    }

    private int getGridWgOceanFloorHeight(int worldX, int worldZ) {
        int nx = Math.floorDiv(worldX, 16);
        int nz = Math.floorDiv(worldZ, 16);
        if (!inReadRange(nx, nz)) return minY;
        ChunkColumn neighbor = heightCell(nx, nz);
        if (neighbor == null) return minY;
        return neighbor.wgOceanFloorHeight(worldX - nx * 16, worldZ - nz * 16);
    }

    private int getGridBiomeId(int worldX, int worldY, int worldZ) {
        int qy = clampQuartY(Math.floorDiv(worldY - minY, 4));
        int nx = Math.floorDiv(worldX, 16);
        int nz = Math.floorDiv(worldZ, 16);
        if (!inReadRange(nx, nz)) return 0;
        if (lazyFill != null && gridCols[gridIndex(nx, nz)] == null) lazyFill.accept(gridIndex(nx, nz));
        int[] neighborBiomeIds = biomeIdsGrid[gridIndex(nx, nz)];
        if (neighborBiomeIds == null) return 0;
        int qx = (worldX - nx * 16) >> 2;
        int qz = (worldZ - nz * 16) >> 2;
        return neighborBiomeIds[(qy * 4 + qz) * 4 + qx];
    }

    // 읽기(makeLimb의 isFree 등) — 파이프라인 grid center 기준 ±gridReadRadius. oracle의
    // OracleWorldGenLevel.getChunk(radius=grid 전체)와 동일한 범위여야 fancy oak 분기(dry-run) 판정이 일치한다.
    private boolean inReadRange(int chunkX, int chunkZ) {
        boolean in = Math.abs(chunkX - gridCenterX) <= gridReadRadius && Math.abs(chunkZ - gridCenterZ) <= gridReadRadius;
        if (!in && live) missingAccess++;
        return in;
    }

    // 쓰기 — oracle의 OracleWorldGenLevel.setBlock(writeRadius=1 고정)과 동일하게 origin(cx,cz) ±1로 제한.
    private boolean inWriteRange(int chunkX, int chunkZ) {
        boolean in = Math.abs(chunkX - cx) <= writeRadius && Math.abs(chunkZ - cz) <= writeRadius;
        if (!in && live) missingAccess++;
        return in;
    }

    /** 이 view 가 그 청크를 읽을 수 있는가(격자 안이고 칸이 있다 — 단일 청크 view 는 중심만). 세지 않는다(월드젠 훅 영역용). */
    public boolean hasCell(int chunkX, int chunkZ) {
        if (gridCols == null) return col != null && chunkX == cx && chunkZ == cz;
        if (Math.abs(chunkX - gridCenterX) > gridReadRadius || Math.abs(chunkZ - gridCenterZ) > gridReadRadius) return false;
        return lazyFill != null || gridCols[gridIndex(chunkX, chunkZ)] != null;
    }

    /** 격자 칸의 청크(없으면 null). /place 라이브 격자에서는 없는 칸에 닿은 횟수를 센다. */
    private ChunkColumn cell(int chunkX, int chunkZ) {
        int idx = gridIndex(chunkX, chunkZ);
        if (lazyFill != null && gridCols[idx] == null) lazyFill.accept(idx);
        ChunkColumn c = gridCols[idx];
        if (c == null && live) missingAccess++;
        return c;
    }

    // 블록 쪽(묘목·뼛가루) 라이브 격자: 칸 청크를 처음 닿을 때 복사하고(idx → gridCols/biomeIdsGrid 채움), 쓴 칸을 순서대로 남긴다.
    private java.util.function.IntConsumer lazyFill;
    private java.util.List<long[]> writeLog;
    /** 라이브 반영 때 이 쓰기에 쓸 setBlock flag(Feature.setBlock 기본 3, TreeFeature 는 19). */
    private int liveWriteFlags = 3;
    /** TreeFeature 가장자리 모양 갱신(StructureTemplate.updateShapeAtEdge)을 실제 월드에서 하도록 남긴 면들: {x,y,z,dx,dy,dz}. */
    private java.util.List<int[]> edgeLog;

    public void setLiveWriteFlags(int flags) { liveWriteFlags = flags; }

    /** 블록 레벨 라이브 격자면 가장자리 면을 남긴다(사본 안에서 근사하지 않고 반영 뒤 실제 updateShape 를 부른다). */
    public boolean recordsLiveEdges() { return edgeLog != null; }

    public void recordLiveEdge(int x, int y, int z, int dx, int dy, int dz) { edgeLog.add(new int[]{x, y, z, dx, dy, dz}); }

    /** 블록 레벨용 라이브 격자: 중심 칸만 미리 채우고 나머지는 lazyFill 이 처음 닿을 때 채운다. 쓴 칸은 writeLog 에 쌓인다. */
    public static FeatureWorldView lazyLiveGrid(ChunkColumn[] grid, int[][] biomeIdsGrid, int centerX, int centerZ, int radius, long worldSeed,
            java.util.function.IntConsumer lazyFill, java.util.List<long[]> writeLog, java.util.List<int[]> edgeLog) {
        FeatureWorldView v = liveGrid(grid, biomeIdsGrid, centerX, centerZ, radius, worldSeed);
        v.lazyFill = lazyFill;
        v.writeLog = writeLog;
        v.edgeLog = edgeLog;
        return v;
    }

    // ------------------------------------------------------------------ 통로 모드(T-211)

    /**
     * 플러그인 레벨을 통한 배치(Paper {@code ConfiguredFeature#place(WorldGenLevel, …)}): 쓰기마다 그 레벨에 먼저 넘기고, 블록 엔티티는 그 레벨이 돌려주는
     * 것을 본다. 블록 상태 읽기는 사본(월드 + 받아들인 쓰기), 하이트맵은 실제 청크(Paper 의 populator 는 하이트맵을 감싼 레벨에서 읽고 나무 기록은
     * 하이트맵을 바꾸지 않는다).
     */
    public interface WriteSink {
        /** 그 레벨의 setBlock(pos, state, flags). 거짓이면 쓰지 않은 것이다. */
        boolean setBlock(int x, int y, int z, int state, int flags);

        /** 그 레벨의 getBlockEntity(pos) 종류 id(예: minecraft:chest), 없으면 null. */
        String blockEntityType(int x, int y, int z);

        /** 그 레벨의 setBlock(pos, state, flags, maxUpdateDepth) — 인자 4개 판(구조물 조각). */
        default boolean setBlock(int x, int y, int z, int state, int flags, int maxUpdateDepth) {
            throw new UnsupportedOperationException("setBlock(pos, state, flags, maxUpdateDepth)");
        }

        /** 그 레벨의 getSeed()(throughGetLevel 이면 getLevel().getSeed()). */
        default long levelSeed(boolean throughGetLevel) { throw new UnsupportedOperationException("getSeed"); }

        /** 엔티티를 만들 때의 그 레벨 getLevel() — 던지면 그대로. */
        default void entityLevel() { throw new UnsupportedOperationException("getLevel"); }

        /** 그 레벨의 addFreshEntity(종류 id 의 새 엔티티). */
        default void addEntity(String id, double x, double y, double z) { throw new UnsupportedOperationException("addFreshEntity"); }

        /** 그 레벨의 blockUpdated(pos, block). */
        default void blockUpdated(int x, int y, int z, int state) { throw new UnsupportedOperationException("blockUpdated"); }

        /** 그 레벨의 getCurrentDifficultyAt(pos): {난이도 번호, 실효 난이도}(구조물 몹 — T-221). */
        default float[] currentDifficultyAt(int x, int y, int z) { throw new UnsupportedOperationException("getCurrentDifficultyAt"); }

        /** 그 레벨의 getMoonBrightness(). */
        default float moonBrightness() { throw new UnsupportedOperationException("getMoonBrightness"); }

        /** 그 레벨의 getBiome(pos) 바이옴 id. */
        default String biomeAt(int x, int y, int z) { throw new UnsupportedOperationException("getBiome"); }

        /** 그 레벨의 getEntitiesOfClass(Chicken.class, box, 아무도 안 탄 것)이 무엇이라도 돌려주는가. */
        default boolean chickensToRide(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
            throw new UnsupportedOperationException("getEntitiesOfClass");
        }
    }

    /** 가장자리 모양 갱신(StructureTemplate.updateShapeAtEdge 의 한 면)을 그 자리에서 실제 블록 동작으로 하는 쪽(통로 모드). */
    public interface EdgeUpdater {
        /** 나무 feature: updateShapeAtEdge(level, 3, …) — 쓰기 flag 2. */
        default void update(int x, int y, int z, int dx, int dy, int dz) { update(x, y, z, dx, dy, dz, 2); }

        /** 한 면, 쓰기는 writeFlags. */
        void update(int x, int y, int z, int dx, int dy, int dz, int writeFlags);

        /** 바닐라 Block.updateFromNeighbourShapes(state, level, pos) — 실제 블록 동작으로. */
        int neighbourShapes(int state, int x, int y, int z);
    }

    private WriteSink sink;
    /** 통로 모드의 실제 청크(사본 전) — 하이트맵을 여기서 읽는다. lazyFill 이 사본과 함께 채운다. */
    private ChunkColumn[] originCols;
    private EdgeUpdater edgeUpdater;

    /** 통로 모드로 바꾼다(lazyLiveGrid 직후, 배치 전). */
    public void useSink(WriteSink sink, ChunkColumn[] originCols, EdgeUpdater edgeUpdater) {
        this.sink = java.util.Objects.requireNonNull(sink, "sink");
        this.originCols = java.util.Objects.requireNonNull(originCols, "originCols");
        this.edgeUpdater = edgeUpdater;
    }

    public EdgeUpdater edgeUpdater() { return edgeUpdater; }

    /**
     * 통로 모드인가(플러그인 레벨을 통한 배치). 통로 모드 분기는 이 클래스와 템플릿 배치 엔진({@code TemplatePlacer}·{@code ShapeUpdater})에만 둔다 —
     * 그 밖의 월드젠 코드는 아래 뜻 이름 메서드를 부른다({@code AdapterBoundaryStaticTest.sinkModeStaysInPlacementEngine}).
     */
    public boolean sinkMode() { return sink != null; }

    /**
     * 바닐라·Paper 가 {@code level.getBlockEntity(pos)} 를 보고 내용(전리품 표·시드)을 넣는 자리: 통로 모드면 그 레벨의 블록 엔티티를 따르고(없거나 다른 종류면
     * 건너뛴다, 있으면 바꿀 수 없어 {@link UnsupportedOperationException} — {@link #blockEntityPresent}) 참을 돌려준다 — 부른 쪽은 사본에 쓰지 않는다.
     * 통로가 아니면 거짓(부른 쪽이 사본에 블록 엔티티를 쓴다).
     */
    public boolean pluginLevelOwnsBlockEntity(int worldX, int worldY, int worldZ, java.util.Set<String> types) {
        if (sink == null) return false;
        blockEntityPresent(worldX, worldY, worldZ, types);
        return true;
    }

    /** 통로 모드면 이제부터 쓰기 flag 를 flags 로 하고 옛 값을 돌려준다(통로가 아니면 바꾸지 않는다). 끝나면 {@link #setLiveWriteFlags}(돌려받은 값). */
    public int pluginLevelWriteFlags(int flags) {
        int saved = liveWriteFlags;
        if (sink != null) liveWriteFlags = flags;
        return saved;
    }

    /** 바닐라가 레벨의 setBlock 을 거치지 않고 섹션에 바로 쓰는 feature(what) 자리: 통로 모드면 흉내 내지 않고 {@link UnsupportedOperationException}. */
    public void requireDirectSectionWrites(String what) {
        if (sink != null) throw new UnsupportedOperationException(what);
    }

    // ------------------------------------------------------------------ 구조물 통로(T-211 2단계)

    /**
     * 통로 쓰기의 인자 수: 음수면 레벨의 {@code setBlock(pos, state, flags)}(3개), 아니면 {@code setBlock(pos, state, flags, 이 깊이)}(4개).
     * Paper 구조물 조각은 레벨을 {@code TransformerGeneratorAccess} 로 감싸 모든 쓰기가 4개(512)로 가고, 템플릿 본문·afterPlace 는 감싸지 않은 레벨에 3개로 간다.
     */
    private int sinkDepth = -1;

    /** 지금 쓰기의 flags 에 UPDATE_KNOWN_SHAPE(16)가 있는가. */
    private boolean knownShapeWrite;

    /** 통로 모드에서 이 쓰기만 flags 로(바닐라가 그 자리에서 다른 flag 를 주는 쓰기 — 직소 final_state·이글루 표시 3). 통로가 아니면 flags 16 만 본다. */
    public void setBlock(int worldX, int worldY, int worldZ, int stateId, int flags) {
        int saved = liveWriteFlags;
        boolean savedKnown = knownShapeWrite;
        if (sink != null) liveWriteFlags = flags;
        knownShapeWrite = (flags & 16) != 0;
        try {
            setBlock(worldX, worldY, worldZ, stateId);
        } finally {
            liveWriteFlags = saved;
            knownShapeWrite = savedKnown;
        }
    }

    /** 바꾸고 옛 값을 돌려준다. */
    public int setSinkDepth(int depth) {
        int old = sinkDepth;
        sinkDepth = depth;
        return old;
    }

    private boolean sinkSetBlock(int x, int y, int z, int state) {
        return sinkDepth < 0 ? sink.setBlock(x, y, z, state, liveWriteFlags) : sink.setBlock(x, y, z, state, liveWriteFlags, sinkDepth);
    }

    /** 플러그인이 부른 배치(통로 또는 서버 레벨에 바로)인가 — 몹 finalizeSpawn 자리를 정직하게 막는다. */
    private boolean pluginPlacement;

    public void setPluginPlacement(boolean on) { pluginPlacement = on; }

    public boolean pluginPlacement() { return pluginPlacement; }

    /** 그 칸의 블록 엔티티 내용을 바꿔야 하는 자리(통로 모드): 그 레벨에 블록 엔티티가 있으면 {@link UnsupportedOperationException}. 통로가 없으면 아무것도 안 한다. */
    public void requireNoBlockEntity(int worldX, int worldY, int worldZ) {
        if (sink == null) return;
        String type = sink.blockEntityType(worldX, worldY, worldZ);
        if (type != null) {
            throw new UnsupportedOperationException("the level has a " + type + " block entity at " + worldX + ", " + worldY + ", " + worldZ
                    + " that this structure would change - changing a block entity of a plugin level is not supported yet");
        }
    }

    /** 통로 모드의 그 칸 블록 엔티티 종류(없으면 null). 통로가 없으면 null. */
    public String sinkBlockEntityType(int worldX, int worldY, int worldZ) {
        return sink == null ? null : sink.blockEntityType(worldX, worldY, worldZ);
    }

    /** 다음 엔티티 자리의 getLevel() 을 미리 부른다(바닐라가 엔티티를 만든 뒤 난수를 뽑는 자리 — 폐광 상자 광산수레). */
    public void prepareEntity() {
        if (!pluginPlacement || sink == null) return;
        sink.entityLevel();
        entityLevelAsked = true;
    }

    private boolean entityLevelAsked;

    /** 플러그인 배치의 몹이 아닌 엔티티 자리(바닐라 차례): getLevel → addFreshEntity. */
    private void pluginEntity(String id, double x, double y, double z) {
        if (sink != null && !entityLevelAsked) sink.entityLevel();
        entityLevelAsked = false;
        if (sink != null) sink.addEntity(id, x, y, z);
    }

    /**
     * 완성된 엔티티 NBT(Pos 포함)를 넣는다(바닐라 world.addFreshEntity): 갈고리를 거치고, 플러그인 배치면 {@link #pluginEntity}, 통로 모드가 아니면 그 청크에 남긴다.
     */
    public void addTemplateEntity(org.domi.furnace.server.net.io.nbt.NbtCompound nbt, String id, double x, double y, double z) {
        org.domi.furnace.server.net.io.nbt.NbtCompound to = transformEntity(nbt);
        if (to == null) return;
        if (pluginPlacement) {
            pluginEntity(id, x, y, z);
            if (sink != null) return;   // 통로가 받았다 — 사본에 남기지 않는다
        }
        addEntityNbt(to, x, z);
    }

    /**
     * 바닐라 {@code world.getSeed()}(throughGetLevel 이면 {@code world.getLevel().getSeed()}) 자리: 통로가 있으면 그 레벨에 묻고, 월드 시드와 다르면
     * {@link UnsupportedOperationException}(서버 구조물 코드는 월드 시드로 짜여 있다). 월드 시드를 돌려준다.
     */
    public long levelSeed(boolean throughGetLevel, long worldSeed) {
        if (sink == null) return worldSeed;
        long s = sink.levelSeed(throughGetLevel);
        if (s != worldSeed) throw new UnsupportedOperationException("the plugin level has seed " + s + ", not the world seed");
        return worldSeed;
    }

    /** 바닐라 {@code world.blockUpdated(pos, block)}(템플릿 모양 갱신 뒤) — 통로 모드면 그 레벨에 넘긴다. */
    public void blockUpdated(int worldX, int worldY, int worldZ) {
        if (sink != null) sink.blockUpdated(worldX, worldY, worldZ, getBlock(worldX, worldY, worldZ));
    }

    /** 지금 쓰기에 실리는 flag(통로·라이브 반영). */
    public int liveWriteFlags() { return liveWriteFlags; }

    /**
     * 바닐라 {@code level.getBlockEntity(pos) instanceof …}(벌집 장식·보너스 상자·던전) 자리: 그 칸에 types 중 한 종류의 블록 엔티티가 있는가.
     * 통로가 없으면 늘 참이다(월드젠·{@code /place}·묘목은 블록을 놓을 때 블록 엔티티가 생긴다). 통로 모드는 그 레벨이 돌려주는 것을 본다 — 없거나 다른
     * 종류면 거짓(바닐라처럼 그 단계를 건너뛰고 난수도 쓰지 않는다). 있으면 그 블록 엔티티의 내용을 바꿔야 하는데 플러그인 레벨의 블록 엔티티를 고치는
     * 길이 아직 없어 {@link UnsupportedOperationException}.
     */
    public boolean blockEntityPresent(int worldX, int worldY, int worldZ, java.util.Set<String> types) {
        if (sink == null) return true;
        String type = sink.blockEntityType(worldX, worldY, worldZ);
        if (type == null || !types.contains(type)) return false;
        throw new UnsupportedOperationException("the level already has a " + type + " block entity at " + worldX + ", " + worldY + ", " + worldZ
                + " that this feature would change - changing a block entity of a plugin level is not supported yet");
    }

    /** 하이트맵을 읽을 청크: 통로 모드는 실제 청크, 아니면 사본. */
    private ChunkColumn heightCell(int chunkX, int chunkZ) {
        ChunkColumn c = cell(chunkX, chunkZ);
        if (originCols == null || c == null) return c;
        return originCols[gridIndex(chunkX, chunkZ)];
    }

    /** /place 라이브 격자: 범위 밖·로드 안 된 청크를 읽거나 쓴 횟수(0 이 아니면 결과를 믿을 수 없다). */
    public int missingAccess() { return missingAccess; }

    private int gridIndex(int chunkX, int chunkZ) {
        int size = 2 * gridReadRadius + 1;
        return (chunkZ - gridCenterZ + gridReadRadius) * size + (chunkX - gridCenterX + gridReadRadius);
    }

    private boolean inWorldY(int worldY) {
        return worldY >= minY && worldY < (maxY + 1);
    }
}
