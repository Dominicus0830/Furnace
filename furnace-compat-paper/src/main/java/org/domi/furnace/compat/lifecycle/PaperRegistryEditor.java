// 서버가 레지스트리·태그를 읽는 동안 끼어드는 자리(RegistryEditor)의 Paper 구현: 부트스트래퍼가 건 LifecycleEvents.TAGS·RegistryEvents 처리기를
// Paper 1.21.1 과 같은 시점·순서로 부른다.
//  - 태그: TagLoader.loadAndBuild 의 풀기 전(PaperTagListenerManager.firePreFlattenEvent)·푼 뒤(firePostFlattenEvent). 원인은 시작 때 INITIAL, /reload 때 RELOAD.
//  - 마법부여: 항목마다(바닐라·데이터 팩·플러그인) 추가 사건 → 고정 직전 고정 사건(항목 더하기, 더한 항목도 추가 사건을 받는다).
//  - 게임 이벤트: 서버가 레지스트리를 다 읽기 전, 부트스트랩이 끝난 직후 호환 계층이 직접 부른다(fireGameEvents).
// 처리기가 던지면 LifecycleRunner 가 그 플러그인 로그에 남기고 다음으로 넘어간다(Paper 는 서버 시작이 멈춘다 — user-todo/2026-12-06-paper-lifecycle-handler-errors.md).
package org.domi.furnace.compat.lifecycle;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.lifecycle.event.registrar.ReloadableRegistrarEvent;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEventType;
import io.papermc.paper.registry.PaperRegistries;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.data.EnchantmentRegistryEntry;
import io.papermc.paper.registry.data.GameEventRegistryEntry;
import io.papermc.paper.registry.data.PaperEnchantmentRegistryEntry;
import io.papermc.paper.registry.data.PaperGameEventRegistryEntry;
import io.papermc.paper.registry.data.PaintingVariantRegistryEntry;
import io.papermc.paper.registry.data.PaperPaintingVariantRegistryEntry;
import io.papermc.paper.registry.event.RegistryEntryAddEventImpl;
import io.papermc.paper.registry.event.RegistryFreezeEventImpl;
import io.papermc.paper.registry.event.WritableRegistry;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.kyori.adventure.key.Key;
import org.bukkit.GameEvent;
import org.bukkit.NamespacedKey;
import org.domi.furnace.api.registry.EnchantmentDefinition;
import org.domi.furnace.api.registry.PaintingVariant;
import org.domi.furnace.api.registry.RegistryEditor;
import org.domi.furnace.compat.i18n.CompatLang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PaperRegistryEditor implements RegistryEditor {

    private static final Logger LOG = LoggerFactory.getLogger("Furnace");

    public static final PaperRegistryEditor INSTANCE = new PaperRegistryEditor();

    private PaperRegistryEditor() {}

    // ------------------------------------------------------------------ 태그

    @Override
    public boolean wantsTags(final String registry) {
        final PaperRegistries.Entry<?> e = PaperRegistries.entryByServerId(registry);
        if (e == null) return false;
        return RegistryEventTypes.hasHandlers(RegistryEventTypes.peekPreFlatten(e.apiKey())) || RegistryEventTypes.hasHandlers(RegistryEventTypes.peekPostFlatten(e.apiKey()));
    }

    private static ReloadableRegistrarEvent.Cause cause(final boolean initial) {
        return initial ? ReloadableRegistrarEvent.Cause.INITIAL : ReloadableRegistrarEvent.Cause.RELOAD;
    }

    @Override
    public Map<String, List<TagEntryRef>> preFlatten(final String registry, final boolean initial, final Map<String, List<TagEntryRef>> tags) {
        final PaperRegistries.Entry<?> e = PaperRegistries.entryByServerId(registry);
        return e == null ? tags : pre(e.apiKey(), initial, tags);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <T> Map<String, List<TagEntryRef>> pre(final RegistryKey<T> key, final boolean initial, final Map<String, List<TagEntryRef>> tags) {
        final LifecycleEventType type = RegistryEventTypes.peekPreFlatten(key);
        if (!RegistryEventTypes.hasHandlers(type)) return tags;
        final TagRegistrars.Pre<T> registrar = new TagRegistrars.Pre<>(tags, key);
        LifecycleRunner.callReloadableRegistrarEvent(type, registrar, BootstrapContext.class, cause(initial));
        return registrar.tags;
    }

    @Override
    public Map<String, List<String>> postFlatten(final String registry, final boolean initial, final Map<String, List<String>> tags, final Predicate<String> exists) {
        final PaperRegistries.Entry<?> e = PaperRegistries.entryByServerId(registry);
        return e == null ? tags : post(e.apiKey(), initial, tags, exists);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <T> Map<String, List<String>> post(final RegistryKey<T> key, final boolean initial, final Map<String, List<String>> tags, final Predicate<String> exists) {
        final LifecycleEventType type = RegistryEventTypes.peekPostFlatten(key);
        if (!RegistryEventTypes.hasHandlers(type)) return tags;
        final TagRegistrars.Post<T> registrar = new TagRegistrars.Post<>(tags, key, exists);
        LifecycleRunner.callReloadableRegistrarEvent(type, registrar, BootstrapContext.class, cause(initial));
        return registrar.tags;
    }

    // ------------------------------------------------------------------ 마법부여

    @Override
    public boolean wantsEnchantments() {
        return RegistryEventTypes.hasEntryAddHandlers(RegistryKey.ENCHANTMENT) || RegistryEventTypes.hasHandlers(RegistryEventTypes.peekFreeze(RegistryKey.ENCHANTMENT));
    }

    @Override
    public EnchantmentDefinition enchantmentAdded(final String key, final EnchantmentDefinition definition) {
        if (!RegistryEventTypes.hasEntryAddHandlers(RegistryKey.ENCHANTMENT)) return definition;
        final PaperEnchantmentRegistryEntry.PaperBuilder builder = new PaperEnchantmentRegistryEntry.PaperBuilder(definition);
        final TypedKey<org.bukkit.enchantments.Enchantment> typed = TypedKey.create(RegistryKey.ENCHANTMENT, Key.key(key));
        RegistryEventTypes.callEntryAdd(RegistryKey.ENCHANTMENT, new RegistryEntryAddEventImpl<org.bukkit.enchantments.Enchantment, EnchantmentRegistryEntry.Builder>(typed, builder, RegistryKey.ENCHANTMENT));
        try {
            return builder.toDefinition();
        } catch (RuntimeException e) {
            LOG.warn(CompatLang.t("compat.registry-entry-invalid", RegistryKey.ENCHANTMENT.key().asString(), key, e.getMessage()));
            return definition;
        }
    }

    @Override
    public void enchantmentsFreeze(final EnchantmentAdder adder) {
        final LifecycleEventType<?, ?, ?> type = RegistryEventTypes.peekFreeze(RegistryKey.ENCHANTMENT);
        if (!RegistryEventTypes.hasHandlers(type)) return;
        final boolean[] open = {true};
        final WritableRegistry<org.bukkit.enchantments.Enchantment, EnchantmentRegistryEntry.Builder> registry = writable(typed -> {
            if (!open[0]) throw frozen(RegistryKey.ENCHANTMENT, typed);
        }, PaperEnchantmentRegistryEntry.PaperBuilder::new, source -> {
            final EnchantmentDefinition from = adder.get(source.key().asString());
            return from == null ? null : new PaperEnchantmentRegistryEntry.PaperBuilder(from);
        }, (typed, builder) -> {
            final String id = typed.key().asString();
            final EnchantmentDefinition def = ((PaperEnchantmentRegistryEntry.PaperBuilder) builder).toDefinition();   // 설정이 빠졌으면 IllegalStateException("<이름> has not been configured")
            if (adder.contains(id)) throw new IllegalStateException("Adding duplicate key '" + resourceKey(RegistryKey.ENCHANTMENT, id) + "' to registry");
            try {
                adder.add(id, def);
            } catch (IllegalArgumentException e) {
                LOG.warn(CompatLang.t("compat.registry-entry-add-rejected", RegistryKey.ENCHANTMENT.key().asString(), id, e.getMessage()));
            }
        });
        final var event = new RegistryFreezeEventImpl<org.bukkit.enchantments.Enchantment, EnchantmentRegistryEntry.Builder>(RegistryKey.ENCHANTMENT, registry);
        try {
            LifecycleRunner.callEventWhere(type, event, h -> true);
        } finally {
            open[0] = false;
        }
    }

    // ------------------------------------------------------------------ 그림 변종

    @Override
    public boolean wantsPaintingVariants() {
        return RegistryEventTypes.hasEntryAddHandlers(RegistryKey.PAINTING_VARIANT) || RegistryEventTypes.hasHandlers(RegistryEventTypes.peekFreeze(RegistryKey.PAINTING_VARIANT));
    }

    @Override
    public PaintingVariant paintingVariantAdded(final String key, final PaintingVariant variant) {
        if (!RegistryEventTypes.hasEntryAddHandlers(RegistryKey.PAINTING_VARIANT)) return variant;
        final PaperPaintingVariantRegistryEntry.PaperBuilder builder = new PaperPaintingVariantRegistryEntry.PaperBuilder(variant);
        final TypedKey<org.bukkit.Art> typed = TypedKey.create(RegistryKey.PAINTING_VARIANT, Key.key(key));
        RegistryEventTypes.callEntryAdd(RegistryKey.PAINTING_VARIANT, new RegistryEntryAddEventImpl<org.bukkit.Art, PaintingVariantRegistryEntry.Builder>(typed, builder, RegistryKey.PAINTING_VARIANT));
        try {
            return builder.toDefinition();
        } catch (RuntimeException e) {
            LOG.warn(CompatLang.t("compat.registry-entry-invalid", RegistryKey.PAINTING_VARIANT.key().asString(), key, e.getMessage()));
            return variant;
        }
    }

    @Override
    public void paintingVariantsFreeze(final PaintingVariantAdder adder) {
        final LifecycleEventType<?, ?, ?> type = RegistryEventTypes.peekFreeze(RegistryKey.PAINTING_VARIANT);
        if (!RegistryEventTypes.hasHandlers(type)) return;
        final boolean[] open = {true};
        final WritableRegistry<org.bukkit.Art, PaintingVariantRegistryEntry.Builder> registry = writable(typed -> {
            if (!open[0]) throw frozen(RegistryKey.PAINTING_VARIANT, typed);
        }, PaperPaintingVariantRegistryEntry.PaperBuilder::new, source -> {
            final PaintingVariant from = adder.get(source.key().asString());
            return from == null ? null : new PaperPaintingVariantRegistryEntry.PaperBuilder(from);
        }, (typed, builder) -> {
            final String id = typed.key().asString();
            final PaintingVariant def = ((PaperPaintingVariantRegistryEntry.PaperBuilder) builder).toDefinition();   // 설정이 빠졌으면 IllegalStateException("<이름> has not been configured")
            if (adder.contains(id)) throw new IllegalStateException("Adding duplicate key '" + resourceKey(RegistryKey.PAINTING_VARIANT, id) + "' to registry");
            try {
                adder.add(id, def);
            } catch (IllegalArgumentException e) {
                LOG.warn(CompatLang.t("compat.registry-entry-add-rejected", RegistryKey.PAINTING_VARIANT.key().asString(), id, e.getMessage()));
            }
        });
        try {
            LifecycleRunner.callEventWhere(type, new RegistryFreezeEventImpl<org.bukkit.Art, PaintingVariantRegistryEntry.Builder>(RegistryKey.PAINTING_VARIANT, registry), h -> true);
        } finally {
            open[0] = false;
        }
    }

    @Override
    public boolean wantsBannerPatterns() {
        return RegistryEventTypes.hasEntryAddHandlers(RegistryKey.BANNER_PATTERN) || RegistryEventTypes.hasHandlers(RegistryEventTypes.peekFreeze(RegistryKey.BANNER_PATTERN));
    }

    @Override
    public org.domi.furnace.api.registry.BannerPatternDefinition bannerPatternAdded(final String key, final org.domi.furnace.api.registry.BannerPatternDefinition definition) {
        if (!RegistryEventTypes.hasEntryAddHandlers(RegistryKey.BANNER_PATTERN)) return definition;
        final io.papermc.paper.registry.data.PaperBannerPatternRegistryEntry.PaperBuilder builder = new io.papermc.paper.registry.data.PaperBannerPatternRegistryEntry.PaperBuilder(definition);
        final TypedKey<org.bukkit.block.banner.PatternType> typed = TypedKey.create(RegistryKey.BANNER_PATTERN, Key.key(key));
        RegistryEventTypes.callEntryAdd(RegistryKey.BANNER_PATTERN, new RegistryEntryAddEventImpl<org.bukkit.block.banner.PatternType, io.papermc.paper.registry.data.BannerPatternRegistryEntry.Builder>(typed, builder, RegistryKey.BANNER_PATTERN));
        try {
            return builder.toDefinition();
        } catch (RuntimeException e) {
            LOG.warn(CompatLang.t("compat.registry-entry-invalid", RegistryKey.BANNER_PATTERN.key().asString(), key, e.getMessage()));
            return definition;
        }
    }

    @Override
    public void bannerPatternsFreeze(final Adder<org.domi.furnace.api.registry.BannerPatternDefinition> adder) {
        final LifecycleEventType<?, ?, ?> type = RegistryEventTypes.peekFreeze(RegistryKey.BANNER_PATTERN);
        if (!RegistryEventTypes.hasHandlers(type)) return;
        final boolean[] open = {true};
        final WritableRegistry<org.bukkit.block.banner.PatternType, io.papermc.paper.registry.data.BannerPatternRegistryEntry.Builder> registry = writable(typed -> {
            if (!open[0]) throw frozen(RegistryKey.BANNER_PATTERN, typed);
        }, io.papermc.paper.registry.data.PaperBannerPatternRegistryEntry.PaperBuilder::new, source -> {
            final org.domi.furnace.api.registry.BannerPatternDefinition from = adder.get(source.key().asString());
            return from == null ? null : new io.papermc.paper.registry.data.PaperBannerPatternRegistryEntry.PaperBuilder(from);
        }, (typed, builder) -> {
            final String id = typed.key().asString();
            final org.domi.furnace.api.registry.BannerPatternDefinition def = ((io.papermc.paper.registry.data.PaperBannerPatternRegistryEntry.PaperBuilder) builder).toDefinition();
            if (adder.contains(id)) throw new IllegalStateException("Adding duplicate key '" + resourceKey(RegistryKey.BANNER_PATTERN, id) + "' to registry");
            try {
                adder.add(id, def);
            } catch (IllegalArgumentException e) {
                LOG.warn(CompatLang.t("compat.registry-entry-add-rejected", RegistryKey.BANNER_PATTERN.key().asString(), id, e.getMessage()));
            }
        });
        try {
            LifecycleRunner.callEventWhere(type, new RegistryFreezeEventImpl<org.bukkit.block.banner.PatternType, io.papermc.paper.registry.data.BannerPatternRegistryEntry.Builder>(RegistryKey.BANNER_PATTERN, registry), h -> true);
        } finally {
            open[0] = false;
        }
    }

    @Override
    public boolean wantsDamageTypes() {
        return RegistryEventTypes.hasEntryAddHandlers(RegistryKey.DAMAGE_TYPE) || RegistryEventTypes.hasHandlers(RegistryEventTypes.peekFreeze(RegistryKey.DAMAGE_TYPE));
    }

    @Override
    public org.domi.furnace.api.registry.DamageTypeDefinition damageTypeAdded(final String key, final org.domi.furnace.api.registry.DamageTypeDefinition definition) {
        if (!RegistryEventTypes.hasEntryAddHandlers(RegistryKey.DAMAGE_TYPE)) return definition;
        final io.papermc.paper.registry.data.PaperDamageTypeRegistryEntry.PaperBuilder builder = new io.papermc.paper.registry.data.PaperDamageTypeRegistryEntry.PaperBuilder(definition);
        final TypedKey<org.bukkit.damage.DamageType> typed = TypedKey.create(RegistryKey.DAMAGE_TYPE, Key.key(key));
        RegistryEventTypes.callEntryAdd(RegistryKey.DAMAGE_TYPE, new RegistryEntryAddEventImpl<org.bukkit.damage.DamageType, io.papermc.paper.registry.data.DamageTypeRegistryEntry.Builder>(typed, builder, RegistryKey.DAMAGE_TYPE));
        try {
            return builder.toDefinition();
        } catch (RuntimeException e) {
            LOG.warn(CompatLang.t("compat.registry-entry-invalid", RegistryKey.DAMAGE_TYPE.key().asString(), key, e.getMessage()));
            return definition;
        }
    }

    @Override
    public void damageTypesFreeze(final Adder<org.domi.furnace.api.registry.DamageTypeDefinition> adder) {
        final LifecycleEventType<?, ?, ?> type = RegistryEventTypes.peekFreeze(RegistryKey.DAMAGE_TYPE);
        if (!RegistryEventTypes.hasHandlers(type)) return;
        final boolean[] open = {true};
        final WritableRegistry<org.bukkit.damage.DamageType, io.papermc.paper.registry.data.DamageTypeRegistryEntry.Builder> registry = writable(typed -> {
            if (!open[0]) throw frozen(RegistryKey.DAMAGE_TYPE, typed);
        }, io.papermc.paper.registry.data.PaperDamageTypeRegistryEntry.PaperBuilder::new, source -> {
            final org.domi.furnace.api.registry.DamageTypeDefinition from = adder.get(source.key().asString());
            return from == null ? null : new io.papermc.paper.registry.data.PaperDamageTypeRegistryEntry.PaperBuilder(from);
        }, (typed, builder) -> {
            final String id = typed.key().asString();
            final org.domi.furnace.api.registry.DamageTypeDefinition def = ((io.papermc.paper.registry.data.PaperDamageTypeRegistryEntry.PaperBuilder) builder).toDefinition();
            if (adder.contains(id)) throw new IllegalStateException("Adding duplicate key '" + resourceKey(RegistryKey.DAMAGE_TYPE, id) + "' to registry");
            try {
                adder.add(id, def);
            } catch (IllegalArgumentException e) {
                LOG.warn(CompatLang.t("compat.registry-entry-add-rejected", RegistryKey.DAMAGE_TYPE.key().asString(), id, e.getMessage()));
            }
        });
        try {
            LifecycleRunner.callEventWhere(type, new RegistryFreezeEventImpl<org.bukkit.damage.DamageType, io.papermc.paper.registry.data.DamageTypeRegistryEntry.Builder>(RegistryKey.DAMAGE_TYPE, registry), h -> true);
        } finally {
            open[0] = false;
        }
    }

    private static IllegalStateException frozen(final RegistryKey<?> key, final TypedKey<?> typed) {
        return new IllegalStateException("Registry is already frozen (trying to add key " + resourceKey(key, typed.key().asString()) + ")");
    }

    private static String resourceKey(final RegistryKey<?> registry, final String id) { return "ResourceKey[" + registry.key().asString() + " / " + id + "]"; }

    // ------------------------------------------------------------------ 게임 이벤트

    /**
     * 부트스트랩이 끝난 직후 한 번(Paper: BuiltInRegistries 를 채울 때): 내장 게임 이벤트마다 추가 사건 → 고정 사건(플러그인이 더함, 더한 항목도 추가 사건을 받는다).
     * 서버는 내장 게임 이벤트의 범위를 바꾸지 못한다 — 처리기가 range 를 바꾸면 알리고 무시한다. 더한 게임 이벤트는 Bukkit 쪽 목록에만 생긴다(서버는 쓰지 않는다).
     */
    public void fireGameEvents() {
        final RegistryKey<GameEvent> key = RegistryKey.GAME_EVENT;
        if (RegistryEventTypes.hasEntryAddHandlers(key)) {
            for (final GameEvent e : List.copyOf(GameEvent.values())) {
                final PaperGameEventRegistryEntry.PaperBuilder builder = new PaperGameEventRegistryEntry.PaperBuilder(e.getRange());
                RegistryEventTypes.callEntryAdd(key, new RegistryEntryAddEventImpl<GameEvent, GameEventRegistryEntry.Builder>(
                        TypedKey.create(key, Key.key(e.getKey().asString())), builder, key));
                if (builder.range() != e.getRange()) LOG.warn(CompatLang.t("compat.game-event-range-ignored", e.getKey().asString()));
            }
        }
        final LifecycleEventType<?, ?, ?> type = RegistryEventTypes.peekFreeze(key);
        if (!RegistryEventTypes.hasHandlers(type)) return;
        final boolean[] open = {true};
        final WritableRegistry<GameEvent, GameEventRegistryEntry.Builder> registry = writable(typed -> {
            if (!open[0]) throw frozen(key, typed);
        }, PaperGameEventRegistryEntry.PaperBuilder::new, source -> {
            final GameEvent from = GameEvent.getByKey(new NamespacedKey(source.key().namespace(), source.key().value()));
            return from == null ? null : new PaperGameEventRegistryEntry.PaperBuilder(from.getRange());
        }, (typed, builder) -> {
            final String id = typed.key().asString();
            final int range = ((PaperGameEventRegistryEntry.PaperBuilder) builder).range();   // 설정이 빠졌으면 IllegalStateException("range has not been configured")
            final NamespacedKey nk = new NamespacedKey(typed.key().namespace(), typed.key().value());
            if (GameEvent.getByKey(nk) != null) throw new IllegalStateException("Adding duplicate key '" + resourceKey(key, id) + "' to registry");
            final GameEvent added = GameEvent.registerPlugin(nk, range);
            // Paper registerWithListeners: 더한 항목도 추가 사건을 받는다(처리기가 range 를 고치면 바뀐 값은 무시된다 — 위와 같다)
            if (RegistryEventTypes.hasEntryAddHandlers(key)) {
                final PaperGameEventRegistryEntry.PaperBuilder again = new PaperGameEventRegistryEntry.PaperBuilder(added.getRange());
                RegistryEventTypes.callEntryAdd(key, new RegistryEntryAddEventImpl<GameEvent, GameEventRegistryEntry.Builder>(typed, again, key));
            }
        });
        try {
            LifecycleRunner.callEventWhere(type, new RegistryFreezeEventImpl<GameEvent, GameEventRegistryEntry.Builder>(key, registry), h -> true);
        } finally {
            open[0] = false;
        }
    }

    /**
     * 등록 몸을 Paper 의 WritableRegistry 로. check 는 처리기를 부르기 전 검사, empty·copy 는 빌더, finish 는 채운 빌더를 넣는 몸.
     * factory 는 empty()·copyFrom() 중 하나를 한 번만 받는다(Paper).
     */
    private static <T, B extends io.papermc.paper.registry.RegistryBuilder<T>> WritableRegistry<T, B> writable(
            final java.util.function.Consumer<TypedKey<T>> check, final java.util.function.Supplier<B> empty,
            final java.util.function.Function<TypedKey<T>, B> copy, final java.util.function.BiConsumer<TypedKey<T>, B> finish) {
        return (key, value) -> {
            check.accept(key);
            final Object[] made = new Object[1];
            value.accept(new io.papermc.paper.registry.RegistryBuilderFactory<T, B>() {
                private B once(final java.util.function.Supplier<B> make) {
                    if (made[0] != null) throw new IllegalStateException("Already called empty() or copyFrom()");
                    final B b = make.get();
                    made[0] = b;
                    return b;
                }

                @Override public B empty() { return once(empty); }

                @Override public B copyFrom(final TypedKey<T> source) {
                    return once(() -> {
                        final B b = copy.apply(source);
                        if (b == null) throw new IllegalArgumentException(source + " doesn't exist");
                        return b;
                    });
                }
            });
            @SuppressWarnings("unchecked") final B builder = (B) made[0];
            if (builder == null) throw new IllegalStateException("No builder was created for " + key);
            finish.accept(key, builder);
        };
    }
}
