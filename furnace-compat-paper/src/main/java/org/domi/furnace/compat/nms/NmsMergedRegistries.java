package org.domi.furnace.compat.nms;

import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;

/** 여러 층을 합쳐 얼린 레지스트리 묶음(바닐라 {@code ImmutableRegistryAccess} 를 얼린 것과 같다) — {@link net.minecraft.core.LayeredRegistryAccess}. */
public record NmsMergedRegistries(Map<ResourceKey<? extends Registry<?>>, RegistryAccess.RegistryEntry<?>> all) implements RegistryAccess.Frozen {

    public static final NmsMergedRegistries EMPTY = new NmsMergedRegistries(Map.of());

    @Override
    @SuppressWarnings("unchecked")
    public <E> Optional<Registry<E>> registry(ResourceKey<? extends Registry<? extends E>> key) {
        var e = all.get(key);
        return e == null ? Optional.empty() : Optional.of((Registry<E>) e.value());
    }

    @Override
    public Stream<RegistryAccess.RegistryEntry<?>> registries() { return all.values().stream(); }
}
