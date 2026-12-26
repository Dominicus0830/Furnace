package net.minecraft.core;

import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

/**
 * 레지스트리 값 손잡이(Mojang 이름 shim, N0). 태그({@code is(TagKey)}·{@code tags()})는 지금 걸린 태그(데이터 팩 리로드 뒤 값)를 서버에 묻는다.
 * toString 꼴 {@code Reference{ResourceKey[…]=…}}·{@code Direct{…}} 은 바닐라와 같다.
 */
public interface Holder<T> {

    T value();

    boolean isBound();

    boolean is(ResourceLocation location);

    boolean is(ResourceKey<T> key);

    boolean is(Predicate<ResourceKey<T>> predicate);

    boolean is(Holder<T> other);

    boolean is(TagKey<T> tag);

    Stream<TagKey<T>> tags();

    Optional<ResourceKey<T>> unwrapKey();

    Kind kind();

    /**
     * 바닐라 canSerializeIn: 이 손잡이를 그 소유자(레지스트리 묶음)의 이름으로 쓸 수 있는가. Furnace 의 내장·데이터 팩 레지스트리는 서버 하나의 묶음이라
     * 늘 참이다(바닐라도 같은 서버 레지스트리 문맥이면 참).
     */
    default boolean canSerializeIn(HolderOwner<T> owner) { return true; }

    /** 바닐라 unwrap: 이름에 매인 손잡이는 왼쪽(이름), 직접 값은 오른쪽(값). */
    default com.mojang.datafixers.util.Either<ResourceKey<T>, T> unwrap() {
        Optional<ResourceKey<T>> k = unwrapKey();
        return k.isPresent() ? com.mojang.datafixers.util.Either.left(k.get()) : com.mojang.datafixers.util.Either.right(value());
    }

    default String getRegisteredName() { return unwrapKey().map(k -> k.location().toString()).orElse("[unregistered]"); }

    static <T> Holder<T> direct(T value) { return new Direct<>(value); }

    enum Kind { REFERENCE, DIRECT }

    record Direct<T>(T value) implements Holder<T> {

        @Override
        public boolean isBound() { return true; }

        @Override
        public boolean is(ResourceLocation location) { return false; }

        @Override
        public boolean is(ResourceKey<T> key) { return false; }

        @Override
        public boolean is(Predicate<ResourceKey<T>> predicate) { return false; }

        @Override
        public boolean is(Holder<T> other) { return value.equals(other.value()); }

        @Override
        public boolean is(TagKey<T> tag) { return false; }

        @Override
        public Stream<TagKey<T>> tags() { return Stream.of(); }

        @Override
        public Optional<ResourceKey<T>> unwrapKey() { return Optional.empty(); }

        @Override
        public Kind kind() { return Kind.DIRECT; }

        @Override
        public String toString() { return "Direct{" + value + "}"; }
    }

    /**
     * 레지스트리에 이름으로 매인 손잡이. 두 꼴이 있다.
     * <ul>
     *   <li>서버 레지스트리의 것(owner 없음, {@link #Reference(ResourceKey, Object)}): 늘 묶여 있고 태그는 서버에 묻는다.</li>
     *   <li>플러그인이 만든 레지스트리(Paper 몸통의 {@code new MappedRegistry})의 것: 바닐라처럼 소유자·이름·값·태그를 스스로 든다.</li>
     * </ul>
     */
    class Reference<T> implements Holder<T> {

        /** 바닐라 Reference.Type: 이름이 먼저인 것과 값이 먼저인 것(intrusive). */
        protected enum Type { STAND_ALONE, INTRUSIVE }

        private final HolderOwner<T> owner;
        private final Type type;
        /** 묶인 태그. null 이면 서버의 지금 태그. */
        private Set<TagKey<T>> tags;
        private ResourceKey<T> key;
        private volatile T value;

        /** 바닐라 생성자: 태그가 없는, 소유자가 있는 손잡이. */
        protected Reference(Type type, HolderOwner<T> owner, ResourceKey<T> key, T value) {
            this.type = type;
            this.owner = owner;
            this.tags = Set.of();
            this.key = key;
            this.value = value;
        }

        /** 바닐라: 이름만 있고 값은 나중에 묶는 손잡이. */
        public static <T> Reference<T> createStandAlone(HolderOwner<T> owner, ResourceKey<T> key) { return new Reference<>(Type.STAND_ALONE, owner, key, null); }

        /** 바닐라: 값만 있고 이름은 등록할 때 묶는 손잡이. */
        public static <T> Reference<T> createIntrusive(HolderOwner<T> owner, T value) { return new Reference<>(Type.INTRUSIVE, owner, null, value); }

        /** 호환 모듈 전용 — 레지스트리 shim 이 만든다. */
        public Reference(ResourceKey<T> key, T value) {
            this.type = key == null ? Type.INTRUSIVE : Type.STAND_ALONE;
            this.owner = null;
            this.key = key;
            this.value = value;
        }

        /**
         * 호환 모듈 전용 — 바닐라 클래스 초기화가 만든 값의 묶이지 않은 손잡이(바닐라 intrusive 손잡이). Furnace 의 내장 레지스트리는 서버 값에 이어져
         * 그 값을 받지 않으므로 이름에 묶이지 않는다.
         */
        public static <T> Reference<T> furnaceIntrusive(T value) { return new Reference<>(null, value); }

        /** 바닐라 bindKey: 다른 이름에 이미 묶였으면 던진다. */
        void bindKey(ResourceKey<T> key) {
            if (this.key != null && key != this.key) throw new IllegalStateException("Can't change holder key: existing=" + this.key + ", new=" + key);
            this.key = key;
        }

        /**
         * 바닐라 bindTags. 서버 레지스트리의 손잡이는 태그의 주인이 서버라 받지 않는다. 바이옴만 예외다 — 늦게 넣는 플러그인(Terra)이 모두 비운 뒤
         * {@code bindTag} 로 다시 묶으므로, 그때까지 받은 태그로 보인다({@link #furnaceServerTags}).
         */
        void bindTags(java.util.Collection<TagKey<T>> tags) {
            if (owner == null && (key == null || !key.isFor(net.minecraft.core.registries.Registries.BIOME))) {
                throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("Holder$Reference#bindTags", "tags of a server registry come from the server data packs");
            }
            Set<TagKey<T>> bound = java.util.Collections.unmodifiableSet(new it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet<>(tags));
            // 서버 태그와 같으면 서버의 지금 태그를 계속 본다 — 데이터 팩을 다시 읽은 뒤에도 옛 태그로 굳지 않는다
            this.tags = owner == null && bound.equals(org.domi.furnace.compat.nms.NmsTags.tagsOf(key).collect(java.util.stream.Collectors.toSet())) ? null : bound;
        }

        /** 호환 모듈 전용 — 서버 레지스트리의 손잡이가 다시 서버의 지금 태그를 보게 한다. */
        public void furnaceServerTags() { if (owner == null) tags = null; }

        @Override
        public boolean canSerializeIn(HolderOwner<T> owner) { return this.owner == null || this.owner.canSerializeIn(owner); }

        /**
         * 바닐라 bindValue(패키지 전용 — 플러그인은 리플렉션으로 부른다, Terra): 손잡이의 값을 정한다. 이름에 묶이지 않은(intrusive) 손잡이의 값은
         * 바꿀 수 없다.
         */
        void bindValue(T value) {
            if (type == Type.INTRUSIVE && value != this.value) {
                throw new IllegalStateException("Can't change holder " + key + " value: " + this.value + " -> " + value);
            }
            this.value = value;
        }

        /** 호환 모듈 전용 — 서로를 가리키는 정의를 읽을 때 이름만 넣어 둔 손잡이에 값을 채운다. */
        public void furnaceBind(T value) { bindValue(value); }

        public ResourceKey<T> key() {
            if (key == null) throw new IllegalStateException("Trying to access unbound value '" + value + "' from registry" + (owner == null ? "" : " " + owner));
            return key;
        }

        @Override
        public T value() {
            T v = value;
            if (v == null && owner != null) throw new IllegalStateException("Trying to access unbound value '" + key + "' from registry " + owner);
            return v;
        }

        @Override
        public boolean isBound() { return key != null && (value != null || owner == null); }

        @Override
        public boolean is(ResourceLocation location) { return key().location().equals(location); }

        @Override
        public boolean is(ResourceKey<T> other) { return key() == other; }

        @Override
        public boolean is(Predicate<ResourceKey<T>> predicate) { return predicate.test(key()); }

        @Override
        public boolean is(Holder<T> other) { return other.is(key()); }

        @Override
        public boolean is(TagKey<T> tag) { return tags != null ? tags.contains(tag) : key != null && org.domi.furnace.compat.nms.NmsTags.isTagged(key, tag); }

        @Override
        public Stream<TagKey<T>> tags() { return tags != null ? tags.stream() : key == null ? Stream.of() : org.domi.furnace.compat.nms.NmsTags.tagsOf(key); }

        @Override
        public Optional<ResourceKey<T>> unwrapKey() { return owner != null ? Optional.of(key()) : Optional.ofNullable(key); }

        @Override
        public Kind kind() { return Kind.REFERENCE; }

        @Override
        public String toString() { return "Reference{" + key + "=" + value + "}"; }
    }
}
