package net.minecraft.world.level.levelgen.feature;

import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/**
 * 지형지물 종류(Mojang 이름 shim, N2b-6). 설정된 지형지물({@link ConfiguredFeature})이 어떤 종류인지 알아보는 용도다 —
 * 나무는 {@link TreeFeature}, 산호 나무는 {@link CoralTreeFeature} 의 인스턴스, 나머지는 {@link FurnaceFeature}(종류 이름만).
 * 종류 하나는 하나의 객체다({@link #byType}). {@code place(…)} 등 생성 동작은 없다(부르면 UnsupportedNmsCall).
 */
public abstract class Feature<FC extends FeatureConfiguration> {

    private final String typeId;

    /** 바닐라 {@code configuredCodec}: 설정 코덱의 "config" 칸을 {@link ConfiguredFeature}(이 지형지물, 설정)로 바꾸는 코덱. */
    private final com.mojang.serialization.Codec<ConfiguredFeature<FC, Feature<FC>>> configuredCodec;

    /** 호환 모듈 전용 — 종류 id(예: minecraft:tree). */
    protected Feature(String typeId) { this.typeId = typeId; this.configuredCodec = null; }

    /**
     * 바닐라 생성자(플러그인·생성 껍데기 하위 클래스가 부른다). 레지스트리 밖의 지형지물이라 종류 id 는 없다(null).
     * 코덱은 바닐라와 같다: {@code codec.fieldOf("config").xmap(cfg -> new ConfiguredFeature(this, cfg), ConfiguredFeature::config).codec()}.
     */
    public Feature(com.mojang.serialization.Codec<FC> codec) {
        this.typeId = null;
        this.configuredCodec = codec.fieldOf("config").xmap(cfg -> new ConfiguredFeature<>(this, cfg), ConfiguredFeature::config).codec();
    }

    /** 바닐라: 이 지형지물의 설정된 지형지물 코덱(종류 id 로 만든 Furnace 내부 객체는 코덱이 없어 null). */
    public com.mojang.serialization.Codec<ConfiguredFeature<FC, Feature<FC>>> configuredCodec() { return configuredCodec; }

    /** Furnace: 이 종류의 id(JSON 의 type). Paper 레지스트리의 지형지물(종류 id 없이 만든 것)은 그 레지스트리 이름. */
    public final String furnaceTypeId() {
        if (typeId != null) return typeId;
        net.minecraft.core.Registry<Feature<?>> r = paperRegistry();
        Object key = r == null ? null : r.getKey(this);
        return key == null ? null : key.toString();
    }

    private static final java.util.concurrent.ConcurrentHashMap<String, Feature<?>> TYPES = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * Furnace: 종류 id 의 객체(같은 id 면 같은 객체). 전체 껍데기에 Paper 지형지물 상수(Feature.ORE 등 — 바닐라 FEATURE 레지스트리)가 있으면
     * 그 객체다 — 플러그인의 {@code cf.feature() == Feature.ORE} 가 바닐라처럼 참. 없으면(일반 시험·코덱 라이브러리 없는 서버) 이름만 아는 객체.
     */
    public static Feature<?> byType(String typeId) {
        Feature<?> f = TYPES.get(typeId);
        if (f != null) return f;
        Feature<?> paper = registered(typeId);
        return TYPES.computeIfAbsent(typeId, id -> paper != null ? paper : switch (id) {
            case "minecraft:tree" -> new TreeFeature(id);
            case "minecraft:coral_tree" -> new CoralTreeFeature(id);
            case "minecraft:coral_claw" -> new CoralClawFeature(id);
            case "minecraft:coral_mushroom" -> new CoralMushroomFeature(id);
            default -> new FurnaceFeature<>(id);
        });
    }

    private static Feature<?> registered(String typeId) {
        net.minecraft.core.Registry<Feature<?>> r = paperRegistry();
        if (r == null) return null;
        try {
            return r.get(new net.minecraft.resources.ResourceLocation(typeId));
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** 바닐라 BuiltInRegistries.FEATURE(전체 껍데기에만 있는 칸 — 손 클래스에는 없어 이름으로 찾는다). 없으면 null. */
    @SuppressWarnings("unchecked")
    private static net.minecraft.core.Registry<Feature<?>> paperRegistry() {
        try {
            return (net.minecraft.core.Registry<Feature<?>>) net.minecraft.core.registries.BuiltInRegistries.class.getField("FEATURE").get(null);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    @Override
    public String toString() { return "Feature[" + typeId + "]"; }
}
