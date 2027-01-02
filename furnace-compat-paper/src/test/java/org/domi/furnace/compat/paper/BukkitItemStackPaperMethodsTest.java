package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/**
 * Paper 1.21.1 ItemStack 편의 메서드(of·empty·add·subtract·asQuantity·editMeta·설명·깃발·withType·removeEnchantments·번역 키·수리 재료·사용 시간)와
 * UnsafeValues 의 같은 창구. 값은 Paper 바이트코드(ItemStack·CraftItemStack·CraftMagicNumbers)와 바닐라 Item 재정의에서 옮겼다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitItemStackPaperMethodsTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        // 1.21.2 부터 수리 재료가 아이템 태그다. 데이터 팩 없는 시험 서버에는 태그가 안 걸려 있다
        if (org.domi.furnace.server.item.ItemContext.tagSet() == null) org.domi.furnace.server.item.ItemContext.installTags(org.domi.furnace.server.item.ItemContext.gameplayTags());
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void ofChecksItemAndAmount() {
        assertEquals(3, ItemStack.of(Material.STONE, 3).getAmount());
        assertEquals(1, ItemStack.of(Material.DIAMOND).getAmount());
        assertEquals("WATER isn't an item", assertThrows(IllegalArgumentException.class, () -> ItemStack.of(Material.WATER)).getMessage());
        assertEquals("amount must be greater than 0", assertThrows(IllegalArgumentException.class, () -> ItemStack.of(Material.STONE, 0)).getMessage());
        ItemStack air = ItemStack.of(Material.AIR, 5);
        assertTrue(air.isEmpty());
        assertEquals(0, air.getAmount());
        ItemStack empty = ItemStack.empty();
        assertEquals(Material.AIR, empty.getType());
        assertEquals(0, empty.getAmount());
    }

    @Test
    void legacyConstructors() {
        ItemStack s = new ItemStack(Material.DIAMOND_SWORD, 1, (short) 7);
        assertEquals(7, s.getDurability());
        assertEquals(7, ((Damageable) s.getItemMeta()).getDamage());
        assertEquals("Cannot get new data of Modern Material",
                assertThrows(IllegalArgumentException.class, () -> new ItemStack(Material.STONE, 1, (short) 0, (byte) 1)).getMessage());
        assertEquals("Material cannot be null", assertThrows(IllegalArgumentException.class, () -> new ItemStack(null, 1, (short) 0)).getMessage());
    }

    @Test
    void addSubtractAndQuantity() {
        ItemStack s = new ItemStack(Material.STONE, 60);
        assertSame(s, s.add(10));
        assertEquals(64, s.getAmount(), "최대 쌓기 개수에서 멈춘다");
        s.subtract(70);
        assertEquals(0, s.getAmount(), "0 아래로 안 내려간다");
        ItemStack t = new ItemStack(Material.STONE, 5);
        ItemStack one = t.asOne();
        assertEquals(1, one.getAmount());
        assertEquals(5, t.getAmount(), "사본이다");
        assertEquals(12, t.asQuantity(12).getAmount());
        assertEquals(6, t.add().getAmount());
        assertEquals(5, t.subtract().getAmount());
    }

    @Test
    void editMetaLoreAndFlags() {
        ItemStack s = new ItemStack(Material.DIAMOND_SWORD);
        assertNull(s.getLore());
        assertNull(s.lore());
        assertTrue(s.editMeta(m -> m.setDisplayName("x")));
        assertTrue(s.getItemMeta().hasDisplayName());
        assertFalse(s.editMeta(org.bukkit.inventory.meta.SkullMeta.class, m -> fail("칼은 머리 메타가 아니다")));
        s.setLore(List.of("a", "b"));
        assertEquals(List.of("a", "b"), s.getLore());
        assertEquals(2, s.lore().size());
        s.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        assertTrue(s.hasItemFlag(ItemFlag.HIDE_ENCHANTS), "1.21.5+ 숨김 표시는 tooltip_display 라 마법 부여가 없어도 남는다");
        s.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.SHARPNESS, 1);
        s.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        assertTrue(s.hasItemFlag(ItemFlag.HIDE_ENCHANTS));
        assertEquals(Set.of(ItemFlag.HIDE_ENCHANTS), s.getItemFlags());
        s.removeItemFlags(ItemFlag.HIDE_ENCHANTS);
        assertFalse(s.hasItemFlag(ItemFlag.HIDE_ENCHANTS));

        ItemStack air = ItemStack.empty();
        assertEquals(Set.of(), air.getItemFlags());
        assertFalse(air.hasItemFlag(ItemFlag.HIDE_ENCHANTS));
        assertEquals("Cannot set lore on AIR", assertThrows(IllegalStateException.class, () -> air.setLore(List.of("a"))).getMessage());
        assertEquals("Cannot add flags on AIR", assertThrows(IllegalStateException.class, () -> air.addItemFlags(ItemFlag.HIDE_ENCHANTS)).getMessage());
        assertEquals("Cannot remove flags on AIR", assertThrows(IllegalStateException.class, () -> air.removeItemFlags(ItemFlag.HIDE_ENCHANTS)).getMessage());
    }

    @Test
    void withTypeKeepsAmountAndComponents() {
        ItemStack s = new ItemStack(Material.IRON_SWORD, 2);
        s.addUnsafeEnchantment(Enchantment.SHARPNESS, 3);
        ItemStack d = s.withType(Material.DIAMOND_SWORD);
        assertEquals(Material.DIAMOND_SWORD, d.getType());
        assertEquals(2, d.getAmount());
        assertEquals(3, d.getEnchantmentLevel(Enchantment.SHARPNESS));
        assertEquals(Material.IRON_SWORD, s.getType(), "원본은 그대로");
        assertTrue(s.withType(Material.AIR).isEmpty());
    }

    @Test
    void removeEnchantmentsClearsPatch() {
        ItemStack s = new ItemStack(Material.DIAMOND_SWORD);
        s.addUnsafeEnchantment(Enchantment.SHARPNESS, 2);
        s.addUnsafeEnchantment(Enchantment.UNBREAKING, 1);
        s.removeEnchantments();
        assertTrue(s.getEnchantments().isEmpty());
        assertFalse(s.hasItemMeta(), "빈 마법 부여는 아이템 기본값이라 패치에서 빠진다");
    }

    @Test
    void translationKeysFollowStack() {
        assertEquals("item.minecraft.diamond", new ItemStack(Material.DIAMOND).getTranslationKey());
        assertEquals("block.minecraft.stone", new ItemStack(Material.STONE).translationKey());
        assertEquals("item.minecraft.potion", new ItemStack(Material.POTION).getTranslationKey());
        assertEquals("item.minecraft.splash_potion",
                withComponent("minecraft:splash_potion", "minecraft:potion_contents", "{potion:\"minecraft:long_swiftness\"}").getTranslationKey());
        assertEquals("item.minecraft.tipped_arrow",
                withComponent("minecraft:tipped_arrow", "minecraft:potion_contents", "{potion:\"minecraft:water\"}").getTranslationKey());
        assertEquals("item.minecraft.compass",
                withComponent("minecraft:compass", "minecraft:lodestone_tracker", "{tracked:0b}").getTranslationKey());
        assertEquals("item.minecraft.compass", new ItemStack(Material.COMPASS).getTranslationKey());
        assertEquals("item.minecraft.shield", withComponent("minecraft:shield", "minecraft:base_color", "\"red\"").getTranslationKey());
        assertEquals("block.minecraft.air", ItemStack.empty().getTranslationKey());

        var unsafe = Bukkit.getUnsafe();
        assertEquals("entity.minecraft.zombie", unsafe.getTranslationKey(EntityType.ZOMBIE));
        assertThrows(IllegalArgumentException.class, () -> unsafe.getTranslationKey(EntityType.UNKNOWN));
        assertEquals("item.minecraft.diamond", unsafe.getItemTranslationKey(Material.DIAMOND));
        assertNull(unsafe.getBlockTranslationKey(Material.DIAMOND));
        assertEquals("block.minecraft.stone", unsafe.getBlockTranslationKey(Material.STONE));
        assertEquals("attribute.name.max_health", unsafe.getTranslationKey(org.bukkit.attribute.Attribute.MAX_HEALTH));
    }

    @Test
    void repairMaterials() {
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        assertTrue(sword.isRepairableBy(new ItemStack(Material.DIAMOND)));
        assertFalse(sword.isRepairableBy(new ItemStack(Material.IRON_INGOT)));
        assertTrue(new ItemStack(Material.PHANTOM_MEMBRANE).canRepair(new ItemStack(Material.ELYTRA)));
        assertTrue(new ItemStack(Material.LEATHER_BOOTS).isRepairableBy(new ItemStack(Material.LEATHER)));
        assertFalse(new ItemStack(Material.STONE).isRepairableBy(new ItemStack(Material.STONE)));
        assertFalse(new ItemStack(Material.WATER).isRepairableBy(new ItemStack(Material.DIAMOND)), "아이템이 아니면 거짓");
    }

    @Test
    void useDuration() {
        assertEquals(32, new ItemStack(Material.BREAD).getMaxItemUseDuration());
        assertEquals(16, new ItemStack(Material.DRIED_KELP).getMaxItemUseDuration());
        assertEquals(72000, new ItemStack(Material.BOW).getMaxItemUseDuration());
        assertEquals(40, new ItemStack(Material.HONEY_BOTTLE).getMaxItemUseDuration());
        assertEquals(32, new ItemStack(Material.POTION).getMaxItemUseDuration());
        // 1.21.3 의 투척·잔류 물약은 consumable 이 없어 바닐라처럼 0(1.21.1 은 32)
        for (Material m : new Material[] {Material.SPLASH_POTION, Material.LINGERING_POTION}) assertEquals(0, new ItemStack(m).getMaxItemUseDuration(), "" + m);
        assertEquals(0, new ItemStack(Material.STONE).getMaxItemUseDuration());
        assertEquals(0, ItemStack.empty().getMaxItemUseDuration());
        assertEquals("This item requires an entity to determine the max use duration",
                assertThrows(UnsupportedOperationException.class, () -> new ItemStack(Material.CROSSBOW).getMaxItemUseDuration()).getMessage());
    }

    @Test
    void emptyStackAndSerializers() {
        var unsafe = Bukkit.getUnsafe();
        assertEquals(Material.AIR, unsafe.createEmptyStack().getType());
        assertSame(net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson(), unsafe.gsonComponentSerializer());
        assertSame(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection(), unsafe.legacyComponentSerializer());
        assertSame(net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText(), unsafe.plainTextSerializer());
        assertNotNull(unsafe.colorDownsamplingGsonComponentSerializer());
    }

    @Test
    void displayNames() {
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        var d = sword.displayName();
        assertTrue(d instanceof net.kyori.adventure.text.TranslatableComponent t && t.key().equals("chat.square_brackets"));
        assertEquals(net.kyori.adventure.text.format.NamedTextColor.WHITE, d.color());
        assertNotNull(d.hoverEvent(), "빈 스택이 아니면 show_item 호버");
        sword.addUnsafeEnchantment(Enchantment.SHARPNESS, 1);
        assertEquals(net.kyori.adventure.text.format.NamedTextColor.AQUA, sword.displayName().color());

        assertEquals("Diamond Sword", sword.getI18NDisplayName());
        sword.editMeta(m -> m.setDisplayName("Blade"));
        assertEquals("Diamond Sword", sword.getI18NDisplayName(), "붙인 이름은 보지 않는다");
        assertEquals("Lingering Potion of Swiftness",
                withComponent("minecraft:lingering_potion", "minecraft:potion_contents", "{potion:\"minecraft:strong_swiftness\"}").getI18NDisplayName());
        assertEquals("Air", ItemStack.empty().getI18NDisplayName());
        assertNull(ItemStack.empty().displayName().hoverEvent());
        assertNotSame(sword, sword.ensureServerConversions());
    }

    @Test
    void hoverEventsCarryComponents() {
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD, 2);
        sword.setDurability((short) 5);
        var hover = sword.asHoverEvent();
        var show = hover.value();
        assertEquals("minecraft:diamond_sword", show.item().asString());
        assertEquals(2, show.count());
        var damage = show.dataComponents().get(net.kyori.adventure.key.Key.key("minecraft:damage"));
        assertTrue(damage instanceof net.kyori.adventure.text.serializer.gson.GsonDataComponentValue g && g.element().getAsInt() == 5, String.valueOf(damage));
        assertEquals(7, sword.asHoverEvent(s -> s.count(7)).value().count(), "op 로 고친다");

        var shown = sword.displayName().hoverEvent();
        assertNotNull(shown);
        var item = (net.kyori.adventure.text.event.HoverEvent.ShowItem) shown.value();
        assertTrue(item.dataComponents().containsKey(net.kyori.adventure.key.Key.key("minecraft:damage")), "표시 이름 호버도 컴포넌트를 싣는다");
    }

    private static ItemStack withComponent(String item, String component, String snbt) {
        return CompatItems.copyOf(new org.domi.furnace.api.item.ItemStack(item, 1, Map.of(component, snbt), Set.of()));
    }
}
