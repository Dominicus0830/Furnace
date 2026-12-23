package org.domi.furnace.compat.nms;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;

/** 서버 레지스트리 묶음에서 이어진 층들({@code from} 이상 {@code to} 미만)만 거른 보기 — {@link net.minecraft.server.RegistryLayer} 의 차례(고정, 월드젠, 차원, 다시 읽힘). */
public record NmsRegistryLayer(int from, int to) implements RegistryAccess.Frozen {

    public static final int COUNT = 4;

    /** 월드젠 층(바닐라 {@code RegistryDataLoader.WORLDGEN_REGISTRIES}) 가운데 이름이 {@code worldgen/} 으로 시작하지 않는 것. */
    private static final Set<String> WORLDGEN = Set.of("dimension_type", "chat_type", "trim_pattern", "trim_material", "wolf_variant", "painting_variant", "damage_type",
            "banner_pattern", "enchantment", "enchantment_provider", "jukebox_song");
    /** {@code worldgen/} 으로 시작하는 것 가운데 데이터 팩이 채우는 것 — 나머지(지형지물 종류표 등)는 내장이라 고정 층이다. */
    private static final Set<String> DATA_DRIVEN = Set.of("worldgen/biome", "worldgen/configured_carver", "worldgen/configured_feature", "worldgen/placed_feature",
            "worldgen/structure", "worldgen/structure_set", "worldgen/processor_list", "worldgen/template_pool", "worldgen/noise_settings", "worldgen/noise",
            "worldgen/density_function", "worldgen/world_preset", "worldgen/flat_level_generator_preset", "worldgen/multi_noise_biome_source_parameter_list");
    private static final Set<String> RELOADABLE = Set.of("loot_table", "predicate", "item_modifier");

    private static int layer(ResourceKey<?> key) {
        var id = key.location();
        if (!id.getNamespace().equals("minecraft")) return 0;
        String name = id.getPath();
        if (RELOADABLE.contains(name)) return 3;
        if (name.equals("dimension")) return 2;
        return WORLDGEN.contains(name) || DATA_DRIVEN.contains(name) ? 1 : 0;
    }

    private boolean has(ResourceKey<?> key) {
        int l = layer(key);
        return l >= from && l < to;
    }

    /** 이어진 서버 층들이면 그 전부를 보는 보기, 아니면 null. */
    public static RegistryAccess.Frozen join(List<RegistryAccess.Frozen> layers) {
        if (layers.isEmpty() || !(layers.get(0) instanceof NmsRegistryLayer first)) return null;
        int end = first.to;
        for (RegistryAccess.Frozen l : layers.subList(1, layers.size())) {
            if (!(l instanceof NmsRegistryLayer next) || next.from != end) return null;
            end = next.to;
        }
        return first.from == 0 && end == COUNT ? RegistryAccess.SERVER : new NmsRegistryLayer(first.from, end);
    }

    @Override
    public <E> Optional<Registry<E>> registry(ResourceKey<? extends Registry<? extends E>> key) { return has(key) ? RegistryAccess.SERVER.registry(key) : Optional.empty(); }

    @Override
    public Stream<RegistryAccess.RegistryEntry<?>> registries() { return RegistryAccess.SERVER.registries().filter(e -> has(e.key())); }
}
