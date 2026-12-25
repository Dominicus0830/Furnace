// Paper 1.21.3 DataComponentTypes 와 같은 상수 목록. 값 변환은 org.domi.furnace.compat.paper.datacomponent.ComponentCodecTable.
package io.papermc.paper.datacomponent;

import org.domi.furnace.compat.paper.datacomponent.DataComponentTypeRegistry;

public final class DataComponentTypes {

    public static final DataComponentType.Valued<Integer> MAX_STACK_SIZE = DataComponentTypeRegistry.valued("max_stack_size");
    public static final DataComponentType.Valued<Integer> MAX_DAMAGE = DataComponentTypeRegistry.valued("max_damage");
    public static final DataComponentType.Valued<Integer> DAMAGE = DataComponentTypeRegistry.valued("damage");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.Unbreakable> UNBREAKABLE = DataComponentTypeRegistry.valued("unbreakable");
    public static final DataComponentType.Valued<net.kyori.adventure.text.Component> CUSTOM_NAME = DataComponentTypeRegistry.valued("custom_name");
    public static final DataComponentType.Valued<net.kyori.adventure.text.Component> ITEM_NAME = DataComponentTypeRegistry.valued("item_name");
    public static final DataComponentType.Valued<net.kyori.adventure.key.Key> ITEM_MODEL = DataComponentTypeRegistry.valued("item_model");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.ItemLore> LORE = DataComponentTypeRegistry.valued("lore");
    public static final DataComponentType.Valued<org.bukkit.inventory.ItemRarity> RARITY = DataComponentTypeRegistry.valued("rarity");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.ItemEnchantments> ENCHANTMENTS = DataComponentTypeRegistry.valued("enchantments");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.ItemAdventurePredicate> CAN_PLACE_ON = DataComponentTypeRegistry.valued("can_place_on");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.ItemAdventurePredicate> CAN_BREAK = DataComponentTypeRegistry.valued("can_break");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.ItemAttributeModifiers> ATTRIBUTE_MODIFIERS = DataComponentTypeRegistry.valued("attribute_modifiers");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.CustomModelData> CUSTOM_MODEL_DATA = DataComponentTypeRegistry.valued("custom_model_data");
    public static final DataComponentType.NonValued HIDE_ADDITIONAL_TOOLTIP = DataComponentTypeRegistry.nonValued("hide_additional_tooltip");
    public static final DataComponentType.NonValued HIDE_TOOLTIP = DataComponentTypeRegistry.nonValued("hide_tooltip");
    public static final DataComponentType.Valued<Integer> REPAIR_COST = DataComponentTypeRegistry.valued("repair_cost");
    public static final DataComponentType.Valued<Boolean> ENCHANTMENT_GLINT_OVERRIDE = DataComponentTypeRegistry.valued("enchantment_glint_override");
    public static final DataComponentType.NonValued INTANGIBLE_PROJECTILE = DataComponentTypeRegistry.nonValued("intangible_projectile");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.FoodProperties> FOOD = DataComponentTypeRegistry.valued("food");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.Consumable> CONSUMABLE = DataComponentTypeRegistry.valued("consumable");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.UseRemainder> USE_REMAINDER = DataComponentTypeRegistry.valued("use_remainder");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.UseCooldown> USE_COOLDOWN = DataComponentTypeRegistry.valued("use_cooldown");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.DamageResistant> DAMAGE_RESISTANT = DataComponentTypeRegistry.valued("damage_resistant");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.Tool> TOOL = DataComponentTypeRegistry.valued("tool");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.Enchantable> ENCHANTABLE = DataComponentTypeRegistry.valued("enchantable");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.Equippable> EQUIPPABLE = DataComponentTypeRegistry.valued("equippable");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.Repairable> REPAIRABLE = DataComponentTypeRegistry.valued("repairable");
    public static final DataComponentType.NonValued GLIDER = DataComponentTypeRegistry.nonValued("glider");
    public static final DataComponentType.Valued<net.kyori.adventure.key.Key> TOOLTIP_STYLE = DataComponentTypeRegistry.valued("tooltip_style");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.DeathProtection> DEATH_PROTECTION = DataComponentTypeRegistry.valued("death_protection");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.ItemEnchantments> STORED_ENCHANTMENTS = DataComponentTypeRegistry.valued("stored_enchantments");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.DyedItemColor> DYED_COLOR = DataComponentTypeRegistry.valued("dyed_color");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.MapItemColor> MAP_COLOR = DataComponentTypeRegistry.valued("map_color");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.MapId> MAP_ID = DataComponentTypeRegistry.valued("map_id");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.MapDecorations> MAP_DECORATIONS = DataComponentTypeRegistry.valued("map_decorations");
    public static final DataComponentType.Valued<io.papermc.paper.item.MapPostProcessing> MAP_POST_PROCESSING = DataComponentTypeRegistry.valued("map_post_processing");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.ChargedProjectiles> CHARGED_PROJECTILES = DataComponentTypeRegistry.valued("charged_projectiles");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.BundleContents> BUNDLE_CONTENTS = DataComponentTypeRegistry.valued("bundle_contents");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.PotionContents> POTION_CONTENTS = DataComponentTypeRegistry.valued("potion_contents");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.SuspiciousStewEffects> SUSPICIOUS_STEW_EFFECTS = DataComponentTypeRegistry.valued("suspicious_stew_effects");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.WritableBookContent> WRITABLE_BOOK_CONTENT = DataComponentTypeRegistry.valued("writable_book_content");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.WrittenBookContent> WRITTEN_BOOK_CONTENT = DataComponentTypeRegistry.valued("written_book_content");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.ItemArmorTrim> TRIM = DataComponentTypeRegistry.valued("trim");
    public static final DataComponentType.Valued<org.bukkit.MusicInstrument> INSTRUMENT = DataComponentTypeRegistry.valued("instrument");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.OminousBottleAmplifier> OMINOUS_BOTTLE_AMPLIFIER = DataComponentTypeRegistry.valued("ominous_bottle_amplifier");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.JukeboxPlayable> JUKEBOX_PLAYABLE = DataComponentTypeRegistry.valued("jukebox_playable");
    public static final DataComponentType.Valued<java.util.List<net.kyori.adventure.key.Key>> RECIPES = DataComponentTypeRegistry.valued("recipes");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.LodestoneTracker> LODESTONE_TRACKER = DataComponentTypeRegistry.valued("lodestone_tracker");
    public static final DataComponentType.Valued<org.bukkit.FireworkEffect> FIREWORK_EXPLOSION = DataComponentTypeRegistry.valued("firework_explosion");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.Fireworks> FIREWORKS = DataComponentTypeRegistry.valued("fireworks");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.ResolvableProfile> PROFILE = DataComponentTypeRegistry.valued("profile");
    public static final DataComponentType.Valued<net.kyori.adventure.key.Key> NOTE_BLOCK_SOUND = DataComponentTypeRegistry.valued("note_block_sound");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.BannerPatternLayers> BANNER_PATTERNS = DataComponentTypeRegistry.valued("banner_patterns");
    public static final DataComponentType.Valued<org.bukkit.DyeColor> BASE_COLOR = DataComponentTypeRegistry.valued("base_color");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.PotDecorations> POT_DECORATIONS = DataComponentTypeRegistry.valued("pot_decorations");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.ItemContainerContents> CONTAINER = DataComponentTypeRegistry.valued("container");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.BlockItemDataProperties> BLOCK_DATA = DataComponentTypeRegistry.valued("block_state");
    public static final DataComponentType.Valued<io.papermc.paper.datacomponent.item.SeededContainerLoot> CONTAINER_LOOT = DataComponentTypeRegistry.valued("container_loot");

    private DataComponentTypes() {}
}
