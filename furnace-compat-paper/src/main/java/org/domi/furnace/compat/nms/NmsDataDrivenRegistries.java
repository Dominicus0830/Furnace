package org.domi.furnace.compat.nms;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.domi.furnace.api.Furnace;

/**
 * 값 클래스가 Paper 몸통에만 있는 데이터 팩 레지스트리(2026-12-20): 깃발 무늬·갑옷 장식 재료·장식 무늬·주크박스 음악·염소 뿔 소리·시련 생성기 구성.
 * 항목 순서는 서버가 클라에 보내는 순서({@code entries}), 값은 서버가 받아들인 정의 JSON({@code definitionJson})을 그 값 클래스의
 * {@code DIRECT_CODEC} 으로 읽은 것 — Paper 가 데이터 팩을 읽을 때와 같은 코덱이다. 아이템 코덱(예: 깃발 무늬 구성요소가 붙은 발전 과제 아이콘)이
 * 이 레지스트리를 찾는다. 값 클래스가 없는 얇은 호환 모듈에서는 레지스트리가 없다(바닐라 {@code Missing registry}).
 * 서버가 정의 JSON 을 갖지 않은 항목이 있으면(바닐라 데이터 없이 띄운 시험 서버) 레지스트리가 없는 것으로 본다.
 * 구조물 묶음(structure_set)과 구조물 조각 목록(template_pool)은 클라에 보내지 않으므로 항목과 정의를 서버 생성기가 읽는 월드젠 데이터에서 가져온다({@code worldgen}·{@code worldgenJson}).
 * 시련 생성기 구성도 클라에 보내지 않는다 — 서버가 시작할 때 읽어 둔 구성을 저장 꼴({@code trialSpawnerConfig})로 받는다.
 * 정의는 서버 시작 때 고정되므로 보통 한 번 만들지만, 항목 목록이 바뀌면(정의 설치 전에 불렸을 때) 다시 만든다.
 */
public final class NmsDataDrivenRegistries {

    private NmsDataDrivenRegistries() {}

    /** 레지스트리 이름 → 값 클래스(그 클래스의 DIRECT_CODEC 으로 정의를 읽는다). */
    static final Map<String, String> VALUE_CLASSES = Map.ofEntries(
            Map.entry("minecraft:chat_type", "net.minecraft.network.chat.ChatType"),
            Map.entry("minecraft:banner_pattern", "net.minecraft.world.level.block.entity.BannerPattern"),
            Map.entry("minecraft:trim_material", "net.minecraft.world.item.equipment.trim.TrimMaterial"),
            Map.entry("minecraft:trim_pattern", "net.minecraft.world.item.equipment.trim.TrimPattern"),
            Map.entry("minecraft:wolf_sound_variant", "net.minecraft.world.entity.animal.wolf.WolfSoundVariant"),
            Map.entry("minecraft:pig_variant", "net.minecraft.world.entity.animal.PigVariant"),
            Map.entry("minecraft:cow_variant", "net.minecraft.world.entity.animal.CowVariant"),
            Map.entry("minecraft:chicken_variant", "net.minecraft.world.entity.animal.ChickenVariant"),
            Map.entry("minecraft:dialog", "net.minecraft.server.dialog.Dialog"),
            Map.entry("minecraft:trial_spawner", "net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerConfig"),
            Map.entry("minecraft:jukebox_song", "net.minecraft.world.item.JukeboxSong"),
            Map.entry("minecraft:instrument", "net.minecraft.world.item.Instrument"),
            Map.entry("minecraft:worldgen/structure_set", "net.minecraft.world.level.levelgen.structure.StructureSet"),
            Map.entry("minecraft:worldgen/template_pool", "net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool"),
            Map.entry("minecraft:worldgen/noise_settings", "net.minecraft.world.level.levelgen.NoiseGeneratorSettings"),
            Map.entry("minecraft:worldgen/noise", "net.minecraft.world.level.levelgen.synth.NormalNoise$NoiseParameters"),
            Map.entry("minecraft:worldgen/density_function", "net.minecraft.world.level.levelgen.DensityFunction"),
            Map.entry("minecraft:worldgen/multi_noise_biome_source_parameter_list", "net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList"));

    /** registries() 순서(바닐라 RegistryDataLoader.WORLDGEN_REGISTRIES 의 이것들의 순서). */
    static final List<String> ORDER = List.of("minecraft:chat_type", "minecraft:worldgen/structure_set", "minecraft:worldgen/template_pool", "minecraft:worldgen/noise_settings", "minecraft:worldgen/noise",
            "minecraft:worldgen/density_function", "minecraft:trim_pattern", "minecraft:trim_material", "minecraft:trial_spawner", "minecraft:wolf_sound_variant",
            "minecraft:pig_variant", "minecraft:cow_variant", "minecraft:chicken_variant", "minecraft:worldgen/multi_noise_biome_source_parameter_list",
            "minecraft:banner_pattern", "minecraft:jukebox_song", "minecraft:instrument", "minecraft:dialog");

    private static final String WORLDGEN = "minecraft:worldgen/";
    /** 같은 레지스트리의 다른 항목을 이름으로 가리키는 것 — 이름부터 모두 넣고 값을 채운다. */
    private static final java.util.Set<String> SELF_REFERENCING = java.util.Set.of("minecraft:worldgen/template_pool", "minecraft:worldgen/density_function");
    private static final String NOISE_SETTINGS = "minecraft:worldgen/noise_settings";
    private static final String TRIAL_SPAWNER = "minecraft:trial_spawner";
    private static final String JUKEBOX_SONG = "minecraft:jukebox_song";

    private record Synced(Furnace server, List<String> ids, Registry<Object> registry) {
        boolean current(Furnace s, List<String> now) { return server == s && ids.equals(now); }
    }

    private static final Map<String, Synced> CACHE = new ConcurrentHashMap<>();
    /** 만드는 중인 레지스트리(자물쇠 안에서만): 정의가 같은 레지스트리의 다른 항목을 가리키면(구조물 묶음의 떨어뜨리기 규칙) 먼저 읽은 것을 준다. */
    private static final Map<String, Registry<Object>> BUILDING = new java.util.HashMap<>();

    /** 그 레지스트리(값 클래스가 없으면 empty). */
    public static Optional<Registry<Object>> registry(String name) {
        String valueClass = VALUE_CLASSES.get(name);
        if (valueClass == null || !Lib.hasCodec(valueClass) && !name.equals(JUKEBOX_SONG)) return Optional.empty();
        Furnace server = Furnace.server();
        var regs = server.gameRegistries();
        List<String> ids = name.startsWith(WORLDGEN) ? List.copyOf(regs.worldgen(name).keySet())
                : name.equals(TRIAL_SPAWNER) ? org.domi.furnace.compat.CompatInternals.get().trialSpawnerConfigIds() : regs.entries(name);
        Synced c = CACHE.get(name);
        if (c != null && c.current(server, ids)) return Optional.of(c.registry());
        // 구조물 → 조각 목록 → 지형지물, 구조물 묶음 → 구조물로 서로를 읽으며 만들어지므로 NmsWorldgen 과 같은 자물쇠를 쓴다(따로 쓰면 엇갈려 멈춘다)
        synchronized (NmsWorldgen.class) {
            c = CACHE.get(name);
            if (c != null && c.current(server, ids)) return Optional.of(c.registry());
            Registry<Object> partial = BUILDING.get(name);
            if (partial != null) return Optional.of(partial);
            Registry<Object> r = Lib.build(name, valueClass, ids, regs);
            if (r == null) return name.equals(NmsBootstrapRegistries.CHAT_TYPE) ? NmsBootstrapRegistries.registry(name) : Optional.empty();
            CACHE.put(name, new Synced(server, ids, r));
            return Optional.of(r);
        }
    }

    /** DFU 를 만지는 몸통 — DFU 가 붙은 뒤에만 링크된다(CompatLinkTest). */
    static final class Lib {

        private Lib() {}

        static boolean hasCodec(String valueClass) { return codec(valueClass) != null; }

        /** 정의 JSON 을 값 클래스 코덱으로 읽은 레지스트리. 서버가 정의를 갖지 않은 항목이 있으면 null. */
        static Registry<Object> build(String name, String valueClass, List<String> ids, org.domi.furnace.api.registry.GameRegistries regs) {
            com.mojang.serialization.Codec<Object> codec = codec(valueClass);
            @SuppressWarnings({"unchecked", "rawtypes"})
            NmsMappedRegistry<Object> r = new NmsMappedRegistry<>((ResourceKey) ResourceKey.createRegistryKey(ResourceLocation.parse(name)));
            var ops = net.minecraft.resources.RegistryOps.create(jsonOps(), net.minecraft.core.RegistryAccess.SERVER);
            if (name.equals(TRIAL_SPAWNER)) {
                var nbt = net.minecraft.resources.RegistryOps.create(net.minecraft.nbt.NbtOps.INSTANCE, net.minecraft.core.RegistryAccess.SERVER);
                for (String id : ids) {
                    var saved = net.minecraft.nbt.CompoundTag.fromFurnace(org.domi.furnace.compat.CompatInternals.get().trialSpawnerConfig(id));
                    r.add(ResourceLocation.parse(id), codec.parse(nbt, saved).getOrThrow(m -> new IllegalStateException("Failed to read " + name + " " + id + ": " + m)));
                }
                return r;
            }
            var later = new java.util.LinkedHashMap<String, String>();
            for (String id : ids) {
                var def = name.startsWith(WORLDGEN) ? regs.worldgenJson(name, id) : regs.definitionJson(name, id);
                // 서버가 바닐라 데이터를 못 읽어 정의 없이 내장 동기화 값만 든 경우(시험 서버 등): 값을 만들 수 없으니 레지스트리가 없는 것으로 둔다
                if (def.isEmpty()) return null;
                later.put(id, def.get());
            }
            // 조각 목록은 다음 목록을 이름으로 가리키고 서로 물리기도 한다(empty 는 자기 자신). 밀도 함수도 다른 밀도 함수를 이름으로 부른다
            boolean named = SELF_REFERENCING.contains(name);
            if (named) ids.forEach(id -> r.reserve(ResourceLocation.parse(id)));
            BUILDING.put(name, r);
            try {
                // 다른 항목을 가리키는 정의(exclusion_zone)는 가리키는 것 뒤에 읽는다. 한 바퀴에 하나도 못 읽으면 서로 물고 있는 것이다
                while (!later.isEmpty()) {
                    int before = later.size();
                    for (var it = later.entrySet().iterator(); it.hasNext(); ) {
                        var e = it.next();
                        var json = com.google.gson.JsonParser.parseString(e.getValue());   // 밀도 함수는 숫자 하나일 수 있다
                        String other = json.isJsonObject() ? otherSet(json.getAsJsonObject()) : null;
                        if (other != null && later.containsKey(other)) continue;
                        Object value = codec == null ? NmsJukeboxSongs.read(json.getAsJsonObject())   // 글 코덱이 막혀 있는 동안
                                : codec.parse(ops, json).getOrThrow(m -> new IllegalStateException("Failed to read " + name + " " + e.getKey() + ": " + m));
                        if (named) r.bind(ResourceLocation.parse(e.getKey()), value);
                        else r.add(ResourceLocation.parse(e.getKey()), value);
                        it.remove();
                    }
                    if (later.size() == before) throw new IllegalStateException("Circular references in " + name + ": " + later.keySet());
                }
                if (name.equals(NOISE_SETTINGS)) NmsNoiseData.addMissingSettings(r);
            } finally {
                BUILDING.remove(name);
            }
            return r;
        }

        /** 구조물 묶음 정의가 떨어뜨리기 규칙으로 가리키는 다른 묶음(없으면 null). */
        private static String otherSet(com.google.gson.JsonObject json) {
            if (!(json.get("placement") instanceof com.google.gson.JsonObject p) || !(p.get("exclusion_zone") instanceof com.google.gson.JsonObject z)) return null;
            return ResourceLocation.parse(z.get("other_set").getAsString()).toString();
        }

        /** DFU JsonOps.INSTANCE — 호환 모듈은 DFU 대역(JsonOps 없음)으로 컴파일하므로 실행 때 붙은 진짜 DFU 에서 반사로 읽는다. */
        @SuppressWarnings("unchecked")
        static com.mojang.serialization.DynamicOps<com.google.gson.JsonElement> jsonOps() {
            try {
                return (com.mojang.serialization.DynamicOps<com.google.gson.JsonElement>) Class.forName("com.mojang.serialization.JsonOps", true,
                        NmsDataDrivenRegistries.class.getClassLoader()).getField("INSTANCE").get(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("DFU JsonOps is not on the class path", e);
            }
        }

        @SuppressWarnings("unchecked")
        private static com.mojang.serialization.Codec<Object> codec(String valueClass) {
            try {
                Class<?> c = Class.forName(valueClass, true, NmsDataDrivenRegistries.class.getClassLoader());
                return (com.mojang.serialization.Codec<Object>) c.getField("DIRECT_CODEC").get(null);
            } catch (ClassNotFoundException | NoSuchFieldException e) {
                return null;
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(valueClass + ".DIRECT_CODEC", e);
            }
        }
    }
}
