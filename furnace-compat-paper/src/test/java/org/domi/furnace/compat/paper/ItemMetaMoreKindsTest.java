package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.block.Banner;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.banner.PatternType;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.block.Chest;
import org.bukkit.block.ShulkerBox;
import org.bukkit.Material;
import org.bukkit.MusicInstrument;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Axolotl;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.TropicalFish;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.AxolotlBucketMeta;
import org.bukkit.inventory.meta.BlockDataMeta;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.inventory.meta.ShieldMeta;
import org.bukkit.inventory.meta.CompassMeta;
import org.bukkit.inventory.meta.CrossbowMeta;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.MusicInstrumentMeta;
import org.bukkit.inventory.meta.OminousBottleMeta;
import org.bukkit.inventory.meta.SpawnEggMeta;
import org.bukkit.inventory.meta.SuspiciousStewMeta;
import org.bukkit.inventory.meta.TropicalFishBucketMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** 마법 책·꾸러미·생성 알·스튜·나침반 등 종류별 메타(Paper 1.21.1 CraftMeta*): 아이템에 넣고 다시 읽기, 설정 파일 왕복. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ItemMetaMoreKindsTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    /** 메타를 넣은 아이템에서 다시 꺼내고, 설정 파일로도 한 번 왕복한다. */
    @SuppressWarnings("unchecked")
    private static <T extends ItemMeta> T roundTrip(Material material, T meta) throws Exception {
        ItemStack stack = new ItemStack(material);
        assertTrue(stack.setItemMeta(meta));
        YamlConfiguration y = new YamlConfiguration();
        y.set("i", stack);
        YamlConfiguration back = new YamlConfiguration();
        back.loadFromString(y.saveToString());
        ItemStack read = back.getItemStack("i");
        assertEquals(stack, read, y.saveToString());
        return (T) read.getItemMeta();
    }

    @SuppressWarnings("unchecked")
    private static <T extends ItemMeta> T meta(Material m) { return (T) new ItemStack(m).getItemMeta(); }

    @Test
    void enchantedBook() throws Exception {   // 수준 제한·충돌은 서버의 마법 정의가 필요해 여기서는 제한 무시로만 본다
        EnchantmentStorageMeta m = meta(Material.ENCHANTED_BOOK);
        assertFalse(m.hasStoredEnchants());
        assertTrue(m.addStoredEnchant(Enchantment.DAMAGE_ALL, 9, true));
        assertFalse(m.addStoredEnchant(Enchantment.DAMAGE_ALL, 9, true));
        assertTrue(m.addStoredEnchant(Enchantment.DURABILITY, 3, true));
        m.addItemFlags(ItemFlag.HIDE_STORED_ENCHANTS);
        EnchantmentStorageMeta back = roundTrip(Material.ENCHANTED_BOOK, m);
        assertEquals(9, back.getStoredEnchantLevel(Enchantment.DAMAGE_ALL));
        assertEquals(2, back.getStoredEnchants().size());
        assertTrue(back.hasItemFlag(ItemFlag.HIDE_STORED_ENCHANTS));
        assertFalse(back.hasEnchants());
        assertTrue(back.removeStoredEnchant(Enchantment.DAMAGE_ALL));
        assertFalse(back.hasStoredEnchant(Enchantment.DAMAGE_ALL));
    }

    @Test
    void bundleAndCrossbow() throws Exception {
        BundleMeta b = meta(Material.BUNDLE);
        assertFalse(b.hasItems());
        b.addItem(new ItemStack(Material.DIRT, 5));
        b.addItem(new ItemStack(Material.STONE, 2));
        assertEquals(List.of(new ItemStack(Material.DIRT, 5), new ItemStack(Material.STONE, 2)), roundTrip(Material.BUNDLE, b).getItems());
        assertThrows(IllegalArgumentException.class, () -> b.addItem(new ItemStack(Material.AIR)));
        b.setItems(null);
        assertFalse(b.hasItems());

        CrossbowMeta c = meta(Material.CROSSBOW);
        c.setChargedProjectiles(List.of(new ItemStack(Material.ARROW)));
        assertEquals(List.of(new ItemStack(Material.ARROW)), roundTrip(Material.CROSSBOW, c).getChargedProjectiles());
        c.setChargedProjectiles(List.of());
        assertFalse(c.hasChargedProjectiles());
    }

    @Test
    void compass() throws Exception {
        CompassMeta m = meta(Material.COMPASS);
        assertFalse(m.isLodestoneCompass());
        assertNull(m.getLodestone());
        org.bukkit.World world = Bukkit.getWorlds().get(0);
        m.setLodestone(new org.bukkit.Location(world, 10, 64, -3));
        assertTrue(m.isLodestoneTracked());
        m.setLodestoneTracked(false);
        CompassMeta back = roundTrip(Material.COMPASS, m);
        assertTrue(back.hasLodestone());
        assertFalse(back.isLodestoneTracked());
        assertEquals(new org.bukkit.Location(world, 10, 64, -3), back.getLodestone());
        back.clearLodestone();
        assertFalse(back.isLodestoneCompass());
    }

    @Test
    void suspiciousStew() throws Exception {
        SuspiciousStewMeta m = meta(Material.SUSPICIOUS_STEW);
        assertFalse(m.hasCustomEffects());
        assertTrue(m.addCustomEffect(new PotionEffect(PotionEffectType.SPEED, 100, 0), false));
        assertFalse(m.addCustomEffect(new PotionEffect(PotionEffectType.SPEED, 200, 0), false));
        SuspiciousStewMeta back = roundTrip(Material.SUSPICIOUS_STEW, m);
        assertTrue(back.hasCustomEffect(PotionEffectType.SPEED));
        assertEquals(100, back.getCustomEffects().get(0).getDuration());
        assertTrue(back.removeCustomEffect(PotionEffectType.SPEED));
        assertFalse(back.hasCustomEffects());
    }

    @Test
    void spawnEggAndBuckets() throws Exception {
        SpawnEggMeta egg = meta(Material.PIG_SPAWN_EGG);
        assertNull(egg.getCustomSpawnedType());
        egg.setCustomSpawnedType(EntityType.COW);
        assertEquals(EntityType.COW, roundTrip(Material.PIG_SPAWN_EGG, egg).getCustomSpawnedType());
        assertThrows(UnsupportedOperationException.class, egg::getSpawnedType);

        TropicalFishBucketMeta fish = meta(Material.TROPICAL_FISH_BUCKET);
        assertFalse(fish.hasVariant());
        fish.setBodyColor(DyeColor.RED);
        fish.setPatternColor(DyeColor.BLUE);
        fish.setPattern(TropicalFish.Pattern.STRIPEY);
        TropicalFishBucketMeta f = roundTrip(Material.TROPICAL_FISH_BUCKET, fish);
        assertEquals(DyeColor.RED, f.getBodyColor());
        assertEquals(DyeColor.BLUE, f.getPatternColor());
        assertEquals(TropicalFish.Pattern.STRIPEY, f.getPattern());

        AxolotlBucketMeta axolotl = meta(Material.AXOLOTL_BUCKET);
        axolotl.setVariant(Axolotl.Variant.BLUE);
        assertEquals(Axolotl.Variant.BLUE, roundTrip(Material.AXOLOTL_BUCKET, axolotl).getVariant());
    }

    @Test
    void shulkerBoxKeepsContents() throws Exception {
        BlockStateMeta m = meta(Material.SHULKER_BOX);
        assertFalse(m.hasBlockState());
        ShulkerBox box = (ShulkerBox) m.getBlockState();
        box.getSnapshotInventory().setItem(3, new ItemStack(Material.DIRT, 7));
        m.setBlockState(box);
        assertTrue(m.hasBlockState());
        BlockStateMeta back = roundTrip(Material.SHULKER_BOX, m);
        ShulkerBox read = (ShulkerBox) back.getBlockState();
        assertEquals(new ItemStack(Material.DIRT, 7), read.getSnapshotInventory().getItem(3));
        assertNull(read.getSnapshotInventory().getItem(0));
        Chest chest = (Chest) ((BlockStateMeta) meta(Material.CHEST)).getBlockState();
        assertThrows(IllegalArgumentException.class, () -> back.setBlockState(chest));
        back.clearBlockState();
        assertFalse(back.hasBlockState());
    }

    @Test
    void shieldKeepsBaseColorAndPatterns() throws Exception {
        ShieldMeta m = meta(Material.SHIELD);
        assertNull(m.getBaseColor());
        m.setBaseColor(DyeColor.LIGHT_BLUE);
        m.addPattern(new Pattern(DyeColor.RED, PatternType.CROSS));
        ShieldMeta back = roundTrip(Material.SHIELD, m);
        assertEquals(DyeColor.LIGHT_BLUE, back.getBaseColor());
        assertEquals(m.getPatterns(), back.getPatterns());
        Banner banner = (Banner) ((BlockStateMeta) back).getBlockState();
        assertEquals(DyeColor.LIGHT_BLUE, banner.getBaseColor());
        assertEquals(1, banner.numberOfPatterns());
        ((BlockStateMeta) back).clearBlockState();
        assertFalse(((BlockStateMeta) back).hasBlockState());
    }

    @Test
    void blockDataOnAnyItem() throws Exception {
        BlockDataMeta m = meta(Material.OAK_STAIRS);
        assertFalse(m.hasBlockData());
        Stairs stairs = (Stairs) Material.OAK_STAIRS.createBlockData();
        stairs.setShape(Stairs.Shape.OUTER_LEFT);
        m.setBlockData(stairs);
        BlockDataMeta back = roundTrip(Material.OAK_STAIRS, m);
        assertEquals(Stairs.Shape.OUTER_LEFT, ((Stairs) back.getBlockData(Material.OAK_STAIRS)).getShape());
        back.setBlockData(null);
        assertFalse(back.hasBlockData());
    }

    @Test
    void ominousBottleAndGoatHorn() throws Exception {
        OminousBottleMeta o = meta(Material.OMINOUS_BOTTLE);
        assertFalse(o.hasAmplifier());
        assertThrows(IllegalArgumentException.class, () -> o.setAmplifier(5));
        o.setAmplifier(3);
        assertEquals(3, roundTrip(Material.OMINOUS_BOTTLE, o).getAmplifier());

        MusicInstrumentMeta horn = meta(Material.GOAT_HORN);
        horn.setInstrument(MusicInstrument.SING_GOAT_HORN);
        assertEquals(MusicInstrument.SING_GOAT_HORN, roundTrip(Material.GOAT_HORN, horn).getInstrument());
    }
}
