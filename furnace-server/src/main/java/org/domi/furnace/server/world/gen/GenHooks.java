// 월드 하나에 걸린 월드젠 단계 훅(불만 표 40번). 키만 쥐고 생성 때마다 저장소에서 훅을 찾는다 — 플러그인이 꺼지면 바닐라로 돌아간다.
// 플러그인 예외(RuntimeException·LinkageError — 핫 언로드 중 NoClassDefFoundError 포함)는 기록하고 그 훅만 건너뛴다. 훅이 없는 월드에는 이 객체가 없다(생성 경로가 바닐라 그대로).
package org.domi.furnace.server.world.gen;

import org.domi.furnace.server.i18n.Lang;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.worldgen.ChunkGenerationHooks;
import org.domi.furnace.api.worldgen.DecorationRegion;
import org.domi.furnace.api.worldgen.GenerationChunk;
import org.domi.furnace.api.worldgen.GenerationStage;
import org.domi.furnace.server.plugin.ApiConvert;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.ChunkSection;
import org.domi.furnace.server.world.gen.feature.FeatureWorldView;

public final class GenHooks {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(GenHooks.class);

    private final String key;
    private final Function<String, ChunkGenerationHooks> lookup;
    private final String world;
    private final long seed;
    private final BlockRegistry blocks;
    private final List<String> biomeNames;
    private final int seaLevel;
    private final ConcurrentHashMap<BlockData, Integer> stateCache = new ConcurrentHashMap<>();
    private final AtomicLong failures = new AtomicLong();
    private volatile boolean warnedMissing;

    public GenHooks(String key, Function<String, ChunkGenerationHooks> lookup, String world, long seed, BlockRegistry blocks,
                    List<String> biomeNames, int seaLevel) {
        this.key = key;
        this.lookup = lookup;
        this.world = world;
        this.seed = seed;
        this.blocks = blocks;
        this.biomeNames = biomeNames;
        this.seaLevel = seaLevel;
    }

    /**
     * 생성기에 훅을 건다(노이즈·평지 — 그 밖의 생성기는 무시). key 는 등록 키, lookup 은 키 → 지금 훅(꺼졌으면 null).
     * 돌려준 값은 건 바인딩(걸 수 없으면 null).
     */
    public static GenHooks attach(WorldSource gen, String key, Function<String, ChunkGenerationHooks> lookup, String world, long seed,
                                  BlockRegistry blocks, org.domi.furnace.server.net.registry.RegistrySet registries) {
        if (key == null || key.isEmpty()) return null;
        if (gen instanceof AnvilWorldSource a) gen = a.base();
        if (gen instanceof ScratchWorldSource t) gen = t.base();
        List<String> biomes = registries.entries("minecraft:worldgen/biome");
        if (gen instanceof NoiseWorldSource n) {
            GenHooks h = new GenHooks(key, lookup, world, n.seed(), blocks, biomes, n.seaLevel());
            h.features = () -> n.featurePlacer() == null ? org.domi.furnace.server.world.LiveFeatures.fallbackData() : n.featurePlacer().biomeData();
            n.generationHooks(h);
            return h;
        }
        if (gen instanceof SuperflatWorldSource f) {
            GenHooks h = new GenHooks(key, lookup, world, seed, blocks, biomes, -63);   // 바닐라 FlatLevelSource.getSeaLevel
            f.generationHooks(h);
            return h;
        }
        LOG.warn(Lang.t("genhook.unsupported-generator", world, gen.getClass().getSimpleName(), key));
        return null;
    }

    /**
     * 훅 객체를 건다(T-217 WorldCreator.generationHooksObject) — 키 조회 대신 그 객체를 세게 쥔다(월드가 사는 동안). 이름은 기록용 키로 쓴다.
     * {@link ChunkGenerationHooks#prepare} 는 부르는 쪽이 먼저 부른다.
     */
    public static GenHooks attachObject(WorldSource gen, ChunkGenerationHooks hooks, String world, long seed, BlockRegistry blocks,
                                        org.domi.furnace.server.net.registry.RegistrySet registries) {
        java.util.Objects.requireNonNull(hooks, "hooks");
        GenHooks h = attach(gen, hooks.name(), k -> hooks, world, seed, blocks, registries);
        if (h != null) h.object = hooks;
        return h;
    }

    /** 객체로 단 훅(T-217)이면 그 객체, 키 훅이면 null. */
    private ChunkGenerationHooks object;

    public ChunkGenerationHooks object() { return object; }

    /** 같은 등록 키·조회·월드 이름에 시드만 바꾼 새 훅(임시 월드 {@link WorldSource#freshCopy}). 실패 수·상태 캐시는 새로 시작한다. */
    GenHooks reseeded(long newSeed) {
        GenHooks h = new GenHooks(key, lookup, world, newSeed, blocks, biomeNames, seaLevel);
        h.object = object;
        h.features = features;
        return h;
    }

    /** 장식 영역의 placeFeature 가 쓰는 feature 자료(그 월드 생성기의 것, 없으면 바닐라). */
    private java.util.function.Supplier<org.domi.furnace.server.world.gen.feature.BiomeFeatureData> features =
            org.domi.furnace.server.world.LiveFeatures::fallbackData;

    public String key() { return key; }

    public long seed() { return seed; }

    /** 훅 객체마다 새로 붙는 번호(모든 바인딩 공용 — 바인딩을 갈아 끼워도 겹치지 않게). 0 은 "훅 없음". */
    private static final java.util.concurrent.atomic.AtomicLong STAMPS = new java.util.concurrent.atomic.AtomicLong();
    /** 마지막으로 본 훅 — 약한 참조라 플러그인이 꺼지면 클래스로더를 붙들지 않는다. */
    private volatile java.lang.ref.WeakReference<ChunkGenerationHooks> lastSeen = new java.lang.ref.WeakReference<>(null);
    private volatile long lastStamp;

    /**
     * 캐시 무효화용 표식 — 지금 등록된 훅 객체가 지난번과 같으면 같은 번호, 바뀌었으면(핫 리로드·교체) 새 번호, 훅이 없으면 0.
     * 훅 객체를 강하게 쥐지 않는다.
     */
    long stamp() {
        ChunkGenerationHooks h = lookup.apply(key);
        if (h == null) return 0L;
        if (lastSeen.get() == h) return lastStamp;
        synchronized (this) {
            if (lastSeen.get() != h) {
                lastStamp = STAMPS.incrementAndGet();
                lastSeen = new java.lang.ref.WeakReference<>(h);
            }
            return lastStamp;
        }
    }

    /** 지금 걸린 훅(플러그인이 꺼졌으면 null — 처음 한 번 경고). */
    ChunkGenerationHooks current() {
        ChunkGenerationHooks h = lookup.apply(key);
        if (h == null && !warnedMissing) {
            warnedMissing = true;
            LOG.warn(Lang.t("genhook.not-registered", world, key));
        }
        return h;
    }

    private void failed(String what, int cx, int cz, Throwable e) {
        long n = failures.incrementAndGet();
        if (n <= 10 || n % 1000 == 0) {
            LOG.warn(Lang.t("genhook.failed", key, what, cx, cz, n), e);
        }
    }

    /** 그 단계 바닐라 처리를 돌리는가(훅이 없거나 실패하면 돌린다). */
    public boolean vanilla(GenerationStage stage, int cx, int cz) {
        ChunkGenerationHooks h = current();
        if (h == null) return true;
        try {
            return h.runVanilla(stage, cx, cz);
        } catch (RuntimeException | LinkageError e) {
            failed("runVanilla(" + stage + ")", cx, cz, e);
            return true;
        }
    }

    /** NOISE·SURFACE·CARVERS 단계 훅. */
    public void chunkStage(GenerationStage stage, ChunkColumn col, int cx, int cz) {
        chunkStage(stage, col, cx, cz, null);
    }

    /**
     * NOISE·SURFACE·CARVERS 단계 훅. biomeIds 는 장식 단계가 읽는 그 청크의 바이옴 배열(섹션 순, 섹션마다 y*16+z*4+x) — 훅이
     * {@link GenerationChunk#setBiome} 을 부르면 섹션과 함께 바꾼다(null 이면 섹션만). 바이옴을 바꿨으면 true.
     */
    public boolean chunkStage(GenerationStage stage, ChunkColumn col, int cx, int cz, int[] biomeIds) {
        ChunkGenerationHooks h = current();
        if (h == null) return false;
        ChunkView view = new ChunkView(col, cx, cz, biomeIds);
        try {
            switch (stage) {
                case NOISE -> h.noise(view);
                case SURFACE -> h.surface(view);
                case CARVERS -> h.carvers(view);
                default -> throw new IllegalArgumentException(stage.name());
            }
        } catch (RuntimeException | LinkageError e) {
            failed(stage.name().toLowerCase(java.util.Locale.ROOT), cx, cz, e);
        } finally {
            view.closed = true;
        }
        return view.biomesChanged;
    }

    public boolean structure(String structureId, int cx, int cz) {
        ChunkGenerationHooks h = current();
        if (h == null) return true;
        try {
            return h.structure(structureId, cx, cz);
        } catch (RuntimeException | LinkageError e) {
            failed("structure(" + structureId + ")", cx, cz, e);
            return true;
        }
    }

    /** baseHeight 를 UnsupportedOperationException 으로 거절한 훅 객체(약한 참조 — 같은 객체에는 다시 묻지 않는다, Paper implementBaseHeight=false 와 같다). */
    private volatile java.lang.ref.WeakReference<ChunkGenerationHooks> baseHeightOff = new java.lang.ref.WeakReference<>(null);

    /**
     * 구조물 배치 높이(첫 빈 칸 y) — 훅이 안 정하면(구현 안 함·empty·UnsupportedOperationException·예외) empty 라 바닐라 높이를 쓴다.
     * 높이 캐시는 바닐라 값만 담는다(훅 결과는 매번 묻는다 — 훅이 바뀌어도 낡지 않는다).
     */
    public java.util.OptionalInt baseHeight(org.domi.furnace.api.worldgen.GenerationHeightmap map, int x, int z) {
        ChunkGenerationHooks h = current();
        if (h == null || baseHeightOff.get() == h) return java.util.OptionalInt.empty();
        try {
            java.util.OptionalInt r = h.baseHeight(map, x, z);
            return r == null ? java.util.OptionalInt.empty() : r;
        } catch (UnsupportedOperationException e) {
            baseHeightOff = new java.lang.ref.WeakReference<>(h);
            return java.util.OptionalInt.empty();
        } catch (RuntimeException | LinkageError e) {
            failed("baseHeight(" + map + ")", x >> 4, z >> 4, e);
            return java.util.OptionalInt.empty();
        }
    }

    public boolean feature(String placedFeatureId, int ox, int oz) {
        ChunkGenerationHooks h = current();
        if (h == null) return true;
        try {
            return h.feature(placedFeatureId, ox, oz);
        } catch (RuntimeException | LinkageError e) {
            failed("feature(" + placedFeatureId + ")", ox, oz, e);
            return true;
        }
    }

    /** 원점 청크의 바닐라 장식 뒤. view 의 쓰기 범위(원점 ±1 청크)를 그대로 따른다. */
    public void decorate(FeatureWorldView view, int ox, int oz, long decorationSeed) {
        ChunkGenerationHooks h = current();
        if (h == null) return;
        RegionView r = new RegionView(view, ox, oz, decorationSeed);
        try {
            h.decorate(r);
        } catch (RuntimeException | LinkageError e) {
            failed("decorate", ox, oz, e);
        } finally {
            r.closed = true;
        }
    }

    /**
     * Paper CraftLimitedRegion(level, chunkPos) 자리: view 위에서 원점 청크(ox, oz) 둘레를 읽고(±2) 쓰는(±1) 영역 — 플러그인 Structure#place 의 변형기가 받는다.
     * 다 쓰면 {@link #close} 로 닫는다.
     */
    public static DecorationRegion regionOver(FeatureWorldView view, int ox, int oz, String world, long seed, BlockRegistry blocks, List<String> biomeNames) {
        GenHooks h = new GenHooks(null, k -> null, world, seed, blocks, biomeNames, 0);
        return h.new RegionView(view, ox, oz, decorationSeed(seed, ox, oz));
    }

    /** {@link #regionOver}·장식 영역을 닫는다(그 뒤 읽기·쓰기는 IllegalStateException). */
    public static void close(DecorationRegion region) {
        if (region instanceof RegionView r) r.closed = true;
    }

    /** 이 서버가 만든 장식 영역이면 그 생성 보기(구조물을 그 영역에 놓을 때), 아니면 null. */
    public static FeatureWorldView viewOf(DecorationRegion region) {
        if (!(region instanceof RegionView r)) return null;
        r.open();
        return r.view;
    }

    /** 바닐라 WorldgenRandom.setDecorationSeed(seed, x, z) 의 값(Xoroshiro 판 — 바닐라 장식과 같은 씨앗). */
    public static long decorationSeed(long seed, int ox, int oz) {
        return new org.domi.furnace.server.world.gen.carver.XoroshiroWorldgenRandom().setDecorationSeed(seed, ox * 16, oz * 16);
    }

    private int stateOf(BlockData data) {
        Integer id = stateCache.get(data);
        if (id != null) return id;
        int s = ApiConvert.stateId(data, blocks);   // 모르는 블록이면 IllegalArgumentException
        if (stateCache.size() < 4096) stateCache.put(data, s);
        return s;
    }

    private String biomeName(int id) {
        return id >= 0 && id < biomeNames.size() ? biomeNames.get(id) : "minecraft:plains";
    }

    private volatile java.util.Map<String, Integer> biomeIdByName;

    /** 바이옴 키 → 레지스트리 번호(모르면 IllegalArgumentException). */
    private int biomeId(String biome) {
        if (biome == null) throw new IllegalArgumentException("biome cannot be null");
        java.util.Map<String, Integer> m = biomeIdByName;
        if (m == null) {
            java.util.Map<String, Integer> b = new java.util.HashMap<>();
            for (int i = 0; i < biomeNames.size(); i++) b.put(biomeNames.get(i), i);
            biomeIdByName = m = b;
        }
        Integer id = m.get(biome.indexOf(':') < 0 ? "minecraft:" + biome : biome);
        if (id == null) throw new IllegalArgumentException("unknown biome: " + biome);
        return id;
    }

    /**
     * 월드 장식 목록(T-217 World#addChunkDecorator)을 단 순서대로 돈다 — 이 객체는 그 월드의 이름·시드·블록 표만 빌려 준다(훅 조회는 하지 않는다).
     * 장식 하나의 예외는 기록하고 다음으로 넘어간다.
     */
    public void runDecorators(java.util.List<org.domi.furnace.api.worldgen.ChunkDecorator> decorators, FeatureWorldView view, int ox, int oz) {
        if (decorators.isEmpty()) return;
        RegionView r = new RegionView(view, ox, oz, decorationSeed(seed, ox, oz));
        try {
            for (var d : decorators) {
                try {
                    d.decorate(r);
                } catch (RuntimeException | LinkageError e) {
                    failed("decorator " + d.getClass().getName(), ox, oz, e);
                }
            }
        } finally {
            r.closed = true;
        }
    }

    // ------------------------------------------------------------------ 청크 하나(NOISE·SURFACE·CARVERS)

    private final class ChunkView implements GenerationChunk {
        final ChunkColumn col;
        final int cx, cz;
        final int[] biomeIds;
        volatile boolean closed;
        boolean biomesChanged;

        ChunkView(ChunkColumn col, int cx, int cz, int[] biomeIds) {
            this.col = col;
            this.cx = cx;
            this.cz = cz;
            this.biomeIds = biomeIds;
        }

        private void check(int x, int z) {
            if (closed) throw new IllegalStateException("the chunk cannot be written after the hook has finished");
            if ((x & ~15) != 0 || (z & ~15) != 0) throw new IndexOutOfBoundsException("coordinates inside a chunk must be 0..15: " + x + "," + z);
        }

        @Override public String world() { return world; }
        @Override public int chunkX() { return cx; }
        @Override public int chunkZ() { return cz; }
        @Override public long seed() { return seed; }
        @Override public int minY() { return col.minY(); }
        @Override public int maxY() { return col.maxY(); }
        @Override public int seaLevel() { return seaLevel; }

        @Override
        public BlockData block(int x, int y, int z) {
            check(x, z);
            if (y < col.minY() || y > col.maxY()) return BlockData.AIR;
            return ApiConvert.block(col.getBlock(x, y, z), blocks);
        }

        @Override
        public String blockType(int x, int y, int z) {
            check(x, z);
            if (y < col.minY() || y > col.maxY()) return "minecraft:air";
            return blocks.nameOf(col.getBlock(x, y, z));
        }

        @Override
        public void setBlock(int x, int y, int z, BlockData data) {
            check(x, z);
            int s = stateOf(data);
            if (y < col.minY() || y > col.maxY()) return;
            col.setBlock(x, y, z, s);
        }

        @Override
        public void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockData data) {
            int ax = Math.min(x0, x1), bx = Math.max(x0, x1), az = Math.min(z0, z1), bz = Math.max(z0, z1);
            check(ax, az);
            check(bx, bz);
            int s = stateOf(data);
            int ay = Math.max(Math.min(y0, y1), col.minY()), by = Math.min(Math.max(y0, y1), col.maxY());
            for (int y = ay; y <= by; y++)
                for (int z = az; z <= bz; z++)
                    for (int x = ax; x <= bx; x++) col.setBlock(x, y, z, s);
        }

        @Override
        public String biome(int x, int y, int z) {
            check(x, z);
            int ly = Math.clamp(y, col.minY(), col.maxY()) - col.minY();
            return biomeName(col.sections()[ly >> 4].getBiome(x >> 2, (ly >> 2) & 3, z >> 2));
        }

        @Override
        public void setBiome(int x, int y, int z, String biome) {
            check(x, z);
            int id = biomeId(biome);
            int ly = Math.clamp(y, col.minY(), col.maxY()) - col.minY();
            int sec = ly >> 4, qy = (ly >> 2) & 3;
            col.sections()[sec].setBiome(x >> 2, qy, z >> 2, id);
            if (biomeIds != null) biomeIds[sec * 64 + qy * 16 + (z >> 2) * 4 + (x >> 2)] = id;
            biomesChanged = true;
        }

        @Override
        public int highestBlockY(int x, int z) {
            check(x, z);
            for (int y = col.maxY(); y >= col.minY(); y--) {
                if (!ChunkSection.isAir(col.getBlock(x, y, z))) return y;
            }
            return col.minY() - 1;
        }
    }

    // ------------------------------------------------------------------ 장식 영역(원점 둘레 5×5 읽기, 3×3 쓰기)

    private final class RegionView implements DecorationRegion {
        final FeatureWorldView view;
        final int ox, oz;
        final long decoSeed;
        volatile boolean closed;

        RegionView(FeatureWorldView view, int ox, int oz, long decoSeed) {
            this.view = view;
            this.ox = ox;
            this.oz = oz;
            this.decoSeed = decoSeed;
        }

        private void open() {
            if (closed) throw new IllegalStateException("the region cannot be written after the hook has finished");
        }

        private boolean inY(int y) { return y >= view.minY() && y <= view.maxY(); }

        @Override public String world() { return world; }
        @Override public int originChunkX() { return ox; }
        @Override public int originChunkZ() { return oz; }
        @Override public long seed() { return seed; }
        @Override public long decorationSeed() { return decoSeed; }
        @Override public int minY() { return view.minY(); }
        @Override public int maxY() { return view.maxY(); }

        @Override
        public boolean canRead(int x, int y, int z) {
            int nx = x >> 4, nz = z >> 4;
            return inY(y) && Math.abs(nx - ox) <= 2 && Math.abs(nz - oz) <= 2 && view.hasCell(nx, nz);
        }

        @Override
        public boolean canWrite(int x, int y, int z) {
            int nx = x >> 4, nz = z >> 4;
            return inY(y) && Math.abs(nx - ox) <= 1 && Math.abs(nz - oz) <= 1 && view.hasCell(nx, nz);
        }

        @Override
        public BlockData block(int x, int y, int z) {
            open();
            return canRead(x, y, z) ? ApiConvert.block(view.getBlock(x, y, z), blocks) : BlockData.AIR;
        }

        @Override
        public String blockType(int x, int y, int z) {
            open();
            return canRead(x, y, z) ? blocks.nameOf(view.getBlock(x, y, z)) : "minecraft:air";
        }

        @Override
        public boolean setBlock(int x, int y, int z, BlockData data) {
            open();
            int s = stateOf(data);
            if (!canWrite(x, y, z)) return false;
            return view.trySetBlock(x, y, z, s);
        }

        @Override
        public String biome(int x, int y, int z) {
            open();
            if (!canRead(x, view.minY(), z)) return null;
            return biomeName(view.getBiomeId(x, Math.clamp(y, view.minY(), view.maxY()), z));
        }

        @Override
        public int height(org.domi.furnace.api.worldgen.GenerationHeightmap heightmap, int x, int z) {
            open();
            if (!canRead(x, view.minY(), z)) return view.minY();
            return switch (heightmap) {
                case WORLD_SURFACE -> view.getSurfaceY(x, z) + 1;
                case MOTION_BLOCKING -> view.getMotionBlockingY(x, z) + 1;
                case MOTION_BLOCKING_NO_LEAVES -> view.getMotionBlockingNoLeavesY(x, z) + 1;
                case OCEAN_FLOOR -> view.getOceanFloorY(x, z) + 1;
                case WORLD_SURFACE_WG -> view.getWorldSurfaceWgY(x, z) + 1;
                case OCEAN_FLOOR_WG -> view.getWgOceanFloorHeight(x, z);
            };
        }

        @Override
        public org.domi.furnace.api.nbt.NbtCompound createEntity(String type, double x, double y, double z, float yaw, float pitch, boolean randomize) {
            open();
            var env = view.mobEnv();
            if (env == null) throw new UnsupportedOperationException("this decoration path has no generation world for entities");
            var made = org.domi.furnace.server.world.gen.structure.StructureMobs.createForPlugin(env, type, x, y, z, yaw, pitch, randomize);
            return made == null ? null : org.domi.furnace.server.plugin.ApiNbt.toApi(made);
        }

        @Override
        public boolean addEntity(org.domi.furnace.api.nbt.NbtCompound entity) {
            open();
            var tag = org.domi.furnace.server.plugin.ApiNbt.toServer(entity);
            var pos = tag.getList("Pos");
            if (pos.size() != 3 || !(pos.get(0) instanceof Number px) || !(pos.get(1) instanceof Number py) || !(pos.get(2) instanceof Number pz)) {
                throw new IllegalArgumentException("entity NBT without Pos");
            }
            double x = px.doubleValue(), y = py.doubleValue(), z = pz.doubleValue();
            if (!canWrite((int) Math.floor(x), Math.clamp((int) Math.floor(y), view.minY(), view.maxY()), (int) Math.floor(z))) return false;
            view.addEntityNbt(tag, x, z);
            return true;
        }

        @Override
        public String computedBiome(int x, int y, int z) {
            open();
            if (!canRead(x, view.minY(), z)) return null;
            return biomeName(view.getBlendedBiomeId(x, Math.clamp(y, view.minY(), view.maxY()), z));
        }

        @Override
        public boolean setBiome(int x, int y, int z, String biome) {
            open();
            int id = biomeId(biome);
            return canWrite(x, y, z) && view.setBiome(x, y, z, id);
        }

        @Override
        public org.domi.furnace.api.nbt.NbtCompound blockEntity(int x, int y, int z) {
            open();
            if (!canRead(x, y, z)) return null;
            var tag = view.generatedBlockEntity(x, y, z);
            return tag == null ? null : org.domi.furnace.server.plugin.ApiNbt.toApi(tag);
        }

        @Override
        public boolean setBlockEntity(int x, int y, int z, org.domi.furnace.api.nbt.NbtCompound nbt) {
            open();
            if (!canWrite(x, y, z)) return false;
            var tag = org.domi.furnace.server.plugin.ApiNbt.toServer(nbt);
            tag.putInt("x", x);
            tag.putInt("y", y);
            tag.putInt("z", z);
            view.putGeneratedBlockEntity(x, y, z, tag);
            return true;
        }

        @Override
        public java.util.List<org.domi.furnace.api.world.BlockPos> blockEntityPositions() {
            open();
            var out = new java.util.ArrayList<org.domi.furnace.api.world.BlockPos>();
            if (!view.hasCell(ox, oz)) return out;
            for (int y = view.minY(); y <= view.maxY(); y++) {
                for (int z = oz << 4; z < (oz << 4) + 16; z++) {
                    for (int x = ox << 4; x < (ox << 4) + 16; x++) {
                        if (org.domi.furnace.server.world.ChunkColumn.stateHasBlockEntity(view.getBlock(x, y, z))) {
                            out.add(new org.domi.furnace.api.world.BlockPos(x, y, z));
                        }
                    }
                }
            }
            return out;
        }

        @Override
        public boolean scheduleBlockTick(int x, int y, int z) {
            open();
            return canWrite(x, y, z) && view.scheduleBlockTick(x, y, z);
        }

        @Override
        public boolean scheduleFluidTick(int x, int y, int z) {
            open();
            if (!canWrite(x, y, z)) return false;
            view.scheduleFluidTickIfFluid(x, y, z, 0);
            return true;
        }

        @Override
        public java.util.List<org.domi.furnace.api.nbt.NbtCompound> takeEntities() {
            open();
            return view.takeGeneratedEntities().stream().map(org.domi.furnace.server.plugin.ApiNbt::toApi).toList();
        }

        @Override
        public java.util.Map<org.domi.furnace.api.world.BlockPos, BlockData> placeFeature(String feature, java.util.Random random,
                int x, int y, int z, boolean dryRun) {
            open();
            var data = features.get();
            var configured = data.configuredFeatureById(feature);
            if (configured == null) throw new IllegalArgumentException("unknown configured feature: " + feature);
            var writes = new java.util.ArrayList<long[]>();
            FeatureWorldView target = dryRun ? view.dryRun(seed, writes) : view;
            var rng = new org.domi.furnace.server.world.JavaRandomWorldgen(random);
            boolean placed;
            if (configured instanceof org.domi.furnace.server.world.gen.feature.ChorusPlantFeature chorus) {
                chorus.generatePlant(target, x, y, z, rng, 8);
                placed = true;
            } else {
                placed = configured.place(target, rng, x, y, z);
            }
            if (!placed) return null;
            var out = new java.util.LinkedHashMap<org.domi.furnace.api.world.BlockPos, BlockData>();
            for (long[] w : writes) {
                int wx = (int) w[0], wy = (int) w[1], wz = (int) w[2];
                out.put(new org.domi.furnace.api.world.BlockPos(wx, wy, wz), ApiConvert.block(target.getBlock(wx, wy, wz), blocks));
            }
            return out;
        }

        @Override
        public boolean lineOfSight(double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
            open();
            return org.domi.furnace.server.block.Clip.clipCollider(level(), org.domi.furnace.server.block.CollisionContext.EMPTY,
                    fromX, fromY, fromZ, toX, toY, toZ).miss();
        }

        @Override
        public boolean collides(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
            open();
            var level = level();
            // 울타리처럼 칸보다 높은 충돌 모양이 있어 아래 한 칸을 더 본다
            for (int x = (int) Math.floor(minX) - 1; x <= (int) Math.floor(maxX) + 1; x++) {
                for (int y = (int) Math.floor(minY) - 1; y <= (int) Math.floor(maxY) + 1; y++) {
                    for (int z = (int) Math.floor(minZ) - 1; z <= (int) Math.floor(maxZ) + 1; z++) {
                        var pos = new org.domi.furnace.server.block.Pos(x, y, z);
                        int state = level.getBlockState(pos);
                        var shape = org.domi.furnace.server.block.BlockBehaviors.of(state)
                                .getCollisionShape(state, level, pos, org.domi.furnace.server.block.CollisionContext.EMPTY);
                        if (shape.intersects(minX - x, minY - y, minZ - z, maxX - x, maxY - y, maxZ - z)) return true;
                    }
                }
            }
            return false;
        }

        /** 충돌·시야 계산이 읽는 이 영역의 블록(읽을 수 없는 칸은 공기). */
        private org.domi.furnace.server.block.ReadOnlyLevel level() {
            return new org.domi.furnace.server.block.ReadOnlyLevel() {
                @Override
                protected RuntimeException no(String what) { return new UnsupportedOperationException(what); }

                @Override
                public int getFluidState(org.domi.furnace.server.block.Pos pos) {
                    int s = getBlockState(pos);
                    return org.domi.furnace.server.block.BlockBehaviors.of(s).getFluidState(s);
                }

                @Override
                public int minBuildHeight() { return view.minY(); }

                @Override
                public int maxBuildHeight() { return view.maxY() + 1; }

                @Override
                public int getBlockState(org.domi.furnace.server.block.Pos pos) {
                    return canRead(pos.x(), pos.y(), pos.z()) ? view.getBlock(pos.x(), pos.y(), pos.z()) : ChunkSection.AIR;
                }
            };
        }

        @Override
        public int highestBlockY(int x, int z) {
            open();
            if (!canRead(x, view.minY(), z)) return view.minY() - 1;
            for (int y = view.maxY(); y >= view.minY(); y--) {
                if (!ChunkSection.isAir(view.getBlock(x, y, z))) return y;
            }
            return view.minY() - 1;
        }
    }
}
