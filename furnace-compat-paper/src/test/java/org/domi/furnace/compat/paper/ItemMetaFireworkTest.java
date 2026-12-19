package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.craftbukkit.inventory.SerializableMeta;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Firework;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkEffectMeta;
import org.bukkit.inventory.meta.FireworkMeta;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** FireworkMeta·FireworkEffectMeta 와 Firework#getFireworkMeta/setFireworkMeta. 원문 기준은 Paper 1.21.1 CraftMetaFirework·CraftMetaCharge. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ItemMetaFireworkTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    static FireworkEffect star() {
        return FireworkEffect.builder().with(FireworkEffect.Type.STAR).withColor(Color.RED, Color.BLUE).withFade(Color.GREEN).trail(true).flicker(true).build();
    }

    @Test
    void rocketMetaRoundTrips() {
        ItemStack item = new ItemStack(Material.FIREWORK_ROCKET);
        FireworkMeta m = (FireworkMeta) item.getItemMeta();
        assertFalse(m.hasPower());
        assertFalse(m.hasEffects());
        assertEquals(0, m.getPower());
        m.setPower(3);
        m.addEffect(star());
        m.addEffects(FireworkEffect.builder().with(FireworkEffect.Type.CREEPER).withColor(Color.WHITE).build());
        assertEquals(2, m.getEffectsSize());
        assertTrue(item.setItemMeta(m));
        FireworkMeta back = (FireworkMeta) item.getItemMeta();
        assertEquals(3, back.getPower());
        assertEquals(star(), back.getEffects().get(0));
        assertEquals(FireworkEffect.Type.CREEPER, back.getEffects().get(1).getType());
        back.removeEffect(0);
        back.clearEffects();
        assertFalse(back.hasEffects());
        assertTrue(back.hasPower());
        assertThrows(IndexOutOfBoundsException.class, () -> back.removeEffect(0));
        assertThrows(IllegalArgumentException.class, () -> back.setPower(-1));
        assertThrows(IllegalArgumentException.class, () -> back.setPower(256));
        assertThrows(IllegalArgumentException.class, () -> back.addEffect(null));
    }

    @Test
    void rocketMetaSerializes() throws Throwable {
        ItemStack item = new ItemStack(Material.FIREWORK_ROCKET);
        FireworkMeta m = (FireworkMeta) item.getItemMeta();
        m.setPower(2);
        m.addEffect(star());
        Map<String, Object> out = m.serialize();
        assertEquals("FIREWORK", out.get("meta-type"));
        assertEquals(2, out.get("power"));
        assertEquals(List.of(star()), out.get("firework-effects"));
        FireworkMeta again = (FireworkMeta) SerializableMeta.deserialize(out);
        assertEquals(2, again.getPower());
        assertEquals(List.of(star()), again.getEffects());
    }

    @Test
    void starMeta() {
        ItemStack item = new ItemStack(Material.FIREWORK_STAR);
        FireworkEffectMeta m = (FireworkEffectMeta) item.getItemMeta();
        assertFalse(m.hasEffect());
        assertNull(m.getEffect());
        m.setEffect(star());
        assertTrue(item.setItemMeta(m));
        FireworkEffectMeta back = (FireworkEffectMeta) item.getItemMeta();
        assertEquals(star(), back.getEffect());
        assertEquals("FIREWORK_EFFECT", back.serialize().get("meta-type"));
        back.setEffect(null);
        assertFalse(back.hasEffect());
    }

    @Test
    void entityMeta() {
        var tp = server.join("Spark");
        server.tick(3);
        var p = (org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player());
        var loc = tp.player().location();
        var at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 3);
        org.bukkit.World w = p.getWorld();
        Firework fw = (Firework) server.onRegion(at, () -> w.spawnEntity(new Location(w, at.x() + 0.5, at.y(), at.z() + 0.5), EntityType.FIREWORK_ROCKET));
        server.onRegion(at, () -> {
            FireworkMeta m = fw.getFireworkMeta();
            m.setPower(4);
            m.addEffect(star());
            fw.setFireworkMeta(m);
            return null;
        });
        FireworkMeta back = server.onRegion(at, fw::getFireworkMeta);
        assertEquals(4, back.getPower());
        assertEquals(List.of(star()), back.getEffects());
        int life = server.onRegion(at, fw::getTicksToDetonate);
        assertTrue(life >= 50 && life <= 50 + 5 + 6, "lifetime " + life);
    }
}
