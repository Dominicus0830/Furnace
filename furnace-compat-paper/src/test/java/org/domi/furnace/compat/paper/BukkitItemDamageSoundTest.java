package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** 먹기·마시기 소리, 내구도 깎기, 창 속성(Paper CraftLivingEntity·CraftHumanEntity). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitItemDamageSoundTest {

    FurnaceTestServer server;
    Player player;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        server.join("Rhea");
        server.tick(3);
        player = Bukkit.getPlayer("Rhea");
    }

    @AfterAll
    void stop() { server.close(); }

    private static int damageOf(ItemStack s) { return ((Damageable) s.getItemMeta()).getDamage(); }

    @Test
    void sounds() {
        assertEquals(Sound.ENTITY_GENERIC_EAT, player.getEatingSound(new ItemStack(Material.BREAD)));
        assertEquals(Sound.ENTITY_GENERIC_DRINK, player.getDrinkingSound(new ItemStack(Material.POTION)));
        assertEquals(Sound.ITEM_HONEY_BOTTLE_DRINK, player.getEatingSound(new ItemStack(Material.HONEY_BOTTLE)));
        assertThrows(IllegalArgumentException.class, () -> player.getEatingSound(null));
    }

    @Test
    void damagesItemAndSlot() {
        var loc = player.getLocation();
        var at = new org.domi.furnace.api.world.BlockPos(loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
        server.loadChunk(at.chunkX(), at.chunkZ());
        server.tick(2);
        // 시험 하네스의 플레이어는 월드 틱에 없어 생물로 확인한다
        org.bukkit.entity.LivingEntity zombie = server.onRegion(at, () -> (org.bukkit.entity.LivingEntity) player.getWorld().spawnEntity(loc, org.bukkit.entity.EntityType.ZOMBIE));
        ItemStack sword = new ItemStack(Material.IRON_SWORD);
        ItemStack result = server.onRegion(at, () -> sword.damage(5, zombie));
        assertEquals(5, damageOf(result));
        assertEquals(0, damageOf(sword));
        assertEquals(0, server.onRegion(at, () -> sword.damage(1000, zombie)).getAmount());

        ItemStack held = server.onRegion(at, () -> {
            zombie.getEquipment().setItemInMainHand(new ItemStack(Material.IRON_PICKAXE));
            zombie.damageItemStack(EquipmentSlot.HAND, 3);
            return zombie.getEquipment().getItemInMainHand();
        });
        assertEquals(3, damageOf(held));
    }

    @Test
    void windowPropertyIsIgnored() {
        assertFalse(player.setWindowProperty(InventoryView.Property.BREW_TIME, 10));
        assertFalse(player.getOpenInventory().setProperty(InventoryView.Property.BREW_TIME, 10));
    }
}
