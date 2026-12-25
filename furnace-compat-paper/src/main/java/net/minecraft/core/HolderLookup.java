package net.minecraft.core;

import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;

/**
 * 레지스트리 조회(Mojang 이름 shim, H7b → N2b-6). 목록 읽기({@code listElements}·{@code listTags})와 레지스트리 조회기({@link RegistryLookup})·묶음
 * 조회기({@link Provider})의 {@code lookup}·{@code lookupOrThrow}·{@code createSerializationContext}(T-200). {@code filterFeatures} 는
 * 기능 플래그 shim 이 없어 두지 않았다(없는 멤버 — 호출 위치에서 실패).
 */
public interface HolderLookup<T> extends HolderGetter<T> {

    Stream<Holder.Reference<T>> listElements();

    default Stream<ResourceKey<T>> listElementIds() { return listElements().map(Holder.Reference::key); }

    Stream<HolderSet.Named<T>> listTags();

    default Stream<TagKey<T>> listTagIds() { return listTags().map(HolderSet.Named::key); }

    /** 레지스트리 하나의 조회기. */
    interface RegistryLookup<T> extends HolderLookup<T>, HolderOwner<T> {

        ResourceKey<? extends Registry<? extends T>> key();

        com.mojang.serialization.Lifecycle registryLifecycle();

        default RegistryLookup<T> filterElements(java.util.function.Predicate<T> filter) {
            RegistryLookup<T> self = this;
            class FurnaceFiltered implements Delegate<T> {
                @Override
                public RegistryLookup<T> parent() { return self; }

                @Override
                public Stream<Holder.Reference<T>> listElements() { return self.listElements().filter(h -> filter.test(h.value())); }

                @Override
                public Optional<Holder.Reference<T>> get(ResourceKey<T> k) { return self.get(k).filter(h -> filter.test(h.value())); }
            }
            return new FurnaceFiltered();
        }

        /** 다른 조회기를 그대로 보는 조회기. 하위가 바꿀 것만 덮어쓴다. */
        interface Delegate<T> extends RegistryLookup<T> {

            RegistryLookup<T> parent();

            @Override
            default ResourceKey<? extends Registry<? extends T>> key() { return parent().key(); }

            @Override
            default com.mojang.serialization.Lifecycle registryLifecycle() { return parent().registryLifecycle(); }

            @Override
            default Optional<Holder.Reference<T>> get(ResourceKey<T> key) { return parent().get(key); }

            @Override
            default Stream<Holder.Reference<T>> listElements() { return parent().listElements(); }

            @Override
            default Optional<HolderSet.Named<T>> get(TagKey<T> tag) { return parent().get(tag); }

            @Override
            default Stream<HolderSet.Named<T>> listTags() { return parent().listTags(); }
        }
    }

    /** 레지스트리 묶음 조회기. */
    interface Provider extends HolderGetter.Provider {

        Stream<ResourceKey<? extends Registry<?>>> listRegistryKeys();

        default Stream<RegistryLookup<?>> listRegistries() { return listRegistryKeys().map(k -> (RegistryLookup<?>) this.lookupOrThrow(k)); }

        @Override
        <T> Optional<? extends RegistryLookup<T>> lookup(ResourceKey<? extends Registry<? extends T>> registry);

        @Override
        default <T> RegistryLookup<T> lookupOrThrow(ResourceKey<? extends Registry<? extends T>> registry) {
            Optional<? extends RegistryLookup<T>> found = this.<T>lookup(registry);
            if (found.isEmpty()) throw new IllegalStateException("Registry " + registry.location() + " not found");
            return found.get();
        }

        /** 바닐라: 이 묶음으로 레지스트리를 찾는 직렬화 연산(RegistryOps). DataFixerUpper 가 있어야 부를 수 있다. */
        default <V> net.minecraft.resources.RegistryOps<V> createSerializationContext(com.mojang.serialization.DynamicOps<V> ops) {
            return net.minecraft.resources.RegistryOps.create(ops, this);
        }
    }
}
