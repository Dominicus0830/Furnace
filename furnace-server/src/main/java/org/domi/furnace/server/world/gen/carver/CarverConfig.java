// 바닐라 CarverConfiguration 포팅 — cave/canyon carver 설정
package org.domi.furnace.server.world.gen.carver;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.levelgen.carver.CarverConfiguration")
public sealed interface CarverConfig permits CarverConfig.Cave, CarverConfig.Canyon {

    float probability();
    HeightProvider y();
    FloatProvider yScale();
    LavaLevel lavaLevel();

    /** lava_level 앵커(이 높이 이하를 파면 용암). 타원마다 묻는 값이라 JSON 이 아니라 풀어 둔 꼴로 둔다. */
    record LavaLevel(Kind kind, int offset) {
        public enum Kind { ABSOLUTE, ABOVE_BOTTOM, BELOW_TOP }

        static LavaLevel fromJson(JsonObject a) {
            if (a.has("above_bottom")) return new LavaLevel(Kind.ABOVE_BOTTOM, a.get("above_bottom").getAsInt());
            if (a.has("below_top")) return new LavaLevel(Kind.BELOW_TOP, a.get("below_top").getAsInt());
            return new LavaLevel(Kind.ABSOLUTE, a.get("absolute").getAsInt());
        }

        public int resolveY(int minY, int height) {
            return switch (kind) {
                case ABSOLUTE -> offset;
                case ABOVE_BOTTOM -> minY + offset;
                case BELOW_TOP -> minY + height - 1 - offset;
            };
        }
    }

    /** FloatProvider 코덱: 숫자 하나는 상수. */
    static FloatProvider fp(JsonElement e) {
        return e.isJsonPrimitive() ? FloatProvider.constant(e.getAsFloat()) : FloatProvider.fromJson(e.getAsJsonObject());
    }

    record Cave(
        float probability,
        HeightProvider y,
        FloatProvider yScale,
        LavaLevel lavaLevel,
        FloatProvider horizontalRadiusMultiplier,
        FloatProvider verticalRadiusMultiplier,
        FloatProvider floorLevel
    ) implements CarverConfig {

        public static Cave fromJson(JsonObject cfg) {
            float prob = cfg.get("probability").getAsFloat();
            HeightProvider yProv = HeightProvider.fromJson(cfg.get("y").getAsJsonObject());
            FloatProvider yScale = fp(cfg.get("yScale"));
            LavaLevel lavaLevel = LavaLevel.fromJson(cfg.get("lava_level").getAsJsonObject());
            FloatProvider hMult = fp(cfg.get("horizontal_radius_multiplier"));
            FloatProvider vMult = fp(cfg.get("vertical_radius_multiplier"));
            FloatProvider floor = fp(cfg.get("floor_level"));
            return new Cave(prob, yProv, yScale, lavaLevel, hMult, vMult, floor);
        }
    }

    record Canyon(
        float probability,
        HeightProvider y,
        FloatProvider yScale,
        LavaLevel lavaLevel,
        FloatProvider verticalRotation,
        FloatProvider shapeThickness,
        FloatProvider shapeDistanceFactor,
        FloatProvider shapeHorizontalRadiusFactor,
        float shapeVerticalRadiusCenterFactor,
        float shapeVerticalRadiusDefaultFactor,
        int shapeWidthSmoothness
    ) implements CarverConfig {

        public static Canyon fromJson(JsonObject cfg) {
            float prob = cfg.get("probability").getAsFloat();
            HeightProvider yProv = HeightProvider.fromJson(cfg.get("y").getAsJsonObject());
            FloatProvider yScale = fp(cfg.get("yScale"));
            LavaLevel lavaLevel = LavaLevel.fromJson(cfg.get("lava_level").getAsJsonObject());
            FloatProvider vRot = fp(cfg.get("vertical_rotation"));
            JsonObject shape = cfg.get("shape").getAsJsonObject();
            FloatProvider thickness = fp(shape.get("thickness"));
            FloatProvider distFactor = fp(shape.get("distance_factor"));
            FloatProvider hrFactor = fp(shape.get("horizontal_radius_factor"));
            float vrCenter = shape.get("vertical_radius_center_factor").getAsFloat();
            float vrDefault = shape.get("vertical_radius_default_factor").getAsFloat();
            int widthSmooth = shape.get("width_smoothness").getAsInt();
            if (widthSmooth < 1) throw new IllegalArgumentException("width_smoothness must be positive: " + widthSmooth);
            return new Canyon(prob, yProv, yScale, lavaLevel,
                vRot, thickness, distFactor, hrFactor, vrCenter, vrDefault, widthSmooth);
        }
    }
}
