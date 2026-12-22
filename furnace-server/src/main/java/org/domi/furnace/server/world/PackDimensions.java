// 데이터 팩이 더한 차원(dimension/<이름>.json 가운데 바닐라 셋이 아닌 것) — 시작 때 기본 차원과 함께 띄울 목록.
//  - 바닐라 WorldDimensions.bake: 팩의 정의가 먼저이고, 팩에 없으면 level.dat 에 적힌 것이다. 그래서 팩을 빼도 바닐라 자료만 쓰는 차원은 그대로 남는다.
//  - 바닐라는 level.dat 의 차원이 없는 타입·바이옴을 가리키면 월드를 열지 않는다. 여기서는 그 차원만 띄우지 않고 알린다(정의와 청크 파일은 남긴다).
//  - 저장 폴더는 dimensions/<이름공간>/<경로>, 규칙·시각·날씨·보더·시드는 네더·엔드처럼 오버월드 것이다.
package org.domi.furnace.server.world;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.gen.GeneratorSpec;
import org.domi.furnace.server.world.gen.WorldgenPacks;
import org.domi.furnace.server.world.storage.LevelData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PackDimensions {

    private static final Logger log = LoggerFactory.getLogger("Worlds");

    /** 띄울 차원 하나. generator 가 null 이면 모든 블록 상태 격자(minecraft:debug). */
    public record Stem(DimensionType type, GeneratorSpec generator) {}

    private PackDimensions() {}

    /**
     * 띄울 차원들(팩 파일 순서, 그다음 level.dat 에만 있는 것). 팩의 정의는 level.dat 에도 적는다.
     * 서버 시작 때 데이터 팩을 읽은 뒤 한 번 부른다.
     */
    public static List<Stem> load(LevelData level, RegistrySet registries) {
        WorldgenPacks packs = WorldgenPacks.current();
        Set<String> seen = new LinkedHashSet<>();
        for (DimensionType t : DimensionType.ALL) seen.add(t.levelKey());
        List<Stem> out = new ArrayList<>();
        for (WorldgenPacks.Item it : packs.items(WorldgenPacks.Kind.DIMENSION).values()) {
            String key = it.id().toString();
            if (!seen.add(key)) continue;
            try {
                NbtCompound stored = GeneratorSpec.stemNbt(it.json());
                out.add(stem(packs, key, stored, registries));
                level.dimension(key, stored);
            } catch (RuntimeException e) {
                packs.reject(it, WorldgenPacks.Kind.DIMENSION, String.valueOf(e.getMessage()));
            }
        }
        for (String key : level.dimensionKeys()) {
            if (!seen.add(key)) continue;
            try {
                out.add(stem(packs, key, level.dimension(key), registries));
            } catch (RuntimeException e) {
                log.warn(Lang.t("world.stored-dimension-skipped", key, e.getMessage()));
            }
        }
        return out;
    }

    private static Stem stem(WorldgenPacks packs, String key, NbtCompound def, RegistrySet registries) {
        ResourceId id = ResourceId.parse(key);
        for (String part : id.path().split("/", -1)) {   // 저장 폴더 이름이 된다
            if (part.isEmpty() || part.equals(".") || part.equals("..")) throw new IllegalArgumentException("unusable dimension path " + key);
        }
        if (!(def.tags().get("type") instanceof String typeKey)) throw new IllegalArgumentException("No key type");
        DimensionType type = PackDimensionTypes.named(packs, ResourceId.parse(typeKey).toString());
        NbtCompound gen = def.contains("generator") ? def.getCompound("generator") : null;
        if (gen == null) throw new IllegalArgumentException("No key generator");
        if ("minecraft:debug".equals(gen.tags().get("type"))) return new Stem(type.forPack(key, type.gen()), null);
        GeneratorSpec spec = GeneratorSpec.fromStem(key, gen, registries);
        return new Stem(type.forPack(key, spec.family()), spec);
    }

    /** Bukkit 식 월드 이름(CraftBukkit loadWorld0: level-name + "_" + 이름공간 + "_" + 경로). */
    public static String worldName(String levelName, String levelKey) {
        ResourceId id = ResourceId.parse(levelKey);
        return levelName + "_" + id.namespace() + "_" + id.path();
    }
}
