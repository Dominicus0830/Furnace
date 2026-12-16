package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** PotionMeta(Paper CraftMetaPotion) — 종류·사용자 효과·색·이름·옛 PotionData·직렬화 왕복. */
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
    void typeEffectsColorAndName() {
        ItemStack s = new ItemStack(Material.POTION);
        PotionMeta m = (PotionMeta) s.getItemMeta();
        assertFalse(m.hasBasePotionType());
        assertNull(m.getBasePotionType());
        m.setBasePotionType(PotionType.STRONG_SWIFTNESS);
        assertEquals(PotionType.STRONG_SWIFTNESS, m.getBasePotionType());
        assertTrue(m.getBasePotionData().isUpgraded());
        assertEquals(PotionType.SWIFTNESS, m.getBasePotionData().getType());

        PotionEffect speed = new PotionEffect(PotionEffectType.SPEED, 200, 1);
        PotionEffect jump = new PotionEffect(PotionEffectType.JUMP_BOOST, 100, 0, false, false, false);
        assertTrue(m.addCustomEffect(speed, false));
        assertFalse(m.addCustomEffect(speed, true), "같은 효과는 바뀐 게 없다");
        assertFalse(m.addCustomEffect(speed.withDuration(5), false), "덮어쓰지 않는다");
        assertTrue(m.addCustomEffect(jump, false));
        assertTrue(m.setMainEffect(PotionEffectType.JUMP_BOOST));
        assertEquals(PotionEffectType.JUMP_BOOST, m.getCustomEffects().get(0).getType());
        assertFalse(m.setMainEffect(PotionEffectType.JUMP_BOOST));
        assertTrue(m.removeCustomEffect(PotionEffectType.SPEED));
        assertTrue(m.hasCustomEffect(PotionEffectType.JUMP_BOOST));
        assertFalse(m.getCustomEffects().get(0).hasParticles());

        m.setColor(Color.fromRGB(0x112233));
        m.setCustomName("brew");
        s.setItemMeta(m);

        PotionMeta back = (PotionMeta) s.getItemMeta();
        assertEquals(PotionType.STRONG_SWIFTNESS, back.getBasePotionType());
        assertEquals(Color.fromRGB(0x112233), back.getColor());
        assertEquals("brew", back.getCustomName());
        assertEquals(jump, back.getCustomEffects().get(0));
        assertTrue(back.clearCustomEffects());
        assertFalse(back.clearCustomEffects());
        back.setBasePotionType(null);
        back.setColor(null);
        back.setCustomName(null);
        assertFalse(back.hasColor());
    }

    @Test
    @SuppressWarnings("unchecked")
    void serializesAndComesBack() {
        ItemStack s = new ItemStack(Material.SPLASH_POTION);
        PotionMeta m = (PotionMeta) s.getItemMeta();
        m.setBasePotionType(PotionType.WATER);
        m.addCustomEffect(new PotionEffect(PotionEffectType.SPEED, 20, 0), true);
        s.setItemMeta(m);
        Map<String, Object> ser = s.serialize();
        ItemStack back = ItemStack.deserialize(ser);
        PotionMeta bm = (PotionMeta) back.getItemMeta();
        assertEquals(PotionType.WATER, bm.getBasePotionType());
        assertEquals(1, bm.getCustomEffects().size());
        assertEquals("POTION", ((org.bukkit.inventory.meta.ItemMeta) ser.get("meta")).serialize().get("meta-type"));
    }
}
