// Paper PaperRegistryListenerManager·PaperTagListenerManager 의 사건 종류 몫: 레지스트리 키마다 항목 추가·고정·태그(풀기 전·푼 뒤) 사건 종류를 하나씩 둔다.
// 사건 종류는 처음 부를 때 만든다(Paper RegistryEventMap.getOrCreate). 서버 걸이(PaperRegistryEditor)는 처리기가 있는지만 먼저 본다(만들지 않고).
package org.domi.furnace.compat.lifecycle;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEventOwner;
import io.papermc.paper.plugin.lifecycle.event.handler.LifecycleEventHandler;
import io.papermc.paper.plugin.lifecycle.event.registrar.ReloadableRegistrarEvent;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEventType;
import io.papermc.paper.plugin.lifecycle.event.types.TagEventTypeProvider;
import io.papermc.paper.registry.PaperRegistries;
import io.papermc.paper.registry.RegistryBuilder;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.event.RegistryComposeEvent;
import io.papermc.paper.registry.event.RegistryEntryAddEvent;
import io.papermc.paper.registry.event.RegistryFreezeEvent;
import io.papermc.paper.registry.event.RegistryFreezeEventImpl;
import io.papermc.paper.registry.event.type.RegistryEntryAddConfiguration;
import io.papermc.paper.registry.event.type.RegistryEntryAddEventType;
import io.papermc.paper.tag.PostFlattenTagRegistrar;
import io.papermc.paper.tag.PreFlattenTagRegistrar;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.OptionalInt;
import java.util.function.Predicate;

public final class RegistryEventTypes {

    private RegistryEventTypes() {}

    private static final Map<RegistryKey<?>, EntryAddType<?, ?>> ADD = new IdentityHashMap<>();
    private static final Map<RegistryKey<?>, LifecycleEventType<?, ?, ?>> FREEZE = new IdentityHashMap<>();
    private static final Map<RegistryKey<?>, LifecycleEventType<?, ?, ?>> COMPOSE = new IdentityHashMap<>();
    private static final Map<RegistryKey<?>, LifecycleEventType<?, ?, ?>> PRE = new IdentityHashMap<>();
    private static final Map<RegistryKey<?>, LifecycleEventType<?, ?, ?>> POST = new IdentityHashMap<>();

    /** Paper 가 항목 추가·고정 사건을 두는 레지스트리(Modifiable·Addable). */
    private static boolean supportsEntryEvents(final RegistryKey<?> key) {
        return key == RegistryKey.ENCHANTMENT || key == RegistryKey.GAME_EVENT || key == RegistryKey.PAINTING_VARIANT
                || key == RegistryKey.BANNER_PATTERN || key == RegistryKey.DAMAGE_TYPE;
    }

    private static void requireKnown(final RegistryKey<?> key) {
        if (PaperRegistries.entryOrNull(key) == null) throw new IllegalArgumentException(key + " doesn't have an api RegistryKey");
    }

    // ---- 항목 추가

    @SuppressWarnings("unchecked")
    public static synchronized <T, B extends RegistryBuilder<T>> RegistryEntryAddEventType<T, B> entryAdd(final RegistryKey<T> key) {
        if (!supportsEntryEvents(key)) throw new IllegalArgumentException(key + " does not support RegistryEntryAddEvent");
        return (RegistryEntryAddEventType<T, B>) ADD.computeIfAbsent(key, k -> new EntryAddType<>(k));
    }

    /** 처리기가 하나라도 있는가(사건 종류를 만들지 않고). */
    public static synchronized boolean hasEntryAddHandlers(final RegistryKey<?> key) {
        final EntryAddType<?, ?> t = ADD.get(key);
        return t != null && t.hasHandlers();
    }

    /** 항목 하나가 더해진다는 사건을 부른다(키 거르개를 지난 처리기만). */
    public static synchronized <T, B extends RegistryBuilder<T>> EntryAddType<T, B> addTypeOrNull(final RegistryKey<T> key) {
        @SuppressWarnings("unchecked") final EntryAddType<T, B> t = (EntryAddType<T, B>) ADD.get(key);
        return t;
    }

    public static <T, B extends RegistryBuilder<T>> void callEntryAdd(final RegistryKey<T> key, final RegistryEntryAddEvent<T, B> event) {
        final EntryAddType<T, B> type = addTypeOrNull(key);
        if (type == null) return;
        LifecycleRunner.callEventWhere(type, event, h -> {
            @SuppressWarnings({"unchecked", "rawtypes"}) final Predicate<TypedKey> filter = (Predicate) ((EntryAddConfig<?, ?>) h.config()).filter();
            return filter == null || filter.test(event.key());
        });
    }

    // ---- 고정

    @SuppressWarnings("unchecked")
    public static synchronized <T, B extends RegistryBuilder<T>> LifecycleEventType.Prioritizable<BootstrapContext, RegistryFreezeEvent<T, B>> freeze(final RegistryKey<T> key) {
        if (!supportsEntryEvents(key)) throw new IllegalArgumentException(key + " does not support RegistryFreezeEvent");
        return (LifecycleEventType.Prioritizable<BootstrapContext, RegistryFreezeEvent<T, B>>) FREEZE.computeIfAbsent(key,
                k -> LifecycleTypes.PROVIDER.<BootstrapContext, RegistryFreezeEvent<T, B>>prioritized(k + " freeze", BootstrapContext.class));
    }

    @SuppressWarnings("unchecked")
    public static synchronized <T, B extends RegistryBuilder<T>> LifecycleEventType.Prioritizable<BootstrapContext, RegistryComposeEvent<T, B>> compose(final RegistryKey<T> key) {
        if (!supportsEntryEvents(key)) throw new IllegalArgumentException(key + " does not support RegistryComposeEvent");
        return (LifecycleEventType.Prioritizable<BootstrapContext, RegistryComposeEvent<T, B>>) COMPOSE.computeIfAbsent(key,
                k -> LifecycleTypes.PROVIDER.<BootstrapContext, RegistryComposeEvent<T, B>>prioritized(k + " compose", BootstrapContext.class));
    }

    /** 고정·조립 처리기가 하나라도 있는가. */
    public static synchronized boolean hasBuildHandlers(final RegistryKey<?> key) { return hasHandlers(FREEZE.get(key)) || hasHandlers(COMPOSE.get(key)); }

    /** 조립(새 항목 더하기) 사건을 부른 뒤 고정 사건을 부른다. */
    public static <T, B extends RegistryBuilder<T>> void fireBuild(final RegistryFreezeEventImpl<T, B> event) {
        final LifecycleEventType<?, ?, ?> compose, freeze;
        synchronized (RegistryEventTypes.class) {
            compose = COMPOSE.get(event.registryKey());
            freeze = FREEZE.get(event.registryKey());
        }
        if (hasHandlers(compose)) call(compose, event);
        if (hasHandlers(freeze)) call(freeze, event);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void call(final LifecycleEventType type, final Object event) {
        LifecycleRunner.callEventWhere(type, (io.papermc.paper.plugin.lifecycle.event.LifecycleEvent) event, h -> true);
    }

    public static boolean hasHandlers(final LifecycleEventType<?, ?, ?> type) { return type != null && ((LifecycleTypes.Type<?, ?, ?>) type).hasHandlers(); }

    // ---- 태그

    public static TagEventTypeProvider tags() { return TAGS; }

    private static final TagEventTypeProvider TAGS = new TagEventTypeProvider() {
        @Override
        @SuppressWarnings("unchecked")
        public <T> LifecycleEventType.Prioritizable<BootstrapContext, ReloadableRegistrarEvent<PreFlattenTagRegistrar<T>>> preFlatten(final RegistryKey<T> registryKey) {
            requireKnown(registryKey);
            synchronized (RegistryEventTypes.class) {
                return (LifecycleEventType.Prioritizable<BootstrapContext, ReloadableRegistrarEvent<PreFlattenTagRegistrar<T>>>) PRE.computeIfAbsent(registryKey,
                        k -> LifecycleTypes.PROVIDER.<BootstrapContext, ReloadableRegistrarEvent<PreFlattenTagRegistrar<T>>>prioritized(k + " pre-flatten", BootstrapContext.class));
            }
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> LifecycleEventType.Prioritizable<BootstrapContext, ReloadableRegistrarEvent<PostFlattenTagRegistrar<T>>> postFlatten(final RegistryKey<T> registryKey) {
            requireKnown(registryKey);
            synchronized (RegistryEventTypes.class) {
                return (LifecycleEventType.Prioritizable<BootstrapContext, ReloadableRegistrarEvent<PostFlattenTagRegistrar<T>>>) POST.computeIfAbsent(registryKey,
                        k -> LifecycleTypes.PROVIDER.<BootstrapContext, ReloadableRegistrarEvent<PostFlattenTagRegistrar<T>>>prioritized(k + " post-flatten", BootstrapContext.class));
            }
        }
    };

    public static synchronized LifecycleEventType<?, ?, ?> peekPreFlatten(final RegistryKey<?> key) { return PRE.get(key); }

    public static synchronized LifecycleEventType<?, ?, ?> peekPostFlatten(final RegistryKey<?> key) { return POST.get(key); }

    // ---- 항목 추가 사건 종류와 설정

    static final class EntryAddType<T, B extends RegistryBuilder<T>> extends LifecycleTypes.Type<BootstrapContext, RegistryEntryAddEvent<T, B>, RegistryEntryAddConfiguration<T>>
            implements RegistryEntryAddEventType<T, B> {

        /** 우선순위 작은 것 먼저, 감시(빈 값)는 맨 뒤 — LifecycleTypes.Prioritizable 과 같다. */
        private static final java.util.Comparator<LifecycleTypes.Registered<?, ?>> ORDER = java.util.Comparator.comparing(h -> ((EntryAddConfig<?, ?>) h.config()).priority(), (a, b) -> {
            if (a.equals(b)) return 0;
            if (a.isEmpty()) return 1;
            if (b.isEmpty()) return -1;
            return Integer.compare(a.getAsInt(), b.getAsInt());
        });

        EntryAddType(final RegistryKey<T> key) { super(key + " value add", BootstrapContext.class); }

        @Override
        public RegistryEntryAddConfiguration<T> newHandler(final LifecycleEventHandler<? super RegistryEntryAddEvent<T, B>> handler) {
            return new EntryAddConfig<>(handler, this);
        }

        @Override
        protected void register(final BootstrapContext owner, final LifecycleTypes.Config<BootstrapContext, RegistryEntryAddEvent<T, B>> config) {
            handlers.add(new LifecycleTypes.Registered<>(owner, config));
            handlers.sort(ORDER);
        }
    }

    static final class EntryAddConfig<T, B extends RegistryBuilder<T>> extends LifecycleTypes.Config<BootstrapContext, RegistryEntryAddEvent<T, B>>
            implements RegistryEntryAddConfiguration<T> {

        private OptionalInt priority = OptionalInt.of(0);
        private Predicate<TypedKey<T>> filter;

        EntryAddConfig(final LifecycleEventHandler<? super RegistryEntryAddEvent<T, B>> handler, final EntryAddType<T, B> type) { super(handler, type); }

        OptionalInt priority() { return priority; }

        Predicate<TypedKey<T>> filter() { return filter; }

        @Override
        public RegistryEntryAddConfiguration<T> filter(final Predicate<TypedKey<T>> filter) {
            this.filter = filter;
            return this;
        }

        @Override
        public RegistryEntryAddConfiguration<T> priority(final int priority) {
            this.priority = OptionalInt.of(priority);
            return this;
        }

        @Override
        public RegistryEntryAddConfiguration<T> monitor() {
            this.priority = OptionalInt.empty();
            return this;
        }
    }

    /** 주인 형 검사에 쓰는 표지(사건 종류는 부트스트랩 주인만 받는다). */
    static boolean isBootstrapOwner(final LifecycleEventOwner owner) { return owner instanceof BootstrapContext; }
}
