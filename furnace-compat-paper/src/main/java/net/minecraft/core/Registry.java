package net.minecraft.core;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/**
 * 레지스트리(Mojang 이름 shim, N0). 1.21.3 부터 레지스트리가 곧 조회기({@link HolderLookup.RegistryLookup})다 — {@code get} 은 손잡이, {@code getValue} 는 값을 준다.
 * 읽기·조회 표면과, 바닐라 부트스트랩 자리의 등록({@code register*}, 12-05 레지스트리 연결)을 둔다.
 * 바닐라의 {@code Keyable}(DataFixerUpper)은 붙이지 않는다 — 그 라이브러리를 쓰는 플러그인이 없으면 서버가 싣지 않아 레지스트리를 쓰는 클래스가 모두 못 올라간다.
 * 예외 문구 {@code Missing key in …: …} 는 바닐라 {@code jz} 와 같다.
 */
public interface Registry<T> extends HolderLookup.RegistryLookup<T>, IdMap<T> {

    /**
     * 바닐라 등록. 바닐라 클래스 초기화·레지스트리 부트스트랩에서 오면 shim 레지스트리에 잇고(서버 값이 있으면 그 값), 그 밖은 바닐라처럼
     * 얼린 레지스트리 오류다 — {@link org.domi.furnace.compat.nms.NmsRegistryWrites}.
     */
    static <T> T register(Registry<? super T> registry, String id, T value) {
        return register(registry, ResourceLocation.parse(id), value);
    }

    @SuppressWarnings("unchecked")
    static <V, T extends V> T register(Registry<V> registry, ResourceLocation id, T value) {
        return register(registry, ResourceKey.create((ResourceKey<Registry<V>>) registry.key(), id), value);
    }

    static <V, T extends V> T register(Registry<V> registry, ResourceKey<V> key, T value) {
        return org.domi.furnace.compat.nms.NmsRegistryWrites.register(registry, key, value);
    }

    static <T> Holder.Reference<T> registerForHolder(Registry<T> registry, ResourceKey<T> key, T value) {
        return org.domi.furnace.compat.nms.NmsRegistryWrites.registerForHolder(registry, key, value);
    }

    @SuppressWarnings("unchecked")
    static <T> Holder.Reference<T> registerForHolder(Registry<T> registry, ResourceLocation id, T value) {
        return registerForHolder(registry, ResourceKey.create((ResourceKey<Registry<T>>) registry.key(), id), value);
    }

    @Override
    ResourceKey<? extends Registry<T>> key();

    default <U> Stream<U> keys(com.mojang.serialization.DynamicOps<U> ops) { return keySet().stream().map(l -> ops.createString(l.toString())); }

    ResourceLocation getKey(T value);

    Optional<ResourceKey<T>> getResourceKey(T value);

    @Override
    int getId(T value);

    T getValue(ResourceKey<T> key);

    T getValue(ResourceLocation location);

    Optional<RegistrationInfo> registrationInfo(ResourceKey<T> key);

    default Optional<T> getOptional(ResourceLocation location) { return Optional.ofNullable(getValue(location)); }

    default Optional<T> getOptional(ResourceKey<T> key) { return Optional.ofNullable(getValue(key)); }

    Optional<Holder.Reference<T>> getAny();

    default T getValueOrThrow(ResourceKey<T> key) {
        T v = getValue(key);
        if (v == null) throw new IllegalStateException("Missing key in " + key() + ": " + key);
        return v;
    }

    Set<ResourceLocation> keySet();

    Set<Map.Entry<ResourceKey<T>, T>> entrySet();

    Set<ResourceKey<T>> registryKeySet();

    Optional<Holder.Reference<T>> getRandom(net.minecraft.util.RandomSource random);

    default Stream<T> stream() { return java.util.stream.StreamSupport.stream(spliterator(), false); }

    boolean containsKey(ResourceLocation location);

    boolean containsKey(ResourceKey<T> key);

    Registry<T> freeze();

    Optional<Holder.Reference<T>> get(int id);

    Optional<Holder.Reference<T>> get(ResourceLocation location);

    Holder<T> wrapAsHolder(T value);

    /** 바닐라: 이름 문자열 ↔ 값 코덱(없는 이름은 "Unknown registry key in …" 오류). DataFixerUpper 가 보일 때만 부를 수 있다. */
    default com.mojang.serialization.Codec<T> byNameCodec() { return org.domi.furnace.compat.nms.NmsCodecs.byName(this); }

    /** 바닐라: 이름 문자열 ↔ 등록된 손잡이 코덱(등록되지 않은 손잡이를 쓰면 "Unregistered holder in …" 오류). */
    default com.mojang.serialization.Codec<Holder<T>> holderByNameCodec() { return org.domi.furnace.compat.nms.NmsCodecs.holderByName(this); }

    /** 바닐라: 손잡이 ↔ 레지스트리 번호 표(번호는 그 값의 번호, 없는 번호면 null). 팔레트 컨테이너의 바이옴 표로 쓰인다. */
    default IdMap<Holder<T>> asHolderIdMap() {
        class FurnaceHolderIds implements IdMap<Holder<T>> {
            @Override
            public int getId(Holder<T> holder) { return Registry.this.getId(holder.value()); }

            @Override
            public Holder<T> byId(int id) { return Registry.this.get(id).orElse(null); }

            @Override
            public int size() { return Registry.this.size(); }

            @Override
            public java.util.Iterator<Holder<T>> iterator() { return Registry.this.listElements().<Holder<T>>map(h -> h).iterator(); }
        }
        return new FurnaceHolderIds();
    }

    default Iterable<Holder<T>> getTagOrEmpty(net.minecraft.tags.TagKey<T> tag) {
        return get(tag).<Iterable<Holder<T>>>map(n -> n).orElse(java.util.List.of());
    }

    /** 지금 있는 태그의 묶음 전부. */
    Stream<HolderSet.Named<T>> getTags();

    /**
     * 바닐라 createIntrusiveHolder(값을 품은 채 이름을 기다리는 손잡이 — 블록·아이템·엔티티 종류 생성자가 부른다). 얼린 레지스트리는 바닐라처럼
     * "This registry can't create intrusive holders"(Furnace 레지스트리는 서버 시작 때 얼어 있다 — 바닐라 클래스 초기화 자리는 shim 레지스트리가 받는다).
     */
    Holder.Reference<T> createIntrusiveHolder(T value);

    /** 읽어 둔 태그를 한꺼번에 바꿀 준비(바닐라 태그 다시 읽기). {@link PendingTags#apply()} 를 부르기 전에는 바뀌지 않는다. */
    PendingTags<T> prepareTagReload(net.minecraft.tags.TagLoader.LoadResult<T> tags);

    /** 아직 걸지 않은 태그. */
    interface PendingTags<T> {

        ResourceKey<? extends Registry<? extends T>> key();

        /** 태그만 새것으로 보이는 조회기. */
        HolderLookup.RegistryLookup<T> lookup();

        void apply();

        int size();
    }
}
