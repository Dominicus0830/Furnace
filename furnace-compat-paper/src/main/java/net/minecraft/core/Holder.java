package net.minecraft.core;

import java.util.Optional;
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

    /** 레지스트리에 이름으로 매인 손잡이. Furnace 의 내장 레지스트리는 얼어 있어 항상 묶여 있다. */
    class Reference<T> implements Holder<T> {

        private final ResourceKey<T> key;
        private volatile T value;

        /** 호환 모듈 전용 — 레지스트리 shim 이 만든다. */
        public Reference(ResourceKey<T> key, T value) {
            this.key = key;
            this.value = value;
        }

        /**
         * 호환 모듈 전용 — 바닐라 클래스 초기화가 만든 값의 묶이지 않은 손잡이(바닐라 intrusive 손잡이). Furnace 의 내장 레지스트리는 서버 값에 이어져
         * 그 값을 받지 않으므로 이름에 묶이지 않는다.
         */
        public static <T> Reference<T> furnaceIntrusive(T value) { return new Reference<>(null, value); }

        /**
         * 바닐라 bindValue(패키지 전용 — 플러그인은 리플렉션으로 부른다, Terra): 손잡이의 값을 정한다. 이름에 묶이지 않은(intrusive) 손잡이의 값은
         * 바꿀 수 없다.
         */
        void bindValue(T value) {
            if (key == null && value != this.value) {
                throw new IllegalStateException("Can't change holder " + key + " value: " + this.value + " -> " + value);
            }
            this.value = value;
        }

        public ResourceKey<T> key() {
            if (key == null) throw new IllegalStateException("Trying to access unbound value '" + value + "' from registry");
            return key;
        }

        @Override
        public T value() { return value; }

        @Override
        public boolean isBound() { return key != null; }

        @Override
        public boolean is(ResourceLocation location) { return key().location().equals(location); }

        @Override
        public boolean is(ResourceKey<T> other) { return key() == other; }

        @Override
        public boolean is(Predicate<ResourceKey<T>> predicate) { return predicate.test(key()); }

        @Override
        public boolean is(Holder<T> other) { return other.is(key()); }

        @Override
        public boolean is(TagKey<T> tag) { return key != null && org.domi.furnace.compat.nms.NmsTags.isTagged(key, tag); }

        @Override
        public Stream<TagKey<T>> tags() { return key == null ? Stream.of() : org.domi.furnace.compat.nms.NmsTags.tagsOf(key); }

        @Override
        public Optional<ResourceKey<T>> unwrapKey() { return Optional.ofNullable(key); }

        @Override
        public Kind kind() { return Kind.REFERENCE; }

        @Override
        public String toString() { return "Reference{" + key + "=" + value + "}"; }
    }
}
