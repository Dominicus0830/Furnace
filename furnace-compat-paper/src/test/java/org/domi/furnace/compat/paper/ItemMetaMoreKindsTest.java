package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
import org.bukkit.inventory.meta.CompassMeta;
import org.bukkit.inventory.meta.CrossbowMeta;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.MusicInstrumentMeta;
import org.bukkit.inventory.meta.SpawnEggMeta;
import org.bukkit.inventory.meta.SuspiciousStewMeta;
import org.bukkit.inventory.meta.TropicalFishBucketMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.domi.furnace.api.item.ItemTag;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** 마법 책·꾸러미·생성 알·스튜·나침반 등 종류별 메타(Paper 1.20.1 CraftMeta*): 아이템에 넣고 다시 읽기, 설정 파일 왕복. */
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
    void enchantedBook() throws Exception {
        EnchantmentStorageMeta m = meta(Material.ENCHANTED_BOOK);
        assertFalse(m.hasStoredEnchants());
        assertTrue(m.addStoredEnchant(Enchantment.DAMAGE_ALL, 9, true));
        assertFalse(m.addStoredEnchant(Enchantment.DAMAGE_ALL, 9, true));
        assertTrue(m.addStoredEnchant(Enchantment.DURABILITY, 3, true));
        assertFalse(m.addStoredEnchant(Enchantment.DAMAGE_ALL, 6, false), "최대 수준을 넘으면 제한 무시일 때만 들어간다");
        assertTrue(m.hasConflictingStoredEnchant(Enchantment.DAMAGE_UNDEAD));
        m.addItemFlags(ItemFlag.HIDE_POTION_EFFECTS);
        EnchantmentStorageMeta back = roundTrip(Material.ENCHANTED_BOOK, m);
        assertEquals(9, back.getStoredEnchantLevel(Enchantment.DAMAGE_ALL));
        assertEquals(2, back.getStoredEnchants().size());
        assertTrue(back.hasItemFlag(ItemFlag.HIDE_POTION_EFFECTS));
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
        assertNull(m.getLodestone());
        org.bukkit.World world = Bukkit.getWorlds().get(0);
        m.setLodestone(new org.bukkit.Location(world, 10, 64, -3));
        assertFalse(m.isLodestoneTracked(), "1.20.1 은 따로 켜야 한다");
        m.setLodestoneTracked(true);
        CompassMeta back = roundTrip(Material.COMPASS, m);
        assertTrue(back.hasLodestone());
        assertTrue(back.isLodestoneTracked());
        assertEquals(new org.bukkit.Location(world, 10, 64, -3), back.getLodestone());
        back.setLodestone(null);
        assertFalse(back.hasLodestone());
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
        assertThrows(IllegalArgumentException.class, () -> back.setBlockState(null));
    }

    /** 1.20.1 에는 방패 전용 메타가 없다: 바탕색과 무늬는 현수막 블록 상태로 다룬다. */
    @Test
    void shieldKeepsBaseColorAndPatterns() throws Exception {
        BlockStateMeta m = meta(Material.SHIELD);
        assertFalse(m.hasBlockState());
        Banner banner = (Banner) m.getBlockState();
        banner.setBaseColor(DyeColor.LIGHT_BLUE);
        banner.addPattern(new Pattern(DyeColor.RED, PatternType.CROSS));
        m.setBlockState(banner);
        ItemStack shield = new ItemStack(Material.SHIELD);
        shield.setItemMeta(m);
        assertEquals(ItemTag.parse("{BlockEntityTag:{Base:3,Patterns:[{Color:14,Pattern:\"cr\"}],id:\"minecraft:banner\",x:0,y:0,z:0}}"), shield.asFurnace().tag());
        Banner back = (Banner) roundTrip(Material.SHIELD, m).getBlockState();
        assertEquals(DyeColor.LIGHT_BLUE, back.getBaseColor());
        assertEquals(banner.getPatterns(), back.getPatterns());
    }

    @Test
    void blockDataOnAnyItem() throws Exception {
        BlockDataMeta m = meta(Material.OAK_STAIRS);
        assertFalse(m.hasBlockData());
        Stairs stairs = (Stairs) Material.OAK_STAIRS.createBlockData();
        stairs.setShape(Stairs.Shape.OUTER_LEFT);
        m.setBlockData(stairs);
        ItemStack stack = new ItemStack(Material.OAK_STAIRS);
        stack.setItemMeta(m);
        assertEquals(ItemTag.parse("{BlockStateTag:{facing:\"north\",half:\"bottom\",shape:\"outer_left\",waterlogged:\"false\"}}"), stack.asFurnace().tag());
        YamlConfiguration y = new YamlConfiguration();
        y.set("i", stack);
        YamlConfiguration read = new YamlConfiguration();
        read.loadFromString(y.saveToString());
        // Paper 1.20.1 은 설정 파일에서 읽을 때 "false" 를 byte 0 으로 바꾼다: 스택은 달라지지만 블록 데이터는 같다
        assertNotEquals(stack, read.getItemStack("i"));
        BlockDataMeta back = (BlockDataMeta) read.getItemStack("i").getItemMeta();
        assertEquals(Stairs.Shape.OUTER_LEFT, ((Stairs) back.getBlockData(Material.OAK_STAIRS)).getShape());
    }

    @Test
    void goatHorn() throws Exception {
        MusicInstrumentMeta horn = meta(Material.GOAT_HORN);
        horn.setInstrument(MusicInstrument.SING);
        assertEquals(MusicInstrument.SING, roundTrip(Material.GOAT_HORN, horn).getInstrument());
    }
}
