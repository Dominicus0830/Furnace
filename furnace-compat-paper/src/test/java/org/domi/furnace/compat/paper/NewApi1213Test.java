package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.domi.furnace.api.registry.PaintingVariant;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** 1.21.3 에 새로 생긴 Bukkit·Paper API. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NewApi1213Test {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void itemMetaComponentsRoundTrip() {
        ItemStack item = new ItemStack(Material.STICK);
        ItemMeta m = item.getItemMeta();
        assertFalse(m.hasItemModel());
        assertFalse(m.hasEnchantable());
        m.setItemModel(NamespacedKey.fromString("test:model"));
        m.setTooltipStyle(NamespacedKey.fromString("test:tip"));
        m.setEnchantable(7);
        m.setGlider(true);
        var eq = m.getEquippable();
        eq.setSlot(EquipmentSlot.HEAD);
        m.setEquippable(eq);
        var cooldown = m.getUseCooldown();
        cooldown.setCooldownSeconds(2.5f);
        cooldown.setCooldownGroup(NamespacedKey.fromString("test:group"));
        m.setUseCooldown(cooldown);
        item.setItemMeta(m);

        ItemMeta back = item.getItemMeta();
        assertEquals("test:model", back.getItemModel().toString());
        assertEquals("test:tip", back.getTooltipStyle().toString());
        assertEquals(7, back.getEnchantable());
        assertTrue(back.isGlider());
        assertEquals(EquipmentSlot.HEAD, back.getEquippable().getSlot());
        assertEquals(2.5f, back.getUseCooldown().getCooldownSeconds());

        ItemStack copy = ItemStack.deserialize(item.serialize());
        assertEquals(back, copy.getItemMeta());
    }

    @Test
    void paintingVariantEntryKeepsValues() {
        var builder = new io.papermc.paper.registry.data.PaperPaintingVariantRegistryEntry.PaperBuilder();
        assertThrows(IllegalStateException.class, builder::toDefinition);
        builder.width(2).height(3).assetId(Key.key("test:art")).title(Component.text("t"));
        PaintingVariant v = builder.toDefinition();
        assertEquals(new io.papermc.paper.registry.data.PaperPaintingVariantRegistryEntry(v).title(), Component.text("t"));
        assertEquals("test:art", v.assetId());
        assertThrows(IllegalArgumentException.class, () -> builder.width(17));
    }

    @Test
    void creakingShakeEffect() {
        assertEquals((byte) 66, org.bukkit.EntityEffect.SHAKE.getData());
    }

    @Test
    void typeConstantsMatchRegistry() throws Exception {
        for (Class<?> type : new Class<?>[] {org.bukkit.inventory.ItemType.class, org.bukkit.block.BlockType.class}) {
            int count = 0;
            for (var f : type.getFields()) {
                if (!java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                org.bukkit.Keyed value = (org.bukkit.Keyed) f.get(null);
                assertEquals("minecraft:" + f.getName().toLowerCase(java.util.Locale.ROOT), value.getKey().toString());
                var registry = type == org.bukkit.inventory.ItemType.class ? org.bukkit.Registry.ITEM : org.bukkit.Registry.BLOCK;
                assertSame(registry.get(value.getKey()), value);
                count++;
            }
            assertTrue(count > 1000, type.getSimpleName() + " " + count);
        }
    }

    @Test
    void transmuteRecipeRoundTrips() {
        NamespacedKey key = NamespacedKey.fromString("test:transmute");
        var recipe = new org.bukkit.inventory.TransmuteRecipe(key, Material.DIAMOND_SWORD,
                new org.bukkit.inventory.RecipeChoice.MaterialChoice(Material.IRON_SWORD), new org.bukkit.inventory.RecipeChoice.MaterialChoice(Material.DIAMOND));
        var back = assertInstanceOf(org.bukkit.craftbukkit.inventory.CraftTransmuteRecipe.class, CompatRecipes.toBukkit(key.toString(), CompatRecipes.toApi(recipe)));
        assertEquals(Material.DIAMOND_SWORD, back.getResult().getType());
        assertEquals(recipe.getInput(), back.getInput());
        assertEquals(recipe.getMaterial(), back.getMaterial());
    }

    @Test
    void typedKeyIsAKey() {
        var key = io.papermc.paper.registry.TypedKey.create(io.papermc.paper.registry.RegistryKey.ITEM, Key.key("minecraft:stick"));
        assertEquals("minecraft:stick", key.asString());
        assertEquals("stick", key.value());
    }
}
