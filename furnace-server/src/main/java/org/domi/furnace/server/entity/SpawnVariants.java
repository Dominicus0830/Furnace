// 1.21.8 몹 변종: wolf/cat/frog/pig/cow/chicken_variant·wolf_sound_variant 는 데이터 주도 레지스트리다. 스폰 조건(spawn_conditions)으로 고른다.
package org.domi.furnace.server.entity;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.data.DynamicRegistries;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.gen.BiomeTags;
import org.domi.furnace.server.world.gen.structure.StructureRegistry;

/** 변종 번호는 지금 레지스트리 목록의 자리(= 네트워크 번호)다. */
@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.variant.PriorityProvider")
public final class SpawnVariants {

    public static final String WOLF = "minecraft:wolf_variant", CAT = "minecraft:cat_variant", FROG = "minecraft:frog_variant",
            PIG = "minecraft:pig_variant", COW = "minecraft:cow_variant", CHICKEN = "minecraft:chicken_variant",
            WOLF_SOUND = "minecraft:wolf_sound_variant";

    private SpawnVariants() {}

    public static List<String> ids(String registry) { return RegistrySet.current().entries(registry); }

    /** id(namespace 생략 가능) → 번호, 없으면 -1. */
    public static int indexOf(String registry, String id) {
        return RegistrySet.current().indexOf(registry, id.indexOf(':') < 0 ? "minecraft:" + id : id);
    }

    /** VariantUtils.getDefaultOrAny: 기본 항목, 없으면 아무 것(첫 항목). */
    public static int defaultIndex(String registry, String defaultId) {
        int i = indexOf(registry, defaultId);
        return i >= 0 ? i : 0;
    }

    /** 번호 → id(범위 밖이면 기본 id). */
    public static String idAt(String registry, int index, String defaultId) {
        var l = ids(registry);
        return index >= 0 && index < l.size() ? l.get(index) : defaultId;
    }

    /** 아이템 컴포넌트 값(id 문자열, 또는 EitherHolder 의 키만 가진 꼴) → 번호, 없으면 -1. */
    public static int componentIndex(String registry, Object value) {
        Object v = value instanceof java.util.Map<?, ?> m ? m.get(org.domi.furnace.server.item.DataComponents.KEY_ONLY) : value;
        return v instanceof String s ? indexOf(registry, s) : -1;
    }

    /** 색 컴포넌트 값(염료 이름) → 색, 모르면 null. */
    static DyeColor dye(Object value) {
        for (DyeColor c : DyeColor.values()) if (c.key().equals(value)) return c;
        return null;
    }

    /** Registry.getRandom: 난수 1회. 비었으면 -1(난수 없음). */
    public static int random(String registry, RandomSource random) {
        int n = ids(registry).size();
        return n == 0 ? -1 : random.nextInt(n);
    }

    private record Candidate(int index, int priority, JsonObject condition) {}

    /**
     * VariantUtils.selectVariantToSpawn: 우선순위가 높은 것부터(같으면 레지스트리 순서) 조건을 보고, 처음 통과한 우선순위에서
     * 통과한 것들 중 하나를 고른다(난수 1회). 없으면 -1(난수 없음).
     */
    public static int select(ChunkLevel level, String registry, Pos pos, RandomSource random) {
        List<String> ids = ids(registry);
        var dyn = DynamicRegistries.current();
        List<Candidate> all = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            String id = ids.get(i);
            JsonObject def = dyn == null ? null : dyn.definition(registry, id);
            if (def == null) def = builtin(registry, id);
            if (def == null || !def.has("spawn_conditions")) continue;
            for (JsonElement e : def.getAsJsonArray("spawn_conditions")) {
                JsonObject s = e.getAsJsonObject();
                all.add(new Candidate(i, s.get("priority").getAsInt(), s.has("condition") ? s.getAsJsonObject("condition") : null));
            }
        }
        all.sort((a, b) -> Integer.compare(b.priority(), a.priority()));   // 안정 정렬
        List<Integer> out = new ArrayList<>();
        int best = Integer.MIN_VALUE;
        for (Candidate c : all) {
            if (c.priority() < best) continue;
            if (test(level, pos, c.condition())) {
                best = c.priority();
                out.add(c.index());
            }
        }
        return out.isEmpty() ? -1 : out.get(random.nextInt(out.size()));
    }

    private static boolean test(ChunkLevel level, Pos pos, JsonObject condition) {
        if (condition == null) return true;
        String type = condition.get("type").getAsString();
        return switch (type.startsWith("minecraft:") ? type.substring(10) : type) {
            case "biome" -> {
                String biome = level.biomeAt(pos.x(), pos.y(), pos.z());
                yield matches(condition.get("biomes"), biome, tag -> BiomeTags.is(biome, tag));
            }
            case "moon_brightness" -> {
                JsonElement range = condition.get("range");
                float moon = level.moonBrightness();
                if (range.isJsonPrimitive()) yield moon == range.getAsDouble();
                JsonObject r = range.getAsJsonObject();
                yield (!r.has("min") || moon >= r.get("min").getAsDouble()) && (!r.has("max") || moon <= r.get("max").getAsDouble());
            }
            case "structure" -> {
                for (var ref : level.structuresAt(pos)) {
                    if (!ref.hasPieceAt(pos.x(), pos.y(), pos.z())) continue;
                    if (matches(condition.get("structures"), ref.id(), tag -> {
                        var members = StructureRegistry.structureTag(tag);
                        return members != null && members.contains(ref.id());
                    })) yield true;
                }
                yield false;
            }
            default -> false;
        };
    }

    /** HolderSet 꼴("#태그", id 하나, id 목록)이 id 를 담는가. */
    private static boolean matches(JsonElement set, String id, java.util.function.Predicate<String> inTag) {
        if (id == null) return false;
        if (set.isJsonArray()) {
            for (var e : set.getAsJsonArray()) if (full(e.getAsString()).equals(id)) return true;
            return false;
        }
        String s = set.getAsString();
        return s.startsWith("#") ? inTag.test(full(s.substring(1))) : full(s).equals(id);
    }

    private static String full(String id) { return id.indexOf(':') < 0 ? "minecraft:" + id : id; }

    /** 바닐라 데이터를 읽지 못하고 돌 때(시험 등)의 내장 정의 — 1.21.8 의 *_variant/*.json 과 같은 스폰 조건. */
    private static JsonObject builtin(String registry, String id) {
        if (!id.startsWith("minecraft:")) return null;
        String name = id.substring(10);
        String conditions = switch (registry) {
            case WOLF -> switch (name) {
                case "pale" -> fallback();
                case "spotted" -> biome("#minecraft:is_savanna");
                case "snowy" -> biome("minecraft:grove");
                case "black" -> biome("minecraft:old_growth_pine_taiga");
                case "ashen" -> biome("minecraft:snowy_taiga");
                case "rusty" -> biome("#minecraft:is_jungle");
                case "woods" -> biome("minecraft:forest");
                case "chestnut" -> biome("minecraft:old_growth_spruce_taiga");
                case "striped" -> biome("#minecraft:is_badlands");
                default -> null;
            };
            case CAT -> name.equals("all_black")
                    ? "{\"condition\":{\"type\":\"structure\",\"structures\":\"#minecraft:cats_spawn_as_black\"},\"priority\":1},"
                            + "{\"condition\":{\"type\":\"moon_brightness\",\"range\":{\"min\":0.9}},\"priority\":0}"
                    : fallback();
            case FROG -> switch (name) {
                case "temperate" -> fallback();
                case "warm" -> biome("#minecraft:spawns_warm_variant_frogs");
                case "cold" -> biome("#minecraft:spawns_cold_variant_frogs");
                default -> null;
            };
            case PIG, COW, CHICKEN -> switch (name) {
                case "temperate" -> fallback();
                case "warm" -> biome("#minecraft:spawns_warm_variant_farm_animals");
                case "cold" -> biome("#minecraft:spawns_cold_variant_farm_animals");
                default -> null;
            };
            default -> null;
        };
        return conditions == null ? null : com.google.gson.JsonParser.parseString("{\"spawn_conditions\":[" + conditions + "]}").getAsJsonObject();
    }

    private static String fallback() { return "{\"priority\":0}"; }

    private static String biome(String set) { return "{\"condition\":{\"type\":\"biome\",\"biomes\":\"" + set + "\"},\"priority\":1}"; }
}
