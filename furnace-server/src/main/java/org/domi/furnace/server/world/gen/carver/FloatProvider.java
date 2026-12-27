// 바닐라 FloatProvider 포팅 — carver 설정 float 범위 샘플링
package org.domi.furnace.server.world.gen.carver;

import com.google.gson.JsonObject;

@org.domi.furnace.server.VanillaPort("net.minecraft.util.valueproviders.FloatProvider")
public interface FloatProvider {

    float sample(LegacyRandom random);

    static FloatProvider fromJson(JsonObject outer) {
        String type = outer.get("type").getAsString();
        JsonObject json = outer.get("value") instanceof JsonObject v ? v : outer;   // 1.20.1 은 칸을 "value" 안에 담는다
        return switch (type) {
            case "minecraft:constant" -> constant(json.get("value").getAsFloat());
            case "minecraft:uniform" -> {
                float min = json.get("min_inclusive").getAsFloat();
                float max = json.get("max_exclusive").getAsFloat();
                yield new Uniform(min, max);
            }
            case "minecraft:trapezoid" -> {
                float min     = json.get("min").getAsFloat();
                float max     = json.get("max").getAsFloat();
                float plateau = json.get("plateau").getAsFloat();
                yield new Trapezoid(min, max, plateau);
            }
            case "minecraft:clamped_normal" -> {
                float mean   = json.get("mean").getAsFloat();
                float stddev = json.get("deviation").getAsFloat();
                float minV   = json.get("min").getAsFloat();
                float maxV   = json.get("max").getAsFloat();
                yield new ClampedNormal(mean, stddev, minV, maxV);
            }
            default -> throw new IllegalArgumentException("Unknown FloatProvider type: " + type);
        };
    }

    static FloatProvider constant(float value) {
        return r -> value;
    }

    record Uniform(float minInclusive, float maxExclusive) implements FloatProvider {
        @Override public float sample(LegacyRandom r) {
            return minInclusive + r.nextFloat() * (maxExclusive - minInclusive);
        }
    }

    record Trapezoid(float min, float max, float plateau) implements FloatProvider {
        @Override public float sample(LegacyRandom r) {
            float f  = max - min;
            float f1 = (f - plateau) / 2.0f;
            float f2 = f - f1;
            return min + r.nextFloat() * f2 + r.nextFloat() * f1;
        }
    }

    record ClampedNormal(float mean, float stddev, float min, float max) implements FloatProvider {
        @Override public float sample(LegacyRandom r) {
            // 바닐라 ClampedNormalFloat: Mth.clamp(Mth.normal(random, mean, deviation), min, max)
            float v = mean + (float) r.nextGaussian() * stddev;
            return v < min ? min : Math.min(v, max);
        }
    }
}
