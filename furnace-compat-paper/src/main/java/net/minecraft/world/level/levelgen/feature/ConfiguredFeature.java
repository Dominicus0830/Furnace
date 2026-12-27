package net.minecraft.world.level.levelgen.feature;

import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/**
 * 설정된 지형지물(Mojang 이름 shim, N2b-6). 바닐라 record: 지형지물 종류({@link #feature()})와 설정({@link #config()}).
 * 서버 레지스트리·바이옴 JSON 에서 온 항목({@link #furnaceServer})은 설정을 처음 읽을 때 서버 JSON 에서 Paper 객체로 옮긴다
 * (무작위 조각·꽃·선택기는 손 번역기, 나머지는 Paper 설정 코덱 — 코덱 라이브러리가 없는 서버에서는 {@link #config()} 가 UnsupportedNmsCall).
 * 선택기 셋이 아닌 종류는 바닐라에서 하위 지형지물이 없는 설정이라 {@link #getFeatures()} 는 설정을 읽지 않고 자기 하나다.
 * {@link #place} 는 레지스트리 항목과 서버 데이터에 바로 적힌 것(하위 지형지물)을 서버의 지형 생성 코드로 놓고(T-211, {@link org.domi.furnace.compat.nms.NmsFeatures}),
 * 플러그인이 만든 것과 쓸 수 있는 칸을 스스로 정하는 레벨({@code WorldGenRegion} — 플러그인이 만든 청크들)은 Paper 몸통으로 놓는다(2026-12-27).
 */
public final class ConfiguredFeature<FC extends FeatureConfiguration, F extends Feature<FC>> {

    private final F feature;
    private final FC config;
    /** 서버 항목의 설정 — 처음 읽을 때 만든다(null 이면 옮기지 않는 종류). */
    private final java.util.function.Supplier<FC> furnaceConfig;
    /** 서버 항목이고 종류가 하위 지형지물을 갖지 않는 설정(바닐라 FeatureConfiguration#getFeatures 기본값 = 빈 것)인가. */
    private final boolean furnaceLeaf;

    public ConfiguredFeature(F feature, FC config) {
        this(feature, config, null, false);
    }

    private ConfiguredFeature(F feature, FC config, java.util.function.Supplier<FC> furnaceConfig, boolean furnaceLeaf) {
        this.feature = feature;
        this.config = config;
        this.furnaceConfig = furnaceConfig == null ? null : com.google.common.base.Suppliers.memoize(furnaceConfig::get);
        this.furnaceLeaf = furnaceLeaf;
    }

    /**
     * 서버 월드젠 데이터의 항목. {@code config} 는 처음 읽을 때 부른다(null 이면 이 종류의 설정은 옮기지 않는다).
     * {@code leaf} 는 종류의 설정이 바닐라에서 하위 지형지물을 내놓지 않는가(선택기 세 종류만 거짓).
     */
    public static <FC extends FeatureConfiguration, F extends Feature<FC>> ConfiguredFeature<FC, F> furnaceServer(
            F feature, java.util.function.Supplier<FC> config, boolean leaf) {
        return new ConfiguredFeature<>(feature, null, config, leaf);
    }

    public F feature() { return feature; }

    public FC config() {
        if (config != null || furnaceConfig == null) return config;
        return furnaceConfig.get();
    }

    /**
     * 바닐라 ConfiguredFeature#place(level, generator, random, origin) → Feature#place(…): {@code level.ensureCanWrite(origin)} 이면 놓는다.
     */
    public boolean place(net.minecraft.world.level.WorldGenLevel level, net.minecraft.world.level.chunk.ChunkGenerator generator,
                         net.minecraft.util.RandomSource random, net.minecraft.core.BlockPos origin) {
        if (!level.ensureCanWrite(origin)) return false;
        var key = org.domi.furnace.compat.nms.NmsWorldgen.configuredFeatures().getKey(this);
        String id = key != null ? key.toString() : org.domi.furnace.compat.nms.NmsWorldgen.inlineJson(this);
        if (org.domi.furnace.compat.nms.NmsFeatures.paperPath(id, level)) {
            return (config != null ? this : new ConfiguredFeature<>(feature, config())).paperPlace(level, generator, random, origin);
        }
        return org.domi.furnace.compat.nms.NmsFeatures.place(false, id, "ConfiguredFeature#place", level, generator, random, origin);
    }

    @org.domi.furnace.compat.nms.NmsPaperBody("place")
    private boolean paperPlace(net.minecraft.world.level.WorldGenLevel level, net.minecraft.world.level.chunk.ChunkGenerator generator,
                               net.minecraft.util.RandomSource random, net.minecraft.core.BlockPos origin) {
        throw org.domi.furnace.compat.nms.NmsFeatures.noPaperBody("ConfiguredFeature#place");
    }

    /**
     * 바닐라: 자기 자신, 그다음 설정의 하위 지형지물(선택기 세 종류만 하위를 내놓는다 — 1.21.1 javap). 서버 항목 중 설정을 옮기지 않는
     * 종류는 하위가 없는 설정이라 자기 하나다. 설정이 null 인 플러그인 객체는 바닐라도 못 답해(NPE) {@link org.domi.furnace.compat.nms.UnsupportedNmsCall}.
     */
    public java.util.stream.Stream<ConfiguredFeature<?, ?>> getFeatures() {
        if (config != null) return java.util.stream.Stream.concat(java.util.stream.Stream.of(this), config.getFeatures());
        if (furnaceLeaf) return java.util.stream.Stream.of(this);   // 설정을 읽지 않아도 바닐라와 같다(하위 없는 설정)
        FC c = config();
        if (c != null) return java.util.stream.Stream.concat(java.util.stream.Stream.of(this), c.getFeatures());
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("ConfiguredFeature#getFeatures", "this configured feature has no configuration");
    }

    @Override
    public String toString() {
        Object c;
        try {
            c = config();
        } catch (RuntimeException e) {   // 설정을 옮기지 못하는 세계(Paper 클래스 없음) — 문자열은 던지지 않는다
            c = config;
        }
        return "Configured: " + feature + ": " + c;
    }
}
