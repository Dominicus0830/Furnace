// io.papermc.paper.datacomponent 의 정적 팩토리 몸통(Paper 의 ItemComponentTypesBridge·ConsumableTypesBridge 자리).
package org.domi.furnace.compat.paper.datacomponent;

import com.destroystokyo.paper.profile.PlayerProfile;
import io.papermc.paper.datacomponent.item.*;
import io.papermc.paper.datacomponent.item.attribute.AttributeModifierDisplay;
import io.papermc.paper.datacomponent.item.blocksattacks.DamageReduction;
import io.papermc.paper.datacomponent.item.blocksattacks.ItemDamageFunction;
import io.papermc.paper.datacomponent.item.consumable.ConsumeEffect;
import io.papermc.paper.registry.set.RegistryKeySet;
import io.papermc.paper.registry.tag.TagKey;
import io.papermc.paper.text.Filtered;
import java.util.List;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.util.TriState;
import org.bukkit.JukeboxSong;
import org.bukkit.block.BlockType;
import org.bukkit.damage.DamageType;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ItemType;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.map.MapCursor;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public final class DataComponentBridge {

    private DataComponentBridge() {}

    public static ItemLore.Builder lore() { return new ItemValues.ItemLoreBuilder(); }

    public static ItemEnchantments.Builder itemEnchantments() { return new ItemValues.EnchantmentsBuilder(); }

    public static ItemAttributeModifiers.Builder itemAttributes() { return new ItemValues.AttributesBuilder(); }

    public static ItemAdventurePredicate.Builder itemAdventurePredicate() { return new ItemValues.AdventureBuilder(); }

    public static CustomModelData.Builder customModelData() { return new ItemValues.CustomModelDataBuilder(); }

    public static Enchantable enchantable(int value) {
        Checks.check(value > 0, "value must be positive, was %s", value);
        return new ItemValues.EnchantableImpl(value);
    }

    public static MapId mapId(int id) { return new ItemValues.MapIdImpl(id); }

    public static OminousBottleAmplifier amplifier(int amplifier) {
        Checks.check(amplifier >= 0 && amplifier <= 4, "amplifier must be between %s-%s, was %s", 0, 4, amplifier);
        return new ItemValues.OminousImpl(amplifier);
    }

    public static MapItemColor.Builder mapItemColor() { return new ItemValues.MapItemColorBuilder(); }

    public static DyedItemColor.Builder dyedItemColor() { return new ItemValues.DyedItemColorBuilder(); }

    public static FoodProperties.Builder food() { return new ItemValues.FoodBuilder(); }

    public static Consumable.Builder consumable() { return new ItemValues.ConsumableBuilder(); }

    public static DeathProtection.Builder deathProtection() { return new ItemValues.DeathProtectionBuilder(); }

    public static UseRemainder useRemainder(ItemStack stack) {
        Checks.check(stack != null, "Item cannot be null");
        Checks.check(!stack.isEmpty(), "Remaining item cannot be empty!");
        return new ItemValues.UseRemainderImpl(stack.clone());
    }

    public static UseCooldown.Builder useCooldown(float seconds) { return new ItemValues.UseCooldownBuilder(seconds); }

    public static DamageResistant damageResistant(TagKey<DamageType> types) { return new ItemValues.DamageResistantImpl(types); }

    public static Tool.Builder tool() { return new ItemValues.ToolBuilder(); }

    public static Tool.Rule rule(RegistryKeySet<BlockType> blocks, Float speed, TriState correctForDrops) {
        return new ItemValues.RuleImpl(blocks, speed, correctForDrops);
    }

    public static Equippable.Builder equippable(EquipmentSlot slot) { return new ItemValues.EquippableBuilder(slot); }

    public static Repairable repairable(RegistryKeySet<ItemType> types) { return new ItemValues.RepairableImpl(types); }

    public static MapDecorations.Builder mapDecorations() { return new ItemValues.MapDecorationsBuilder(); }

    public static MapDecorations.DecorationEntry decorationEntry(MapCursor.Type type, double x, double z, float rotation) {
        return new ItemValues.DecorationImpl(type, x, z, rotation);
    }

    public static LodestoneTracker.Builder lodestoneTracker() { return new ItemValues.LodestoneBuilder(); }

    public static Fireworks.Builder fireworks() { return new ItemValues.FireworksBuilder(); }

    public static PotionContents.Builder potionContents() { return new ItemValues.PotionBuilder(); }

    public static SuspiciousStewEffects.Builder suspiciousStewEffects() { return new ItemValues.StewBuilder(); }

    public static ResolvableProfile.Builder resolvableProfile() { return new ItemValues.ProfileBuilder(); }

    public static ResolvableProfile resolvableProfile(PlayerProfile profile) {
        return new ItemValues.ProfileImpl(profile.getId(), profile.getName(), List.copyOf(profile.getProperties()));
    }

    public static WritableBookContent.Builder writeableBookContent() { return new ItemValues.WritableBuilder(); }

    public static WrittenBookContent.Builder writtenBookContent(Filtered<String> title, String author) {
        return new ItemValues.WrittenBuilder(title, author);
    }

    public static ItemArmorTrim.Builder itemArmorTrim(ArmorTrim trim) { return new ItemValues.TrimBuilder(trim); }

    public static JukeboxPlayable.Builder jukeboxPlayable(JukeboxSong song) { return new ItemValues.JukeboxBuilder(song); }

    public static BannerPatternLayers.Builder bannerPatternLayers() { return new ItemValues.BannerBuilder(); }

    public static PotDecorations.Builder potDecorations() { return new ItemValues.PotBuilder(); }

    public static ChargedProjectiles.Builder chargedProjectiles() { return new ItemValues.ChargedBuilder(); }

    public static BundleContents.Builder bundleContents() { return new ItemValues.BundleBuilder(); }

    public static ItemContainerContents.Builder containerContents() { return new ItemValues.ContainerBuilder(); }

    public static SeededContainerLoot.Builder seededContainerLoot(Key table) { return new ItemValues.LootBuilder(table); }

    public static BlockItemDataProperties.Builder blockItemStateProperties() { return new ItemValues.BlockPropertiesBuilder(); }

    public static Weapon.Builder weapon() { return new ItemValues.WeaponBuilder(); }

    public static TooltipDisplay.Builder tooltipDisplay() { return new ItemValues.TooltipBuilder(); }

    public static BlocksAttacks.Builder blocksAttacks() { return new ItemValues.BlocksAttacksBuilder(); }

    public static DamageReduction.Builder blocksAttacksDamageReduction() { return new ItemValues.DamageReductionBuilder(); }

    public static ItemDamageFunction.Builder blocksAttacksItemDamageFunction() { return new ItemValues.ItemDamageBuilder(); }

    public static AttributeModifierDisplay.Default reset() { return new ItemValues.DefaultDisplay(); }

    public static AttributeModifierDisplay.Hidden hidden() { return new ItemValues.HiddenDisplay(); }

    public static AttributeModifierDisplay.OverrideText override(ComponentLike text) {
        Checks.check(text != null, "text cannot be null");
        return new ItemValues.OverrideDisplay(text.asComponent());
    }

    public static ConsumeEffect.TeleportRandomly teleportRandomlyEffect(float diameter) { return new ConsumeValues.Teleport(diameter); }

    public static ConsumeEffect.RemoveStatusEffects removeEffects(RegistryKeySet<PotionEffectType> effects) { return new ConsumeValues.Remove(effects); }

    public static ConsumeEffect.PlaySound playSoundConsumeEffect(Key sound) { return new ConsumeValues.Play(sound); }

    public static ConsumeEffect.ClearAllStatusEffects clearAllStatusEffects() { return new ConsumeValues.ClearAll(); }

    public static ConsumeEffect.ApplyStatusEffects applyStatusEffects(List<PotionEffect> effects, float probability) {
        return new ConsumeValues.Apply(effects, probability);
    }
}
