// 월드의 바이옴·구조물 찾기 — /locate 와 플러그인 API(World.locateBiomeNow·locateStructureNow)가 같이 쓴다.
// 바닐라 BiomeSource.findClosestBiome3d, ChunkGenerator.findNearestMapStructure 의 이식을 월드 종류(노이즈·평지·고정)별로 고른다.
package org.domi.furnace.server.world.gen;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.world.World;
import org.domi.furnace.server.world.gen.structure.StructureLocator;

public final class WorldLocate {
    private WorldLocate() { }

    public static final String BIOME_REGISTRY = "minecraft:worldgen/biome";

    /** 찾은 바이옴 이름과 블록 좌표. */
    public record BiomeFound(String biome, int x, int y, int z) {}

    /**
     * 가장 가까운 바이옴(findClosestBiome3d). 노이즈 생성기는 바이옴 원천을 훑고, 평지는 그 월드의 바이옴이 맞으면 제자리다.
     * 월드 원천을 모르거나 못 찾으면 null. cancelled 가 참이 되면 CancellationException.
     */
    public static BiomeFound biome(World world, DataPackManager dataPacks, int ox, int oy, int oz, int radius, int horizontalStep, int verticalStep,
                                   Predicate<String> predicate, BooleanSupplier cancelled) {
        int minY = world.dimensionType().minY(), maxY = minY + world.dimensionType().height();
        int fixedY = Math.max(minY + 1, Math.min(oy, maxY));   // FixedBiomeSource(1.21.9): 높이를 세계 안으로 당긴다
        var ws = world.worldSource();
        if (ws instanceof AnvilWorldSource a) ws = a.base();
        if (ws instanceof NoiseWorldSource gen && gen.flatFixedBiome()) {
            // FixedBiomeSource: 그 바이옴이면 제자리(평지 생성기 — 바이옴 공급자가 있으면 아래 일반 검색)
            String bname = gen.biomeName(gen.flatBiomeId());
            return predicate.test(bname) ? new BiomeFound(bname, ox, fixedY, oz) : null;
        }
        if (ws instanceof NoiseWorldSource gen) {
            var f = BiomeLocator.findClosestBiome3d(ox, oy, oz, radius, horizontalStep, verticalStep, gen.possibleBiomeIds(),
                id -> predicate.test(gen.biomeName(id)), gen::noiseBiomeIdAtQuart, minY, maxY, cancelled);
            return f == null ? null : new BiomeFound(gen.biomeName(f.biomeId()), f.x(), f.y(), f.z());
        }
        if (ws instanceof SuperflatWorldSource flat) {
            List<String> names = dataPacks != null && dataPacks.loot() != null ? dataPacks.loot().registries().entries(BIOME_REGISTRY) : List.of();
            int bid = flat.biomeId();
            String bname = bid >= 0 && bid < names.size() ? names.get(bid) : "";
            return predicate.test(bname) ? new BiomeFound(bname, ox, fixedY, oz) : null;
        }
        return null;
    }

    /** 구조물 찾기 하나. answered 면 플러그인이 답을 정했다(answer 가 null 이면 못 찾은 것) — 찾지 않는다. */
    public record StructureSearch(List<String> structures, int x, int y, int z, int radius, boolean skipKnown, boolean answered, StructureLocator.Found answer) {

        public StructureSearch(List<String> structures, int x, int y, int z, int radius, boolean skipKnown) {
            this(structures, x, y, z, radius, skipKnown, false, null);
        }

        public StructureSearch answered(StructureLocator.Found answer) { return new StructureSearch(structures, x, y, z, radius, skipKnown, true, answer); }
    }

    /**
     * 가장 가까운 구조물 찾기의 앞부분: 플러그인에게 알리고(StructuresLocateEvent — 부른 스레드에서) 무엇을 찾을지 정한다.
     * 찾기({@link #run})는 다른 스레드에서 해도 된다. searchRadius 는 청크, skipKnown 이면 이미 찾아 둔 시작점은 건너뛴다.
     */
    public static StructureSearch begin(World world, List<String> structureIds, int ox, int oy, int oz, int searchRadius, boolean skipKnown) {
        return world.levelServices().gameEvents().structuresLocate(world.dimension(), new StructureSearch(structureIds, ox, oy, oz, searchRadius, skipKnown));
    }

    /** {@link #begin} 이 정한 찾기를 한다(findNearestMapStructure). 구조물을 만들지 않는 월드(노이즈 생성기가 아님)면 null. */
    public static StructureLocator.Found run(World world, StructureSearch s) {
        if (s.answered()) return s.answer();
        NoiseWorldSource gen = NoiseWorldSource.of(world.worldSource());
        return gen == null ? null : gen.structureLocator().findNearest(s.structures(), s.x(), s.y(), s.z(), s.radius(), s.skipKnown());
    }

    /** 가장 가까운 구조물을 이 스레드에서 바로 찾는다. */
    public static StructureLocator.Found structure(World world, List<String> structureIds, int ox, int oy, int oz, int searchRadius, boolean skipKnown) {
        return run(world, begin(world, structureIds, ox, oy, oz, searchRadius, skipKnown));
    }
}
