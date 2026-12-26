package io.papermc.paper.registry.event;

import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.data.EnchantmentRegistryEntry;
import io.papermc.paper.registry.data.GameEventRegistryEntry;
import io.papermc.paper.registry.data.PaintingVariantRegistryEntry;
import org.bukkit.Art;
import org.bukkit.GameEvent;
import org.bukkit.enchantments.Enchantment;
import org.jetbrains.annotations.ApiStatus;

/**
 * Paper API: 레지스트리 사건 종류. 부트스트래퍼의 {@code BootstrapContext#getLifecycleManager()} 로 건다 —
 * {@code RegistryEvents.ENCHANTMENT.freeze().newHandler(event -> event.registry().register(...))} 처럼.
 * 고치거나 더할 수 있는 레지스트리는 게임 이벤트·마법부여·그림 변종·현수막 무늬·피해 종류다.
 */
@ApiStatus.Experimental
public final class RegistryEvents {

    public static final RegistryEventProvider<GameEvent, GameEventRegistryEntry.Builder> GAME_EVENT = create(RegistryKey.GAME_EVENT);
    public static final RegistryEventProvider<Enchantment, EnchantmentRegistryEntry.Builder> ENCHANTMENT = create(RegistryKey.ENCHANTMENT);
    public static final RegistryEventProvider<Art, PaintingVariantRegistryEntry.Builder> PAINTING_VARIANT = create(RegistryKey.PAINTING_VARIANT);

    public static final RegistryEventProvider<org.bukkit.block.banner.PatternType, io.papermc.paper.registry.data.BannerPatternRegistryEntry.Builder> BANNER_PATTERN = create(RegistryKey.BANNER_PATTERN);
    public static final RegistryEventProvider<org.bukkit.damage.DamageType, io.papermc.paper.registry.data.DamageTypeRegistryEntry.Builder> DAMAGE_TYPE = create(RegistryKey.DAMAGE_TYPE);

    private static <T, B extends io.papermc.paper.registry.RegistryBuilder<T>> RegistryEventProvider<T, B> create(final RegistryKey<T> key) {
        return new RegistryEventProviderImpl<>(key);
    }

    private RegistryEvents() {
    }
}
