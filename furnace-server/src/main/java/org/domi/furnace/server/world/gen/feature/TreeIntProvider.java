package org.domi.furnace.server.world.gen.feature;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.world.gen.carver.WorldgenRandom;

public sealed interface TreeIntProvider permits TreeIntProvider.Constant, TreeIntProvider.Uniform, TreeIntProvider.WeightedList,
        TreeIntProvider.BiasedToBottom, TreeIntProvider.Clamped, TreeIntProvider.ClampedNormal {

    int sample(WorldgenRandom random);

    /** vanilla IntProvider.getMaxValue. */
    default int maxValue() {
        return switch (this) {
            case Constant c -> c.value();
            case Uniform u -> u.maxInclusive();
            case WeightedList w -> w.entries().stream().mapToInt(e -> e.data().maxValue()).max().orElse(0);
            case BiasedToBottom b -> b.maxInclusive();
            case Clamped c -> c.maxInclusive();
            case ClampedNormal c -> c.maxInclusive();
        };
    }

    /** vanilla IntProvider.getMinValue. */
    default int minValue() {
        return switch (this) {
            case Constant c -> c.value();
            case Uniform u -> u.minInclusive();
            case WeightedList w -> w.entries().stream().mapToInt(e -> e.data().minValue()).min().orElse(0);
            case BiasedToBottom b -> b.minInclusive();
            case Clamped c -> c.minInclusive();
            case ClampedNormal c -> c.minInclusive();
        };
    }

    /** vanilla IntProvider 코덱: 정수면 constant, 객체면 type으로 분기. 알 수 없는 형태는 조용히 대체하지 않고 예외. */
    static TreeIntProvider parse(JsonElement el, int fallback) {
        if (el == null || el.isJsonNull()) return new TreeIntProvider.Constant(fallback);
        if (el.isJsonPrimitive()) return new TreeIntProvider.Constant(el.getAsInt());
        JsonObject obj = el.getAsJsonObject();
        // vanilla IntProvider 코덱: type 생략 시 uniform으로 해석
        String type = obj.has("type") ? obj.get("type").getAsString() : "minecraft:uniform";
        // 1.20.1 코덱은 범위 검사가 붙은 종류(uniform·biased_to_bottom·clamped·clamped_normal)의 칸을 "value" 안에 담는다
        if (obj.get("value") instanceof JsonObject v) obj = v;
        switch (type) {
            case "minecraft:constant" -> {
                return new TreeIntProvider.Constant(obj.get("value").getAsInt());
            }
            case "minecraft:uniform" -> {
                return new TreeIntProvider.Uniform(obj.get("min_inclusive").getAsInt(), obj.get("max_inclusive").getAsInt());
            }
            case "minecraft:biased_to_bottom" -> {
                return new TreeIntProvider.BiasedToBottom(obj.get("min_inclusive").getAsInt(), obj.get("max_inclusive").getAsInt());
            }
            case "minecraft:clamped" -> {
                return new TreeIntProvider.Clamped(parse(obj.get("source"), fallback),
                    obj.get("min_inclusive").getAsInt(), obj.get("max_inclusive").getAsInt());
            }
            case "minecraft:clamped_normal" -> {
                return new TreeIntProvider.ClampedNormal(obj.get("mean").getAsFloat(), obj.get("deviation").getAsFloat(),
                    obj.get("min_inclusive").getAsInt(), obj.get("max_inclusive").getAsInt());
            }
            case "minecraft:weighted_list" -> {
                ArrayList<TreeIntProvider.WeightedList.Entry> entries = new ArrayList<>();
                for (JsonElement entryEl : obj.getAsJsonArray("distribution")) {
                    JsonObject entryObj = entryEl.getAsJsonObject();
                    entries.add(new TreeIntProvider.WeightedList.Entry(
                        entryObj.get("weight").getAsInt(), parse(entryObj.get("data"), fallback)));
                }
                return new TreeIntProvider.WeightedList(List.copyOf(entries));
            }
            default -> throw new IllegalArgumentException("unknown IntProvider: " + obj);
        }
    }

    record Constant(int value) implements TreeIntProvider {
        @Override
        public int sample(WorldgenRandom random) {
            return value;
        }
    }

    record Uniform(int minInclusive, int maxInclusive) implements TreeIntProvider {
        @Override
        public int sample(WorldgenRandom random) {
            return minInclusive + random.nextInt(maxInclusive - minInclusive + 1);
        }
    }

    // vanilla WeightedListInt + net.minecraft.util.random.WeightedRandom 포팅 (cherry_trunk_placer의
    // branch_count가 minecraft:weighted_list 사용). random.nextInt(totalWeight) 1회 뽑고 누적 가중치로
    // 항목을 고른 뒤 그 항목의 provider를 샘플(entry가 상수면 추가 RNG 소비 없음).
    record WeightedList(List<Entry> entries) implements TreeIntProvider {
        public record Entry(int weight, TreeIntProvider data) {}

        @Override
        public int sample(WorldgenRandom random) {
            int totalWeight = 0;
            for (Entry e : entries) totalWeight += e.weight();
            int idx = random.nextInt(totalWeight);
            for (Entry e : entries) {
                idx -= e.weight();
                if (idx < 0) return e.data().sample(random);
            }
            throw new IllegalStateException("weighted_list exhausted without a match");
        }
    }

    /** vanilla BiasedToBottomInt: min + nextInt(nextInt(max - min + 1) + 1). */
    record BiasedToBottom(int minInclusive, int maxInclusive) implements TreeIntProvider {
        @Override
        public int sample(WorldgenRandom random) {
            return minInclusive + random.nextInt(random.nextInt(maxInclusive - minInclusive + 1) + 1);
        }
    }

    /** vanilla ClampedInt: Mth.clamp(source.sample(random), min, max). */
    record Clamped(TreeIntProvider source, int minInclusive, int maxInclusive) implements TreeIntProvider {
        @Override
        public int sample(WorldgenRandom random) {
            return Math.max(minInclusive, Math.min(maxInclusive, source.sample(random)));
        }
    }

    /** vanilla ClampedNormalInt: (int) Mth.clamp(mean + (float) nextGaussian() * deviation, min, max) — float 연산 순서까지 동일. */
    record ClampedNormal(float mean, float deviation, int minInclusive, int maxInclusive) implements TreeIntProvider {
        @Override
        public int sample(WorldgenRandom random) {
            float normal = mean + (float) random.nextGaussian() * deviation;
            float clamped = Math.max((float) minInclusive, Math.min((float) maxInclusive, normal));
            return (int) clamped;
        }
    }
}
