package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.configuration.serialization.ConfigurationSerialization;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.FoodComponent;
import org.bukkit.inventory.meta.components.ToolComponent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** ItemMeta food·tool 컴포넌트(Paper CraftFoodComponent·CraftToolComponent) — 기본값·왕복·검사·직렬화. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FoodToolComponentTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void defaultsAndRoundTrip() {
        ItemMeta meta = new ItemStack(Material.STICK).getItemMeta();
        assertFalse(meta.hasFood());
        FoodComponent def = meta.getFood();
        assertEquals(0, def.getNutrition());
        assertEquals(1.6f, def.getEatSeconds());
        assertNull(def.getUsingConvertsTo());
        assertTrue(def.getEffects().isEmpty());
        assertFalse(meta.hasFood(), "getFood 만으로는 컴포넌트가 생기지 않는다");

        def.setNutrition(6);
        def.setSaturation(2.5f);
        def.setCanAlwaysEat(true);
        def.setEatSeconds(0.8f);
        def.setUsingConvertsTo(new ItemStack(Material.BOWL));
        def.addEffect(new PotionEffect(PotionEffectType.SPEED, 200, 1), 0.5f);
        meta.setFood(def);
        assertTrue(meta.hasFood());
        FoodComponent back = meta.getFood();
        assertEquals(def, back);
        assertEquals(6, back.getNutrition());
        assertTrue(back.canAlwaysEat());
        assertEquals(Material.BOWL, back.getUsingConvertsTo().getType());
        assertEquals(1, back.getEffects().size());
        assertEquals(0.5f, back.getEffects().get(0).getProbability());
        assertEquals(PotionEffectType.SPEED, back.getEffects().get(0).getEffect().getType());

        ItemStack stack = new ItemStack(Material.STICK);
        stack.setItemMeta(meta);
        assertEquals(def, stack.getItemMeta().getFood());
        meta.setFood(null);
        assertFalse(meta.hasFood());
    }

    @Test
    void foodChecks() {
        FoodComponent f = new ItemStack(Material.STICK).getItemMeta().getFood();
        assertThrows(IllegalArgumentException.class, () -> f.setNutrition(-1));
        assertThrows(IllegalArgumentException.class, () -> f.setEatSeconds(0));
        assertThrows(IllegalArgumentException.class, () -> f.addEffect(new PotionEffect(PotionEffectType.SPEED, 10, 0), 1.5f));
        assertThrows(IllegalArgumentException.class, () -> f.setUsingConvertsTo(new ItemStack(Material.AIR)));
    }

    @Test
    void toolRulesAndChecks() {
        ItemMeta meta = new ItemStack(Material.STICK).getItemMeta();
        assertFalse(meta.hasTool());
        ToolComponent tool = meta.getTool();
        assertEquals(1f, tool.getDefaultMiningSpeed());
        assertEquals(1, tool.getDamagePerBlock());
        assertTrue(tool.getRules().isEmpty());

        tool.setDefaultMiningSpeed(2f);
        tool.setDamagePerBlock(3);
        tool.addRule(Material.STONE, 4f, true);
        tool.addRule(List.of(Material.DIRT, Material.GRASS_BLOCK), null, false);
        ToolComponent.ToolRule tagRule = tool.addRule(Tag.MINEABLE_PICKAXE, 8f, null);
        assertTrue(tagRule.getBlocks().contains(Material.STONE));
        assertThrows(IllegalArgumentException.class, () -> tool.addRule(Material.DIAMOND, 1f, null));
        assertThrows(IllegalArgumentException.class, () -> tool.addRule(Material.STONE, 0f, null));
        assertThrows(IllegalArgumentException.class, () -> tool.setDamagePerBlock(-1));

        meta.setTool(tool);
        ToolComponent back = meta.getTool();
        assertEquals(tool, back);
        assertEquals(3, back.getRules().size());
        assertEquals(4f, back.getRules().get(0).getSpeed());
        assertEquals(Boolean.TRUE, back.getRules().get(0).isCorrectForDrops());
        assertNull(back.getRules().get(1).getSpeed());
        assertTrue(back.getRules().get(2).getBlocks().contains(Material.IRON_ORE));
        assertTrue(back.removeRule(back.getRules().get(0)));
        assertEquals(2, back.getRules().size());
    }

    @Test
    void serializeRoundTrip() {
        ItemStack stack = new ItemStack(Material.STICK);
        ItemMeta meta = stack.getItemMeta();
        FoodComponent f = meta.getFood();
        f.setNutrition(4);
        f.addEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 0), 1f);
        meta.setFood(f);
        ToolComponent t = meta.getTool();
        t.addRule(Tag.MINEABLE_AXE, 5f, true);
        t.addRule(Material.COBWEB, null, true);
        meta.setTool(t);
        stack.setItemMeta(meta);

        Map<String, Object> map = stack.serialize();
        Map<String, Object> m = ((ItemMeta) map.get("meta")).serialize();
        assertInstanceOf(FoodComponent.class, m.get("food"));
        assertInstanceOf(ToolComponent.class, m.get("tool"));
        assertFalse(m.containsKey("unhandled"), "food·tool 은 전용 키로 직렬화한다");

        ItemStack read = ItemStack.deserialize(map);
        assertEquals(stack.getItemMeta(), read.getItemMeta());
        assertEquals(f, read.getItemMeta().getFood());
        assertEquals(t, read.getItemMeta().getTool());
        assertNotNull(ConfigurationSerialization.getClassByAlias("Food"));
        assertNotNull(ConfigurationSerialization.getClassByAlias("ToolRule"));
    }
}
