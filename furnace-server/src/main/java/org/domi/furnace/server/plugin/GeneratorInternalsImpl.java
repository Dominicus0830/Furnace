// 생성기 덮어쓰기 다리 구현(12-16, Terra) — 호환 계층의 NMS ChunkMap.worldGenContext 바꿔 끼우기가 부른다. 설계 compat-nms-generator-swap-design-2026-12-16.md
package org.domi.furnace.server.plugin;

import java.util.Set;
import org.domi.furnace.api.internal.GeneratorInternals;
import org.domi.furnace.server.world.gen.NoiseWorldSource;
import org.domi.furnace.server.world.gen.ReplacedGenerator;
import org.domi.furnace.server.world.gen.structure.TerrainAccess;

final class GeneratorInternalsImpl implements GeneratorInternals {

    private static NoiseWorldSource noise(org.domi.furnace.api.world.World w) {
        if (!(w instanceof WorldHandle h)) throw new IllegalArgumentException("not a world handle created by the Furnace server: " + w);
        NoiseWorldSource gen = NoiseWorldSource.of(h.handle().worldSource());
        if (gen == null) throw new IllegalArgumentException("the world has no noise chunk generator: " + w);
        return gen;
    }

    private static int heightmap(int hm) {
        return hm == HEIGHTMAP_OCEAN_FLOOR_WG ? TerrainAccess.HM_OCEAN_FLOOR_WG : TerrainAccess.HM_WORLD_SURFACE_WG;
    }

    @Override
    public void install(org.domi.furnace.api.world.World world, Replacement generator) {
        noise(world).generatorOverride(generator == null ? null : new Adapter(generator));
    }

    @Override
    public Replacement installed(org.domi.furnace.api.world.World world) {
        if (!(world instanceof WorldHandle h)) return null;
        NoiseWorldSource gen = NoiseWorldSource.of(h.handle().worldSource());   // 노이즈 생성기가 아닌 월드는 끼울 수 없으니 늘 없음
        return gen != null && gen.generatorOverride() instanceof Adapter a ? a.api : null;
    }

    /** API 생성기 → 서버 모양. */
    private record Adapter(Replacement api) implements ReplacedGenerator {
        @Override public String noiseBiome(int qx, int qy, int qz) { return api.noiseBiome(qx, qy, qz); }
        @Override public Set<String> possibleBiomes() { return api.possibleBiomes(); }
        @Override public void fillFromNoise(StageChunk c, Runnable n) { api.fillFromNoise(new Stage(c), n); }
        @Override public void buildSurface(StageChunk c, Runnable n) { api.buildSurface(new Stage(c), n); }
        @Override public void applyCarvers(StageChunk c, Runnable n) { api.applyCarvers(new Stage(c), n); }
        @Override public void applyBiomeDecoration(int cx, int cz, Runnable n) { api.applyBiomeDecoration(cx, cz, n); }
        @Override public void spawnOriginalMobs(int cx, int cz, Runnable n) { api.spawnOriginalMobs(cx, cz, n); }

        @Override
        public java.util.OptionalInt baseHeight(int hm, int x, int z) {
            return api.baseHeight(hm == TerrainAccess.HM_OCEAN_FLOOR_WG ? HEIGHTMAP_OCEAN_FLOOR_WG : HEIGHTMAP_WORLD_SURFACE_WG, x, z);
        }

        @Override public int[] baseColumn(int x, int z) { return api.baseColumn(x, z); }
    }

    private record Stage(ReplacedGenerator.StageChunk c) implements StageChunk {
        @Override public int chunkX() { return c.chunkX(); }
        @Override public int chunkZ() { return c.chunkZ(); }
        @Override public int minY() { return c.minY(); }
        @Override public int height() { return c.height(); }
        @Override public int blockState(int x, int y, int z) { return c.blockState(x, y, z); }
        @Override public void setBlockState(int x, int y, int z, int s) { c.setBlockState(x, y, z, s); }
        @Override public String biome(int qx, int qy, int qz) { return c.biome(qx, qy, qz); }
    }

    @Override
    public int nativeBaseHeight(org.domi.furnace.api.world.World world, int hm, int x, int z) {
        return noise(world).nativeFirstOccupiedHeight(heightmap(hm), x, z) + 1;
    }

    @Override
    public int nativeBaseState(org.domi.furnace.api.world.World world, int x, int y, int z) { return noise(world).nativeBaseBlock(x, y, z); }

    @Override
    public String nativeNoiseBiome(org.domi.furnace.api.world.World world, int qx, int qy, int qz) {
        return noise(world).nativeBiomeNameAtQuart(qx, qy, qz);
    }

    @Override
    public Set<String> nativePossibleBiomes(org.domi.furnace.api.world.World world) { return noise(world).nativePossibleBiomeNames(); }

    @Override
    public Set<String> structureSets(org.domi.furnace.api.world.World world) { return noise(world).structureEngine().allowedSets(); }

    @Override
    public FlatSettings flatSettings(org.domi.furnace.api.world.World world) {
        if (world instanceof WorldHandle h) {
            var simple = org.domi.furnace.server.world.gen.SuperflatWorldSource.of(h.handle().worldSource());   // 층만 쌓는 평지: 지형지물·구조물이 없다
            if (simple != null) {
                return new FlatSettings(simple.layers().stream().map(l -> new FlatLayer(l.block(), l.height())).toList(), h.biomeName(simple.biomeId()), false, false, java.util.List.of());
            }
        }
        var spec = noise(world).flatSpec();
        if (spec == null) return null;
        return new FlatSettings(spec.layers().stream().map(l -> new FlatLayer(l.block(), l.height())).toList(), spec.biome(), spec.features(), spec.lakes(),
                spec.structureOverrides() == null ? null : java.util.List.copyOf(spec.structureOverrides()));
    }

    @Override
    public int genDepth(org.domi.furnace.api.world.World world) { return noise(world).genDepth(); }

    @Override
    public int seaLevel(org.domi.furnace.api.world.World world) { return noise(world).seaLevel(); }

    @Override
    public int minY(org.domi.furnace.api.world.World world) { return noise(world).minY(); }

    @Override
    public Beard beardifier(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        var b = noise(world).beardifierFor(chunkX, chunkZ);
        return b == null ? (x, y, z) -> 0.0 : b::compute;
    }

    @Override
    public int structurePresence(org.domi.furnace.api.world.World world, String structure, int chunkX, int chunkZ, boolean skipReferenced) {
        return switch (noise(world).structureLocator().presence(structure, chunkX, chunkZ, skipReferenced)) {
            case ABSENT -> STRUCTURE_ABSENT;
            case PRESENT -> STRUCTURE_PRESENT;
            case EXPECTED -> STRUCTURE_EXPECTED;
        };
    }

    @Override
    public boolean addStructureReference(org.domi.furnace.api.world.World world, String structure, int chunkX, int chunkZ) {
        return noise(world).structureLocator().addReference(structure, chunkX, chunkZ);
    }
}
