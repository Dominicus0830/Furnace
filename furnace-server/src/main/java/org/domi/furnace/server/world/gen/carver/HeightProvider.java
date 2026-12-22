// 바닐라 HeightProvider 포팅 — carver 시작 Y 와 구조물 시작 높이(start_height·height). 난수 소비 순서까지 바닐라와 같다.
package org.domi.furnace.server.world.gen.carver;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.levelgen.heightproviders.HeightProvider")
public interface HeightProvider {

    int sample(LegacyRandom random, int minY, int height);

    /** 바닐라 HeightProvider.CODEC: 앵커({"absolute": 64} 등)를 바로 적었거나 {"type": …} 객체. */
    static HeightProvider fromJson(JsonObject json) {
        if (!json.has("type")) return new Constant(anchor(json, null));
        String type = json.get("type").getAsString();
        return switch (type.indexOf(':') < 0 ? "minecraft:" + type : type) {
            case "minecraft:constant" -> new Constant(anchor(json, "value"));
            case "minecraft:uniform" -> new Uniform(anchor(json, "min_inclusive"), anchor(json, "max_inclusive"));
            case "minecraft:biased_to_bottom" -> new BiasedToBottom(anchor(json, "min_inclusive"), anchor(json, "max_inclusive"), positive(json, "inner", 1));
            case "minecraft:very_biased_to_bottom" -> new VeryBiasedToBottom(anchor(json, "min_inclusive"), anchor(json, "max_inclusive"), positive(json, "inner", 1));
            case "minecraft:trapezoid" -> new Trapezoid(anchor(json, "min_inclusive"), anchor(json, "max_inclusive"),
                json.has("plateau") ? json.get("plateau").getAsInt() : 0);
            case "minecraft:weighted_list" -> {
                List<WeightedList.Entry> entries = new ArrayList<>();
                for (JsonElement e : json.getAsJsonArray("distribution")) {
                    JsonObject o = e.getAsJsonObject();
                    entries.add(new WeightedList.Entry(positive(o, "weight", 0), fromJson(o.getAsJsonObject("data"))));
                }
                if (entries.isEmpty()) throw new IllegalArgumentException("weighted_list height provider has no entries");
                yield new WeightedList(List.copyOf(entries));
            }
            default -> throw new IllegalArgumentException("Unknown HeightProvider: " + type);
        };
    }

    private static JsonObject anchor(JsonObject o, String key) {
        JsonObject a = key == null ? o : o.getAsJsonObject(key);
        if (a == null) throw new IllegalArgumentException("height provider has no " + key + ": " + o);
        resolveAnchor(a, 0, 0);   // 모르는 앵커는 읽을 때 거른다
        return a;
    }

    /** 1 이상(없으면 fallback — 0 이면 꼭 있어야 한다). */
    private static int positive(JsonObject o, String key, int fallback) {
        int v = o.has(key) ? o.get(key).getAsInt() : fallback;
        if (v < 1) throw new IllegalArgumentException(key + " must be positive: " + o);
        return v;
    }

    /** 바닐라 Mth.nextInt(random, min, max): 빈 범위면 난수를 쓰지 않는다. */
    private static int between(LegacyRandom random, int min, int max) {
        return min >= max ? min : random.nextInt(max - min + 1) + min;
    }

    static int resolveAnchor(JsonObject anchor, int minY, int height) {
        if (anchor.has("above_bottom")) return minY + anchor.get("above_bottom").getAsInt();
        if (anchor.has("below_top"))    return minY + height - 1 - anchor.get("below_top").getAsInt();
        if (anchor.has("absolute"))     return anchor.get("absolute").getAsInt();
        throw new IllegalArgumentException("Unknown anchor: " + anchor);
    }

    record Uniform(JsonObject minAnchor, JsonObject maxAnchor) implements HeightProvider {
        @Override
        public int sample(LegacyRandom random, int minY, int height) {
            int min = resolveAnchor(minAnchor, minY, height);
            int max = resolveAnchor(maxAnchor, minY, height);
            if (min > max) return min;
            return min + random.nextInt(max - min + 1);
        }
    }

    record Constant(JsonObject value) implements HeightProvider {
        @Override
        public int sample(LegacyRandom random, int minY, int height) { return resolveAnchor(value, minY, height); }
    }

    record BiasedToBottom(JsonObject minAnchor, JsonObject maxAnchor, int inner) implements HeightProvider {
        @Override
        public int sample(LegacyRandom random, int minY, int height) {
            int min = resolveAnchor(minAnchor, minY, height), max = resolveAnchor(maxAnchor, minY, height);
            if (max - min - inner + 1 <= 0) return min;
            int bound = random.nextInt(max - min - inner + 1);
            return random.nextInt(bound + inner) + min;
        }
    }

    record VeryBiasedToBottom(JsonObject minAnchor, JsonObject maxAnchor, int inner) implements HeightProvider {
        @Override
        public int sample(LegacyRandom random, int minY, int height) {
            int min = resolveAnchor(minAnchor, minY, height), max = resolveAnchor(maxAnchor, minY, height);
            if (max - min - inner + 1 <= 0) return min;
            int top = between(random, min + inner, max);
            int mid = between(random, min, top - 1);
            return between(random, min, mid - 1 + inner);
        }
    }

    record Trapezoid(JsonObject minAnchor, JsonObject maxAnchor, int plateau) implements HeightProvider {
        @Override
        public int sample(LegacyRandom random, int minY, int height) {
            int min = resolveAnchor(minAnchor, minY, height), max = resolveAnchor(maxAnchor, minY, height);
            if (min > max) return min;
            int span = max - min;
            if (plateau >= span) return random.nextInt(span + 1) + min;   // Mth.randomBetweenInclusive
            int side = (span - plateau) / 2;
            int upper = span - side;
            return min + random.nextInt(upper + 1) + random.nextInt(side + 1);
        }
    }

    record WeightedList(List<Entry> entries) implements HeightProvider {
        public record Entry(int weight, HeightProvider data) {}

        @Override
        public int sample(LegacyRandom random, int minY, int height) {
            int total = 0;
            for (Entry e : entries) total += e.weight();
            int v = random.nextInt(total);
            for (Entry e : entries) {
                v -= e.weight();
                if (v < 0) return e.data().sample(random, minY, height);
            }
            throw new IllegalStateException("weighted_list exhausted without a match");
        }
    }
}
