package org.domi.furnace.compat.nms;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;

/** 서버 레지스트리에 아직 걸지 않은 태그({@link Registry#prepareTagReload}). 조회기는 새 태그로 보이고 {@link #apply()} 가 서버에 건다. */
final class NmsPendingTags<T> implements Registry.PendingTags<T> {

    private final NmsMappedRegistry<T> registry;
    private final Map<TagKey<T>, List<Holder<T>>> contents = new HashMap<>();
    private final Lookup<T> lookup;

    NmsPendingTags(NmsMappedRegistry<T> registry, Map<TagKey<T>, List<Holder<T>>> tags) {
        this.registry = registry;
        Map<TagKey<T>, HolderSet.Named<T>> sets = new LinkedHashMap<>();
        tags.forEach((tag, entries) -> {
            List<Holder<T>> copy = List.copyOf(entries);
            contents.put(tag, copy);
            sets.put(tag, new HolderSet.Named<>(tag, () -> copy));
        });
        this.lookup = new Lookup<>(registry, sets);
    }

    @Override
    public ResourceKey<? extends Registry<? extends T>> key() { return registry.key(); }

    @Override
    public HolderLookup.RegistryLookup<T> lookup() { return lookup; }

    @Override
    public void apply() { registry.replaceTags(contents); }

    @Override
    public int size() { return contents.size(); }

    private record Lookup<T>(NmsMappedRegistry<T> parent, Map<TagKey<T>, HolderSet.Named<T>> tags) implements HolderLookup.RegistryLookup.Delegate<T> {

        @Override
        public Optional<HolderSet.Named<T>> get(TagKey<T> tag) { return Optional.ofNullable(tags.get(tag)); }

        @Override
        public Stream<HolderSet.Named<T>> listTags() { return tags.values().stream(); }
    }
}
