package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.craftbukkit.inventory.CraftItemFactory;
import org.bukkit.craftbukkit.inventory.SerializableMeta;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemFactory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.domi.furnace.api.item.DyedColor;
import org.domi.furnace.api.item.ItemComponents;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** T-141 E11: 아이템 종류별 메타 하위 형(MetaKind)·ItemFactory·가죽 방어구 메타. 원문 기준은 Paper 1.21.1 CraftItemFactory·CraftMetaLeatherArmor. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ItemMetaKindsTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    static final ItemFactory FACTORY = CraftItemFactory.instance();

    // ------------------------------------------------------------------ 종류 선택

    /**
     * T-264 P2b: 재료마다 메타 클래스가 Paper 관측표(itemmeta.*)와 같다. 아직 없는 종류(CraftMetaSpawnEgg·CraftMetaBlockState …)는 일반
     * CraftMetaItem 이어야 하고(다른 종류로 잘못 가지 않는다) 대기로 센다.
     */
    @Test
    void metaClassesMatchPaperObservation() throws Exception {
        String base = "org.bukkit.craftbukkit.inventory.";
        java.util.Set<String> done = java.util.Set.of(base + "CraftMetaItem", base + "CraftMetaArmor", base + "CraftMetaColorableArmor",
                base + "CraftMetaLeatherArmor", base + "CraftMetaSkull", base + "CraftMetaBanner", base + "CraftMetaMap", base + "CraftMetaPotion",
                base + "CraftMetaFirework", base + "CraftMetaCharge", base + "CraftMetaBook", base + "CraftMetaBookSigned", base + "CraftMetaKnowledgeBook",
                base + "CraftMetaEnchantedBook", base + "CraftMetaBundle", base + "CraftMetaCompass", base + "CraftMetaCrossbow",
                base + "CraftMetaSuspiciousStew", base + "CraftMetaSpawnEgg", base + "CraftMetaTropicalFishBucket", base + "CraftMetaAxolotlBucket",
                base + "CraftMetaOminousBottle", base + "CraftMetaArmorStand", base + "CraftMetaMusicInstrument", base + "CraftMetaBlockState", base + "CraftMetaShield");
        java.util.List<String> wrong = new java.util.ArrayList<>();
        java.util.Map<String, Integer> pending = new java.util.TreeMap<>();
        int matched = 0;
        try (var in = ItemMetaKindsTest.class.getResourceAsStream("/craft-identity-paper-1.21.8.tsv")) {
            for (String line : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
                if (!line.startsWith("itemmeta.")) continue;
                String[] t = line.split("\t");
                if (t[0].endsWith(".pdc")) continue;
                Material m = Material.matchMaterial(t[0].substring("itemmeta.".length()));
                if (m == null) {
                    wrong.add(t[0] + ": no material");
                    continue;
                }
                ItemMeta meta = FACTORY.getItemMeta(m);
                String got = meta == null ? "null" : meta.getClass().getName();
                if (done.contains(t[1])) {
                    if (t[1].equals(got)) matched++;
                    else wrong.add(t[0] + ": paper=" + t[1] + " furnace=" + got);
                } else if (got.equals(base + "CraftMetaItem")) {
                    pending.merge(t[1], 1, Integer::sum);
                } else {
                    wrong.add(t[0] + ": paper=" + t[1] + " furnace=" + got);
                }
            }
        }
        assertEquals(java.util.List.of(), wrong);
        assertTrue(matched > 1100, "matched " + matched + ", pending " + pending);
    }

    @Test
    void factoryIsReachableFromBukkitAndServer() {
        assertSame(FACTORY, Bukkit.getItemFactory());
        assertSame(FACTORY, Bukkit.getServer().getItemFactory());
    }

    @Test
    void leatherArmorItemsGetLeatherMeta() {
        for (Material m : new Material[] {Material.LEATHER_HELMET, Material.LEATHER_CHESTPLATE, Material.LEATHER_LEGGINGS, Material.LEATHER_BOOTS,
                Material.LEATHER_HORSE_ARMOR, Material.WOLF_ARMOR}) {
            assertInstanceOf(LeatherArmorMeta.class, new ItemStack(m).getItemMeta(), m + " 의 메타는 LeatherArmorMeta");
            assertInstanceOf(LeatherArmorMeta.class, FACTORY.getItemMeta(m), m + " 공장 메타");
        }
        for (Material m : new Material[] {Material.STONE, Material.DIAMOND_HELMET, Material.LEATHER, Material.DIAMOND_SWORD, Material.WATER}) {
            ItemMeta meta = FACTORY.getItemMeta(m);
            assertNotNull(meta, m.name());
            assertFalse(meta instanceof LeatherArmorMeta, m + " 은 일반 메타");
        }
    }

    @Test
    void airHasNoMeta() {
        assertNull(new ItemStack(Material.AIR).getItemMeta());
        assertNull(FACTORY.getItemMeta(Material.AIR));
        assertNull(FACTORY.asMetaFor(FACTORY.getItemMeta(Material.STONE), Material.AIR));
        assertFalse(FACTORY.isApplicable(FACTORY.getItemMeta(Material.STONE), Material.AIR));
        assertThrows(IllegalArgumentException.class, () -> FACTORY.getItemMeta(null));
    }

    @Test
    void nonItemMaterialGetsAPlainMeta() {
        ItemMeta water = FACTORY.getItemMeta(Material.WATER);
        assertNotNull(water);
        assertFalse(FACTORY.isApplicable(water, Material.WATER), "아이템이 아닌 재료에는 붙일 수 없다");
    }

    // ------------------------------------------------------------------ 가죽 방어구 메타

    @Test
    void leatherColorDefaultsAndRoundTripsThroughTheStack() {
        ItemStack boots = new ItemStack(Material.LEATHER_BOOTS);
        LeatherArmorMeta meta = (LeatherArmorMeta) boots.getItemMeta();
        assertEquals(Color.fromRGB(0xA06540), meta.getColor());
        assertEquals(FACTORY.getDefaultLeatherColor(), meta.getColor());
        assertFalse(meta.isDyed());

        meta.setColor(Color.fromRGB(0x112233));
        assertTrue(meta.isDyed());
        assertTrue(boots.setItemMeta(meta));
        assertEquals(new DyedColor(0x112233, true), boots.asFurnace().get(ItemComponents.DYED_COLOR));

        LeatherArmorMeta back = (LeatherArmorMeta) boots.getItemMeta();
        assertEquals(Color.fromRGB(0x112233), back.getColor());
        assertTrue(back.isDyed());
        assertEquals(meta, back);

        back.setColor(null);
        assertFalse(back.isDyed());
        assertEquals(FACTORY.getDefaultLeatherColor(), back.getColor());
        assertTrue(boots.setItemMeta(back));
        assertNull(boots.asFurnace().get(ItemComponents.DYED_COLOR));
    }

    @Test
    void leatherColorDropsAlphaAndMasksHighBits() {
        LeatherArmorMeta meta = (LeatherArmorMeta) FACTORY.getItemMeta(Material.LEATHER_HELMET);
        meta.setColor(Color.fromARGB(0x40, 0x11, 0x22, 0x33));
        assertEquals(Color.fromRGB(0x112233), meta.getColor());
    }

    @Test
    void hideDyeFlagIsWrittenIntoTheComponent() {
        ItemStack chest = new ItemStack(Material.LEATHER_CHESTPLATE);
        LeatherArmorMeta meta = (LeatherArmorMeta) chest.getItemMeta();
        meta.setColor(Color.RED);
        meta.addItemFlags(ItemFlag.HIDE_DYE);
        chest.setItemMeta(meta);
        assertEquals(new DyedColor(0xFF0000, false), chest.asFurnace().get(ItemComponents.DYED_COLOR));
        assertTrue(chest.getItemMeta().hasItemFlag(ItemFlag.HIDE_DYE));
    }

    @Test
    void cloneKeepsTheSubtypeAndIsIndependent() {
        LeatherArmorMeta meta = (LeatherArmorMeta) FACTORY.getItemMeta(Material.LEATHER_HELMET);
        meta.setColor(Color.BLUE);
        LeatherArmorMeta copy = meta.clone();
        assertNotSame(meta, copy);
        assertEquals(meta, copy);
        assertEquals(meta.hashCode(), copy.hashCode());
        copy.setColor(Color.GREEN);
        assertEquals(Color.BLUE, meta.getColor());
        assertFalse(meta.equals(copy));
    }

    // ------------------------------------------------------------------ setItemMeta 규칙

    @Test
    void metaOfAnotherKindIsRejectedWithoutChange() {
        LeatherArmorMeta meta = (LeatherArmorMeta) FACTORY.getItemMeta(Material.LEATHER_HELMET);
        meta.setColor(Color.RED);
        ItemStack stone = new ItemStack(Material.STONE);
        assertFalse(stone.setItemMeta(meta), "가죽 메타는 돌에 붙지 않는다");
        assertFalse(stone.hasItemMeta());
        assertFalse(new ItemStack(Material.LEATHER_HORSE_ARMOR).setItemMeta(meta),
                "투구의 메타(Paper ColorableArmorMeta)는 말 갑옷에 붙지 않는다");
        LeatherArmorMeta horse = (LeatherArmorMeta) FACTORY.getItemMeta(Material.LEATHER_HORSE_ARMOR);
        horse.setColor(Color.RED);
        ItemStack helmet = new ItemStack(Material.LEATHER_HELMET);
        assertTrue(helmet.setItemMeta(horse), "말 갑옷의 메타(Paper LeatherArmorMeta)는 가죽 방어구에도 붙는다");
        assertEquals(Color.RED, ((LeatherArmorMeta) helmet.getItemMeta()).getColor(), "같은 컴포넌트라 색이 따라온다");
        assertEquals("COLORABLE_ARMOR", helmet.getItemMeta().serialize().get("meta-type"));
    }

    @Test
    void plainMetaIsAdaptedToTheStackKind() {
        ItemMeta plain = FACTORY.getItemMeta(Material.STONE);
        plain.setDisplayName("hello");
        ItemStack boots = new ItemStack(Material.LEATHER_BOOTS);
        assertTrue(boots.setItemMeta(plain));
        assertInstanceOf(LeatherArmorMeta.class, boots.getItemMeta());
        assertEquals("hello", boots.getItemMeta().getDisplayName());
    }

    @Test
    void emptyMetaClearsTheStack() {
        ItemStack boots = new ItemStack(Material.LEATHER_BOOTS);
        LeatherArmorMeta meta = (LeatherArmorMeta) boots.getItemMeta();
        meta.setColor(Color.RED);
        boots.setItemMeta(meta);
        assertTrue(boots.hasItemMeta());
        assertTrue(boots.setItemMeta(boots.getItemMeta().getClass().cast(FACTORY.getItemMeta(Material.LEATHER_BOOTS))));
        assertFalse(boots.hasItemMeta(), "빈 메타를 넣으면 컴포넌트가 모두 지워진다");
    }

    @Test
    void foreignMetaIsRejected() {
        ItemMeta foreign = (ItemMeta) java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {ItemMeta.class}, (p, m, a) -> null);
        assertThrows(IllegalArgumentException.class, () -> new ItemStack(Material.STONE).setItemMeta(foreign));
        assertThrows(IllegalArgumentException.class, () -> FACTORY.isApplicable(foreign, Material.STONE));
        assertThrows(IllegalArgumentException.class, () -> FACTORY.asMetaFor(foreign, Material.STONE));
        assertThrows(IllegalArgumentException.class, () -> FACTORY.equals(foreign, FACTORY.getItemMeta(Material.STONE)));
    }

    // ------------------------------------------------------------------ ItemFactory

    @Test
    void factoryApplicabilityAndEquals() {
        ItemMeta leather = FACTORY.getItemMeta(Material.LEATHER_HELMET);
        ItemMeta plain = FACTORY.getItemMeta(Material.STONE);
        assertTrue(FACTORY.isApplicable(leather, Material.LEATHER_BOOTS));
        assertFalse(FACTORY.isApplicable(leather, Material.LEATHER_HORSE_ARMOR), "방어구용(ColorableArmor) 메타는 말 갑옷에 붙지 않는다");
        assertTrue(FACTORY.isApplicable(FACTORY.getItemMeta(Material.LEATHER_HORSE_ARMOR), Material.LEATHER_BOOTS));
        assertFalse(FACTORY.isApplicable(leather, Material.STONE));
        assertTrue(FACTORY.isApplicable(plain, Material.LEATHER_BOOTS), "일반 메타는 어떤 아이템에도 붙는다");
        assertFalse(FACTORY.isApplicable(plain, (ItemStack) null));
        assertFalse(FACTORY.isApplicable(null, Material.STONE));
        assertTrue(FACTORY.isApplicable(leather, new ItemStack(Material.LEATHER_CHESTPLATE)));

        assertTrue(FACTORY.equals(null, null));
        assertTrue(FACTORY.equals(plain, null), "빈 메타는 null 과 같다");
        assertTrue(FACTORY.equals(null, leather));
        plain.setDisplayName("x");
        assertFalse(FACTORY.equals(plain, null));
        assertFalse(FACTORY.equals(null, plain));
        assertTrue(FACTORY.equals(plain, plain.clone()));
    }

    @Test
    void asMetaForKeepsOrDropsKindSpecificData() {
        LeatherArmorMeta leather = (LeatherArmorMeta) FACTORY.getItemMeta(Material.LEATHER_HELMET);
        leather.setColor(Color.RED);
        leather.setDisplayName("n");
        assertSame(leather, FACTORY.asMetaFor(leather, Material.LEATHER_BOOTS), "같은 종류면 같은 객체");
        assertNotSame(leather, FACTORY.asMetaFor(leather, Material.LEATHER_HORSE_ARMOR), "종류가 다르면 새 메타");
        ItemMeta plain = FACTORY.asMetaFor(leather, Material.STONE);
        assertFalse(plain instanceof LeatherArmorMeta);
        assertEquals("n", plain.getDisplayName(), "공통 값은 따라온다");
        assertNull(ItemMetaBridge.putInto(plain, new org.domi.furnace.api.item.ItemStack("minecraft:stone", 1)).get(ItemComponents.DYED_COLOR), "종류별 값은 버려진다");
        ItemMeta again = FACTORY.asMetaFor(FACTORY.getItemMeta(Material.STONE), Material.STONE);
        assertNotNull(again);
    }

    @Test
    void spawnEggLookup() {
        assertEquals(Material.ZOMBIE_SPAWN_EGG, FACTORY.getSpawnEgg(EntityType.ZOMBIE));
        assertNull(FACTORY.getSpawnEgg(EntityType.UNKNOWN));
        assertNull(FACTORY.getSpawnEgg(EntityType.PLAYER));
        assertNull(FACTORY.getSpawnEgg(null));
    }

    @Test
    void ensureServerConversionsCopies() {
        ItemStack s = new ItemStack(Material.STONE, 3);
        ItemStack c = FACTORY.ensureServerConversions(s);
        assertNotSame(s, c);
        assertEquals(s, c);
    }

    @Test
    void notYetSupportedMethodsSayWhy() {
        assertThrows(UnsupportedFeature.class, () -> FACTORY.createItemStack("minecraft:stone"));
    }

    /** 마법부여대처럼 고른다: 책은 마법 부여된 책이 되고, enchantWithLevels 는 있던 마법 부여를 먼저 지운다. 같은 난수 씨앗이면 같은 결과다. */
    @Test
    void enchantingByLevelWorks() throws Exception {
        java.nio.file.Path vanilla = java.nio.file.Path.of("../tools/vanilla-data/server-" + org.domi.furnace.api.GameVersion.MINECRAFT);
        org.junit.jupiter.api.Assumptions.assumeTrue(java.nio.file.Files.isDirectory(vanilla.resolve("data/minecraft/loot_table")), "로컬 바닐라 데이터 없음");
        var ld = org.domi.furnace.server.world.storage.LevelData.create("world", 1234L, true, false, org.domi.furnace.server.world.GameMode.SURVIVAL, false,
                org.domi.furnace.server.world.Difficulty.EASY, java.util.List.of("vanilla"), java.util.List.of());
        server.internals().dataPacks(org.domi.furnace.server.data.DataPackManager.start(vanilla, java.nio.file.Files.createTempDirectory("ench-dp"), ld,
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + org.domi.furnace.api.GameVersion.RESOURCE_TAG + ".txt"), true,
                java.util.List.of("vanilla"), java.util.List.of()));
        ItemStack book = FACTORY.enchantWithLevels(new ItemStack(Material.BOOK), 30, false, new java.util.Random(1));
        assertEquals(Material.ENCHANTED_BOOK, book.getType());
        assertFalse(((org.bukkit.inventory.meta.EnchantmentStorageMeta) book.getItemMeta()).getStoredEnchants().isEmpty());

        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        sword.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.PROTECTION, 9);
        ItemStack done = FACTORY.enchantWithLevels(sword, 30, false, new java.util.Random(7));
        assertFalse(done.getEnchantments().isEmpty());
        assertFalse(done.containsEnchantment(org.bukkit.enchantments.Enchantment.PROTECTION));
        assertEquals(done, FACTORY.enchantWithLevels(sword, 30, false, new java.util.Random(7)));
        assertFalse(FACTORY.enchantItem(new ItemStack(Material.DIAMOND_SWORD), 30, false).getEnchantments().isEmpty());

        assertThrows(IllegalArgumentException.class, () -> FACTORY.enchantWithLevels(sword, 31, false, new java.util.Random()));
        assertThrows(IllegalArgumentException.class, () -> FACTORY.enchantItem(new ItemStack(Material.AIR), 10, false));
    }

    // ------------------------------------------------------------------ 직렬화

    @Test
    void leatherMetaSerializesWithPaperKeys() {
        ItemStack boots = new ItemStack(Material.LEATHER_BOOTS);
        LeatherArmorMeta meta = (LeatherArmorMeta) boots.getItemMeta();
        meta.setColor(Color.fromRGB(0x112233));
        meta.setDisplayName("§bdyed");
        boots.setItemMeta(meta);

        Map<String, Object> map = boots.getItemMeta().serialize();
        assertEquals("COLORABLE_ARMOR", map.get("meta-type"));
        assertEquals("meta-type", map.keySet().iterator().next());
        assertEquals(Color.fromRGB(0x112233), map.get("color"));
        assertFalse(map.containsKey("unhandled"), "염색 색은 전용 키로만(unhandled 에 또 넣지 않는다)");
    }

    @Test
    void defaultColoredLeatherIsNotWritten() {
        LeatherArmorMeta meta = (LeatherArmorMeta) FACTORY.getItemMeta(Material.LEATHER_HELMET);
        meta.setColor(FACTORY.getDefaultLeatherColor());
        meta.setDisplayName("n");
        assertFalse(meta.serialize().containsKey("color"), "Paper 는 기본 가죽 색과 같으면 적지 않는다");
        assertFalse(meta.serialize().containsKey("unhandled"));
    }

    @Test
    void leatherMetaReadsAPaperMap() throws Throwable {
        Map<String, Object> paper = new LinkedHashMap<>();
        paper.put("meta-type", "COLORABLE_ARMOR");
        paper.put("color", Color.fromRGB(0xAA0011));
        paper.put("ItemFlags", java.util.List.of("HIDE_DYE"));
        ItemMeta meta = SerializableMeta.deserialize(paper);
        LeatherArmorMeta leather = assertInstanceOf(LeatherArmorMeta.class, meta);
        assertEquals(Color.fromRGB(0xAA0011), leather.getColor());
        assertTrue(leather.hasItemFlag(ItemFlag.HIDE_DYE));

        ItemStack helmet = new ItemStack(Material.LEATHER_HELMET);
        assertTrue(helmet.setItemMeta(meta));
        assertEquals(new DyedColor(0xAA0011, false), helmet.asFurnace().get(ItemComponents.DYED_COLOR));
        assertEquals(leather, helmet.getItemMeta());
    }

    @Test
    void leatherItemRoundTripsThroughYaml() {
        ItemStack chest = new ItemStack(Material.LEATHER_CHESTPLATE);
        LeatherArmorMeta meta = (LeatherArmorMeta) chest.getItemMeta();
        meta.setColor(Color.fromRGB(0x336699));
        meta.addItemFlags(ItemFlag.HIDE_DYE);
        chest.setItemMeta(meta);

        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("item", chest);
        String text = yaml.saveToString();
        assertTrue(text.contains("meta-type: COLORABLE_ARMOR"), text);

        YamlConfiguration read = new YamlConfiguration();
        try {
            read.loadFromString(text);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        ItemStack back = read.getItemStack("item");
        assertEquals(chest, back);
        assertEquals(new DyedColor(0x336699, false), back.asFurnace().get(ItemComponents.DYED_COLOR));
        assertInstanceOf(LeatherArmorMeta.class, back.getItemMeta());
    }

    @Test
    void metaTypesWeDoNotHaveYetStillReadAsPlainMeta() throws Throwable {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("meta-type", "BOOK");
        m.put("display-name", "\"Book\"");
        ItemMeta meta = SerializableMeta.deserialize(m);
        assertFalse(meta instanceof LeatherArmorMeta);
        assertEquals("Book", meta.getDisplayName());
    }

    // ------------------------------------------------------------------ COLORABLE_ARMOR(방어구) 와 LEATHER_ARMOR(말 갑옷)

    static final Material[] COLORABLE = {Material.LEATHER_HELMET, Material.LEATHER_CHESTPLATE, Material.LEATHER_LEGGINGS, Material.LEATHER_BOOTS, Material.WOLF_ARMOR};

    @Test
    void metaTypeNamesFollowPaper() {
        for (Material m : COLORABLE) {
            assertEquals("COLORABLE_ARMOR", dyed(m).getItemMeta().serialize().get("meta-type"), m.name());
        }
        assertEquals("LEATHER_ARMOR", dyed(Material.LEATHER_HORSE_ARMOR).getItemMeta().serialize().get("meta-type"));
    }

    static ItemStack dyed(Material m) {
        ItemStack s = new ItemStack(m);
        LeatherArmorMeta meta = (LeatherArmorMeta) s.getItemMeta();
        meta.setColor(Color.fromRGB(0x123456));
        s.setItemMeta(meta);
        return s;
    }

    @Test
    void paperColorableArmorMapKeepsTheColor() throws Throwable {
        Map<String, Object> paper = new LinkedHashMap<>();
        paper.put("meta-type", "COLORABLE_ARMOR");
        paper.put("color", Color.fromRGB(0xAA0011));
        for (Material m : COLORABLE) {
            ItemMeta meta = SerializableMeta.deserialize(paper);
            LeatherArmorMeta leather = assertInstanceOf(LeatherArmorMeta.class, meta);
            assertEquals(Color.fromRGB(0xAA0011), leather.getColor());
            ItemStack stack = new ItemStack(m);
            assertTrue(stack.setItemMeta(meta), m.name());
            assertEquals(new DyedColor(0xAA0011, true), stack.asFurnace().get(ItemComponents.DYED_COLOR), m.name());
        }
        // 말 갑옷에는 방어구용 메타가 붙지 않는다(Paper)
        assertFalse(new ItemStack(Material.LEATHER_HORSE_ARMOR).setItemMeta(SerializableMeta.deserialize(paper)));
        Map<String, Object> horse = new LinkedHashMap<>(paper);
        horse.put("meta-type", "LEATHER_ARMOR");
        ItemStack horseArmor = new ItemStack(Material.LEATHER_HORSE_ARMOR);
        assertTrue(horseArmor.setItemMeta(SerializableMeta.deserialize(horse)));
        assertEquals(Color.fromRGB(0xAA0011), ((LeatherArmorMeta) horseArmor.getItemMeta()).getColor());
    }

    @Test
    void everyDyeableItemRoundTripsThroughYaml() throws Exception {
        for (Material m : new Material[] {Material.LEATHER_HELMET, Material.LEATHER_CHESTPLATE, Material.LEATHER_LEGGINGS, Material.LEATHER_BOOTS,
                Material.WOLF_ARMOR, Material.LEATHER_HORSE_ARMOR}) {
            ItemStack stack = dyed(m);
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.set("item", stack);
            String text = yaml.saveToString();
            assertTrue(text.contains("meta-type: " + (m == Material.LEATHER_HORSE_ARMOR ? "LEATHER_ARMOR" : "COLORABLE_ARMOR")), text);
            YamlConfiguration read = new YamlConfiguration();
            read.loadFromString(text);
            ItemStack back = read.getItemStack("item");
            assertEquals(stack, back, m.name());
            assertEquals(Color.fromRGB(0x123456), ((LeatherArmorMeta) back.getItemMeta()).getColor(), m.name());
        }
    }
}
