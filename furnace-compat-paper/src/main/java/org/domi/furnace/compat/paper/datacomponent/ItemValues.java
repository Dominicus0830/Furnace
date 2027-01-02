// io.papermc.paper.datacomponent.item 값 객체와 빌더. 기본값·검사는 Paper 1.21.8 의 Craft 쪽 구현과 같다.
package org.domi.furnace.compat.paper.datacomponent;

import static org.domi.furnace.compat.paper.datacomponent.Checks.add;
import static org.domi.furnace.compat.paper.datacomponent.Checks.check;
import static org.domi.furnace.compat.paper.datacomponent.Checks.copy;
import static org.domi.furnace.compat.paper.datacomponent.Checks.present;
import static org.domi.furnace.compat.paper.datacomponent.Checks.stacks;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import io.papermc.paper.block.BlockPredicate;
import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.datacomponent.item.*;
import io.papermc.paper.datacomponent.item.attribute.AttributeModifierDisplay;
import io.papermc.paper.datacomponent.item.blocksattacks.DamageReduction;
import io.papermc.paper.datacomponent.item.blocksattacks.ItemDamageFunction;
import io.papermc.paper.datacomponent.item.consumable.ConsumeEffect;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import io.papermc.paper.potion.SuspiciousEffectEntry;
import io.papermc.paper.registry.set.RegistryKeySet;
import io.papermc.paper.registry.tag.TagKey;
import io.papermc.paper.text.Filtered;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.util.TriState;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.JukeboxSong;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.BlockType;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.data.BlockData;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ItemType;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.map.MapCursor;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionType;

final class ItemValues {

    private ItemValues() {}

    // ------------------------------------------------------------------ 툴팁·단순 값

    record CustomModelDataImpl(List<Float> floats, List<Boolean> flags, List<String> strings, List<Color> colors) implements CustomModelData {
        CustomModelDataImpl {
            floats = List.copyOf(floats);
            flags = List.copyOf(flags);
            strings = List.copyOf(strings);
            colors = List.copyOf(colors);
        }
    }

    static final class CustomModelDataBuilder implements CustomModelData.Builder {
        private final List<Float> floats = new ArrayList<>();
        private final List<Boolean> flags = new ArrayList<>();
        private final List<String> strings = new ArrayList<>();
        private final List<Color> colors = new ArrayList<>();

        @Override
        public CustomModelData.Builder addFloat(float num) { floats.add(num); return this; }

        @Override
        public CustomModelData.Builder addFloats(List<Float> nums) { floats.addAll(nums); return this; }

        @Override
        public CustomModelData.Builder addFlag(boolean flag) { flags.add(flag); return this; }

        @Override
        public CustomModelData.Builder addFlags(List<Boolean> values) { flags.addAll(values); return this; }

        @Override
        public CustomModelData.Builder addString(String string) { strings.add(string); return this; }

        @Override
        public CustomModelData.Builder addStrings(List<String> values) { strings.addAll(values); return this; }

        @Override
        public CustomModelData.Builder addColor(Color color) { colors.add(Color.fromRGB(color.asRGB())); return this; }

        @Override
        public CustomModelData.Builder addColors(List<Color> values) { values.forEach(this::addColor); return this; }

        @Override
        public CustomModelData build() { return new CustomModelDataImpl(floats, flags, strings, colors); }
    }

    record EnchantableImpl(int value) implements Enchantable {}

    record MapIdImpl(int id) implements MapId {}

    record OminousImpl(int amplifier) implements OminousBottleAmplifier {}

    record MapItemColorImpl(Color color) implements MapItemColor {}

    static final class MapItemColorBuilder implements MapItemColor.Builder {
        /** 바닐라 MapItemColor.DEFAULT. */
        private Color color = Color.fromRGB(4603950);

        @Override
        public MapItemColor.Builder color(Color value) { color = value; return this; }

        @Override
        public MapItemColor build() { return new MapItemColorImpl(color); }
    }

    record DyedItemColorImpl(Color color) implements DyedItemColor {}

    static final class DyedItemColorBuilder implements DyedItemColor.Builder {
        private Color color = Color.WHITE;

        @Override
        public DyedItemColor.Builder color(Color value) { color = value; return this; }

        @Override
        public DyedItemColor build() { return new DyedItemColorImpl(color); }
    }

    // ------------------------------------------------------------------ 글

    record ItemLoreImpl(List<Component> lines) implements ItemLore {
        /** 바닐라 ItemLore 의 기본 글꼴(짙은 보라 기울임)을 줄에 없는 값에만 입힌다. */
        @Override
        public List<Component> styledLines() {
            Style base = Style.style(NamedTextColor.DARK_PURPLE, TextDecoration.ITALIC);
            List<Component> out = new ArrayList<>(lines.size());
            for (Component line : lines) out.add(line.applyFallbackStyle(base));
            return Collections.unmodifiableList(out);
        }
    }

    static final class ItemLoreBuilder implements ItemLore.Builder {
        private final List<Component> lines = new ArrayList<>();

        @Override
        public ItemLore.Builder lines(List<? extends ComponentLike> values) {
            check(values.size() <= 256, "Cannot have more than %s lines, had %s", 256, values.size());
            lines.clear();
            for (ComponentLike c : values) lines.add(c.asComponent());
            return this;
        }

        @Override
        public ItemLore.Builder addLine(ComponentLike line) {
            add(lines, line.asComponent(), 256, "Cannot have more than %s lines, had %s");
            return this;
        }

        @Override
        public ItemLore.Builder addLines(List<? extends ComponentLike> values) {
            for (ComponentLike c : values) addLine(c);
            return this;
        }

        @Override
        public ItemLore build() { return new ItemLoreImpl(copy(lines)); }
    }

    record WritableImpl(List<Filtered<String>> pages) implements WritableBookContent {}

    static final class WritableBuilder implements WritableBookContent.Builder {
        private final List<Filtered<String>> pages = new ArrayList<>();

        private static void length(String page) {
            check(page.length() <= 1024, "Cannot have page length more than %s, had %s", 1024, page.length());
        }

        @Override
        public WritableBookContent.Builder addPage(String page) { return addFilteredPage(Filtered.of(page, null)); }

        @Override
        public WritableBookContent.Builder addPages(List<String> values) {
            for (String p : values) addPage(p);
            return this;
        }

        @Override
        public WritableBookContent.Builder addFilteredPage(Filtered<String> page) {
            length(page.raw());
            if (page.filtered() != null) length(page.filtered());
            add(pages, page, 100, "Cannot have more than %s pages, had %s");
            return this;
        }

        @Override
        public WritableBookContent.Builder addFilteredPages(List<Filtered<String>> values) {
            for (Filtered<String> p : values) addFilteredPage(p);
            return this;
        }

        @Override
        public WritableBookContent build() { return new WritableImpl(copy(pages)); }
    }

    record WrittenImpl(Filtered<String> title, String author, int generation, List<Filtered<Component>> pages, boolean resolved) implements WrittenBookContent {}

    static final class WrittenBuilder implements WrittenBookContent.Builder {
        private final List<Filtered<Component>> pages = new ArrayList<>();
        private Filtered<String> title;
        private String author;
        private int generation;
        private boolean resolved;

        WrittenBuilder(Filtered<String> title, String author) {
            filteredTitle(title);
            this.author = author;
        }

        private static void titleLength(String t) {
            check(t.length() <= 32, "Title cannot be longer than %s, was %s", 32, t.length());
        }

        private static Component page(ComponentLike like) {
            Component c = like.asComponent();
            int length = GsonComponentSerializer.gson().serialize(c).length();
            check(length <= 32767, "Cannot have page length more than %s, had %s", 32767, length);
            return c;
        }

        @Override
        public WrittenBookContent.Builder title(String value) { return filteredTitle(Filtered.of(value, null)); }

        @Override
        public WrittenBookContent.Builder filteredTitle(Filtered<String> value) {
            titleLength(value.raw());
            if (value.filtered() != null) titleLength(value.filtered());
            title = value;
            return this;
        }

        @Override
        public WrittenBookContent.Builder author(String value) { author = value; return this; }

        @Override
        public WrittenBookContent.Builder generation(int value) {
            check(value >= 0 && value <= 3, "generation must be between %s and %s, was %s", 0, 3, value);
            generation = value;
            return this;
        }

        @Override
        public WrittenBookContent.Builder resolved(boolean value) { resolved = value; return this; }

        @Override
        public WrittenBookContent.Builder addPage(ComponentLike value) {
            pages.add(Filtered.of(page(value), null));
            return this;
        }

        @Override
        public WrittenBookContent.Builder addPages(List<? extends ComponentLike> values) {
            for (ComponentLike p : values) addPage(p);
            return this;
        }

        @Override
        public WrittenBookContent.Builder addFilteredPage(Filtered<? extends ComponentLike> value) {
            pages.add(Filtered.of(page(value.raw()), value.filtered() == null ? null : page(value.filtered())));
            return this;
        }

        @Override
        public WrittenBookContent.Builder addFilteredPages(List<Filtered<? extends ComponentLike>> values) {
            for (Filtered<? extends ComponentLike> p : values) addFilteredPage(p);
            return this;
        }

        @Override
        public WrittenBookContent build() { return new WrittenImpl(title, author, generation, copy(pages), resolved); }
    }

    // ------------------------------------------------------------------ 마법·속성·모험

    record EnchantmentsImpl(Map<Enchantment, Integer> enchantments) implements ItemEnchantments {}

    static final class EnchantmentsBuilder implements ItemEnchantments.Builder {
        private final Map<Enchantment, Integer> map = new LinkedHashMap<>();

        @Override
        public ItemEnchantments.Builder add(Enchantment enchantment, int level) {
            check(level >= 1 && level <= 255, "level must be between %s and %s, was %s", 1, 255, level);
            map.put(enchantment, level);
            return this;
        }

        @Override
        public ItemEnchantments.Builder addAll(Map<Enchantment, Integer> values) {
            values.forEach(this::add);
            return this;
        }

        @Override
        public ItemEnchantments build() { return new EnchantmentsImpl(Collections.unmodifiableMap(new LinkedHashMap<>(map))); }
    }

    record DefaultDisplay() implements AttributeModifierDisplay.Default {}

    record HiddenDisplay() implements AttributeModifierDisplay.Hidden {}

    record OverrideDisplay(Component text) implements AttributeModifierDisplay.OverrideText {}

    record AttributeEntry(Attribute attribute, AttributeModifier modifier, AttributeModifierDisplay display) implements ItemAttributeModifiers.Entry {}

    record AttributesImpl(List<ItemAttributeModifiers.Entry> modifiers) implements ItemAttributeModifiers {}

    static final class AttributesBuilder implements ItemAttributeModifiers.Builder {
        private final List<ItemAttributeModifiers.Entry> entries = new ArrayList<>();

        @Override
        public ItemAttributeModifiers.Builder addModifier(Attribute attribute, AttributeModifier modifier, EquipmentSlotGroup slot,
                AttributeModifierDisplay display) {
            for (var e : entries) {
                check(!(e.attribute().equals(attribute) && e.modifier().getKey().equals(modifier.getKey())),
                        "Cannot add 2 modifiers with identical keys on the same attribute (modifier %s for attribute %s)", modifier.getKey(), attribute.getKey());
            }
            entries.add(new AttributeEntry(attribute, new AttributeModifier(modifier.getKey(), modifier.getAmount(), modifier.getOperation(), slot), display));
            return this;
        }

        @Override
        public ItemAttributeModifiers build() { return new AttributesImpl(copy(entries)); }
    }

    record AdventureImpl(List<BlockPredicate> predicates) implements ItemAdventurePredicate {}

    static final class AdventureBuilder implements ItemAdventurePredicate.Builder {
        private final List<BlockPredicate> predicates = new ArrayList<>();

        @Override
        public ItemAdventurePredicate.Builder addPredicate(BlockPredicate predicate) { predicates.add(predicate); return this; }

        @Override
        public ItemAdventurePredicate.Builder addPredicates(List<BlockPredicate> values) { predicates.addAll(values); return this; }

        @Override
        public ItemAdventurePredicate build() { return new AdventureImpl(copy(predicates)); }
    }

    // ------------------------------------------------------------------ 무기·막기·툴팁

    record WeaponImpl(int itemDamagePerAttack, float disableBlockingForSeconds) implements Weapon {}

    static final class WeaponBuilder implements Weapon.Builder {
        private int damage = 1;
        private float seconds;

        @Override
        public Weapon.Builder itemDamagePerAttack(int value) {
            check(value >= 0, "damage must be non-negative, was %s", value);
            damage = value;
            return this;
        }

        @Override
        public Weapon.Builder disableBlockingForSeconds(float value) {
            check(value >= 0, "seconds must be non-negative, was %s", value);
            seconds = value;
            return this;
        }

        @Override
        public Weapon build() { return new WeaponImpl(damage, seconds); }
    }

    record TooltipImpl(boolean hideTooltip, Set<DataComponentType> hiddenComponents) implements TooltipDisplay {}

    static final class TooltipBuilder implements TooltipDisplay.Builder {
        private final Set<DataComponentType> hidden = new LinkedHashSet<>();
        private boolean hide;

        @Override
        public TooltipDisplay.Builder hideTooltip(boolean value) { hide = value; return this; }

        @Override
        public TooltipDisplay.Builder addHiddenComponents(DataComponentType... values) {
            Collections.addAll(hidden, values);
            return this;
        }

        @Override
        public TooltipDisplay.Builder hiddenComponents(Set<DataComponentType> values) {
            hidden.clear();
            hidden.addAll(values);
            return this;
        }

        @Override
        public TooltipDisplay build() { return new TooltipImpl(hide, Collections.unmodifiableSet(new LinkedHashSet<>(hidden))); }
    }

    record DamageReductionImpl(RegistryKeySet<DamageType> type, float horizontalBlockingAngle, float base, float factor) implements DamageReduction {}

    static final class DamageReductionBuilder implements DamageReduction.Builder {
        private RegistryKeySet<DamageType> type;
        private float angle = 90f;
        private float base;
        private float factor;

        @Override
        public DamageReduction.Builder type(RegistryKeySet<DamageType> value) { type = value; return this; }

        @Override
        public DamageReduction.Builder horizontalBlockingAngle(float value) {
            check(value > 0, "horizontalBlockingAngle must be positive, was %s", value);
            angle = value;
            return this;
        }

        @Override
        public DamageReduction.Builder base(float value) { base = value; return this; }

        @Override
        public DamageReduction.Builder factor(float value) { factor = value; return this; }

        @Override
        public DamageReduction build() { return new DamageReductionImpl(type, angle, base, factor); }
    }

    record ItemDamageImpl(float threshold, float base, float factor) implements ItemDamageFunction {
        /** 바닐라 BlocksAttacks.ItemDamageFunction.apply. */
        @Override
        public int damageToApply(float damage) { return damage < threshold ? 0 : (int) Math.floor(base + factor * damage); }
    }

    static final class ItemDamageBuilder implements ItemDamageFunction.Builder {
        private float threshold;
        private float base;
        private float factor;

        @Override
        public ItemDamageFunction.Builder threshold(float value) {
            check(value >= 0, "threshold must be non-negative, was %s", value);
            threshold = value;
            return this;
        }

        @Override
        public ItemDamageFunction.Builder base(float value) { base = value; return this; }

        @Override
        public ItemDamageFunction.Builder factor(float value) { factor = value; return this; }

        @Override
        public ItemDamageFunction build() { return new ItemDamageImpl(threshold, base, factor); }
    }

    record BlocksAttacksImpl(float blockDelaySeconds, float disableCooldownScale, List<DamageReduction> damageReductions, ItemDamageFunction itemDamage,
            TagKey<DamageType> bypassedBy, Key blockSound, Key disableSound) implements BlocksAttacks {}

    static final class BlocksAttacksBuilder implements BlocksAttacks.Builder {
        private final List<DamageReduction> reductions = new ArrayList<>();
        private ItemDamageFunction itemDamage = new ItemDamageImpl(1f, 0f, 1f);
        private float delay;
        private float scale = 1f;
        private TagKey<DamageType> bypassedBy;
        private Key blockSound;
        private Key disableSound;

        @Override
        public BlocksAttacks.Builder blockDelaySeconds(float value) {
            check(value >= 0, "delay must be non-negative, was %s", value);
            delay = value;
            return this;
        }

        @Override
        public BlocksAttacks.Builder disableCooldownScale(float value) {
            check(value >= 0, "scale must be non-negative, was %s", value);
            scale = value;
            return this;
        }

        @Override
        public BlocksAttacks.Builder addDamageReduction(DamageReduction value) { reductions.add(value); return this; }

        @Override
        public BlocksAttacks.Builder damageReductions(List<DamageReduction> values) {
            reductions.clear();
            reductions.addAll(values);
            return this;
        }

        @Override
        public BlocksAttacks.Builder itemDamage(ItemDamageFunction value) { itemDamage = value; return this; }

        @Override
        public BlocksAttacks.Builder bypassedBy(TagKey<DamageType> value) { bypassedBy = value; return this; }

        @Override
        public BlocksAttacks.Builder blockSound(Key value) { blockSound = value; return this; }

        @Override
        public BlocksAttacks.Builder disableSound(Key value) { disableSound = value; return this; }

        @Override
        public BlocksAttacks build() { return new BlocksAttacksImpl(delay, scale, copy(reductions), itemDamage, bypassedBy, blockSound, disableSound); }
    }

    // ------------------------------------------------------------------ 먹기·도구·장비

    record FoodImpl(int nutrition, float saturation, boolean canAlwaysEat) implements FoodProperties {
        @Override
        public FoodProperties.Builder toBuilder() {
            return new FoodBuilder().nutrition(nutrition).saturation(saturation).canAlwaysEat(canAlwaysEat);
        }
    }

    static final class FoodBuilder implements FoodProperties.Builder {
        private int nutrition;
        private float saturation;
        private boolean always;

        @Override
        public FoodProperties.Builder canAlwaysEat(boolean value) { always = value; return this; }

        @Override
        public FoodProperties.Builder saturation(float value) { saturation = value; return this; }

        @Override
        public FoodProperties.Builder nutrition(int value) {
            check(value >= 0, "nutrition must be non-negative, was %s", value);
            nutrition = value;
            return this;
        }

        @Override
        public FoodProperties build() { return new FoodImpl(nutrition, saturation, always); }
    }

    record ConsumableImpl(float consumeSeconds, ItemUseAnimation animation, Key sound, boolean hasConsumeParticles,
            List<ConsumeEffect> consumeEffects) implements Consumable {
        @Override
        public Consumable.Builder toBuilder() {
            return new ConsumableBuilder().consumeSeconds(consumeSeconds).animation(animation).sound(sound)
                    .hasConsumeParticles(hasConsumeParticles).addEffects(consumeEffects);
        }
    }

    static final class ConsumableBuilder implements Consumable.Builder {
        private float seconds = 1.6f;
        private ItemUseAnimation animation = ItemUseAnimation.EAT;
        private Key sound = Key.key("minecraft:entity.generic.eat");
        private boolean particles = true;
        private final List<ConsumeEffect> effects = new ArrayList<>();

        @Override
        public Consumable.Builder consumeSeconds(float value) {
            check(value >= 0, "consumeSeconds must be non-negative, was %s", value);
            seconds = value;
            return this;
        }

        @Override
        public Consumable.Builder animation(ItemUseAnimation value) { animation = value; return this; }

        @Override
        public Consumable.Builder sound(Key value) { sound = value; return this; }

        @Override
        public Consumable.Builder hasConsumeParticles(boolean value) { particles = value; return this; }

        @Override
        public Consumable.Builder effects(List<ConsumeEffect> values) {
            effects.clear();
            effects.addAll(values);
            return this;
        }

        @Override
        public Consumable.Builder addEffect(ConsumeEffect value) { effects.add(value); return this; }

        @Override
        public Consumable.Builder addEffects(List<ConsumeEffect> values) { effects.addAll(values); return this; }

        @Override
        public Consumable build() { return new ConsumableImpl(seconds, animation, sound, particles, copy(effects)); }
    }

    record DeathProtectionImpl(List<ConsumeEffect> deathEffects) implements DeathProtection {}

    static final class DeathProtectionBuilder implements DeathProtection.Builder {
        private final List<ConsumeEffect> effects = new ArrayList<>();

        @Override
        public DeathProtection.Builder addEffect(ConsumeEffect value) { effects.add(value); return this; }

        @Override
        public DeathProtection.Builder addEffects(List<ConsumeEffect> values) { effects.addAll(values); return this; }

        @Override
        public DeathProtection build() { return new DeathProtectionImpl(copy(effects)); }
    }

    record UseRemainderImpl(ItemStack remainder) implements UseRemainder {
        @Override
        public ItemStack transformInto() { return remainder.clone(); }
    }

    record UseCooldownImpl(float seconds, Key cooldownGroup) implements UseCooldown {}

    static final class UseCooldownBuilder implements UseCooldown.Builder {
        private final float seconds;
        private Key group;

        UseCooldownBuilder(float seconds) {
            check(seconds > 0, "seconds must be positive, was %s", seconds);
            this.seconds = seconds;
        }

        @Override
        public UseCooldown.Builder cooldownGroup(Key value) { group = value; return this; }

        @Override
        public UseCooldown build() { return new UseCooldownImpl(seconds, group); }
    }

    record DamageResistantImpl(TagKey<DamageType> types) implements DamageResistant {}

    record RuleImpl(RegistryKeySet<BlockType> blocks, Float speed, TriState correctForDrops) implements Tool.Rule {
        RuleImpl {
            check(speed == null || speed > 0, "speed must be positive");
        }
    }

    record ToolImpl(float defaultMiningSpeed, int damagePerBlock, List<Tool.Rule> rules, boolean canDestroyBlocksInCreative) implements Tool {}

    static final class ToolBuilder implements Tool.Builder {
        private final List<Tool.Rule> rules = new ArrayList<>();
        private int damage = 1;
        private float speed = 1.0f;
        private boolean creative = true;

        @Override
        public Tool.Builder canDestroyBlocksInCreative(boolean value) { creative = value; return this; }

        @Override
        public Tool.Builder damagePerBlock(int value) {
            check(value >= 0, "damage must be non-negative, was %s", value);
            damage = value;
            return this;
        }

        @Override
        public Tool.Builder defaultMiningSpeed(float value) { speed = value; return this; }

        @Override
        public Tool.Builder addRule(Tool.Rule rule) { rules.add(rule); return this; }

        @Override
        public Tool.Builder addRules(Collection<Tool.Rule> values) { rules.addAll(values); return this; }

        @Override
        public Tool build() { return new ToolImpl(speed, damage, copy(rules), creative); }
    }

    record EquippableImpl(EquipmentSlot slot, Key equipSound, Key assetId, Key cameraOverlay, RegistryKeySet<EntityType> allowedEntities,
            boolean dispensable, boolean swappable, boolean damageOnHurt, boolean equipOnInteract, boolean canBeSheared, Key shearSound) implements Equippable {
        @Override
        public Equippable.Builder toBuilder() {
            return new EquippableBuilder(slot).equipSound(equipSound).assetId(assetId).cameraOverlay(cameraOverlay).allowedEntities(allowedEntities)
                    .dispensable(dispensable).swappable(swappable).damageOnHurt(damageOnHurt)
                    .equipOnInteract(equipOnInteract).canBeSheared(canBeSheared).shearSound(shearSound);
        }
    }

    static final class EquippableBuilder implements Equippable.Builder {
        private final EquipmentSlot slot;
        private Key sound = Key.key("minecraft:item.armor.equip_generic");
        private Key assetId;
        private Key overlay;
        private RegistryKeySet<EntityType> allowed;
        private boolean dispensable = true;
        private boolean swappable = true;
        private boolean damageOnHurt = true;
        private boolean equipOnInteract;
        private boolean canBeSheared;
        private Key shearSound = Key.key("minecraft:item.shears.snip");

        @Override
        public Equippable.Builder equipOnInteract(boolean value) { equipOnInteract = value; return this; }

        @Override
        public Equippable.Builder canBeSheared(boolean value) { canBeSheared = value; return this; }

        @Override
        public Equippable.Builder shearSound(Key value) { shearSound = value; return this; }

        EquippableBuilder(EquipmentSlot slot) { this.slot = slot; }

        @Override
        public Equippable.Builder equipSound(Key value) { sound = value; return this; }

        @Override
        public Equippable.Builder assetId(Key value) { assetId = value; return this; }

        @Override
        public Equippable.Builder cameraOverlay(Key value) { overlay = value; return this; }

        @Override
        public Equippable.Builder allowedEntities(RegistryKeySet<EntityType> value) { allowed = value; return this; }

        @Override
        public Equippable.Builder dispensable(boolean value) { dispensable = value; return this; }

        @Override
        public Equippable.Builder swappable(boolean value) { swappable = value; return this; }

        @Override
        public Equippable.Builder damageOnHurt(boolean value) { damageOnHurt = value; return this; }

        @Override
        public Equippable build() { return new EquippableImpl(slot, sound, assetId, overlay, allowed, dispensable, swappable, damageOnHurt, equipOnInteract, canBeSheared, shearSound); }
    }

    record RepairableImpl(RegistryKeySet<ItemType> types) implements Repairable {}

    // ------------------------------------------------------------------ 지도·위치·폭죽

    record DecorationImpl(MapCursor.Type type, double x, double z, float rotation) implements MapDecorations.DecorationEntry {}

    record MapDecorationsImpl(Map<String, MapDecorations.DecorationEntry> decorations) implements MapDecorations {
        @Override
        public MapDecorations.DecorationEntry decoration(String id) { return decorations.get(id); }
    }

    static final class MapDecorationsBuilder implements MapDecorations.Builder {
        private final Map<String, MapDecorations.DecorationEntry> map = new LinkedHashMap<>();

        @Override
        public MapDecorations.Builder put(String id, MapDecorations.DecorationEntry entry) { map.put(id, entry); return this; }

        @Override
        public MapDecorations.Builder putAll(Map<String, MapDecorations.DecorationEntry> values) { map.putAll(values); return this; }

        @Override
        public MapDecorations build() { return new MapDecorationsImpl(Collections.unmodifiableMap(new LinkedHashMap<>(map))); }
    }

    record LodestoneImpl(Location location, boolean tracked) implements LodestoneTracker {
        LodestoneImpl {
            if (location != null) location = location.clone();
        }

        @Override
        public Location location() { return location == null ? null : location.clone(); }
    }

    static final class LodestoneBuilder implements LodestoneTracker.Builder {
        private Location location;
        private boolean tracked = true;

        @Override
        public LodestoneTracker.Builder location(Location value) { location = value; return this; }

        @Override
        public LodestoneTracker.Builder tracked(boolean value) { tracked = value; return this; }

        @Override
        public LodestoneTracker build() { return new LodestoneImpl(location, tracked); }
    }

    record FireworksImpl(List<FireworkEffect> effects, int flightDuration) implements Fireworks {}

    static final class FireworksBuilder implements Fireworks.Builder {
        private final List<FireworkEffect> effects = new ArrayList<>();
        private int duration;

        @Override
        public Fireworks.Builder flightDuration(int value) {
            check(value >= 0 && value <= 255, "duration must be an unsigned byte ([%s, %s]), was %s", 0, 255, value);
            duration = value;
            return this;
        }

        @Override
        public Fireworks.Builder addEffect(FireworkEffect effect) {
            add(effects, effect, 256, "Cannot have more than %s effects, had %s");
            return this;
        }

        @Override
        public Fireworks.Builder addEffects(List<FireworkEffect> values) {
            for (FireworkEffect e : values) addEffect(e);
            return this;
        }

        @Override
        public Fireworks build() { return new FireworksImpl(copy(effects), duration); }
    }

    // ------------------------------------------------------------------ 물약·스튜·프로필

    record PotionImpl(PotionType potion, Color customColor, List<PotionEffect> customEffects, String customName) implements PotionContents {
        @Override
        public List<PotionEffect> allEffects() {
            List<PotionEffect> out = new ArrayList<>(potion == null ? List.of() : potion.getPotionEffects());
            out.addAll(customEffects);
            return Collections.unmodifiableList(out);
        }

        /** 바닐라 PotionContents#getColor: 지정 색, 없으면 보이는 효과 색의 (증폭+1) 가중 평균, 그것도 없으면 물 색. */
        @Override
        public Color computeEffectiveColor() {
            if (customColor != null) return customColor;
            int r = 0, g = 0, b = 0, total = 0;
            for (PotionEffect e : allEffects()) {
                if (!e.hasParticles()) continue;
                Color c = e.getType().getColor();
                int weight = e.getAmplifier() + 1;
                r += weight * c.getRed();
                g += weight * c.getGreen();
                b += weight * c.getBlue();
                total += weight;
            }
            return total == 0 ? Color.fromRGB(0x385DC6) : Color.fromRGB(r / total, g / total, b / total);
        }
    }

    static final class PotionBuilder implements PotionContents.Builder {
        private final List<PotionEffect> effects = new ArrayList<>();
        private PotionType potion;
        private Color color;
        private String name;

        @Override
        public PotionContents.Builder potion(PotionType value) { potion = value; return this; }

        @Override
        public PotionContents.Builder customColor(Color value) { color = value; return this; }

        @Override
        public PotionContents.Builder customName(String value) {
            check(value == null || value.length() <= 32767, "Custom name is longer than %s characters", 32767);
            name = value;
            return this;
        }

        @Override
        public PotionContents.Builder addCustomEffect(PotionEffect effect) { effects.add(effect); return this; }

        @Override
        public PotionContents.Builder addCustomEffects(List<PotionEffect> values) { effects.addAll(values); return this; }

        @Override
        public PotionContents build() { return new PotionImpl(potion, color, copy(effects), name); }
    }

    record StewImpl(List<SuspiciousEffectEntry> effects) implements SuspiciousStewEffects {}

    static final class StewBuilder implements SuspiciousStewEffects.Builder {
        private final List<SuspiciousEffectEntry> effects = new ArrayList<>();

        @Override
        public SuspiciousStewEffects.Builder add(SuspiciousEffectEntry entry) { effects.add(entry); return this; }

        @Override
        public SuspiciousStewEffects.Builder addAll(Collection<SuspiciousEffectEntry> values) { effects.addAll(values); return this; }

        @Override
        public SuspiciousStewEffects build() { return new StewImpl(copy(effects)); }
    }

    record ProfileImpl(UUID uuid, String name, List<ProfileProperty> list) implements ResolvableProfile {
        @Override
        public Collection<ProfileProperty> properties() { return list; }

        /** 이름·UUID 로 빠진 값(스킨 등)을 채운 프로필. */
        @Override
        public CompletableFuture<PlayerProfile> resolve() {
            var profile = new com.destroystokyo.paper.profile.CraftPlayerProfile(new org.domi.furnace.compat.paper.ProfileValue(uuid, name, list));
            return profile.update();
        }
    }

    static final class ProfileBuilder implements ResolvableProfile.Builder {
        private final List<ProfileProperty> properties = new ArrayList<>();
        private UUID uuid;
        private String name;

        @Override
        public ResolvableProfile.Builder name(String value) {
            if (value != null) {
                check(value.length() <= 16, "name cannot be more than 16 characters, was %s", value.length());
                check(value.chars().allMatch(c -> c > 32 && c < 127), "name cannot include invalid characters, was %s", value);
            }
            name = value;
            return this;
        }

        @Override
        public ResolvableProfile.Builder uuid(UUID value) { uuid = value; return this; }

        @Override
        public ResolvableProfile.Builder addProperty(ProfileProperty property) {
            add(properties, property, 16, "Cannot have more than %s properties, was %s");
            return this;
        }

        @Override
        public ResolvableProfile.Builder addProperties(Collection<ProfileProperty> values) {
            for (ProfileProperty p : values) addProperty(p);
            return this;
        }

        @Override
        public ResolvableProfile build() { return new ProfileImpl(uuid, name, copy(properties)); }
    }

    // ------------------------------------------------------------------ 장식·담긴 것

    record TrimImpl(ArmorTrim armorTrim) implements ItemArmorTrim {}

    static final class TrimBuilder implements ItemArmorTrim.Builder {
        private ArmorTrim trim;

        TrimBuilder(ArmorTrim trim) { this.trim = trim; }

        @Override
        public ItemArmorTrim.Builder armorTrim(ArmorTrim value) { trim = value; return this; }

        @Override
        public ItemArmorTrim build() { return new TrimImpl(trim); }
    }

    record JukeboxImpl(JukeboxSong jukeboxSong) implements JukeboxPlayable {}

    static final class JukeboxBuilder implements JukeboxPlayable.Builder {
        private JukeboxSong song;

        JukeboxBuilder(JukeboxSong song) { this.song = song; }

        @Override
        public JukeboxPlayable.Builder jukeboxSong(JukeboxSong value) { song = value; return this; }

        @Override
        public JukeboxPlayable build() { return new JukeboxImpl(song); }
    }

    record BannerImpl(List<Pattern> patterns) implements BannerPatternLayers {}

    static final class BannerBuilder implements BannerPatternLayers.Builder {
        private final List<Pattern> patterns = new ArrayList<>();

        @Override
        public BannerPatternLayers.Builder add(Pattern pattern) { patterns.add(pattern); return this; }

        @Override
        public BannerPatternLayers.Builder addAll(List<Pattern> values) { patterns.addAll(values); return this; }

        @Override
        public BannerPatternLayers build() { return new BannerImpl(copy(patterns)); }
    }

    record PotImpl(ItemType back, ItemType left, ItemType right, ItemType front) implements PotDecorations {}

    static final class PotBuilder implements PotDecorations.Builder {
        private ItemType back, left, right, front;

        @Override
        public PotDecorations.Builder back(ItemType value) { back = value; return this; }

        @Override
        public PotDecorations.Builder left(ItemType value) { left = value; return this; }

        @Override
        public PotDecorations.Builder right(ItemType value) { right = value; return this; }

        @Override
        public PotDecorations.Builder front(ItemType value) { front = value; return this; }

        @Override
        public PotDecorations build() { return new PotImpl(back, left, right, front); }
    }

    record ChargedImpl(List<ItemStack> list) implements ChargedProjectiles {
        @Override
        public List<ItemStack> projectiles() { return stacks(list); }
    }

    static final class ChargedBuilder implements ChargedProjectiles.Builder {
        private final List<ItemStack> items = new ArrayList<>();

        @Override
        public ChargedProjectiles.Builder add(ItemStack stack) { items.add(present(stack)); return this; }

        @Override
        public ChargedProjectiles.Builder addAll(List<ItemStack> values) {
            for (ItemStack s : values) add(s);
            return this;
        }

        @Override
        public ChargedProjectiles build() { return new ChargedImpl(copy(items)); }
    }

    record BundleImpl(List<ItemStack> list) implements BundleContents {
        @Override
        public List<ItemStack> contents() { return stacks(list); }
    }

    static final class BundleBuilder implements BundleContents.Builder {
        private final List<ItemStack> items = new ArrayList<>();

        @Override
        public BundleContents.Builder add(ItemStack stack) { items.add(present(stack)); return this; }

        @Override
        public BundleContents.Builder addAll(List<ItemStack> values) {
            for (ItemStack s : values) add(s);
            return this;
        }

        @Override
        public BundleContents build() { return new BundleImpl(copy(items)); }
    }

    record ContainerImpl(List<ItemStack> list) implements ItemContainerContents {
        @Override
        public List<ItemStack> contents() { return stacks(list); }
    }

    static final class ContainerBuilder implements ItemContainerContents.Builder {
        private final List<ItemStack> items = new ArrayList<>();

        @Override
        public ItemContainerContents.Builder add(ItemStack stack) {
            check(stack != null, "Item cannot be null");
            Checks.add(items, stack.clone(), 256, "Cannot have more than %s items, had %s");
            return this;
        }

        @Override
        public ItemContainerContents.Builder addAll(List<ItemStack> values) {
            for (ItemStack s : values) {
                check(s != null, "Cannot pass null itemstacks!");
                add(s);
            }
            return this;
        }

        @Override
        public ItemContainerContents build() { return new ContainerImpl(copy(items)); }
    }

    record LootImpl(Key lootTable, long seed) implements SeededContainerLoot {}

    static final class LootBuilder implements SeededContainerLoot.Builder {
        private Key table;
        private long seed;

        LootBuilder(Key table) { this.table = table; }

        @Override
        public SeededContainerLoot.Builder lootTable(Key value) { table = value; return this; }

        @Override
        public SeededContainerLoot.Builder seed(long value) { seed = value; return this; }

        @Override
        public SeededContainerLoot build() { return new LootImpl(table, seed); }
    }

    // ------------------------------------------------------------------ 블록 상태

    record BlockPropertiesImpl(Map<String, String> properties) implements BlockItemDataProperties {
        @Override
        public BlockData createBlockData(BlockType blockType) {
            return applyTo(org.bukkit.Bukkit.createBlockData(blockType.getKey().toString()));
        }

        /** 이 블록에 없는 속성·값은 건너뛴다(바닐라 BlockItemStateProperties.apply). */
        @Override
        public BlockData applyTo(BlockData data) {
            String text = data.getAsString();
            int open = text.indexOf('[');
            if (open < 0) return data.clone();
            Map<String, String> state = new LinkedHashMap<>();
            for (String pair : text.substring(open + 1, text.length() - 1).split(",")) {
                int eq = pair.indexOf('=');
                state.put(pair.substring(0, eq), pair.substring(eq + 1));
            }
            String block = text.substring(0, open);
            BlockData out = data.clone();
            for (var e : properties.entrySet()) {
                String old = state.get(e.getKey());
                if (old == null) continue;
                state.put(e.getKey(), e.getValue());
                try {
                    out = org.bukkit.Bukkit.createBlockData(block + text(state));
                } catch (IllegalArgumentException invalid) {
                    state.put(e.getKey(), old);
                }
            }
            return out;
        }

        private static String text(Map<String, String> state) {
            StringBuilder b = new StringBuilder("[");
            for (var e : state.entrySet()) {
                if (b.length() > 1) b.append(',');
                b.append(e.getKey()).append('=').append(e.getValue());
            }
            return b.append(']').toString();
        }
    }

    static final class BlockPropertiesBuilder implements BlockItemDataProperties.Builder {
        @Override
        public BlockItemDataProperties build() { return new BlockPropertiesImpl(Map.of()); }
    }
}
