package net.minecraft.world.level.biome;

import java.util.Optional;
import net.minecraft.resources.ResourceKey;

/**
 * 바이옴 shim(Mojang 이름, N2a): 청크 섹션의 바이옴 칸({@code Holder<Biome>})이 가리키는 값. 기후(온도·강수량)와 색({@link BiomeSpecialEffects})은
 * 만들 때 서버의 바이옴 데이터(플러그인 정의가 먼저, 없으면 바닐라 JSON)에서 한 번 읽는다 — 같은 키가 다시 정의돼도 이 값은 그대로다(가정: 바이옴 정의는
 * 서버를 다시 켜야 바뀐다). 생성 설정은 서버 내장 바이옴 JSON 의 장식·카버다. 같은 바이옴은 같은 객체다.
 *
 * <p>첫 비정적 필드는 바닐라처럼 {@code climateSettings} 다 — 플러그인(squaremap)이 이 필드와 그 값의 float 접근자 순서를 리플렉션으로 읽는다.
 */
class Biome {

    // Paper 는 이 필드를 public 으로 연다(Terra 가 vanilla.climateSettings.downfall() 로 바로 읽는다)
    public final ClimateSettings climateSettings;
    private final BiomeSpecialEffects specialEffects;
    // 빌더로 만든 바이옴은 레지스트리에 넣을 때 키가 생긴다(NmsBiomeDefs.register)
    private volatile ResourceKey<Biome> key;
    private volatile MobSpawnSettings mobSettings;
    private volatile BiomeGenerationSettings generationSettings;
    // 빌더로 만든 것(효과에 소리·음악·입자가 이미 들어 있다)
    private final boolean built;
    /** 바닐라 칸: 스레드마다 최근 1024칸의 온도(복사한 Paper {@code getTemperature} 가 읽고 쓴다). */
    private final ThreadLocal<it.unimi.dsi.fastutil.longs.Long2FloatLinkedOpenHashMap> temperatureCache = ThreadLocal.withInitial(TemperatureCache::new);

    /** 바닐라처럼 크기를 늘리지 않고, 없는 칸은 NaN 이다. */
    private static final class TemperatureCache extends it.unimi.dsi.fastutil.longs.Long2FloatLinkedOpenHashMap {

        TemperatureCache() {
            super(1024, 0.25F);
            defaultReturnValue(Float.NaN);
        }

        @Override
        protected void rehash(int size) {}
    }

    /** 바닐라 Biome.TemperatureModifier(이름만). */
    public enum TemperatureModifier implements net.minecraft.util.StringRepresentable {
        // 상수마다 몸통(바닐라처럼 $1·$2 가 상수의 클래스 — 바깥이 final 이 아니다). modifyTemperature 는 아직 동작 없음(껍데기 멤버로 합쳐진다) — T-261
        NONE("none") {},
        FROZEN("frozen") {};

        private final String name;

        TemperatureModifier(String name) { this.name = name; }

        public String getName() { return name; }

        @Override
        public String getSerializedName() { return name; }
    }

    /**
     * 바닐라 Biome.ClimateSettings 의 값(has_precipitation·temperature·temperature_modifier·downfall) — 접근자 이름·서술자는 바닐라 record 와 같다.
     * 바닐라는 record 지만 shim 은 일반 클래스다: squaremap 이 이 값의 "두 번째 float 접근자"를 리플렉션으로 불러 강수량을 읽는데, 선언 순서가
     * JVM 마다 달라질 수 있어 실제로 들고 있는 하위 클래스({@link Settings})가 선언한 float 접근자 둘이 모두 강수량으로 답한다(순서와 상관없이 같은 값).
     */
    public static class ClimateSettings {

        private final boolean hasPrecipitation;
        private final float temperature;
        private final TemperatureModifier temperatureModifier;
        private final float downfall;

        public ClimateSettings(boolean hasPrecipitation, float temperature, TemperatureModifier temperatureModifier, float downfall) {
            this.hasPrecipitation = hasPrecipitation;
            this.temperature = temperature;
            this.temperatureModifier = temperatureModifier;
            this.downfall = downfall;
        }

        public boolean hasPrecipitation() { return hasPrecipitation; }

        public float temperature() { return temperature; }

        public TemperatureModifier temperatureModifier() { return temperatureModifier; }

        public float downfall() { return downfall; }

        @Override
        public boolean equals(Object o) {
            return o instanceof ClimateSettings c && c.hasPrecipitation == hasPrecipitation && Float.compare(c.temperature, temperature) == 0
                    && c.temperatureModifier == temperatureModifier && Float.compare(c.downfall, downfall) == 0;
        }

        @Override
        public int hashCode() { return java.util.Objects.hash(hasPrecipitation, temperature, temperatureModifier, downfall); }

        @Override
        public String toString() {
            return "ClimateSettings[hasPrecipitation=" + hasPrecipitation + ", temperature=" + temperature + ", temperatureModifier=" + temperatureModifier
                    + ", downfall=" + downfall + "]";
        }
    }

    /** 실제로 들고 있는 값: 선언한 float 접근자가 둘뿐이고 둘 다 강수량이다(위 설명). 온도는 상위 클래스의 접근자로 그대로 읽힌다. */
    public static final class Settings extends ClimateSettings {   // public: 리플렉션으로 접근자를 부르는 플러그인(squaremap)이 setAccessible 없이 부른다

        private final float rainfall;

        Settings(boolean hasPrecipitation, float temperature, TemperatureModifier temperatureModifier, float downfall) {
            super(hasPrecipitation, temperature, temperatureModifier, downfall);
            this.rainfall = downfall;
        }

        @Override
        public float downfall() { return rainfall; }

        public float rainfallTwin() { return rainfall; }
    }

    /** 호환 모듈 전용 — 바이옴 표(NmsChunks)가 만든다. */
    public Biome(ResourceKey<Biome> key) {
        this.key = java.util.Objects.requireNonNull(key, "key");
        this.built = false;
        org.domi.furnace.api.internal.ChunkInternals.BiomeInfo info = null;
        try {
            info = org.domi.furnace.compat.nms.NmsChunks.bridge().biomeInfo(key.location().toString());
        } catch (RuntimeException noServer) {
            // 서버 없이 만든 시험 값 — 바닐라 기본값(평원 같은 0.5·0.5, 물 4159204)
        }
        if (info == null) {
            this.climateSettings = new Settings(true, 0.5F, TemperatureModifier.NONE, 0.5F);
            this.specialEffects = new BiomeSpecialEffects(12638463, 4159204, 329011, 7907327, Optional.empty(), Optional.empty(),
                    BiomeSpecialEffects.GrassColorModifier.NONE);
        } else {
            this.climateSettings = new Settings(info.hasPrecipitation(), info.temperature(),
                    info.frozen() ? TemperatureModifier.FROZEN : TemperatureModifier.NONE, info.downfall());
            this.specialEffects = new BiomeSpecialEffects(info.fogColor(), info.waterColor(), info.waterFogColor(), info.skyColor(),
                    info.foliageColor() < 0 ? Optional.empty() : Optional.of(info.foliageColor()),
                    info.grassColor() < 0 ? Optional.empty() : Optional.of(info.grassColor()),
                    BiomeSpecialEffects.GrassColorModifier.furnaceOf(info.grassColorModifier()));
        }
    }

    /** 빌더가 만든다(바닐라 private 생성자 자리) — 키는 레지스트리에 넣을 때. */
    Biome(ClimateSettings climate, BiomeSpecialEffects effects, BiomeGenerationSettings generation, MobSpawnSettings spawns) {
        this.climateSettings = new Settings(climate.hasPrecipitation(), climate.temperature(), climate.temperatureModifier(), climate.downfall());
        this.specialEffects = effects;
        this.generationSettings = generation;
        this.mobSettings = spawns;
        this.built = true;
    }

    /** Furnace: 이 바이옴의 레지스트리 키(빌더로 만들고 아직 등록하지 않았으면 null). */
    public ResourceKey<Biome> furnaceKey() { return key; }

    /** 호환 모듈 전용: 빌더로 만든 바이옴을 레지스트리에 넣을 때 키를 정한다(한 번만). */
    public void furnaceBind(ResourceKey<Biome> key) {
        if (this.key != null && !this.key.equals(key)) throw new IllegalStateException("biome already registered as " + this.key);
        this.key = key;
    }

    /** 서버 정의(소리·음악·입자·스폰) — 키로 만든 바이옴만. */
    private org.domi.furnace.api.worldgen.BiomeDefinition furnaceDefinition() {
        ResourceKey<Biome> k = key;
        return k == null ? null : org.domi.furnace.compat.nms.NmsBiomeDefs.definition(k.location().toString());
    }

    public MobSpawnSettings getMobSettings() {
        MobSpawnSettings m = mobSettings;
        if (m == null) {
            var d = furnaceDefinition();
            mobSettings = m = d == null ? MobSpawnSettings.EMPTY : new MobSpawnSettings(d);
        }
        return m;
    }

    public BiomeGenerationSettings getGenerationSettings() {
        BiomeGenerationSettings g = generationSettings;
        if (g == null) generationSettings = g = furnaceGenerationSettings();
        return g;
    }

    /**
     * 레지스트리 바이옴의 생성 설정: 서버 생성기가 쓰는 내장 바이옴 JSON 의 장식·카버(바닐라 코덱이 읽은 것과 같은 묶음). 서버에 정의가 없는 바이옴
     * (플러그인이 키로만 만든 것)은 서버도 장식하지 않으므로 EMPTY.
     */
    private BiomeGenerationSettings furnaceGenerationSettings() {
        ResourceKey<Biome> k = key;
        if (k == null) return BiomeGenerationSettings.EMPTY;
        String id = k.location().toString();
        var features = org.domi.furnace.compat.nms.NmsWorldgen.biomeFeatures(id);
        var carvers = org.domi.furnace.compat.nms.NmsWorldgen.biomeCarvers(id);
        return features == null || carvers == null ? BiomeGenerationSettings.EMPTY : new BiomeGenerationSettings(carvers, features);
    }

    public boolean hasPrecipitation() { return climateSettings.hasPrecipitation(); }

    public int getSkyColor() { return specialEffects.getSkyColor(); }

    public int getFogColor() { return specialEffects.getFogColor(); }

    public int getWaterColor() { return specialEffects.getWaterColor(); }

    public int getWaterFogColor() { return specialEffects.getWaterFogColor(); }

    public Optional<AmbientParticleSettings> getAmbientParticle() { return effects().getAmbientParticleSettings(); }

    public Optional<net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent>> getAmbientLoop() { return effects().getAmbientLoopSoundEvent(); }

    public Optional<AmbientMoodSettings> getAmbientMood() { return effects().getAmbientMoodSettings(); }

    public Optional<AmbientAdditionsSettings> getAmbientAdditions() { return effects().getAmbientAdditionsSettings(); }

    public Optional<net.minecraft.sounds.Music> getBackgroundMusic() { return effects().getBackgroundMusic(); }

    // 키로 만든 바이옴의 소리·음악·입자는 처음 물을 때 서버 정의에서 채운다(색만 든 효과를 그대로 두지 않는다)
    private volatile BiomeSpecialEffects fullEffects;

    private BiomeSpecialEffects effects() {
        BiomeSpecialEffects e = fullEffects;
        if (e == null) {
            var d = built ? null : furnaceDefinition();
            e = d == null ? specialEffects : org.domi.furnace.compat.nms.NmsBiomeDefs.withSounds(specialEffects, d);
            fullEffects = e;
        }
        return e;
    }

    /** 바닐라 Biome.BiomeBuilder. 강수 기본 참, 온도 보정 기본 NONE, 나머지는 꼭 정해야 한다. */
    public static class BiomeBuilder {
        private boolean hasPrecipitation = true;
        private Float temperature;
        private TemperatureModifier temperatureModifier = TemperatureModifier.NONE;
        private Float downfall;
        private BiomeSpecialEffects specialEffects;
        private MobSpawnSettings mobSpawnSettings;
        private BiomeGenerationSettings generationSettings;

        public BiomeBuilder hasPrecipitation(boolean precipitation) { this.hasPrecipitation = precipitation; return this; }

        public BiomeBuilder temperature(float temperature) { this.temperature = temperature; return this; }

        public BiomeBuilder downfall(float downfall) { this.downfall = downfall; return this; }

        public BiomeBuilder specialEffects(BiomeSpecialEffects effects) { this.specialEffects = effects; return this; }

        public BiomeBuilder mobSpawnSettings(MobSpawnSettings spawnSettings) { this.mobSpawnSettings = spawnSettings; return this; }

        public BiomeBuilder generationSettings(BiomeGenerationSettings generationSettings) { this.generationSettings = generationSettings; return this; }

        public BiomeBuilder temperatureAdjustment(TemperatureModifier temperatureModifier) { this.temperatureModifier = temperatureModifier; return this; }

        public Biome build() {
            if (temperature != null && downfall != null && specialEffects != null && mobSpawnSettings != null && generationSettings != null) {
                return new Biome(new ClimateSettings(hasPrecipitation, temperature, temperatureModifier, downfall), specialEffects,
                        generationSettings, mobSpawnSettings);
            }
            throw new IllegalStateException("You are missing parameters to build a proper biome\n" + this);
        }

        @Override
        public String toString() {
            return "BiomeBuilder{\nhasPrecipitation=" + hasPrecipitation + ",\ntemperature=" + temperature + ",\ntemperatureModifier="
                    + temperatureModifier + ",\ndownfall=" + downfall + ",\nspecialEffects=" + specialEffects + ",\nmobSpawnSettings="
                    + mobSpawnSettings + ",\ngenerationSettings=" + generationSettings + ",\n}";
        }
    }

    /** 바닐라 getBaseTemperature: 높이 보정 전 기본 온도. */
    public float getBaseTemperature() { return climateSettings.temperature(); }

    public BiomeSpecialEffects getSpecialEffects() { return specialEffects; }

    @Override
    public String toString() { return "Biome[" + (key == null ? "unregistered" : key.location()) + "]"; }
}
