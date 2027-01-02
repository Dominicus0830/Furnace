// 플러그인 바이옴·차원 타입 정의 → 클라이언트가 구성 단계 레지스트리 데이터로 받는 네트워크 NBT.
// 필드 이름과 값 종류는 바닐라 1.21.1 Biome.NETWORK_CODEC · DimensionType.DIRECT_CODEC 의 NBT 표현과 같다.
// 소리는 항상 직접 형식({sound_id})으로 보낸다 — 레지스트리 참조 형식은 클라이언트에 없는 id 면 레지스트리 전체를 거부당하지만
// 직접 형식은 리소스 팩 소리도 된다.
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.worldgen.BiomeDefinition;
import org.domi.furnace.api.worldgen.DimensionTypeDefinition;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.ParticleOptions;

public final class GameRegistryCodec {

    /** 옵션 없이 {type} 만으로 쓸 수 없는 1.21.1 입자(먼지·블록·아이템 …). */
    private static final java.util.Set<String> PARTICLES_NEEDING_OPTIONS = java.util.Set.of(
            "minecraft:block", "minecraft:block_marker", "minecraft:dust", "minecraft:dust_color_transition", "minecraft:entity_effect", "minecraft:flash", "minecraft:tinted_leaves",
            "minecraft:falling_dust", "minecraft:sculk_charge", "minecraft:item", "minecraft:vibration", "minecraft:shriek");

    private GameRegistryCodec() {}

    /**
     * 바닐라 바이옴 JSON(데이터 팩 worldgen/biome 꼴) → 정의. 호환 계층이 바닐라 부모 바이옴을 본떠 만드는 늦은 바이옴(Terra 등의
     * {@code Biome.BiomeBuilder})이 부모의 소리·음악·입자·스폰을 물려받을 때 쓴다. 생성 설정(지형지물·카버)은 정의에 없다.
     */
    static BiomeDefinition biomeFromJson(com.google.gson.JsonObject j) {
        BiomeDefinition.Builder b = BiomeDefinition.builder();
        if (j.has("has_precipitation")) b.hasPrecipitation(j.get("has_precipitation").getAsBoolean());
        if (j.has("temperature")) b.temperature(j.get("temperature").getAsFloat());
        if (j.has("temperature_modifier") && "frozen".equals(j.get("temperature_modifier").getAsString())) {
            b.temperatureModifier(BiomeDefinition.TemperatureModifier.FROZEN);
        }
        if (j.has("downfall")) b.downfall(j.get("downfall").getAsFloat());
        var fx = j.has("effects") ? j.getAsJsonObject("effects") : new com.google.gson.JsonObject();
        if (fx.has("fog_color")) b.fogColor(fx.get("fog_color").getAsInt());
        if (fx.has("water_color")) b.waterColor(fx.get("water_color").getAsInt());
        if (fx.has("water_fog_color")) b.waterFogColor(fx.get("water_fog_color").getAsInt());
        if (fx.has("sky_color")) b.skyColor(fx.get("sky_color").getAsInt());
        if (fx.has("foliage_color")) b.foliageColor(fx.get("foliage_color").getAsInt());
        if (fx.has("grass_color")) b.grassColor(fx.get("grass_color").getAsInt());
        if (fx.has("dry_foliage_color")) b.dryFoliageColor(fx.get("dry_foliage_color").getAsInt());
        if (fx.has("grass_color_modifier")) {
            String m = fx.get("grass_color_modifier").getAsString();
            for (var v : BiomeDefinition.GrassColorModifier.values()) if (v.key().equals(m)) b.grassColorModifier(v);
        }
        if (fx.has("particle")) {
            var pj = fx.getAsJsonObject("particle");
            b.ambientParticle(pj.getAsJsonObject("options").get("type").getAsString(), pj.get("probability").getAsFloat());
        }
        if (fx.has("ambient_sound")) b.ambientSound(soundId(fx.get("ambient_sound")));
        if (fx.has("mood_sound")) {
            var m = fx.getAsJsonObject("mood_sound");
            b.moodSound(new BiomeDefinition.MoodSound(soundId(m.get("sound")), m.get("tick_delay").getAsInt(),
                    m.get("block_search_extent").getAsInt(), m.get("offset").getAsDouble()));
        }
        if (fx.has("additions_sound")) {
            var a = fx.getAsJsonObject("additions_sound");
            b.additionsSound(new BiomeDefinition.AdditionsSound(soundId(a.get("sound")), a.get("tick_chance").getAsDouble()));
        }
        if (fx.has("music")) {
            var pool = new java.util.ArrayList<BiomeDefinition.WeightedMusic>();
            for (var w : fx.getAsJsonArray("music")) {
                var m = w.getAsJsonObject().getAsJsonObject("data");
                pool.add(new BiomeDefinition.WeightedMusic(new BiomeDefinition.Music(soundId(m.get("sound")), m.get("min_delay").getAsInt(),
                        m.get("max_delay").getAsInt(), m.get("replace_current_music").getAsBoolean()), w.getAsJsonObject().get("weight").getAsInt()));
            }
            b.music(pool);
        }
        if (fx.has("music_volume")) b.musicVolume(fx.get("music_volume").getAsFloat());
        if (j.has("creature_spawn_probability")) b.creatureSpawnProbability(j.get("creature_spawn_probability").getAsFloat());
        if (j.has("spawners")) {
            for (var e : j.getAsJsonObject("spawners").entrySet()) {
                org.domi.furnace.api.worldgen.SpawnCategory cat = null;
                for (var c : org.domi.furnace.api.worldgen.SpawnCategory.values()) if (c.key().equals(e.getKey())) cat = c;
                if (cat == null) continue;
                for (var s : e.getValue().getAsJsonArray()) {
                    var so = s.getAsJsonObject();
                    b.spawner(cat, so.get("type").getAsString(), so.get("weight").getAsInt(), so.get("minCount").getAsInt(), so.get("maxCount").getAsInt());
                }
            }
        }
        if (j.has("spawn_costs")) {
            for (var e : j.getAsJsonObject("spawn_costs").entrySet()) {
                var c = e.getValue().getAsJsonObject();
                b.spawnCost(e.getKey(), c.get("energy_budget").getAsDouble(), c.get("charge").getAsDouble());
            }
        }
        return b.build();
    }

    /** 소리 참조: 레지스트리 이름 문자열이거나 {sound_id, range} 직접 형식. */
    private static String soundId(com.google.gson.JsonElement e) {
        return e.isJsonPrimitive() ? e.getAsString() : e.getAsJsonObject().get("sound_id").getAsString();
    }

    /** 정의가 이 서버에서 쓸 수 있는지 검사한다(알 수 없는 입자 등). 안 되면 IllegalArgumentException. */
    static void validate(BiomeDefinition def) {
        var p = def.ambientParticle();
        if (p != null) {
            if (!ParticleOptions.Registry.has(p.type())) throw new IllegalArgumentException("unknown particle type: " + p.type());
            if (PARTICLES_NEEDING_OPTIONS.contains(p.type())) throw new IllegalArgumentException("a particle that needs options cannot be a biome ambient particle: " + p.type());
        }
        for (var e : def.spawners().entrySet()) {
            for (var s : e.getValue()) {
                if (!org.domi.furnace.server.command.arguments.EntityTypes.isKnown(s.entityType())) {
                    throw new IllegalArgumentException("unknown mob type: " + s.entityType());
                }
            }
        }
        for (String type : def.spawnCosts().keySet()) {
            if (!org.domi.furnace.server.command.arguments.EntityTypes.isKnown(type)) throw new IllegalArgumentException("unknown mob type: " + type);
        }
    }

    static NbtCompound biome(BiomeDefinition d) {
        NbtCompound b = new NbtCompound();
        b.putBoolean("has_precipitation", d.hasPrecipitation());
        b.putFloat("temperature", d.temperature());
        if (d.temperatureModifier() != BiomeDefinition.TemperatureModifier.NONE) b.putString("temperature_modifier", d.temperatureModifier().key());
        b.putFloat("downfall", d.downfall());
        NbtCompound e = new NbtCompound();
        e.putInt("fog_color", d.fogColor());
        e.putInt("water_color", d.waterColor());
        e.putInt("water_fog_color", d.waterFogColor());
        e.putInt("sky_color", d.skyColor());
        d.foliageColor().ifPresent(c -> e.putInt("foliage_color", c));
        d.dryFoliageColor().ifPresent(c -> e.putInt("dry_foliage_color", c));
        d.grassColor().ifPresent(c -> e.putInt("grass_color", c));
        if (d.grassColorModifier() != BiomeDefinition.GrassColorModifier.NONE) e.putString("grass_color_modifier", d.grassColorModifier().key());
        var p = d.ambientParticle();
        if (p != null) {
            NbtCompound options = new NbtCompound();
            options.putString("type", p.type());
            NbtCompound particle = new NbtCompound();
            particle.putCompound("options", options);
            particle.putFloat("probability", p.probability());
            e.putCompound("particle", particle);
        }
        if (d.ambientSound() != null) e.putCompound("ambient_sound", sound(d.ambientSound()));
        var mood = d.moodSound();
        if (mood != null) {
            NbtCompound m = new NbtCompound();
            m.putCompound("sound", sound(mood.sound()));
            m.putInt("tick_delay", mood.tickDelay());
            m.putInt("block_search_extent", mood.blockSearchExtent());
            m.putDouble("offset", mood.offset());
            e.putCompound("mood_sound", m);
        }
        var add = d.additionsSound();
        if (add != null) {
            NbtCompound a = new NbtCompound();
            a.putCompound("sound", sound(add.sound()));
            a.putDouble("tick_chance", add.tickChance());
            e.putCompound("additions_sound", a);
        }
        var music = d.music();
        if (music != null) {
            var pool = new org.domi.furnace.server.net.io.nbt.NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_COMPOUND);
            for (var w : music) {
                NbtCompound m = new NbtCompound();
                m.putCompound("sound", sound(w.music().sound()));
                m.putInt("min_delay", w.music().minDelay());
                m.putInt("max_delay", w.music().maxDelay());
                m.putBoolean("replace_current_music", w.music().replaceCurrentMusic());
                NbtCompound entry = new NbtCompound();
                entry.putCompound("data", m);
                entry.putInt("weight", w.weight());
                pool.add(entry);
            }
            e.putList("music", pool);
        }
        e.putFloat("music_volume", d.musicVolume());
        b.putCompound("effects", e);
        return b;
    }

    private static NbtCompound sound(String id) {
        NbtCompound s = new NbtCompound();
        s.putString("sound_id", id);
        return s;
    }

    /** 클라이언트로 보내는 차원 타입(바닐라 DimensionType.DIRECT_CODEC 의 꼴). */
    public static NbtCompound dimensionType(DimensionTypeDefinition d) {
        NbtCompound t = new NbtCompound();
        d.fixedTime().ifPresent(v -> t.putLong("fixed_time", v));
        t.putBoolean("has_skylight", d.hasSkyLight());
        t.putBoolean("has_ceiling", d.hasCeiling());
        t.putBoolean("ultrawarm", d.ultraWarm());
        t.putBoolean("natural", d.natural());
        t.putDouble("coordinate_scale", d.coordinateScale());
        t.putBoolean("bed_works", d.bedWorks());
        t.putBoolean("respawn_anchor_works", d.respawnAnchorWorks());
        t.putInt("min_y", d.minY());
        t.putInt("height", d.height());
        t.putInt("logical_height", d.logicalHeight());
        t.putString("infiniburn", "#" + d.infiniburn());
        t.putString("effects", d.effects());
        t.putFloat("ambient_light", d.ambientLight());
        t.putBoolean("piglin_safe", d.piglinSafe());
        t.putBoolean("has_raids", d.hasRaids());
        d.cloudHeight().ifPresent(h -> t.putInt("cloud_height", h));
        if (d.monsterSpawnLightMin() == d.monsterSpawnLightMax()) {
            t.putInt("monster_spawn_light_level", d.monsterSpawnLightMin());
        } else {
            NbtCompound u = new NbtCompound();
            u.putString("type", "minecraft:uniform");
            u.putInt("min_inclusive", d.monsterSpawnLightMin());
            u.putInt("max_inclusive", d.monsterSpawnLightMax());
            t.putCompound("monster_spawn_light_level", u);
        }
        t.putInt("monster_spawn_block_light_limit", d.monsterSpawnBlockLightLimit());
        return t;
    }
}
