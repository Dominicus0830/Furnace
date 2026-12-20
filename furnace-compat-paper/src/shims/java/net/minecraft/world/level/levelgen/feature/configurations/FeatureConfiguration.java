package net.minecraft.world.level.levelgen.feature.configurations;

import java.util.stream.Stream;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;

/** 지형지물 설정(Mojang 이름 shim). 하위 지형지물이 없는 설정의 바닐라 기본 {@link #getFeatures()} — 하위가 있는 설정(무작위 조각 등)은 Paper 몸통이 덮는다. */
interface FeatureConfiguration {

    default Stream<ConfiguredFeature<?, ?>> getFeatures() { return Stream.empty(); }
}
