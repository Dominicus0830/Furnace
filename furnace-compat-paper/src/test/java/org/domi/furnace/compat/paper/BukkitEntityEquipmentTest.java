package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** Paper 1.21.1 LivingEntity#getEquipment: 몹 장비·떨굼 확률, 몹이 아니면 확률 1·정하면 IAE, 플레이어는 인벤토리(정하면 UOE). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityEquipmentTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("Equip");
        server.tick(3);
        server.awaitPlayersTicking();
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()), -20, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    LivingEntity spawn(EntityType type) {
        return (LivingEntity) owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), type));
    }

    @Test
    void mobEquipmentAndDropChances() {
        LivingEntity z = spawn(EntityType.ZOMBIE);
        try {
            owner(() -> {
                EntityEquipment eq = z.getEquipment();
                assertSame(eq, z.getEquipment(), "Paper: 같은 손잡이");
                eq.setHelmet(new ItemStack(Material.IRON_HELMET), true);
                assertEquals(Material.IRON_HELMET, eq.getHelmet().getType());
                assertEquals(Material.IRON_HELMET, eq.getItem(EquipmentSlot.HEAD).getType());
                eq.setItem(EquipmentSlot.HAND, new ItemStack(Material.STONE_SWORD));
                assertEquals(Material.STONE_SWORD, eq.getItemInMainHand().getType());
                assertEquals(Material.IRON_HELMET, eq.getArmorContents()[3].getType());
                assertEquals(0.085F, eq.getHelmetDropChance(), "바닐라 기본 장비 떨굼 확률");
                eq.setHelmetDropChance(1.0F);
                assertEquals(1.0F, eq.getDropChance(EquipmentSlot.HEAD));
                eq.clear();
                assertTrue(eq.getHelmet().getType().isAir());
                return null;
            });
        } finally {
            owner(() -> { z.remove(); return null; });
        }
    }

    @Test
    void armorStandIsNotAMob() {
        LivingEntity stand = spawn(EntityType.ARMOR_STAND);
        try {
            owner(() -> {
                EntityEquipment eq = stand.getEquipment();
                eq.setBoots(new ItemStack(Material.GOLDEN_BOOTS));
                assertEquals(Material.GOLDEN_BOOTS, eq.getBoots().getType());
                assertEquals(1.0F, eq.getBootsDropChance());
                IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> eq.setBootsDropChance(0.5F));
                assertEquals("Cannot set drop chance for non-Mob entity", e.getMessage());
                return null;
            });
        } finally {
            owner(() -> { stand.remove(); return null; });
        }
    }

    @Test
    void playerEquipmentIsTheInventory() {
        Player p = Compat.player(tp.player());
        assertSame(p.getInventory(), p.getEquipment());
        assertEquals(1.0F, p.getEquipment().getHelmetDropChance());
        assertThrows(UnsupportedOperationException.class, () -> p.getEquipment().setHelmetDropChance(0.5F));
    }
}
