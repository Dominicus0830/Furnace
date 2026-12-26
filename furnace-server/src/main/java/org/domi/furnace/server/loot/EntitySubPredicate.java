// 바닐라 1.20.1 EntitySubPredicate(type_specific) — 번개·낚시찌·플레이어·슬라임과 변종 조건. 값은 읽을 때 모두 풀어 두고, 잘못된 값은 읽기 오류다.
package org.domi.furnace.server.loot;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.stats.PlayerStats;

@VanillaPort({"net.minecraft.advancements.critereon.EntitySubPredicate", "net.minecraft.advancements.critereon.EntityVariantPredicate",
        "net.minecraft.advancements.critereon.LighthingBoltPredicate", "net.minecraft.advancements.critereon.FishingHookPredicate",
        "net.minecraft.advancements.critereon.SlimePredicate", "net.minecraft.advancements.critereon.PlayerPredicate"})
@FunctionalInterface
public interface EntitySubPredicate {

    boolean matches(LootContext ctx, double[] origin, LootEntity entity);

    /** 변종을 열거형 이름으로 적는 종류와 그 이름들. */
    Map<String, List<String>> ENUM_VARIANTS = Map.of(
            "axolotl", List.of("lucy", "wild", "gold", "cyan", "blue"),
            "boat", List.of("oak", "spruce", "birch", "jungle", "acacia", "cherry", "dark_oak", "mangrove", "bamboo"),
            "fox", List.of("red", "snow"),
            "mooshroom", List.of("red", "brown"),
            "rabbit", List.of("brown", "white", "black", "white_splotched", "gold", "salt", "evil"),
            "horse", List.of("white", "creamy", "chestnut", "brown", "black", "gray", "dark_brown"),
            "llama", List.of("creamy", "white", "brown", "gray"),
            "parrot", List.of("red_blue", "blue", "green", "yellow_blue", "gray"),
            "tropical_fish", List.of("kob", "sunstreak", "snooper", "dasher", "brinely", "spotty", "flopper", "stripey", "glitter", "blockfish",
                    "betty", "clayfish"));

    /** 변종을 레지스트리 이름으로 적는 종류. */
    Map<String, String> REGISTRY_VARIANTS = Map.of("cat", "minecraft:cat_variant", "frog", "minecraft:frog_variant",
            "painting", "minecraft:painting_variant", "villager", "minecraft:villager_type");

    /** 없거나 null, 또는 type 이 없으면 null(ANY). type 이름은 네임스페이스 없이 그대로 견준다. */
    static EntitySubPredicate parse(JsonElement e, LootRegistries regs) {
        if (LootJson.absent(e)) return null;
        JsonObject o = LootJson.object(e, "type_specific");
        if (!o.has("type")) return null;
        String type = LootJson.string(o, "type");
        return switch (type) {
            case "any" -> null;
            case "lightning" -> lightning(o, regs);
            case "fishing_hook" -> {
                if (!o.has("in_open_water")) yield null;   // FishingHookPredicate.ANY: 낚시찌가 아니어도 맞는다
                Boolean open = LootJson.bool(o.get("in_open_water"), "in_open_water");
                yield (ctx, origin, x) -> open.equals(x.typeSpecific("in_open_water"));
            }
            case "player" -> player(o, regs);
            case "slime" -> {
                Bounds size = Bounds.ints(o.get("size"));
                yield (ctx, origin, x) -> x.typeSpecific("size") instanceof Integer n && size.matches(n);
            }
            default -> variant(type, o.get("variant"), regs);
        };
    }

    private static EntitySubPredicate variant(String type, JsonElement v, LootRegistries regs) {
        List<String> names = ENUM_VARIANTS.get(type);
        String registry = REGISTRY_VARIANTS.get(type);
        if (names == null && registry == null) throw new LootParseException("Unknown sub-predicate type: " + type);
        if (v == null) throw new LootParseException("Missing variant field");
        if (!v.isJsonPrimitive() || !v.getAsJsonPrimitive().isString()) throw new LootParseException("Not a string: " + v);
        String raw = names != null ? v.getAsString() : LootJson.id(v.getAsString());
        // 주민 종류 레지스트리만 기본값(plains)이 있어, 모르는 이름도 받고 그 값으로 본다
        String want = type.equals("villager") && !regs.exists(registry, raw) ? "minecraft:plains" : raw;
        if (names != null ? !names.contains(want) : !regs.exists(registry, want)) throw new LootParseException("Unknown " + type + " variant: " + want);
        EntityPredicate.variantUsed = true;
        return (ctx, origin, x) -> isKind(type, x.type()) && want.equals(x.typeSpecific("variant"));
    }

    /** 조건 종류가 보는 엔티티 종류(다른 종류의 같은 변종 이름과 섞이지 않게). */
    private static boolean isKind(String type, String entity) {
        return switch (type) {
            case "boat" -> entity.equals("minecraft:boat") || entity.equals("minecraft:chest_boat");
            case "llama" -> entity.equals("minecraft:llama") || entity.equals("minecraft:trader_llama");
            case "villager" -> entity.equals("minecraft:villager") || entity.equals("minecraft:zombie_villager");   // VillagerDataHolder
            default -> entity.equals("minecraft:" + type);
        };
    }

    private static EntitySubPredicate lightning(JsonObject o, LootRegistries regs) {
        Bounds fires = Bounds.ints(o.get("blocks_set_on_fire"));
        EntityPredicate struck = EntityPredicate.parse(o.get("entity_struck"), regs);
        return (ctx, origin, x) -> {
            if (!(x.typeSpecific("blocks_set_on_fire") instanceof Integer n) || !fires.matches(n)) return false;
            if (struck == null) return true;
            // 바닐라는 맞은 엔티티를 바깥 조건의 원점 그대로 검사한다
            if (x.typeSpecific("entity_struck") instanceof List<?> hit) {
                for (Object h : hit) if (h instanceof LootEntity he && struck.matches(ctx, origin, he)) return true;
            }
            return false;
        };
    }

    // ------------------------------------------------------------------ 플레이어

    /** 바닐라 GameType 이름. 모르는 이름이면 조건이 없다(GameType.byName(s, null)). */
    List<String> GAME_MODES = List.of("survival", "creative", "adventure", "spectator");

    /** 바닐라 stat_type 레지스트리 9종 → 값을 찾는 레지스트리의 기본값(블록·아이템·엔티티 종류는 모르는 이름이 기본값으로 바뀐다. custom 은 오류). */
    Map<String, String> STAT_DEFAULTS = Map.of("minecraft:mined", "minecraft:air", "minecraft:crafted", "minecraft:air", "minecraft:used", "minecraft:air",
            "minecraft:broken", "minecraft:air", "minecraft:picked_up", "minecraft:air", "minecraft:dropped", "minecraft:air",
            "minecraft:killed", "minecraft:pig", "minecraft:killed_by", "minecraft:pig", "minecraft:custom", "");

    /** AdvancementPredicate: 다 이뤘나(done) 또는 기준마다 이뤘나(criteria). 둘 중 하나만 있다. */
    record AdvancementCheck(Boolean done, Map<String, Boolean> criteria) {}

    private static EntitySubPredicate player(JsonObject o, LootRegistries regs) {
        Bounds level = Bounds.ints(o.get("level"));
        String mode = o.has("gamemode") ? LootJson.string(o, "gamemode") : "";
        String gamemode = GAME_MODES.contains(mode) ? mode : null;
        Map<String, Bounds> stats = new LinkedHashMap<>();
        if (o.has("stats")) {
            for (JsonElement x : LootJson.array(o.get("stats"), "stats")) {
                JsonObject s = LootJson.object(x, "stats entry");
                String type = LootJson.location(s.get("type"), "type");
                if (!STAT_DEFAULTS.containsKey(type)) throw new LootParseException("Invalid stat type: " + type);
                String stat = LootJson.location(s.get("stat"), "stat");
                if (ItemContext.installed() && !PlayerStats.isValid(new PlayerStats.Stat(type, stat))) {
                    if (type.equals("minecraft:custom")) throw new LootParseException("Unknown object " + stat + " for stat type " + type);
                    stat = STAT_DEFAULTS.get(type);
                }
                stats.put("stat:" + type + "|" + stat, Bounds.ints(s.get("value")));
            }
        }
        Map<String, Boolean> recipes = new LinkedHashMap<>();
        for (var r : LootJson.objectOrEmpty(o, "recipes").entrySet()) recipes.put("recipe:" + LootJson.id(r.getKey()), LootJson.bool(r.getValue(), "recipe present"));
        Map<String, AdvancementCheck> advancements = new LinkedHashMap<>();
        for (var a : LootJson.objectOrEmpty(o, "advancements").entrySet()) {
            String key = "advancement:" + LootJson.id(a.getKey());
            if (a.getValue().isJsonPrimitive()) {
                advancements.put(key, new AdvancementCheck(a.getValue().getAsBoolean(), null));
                continue;
            }
            Map<String, Boolean> criteria = new LinkedHashMap<>();
            for (var c : LootJson.object(a.getValue(), "criterion data").entrySet()) criteria.put(c.getKey(), LootJson.bool(c.getValue(), "criterion test"));
            advancements.put(key, new AdvancementCheck(null, criteria));
        }
        EntityPredicate lookingAt = EntityPredicate.parse(o.get("looking_at"), regs);
        if (lookingAt != null && !EntityPredicate.LIVE_VIEW_ONLY.get()) EntityPredicate.lookingAtUsed = true;

        return (ctx, origin, e) -> {
            if (!(e.typeSpecific("level") instanceof Integer n) || !level.matches(n)) return false;
            if (gamemode != null && !gamemode.equals(e.typeSpecific("gamemode"))) return false;
            for (var s : stats.entrySet()) if (!(e.typeSpecific(s.getKey()) instanceof Integer v) || !s.getValue().matches(v)) return false;
            for (var r : recipes.entrySet()) if (!r.getValue().equals(e.typeSpecific(r.getKey()))) return false;
            for (var a : advancements.entrySet()) {
                Object done = e.typeSpecific(a.getKey());
                if (done == null) return false;   // 없는 발전 과제
                AdvancementCheck want = a.getValue();
                if (want.done() != null) {
                    if (!want.done().equals(done)) return false;
                    continue;
                }
                for (var c : want.criteria().entrySet()) if (!c.getValue().equals(e.typeSpecific(a.getKey() + "|" + c.getKey()))) return false;
            }
            // 시선 레이캐스트와 hasLineOfSight 는 LootEntity 쪽이 하고(벽 뒤면 null), 아래 조건은 플레이어 위치를 원점으로 본다
            return lookingAt == null || e.typeSpecific("looking_at") instanceof LootEntity target && lookingAt.matches(ctx, e.position(), target);
        };
    }
}
