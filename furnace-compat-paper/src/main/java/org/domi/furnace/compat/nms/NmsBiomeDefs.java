package org.domi.furnace.compat.nms;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.biome.AmbientAdditionsSettings;
import net.minecraft.world.level.biome.AmbientMoodSettings;
import net.minecraft.world.level.biome.AmbientParticleSettings;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import org.domi.furnace.api.internal.RegistryInternals;
import org.domi.furnace.api.worldgen.BiomeDefinition;

/**
 * 바이옴 shim ↔ 서버 바이옴 정의. 늦은 바이옴 등록(플러그인이 바이옴 레지스트리 얼림을 풀고 {@code register} — Terra 등)이 빌더로 만든
 * {@link Biome} 을 서버 정의로 바꿔 넣고, 키로 만든 바이옴은 서버 정의에서 소리·음악·입자·스폰을 읽는다.
 */
public final class NmsBiomeDefs {

    private NmsBiomeDefs() {}

    private record Cached(org.domi.furnace.api.Furnace server, RegistryInternals bridge, Map<String, Optional<BiomeDefinition>> defs) {}

    private static volatile Cached cached;

    private static Cached cache() {
        var server = org.domi.furnace.api.Furnace.server();
        Cached c = cached;
        if (c == null || c.server != server) cached = c = new Cached(server, org.domi.furnace.compat.CompatInternals.of(server).registries(), new ConcurrentHashMap<>());
        return c;
    }

    public static RegistryInternals bridge() { return cache().bridge; }

    /** 그 바이옴의 서버 정의(모르면 null). */
    public static BiomeDefinition definition(String key) {
        Cached c;
        try {
            c = cache();
        } catch (RuntimeException noServer) {
            return null;
        }
        return c.defs.computeIfAbsent(key, k -> Optional.ofNullable(c.bridge.biomeDefinition(k))).orElse(null);
    }

    /** 소리 이름의 손잡이(소리 레지스트리에 있으면 그 손잡이, 없으면 직접 값 — 리소스 팩 소리). */
    public static Holder<SoundEvent> sound(String id) {
        ResourceLocation loc = ResourceLocation.parse(id);
        try {
            Optional<Holder.Reference<SoundEvent>> h = NmsSounds.registry().get(loc);
            if (h.isPresent()) return h.get();
        } catch (RuntimeException | LinkageError noRegistry) {
            // 서버 없이 만든 시험 값
        }
        return Holder.direct(SoundEvent.createVariableRangeEvent(loc));
    }

    static String soundId(Holder<SoundEvent> h) {
        return h.unwrapKey().map(k -> k.location().toString()).orElseGet(() -> h.value().location().toString());
    }

    private static net.minecraft.util.random.SimpleWeightedRandomList<Music> musicPool(java.util.List<BiomeDefinition.WeightedMusic> pool) {
        var b = net.minecraft.util.random.SimpleWeightedRandomList.<Music>builder();
        for (var w : pool) {
            var m = w.music();
            b.add(new Music(sound(m.sound()), m.minDelay(), m.maxDelay(), m.replaceCurrentMusic()), w.weight());
        }
        return b.build();
    }

    /** 색만 든 효과에 서버 정의의 소리·음악·입자를 더한다. */
    public static BiomeSpecialEffects withSounds(BiomeSpecialEffects colors, BiomeDefinition d) {
        Optional<AmbientParticleSettings> particle = Optional.empty();
        if (d.ambientParticle() != null) {
            var type = NmsParticles.registry().getValue(ResourceLocation.parse(d.ambientParticle().type()));
            if (type instanceof net.minecraft.core.particles.ParticleOptions o) particle = Optional.of(new AmbientParticleSettings(o, d.ambientParticle().probability()));
        }
        var mood = d.moodSound();
        var add = d.additionsSound();
        var music = d.music();
        return new BiomeSpecialEffects(colors.getFogColor(), colors.getWaterColor(), colors.getWaterFogColor(), colors.getSkyColor(),
                colors.getFoliageColorOverride(), colors.getGrassColorOverride(), colors.getGrassColorModifier(), particle,
                Optional.ofNullable(d.ambientSound()).map(NmsBiomeDefs::sound),
                Optional.ofNullable(mood).map(m -> new AmbientMoodSettings(sound(m.sound()), m.tickDelay(), m.blockSearchExtent(), m.offset())),
                Optional.ofNullable(add).map(a -> new AmbientAdditionsSettings(sound(a.sound()), a.tickChance())),
                Optional.ofNullable(music).map(NmsBiomeDefs::musicPool), d.musicVolume());
    }

    /** 바이옴 shim → 서버 정의(기후·효과·스폰). 스폰은 빌더가 받은 MobSpawnSettings 에서(부모 바이옴 것이든 바닐라 빌더로 만든 것이든). */
    public static BiomeDefinition toDefinition(Biome b) {
        BiomeDefinition.Builder d = BiomeDefinition.builder();
        var c = b.climateSettings;
        d.hasPrecipitation(c.hasPrecipitation()).temperature(c.temperature()).downfall(c.downfall())
                .temperatureModifier(c.temperatureModifier() == Biome.TemperatureModifier.FROZEN ? BiomeDefinition.TemperatureModifier.FROZEN
                        : BiomeDefinition.TemperatureModifier.NONE);
        BiomeSpecialEffects e = b.getSpecialEffects();
        d.fogColor(e.getFogColor()).waterColor(e.getWaterColor()).waterFogColor(e.getWaterFogColor()).skyColor(e.getSkyColor());
        e.getFoliageColorOverride().ifPresent(d::foliageColor);
        e.getGrassColorOverride().ifPresent(d::grassColor);
        d.grassColorModifier(switch (e.getGrassColorModifier()) {
            case DARK_FOREST -> BiomeDefinition.GrassColorModifier.DARK_FOREST;
            case SWAMP -> BiomeDefinition.GrassColorModifier.SWAMP;
            default -> BiomeDefinition.GrassColorModifier.NONE;
        });
        b.getAmbientParticle().ifPresent(p -> {
            var key = NmsParticles.registry().getKey(p.getOptions().getType());
            if (key != null) d.ambientParticle(key.toString(), p.furnaceProbability());
        });
        b.getAmbientLoop().ifPresent(s -> d.ambientSound(soundId(s)));
        b.getAmbientMood().ifPresent(m -> d.moodSound(new BiomeDefinition.MoodSound(soundId(m.getSoundEvent()), m.getTickDelay(),
                m.getBlockSearchExtent(), m.getSoundPositionOffset())));
        b.getAmbientAdditions().ifPresent(a -> d.additionsSound(new BiomeDefinition.AdditionsSound(soundId(a.getSoundEvent()), a.getTickChance())));
        b.getBackgroundMusic().ifPresent(pool -> d.music(pool.unwrap().stream().map(w -> new BiomeDefinition.WeightedMusic(
                new BiomeDefinition.Music(soundId(w.data().getEvent()), w.data().getMinDelay(), w.data().getMaxDelay(), w.data().replaceCurrentMusic()),
                w.getWeight().asInt())).toList()));
        d.musicVolume(b.getBackgroundMusicVolume());
        BiomeDefinition spawns = b.getMobSettings().furnaceSource();
        d.creatureSpawnProbability(spawns.creatureSpawnProbability());
        spawns.spawners().forEach((cat, list) -> list.forEach(s -> d.spawner(cat, s)));
        spawns.spawnCosts().forEach((type, cost) -> d.spawnCost(type, cost.energyBudget(), cost.charge()));
        return d.build();
    }

    /**
     * 늦은 바이옴 등록: 서버 목록 끝에 붙이고 키를 바이옴에 묶은 손잡이를 돌려준다. 청크 바이옴 표가 같은 손잡이 객체를 쓰게 한다
     * (청크 섹션이 주는 바이옴과 {@code ==} 로 맞게). 서버가 받지 않으면(첫 접속 뒤) 바닐라 얼린 레지스트리 오류.
     */
    public static Holder.Reference<Biome> register(ResourceKey<Biome> key, Biome value) {
        var caller = NmsTickets.callerPlugin();
        String owner = caller != null ? caller.name() : "minecraft";
        bridge().registerBiome(owner, key.location().toString(), toDefinition(value));
        value.furnaceBind(key);
        Holder.Reference<Biome> h = new Holder.Reference<>(key, value);
        NmsChunks.adoptBiome(key.location().toString(), h);
        return h;
    }
}
