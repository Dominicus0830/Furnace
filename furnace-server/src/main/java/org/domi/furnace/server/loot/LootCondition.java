// 바닐라 LootItemCondition — JSON 목록은 all_of. 평가 순서·난수 호출이 바닐라와 같아야 한다.
package org.domi.furnace.server.loot;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.function.Predicate;
import org.domi.furnace.server.VanillaPort;

@VanillaPort({
        "net.minecraft.world.level.storage.loot.predicates.LootItemCondition",
        "net.minecraft.world.level.storage.loot.predicates.LootItemConditions"})
public interface LootCondition extends Predicate<LootContext> {

    static boolean allOf(List<LootCondition> conditions, LootContext ctx) {
        for (LootCondition c : conditions) if (!c.test(ctx)) return false;
        return true;
    }

    static List<LootCondition> list(JsonObject o, String key, LootRegistries regs) {
        return LootJson.list(o, key, e -> parse(e, regs));
    }

    /** predicates 파일 하나(바닐라 LootDataType.PREDICATE): 배열이면 all_of, 아니면 조건 하나. 안쪽 조건 자리에는 배열을 못 쓴다. */
    static LootCondition parseFile(JsonElement e, LootRegistries regs) {
        if (!e.isJsonArray()) return parse(e, regs);
        List<LootCondition> terms = new java.util.ArrayList<>();
        for (JsonElement x : e.getAsJsonArray()) terms.add(parse(x, regs));
        return ctx -> allOf(terms, ctx);
    }

    static LootCondition parse(JsonElement e, LootRegistries regs) {
        if (!e.isJsonObject()) throw new LootParseException("Expected condition to be a JsonObject, was " + e);
        JsonObject o = e.getAsJsonObject();
        String type = LootJson.id(o, "condition");
        return switch (type) {
            case "minecraft:inverted" -> { LootCondition t = parse(LootJson.req(o, "term"), regs); yield ctx -> !t.test(ctx); }
            case "minecraft:any_of" -> {
                LootJson.req(o, "terms");
                List<LootCondition> terms = list(o, "terms", regs);
                yield ctx -> { for (LootCondition c : terms) if (c.test(ctx)) return true; return false; };
            }
            case "minecraft:all_of" -> {
                LootJson.req(o, "terms");
                List<LootCondition> terms = list(o, "terms", regs);
                yield ctx -> allOf(terms, ctx);
            }
            case "minecraft:random_chance" -> {
                float chance = LootJson.req(o, "chance").getAsFloat();
                yield ctx -> ctx.random().nextFloat() < chance;
            }
            case "minecraft:random_chance_with_looting" -> {
                float chance = LootJson.req(o, "chance").getAsFloat(), perLevel = LootJson.req(o, "looting_multiplier").getAsFloat();
                yield ctx -> {
                    LootEntity killer = ctx.param(LootParams.ATTACKING_ENTITY);
                    Integer forced = ctx.param(LootParams.LOOTING_MOD);
                    int level = forced != null ? forced : killer == null ? 0 : Enchantments.entityLevel(ctx.registries().enchantment("minecraft:looting"), killer);
                    return ctx.random().nextFloat() < chance + level * perLevel;
                };
            }
            case "minecraft:entity_properties" -> {
                LootParams.Key<LootEntity> target = entityTarget(LootJson.req(o, "entity").getAsString());
                EntityPredicate p = o.has("predicate") ? EntityPredicate.parse(o.get("predicate"), regs) : null;
                yield ctx -> {
                    LootEntity ent = ctx.param(target);
                    if (p == null) return true;
                    return p.matches(ctx, ctx.param(LootParams.ORIGIN), ent);
                };
            }
            case "minecraft:killed_by_player" -> ctx -> ctx.hasParam(LootParams.LAST_DAMAGE_PLAYER);
            case "minecraft:entity_scores" -> {
                String target = LootJson.req(o, "entity").getAsString();
                LootParams.Key<LootEntity> key = entityTarget(target);
                List<java.util.Map.Entry<String, IntRange>> scores = new java.util.ArrayList<>();
                for (var s : LootJson.req(o, "scores").getAsJsonObject().entrySet()) scores.add(java.util.Map.entry(s.getKey(), IntRange.parse(s.getValue())));
                yield ctx -> {
                    if (ctx.param(key) == null) return false;
                    for (var s : scores) {
                        Integer v = ctx.world().score(ctx, target, s.getKey());
                        if (v == null || !s.getValue().matches(ctx, v)) return false;
                    }
                    return true;
                };
            }
            case "minecraft:block_state_property" -> {
                String block = LootJson.id(o, "block");
                if (!regs.exists("minecraft:block", block)) throw new LootParseException("Unknown block " + block);
                java.util.Map<String, JsonElement> props = new java.util.LinkedHashMap<>();
                if (o.has("properties") && !o.get("properties").isJsonNull()) {
                    if (!o.get("properties").isJsonObject()) throw new LootParseException("Expected properties to be a JsonObject");
                    for (var p : o.getAsJsonObject("properties").entrySet()) props.put(p.getKey(), p.getValue());
                }
                checkProperties(block, props.keySet());
                yield ctx -> {
                    LootBlockState s = ctx.param(LootParams.BLOCK_STATE);
                    return s != null && s.block().equals(block) && (props.isEmpty() || StateProperties.matches(props, s));
                };
            }
            case "minecraft:match_tool" -> {
                ItemPredicate p = o.has("predicate") ? ItemPredicate.parse(o.get("predicate"), regs) : null;
                yield ctx -> {
                    LootStack tool = ctx.param(LootParams.TOOL);
                    return tool != null && (p == null || p.test(tool, ctx.registries()));
                };
            }
            case "minecraft:table_bonus" -> {
                String ench = enchantment(o, regs);
                List<Float> chances = LootJson.list(o, "chances", JsonElement::getAsFloat);
                if (chances.isEmpty()) throw new LootParseException("Value must be non-empty: []");
                yield ctx -> {
                    LootStack tool = ctx.param(LootParams.TOOL);
                    int level = tool != null ? Enchantments.itemLevel(ench, tool) : 0;
                    float chance = chances.get(Math.min(level, chances.size() - 1));
                    return ctx.random().nextFloat() < chance;
                };
            }
            case "minecraft:survives_explosion" -> ctx -> {
                Float r = ctx.param(LootParams.EXPLOSION_RADIUS);
                if (r == null) return true;
                float f = 1.0f / r;
                return ctx.random().nextFloat() <= f;
            };
            case "minecraft:damage_source_properties" -> {
                DamageSourcePredicate p = o.has("predicate") ? DamageSourcePredicate.parse(o.get("predicate"), regs) : null;
                yield ctx -> {
                    LootDamageSource src = ctx.param(LootParams.DAMAGE_SOURCE);
                    double[] origin = ctx.param(LootParams.ORIGIN);
                    return origin != null && src != null && (p == null || p.matches(ctx, origin, src));
                };
            }
            case "minecraft:location_check" -> {
                LocationPredicate p = o.has("predicate") ? LocationPredicate.parse(o.get("predicate"), regs) : null;
                int dx = LootJson.integer(o, "offsetX", 0), dy = LootJson.integer(o, "offsetY", 0), dz = LootJson.integer(o, "offsetZ", 0);
                yield ctx -> {
                    double[] origin = ctx.param(LootParams.ORIGIN);
                    return origin != null && (p == null || p.matches(ctx, new double[]{origin[0] + dx, origin[1] + dy, origin[2] + dz}));
                };
            }
            case "minecraft:weather_check" -> {
                Boolean raining = o.has("raining") ? o.get("raining").getAsBoolean() : null;
                Boolean thundering = o.has("thundering") ? o.get("thundering").getAsBoolean() : null;
                yield ctx -> (raining == null || raining == ctx.world().isRaining())
                        && (thundering == null || thundering == ctx.world().isThundering());
            }
            case "minecraft:time_check" -> {
                Long period = o.has("period") ? o.get("period").getAsLong() : null;
                IntRange value = IntRange.parse(LootJson.req(o, "value"));
                yield ctx -> {
                    long t = ctx.world().dayTime();
                    if (period != null) t %= period;
                    return value.matches(ctx, (int) t);
                };
            }
            case "minecraft:value_check" -> {
                NumberProvider value = NumberProvider.parse(LootJson.req(o, "value"));
                IntRange range = IntRange.parse(LootJson.req(o, "range"));
                yield ctx -> range.matches(ctx, value.getInt(ctx));
            }
            case "minecraft:reference" -> {
                String name = LootJson.id(o, "name");
                yield ctx -> ctx.data().testPredicate(name, ctx);
            }
            default -> throw new LootParseException("unknown condition: " + type);
        };
    }

    static String enchantment(JsonObject o, LootRegistries regs) {
        String id = LootJson.id(o, "enchantment");
        if (!regs.exists("minecraft:enchantment", id)) throw new LootParseException("Unknown registry key in minecraft:enchantment: " + id);
        return id;
    }

    /** 바닐라 LootContext.EntityTarget. */
    /** 바닐라 checkState: 그 블록에 없는 속성 이름은 읽기 오류. */
    private static void checkProperties(String block, java.util.Set<String> names) {
        if (names.isEmpty()) return;
        var blocks = org.domi.furnace.server.world.BlockRegistry.load("blocks/" + org.domi.furnace.api.GameVersion.RESOURCE_TAG + ".txt");
        String key = blocks.canonicalKeyOf(blocks.defaultStateId(block));
        if (key == null) return;
        int split = key.indexOf(';');
        java.util.Set<String> known = new java.util.HashSet<>();
        if (split >= 0) for (String kv : key.substring(split + 1).split(",")) known.add(kv.substring(0, kv.indexOf('=')));
        for (String name : names) if (!known.contains(name)) throw new LootParseException("Block " + block + " has no property " + name);
    }

    static LootParams.Key<LootEntity> entityTarget(String name) {
        return switch (name) {
            case "this" -> LootParams.THIS_ENTITY;
            case "killer" -> LootParams.ATTACKING_ENTITY;
            case "direct_killer" -> LootParams.DIRECT_ATTACKING_ENTITY;
            case "killer_player" -> LootParams.LAST_DAMAGE_PLAYER;
            default -> throw new LootParseException("unknown entity target: " + name);
        };
    }
}
