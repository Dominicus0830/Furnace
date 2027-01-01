package org.domi.furnace.compat.nms;

import net.minecraft.world.level.biome.Climate.Sampler;
import net.minecraft.world.level.levelgen.DensityFunction;
import org.domi.furnace.api.worldgen.Climate;

/** NMS 기후 샘플러 + 한 칸의 값을 Furnace {@link Climate} 로(Paper CraftBiomeParameterPoint 의 NMS 생성 길). 범위는 밀도 함수의 min·max. */
public final class NmsSamplerClimate implements Climate {

    private final Sampler sampler;
    private final double[] values;

    private NmsSamplerClimate(Sampler sampler, double[] values) {
        this.sampler = sampler;
        this.values = values;
    }

    /** 값 순서는 {@link Parameter} 선언 순서. 양자화한 long 은 Climate#unquantizeCoord(값 / 10000, float)로 푼다. */
    public static Climate of(Sampler sampler, long temperature, long humidity, long continentalness, long erosion, long depth, long weirdness) {
        return of(sampler, (double) (temperature / 10000.0F), (double) (humidity / 10000.0F), (double) (continentalness / 10000.0F),
                (double) (erosion / 10000.0F), (double) (depth / 10000.0F), (double) (weirdness / 10000.0F));
    }

    public static Climate of(Sampler sampler, double temperature, double humidity, double continentalness, double erosion, double depth, double weirdness) {
        return new NmsSamplerClimate(sampler, new double[] {temperature, humidity, continentalness, erosion, depth, weirdness});
    }

    /** DensityFunction#minValue·maxValue — 컴파일 틀(ref)에는 없고 전체 껍데기에 있어 이름으로 부른다. */
    private static double bound(DensityFunction f, String name) {
        try {
            return (double) DensityFunction.class.getMethod(name).invoke(f);
        } catch (java.lang.reflect.InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException r) throw r;
            throw new IllegalStateException(e);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private DensityFunction function(Parameter p) {
        return switch (p) {
            case TEMPERATURE -> sampler.temperature();
            case HUMIDITY -> sampler.humidity();
            case CONTINENTALNESS -> sampler.continentalness();
            case EROSION -> sampler.erosion();
            case DEPTH -> sampler.depth();
            case WEIRDNESS -> sampler.weirdness();
        };
    }

    @Override public double value(Parameter parameter) { return values[parameter.ordinal()]; }
    @Override public double min(Parameter parameter) { return bound(function(parameter), "minValue"); }
    @Override public double max(Parameter parameter) { return bound(function(parameter), "maxValue"); }
}
