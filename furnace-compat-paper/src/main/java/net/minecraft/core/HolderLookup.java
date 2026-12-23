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

        /** 바닐라 registryLifecycle: 서버 레지스트리는 모두 안정이다(실험 데이터 팩의 레지스트리도 서버는 나누지 않는다). */
        default com.mojang.serialization.Lifecycle registryLifecycle() { return com.mojang.serialization.Lifecycle.stable(); }

        default RegistryLookup<T> filterElements(java.util.function.Predicate<T> filter) {
            RegistryLookup<T> self = this;
            class FurnaceFiltered implements RegistryLookup<T> {
                @Override
                public ResourceKey<? extends Registry<? extends T>> key() { return self.key(); }

                @Override
                public com.mojang.serialization.Lifecycle registryLifecycle() { return self.registryLifecycle(); }

                @Override
                public Stream<Holder.Reference<T>> listElements() { return self.listElements().filter(h -> filter.test(h.value())); }

                @Override
                public Stream<HolderSet.Named<T>> listTags() { return self.listTags(); }

                @Override
                public Optional<Holder.Reference<T>> get(ResourceKey<T> k) { return self.get(k).filter(h -> filter.test(h.value())); }

                @Override
                public Optional<HolderSet.Named<T>> get(TagKey<T> tag) { return self.get(tag); }
            }
            return new FurnaceFiltered();
        }
    }

    /** 레지스트리 묶음 조회기. */
    interface Provider {

        Stream<ResourceKey<? extends Registry<?>>> listRegistries();

        <T> Optional<RegistryLookup<T>> lookup(ResourceKey<? extends Registry<? extends T>> registry);

        default <T> RegistryLookup<T> lookupOrThrow(ResourceKey<? extends Registry<? extends T>> registry) {
            return this.<T>lookup(registry).orElseThrow(() -> new IllegalStateException("Registry " + registry.location() + " not found"));
        }

        /** 바닐라: 이 묶음으로 레지스트리를 찾는 직렬화 연산(RegistryOps). DataFixerUpper 가 있어야 부를 수 있다. */
        default <V> net.minecraft.resources.RegistryOps<V> createSerializationContext(com.mojang.serialization.DynamicOps<V> ops) {
            return net.minecraft.resources.RegistryOps.create(ops, this);
        }

        default HolderGetter.Provider asGetterLookup() {
            Provider self = this;
            class FurnaceGetter implements HolderGetter.Provider {
                @Override
                public <T> Optional<HolderGetter<T>> lookup(ResourceKey<? extends Registry<? extends T>> registry) {
                    return self.<T>lookup(registry).map(l -> (HolderGetter<T>) l);
                }
            }
            return new FurnaceGetter();
        }
    }
}
