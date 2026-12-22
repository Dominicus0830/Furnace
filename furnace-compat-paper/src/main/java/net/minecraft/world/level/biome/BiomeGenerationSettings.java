package net.minecraft.world.level.biome;

import com.google.common.base.Suppliers;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/**
 * 바이옴 생성 설정(지형지물·카버, Mojang 이름 shim). Paper 와 같은 칸(카버 단계별 묶음·장식 단계별 배치된 지형지물 묶음, 꽃·지형지물 집합 공급자)이다.
 * 레지스트리 바이옴의 값은 서버 생성기가 쓰는 내장 바이옴 JSON 에서 만든다({@code NmsWorldgen.generationSettings}). 읽기 메서드·코덱은 Paper 몸통이다.
 */
public class BiomeGenerationSettings {

    /** 바닐라 EMPTY. */
    public static final BiomeGenerationSettings EMPTY = new BiomeGenerationSettings(ImmutableMap.of(), ImmutableList.of());

    private final Map<GenerationStep.Carving, HolderSet<ConfiguredWorldCarver<?>>> carvers;
    private final List<HolderSet<PlacedFeature>> features;
    private final Supplier<List<ConfiguredFeature<?, ?>>> flowerFeatures;
    private final Supplier<Set<PlacedFeature>> featureSet;

    /** 바닐라 생성자(패키지 전용) — 꽃·지형지물 집합은 처음 물을 때 한 번 만든다. */
    BiomeGenerationSettings(Map<GenerationStep.Carving, HolderSet<ConfiguredWorldCarver<?>>> carvers, List<HolderSet<PlacedFeature>> features) {
        this.carvers = carvers;
        this.features = features;
        this.flowerFeatures = Suppliers.memoize(() -> features.stream().flatMap(HolderSet::stream).map(Holder::value)
                .flatMap(PlacedFeature::getFeatures).filter(f -> f.feature() == flower()).collect(ImmutableList.toImmutableList()));
        this.featureSet = Suppliers.memoize(() -> features.stream().flatMap(HolderSet::stream).map(Holder::value).collect(Collectors.toSet()));
    }

    /** 바닐라 features: 장식 단계별 배치된 지형지물 묶음. */
    public List<HolderSet<PlacedFeature>> features() { return features; }

    /** 바닐라 Feature.FLOWER — 호환 지형지물 종류는 종류 id 마다 한 객체다. */
    private static Feature<?> flower() { return Feature.byType("minecraft:flower"); }
}
