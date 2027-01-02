package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import io.papermc.paper.block.BlockPredicate;
import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.*;
import io.papermc.paper.datacomponent.item.consumable.ConsumeEffect;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import io.papermc.paper.item.MapPostProcessing;
import io.papermc.paper.potion.SuspiciousEffectEntry;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.set.RegistrySet;
import io.papermc.paper.registry.tag.TagKey;
import io.papermc.paper.text.Filtered;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.util.TriState;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.DyeColor;
import org.bukkit.FireworkEffect;
import org.bukkit.JukeboxSong;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.MusicInstrument;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.banner.PatternType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemRarity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ItemType;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.map.MapCursor;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** Paper 1.21.8 데이터 구성 요소 API: 종류마다 넣은 값이 아이템에 저장되고 같은 값으로 읽히는지, 메타·기본값과 이어지는지. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DataComponentApiTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    private static <T> void roundTrip(Set<DataComponentType> seen, DataComponentType.Valued<T> type, T value) {
        ItemStack s = new ItemStack(Material.PAPER);
        s.setData(type, value);
        assertEquals(value, s.getData(type), type.toString());
        assertTrue(s.hasData(type), type.toString());
        assertTrue(s.getDataTypes().contains(type), type.toString());
        seen.add(type);
        s.unsetData(type);
        assertFalse(s.hasData(type), type.toString());
    }

    @Test
    void everyTypeStoresAndReadsBack() {
        assertEquals(96, Registry.DATA_COMPONENT_TYPE.stream().count());
        Set<DataComponentType> seen = new java.util.HashSet<>();
        Component text = Component.text("이름", NamedTextColor.RED);
        ItemStack apple = new ItemStack(Material.APPLE, 3);

        roundTrip(seen, DataComponentTypes.MAX_STACK_SIZE, 16);
        roundTrip(seen, DataComponentTypes.MAX_DAMAGE, 100);
        roundTrip(seen, DataComponentTypes.DAMAGE, 5);
        roundTrip(seen, DataComponentTypes.REPAIR_COST, 3);
        roundTrip(seen, DataComponentTypes.CUSTOM_NAME, text);
        roundTrip(seen, DataComponentTypes.ITEM_NAME, text);
        roundTrip(seen, DataComponentTypes.ITEM_MODEL, Key.key("minecraft:stick"));
        roundTrip(seen, DataComponentTypes.TOOLTIP_STYLE, Key.key("my:style"));
        roundTrip(seen, DataComponentTypes.NOTE_BLOCK_SOUND, Key.key("minecraft:entity.cat.ambient"));
        roundTrip(seen, DataComponentTypes.LORE, ItemLore.lore(List.of(text, Component.text("둘째 줄"))));
        roundTrip(seen, DataComponentTypes.RARITY, ItemRarity.EPIC);
        roundTrip(seen, DataComponentTypes.BASE_COLOR, DyeColor.LIGHT_GRAY);
        roundTrip(seen, DataComponentTypes.MAP_POST_PROCESSING, MapPostProcessing.LOCK);
        roundTrip(seen, DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        roundTrip(seen, DataComponentTypes.ENCHANTMENTS, ItemEnchantments.itemEnchantments(Map.of(Enchantment.SHARPNESS, 3)));
        roundTrip(seen, DataComponentTypes.STORED_ENCHANTMENTS, ItemEnchantments.itemEnchantments(Map.of(Enchantment.MENDING, 1)));
        ItemAdventurePredicate where = ItemAdventurePredicate.itemAdventurePredicate(List.of(
                BlockPredicate.predicate().blocks(RegistrySet.keySet(RegistryKey.BLOCK, TypedKey.create(RegistryKey.BLOCK, Key.key("minecraft:stone")),
                        TypedKey.create(RegistryKey.BLOCK, Key.key("minecraft:dirt")))).build()));
        roundTrip(seen, DataComponentTypes.CAN_PLACE_ON, where);
        roundTrip(seen, DataComponentTypes.CAN_BREAK, where);
        AttributeModifier modifier = new AttributeModifier(org.bukkit.NamespacedKey.minecraft("test"), 2.5, AttributeModifier.Operation.ADD_SCALAR,
                EquipmentSlotGroup.HAND);
        roundTrip(seen, DataComponentTypes.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.itemAttributes().addModifier(Attribute.ARMOR, modifier,
                io.papermc.paper.datacomponent.item.attribute.AttributeModifierDisplay.hidden()).build());
        roundTrip(seen, DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData().addFloat(7).addFlag(true).addString("a").addColor(org.bukkit.Color.RED).build());
        roundTrip(seen, DataComponentTypes.ENCHANTABLE, Enchantable.enchantable(12));
        roundTrip(seen, DataComponentTypes.MAP_ID, MapId.mapId(4));
        roundTrip(seen, DataComponentTypes.OMINOUS_BOTTLE_AMPLIFIER, OminousBottleAmplifier.amplifier(2));
        roundTrip(seen, DataComponentTypes.MAP_COLOR, MapItemColor.mapItemColor().color(Color.RED).build());
        roundTrip(seen, DataComponentTypes.DYED_COLOR, DyedItemColor.dyedItemColor(Color.BLUE));
        roundTrip(seen, DataComponentTypes.FOOD, FoodProperties.food().nutrition(4).saturation(1.5f).canAlwaysEat(true).build());
        List<ConsumeEffect> effects = List.of(ConsumeEffect.applyStatusEffects(List.of(new PotionEffect(PotionEffectType.SPEED, 100, 1)), 0.5f),
                ConsumeEffect.removeEffects(RegistrySet.keySet(RegistryKey.MOB_EFFECT, TypedKey.create(RegistryKey.MOB_EFFECT, Key.key("minecraft:poison")))),
                ConsumeEffect.clearAllStatusEffects(), ConsumeEffect.teleportRandomlyEffect(8), ConsumeEffect.playSoundConsumeEffect(Key.key("minecraft:entity.cat.hiss")));
        roundTrip(seen, DataComponentTypes.CONSUMABLE, Consumable.consumable().consumeSeconds(2).animation(ItemUseAnimation.DRINK)
                .hasConsumeParticles(false).addEffects(effects).build());
        roundTrip(seen, DataComponentTypes.DEATH_PROTECTION, DeathProtection.deathProtection(effects));
        roundTrip(seen, DataComponentTypes.USE_REMAINDER, UseRemainder.useRemainder(apple));
        roundTrip(seen, DataComponentTypes.USE_COOLDOWN, UseCooldown.useCooldown(1.5f).cooldownGroup(Key.key("my:group")).build());
        roundTrip(seen, DataComponentTypes.DAMAGE_RESISTANT, DamageResistant.damageResistant(TagKey.create(RegistryKey.DAMAGE_TYPE, Key.key("minecraft:is_fire"))));
        roundTrip(seen, DataComponentTypes.TOOL, Tool.tool().damagePerBlock(2).defaultMiningSpeed(3).addRule(Tool.rule(
                RegistrySet.keySet(RegistryKey.BLOCK, TypedKey.create(RegistryKey.BLOCK, Key.key("minecraft:stone"))), 4f, TriState.TRUE)).build());
        roundTrip(seen, DataComponentTypes.EQUIPPABLE, Equippable.equippable(EquipmentSlot.HEAD).assetId(Key.key("my:hat")).dispensable(false)
                .allowedEntities(RegistrySet.keySet(RegistryKey.ENTITY_TYPE, TypedKey.create(RegistryKey.ENTITY_TYPE, Key.key("minecraft:player")))).build());
        roundTrip(seen, DataComponentTypes.REPAIRABLE, Repairable.repairable(RegistrySet.keySet(RegistryKey.ITEM,
                TypedKey.create(RegistryKey.ITEM, Key.key("minecraft:iron_ingot")))));
        roundTrip(seen, DataComponentTypes.MAP_DECORATIONS, MapDecorations.mapDecorations(
                Map.of("a", MapDecorations.decorationEntry(MapCursor.Type.RED_X, 1.5, -2, 90))));
        roundTrip(seen, DataComponentTypes.CHARGED_PROJECTILES, ChargedProjectiles.chargedProjectiles(List.of(new ItemStack(Material.ARROW))));
        roundTrip(seen, DataComponentTypes.BUNDLE_CONTENTS, BundleContents.bundleContents(List.of(apple)));
        roundTrip(seen, DataComponentTypes.CONTAINER, ItemContainerContents.containerContents(List.of(apple, ItemStack.empty(), new ItemStack(Material.STONE))));
        roundTrip(seen, DataComponentTypes.POTION_CONTENTS, PotionContents.potionContents().potion(PotionType.HEALING).customColor(Color.GREEN)
                .customName("x").addCustomEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 20, 2)).build());
        roundTrip(seen, DataComponentTypes.SUSPICIOUS_STEW_EFFECTS, SuspiciousStewEffects.suspiciousStewEffects(
                List.of(SuspiciousEffectEntry.create(PotionEffectType.BLINDNESS, 40))));
        roundTrip(seen, DataComponentTypes.WRITABLE_BOOK_CONTENT, WritableBookContent.writeableBookContent().addPage("첫 쪽")
                .addFilteredPage(Filtered.of("원문", "거른 글")).build());
        roundTrip(seen, DataComponentTypes.WRITTEN_BOOK_CONTENT, WrittenBookContent.writtenBookContent("제목", "글쓴이").generation(1)
                .addPage(text).build());
        roundTrip(seen, DataComponentTypes.TRIM, ItemArmorTrim.itemArmorTrim(new ArmorTrim(TrimMaterial.GOLD, TrimPattern.COAST)).build());
        roundTrip(seen, DataComponentTypes.INSTRUMENT, MusicInstrument.SING_GOAT_HORN);
        roundTrip(seen, DataComponentTypes.JUKEBOX_PLAYABLE, JukeboxPlayable.jukeboxPlayable(JukeboxSong.CAT).build());
        roundTrip(seen, DataComponentTypes.RECIPES, List.of(Key.key("minecraft:bread")));
        roundTrip(seen, DataComponentTypes.LODESTONE_TRACKER, LodestoneTracker.lodestoneTracker(new Location(Bukkit.getWorlds().get(0), 1, 2, 3), false));
        FireworkEffect star = FireworkEffect.builder().with(FireworkEffect.Type.STAR).withColor(Color.RED).withFade(Color.BLUE).trail(true).build();
        roundTrip(seen, DataComponentTypes.FIREWORK_EXPLOSION, star);
        roundTrip(seen, DataComponentTypes.FIREWORKS, Fireworks.fireworks(List.of(star), 200));
        roundTrip(seen, DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile().name("Steve").uuid(new UUID(1, 2))
                .addProperty(new com.destroystokyo.paper.profile.ProfileProperty("textures", "v", "s")).build());
        roundTrip(seen, DataComponentTypes.BANNER_PATTERNS, BannerPatternLayers.bannerPatternLayers(List.of(new Pattern(DyeColor.RED, PatternType.CROSS))));
        roundTrip(seen, DataComponentTypes.POT_DECORATIONS, PotDecorations.potDecorations(ItemType.ANGLER_POTTERY_SHERD, null, null, ItemType.ARCHER_POTTERY_SHERD));
        roundTrip(seen, DataComponentTypes.CONTAINER_LOOT, SeededContainerLoot.seededContainerLoot(Key.key("minecraft:chests/simple_dungeon"), 42));

        for (DataComponentType.NonValued marker : List.of(DataComponentTypes.UNBREAKABLE, DataComponentTypes.CREATIVE_SLOT_LOCK,
                DataComponentTypes.INTANGIBLE_PROJECTILE, DataComponentTypes.GLIDER)) {
            ItemStack s = new ItemStack(Material.PAPER);
            s.setData(marker);
            assertTrue(s.hasData(marker), marker.toString());
            seen.add(marker);
        }
        var weapon = io.papermc.paper.datacomponent.item.Weapon.weapon().itemDamagePerAttack(2).disableBlockingForSeconds(1.5f).build();
        roundTrip(seen, DataComponentTypes.WEAPON, weapon);
        roundTrip(seen, DataComponentTypes.TOOLTIP_DISPLAY, io.papermc.paper.datacomponent.item.TooltipDisplay.tooltipDisplay().hideTooltip(true)
                .addHiddenComponents(DataComponentTypes.ENCHANTMENTS, DataComponentTypes.TRIM).build());
        roundTrip(seen, DataComponentTypes.BLOCKS_ATTACKS, io.papermc.paper.datacomponent.item.BlocksAttacks.blocksAttacks().blockDelaySeconds(0.25f)
                .addDamageReduction(io.papermc.paper.datacomponent.item.blocksattacks.DamageReduction.damageReduction().base(1).factor(0.5f).build())
                .bypassedBy(TagKey.create(RegistryKey.DAMAGE_TYPE, Key.key("minecraft:bypasses_shield")))
                .blockSound(Key.key("minecraft:item.shield.block")).build());
        roundTrip(seen, DataComponentTypes.POTION_DURATION_SCALE, 0.25f);
        roundTrip(seen, DataComponentTypes.BREAK_SOUND, Key.key("minecraft:item.shield.break"));
        roundTrip(seen, DataComponentTypes.PROVIDES_TRIM_MATERIAL, TrimMaterial.GOLD);
        roundTrip(seen, DataComponentTypes.PROVIDES_BANNER_PATTERNS,
                TagKey.create(RegistryKey.BANNER_PATTERN, Key.key("minecraft:pattern_item/globe")));
        roundTrip(seen, DataComponentTypes.VILLAGER_VARIANT, org.bukkit.entity.Villager.Type.DESERT);
        roundTrip(seen, DataComponentTypes.WOLF_VARIANT, org.bukkit.entity.Wolf.Variant.ASHEN);
        roundTrip(seen, DataComponentTypes.WOLF_SOUND_VARIANT, org.bukkit.entity.Wolf.SoundVariant.CUTE);
        roundTrip(seen, DataComponentTypes.PIG_VARIANT, org.bukkit.entity.Pig.Variant.COLD);
        roundTrip(seen, DataComponentTypes.COW_VARIANT, org.bukkit.entity.Cow.Variant.WARM);
        roundTrip(seen, DataComponentTypes.CHICKEN_VARIANT, org.bukkit.entity.Chicken.Variant.TEMPERATE);
        roundTrip(seen, DataComponentTypes.FROG_VARIANT, org.bukkit.entity.Frog.Variant.WARM);
        roundTrip(seen, DataComponentTypes.CAT_VARIANT, org.bukkit.entity.Cat.Type.JELLIE);
        roundTrip(seen, DataComponentTypes.PAINTING_VARIANT, org.bukkit.Art.KEBAB);
        for (var dye : List.of(DataComponentTypes.WOLF_COLLAR, DataComponentTypes.TROPICAL_FISH_BASE_COLOR, DataComponentTypes.TROPICAL_FISH_PATTERN_COLOR,
                DataComponentTypes.CAT_COLLAR, DataComponentTypes.SHEEP_COLOR, DataComponentTypes.SHULKER_COLOR)) {
            roundTrip(seen, dye, DyeColor.LIME);
        }
        roundTrip(seen, DataComponentTypes.FOX_VARIANT, org.bukkit.entity.Fox.Type.SNOW);
        roundTrip(seen, DataComponentTypes.SALMON_SIZE, org.bukkit.entity.Salmon.Variant.LARGE);
        roundTrip(seen, DataComponentTypes.PARROT_VARIANT, org.bukkit.entity.Parrot.Variant.CYAN);
        roundTrip(seen, DataComponentTypes.TROPICAL_FISH_PATTERN, org.bukkit.entity.TropicalFish.Pattern.BETTY);
        roundTrip(seen, DataComponentTypes.MOOSHROOM_VARIANT, org.bukkit.entity.MushroomCow.Variant.BROWN);
        roundTrip(seen, DataComponentTypes.RABBIT_VARIANT, org.bukkit.entity.Rabbit.Type.THE_KILLER_BUNNY);
        roundTrip(seen, DataComponentTypes.HORSE_VARIANT, org.bukkit.entity.Horse.Color.DARK_BROWN);
        roundTrip(seen, DataComponentTypes.LLAMA_VARIANT, org.bukkit.entity.Llama.Color.GRAY);
        roundTrip(seen, DataComponentTypes.AXOLOTL_VARIANT, org.bukkit.entity.Axolotl.Variant.BLUE);
        // block_state 는 빌더에 값을 넣는 메서드가 없어 빈 값만 만든다
        ItemStack s = new ItemStack(Material.OAK_STAIRS);
        s.setData(DataComponentTypes.BLOCK_DATA, BlockItemDataProperties.blockItemStateProperties().build());
        seen.add(DataComponentTypes.BLOCK_DATA);
        List<DataComponentType> missing = new ArrayList<>(Registry.DATA_COMPONENT_TYPE.stream().toList());
        missing.removeAll(seen);
        assertEquals(List.of(), missing);
    }

    @Test
    void everyVanillaDefaultValueReads() {
        int values = 0;
        for (Material m : Material.values()) {
            if (m.isLegacy() || !m.isItem() || m == Material.AIR) continue;
            for (DataComponentType type : m.getDefaultDataTypes()) {
                if (type instanceof DataComponentType.Valued<?> valued) {
                    Object value = m.getDefaultData(valued);
                    assertNotNull(value, m + " " + type);
                    values++;
                }
            }
        }
        assertTrue(values > 5000, "" + values);
        assertEquals(64, Material.STONE.getDefaultData(DataComponentTypes.MAX_STACK_SIZE));
        assertEquals(4, ItemType.APPLE.getDefaultData(DataComponentTypes.FOOD).nutrition());
        assertFalse(Material.STONE.hasDefaultData(DataComponentTypes.FOOD));
        assertNull(Material.STONE.getDefaultData(DataComponentTypes.FOOD));
    }

    @Test
    void defaultsOverrideAndReset() {
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        assertEquals(1561, sword.getData(DataComponentTypes.MAX_DAMAGE));
        assertFalse(sword.isDataOverridden(DataComponentTypes.MAX_DAMAGE));
        sword.setData(DataComponentTypes.MAX_DAMAGE, 10);
        assertTrue(sword.isDataOverridden(DataComponentTypes.MAX_DAMAGE));
        sword.resetData(DataComponentTypes.MAX_DAMAGE);
        assertEquals(1561, sword.getData(DataComponentTypes.MAX_DAMAGE));
        sword.unsetData(DataComponentTypes.MAX_DAMAGE);
        assertNull(sword.getData(DataComponentTypes.MAX_DAMAGE));
        assertEquals(5, sword.getDataOrDefault(DataComponentTypes.MAX_DAMAGE, 5));
        assertTrue(sword.isDataOverridden(DataComponentTypes.MAX_DAMAGE));
        assertFalse(sword.getDataTypes().contains(DataComponentTypes.MAX_DAMAGE));
        sword.resetData(DataComponentTypes.MAX_DAMAGE);
        assertEquals(new ItemStack(Material.DIAMOND_SWORD), sword);
        assertThrows(IllegalArgumentException.class, () -> sword.setData(DataComponentTypes.MAX_DAMAGE, (Integer) null));
        ItemStack air = ItemStack.empty();
        air.setData(DataComponentTypes.MAX_DAMAGE, 3);
        assertNull(air.getData(DataComponentTypes.MAX_DAMAGE));
        assertTrue(air.getDataTypes().isEmpty());
    }

    @Test
    void sharesValuesWithItemMeta() {
        ItemStack s = new ItemStack(Material.STONE);
        s.setData(DataComponentTypes.CUSTOM_NAME, Component.text("name"));
        assertEquals(Component.text("name"), s.getItemMeta().displayName());
        var meta = s.getItemMeta();
        meta.addEnchant(Enchantment.UNBREAKING, 2, true);
        s.setItemMeta(meta);
        assertEquals(Map.of(Enchantment.UNBREAKING, 2), s.getData(DataComponentTypes.ENCHANTMENTS).enchantments());
        var inventory = Bukkit.createInventory(null, 9);
        inventory.setItem(0, new ItemStack(Material.STONE));
        inventory.getItem(0).setData(DataComponentTypes.MAX_STACK_SIZE, 16);
        assertEquals(16, inventory.getItem(0).getData(DataComponentTypes.MAX_STACK_SIZE));
        ItemLore lore = ItemLore.lore(List.of(Component.text("a")));
        assertTrue(lore.styledLines().get(0).hasDecoration(TextDecoration.ITALIC));
    }

    @Test
    void comparesWithoutSomeData() {
        ItemStack a = new ItemStack(Material.STONE, 2), b = new ItemStack(Material.STONE, 3);
        a.setData(DataComponentTypes.REPAIR_COST, 4);
        assertFalse(a.matchesWithoutData(b, Set.of(DataComponentTypes.REPAIR_COST)));
        assertTrue(a.matchesWithoutData(b, Set.of(DataComponentTypes.REPAIR_COST), true));
        assertFalse(a.matchesWithoutData(b, Set.of(), true));
    }

    @Test
    void buildersRejectBadValues() {
        assertThrows(IllegalArgumentException.class, () -> FoodProperties.food().nutrition(-1));
        assertThrows(IllegalArgumentException.class, () -> WrittenBookContent.writtenBookContent("x".repeat(33), "a"));
        assertThrows(IllegalArgumentException.class, () -> Fireworks.fireworks().flightDuration(256));
        assertThrows(IllegalArgumentException.class, () -> ChargedProjectiles.chargedProjectiles().add(ItemStack.empty()));
        assertEquals("speed must be positive", assertThrows(IllegalArgumentException.class, () -> Tool.rule(
                RegistrySet.keySet(RegistryKey.BLOCK, List.of()), 0f, TriState.NOT_SET)).getMessage());
    }
}
