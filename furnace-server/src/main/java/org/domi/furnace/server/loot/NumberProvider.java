// 바닐라 NumberProvider — 상수·균등·이항·점수. getInt 기본은 Math.round(getFloat).
package org.domi.furnace.server.loot;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.level.storage.loot.providers.number.NumberProvider")
public interface NumberProvider {

    float getFloat(LootContext ctx);

    default int getInt(LootContext ctx) { return Math.round(getFloat(ctx)); }

    record Constant(float value) implements NumberProvider {
        public float getFloat(LootContext ctx) { return value; }
    }

    record Uniform(NumberProvider min, NumberProvider max) implements NumberProvider {
        public int getInt(LootContext ctx) {
            int lo = min.getInt(ctx), hi = max.getInt(ctx);
            return Mth.nextInt(ctx.random(), lo, hi);
        }

        public float getFloat(LootContext ctx) {
            float lo = min.getFloat(ctx), hi = max.getFloat(ctx);
            return Mth.nextFloat(ctx.random(), lo, hi);
        }
    }

    record Binomial(NumberProvider n, NumberProvider p) implements NumberProvider {
        public int getInt(LootContext ctx) {
            int count = n.getInt(ctx);
            float chance = p.getFloat(ctx);
            int successes = 0;
            for (int i = 0; i < count; i++) if (ctx.random().nextFloat() < chance) successes++;
            return successes;
        }

        public float getFloat(LootContext ctx) { return getInt(ctx); }
    }

    /** 점수판 값 — 대상·목표·점수가 없으면 0. */
    record Score(String target, String score, float scale) implements NumberProvider {
        public float getFloat(LootContext ctx) {
            Integer v = ctx.world().score(ctx, target, score);
            return v == null ? 0.0f : v * scale;
        }
    }

    static NumberProvider parse(JsonElement e) {
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) return new Constant(e.getAsFloat());
        if (!e.isJsonObject()) throw new LootParseException("not a number provider: " + e);
        JsonObject o = e.getAsJsonObject();
        if (!o.has("type")) {
            if (o.has("min") && o.has("max")) return new Uniform(parse(o.get("min")), parse(o.get("max")));
            throw new LootParseException("number provider has no type: " + e);
        }
        return switch (LootJson.id(o, "type")) {
            case "minecraft:constant" -> new Constant(LootJson.req(o, "value").getAsFloat());
            case "minecraft:uniform" -> new Uniform(parse(LootJson.req(o, "min")), parse(LootJson.req(o, "max")));
            case "minecraft:binomial" -> new Binomial(parse(LootJson.req(o, "n")), parse(LootJson.req(o, "p")));
            case "minecraft:score" -> {
                JsonElement t = LootJson.req(o, "target");
                String target;
                if (t.isJsonPrimitive()) target = t.getAsString();
                else {
                    JsonObject p = t.getAsJsonObject();
                    target = switch (LootJson.id(p, "type")) {
                        case "minecraft:fixed" -> "fixed:" + LootJson.req(p, "name").getAsString();
                        case "minecraft:context" -> LootJson.req(p, "target").getAsString();
                        default -> throw new LootParseException("unknown score holder provider: " + p.get("type"));
                    };
                }
                if (!target.startsWith("fixed:")) LootCondition.entityTarget(target);
                yield new Score(target, LootJson.req(o, "score").getAsString(), o.has("scale") ? o.get("scale").getAsFloat() : 1.0f);
            }
            default -> throw new LootParseException("unknown number provider: " + o.get("type"));
        };
    }
}
