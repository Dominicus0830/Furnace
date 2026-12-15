package io.papermc.paper.registry.data;

import com.google.common.base.Preconditions;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.data.util.Checks;
import io.papermc.paper.registry.set.NamedRegistryKeySetImpl;
import io.papermc.paper.registry.set.RegistryKeySet;
import io.papermc.paper.registry.set.RegistrySet;
import io.papermc.paper.registry.tag.TagKey;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.OptionalInt;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemType;
import org.domi.furnace.api.registry.EnchantmentDefinition;
import org.domi.furnace.compat.paper.AdventureBridge;

/**
 * Paper PaperEnchantmentRegistryEntry·PaperBuilder 자리. 상태는 API 값 그대로 들고(Paper 는 NMS 값), 서버로 넘길 때만 Furnace 정의로 바꾼다.
 * 효과(effects)는 다루지 않는다 — 서버가 항목의 원래 효과를 그대로 둔다.
 */
public class PaperEnchantmentRegistryEntry implements EnchantmentRegistryEntry {

    protected Component description;
    protected RegistryKeySet<ItemType> supportedItems;
    protected RegistryKeySet<ItemType> primaryItems;
    protected OptionalInt weight = OptionalInt.empty();
    protected OptionalInt maxLevel = OptionalInt.empty();
    protected EnchantmentCost minimumCost;
    protected EnchantmentCost maximumCost;
    protected OptionalInt anvilCost = OptionalInt.empty();
    protected List<EquipmentSlotGroup> activeSlots;
    protected RegistryKeySet<Enchantment> exclusiveWith = RegistrySet.keySet(RegistryKey.ENCHANTMENT);

    /** 새 항목(설정이 비어 있다). */
    public PaperEnchantmentRegistryEntry() {
    }

    /** 있는 항목의 정의로 채운다(Paper: 기존 NMS 값에서 채움). */
    public PaperEnchantmentRegistryEntry(final EnchantmentDefinition def) {
        this.description = AdventureBridge.component(def.description());
        this.supportedItems = keySet(RegistryKey.ITEM, def.supportedItems());
        this.primaryItems = def.primaryItems() == null ? null : keySet(RegistryKey.ITEM, def.primaryItems());
        this.weight = OptionalInt.of(def.weight());
        this.maxLevel = OptionalInt.of(def.maxLevel());
        this.minimumCost = EnchantmentCost.of(def.minCost().base(), def.minCost().perLevelAboveFirst());
        this.maximumCost = EnchantmentCost.of(def.maxCost().base(), def.maxCost().perLevelAboveFirst());
        this.anvilCost = OptionalInt.of(def.anvilCost());
        final List<EquipmentSlotGroup> slots = new ArrayList<>();
        for (final String s : def.slots()) slots.add(EquipmentSlotGroup.getByName(s));
        this.activeSlots = slots;
        this.exclusiveWith = keySet(RegistryKey.ENCHANTMENT, def.exclusiveSet());
    }

    /** 정의의 항목 묶음("#태그" 하나 또는 id 목록) → 키 모음(태그면 이름 붙은 모음). */
    @SuppressWarnings("unchecked")
    private static <T extends org.bukkit.Keyed> RegistryKeySet<T> keySet(final RegistryKey<T> registryKey, final List<String> set) {
        if (set.size() == 1 && set.get(0).startsWith("#")) {
            return new NamedRegistryKeySetImpl<>(TagKey.create(registryKey, Key.key(set.get(0).substring(1))));
        }
        final List<io.papermc.paper.registry.TypedKey<T>> keys = new ArrayList<>();
        for (final String id : set) keys.add(io.papermc.paper.registry.TypedKey.create(registryKey, Key.key(id)));
        return RegistrySet.keySet(registryKey, keys);
    }

    /** 키 모음 → 정의의 항목 묶음: 이름 붙은 태그면 "#태그" 하나, 아니면 id 목록. */
    private static <T extends org.bukkit.Keyed> List<String> idSet(final RegistryKeySet<T> set) {
        if (set instanceof NamedRegistryKeySetImpl<T> named) return List.of("#" + named.tagKey().key().asString());
        final List<String> ids = new ArrayList<>();
        for (final io.papermc.paper.registry.TypedKey<T> k : set.values()) ids.add(k.key().asString());
        return ids;
    }

    @Override
    public Component description() { return Checks.asConfigured(this.description, "description"); }

    @Override
    public RegistryKeySet<ItemType> supportedItems() { return Checks.asConfigured(this.supportedItems, "supportedItems"); }

    @Override
    public RegistryKeySet<ItemType> primaryItems() { return this.primaryItems; }

    @Override
    public int weight() { return Checks.asConfigured(this.weight, "weight"); }

    @Override
    public int maxLevel() { return Checks.asConfigured(this.maxLevel, "maxLevel"); }

    @Override
    public EnchantmentCost minimumCost() { return Checks.asConfigured(this.minimumCost, "minimumCost"); }

    @Override
    public EnchantmentCost maximumCost() { return Checks.asConfigured(this.maximumCost, "maximumCost"); }

    @Override
    public int anvilCost() { return Checks.asConfigured(this.anvilCost, "anvilCost"); }

    @Override
    public List<EquipmentSlotGroup> activeSlots() { return Collections.unmodifiableList(Checks.asConfigured(this.activeSlots, "activeSlots")); }

    @Override
    public RegistryKeySet<Enchantment> exclusiveWith() { return this.exclusiveWith; }

    /** 서버로 넘길 정의. 설정이 빠졌으면 IllegalStateException — 검사 순서도 Paper build() 와 같다(supportedItems, weight, maxLevel, 비용, anvilCost, activeSlots, description). */
    public EnchantmentDefinition toDefinition() {
        final List<String> supported = idSet(Checks.asConfigured(this.supportedItems, "supportedItems"));
        final List<String> primary = this.primaryItems == null ? null : idSet(this.primaryItems);
        final int weight = this.weight();
        final int maxLevel = this.maxLevel();
        final EnchantmentCost min = Checks.asConfigured(this.minimumCost, "minimumCost");
        final EnchantmentCost max = Checks.asConfigured(this.maximumCost, "maximumCost");
        final int anvil = this.anvilCost();
        final List<String> slots = new ArrayList<>();
        for (final EquipmentSlotGroup g : Checks.asConfigured(this.activeSlots, "activeSlots")) slots.add(g.toString());
        final Component description = Checks.asConfigured(this.description, "description");
        return new EnchantmentDefinition(AdventureBridge.text(description), supported, primary, idSet(this.exclusiveWith), weight, maxLevel,
                new EnchantmentDefinition.Cost(min.baseCost(), min.additionalPerLevelCost()),
                new EnchantmentDefinition.Cost(max.baseCost(), max.additionalPerLevelCost()), anvil, slots);
    }

    /** Paper PaperBuilder: 같은 상태에 설정 메서드를 더한다. */
    public static final class PaperBuilder extends PaperEnchantmentRegistryEntry implements EnchantmentRegistryEntry.Builder {

        public PaperBuilder() {
        }

        public PaperBuilder(final EnchantmentDefinition def) {
            super(def);
        }

        @Override
        public Builder description(final Component description) {
            this.description = Checks.asArgument(description, "description");
            return this;
        }

        @Override
        public Builder supportedItems(final RegistryKeySet<ItemType> supportedItems) {
            this.supportedItems = Checks.asArgument(supportedItems, "supportedItems");
            return this;
        }

        @Override
        public Builder primaryItems(final RegistryKeySet<ItemType> primaryItems) {
            this.primaryItems = primaryItems;
            return this;
        }

        @Override
        public Builder weight(final int weight) {
            this.weight = OptionalInt.of(Checks.asArgumentRange(weight, "weight", 1, 1024));
            return this;
        }

        @Override
        public Builder maxLevel(final int maxLevel) {
            this.maxLevel = OptionalInt.of(Checks.asArgumentRange(maxLevel, "maxLevel", 1, 255));
            return this;
        }

        @Override
        public Builder minimumCost(final EnchantmentCost minimumCost) {
            this.minimumCost = Checks.asArgument(minimumCost, "minimumCost");
            return this;
        }

        @Override
        public Builder maximumCost(final EnchantmentCost maximumCost) {
            this.maximumCost = Checks.asArgument(maximumCost, "maximumCost");
            return this;
        }

        @Override
        public Builder anvilCost(final int anvilCost) {
            Preconditions.checkArgument(anvilCost >= 0, "anvilCost must be non-negative");
            this.anvilCost = OptionalInt.of(Checks.asArgumentMin(anvilCost, "anvilCost", 0));
            return this;
        }

        @Override
        public Builder activeSlots(final Iterable<EquipmentSlotGroup> activeSlots) {
            this.activeSlots = com.google.common.collect.Lists.newArrayList(Checks.asArgument(activeSlots, "activeSlots"));
            return this;
        }

        @Override
        public Builder exclusiveWith(final RegistryKeySet<Enchantment> exclusiveWith) {
            this.exclusiveWith = Checks.asArgument(exclusiveWith, "exclusiveWith");
            return this;
        }
    }
}
