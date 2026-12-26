package org.domi.furnace.compat.nms;

import java.util.LinkedHashSet;
import java.util.OptionalInt;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.thread.ProcessorHandle;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import org.domi.furnace.api.internal.GeneratorInternals;
import org.domi.furnace.api.world.World;
import org.domi.furnace.compat.nms.link.LinkTarget;

/**
 * 생성기 바꿔 끼우기 다리(2026-12-16, Terra). Paper 에서 플러그인은 WorldInitEvent 때 {@code ChunkMap.worldGenContext} 를 리플렉션으로 바꿔 자기
 * NMS {@code ChunkGenerator} 하위 클래스를 끼운다. 그 생성기는 원래 생성기 객체({@code getChunkSource().getGenerator()} 로 미리 받은 것)의 메서드를
 * 단계마다 부른다. 이 클래스는 (1) WorldInitEvent 뒤에 바뀐 생성 문맥을 알아보고 서버 생성기 덮어쓰기({@link GeneratorInternals})를 끼우고,
 * (2) 서버가 단계를 돌릴 때 플러그인 생성기를 부르며, (3) 그 안에서 원래 생성기의 메서드가 불리면 서버의 그 단계를 돌린다.
 *
 * <p>가정(설계 docs/feature-parity/compat-nms-generator-swap-design-2026-12-16.md 6장): 바뀐 생성기에 생성 구역 레벨({@code WorldGenRegion})·
 * 섞기({@code Blender})·바이옴 관리자·기후 표본기는 null 로 건넨다 — Furnace 는 그 객체들을 만들지 않는다. 구조물 관리자·난수 상태는 서버 레벨 것이다.
 */
public final class NmsGeneratorSwap {

    private NmsGeneratorSwap() {}

    /** 원래 생성기의 단계(바닐라 ChunkGenerator 메서드). */
    public enum Stage {
        NOISE("fillFromNoise"), SURFACE("buildSurface"), CARVERS("applyCarvers"), DECORATION("applyBiomeDecoration"), MOBS("spawnOriginalMobs");

        final String method;

        Stage(String method) { this.method = method; }
    }

    /** 생성 문맥의 주 스레드 우편함 자리 — Furnace 서버가 청크 생성을 맡으므로 일을 받지 않는다. */
    public static final ProcessorHandle<Object> MAIN_THREAD_MAILBOX = new ProcessorHandle<>() {
        @Override
        public String name() { return "main"; }

        @Override
        public void tell(Object message) {
            throw new UnsupportedNmsCall("WorldGenContext#mainThreadMailBox", "Furnace's server runs chunk generation, so the generation context's main thread mailbox takes no tasks");
        }

        @Override
        public String toString() { return "main"; }
    };

    private record Bound(Stage stage, Object chunk, Runnable step) {}

    private static final ThreadLocal<Bound> BOUND = new ThreadLocal<>();

    private static GeneratorInternals generators() { return org.domi.furnace.compat.CompatInternals.get().generators(); }

    /**
     * 원래 생성기의 단계 메서드 몸통: 서버가 그 단계로 플러그인 생성기를 부르는 동안이면 서버의 그 단계를 돌린다(바닐라처럼 부를 때마다). 청크를 받는 단계는
     * 그 단계의 청크여야 한다.
     */
    public static void nativeStep(Stage stage, Object chunk) {
        Bound b = BOUND.get();
        if (b == null || b.stage != stage || (chunk != null && b.chunk != null && b.chunk != chunk)) {
            throw new UnsupportedNmsCall("ChunkGenerator#" + stage.method,
                    "a Furnace world's original generator runs its steps only for the chunk a replaced generator is building (step " + stage + ")");
        }
        b.step.run();
    }

    /** 지금 서버가 그 청크의 그 단계로 플러그인 생성기를 부르는 중인가. */
    public static boolean inStep(Stage stage, Object chunk) {
        Bound b = BOUND.get();
        return b != null && b.stage == stage && (chunk == null || b.chunk == null || b.chunk == chunk);
    }

    /** {@link NmsPaperBody} 자리에 Paper 몸통이 없을 때(전체 껍데기가 없거나 옮기지 못했다). */
    public static UnsupportedNmsCall noPaperBody(String method) {
        return new UnsupportedNmsCall("ChunkGenerator#" + method, "the body for a plugin-made generator or chunk is not in the shells");
    }

    private static void bound(Stage stage, Object chunk, Runnable nativeStep, Runnable body) {
        Bound prev = BOUND.get();
        BOUND.set(new Bound(stage, chunk, nativeStep));
        try {
            body.run();
        } finally {
            if (prev == null) BOUND.remove();
            else BOUND.set(prev);
        }
    }

    private static World worldOf(ChunkGenerator g, String what) {
        World w = g.furnaceWorld();
        if (w == null) throw new UnsupportedNmsCall("ChunkGenerator#" + what, "this generator is not a Furnace world's generator");
        return w;
    }

    public static int genDepth(ChunkGenerator g) { return generators().genDepth(worldOf(g, "getGenDepth")); }

    public static int seaLevel(ChunkGenerator g) { return generators().seaLevel(worldOf(g, "getSeaLevel")); }

    public static int minY(ChunkGenerator g) { return generators().minY(worldOf(g, "getMinY")); }

    /** 원래 생성기의 getBaseHeight. WG 하이트맵 둘은 서버 값, 나머지는 바닐라 iterateNoiseColumn 처럼 기둥을 위에서부터 그 하이트맵 판정으로 훑는다. */
    public static int baseHeight(ChunkGenerator g, int x, int z, Heightmap.Types type) {
        World w = worldOf(g, "getBaseHeight");
        GeneratorInternals gi = generators();
        if (type == Heightmap.Types.WORLD_SURFACE_WG) return gi.nativeBaseHeight(w, GeneratorInternals.HEIGHTMAP_WORLD_SURFACE_WG, x, z);
        if (type == Heightmap.Types.OCEAN_FLOOR_WG) return gi.nativeBaseHeight(w, GeneratorInternals.HEIGHTMAP_OCEAN_FLOOR_WG, x, z);
        int min = gi.minY(w);
        for (int y = min + gi.genDepth(w); y > min; y--) {
            if (type.isOpaque().test(NmsChunks.state(gi.nativeBaseState(w, x, y - 1, z)))) return y;
        }
        return min;
    }

    /** 원래 생성기의 getBaseColumn(생성기 높이 전체, 바닐라 NoiseColumn). */
    public static NoiseColumn baseColumn(ChunkGenerator g, int x, int z) {
        World w = worldOf(g, "getBaseColumn");
        GeneratorInternals gi = generators();
        int min = gi.minY(w), depth = gi.genDepth(w);
        BlockState[] states = new BlockState[depth];
        for (int i = 0; i < depth; i++) states[i] = NmsChunks.state(gi.nativeBaseState(w, x, min + i, z));
        return new NoiseColumn(min, states);
    }

    // ------------------------------------------------------------------ 바꿔 끼운 생성 문맥 알아보기

    /**
     * WorldInitEvent 를 플러그인에 보낸 뒤: 그 월드의 생성 문맥 생성기가 레벨을 만들 때의 것과 다르면(플러그인이 바꿔 끼웠으면) 서버 생성을 그 생성기로 잇는다.
     * 원래대로 돌려놓았으면 덮어쓰기를 뗀다. Furnace 월드가 아니면 아무것도 하지 않는다.
     */
    public static void afterWorldInit(org.bukkit.World world) {
        if (!(world instanceof org.bukkit.craftbukkit.CraftWorld cw)) return;
        ServerLevel level = cw.getHandle();
        ChunkMap map = level.getChunkSource().chunkMap;
        ChunkGenerator now = map.worldGenContext.generator();
        if (now == map.furnaceNativeGenerator()) {
            World fw = cw.furnaceHandle();
            if (generators().installed(fw) instanceof Swap) generators().install(fw, null);   // 처리기가 원래대로 돌려놓았다
            return;
        }
        World fw = cw.furnaceHandle();
        if (generators().installed(fw) instanceof Swap s && s.generator == now) return;
        try {
            // 바닐라 생성기 객체를 그대로 끼운 것: 그 단계 몸통은 생성 구역 레벨을 받아야 도는데 서버는 그것을 만들지 않는다 — 청크마다 던지느니 끼우지 않는다
            if (now.getClass().getName().startsWith("net.minecraft.")) {
                throw new UnsupportedNmsCall("WorldGenContext#generator", "a vanilla generator built by a plugin needs a WorldGenRegion, which the server does not create");
            }
            generators().install(fw, new Swap(fw, level, now));
        } catch (RuntimeException e) {   // 노이즈 생성기가 아닌 월드(평지·디버그) 등 — 월드 드러내기는 이어 간다
            org.slf4j.LoggerFactory.getLogger("Furnace").warn(org.domi.furnace.compat.i18n.CompatLang.t("compat.nms.generator-swap-failed",
                    world.getName(), now.getClass().getName(), e.toString()));
            return;
        }
        org.slf4j.LoggerFactory.getLogger("Furnace").info(org.domi.furnace.compat.i18n.CompatLang.t("compat.nms.generator-swapped",
                world.getName(), now.getClass().getName()));
    }

    /** 바닐라 Beardifier.forStructuresInChunk(연결 줄): 그 청크에 닿는 지형 맞춤 구조물의 서버 값. */
    @LinkTarget(check = "read=any")
    public static Beardifier forStructuresInChunk(StructureManager structureManager, ChunkPos pos) {
        World w = structureManager.furnaceWorld();
        if (w == null) throw new UnsupportedNmsCall("Beardifier#forStructuresInChunk", "the structure manager is not a Furnace level's");
        return new NmsBeardifier(generators().beardifier(w, pos.x, pos.z));
    }

    // ------------------------------------------------------------------ 서버 단계 → 플러그인 생성기

    /** 서버 생성 단계가 부르는 바꿔 끼운 생성기. 단계마다 플러그인 생성기의 그 메서드를 부르고, 원래 생성기 단계를 묶어 둔다. */
    static final class Swap implements GeneratorInternals.Replacement {
        final World world;
        final ServerLevel level;
        final ChunkGenerator generator;
        private final net.minecraft.world.level.biome.BiomeSource source;
        private final ConcurrentHashMap<Holder<Biome>, String> names = new ConcurrentHashMap<>();

        Swap(World world, ServerLevel level, ChunkGenerator generator) {
            this.world = world;
            this.level = level;
            this.generator = generator;
            this.source = generator.getBiomeSource();
        }

        private String name(Holder<Biome> h) {
            String n = names.get(h);
            if (n == null) {
                n = h.unwrapKey().map(k -> k.location().toString())
                        .orElseThrow(() -> new IllegalStateException("a replaced biome source returned an unregistered biome: " + h));
                names.put(h, n);
            }
            return n;
        }

        @Override
        public String noiseBiome(int quartX, int quartY, int quartZ) { return name(source.getNoiseBiome(quartX, quartY, quartZ, null)); }

        @Override
        public Set<String> possibleBiomes() {
            Set<String> out = new LinkedHashSet<>();
            for (Holder<Biome> h : source.furnacePossibleBiomes()) out.add(name(h));
            return java.util.Collections.unmodifiableSet(out);
        }

        @Override
        public void fillFromNoise(GeneratorInternals.StageChunk chunk, Runnable nativeStep) {
            NmsStageChunk c = new NmsStageChunk(world, chunk);
            bound(Stage.NOISE, c, nativeStep,
                    () -> generator.fillFromNoise(Runnable::run, null, level.getChunkSource().randomState(), level.structureManager(), c).join());
        }

        @Override
        public void buildSurface(GeneratorInternals.StageChunk chunk, Runnable nativeStep) {
            NmsStageChunk c = new NmsStageChunk(world, chunk);
            bound(Stage.SURFACE, c, nativeStep, () -> generator.buildSurface(null, level.structureManager(), level.getChunkSource().randomState(), c));
        }

        @Override
        public void applyCarvers(GeneratorInternals.StageChunk chunk, Runnable nativeStep) {
            NmsStageChunk c = new NmsStageChunk(world, chunk);
            bound(Stage.CARVERS, c, nativeStep, () -> generator.applyCarvers(null, level.getSeed(), level.getChunkSource().randomState(), null,
                    level.structureManager(), c, Carvings.AIR));
        }

        @Override
        public void applyBiomeDecoration(int chunkX, int chunkZ, Runnable nativeStep) {
            NmsStageChunk c = new NmsStageChunk(world, chunkX, chunkZ);
            bound(Stage.DECORATION, c, nativeStep, () -> generator.applyBiomeDecoration(level, c, level.structureManager()));
        }

        @Override
        public void spawnOriginalMobs(int chunkX, int chunkZ, Runnable nativeStep) {
            bound(Stage.MOBS, null, nativeStep, () -> generator.spawnOriginalMobs(null));
        }

        @Override
        public OptionalInt baseHeight(int heightmap, int x, int z) {
            Heightmap.Types t = heightmap == GeneratorInternals.HEIGHTMAP_OCEAN_FLOOR_WG ? Heightmap.Types.OCEAN_FLOOR_WG : Heightmap.Types.WORLD_SURFACE_WG;
            return OptionalInt.of(generator.getBaseHeight(x, z, t, level, level.getChunkSource().randomState()));
        }

        @Override
        public int[] baseColumn(int x, int z) {
            GeneratorInternals gi = generators();
            int min = gi.minY(world), depth = gi.genDepth(world);
            NoiseColumn col = generator.getBaseColumn(x, z, level, level.getChunkSource().randomState());
            int[] out = new int[depth];
            for (int i = 0; i < depth; i++) out[i] = col.getBlock(min + i).furnaceStateId();
            return out;
        }
    }

    /** 바닐라 GenerationStep.Carving.AIR(1.21.1 이 부르는 유일한 단계). 컴파일용 틀에는 상수가 없어 실행 때 이름으로 꺼낸다(껍데기가 없으면 null). */
    private static final class Carvings {
        static final GenerationStep.Carving AIR = air();

        private static GenerationStep.Carving air() {
            try {
                return Enum.valueOf(GenerationStep.Carving.class, "AIR");
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
    }
}
