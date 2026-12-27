// 바닐라 LootItemFunction — JSON 목록은 sequence. sequence 외에는 조건(conditions)을 먼저 보고, 맞으면 적용한다.
package org.domi.furnace.server.loot;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.domi.furnace.server.VanillaPort;

@VanillaPort({
        "net.minecraft.world.level.storage.loot.functions.LootItemFunction",
        "net.minecraft.world.level.storage.loot.functions.LootItemFunctions"})
public interface LootFunction extends BiFunction<LootStack, LootContext, LootStack> {

    Logger LOG = LoggerFactory.getLogger(LootFunction.class);

    /** 바닐라 LootItemFunctions.compose — 목록 순서대로. */
    static LootFunction compose(List<LootFunction> fns) {
        if (fns.isEmpty()) return (s, c) -> s;
        if (fns.size() == 1) return fns.get(0);
        return (s, c) -> {
            for (LootFunction f : fns) s = f.apply(s, c);
            return s;
        };
    }

    static List<LootFunction> list(JsonObject o, String key, LootRegistries regs) {
        return LootJson.list(o, key, e -> parse(e, regs));
    }

    /** item_modifiers 파일 하나(바닐라 LootDataType.MODIFIER): 배열이면 순서대로, 아니면 함수 하나. */
    static LootFunction parseFile(JsonElement e, LootRegistries regs) {
        if (!e.isJsonArray()) return parse(e, regs);
        List<LootFunction> fns = new ArrayList<>();
        for (JsonElement x : e.getAsJsonArray()) fns.add(parse(x, regs));
        return compose(fns);
    }

    static LootFunction parse(JsonElement e, LootRegistries regs) {
        if (!e.isJsonObject()) throw new LootParseException("Expected function to be a JsonObject, was " + e);
        JsonObject o = e.getAsJsonObject();
        String type = LootJson.id(o, "function");
        List<LootCondition> conditions = LootCondition.list(o, "conditions", regs);
        LootFunction run = body(type, o, regs);
        if (conditions.isEmpty()) return run;
        return (s, c) -> LootCondition.allOf(conditions, c) ? run.apply(s, c) : s;
    }

    @SuppressWarnings("unchecked")
    private static LootFunction body(String type, JsonObject o, LootRegistries regs) {
        return switch (type) {
            case "minecraft:set_count" -> {
                NumberProvider count = NumberProvider.parse(LootJson.req(o, "count"));
                boolean add = LootJson.bool(o, "add", false);
                yield (s, c) -> {
                    int n = (add ? s.count() : 0) + count.getInt(c);
                    s.setCount(Mth.clamp(n, 0, s.maxStackSize()));
                    return s;
                };
            }
            case "minecraft:explosion_decay" -> (s, c) -> {
                Float radius = c.param(LootParams.EXPLOSION_RADIUS);
                if (radius != null) {
                    float f = 1.0f / radius;
                    int n = s.count(), kept = 0;
                    for (int i = 0; i < n; i++) if (c.random().nextFloat() <= f) kept++;
                    s.setCount(kept);
                }
                return s;
            };
            case "minecraft:looting_enchant" -> {
                NumberProvider count = NumberProvider.parse(LootJson.req(o, "count"));
                int limit = LootJson.integer(o, "limit", 0);
                yield (s, c) -> {
                    LootEntity attacker = c.param(LootParams.ATTACKING_ENTITY);
                    if (attacker != null) {
                        Integer forced = c.param(LootParams.LOOTING_MOD);
                        int level = forced != null ? forced : Enchantments.entityLevel(c.registries().enchantment("minecraft:looting"), attacker);
                        if (level <= 0) return s;
                        float f = (float) level * count.getFloat(c);
                        s.grow(Math.round(f));
                        if (limit > 0) s.limitSize(limit);
                    }
                    return s;
                };
            }
            case "minecraft:limit_count" -> {
                IntRange limit = IntRange.parse(LootJson.req(o, "limit"));
                yield (s, c) -> { s.setCount(limit.clamp(c, s.count())); return s; };
            }
            case "minecraft:apply_bonus" -> applyBonus(o, regs);
            case "minecraft:enchant_randomly" -> {
                List<Enchantment> listed = new ArrayList<>();
                if (o.has("enchantments")) {
                    for (JsonElement x : o.getAsJsonArray("enchantments")) {
                        Enchantment en = regs.enchantment(LootJson.id(x.getAsString()));
                        if (en == null) throw new LootParseException("Unknown enchantment '" + x.getAsString() + "'");
                        listed.add(en);
                    }
                }
                yield (s, c) -> {
                    boolean book = s.is("minecraft:book");
                    List<Enchantment> list = new ArrayList<>();
                    if (listed.isEmpty()) {
                        for (Enchantment en : c.registries().enchantments().values()) {
                            if (en.discoverable() && !EnchantmentToggles.isDisabled(en.id()) && (book || en.isSupportedItem(s, c.registries()))) list.add(en);
                        }
                    } else {
                        for (Enchantment en : listed) if (!EnchantmentToggles.isDisabled(en.id())) list.add(en);
                    }
                    if (list.isEmpty()) {
                        LOG.warn("Couldn't find a compatible enchantment for {}", s);
                        return s;
                    }
                    Enchantment pick = list.get(c.random().nextInt(list.size()));
                    int level = Mth.nextInt(c.random(), pick.minLevel(), pick.maxLevel());
                    if (book) {
                        s = new LootStack("minecraft:enchanted_book", 1);
                        Enchantments.addStored(s, pick.id(), level);
                    } else {
                        Enchantments.enchant(s, pick.id(), level);
                    }
                    return s;
                };
            }
            case "minecraft:enchant_with_levels" -> {
                NumberProvider levels = NumberProvider.parse(LootJson.req(o, "levels"));
                boolean treasure = LootJson.bool(o, "treasure", false);
                yield (s, c) -> Enchantments.enchantItem(c.random(), s, levels.getInt(c), treasure, c.registries());
            }
            case "minecraft:set_damage" -> {
                NumberProvider damage = NumberProvider.parse(LootJson.req(o, "damage"));
                boolean add = LootJson.bool(o, "add", false);
                yield (s, c) -> {
                    if (s.isDamageable()) {
                        int max = s.maxDamage();
                        float existing = add ? 1.0f - (float) s.damage() / (float) max : 0.0f;
                        float remaining = 1.0f - Mth.clamp(damage.getFloat(c) + existing, 0.0f, 1.0f);
                        s.setDamage(Mth.floor(remaining * (float) max));
                    } else {
                        LOG.warn("Couldn't set damage of loot item {}", s);
                    }
                    return s;
                };
            }
            case "minecraft:furnace_smelt" -> (s, c) -> {
                if (s.isEmpty()) return s;
                LootStack out = c.world().smeltingResult(s);
                if (out != null && !out.isEmpty()) {
                    out.setCount(s.count());
                    return out;
                }
                LOG.warn("Couldn't smelt {} because there is no smelting recipe", s);
                return s;
            };
            case "minecraft:exploration_map" -> {
                String destination = o.has("destination") ? LootJson.id(o.get("destination").getAsString()) : "minecraft:on_treasure_maps";
                String wanted = o.has("decoration") ? o.get("decoration").getAsString().toLowerCase(java.util.Locale.ROOT) : "mansion";
                boolean known = wanted.indexOf(':') < 0 && org.domi.furnace.server.map.MapDecorationType.byName(wanted) != null;
                if (!known) LOG.error("Error while parsing loot table decoration entry. Found {}. Defaulting to {}", wanted, "mansion");
                String decoration = known ? wanted : "mansion";
                int zoom = LootJson.integer(o, "zoom", 2), radius = LootJson.integer(o, "search_radius", 50);
                boolean skip = LootJson.bool(o, "skip_existing_chunks", true);
                yield (s, c) -> {
                    if (!s.is("minecraft:map")) return s;
                    double[] origin = c.param(LootParams.ORIGIN);
                    if (origin != null) {
                        int[] pos = c.world().findNearestMapStructure(destination, origin, radius, skip);
                        if (pos != null) {
                            LootStack map = c.world().createExplorationMap(pos[0], pos[1], zoom, decoration);
                            if (map != null) return map;
                        }
                    }
                    return s;
                };
            }
            case "minecraft:reference" -> {
                String name = LootJson.id(o, "name");
                yield (s, c) -> c.data().applyModifier(name, s, c);
            }
            default -> {
                LootFunction f = ItemFunctions.parse(type, o, regs);
                if (f == null) throw new LootParseException("loot function not supported yet: " + type);
                yield f;
            }
        };
    }

    private static LootFunction applyBonus(JsonObject o, LootRegistries regs) {
        String ench = LootCondition.enchantment(o, regs);
        String formula = LootJson.id(o, "formula");
        JsonObject p = o.has("parameters") ? o.getAsJsonObject("parameters") : new JsonObject();
        interface Formula { int calc(org.domi.furnace.server.world.gen.noise.NoiseRandom r, int count, int level); }
        Formula f = switch (formula) {
            case "minecraft:binomial_with_bonus_count" -> {
                int extra = LootJson.req(p, "extra").getAsInt();
                float probability = LootJson.req(p, "probability").getAsFloat();
                yield (r, count, level) -> {
                    for (int i = 0; i < level + extra; i++) if (r.nextFloat() < probability) count++;
                    return count;
                };
            }
            case "minecraft:uniform_bonus_count" -> {
                int mult = LootJson.req(p, "bonusMultiplier").getAsInt();
                yield (r, count, level) -> count + r.nextInt(mult * level + 1);
            }
            case "minecraft:ore_drops" -> (r, count, level) -> {
                if (level > 0) {
                    int bonus = r.nextInt(level + 2) - 1;
                    if (bonus < 0) bonus = 0;
                    return count * (bonus + 1);
                }
                return count;
            };
            default -> throw new LootParseException("unknown bonus formula: " + formula);
        };
        return (s, c) -> {
            LootStack tool = c.param(LootParams.TOOL);
            if (tool != null) {
                int level = Enchantments.itemLevel(ench, tool);
                s.setCount(f.calc(c.random(), s.count(), level));
            }
            return s;
        };
    }
}
