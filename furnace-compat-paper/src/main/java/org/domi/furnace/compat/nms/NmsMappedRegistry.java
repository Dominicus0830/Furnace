package org.domi.furnace.compat.nms;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/**
 * 얼어 있는 내장 레지스트리 shim(바닐라 MappedRegistry 의 읽기 규칙). 번호는 넣은 순서(= 바닐라 레지스트리 번호).
 * 기본값 없는 것(소리·효과): 모르는 이름·번호·값이면 {@code get}·{@code byId}·{@code getKey} 는 null, {@code getId} 는 -1.
 * 기본값 있는 것은 {@link NmsDefaultedRegistry} — 그 기본값 쪽을 돌려준다. {@code getOptional} 류는 둘 다 비어 있다.
 */
public class NmsMappedRegistry<T> extends net.minecraft.core.MappedRegistry<T> {

    private final ResourceKey<? extends Registry<T>> key;
    private final ResourceLocation defaultKey;
    private final List<Holder.Reference<T>> byId = new ArrayList<>();
    private final Map<ResourceLocation, Holder.Reference<T>> byLocation = new HashMap<>();
    private final Map<T, Integer> idOf = new IdentityHashMap<>();
    private final Map<T, Holder.Reference<T>> holderOf = new IdentityHashMap<>();
    private Holder.Reference<T> defaultValue;

    /** 기본값 없는 레지스트리. */
    public NmsMappedRegistry(ResourceKey<? extends Registry<T>> key) { this(key, null); }

    NmsMappedRegistry(ResourceKey<? extends Registry<T>> key, ResourceLocation defaultKey) {
        super(key, com.mojang.serialization.Lifecycle.stable());
        this.key = key;
        this.defaultKey = defaultKey;
        FROZEN.set(this, true);   // 서버가 뜬 뒤의 레지스트리는 얼어 있다
        NmsRegistryFields.install(this);
    }

    /** 상위 필드 보기({@link NmsRegistryFields})가 읽는 목록들 — 늘 지금 것이다. */
    final List<Holder.Reference<T>> holdersById() { beforeRead(); return byId; }

    final Map<ResourceLocation, Holder.Reference<T>> holdersByLocation() { beforeRead(); return byLocation; }

    final Map<T, Holder.Reference<T>> holdersByValue() { beforeRead(); return holderOf; }

    final Map<T, Integer> idsByValue() { beforeRead(); return idOf; }

    /**
     * 바닐라 {@code MappedRegistry.frozen}(플러그인이 리플렉션으로 푼다). 실행 때 상위는 껍데기(Paper)라 이름으로만 닿는다 — 축소 빌드의 손 틀도
     * 같은 이름의 필드를 둔다.
     */
    private static final java.lang.invoke.VarHandle FROZEN;
    static {
        try {
            FROZEN = java.lang.invoke.MethodHandles.privateLookupIn(net.minecraft.core.MappedRegistry.class, java.lang.invoke.MethodHandles.lookup())
                    .findVarHandle(net.minecraft.core.MappedRegistry.class, "frozen", boolean.class);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    /** 지금 얼어 있는가(플러그인이 frozen 을 풀었으면 false). */
    private boolean frozen() { return (boolean) FROZEN.get(this); }

    /** 바닐라 freeze: 다시 얼린다(Furnace 레지스트리는 늘 짜여 있으므로 검사할 것이 없다). */
    @Override
    public Registry<T> freeze() {
        FROZEN.set(this, true);
        return this;
    }

    /** 바닐라 validateWrite(키): 얼어 있으면 같은 문구로 거절. */
    public void validateWrite(ResourceKey<T> k) {
        if (frozen()) throw new IllegalStateException("Registry is already frozen (trying to add key " + k + ")");
    }

    /** 바닐라 clearIntrusiveHolder: Furnace 레지스트리는 기다리는 손잡이가 없다. */
    public void clearIntrusiveHolder(T value) {}

    /** 바닐라 registryLifecycle: 내장 레지스트리는 안정. */
    public com.mojang.serialization.Lifecycle registryLifecycle() { return com.mojang.serialization.Lifecycle.stable(); }

    /** 바닐라 getRandom(Util.getRandomSafe): 비었으면 빈 값, 아니면 번호 하나를 고른다. */
    public Optional<Holder.Reference<T>> getRandom(net.minecraft.util.RandomSource random) {
        beforeRead();
        return byId.isEmpty() ? Optional.empty() : Optional.of(byId.get(random.nextInt(byId.size())));
    }

    private volatile net.minecraft.core.HolderLookup.RegistryLookup<T> lookup;

    /** 바닐라 asLookup: 이 레지스트리를 그대로 보는 조회기(하나를 만들어 둔다 — 바닐라도 레지스트리마다 하나). */
    @Override
    public net.minecraft.core.HolderLookup.RegistryLookup<T> asLookup() {
        net.minecraft.core.HolderLookup.RegistryLookup<T> l = lookup;
        if (l == null) {
            NmsMappedRegistry<T> self = this;
            lookup = l = new net.minecraft.core.HolderLookup.RegistryLookup<>() {
                @Override
                public ResourceKey<? extends Registry<? extends T>> key() { return self.key(); }

                @Override
                public Stream<Holder.Reference<T>> listElements() { return self.holders(); }

                @Override
                public Stream<net.minecraft.core.HolderSet.Named<T>> listTags() { return self.getTagNames().map(self::getOrCreateTag); }

                @Override
                public Optional<Holder.Reference<T>> get(ResourceKey<T> k) { return self.getHolder(k); }

                @Override
                public Optional<net.minecraft.core.HolderSet.Named<T>> get(net.minecraft.tags.TagKey<T> tag) { return self.getTag(tag); }
            };
        }
        return l;
    }

    /** 바닐라 holderOwner: 조회기(손잡이 직렬화 검사가 이 주인과 견준다). */
    public net.minecraft.core.HolderOwner<T> holderOwner() { return asLookup(); }

    /** 바닐라 getTags: 묶인 태그마다 (키, 태그 집합) 짝. */
    @Override
    public Stream<com.mojang.datafixers.util.Pair<net.minecraft.tags.TagKey<T>, net.minecraft.core.HolderSet.Named<T>>> getTags() {
        return getTagNames().map(k -> com.mojang.datafixers.util.Pair.of(k, getOrCreateTag(k)));
    }

    /** 만들 때만 — 다음 번호로 넣는다. */
    public Holder.Reference<T> add(ResourceLocation location, T value) {
        @SuppressWarnings("unchecked")
        ResourceKey<T> k = ResourceKey.create((ResourceKey<Registry<T>>) (ResourceKey<?>) key, location);
        Holder.Reference<T> h = new Holder.Reference<>(k, value);
        idOf.put(value, byId.size());
        byId.add(h);
        byLocation.put(location, h);
        holderOf.put(value, h);
        if (location.equals(defaultKey)) defaultValue = h;
        return h;
    }

    /** 만들 때만 — 값 없는 손잡이를 다음 번호로 넣는다. 서로를 가리키는 정의(구조물 조각 목록)를 읽을 때 먼저 모두 넣고 {@link #bind} 로 값을 채운다. */
    final void reserve(ResourceLocation location) {
        @SuppressWarnings("unchecked")
        ResourceKey<T> k = ResourceKey.create((ResourceKey<Registry<T>>) (ResourceKey<?>) key, location);
        @SuppressWarnings("unchecked")
        Holder.Reference<T> h = Holder.Reference.createStandAlone((net.minecraft.core.HolderOwner<T>) ANY_OWNER, k);
        byId.add(h);
        byLocation.put(location, h);
    }

    /** 값을 나중에 채우는 손잡이의 주인: 채우기 전에는 바닐라처럼 묶이지 않은 손잡이로 보이고(밀도 함수가 이것을 묻는다), 쓰기는 다른 서버 손잡이처럼 어디서나 된다. */
    private static final net.minecraft.core.HolderOwner<Object> ANY_OWNER = new AnyOwner();

    private static final class AnyOwner implements net.minecraft.core.HolderOwner<Object> {
        @Override
        public boolean canSerializeIn(net.minecraft.core.HolderOwner<Object> owner) { return true; }

        @Override
        public String toString() { return "the server registries"; }
    }

    /** {@link #reserve} 로 넣은 자리에 값을 채운다(손잡이 객체는 그대로). */
    final void bind(ResourceLocation location, T value) {
        Holder.Reference<T> h = byLocation.get(location);
        h.furnaceBind(value);
        idOf.put(value, byId.indexOf(h));
        holderOf.put(value, h);
    }

    /**
     * 만들 때만 — 이미 만든 손잡이를 다음 번호로 넣는다(바이옴처럼 다른 shim 이 같은 손잡이 객체를 쥐고 있어야 할 때, 정체성 비교가 맞게).
     * 손잡이의 키는 이 레지스트리 키여야 한다.
     */
    public Holder.Reference<T> addHolder(Holder.Reference<T> h) {
        idOf.put(h.value(), byId.size());
        byId.add(h);
        byLocation.put(h.key().location(), h);
        holderOf.put(h.value(), h);
        return h;
    }

    /**
     * 만들 때만 — 정해진 번호(바닐라 번호)에 넣는다. 사이에 빈 번호가 남을 수 있다(빈 번호는 {@code byId} 가 기본값·null, 목록에서 빠진다).
     */
    protected final Holder.Reference<T> put(int id, ResourceLocation location, T value) {
        @SuppressWarnings("unchecked")
        ResourceKey<T> k = ResourceKey.create((ResourceKey<Registry<T>>) (ResourceKey<?>) key, location);
        Holder.Reference<T> h = waitingHolder(value);
        if (h == null) h = new Holder.Reference<>(k, value);
        else h.furnaceBind(k);
        while (byId.size() <= id) byId.add(null);
        byId.set(id, h);
        idOf.put(value, id);
        byLocation.put(location, h);
        holderOf.put(value, h);
        if (location.equals(defaultKey)) defaultValue = h;
        return h;
    }

    /** 값의 생성자가 미리 받아 간, 이름을 기다리는 손잡이(바닐라 unregisteredIntrusiveHolders). 없으면 null. */
    protected Holder.Reference<T> waitingHolder(T value) { return null; }

    /**
     * 만든 뒤 한 번 — 이름의 값을 바꾼다(번호·키는 그대로, 손잡이는 새것). Paper 몸통이 만든 값으로 자리 값을 갈아 끼울 때만 쓴다.
     */
    protected final void replaceValue(ResourceLocation location, T value) {
        Holder.Reference<T> old = byLocation.get(location);
        if (old == null || old.value() == value) return;
        Integer id = idOf.remove(old.value());
        holderOf.remove(old.value());
        Holder.Reference<T> h = new Holder.Reference<>(old.key(), value);
        if (id != null) {
            byId.set(id, h);
            idOf.put(value, id);
        }
        byLocation.put(location, h);
        holderOf.put(value, h);
        if (old == defaultValue) defaultValue = h;
    }

    /** 읽기 고리({@link #beforeRead()}) 없이 이름으로 손잡이. */
    protected final Holder.Reference<T> getHolderRaw(ResourceLocation location) { return byLocation.get(location); }

    /** 번호 순서의 손잡이(빈 번호는 건너뛴다). */
    private Stream<Holder.Reference<T>> holderStream() { return byId.stream().filter(java.util.Objects::nonNull); }

    private volatile java.util.function.Predicate<NmsMappedRegistry<T>> filler;
    private Thread filling;
    private Object fillLock = this;

    /**
     * 만들 때만 — 값은 처음 읽을 때 채운다. 바닐라처럼 레지스트리 객체가 값보다 먼저 있어야, 값 클래스의 정적 초기화(Paper 조각)가
     * {@code BuiltInRegistries} 필드를 읽을 때 그 필드가 아직 비어 있지 않다. 채우는 스레드가 채우는 동안 다시 읽으면 그때까지 넣은 것만 보이고,
     * 다른 스레드는 다 채울 때까지 기다린다. 채우다 던지면 다음 읽기에서 다시 채운다.
     */
    public final void fillOnFirstRead(java.util.function.Consumer<NmsMappedRegistry<T>> f) {
        fillUntil(r -> {
            f.accept(r);
            return true;
        });
    }

    /** {@link #fillOnFirstRead} 와 같되 채우는 이가 false 를 돌려주면(아직 다 못 채움 — 같은 스레드의 클래스 초기화 도중) 다음 읽기에서 다시 부른다. */
    public final void fillUntil(java.util.function.Predicate<NmsMappedRegistry<T>> f) { fillUntil(f, this); }

    /** 채우기 잠금을 함께 쓴다(서로를 읽으며 채우는 레지스트리 둘이 엇갈린 순서로 잠그지 않게). */
    public final void fillUntil(java.util.function.Predicate<NmsMappedRegistry<T>> f, Object lock) {
        fillLock = lock;
        filler = f;
    }

    /** 읽기 전에 부른다 — 처음 읽을 때 채우는 레지스트리({@link #fillOnFirstRead}, {@link NmsBootstrapRegistry}). */
    protected void beforeRead() {
        if (filler != null) fill();
    }

    private void fill() {
        synchronized (fillLock) {
            java.util.function.Predicate<NmsMappedRegistry<T>> f = filler;
            if (f == null || filling == Thread.currentThread()) return;
            filling = Thread.currentThread();
            try {
                if (f.test(this)) filler = null;
            } finally {
                filling = null;
            }
        }
    }

    /**
     * 바닐라 얼린 레지스트리처럼 거절한다(Furnace 레지스트리는 서버 시작 때 얼어 있다). 플러그인이 {@code frozen} 을 풀었으면 바이옴 레지스트리는
     * 서버 바이옴 목록 끝에 붙인다(Paper 에서 Terra 등이 쓰는 길 — 첫 접속 전까지). 마법 부여는 이 레지스트리에만 넣는다(서버의 부여대·모루·전리품은 모른다).
     * 다른 레지스트리는 늦게 넣을 수 없다.
     */
    @Override
    @SuppressWarnings("unchecked")
    public Holder.Reference<T> register(ResourceKey<T> k, T value, com.mojang.serialization.Lifecycle lifecycle) {
        if (frozen()) throw new IllegalStateException("Registry is already frozen (trying to add key " + k + ")");
        java.util.Objects.requireNonNull(k);
        java.util.Objects.requireNonNull(value);
        if (key.equals(net.minecraft.core.registries.Registries.ENCHANTMENT)) {   // 플러그인의 새 마법 부여: 이름은 잡히지만 서버가 고르지는 않는다
            beforeRead();   // 바닐라 것부터 채워 번호가 뒤에 붙게
            if (byLocation.containsKey(k.location())) throw new IllegalStateException("Adding duplicate key '" + k + "' to registry");
            org.slf4j.LoggerFactory.getLogger(NmsMappedRegistry.class).warn(org.domi.furnace.compat.i18n.CompatLang.t("compat.plugin-enchantment-not-offered", k.location()));
            return addHolder(new Holder.Reference<>(k, value));
        }
        if (!key.equals(net.minecraft.core.registries.Registries.BIOME) || !(value instanceof net.minecraft.world.level.biome.Biome b)) {
            throw new UnsupportedOperationException("Furnace cannot add entries to " + key + " after server start (only biomes): " + k);
        }
        if (byLocation.containsKey(k.location())) throw new IllegalStateException("Adding duplicate key '" + k + "' to registry");
        Holder.Reference<T> h = (Holder.Reference<T>) (Holder.Reference<?>) NmsBiomeDefs.register(
                (ResourceKey<net.minecraft.world.level.biome.Biome>) (ResourceKey<?>) k, b);
        return addHolder(h);
    }

    /** 바닐라 {@code registerMapping}: 번호는 서버가 정한 순서라 고를 수 없다 — 다음 번호일 때만 {@link #register} 와 같다. */
    @Override
    public Holder.Reference<T> registerMapping(int id, ResourceKey<T> k, T value, com.mojang.serialization.Lifecycle lifecycle) {
        if (!frozen() && id != byId.size()) throw new UnsupportedOperationException("the server numbers " + key + " by insertion order (next is " + byId.size() + "): " + k + " -> " + id);
        return register(k, value, lifecycle);
    }

    /** 바닐라 resetTags: 바이옴은 뒤따르는 bindTags 가 태그 전부를 다시 정하므로 따로 할 일이 없다(가정: Paper 처럼 둘을 이어 부른다). */
    @Override
    public void resetTags() { requireTagWrites(); }

    /**
     * 바닐라 bindTags: 받은 태그마다 구성원을 그 목록으로 바꾼다(바이옴만 — 서버의 구조물 바이옴 판정·명령·술어가 함께 본다). 받지 않은 태그는 그대로다.
     * 직접 값 손잡이는 바닐라처럼 거절한다.
     */
    @Override
    public void bindTags(Map<net.minecraft.tags.TagKey<T>, List<Holder<T>>> tagEntries) {
        requireTagWrites();
        Map<String, List<String>> names = new java.util.LinkedHashMap<>();
        tagEntries.forEach((tag, entries) -> names.put(tag.location().toString(), tagMembers(tag, entries)));
        var bridge = NmsBiomeDefs.bridge();
        names.forEach(bridge::setBiomeTag);
        holderStream().forEach(Holder.Reference::furnaceServerTags);
    }

    /**
     * 바닐라 {@code HolderSet.Named.bind}(플러그인이 리플렉션으로 부른다 — Terra 가 얼어 있는 레지스트리의 태그를 다시 묶는 길): 이 레지스트리 묶음의
     * 내용을 바꾼다. 묶음의 내용은 서버 태그이므로 서버 태그를 바꾼다. 지금 내용과 같으면 아무 일도 없다.
     */
    public final void bindNamed(net.minecraft.tags.TagKey<T> tag, List<Holder<T>> entries) {
        List<String> ids = tagMembers(tag, entries);
        if (NmsTags.exists(key, tag) && new java.util.HashSet<>(ids).equals(new java.util.HashSet<>(NmsTags.entries(key, tag)))) return;
        requireTagWrites();
        NmsBiomeDefs.bridge().setBiomeTag(tag.location().toString(), ids);
    }

    private void requireTagWrites() {
        if (!key.equals(net.minecraft.core.registries.Registries.BIOME)) {
            throw new UnsupportedOperationException("Furnace cannot rebind tags of " + key + " (only biomes)");
        }
    }

    private List<String> tagMembers(net.minecraft.tags.TagKey<T> tag, List<Holder<T>> entries) {
        List<String> ids = new ArrayList<>(entries.size());
        for (Holder<T> h : entries) {
            if (!(h instanceof Holder.Reference<T> r)) throw new IllegalStateException("Found direct holder " + h + " value in tag " + tag);
            ids.add(r.key().location().toString());
        }
        return ids;
    }

    /**
     * 바닐라 클래스 초기화가 값을 만들며 부르면(블록·아이템 생성자) 묶이지 않은 손잡이를 준다 — 그 값은 등록 때 서버 값으로 바뀌어 버려진다.
     * 그 밖(서버가 뜬 뒤 플러그인이 값을 만듦)은 바닐라 얼린 레지스트리처럼 "This registry can't create intrusive holders".
     */
    @Override
    public Holder.Reference<T> createIntrusiveHolder(T value) {
        if (!NmsRegistryWrites.bootstrapping()) throw new IllegalStateException("This registry can't create intrusive holders");
        return Holder.Reference.furnaceIntrusive(value);
    }

    /** {@code Registry.register} 꼴(값을 돌려받는 등록)의 부트스트랩 등록 — 기본은 {@link #bootstrapRegister} 의 값. */
    protected T bootstrapValue(ResourceKey<T> k, T value) { return bootstrapRegister(k, value).value(); }

    /**
     * 바닐라 클래스 초기화가 이 레지스트리에 등록할 때({@link NmsRegistryWrites}) — 서버 값으로 만든 이 레지스트리는 같은 이름의 값이 이미 있으므로
     * 그 손잡이를 돌려준다(Paper 몸통이 새로 만든 값 대신 서버에 이어진 값을 쓴다). 없는 이름은 얼린 레지스트리처럼 거절한다.
     */
    protected Holder.Reference<T> bootstrapRegister(ResourceKey<T> k, T value) {
        Holder.Reference<T> h = k != null && k.registry().equals(key.location()) ? byLocation.get(k.location()) : null;
        if (h == null) throw new IllegalStateException("Registry is already frozen (trying to add key " + k + ")");
        return h;
    }

    @Override
    public boolean isEmpty() { beforeRead(); return byLocation.isEmpty(); }

    @Override
    public net.minecraft.core.HolderGetter<T> createRegistrationLookup() { return asLookup(); }

    private T defaultValue() { return defaultValue == null ? null : defaultValue.value(); }

    /** 기본값 이름(없으면 null). */
    final ResourceLocation defaultKey() { return defaultKey; }

    @Override
    public ResourceKey<? extends Registry<T>> key() { return key; }

    @Override
    public ResourceLocation getKey(T value) {
        beforeRead();
        Holder.Reference<T> h = holderOf.get(value);
        return h == null ? defaultKey : h.key().location();
    }

    @Override
    public Optional<ResourceKey<T>> getResourceKey(T value) { beforeRead(); return Optional.ofNullable(holderOf.get(value)).map(Holder.Reference::key); }

    @Override
    public int getId(T value) {
        beforeRead();
        Integer id = idOf.get(value);
        return id != null ? id : defaultValue == null ? -1 : idOf.get(defaultValue.value());
    }

    @Override
    public T byId(int id) {
        beforeRead();
        Holder.Reference<T> h = id >= 0 && id < byId.size() ? byId.get(id) : null;
        return h != null ? h.value() : defaultValue();
    }

    @Override
    public int size() { beforeRead(); return byLocation.size(); }

    @Override
    public T get(ResourceKey<T> k) {
        beforeRead();
        if (k == null || !k.registry().equals(key.location())) return defaultValue();
        return get(k.location());
    }

    @Override
    public T get(ResourceLocation location) {
        beforeRead();
        Holder.Reference<T> h = location == null ? null : byLocation.get(location);
        return h == null ? defaultValue() : h.value();
    }

    @Override
    public Optional<T> getOptional(ResourceLocation location) { beforeRead(); return Optional.ofNullable(byLocation.get(location)).map(Holder.Reference::value); }

    @Override
    public Optional<T> getOptional(ResourceKey<T> k) {
        beforeRead();
        return k != null && k.registry().equals(key.location()) ? getOptional(k.location()) : Optional.empty();
    }

    @Override
    public Set<ResourceLocation> keySet() { beforeRead(); return Collections.unmodifiableSet(byLocation.keySet()); }

    @Override
    public Set<Map.Entry<ResourceKey<T>, T>> entrySet() {
        beforeRead();
        Set<Map.Entry<ResourceKey<T>, T>> out = new LinkedHashSet<>();
        for (var h : (Iterable<Holder.Reference<T>>) holderStream()::iterator) out.add(new AbstractMap.SimpleImmutableEntry<>(h.key(), h.value()));
        return Collections.unmodifiableSet(out);
    }

    @Override
    public Set<ResourceKey<T>> registryKeySet() {
        beforeRead();
        Set<ResourceKey<T>> out = new LinkedHashSet<>();
        for (var h : (Iterable<Holder.Reference<T>>) holderStream()::iterator) out.add(h.key());
        return Collections.unmodifiableSet(out);
    }

    @Override
    public boolean containsKey(ResourceLocation location) { beforeRead(); return byLocation.containsKey(location); }

    @Override
    public boolean containsKey(ResourceKey<T> k) { beforeRead(); return k != null && k.registry().equals(key.location()) && byLocation.containsKey(k.location()); }

    /** Furnace 내장 레지스트리는 서버 시작 때 이미 얼어 있다. */

    @Override
    public Optional<Holder.Reference<T>> getHolder(int id) { beforeRead(); return id >= 0 && id < byId.size() ? Optional.ofNullable(byId.get(id)) : Optional.empty(); }

    @Override
    public Optional<Holder.Reference<T>> furnaceHolder(ResourceLocation location) { beforeRead(); return Optional.ofNullable(byLocation.get(location)); }

    @Override
    public Optional<Holder.Reference<T>> getHolder(ResourceKey<T> k) {
        beforeRead();
        return k != null && k.registry().equals(key.location()) ? furnaceHolder(k.location()) : Optional.empty();
    }

    @Override
    public Holder<T> wrapAsHolder(T value) {
        beforeRead();
        Holder.Reference<T> h = holderOf.get(value);
        return h != null ? h : Holder.direct(value);
    }

    @Override
    public Stream<Holder.Reference<T>> holders() { beforeRead(); return holderStream(); }

    @Override
    public Iterator<T> iterator() { beforeRead(); return holderStream().map(Holder.Reference::value).iterator(); }

    private final java.util.concurrent.ConcurrentHashMap<net.minecraft.tags.TagKey<T>, net.minecraft.core.HolderSet.Named<T>> named = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * 바닐라 MappedRegistry 처럼 서버에 있는 태그이거나 이미 만든 묶음(getOrCreateTag)이면 그 묶음. 묶음은 TagKey 마다 하나다 —
     * 리로드로 태그가 사라져도 지도에 남아 빈 묶음이 된다(바닐라 bindTags 와 같다).
     */
    @Override
    public Optional<net.minecraft.core.HolderSet.Named<T>> getTag(net.minecraft.tags.TagKey<T> tag) {
        beforeRead();
        if (tag == null || !tag.isFor(key)) return Optional.empty();
        if (!named.containsKey(tag) && !NmsTags.exists(key, tag)) return Optional.empty();
        return Optional.of(getOrCreateTag(tag));
    }

    @Override
    public net.minecraft.core.HolderSet.Named<T> getOrCreateTag(net.minecraft.tags.TagKey<T> tag) {
        beforeRead();
        return named.computeIfAbsent(tag, t -> new net.minecraft.core.HolderSet.Named<>(this, t, new TagContents(t)));
    }

    /** 서버 태그 목록이 바뀔 때만(서버는 같은 태그 표에서 같은 목록 객체를 준다) 손잡이 목록을 다시 만든다. */
    private final class TagContents implements java.util.function.Supplier<List<Holder<T>>> {
        private final net.minecraft.tags.TagKey<T> tag;
        private volatile Object[] cache = {null, List.of()};

        TagContents(net.minecraft.tags.TagKey<T> tag) { this.tag = tag; }

        @SuppressWarnings("unchecked")
        @Override
        public List<Holder<T>> get() {
            List<String> ids = NmsTags.entries(key, tag);
            Object[] c = cache;
            if (c[0] == ids) return (List<Holder<T>>) c[1];
            List<Holder<T>> out = new ArrayList<>(ids.size());
            for (String id : ids) {
                Holder.Reference<T> h = byLocation.get(new ResourceLocation(id));
                if (h != null) out.add(h);
            }
            List<Holder<T>> result = List.copyOf(out);
            cache = new Object[] {ids, result};
            return result;
        }
    }

    /** 서버의 태그 이름 뒤에 여기서 만든 빈 묶음의 이름(바닐라처럼 getOrCreateTag 로 만든 것도 나온다). */
    @Override
    public Stream<net.minecraft.tags.TagKey<T>> getTagNames() {
        beforeRead();
        java.util.LinkedHashSet<net.minecraft.tags.TagKey<T>> all = new java.util.LinkedHashSet<>();
        NmsTags.names(key).forEach(all::add);
        all.addAll(named.keySet());
        return all.stream();
    }

    @Override
    public String toString() { return "Registry[" + key + " (Stable)]"; }
}
