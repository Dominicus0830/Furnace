package net.minecraft.core;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/**
 * 레지스트리(Mojang 이름 shim, N0). 읽기·조회 표면과, 바닐라 부트스트랩 자리의 등록({@code register*}, 12-05 레지스트리 연결)을 둔다.
 * 예외 문구 {@code Missing key in …: …} 는 바닐라 {@code jz} 와 같다.
 */
public interface Registry<T> extends IdMap<T> {

    /**
     * 바닐라 등록. 바닐라 클래스 초기화·레지스트리 부트스트랩에서 오면 shim 레지스트리에 잇고(서버 값이 있으면 그 값), 그 밖은 바닐라처럼
     * 얼린 레지스트리 오류다 — {@link org.domi.furnace.compat.nms.NmsRegistryWrites}.
     */
    static <T> T register(Registry<? super T> registry, String id, T value) {
        return register(registry, new ResourceLocation(id), value);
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

    ResourceKey<? extends Registry<T>> key();

    ResourceLocation getKey(T value);

    Optional<ResourceKey<T>> getResourceKey(T value);

    @Override
    int getId(T value);

    T get(ResourceKey<T> key);

    T get(ResourceLocation location);

    default Optional<T> getOptional(ResourceLocation location) { return Optional.ofNullable(get(location)); }

    default Optional<T> getOptional(ResourceKey<T> key) { return Optional.ofNullable(get(key)); }

    default T getOrThrow(ResourceKey<T> key) {
        T v = get(key);
        if (v == null) throw new IllegalStateException("Missing key in " + key() + ": " + key);
        return v;
    }

    Set<ResourceLocation> keySet();

    Set<Map.Entry<ResourceKey<T>, T>> entrySet();

    Set<ResourceKey<T>> registryKeySet();

    default Stream<T> stream() { return java.util.stream.StreamSupport.stream(spliterator(), false); }

    boolean containsKey(ResourceLocation location);

    boolean containsKey(ResourceKey<T> key);

    Registry<T> freeze();

    Optional<Holder.Reference<T>> getHolder(int id);

    /** 호환 모듈 전용: 이름의 손잡이(바닐라 1.20.1 은 열쇠와 번호로만 꺼낸다). */
    Optional<Holder.Reference<T>> furnaceHolder(ResourceLocation location);

    Optional<Holder.Reference<T>> getHolder(ResourceKey<T> key);

    Holder<T> wrapAsHolder(T value);

    /** 바닐라: 이름 문자열 ↔ 값 코덱(없는 이름은 "Unknown registry key in …" 오류). DataFixerUpper 가 보일 때만 부를 수 있다. */
    default com.mojang.serialization.Codec<T> byNameCodec() { return org.domi.furnace.compat.nms.NmsCodecs.byName(this); }

    /** 바닐라: 이름 문자열 ↔ 등록된 손잡이 코덱(등록되지 않은 손잡이를 쓰면 "Unregistered holder in …" 오류). */
    default com.mojang.serialization.Codec<Holder<T>> holderByNameCodec() { return org.domi.furnace.compat.nms.NmsCodecs.holderByName(this); }

    default Holder.Reference<T> getHolderOrThrow(ResourceKey<T> key) {
        return getHolder(key).orElseThrow(() -> new IllegalStateException("Missing key in " + key() + ": " + key));
    }

    Stream<Holder.Reference<T>> holders();

    /** 바닐라: 손잡이 ↔ 레지스트리 번호 표(번호는 그 값의 번호, 없는 번호면 null). 팔레트 컨테이너의 바이옴 표로 쓰인다. */
    default IdMap<Holder<T>> asHolderIdMap() {
        class FurnaceHolderIds implements IdMap<Holder<T>> {
            @Override
            public int getId(Holder<T> holder) { return Registry.this.getId(holder.value()); }

            @Override
            public Holder<T> byId(int id) { return Registry.this.furnaceHolder(id).orElse(null); }

            @Override
            public int size() { return Registry.this.size(); }

            @Override
            public java.util.Iterator<Holder<T>> iterator() { return Registry.this.holders().<Holder<T>>map(h -> h).iterator(); }
        }
        return new FurnaceHolderIds();
    }

    /** 정의된 태그면 그 묶음(같은 TagKey 면 같은 객체), 없거나 다른 레지스트리의 태그면 empty. */
    Optional<HolderSet.Named<T>> getTag(net.minecraft.tags.TagKey<T> tag);

    default Iterable<Holder<T>> getTagOrEmpty(net.minecraft.tags.TagKey<T> tag) {
        return getTag(tag).<Iterable<Holder<T>>>map(n -> n).orElse(java.util.List.of());
    }

    /** 바닐라처럼 없는 태그면 빈 묶음을 만든다(다음 리로드에 생기면 내용이 찬다). */
    HolderSet.Named<T> getOrCreateTag(net.minecraft.tags.TagKey<T> tag);

    Stream<net.minecraft.tags.TagKey<T>> getTagNames();

    /** 바닐라 resetTags(태그를 다시 묶기 전에 비운다). Furnace 는 바이옴 레지스트리만 받는다. */
    default void resetTags() { throw new UnsupportedOperationException("Furnace cannot rebind tags of " + key()); }

    /** 바닐라 bindTags(태그 → 구성원). Furnace 는 바이옴 레지스트리만 받는다. */
    default void bindTags(java.util.Map<net.minecraft.tags.TagKey<T>, java.util.List<Holder<T>>> tagEntries) {
        throw new UnsupportedOperationException("Furnace cannot rebind tags of " + key());
    }

    /** 바닐라: 묶인 태그마다 (키, 태그 집합) 짝. */
    default Stream<com.mojang.datafixers.util.Pair<net.minecraft.tags.TagKey<T>, HolderSet.Named<T>>> getTags() {
        return getTagNames().map(k -> com.mojang.datafixers.util.Pair.of(k, getOrCreateTag(k)));
    }

    /**
     * 이 레지스트리의 조회기(바닐라 {@code asLookup()}). 목록·키 조회·태그 조회가 이 레지스트리를 그대로 본다 —
     * 키로 꺼낸 손잡이는 {@link #getHolder(ResourceKey)} 와 같은 객체다.
     */
    /**
     * 바닐라 createIntrusiveHolder(값을 품은 채 이름을 기다리는 손잡이 — 블록·아이템·엔티티 종류 생성자가 부른다). 얼린 레지스트리는 바닐라처럼
     * "This registry can't create intrusive holders"(Furnace 레지스트리는 서버 시작 때 얼어 있다 — 바닐라 클래스 초기화 자리는 shim 레지스트리가 받는다).
     */
    default Holder.Reference<T> createIntrusiveHolder(T value) { throw new IllegalStateException("This registry can't create intrusive holders"); }

    default HolderLookup.RegistryLookup<T> asLookup() {
        Registry<T> self = this;
        class FurnaceLookup implements HolderLookup.RegistryLookup<T> {
            @Override
            public ResourceKey<? extends Registry<? extends T>> key() { return self.key(); }

            @Override
            public Stream<Holder.Reference<T>> listElements() { return self.holders(); }

            @Override
            public Stream<HolderSet.Named<T>> listTags() { return self.getTagNames().map(self::getOrCreateTag); }

            @Override
            public Optional<Holder.Reference<T>> get(ResourceKey<T> k) { return self.getHolder(k); }

            @Override
            public Optional<HolderSet.Named<T>> get(net.minecraft.tags.TagKey<T> tag) { return self.getTag(tag); }
        }
        return new FurnaceLookup();
    }
}
