package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionData;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.domi.furnace.api.item.ItemTag;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** PotionMeta(Paper CraftMetaPotion) — 기본 물약(PotionData)·사용자 효과·색·직렬화 왕복. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PotionMetaTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void potionItemsGetPotionMeta() {
        for (Material m : new Material[]{Material.POTION, Material.SPLASH_POTION, Material.LINGERING_POTION, Material.TIPPED_ARROW}) {
            assertInstanceOf(PotionMeta.class, new ItemStack(m).getItemMeta(), m.name());
        }
        assertFalse(new ItemStack(Material.STONE).getItemMeta() instanceof PotionMeta);
    }

    @Test
    void baseEffectsAndColor() {
        ItemStack s = new ItemStack(Material.POTION);
        PotionMeta m = (PotionMeta) s.getItemMeta();
        assertEquals(new PotionData(PotionType.UNCRAFTABLE), m.getBasePotionData(), "물약 종류가 없으면 UNCRAFTABLE");
        PotionData strongSwiftness = new PotionData(PotionType.SPEED, false, true);
        m.setBasePotionData(strongSwiftness);
        assertEquals(strongSwiftness, m.getBasePotionData());
        assertThrows(IllegalArgumentException.class, () -> m.setBasePotionData(null));

        PotionEffect speed = new PotionEffect(PotionEffectType.SPEED, 200, 1);
        PotionEffect jump = new PotionEffect(PotionEffectType.JUMP, 100, 0, false, false, false);
        assertTrue(m.addCustomEffect(speed, false));
        assertFalse(m.addCustomEffect(speed, true), "같은 효과는 바뀐 게 없다");
        assertFalse(m.addCustomEffect(speed.withDuration(5), false), "덮어쓰지 않는다");
        assertTrue(m.addCustomEffect(jump, false));
        assertTrue(m.setMainEffect(PotionEffectType.JUMP));
        assertEquals(PotionEffectType.JUMP, m.getCustomEffects().get(0).getType());
        assertFalse(m.setMainEffect(PotionEffectType.JUMP));
        assertTrue(m.removeCustomEffect(PotionEffectType.SPEED));
        assertTrue(m.hasCustomEffect(PotionEffectType.JUMP));
        assertFalse(m.getCustomEffects().get(0).hasParticles());

        m.setColor(Color.fromRGB(0x112233));
        s.setItemMeta(m);
        assertEquals(ItemTag.parse("{CustomPotionColor:1122867,CustomPotionEffects:[{Ambient:0b,Amplifier:0b,Duration:100,Id:8b,ShowIcon:0b,ShowParticles:0b}],"
                + "Potion:\"minecraft:strong_swiftness\"}"), s.asFurnace().tag());

        PotionMeta back = (PotionMeta) s.getItemMeta();
        assertEquals(strongSwiftness, back.getBasePotionData());
        assertEquals(Color.fromRGB(0x112233), back.getColor());
        assertEquals(jump, back.getCustomEffects().get(0));
        assertTrue(back.clearCustomEffects());
        assertFalse(back.clearCustomEffects());
        back.setColor(null);
        assertFalse(back.hasColor());
    }

    @Test
    @SuppressWarnings("unchecked")
    void serializesAndComesBack() {
        ItemStack s = new ItemStack(Material.SPLASH_POTION);
        PotionMeta m = (PotionMeta) s.getItemMeta();
        m.setBasePotionData(new PotionData(PotionType.WATER));
        m.addCustomEffect(new PotionEffect(PotionEffectType.SPEED, 20, 0), true);
        s.setItemMeta(m);
        Map<String, Object> ser = s.serialize();
        ItemStack back = ItemStack.deserialize(ser);
        PotionMeta bm = (PotionMeta) back.getItemMeta();
        assertEquals(new PotionData(PotionType.WATER), bm.getBasePotionData());
        assertEquals(1, bm.getCustomEffects().size());
        assertEquals("POTION", ((org.bukkit.inventory.meta.ItemMeta) ser.get("meta")).serialize().get("meta-type"));
    }
}
