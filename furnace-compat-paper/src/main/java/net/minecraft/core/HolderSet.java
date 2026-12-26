package net.minecraft.core;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.tags.TagKey;

/**
 * 손잡이 묶음(Mojang 이름 shim, N0). 바닐라처럼 직접 묶음({@code DirectSet[…]})과 태그 묶음({@code NamedSet(TagKey[…])[…]}).
 * 태그 묶음의 내용은 지금 걸린 태그(데이터 팩 리로드 뒤 값)를 읽을 때마다 서버에서 가져온다.
 */
public interface HolderSet<T> extends Iterable<Holder<T>> {

    Stream<Holder<T>> stream();

    int size();

    /** 내용이 정해졌는가(직접 묶음은 늘 참, 태그 묶음은 내용을 받은 뒤). */
    boolean isBound();

    com.mojang.datafixers.util.Either<TagKey<T>, List<Holder<T>>> unwrap();

    Optional<Holder<T>> getRandomElement(net.minecraft.util.RandomSource random);

    Holder<T> get(int index);

    boolean contains(Holder<T> holder);

    Optional<TagKey<T>> unwrapKey();

    boolean canSerializeIn(HolderOwner<T> owner);

    /** 바닐라처럼 상수 하나. */
    @SuppressWarnings("unchecked")
    static <T> HolderSet<T> empty() { return (HolderSet<T>) Direct.EMPTY; }

    @SafeVarargs
    static <T> Direct<T> direct(Holder<T>... holders) { return new Direct<>(List.of(holders)); }

    static <T> Direct<T> direct(List<? extends Holder<T>> holders) { return new Direct<>(List.copyOf(holders)); }

    /** 바닐라: 값마다 손잡이를 꺼내 바로 담은 묶음(예: {@code Block::builtInRegistryHolder}). */
    static <E, T> Direct<T> direct(java.util.function.Function<E, Holder<T>> mapper, java.util.Collection<E> values) {
        return direct(values.stream().map(mapper).toList());
    }

    @SafeVarargs
    static <E, T> Direct<T> direct(java.util.function.Function<E, Holder<T>> mapper, E... values) {
        return direct(mapper, List.of(values));
    }

    abstract class ListBacked<T> implements HolderSet<T> {

        protected abstract List<Holder<T>> contents();

        @Override
        public int size() { return contents().size(); }

        @Override
        public Iterator<Holder<T>> iterator() { return contents().iterator(); }

        @Override
        public Stream<Holder<T>> stream() { return contents().stream(); }

        @Override
        public java.util.Spliterator<Holder<T>> spliterator() { return contents().spliterator(); }

        @Override
        public Optional<Holder<T>> getRandomElement(net.minecraft.util.RandomSource random) {
            List<Holder<T>> c = contents();
            return c.isEmpty() ? Optional.empty() : Optional.of(c.get(random.nextInt(c.size())));
        }

        @Override
        public Holder<T> get(int index) { return contents().get(index); }

        @Override
        public boolean canSerializeIn(HolderOwner<T> owner) { return true; }
    }

    final class Direct<T> extends ListBacked<T> {

        static final Direct<Object> EMPTY = new Direct<>(List.of());

        private final List<Holder<T>> contents;
        private Set<Holder<T>> contentsSet;

        Direct(List<Holder<T>> contents) { this.contents = contents; }

        @Override
        protected List<Holder<T>> contents() { return contents; }

        @Override
        public boolean isBound() { return true; }

        @Override
        public com.mojang.datafixers.util.Either<TagKey<T>, List<Holder<T>>> unwrap() { return com.mojang.datafixers.util.Either.right(contents); }

        @Override
        public Optional<TagKey<T>> unwrapKey() { return Optional.empty(); }

        @Override
        public boolean contains(Holder<T> holder) {
            if (contentsSet == null) contentsSet = Set.copyOf(contents);
            return contentsSet.contains(holder);
        }

        @Override
        public String toString() { return "DirectSet[" + contents + "]"; }

        /** 바닐라 jq$a: 상대도 직접 묶음이고 내용 목록이 같으면 같다. */
        @Override
        public boolean equals(Object o) { return this == o || o instanceof Direct<?> d && contents.equals(d.contents); }

        @Override
        public int hashCode() { return contents.hashCode(); }
    }

    /**
     * 태그 묶음. {@code contains} 는 바닐라처럼 {@code holder.is(key)}. 서버 레지스트리의 묶음은 내용을 서버에서 읽고(source), 플러그인이 만든
     * 레지스트리의 묶음은 바닐라처럼 소유자를 알고 {@link #bind} 로 받은 내용을 든다.
     */
    class Named<T> extends ListBacked<T> {

        /** 바닐라 소유자. 서버 레지스트리의 묶음이면 null({@link #registry}). */
        private final HolderOwner<T> owner;
        /** 내용이 서버 태그인 묶음의 레지스트리. 플러그인이 만든 묶음이면 null. */
        private final org.domi.furnace.compat.nms.NmsMappedRegistry<T> registry;
        private final TagKey<T> key;
        private final Supplier<List<Holder<T>>> source;
        /**
         * 바닐라의 {@code contents} 필드(플러그인이 리플렉션으로 읽는다). 바닐라는 이 필드가 태그 내용이고, 여기서는 부를 때마다 {@code source} 로 다시
         * 채우므로 {@link #contents()} 를 거치지 않은 리플렉션 읽기는 만들 때나 마지막으로 읽었을 때의 값이다.
         */
        private volatile List<Holder<T>> contents;

        /** 바닐라 생성자: 내용이 없는 묶음. 내용은 {@link #bind} 로 받고, 그 전에 읽으면 바닐라처럼 던진다. */
        Named(HolderOwner<T> owner, TagKey<T> key) {
            this.owner = owner;
            this.registry = owner instanceof org.domi.furnace.compat.nms.NmsMappedRegistry<T> r ? r : null;   // Paper 몸통 createTag 가 만든 새 태그
            this.key = key;
            this.source = null;
        }

        /** 바닐라 bind. 서버 레지스트리의 묶음이면 서버 태그를 바꾼다. */
        void bind(List<Holder<T>> contents) {
            if (registry != null) registry.bindNamed(key, contents);
            if (source == null) this.contents = List.copyOf(contents);
        }

        @Override
        public boolean canSerializeIn(HolderOwner<T> owner) { return this.owner == null || this.owner.canSerializeIn(owner); }

        /** 호환 모듈 전용 — 레지스트리 shim 이 만든다. source 는 부를 때마다 지금 태그 내용을 준다. */
        public Named(TagKey<T> key, Supplier<List<Holder<T>>> source) { this(null, key, source); }

        /** 호환 모듈 전용 — 서버 레지스트리의 묶음({@link #bind} 가 그 레지스트리의 서버 태그를 바꾼다). */
        public Named(org.domi.furnace.compat.nms.NmsMappedRegistry<T> registry, TagKey<T> key, Supplier<List<Holder<T>>> source) {
            this.owner = null;
            this.registry = registry;
            this.key = key;
            this.source = source;
            try {
                this.contents = source.get();
            } catch (RuntimeException early) {
                // 서버가 아직 태그를 못 읽은 때(시작 중): 첫 contents() 에서 채운다
            }
        }

        public TagKey<T> key() { return key; }

        @Override
        protected List<Holder<T>> contents() {
            if (source == null) {
                List<Holder<T>> bound = contents;
                if (bound == null) throw new IllegalStateException("Trying to access unbound tag '" + key + "' from registry " + owner);
                return bound;
            }
            List<Holder<T>> now = source.get();
            this.contents = now;
            return now;
        }

        @Override
        public boolean isBound() { return source != null || contents != null; }

        @Override
        public com.mojang.datafixers.util.Either<TagKey<T>, List<Holder<T>>> unwrap() { return com.mojang.datafixers.util.Either.left(key); }

        @Override
        public Optional<TagKey<T>> unwrapKey() { return Optional.of(key); }

        @Override
        public boolean contains(Holder<T> holder) { return holder.is(key); }

        @Override
        public String toString() { return "NamedSet(" + key + ")[" + (source == null ? contents : contents()) + "]"; }
    }
}
