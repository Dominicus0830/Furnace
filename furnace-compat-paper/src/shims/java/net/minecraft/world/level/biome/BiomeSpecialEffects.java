package net.minecraft.world.level.biome;

import java.util.Optional;
import java.util.OptionalInt;

/**
 * 바이옴 색·효과(Mojang 이름 shim): 안개·물·물속 안개·하늘 색, 잎·풀 색 고정값, 풀 색 보정. 값은 서버의 바이옴 데이터(바닐라 JSON 또는 플러그인 정의)에서
 * 만들 때 한 번 읽은 값이다. 소리·입자·음악 설정은 없다(없는 멤버 — 호출 위치에서 실패).
 */
class BiomeSpecialEffects {

    private final int fogColor;
    private final int waterColor;
    private final int waterFogColor;
    private final int skyColor;
    private final Optional<Integer> foliageColorOverride;
    private final Optional<Integer> grassColorOverride;
    private final GrassColorModifier grassColorModifier;
    private final Optional<AmbientParticleSettings> ambientParticleSettings;
    private final Optional<net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent>> ambientLoopSoundEvent;
    private final Optional<AmbientMoodSettings> ambientMoodSettings;
    private final Optional<AmbientAdditionsSettings> ambientAdditionsSettings;
    private final Optional<net.minecraft.util.random.SimpleWeightedRandomList<net.minecraft.sounds.Music>> backgroundMusic;
    private final float backgroundMusicVolume;

    /** 호환 모듈 전용(색만 — 소리·입자·음악 없음). */
    public BiomeSpecialEffects(int fogColor, int waterColor, int waterFogColor, int skyColor, Optional<Integer> foliageColorOverride,
                               Optional<Integer> grassColorOverride, GrassColorModifier grassColorModifier) {
        this(fogColor, waterColor, waterFogColor, skyColor, foliageColorOverride, grassColorOverride, grassColorModifier,
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), 1.0F);
    }

    /** 호환 모듈 전용 — 바닐라 생성자와 같은 성분 순서. */
    public BiomeSpecialEffects(int fogColor, int waterColor, int waterFogColor, int skyColor, Optional<Integer> foliageColorOverride,
                               Optional<Integer> grassColorOverride, GrassColorModifier grassColorModifier,
                               Optional<AmbientParticleSettings> ambientParticleSettings,
                               Optional<net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent>> ambientLoopSoundEvent,
                               Optional<AmbientMoodSettings> ambientMoodSettings, Optional<AmbientAdditionsSettings> ambientAdditionsSettings,
                               Optional<net.minecraft.util.random.SimpleWeightedRandomList<net.minecraft.sounds.Music>> backgroundMusic, float backgroundMusicVolume) {
        this.fogColor = fogColor;
        this.waterColor = waterColor;
        this.waterFogColor = waterFogColor;
        this.skyColor = skyColor;
        this.foliageColorOverride = foliageColorOverride;
        this.grassColorOverride = grassColorOverride;
        this.grassColorModifier = grassColorModifier;
        this.ambientParticleSettings = ambientParticleSettings;
        this.ambientLoopSoundEvent = ambientLoopSoundEvent;
        this.ambientMoodSettings = ambientMoodSettings;
        this.ambientAdditionsSettings = ambientAdditionsSettings;
        this.backgroundMusic = backgroundMusic;
        this.backgroundMusicVolume = backgroundMusicVolume;
    }

    public Optional<AmbientParticleSettings> getAmbientParticleSettings() { return ambientParticleSettings; }

    public Optional<net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent>> getAmbientLoopSoundEvent() { return ambientLoopSoundEvent; }

    public Optional<AmbientMoodSettings> getAmbientMoodSettings() { return ambientMoodSettings; }

    public Optional<AmbientAdditionsSettings> getAmbientAdditionsSettings() { return ambientAdditionsSettings; }

    public Optional<net.minecraft.util.random.SimpleWeightedRandomList<net.minecraft.sounds.Music>> getBackgroundMusic() { return backgroundMusic; }

    public float getBackgroundMusicVolume() { return backgroundMusicVolume; }

    /** 바닐라 BiomeSpecialEffects.Builder: 안개·물·물속 안개·하늘 색은 꼭 정해야 한다. */
    public static class Builder {
        private OptionalInt fogColor = OptionalInt.empty();
        private OptionalInt waterColor = OptionalInt.empty();
        private OptionalInt waterFogColor = OptionalInt.empty();
        private OptionalInt skyColor = OptionalInt.empty();
        private Optional<Integer> foliageColorOverride = Optional.empty();
        private Optional<Integer> grassColorOverride = Optional.empty();
        private GrassColorModifier grassColorModifier = GrassColorModifier.NONE;
        private Optional<AmbientParticleSettings> ambientParticle = Optional.empty();
        private Optional<net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent>> ambientLoopSoundEvent = Optional.empty();
        private Optional<AmbientMoodSettings> ambientMoodSettings = Optional.empty();
        private Optional<AmbientAdditionsSettings> ambientAdditionsSettings = Optional.empty();
        private Optional<net.minecraft.util.random.SimpleWeightedRandomList<net.minecraft.sounds.Music>> backgroundMusic = Optional.empty();
        private float backgroundMusicVolume = 1.0F;

        public Builder fogColor(int fogColor) { this.fogColor = OptionalInt.of(fogColor); return this; }

        public Builder waterColor(int waterColor) { this.waterColor = OptionalInt.of(waterColor); return this; }

        public Builder waterFogColor(int waterFogColor) { this.waterFogColor = OptionalInt.of(waterFogColor); return this; }

        public Builder skyColor(int skyColor) { this.skyColor = OptionalInt.of(skyColor); return this; }

        public Builder foliageColorOverride(int foliageColor) { this.foliageColorOverride = Optional.of(foliageColor); return this; }

        public Builder grassColorOverride(int grassColor) { this.grassColorOverride = Optional.of(grassColor); return this; }

        public Builder grassColorModifier(GrassColorModifier modifier) { this.grassColorModifier = modifier; return this; }

        public Builder ambientParticle(AmbientParticleSettings particle) { this.ambientParticle = Optional.of(particle); return this; }

        public Builder ambientLoopSound(net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> sound) { this.ambientLoopSoundEvent = Optional.of(sound); return this; }

        public Builder ambientMoodSound(AmbientMoodSettings mood) { this.ambientMoodSettings = Optional.of(mood); return this; }

        public Builder ambientAdditionsSound(AmbientAdditionsSettings additions) { this.ambientAdditionsSettings = Optional.of(additions); return this; }

        public Builder backgroundMusic(net.minecraft.sounds.Music music) {
            this.backgroundMusic = Optional.ofNullable(music).map(net.minecraft.util.random.SimpleWeightedRandomList::single);
            return this;
        }

        public Builder silenceAllBackgroundMusic() {
            return backgroundMusic(net.minecraft.util.random.SimpleWeightedRandomList.<net.minecraft.sounds.Music>empty()).backgroundMusicVolume(0.0F);
        }

        public Builder backgroundMusic(net.minecraft.util.random.SimpleWeightedRandomList<net.minecraft.sounds.Music> music) { this.backgroundMusic = Optional.of(music); return this; }

        public Builder backgroundMusicVolume(float volume) { this.backgroundMusicVolume = volume; return this; }

        public BiomeSpecialEffects build() {
            return new BiomeSpecialEffects(
                    fogColor.orElseThrow(() -> new IllegalStateException("Missing 'fog' color.")),
                    waterColor.orElseThrow(() -> new IllegalStateException("Missing 'water' color.")),
                    waterFogColor.orElseThrow(() -> new IllegalStateException("Missing 'water fog' color.")),
                    skyColor.orElseThrow(() -> new IllegalStateException("Missing 'sky' color.")),
                    foliageColorOverride, grassColorOverride, grassColorModifier, ambientParticle, ambientLoopSoundEvent,
                    ambientMoodSettings, ambientAdditionsSettings, backgroundMusic, backgroundMusicVolume);
        }
    }

    public int getFogColor() { return fogColor; }

    public int getWaterColor() { return waterColor; }

    public int getWaterFogColor() { return waterFogColor; }

    public int getSkyColor() { return skyColor; }

    public Optional<Integer> getFoliageColorOverride() { return foliageColorOverride; }

    public Optional<Integer> getGrassColorOverride() { return grassColorOverride; }

    public GrassColorModifier getGrassColorModifier() { return grassColorModifier; }

    /** 바닐라 풀 색 보정 — 식별 이름과 식은 바닐라 1.21.1 과 같다. */
    public enum GrassColorModifier implements net.minecraft.util.StringRepresentable {
        NONE("none") {
            @Override
            public int modifyColor(double x, double z, int color) { return color; }
        },
        DARK_FOREST("dark_forest") {
            @Override
            public int modifyColor(double x, double z, int color) { return (color & 16711422) + 2634762 >> 1; }
        },
        SWAMP("swamp") {
            @Override
            public int modifyColor(double x, double z, int color) {
                double d = org.domi.furnace.compat.nms.NmsChunks.bridge().biomeInfoNoise(x * 0.0225, z * 0.0225);
                return d < -0.1 ? 5011004 : 6975545;
            }
        };

        private final String name;

        GrassColorModifier(String name) { this.name = name; }

        public abstract int modifyColor(double x, double z, int color);

        public String getName() { return name; }

        @Override
        public String getSerializedName() { return name; }

        /** 호환 모듈 전용: 서버 데이터의 이름("none"·"dark_forest"·"swamp")으로. 모르는 이름은 NONE. */
        public static GrassColorModifier furnaceOf(String name) {
            for (GrassColorModifier m : values()) if (m.name.equals(name)) return m;
            return NONE;
        }
    }
}
