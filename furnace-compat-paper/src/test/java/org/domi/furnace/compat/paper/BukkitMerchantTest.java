package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.AbstractVillager;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Villager;
import org.bukkit.entity.WanderingTrader;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Paper Merchant(AbstractVillager): 거래 목록 읽기·쓰기, 거래가 주민에게 바로 반영, resetOffers. */
class BukkitMerchantTest {

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() { RecorderPlugin.reset(); }

    @Test
    void recipes() throws Exception {
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            var tp = server.join("Trader");
            server.tick(3);
            var l = tp.player().location();
            BlockPos pos = new BlockPos((int) Math.floor(l.x()) + 12, -50, (int) Math.floor(l.z()));
            server.loadChunk(pos.chunkX(), pos.chunkZ());
            var world = Compat.world(server.overworld());
            server.onRegion(pos, () -> {
                Location at = new Location(world, pos.x() + 0.5, pos.y(), pos.z() + 0.5);
                Villager v = (Villager) world.spawnEntity(at, EntityType.VILLAGER);
                v.setAware(false);
                v.setProfession(Villager.Profession.LIBRARIAN);
                v.resetOffers();
                assertTrue(v.getRecipeCount() > 0);
                assertEquals(v.getRecipeCount(), v.getRecipes().size());
                assertFalse(v.isTrading());
                assertNull(v.getTrader());

                MerchantRecipe r = new MerchantRecipe(new ItemStack(Material.DIAMOND), 2, 9, true, 7, 0.2f, 3, -1, true);
                r.addIngredient(new ItemStack(Material.EMERALD, 5));
                r.addIngredient(new ItemStack(Material.BOOK, 2));
                v.setRecipes(List.of(r));
                assertEquals(1, v.getRecipeCount());
                MerchantRecipe got = v.getRecipe(0);
                assertEquals(Material.DIAMOND, got.getResult().getType());
                assertEquals(2, got.getIngredients().size());
                assertEquals(Material.EMERALD, got.getIngredients().get(0).getType());
                assertEquals(5, got.getIngredients().get(0).getAmount());
                assertEquals(2, got.getUses());
                assertEquals(9, got.getMaxUses());
                assertTrue(got.hasExperienceReward());
                assertEquals(7, got.getVillagerExperience());
                assertEquals(0.2f, got.getPriceMultiplier());
                assertEquals(3, got.getDemand());
                assertEquals(-1, got.getSpecialPrice());
                assertTrue(got.shouldIgnoreDiscounts());

                // 돌려준 거래를 고치면 주민에게 바로 반영된다
                got.setUses(5);
                got.setDemand(8);
                assertEquals(5, v.getRecipe(0).getUses());
                assertEquals(8, v.getRecipe(0).getDemand());
                assertThrows(IndexOutOfBoundsException.class, () -> v.getRecipe(1));
                MerchantRecipe apple = new MerchantRecipe(new ItemStack(Material.APPLE), 4);
                apple.addIngredient(new ItemStack(Material.EMERALD));
                v.setRecipe(0, apple);
                assertEquals(Material.APPLE, v.getRecipe(0).getResult().getType());
                assertThrows(IndexOutOfBoundsException.class, () -> v.setRecipe(3, r));
                assertThrows(UnsupportedOperationException.class, () -> v.getRecipes().add(r));

                WanderingTrader w = (WanderingTrader) world.spawnEntity(at, EntityType.WANDERING_TRADER);
                w.setAware(false);
                assertTrue(w.getRecipeCount() > 0);
                AbstractVillager av = w;
                av.setRecipes(List.of());
                assertEquals(0, av.getRecipeCount());
                av.resetOffers();
                assertTrue(av.getRecipeCount() > 0);
                return null;
            });
        }
    }

    /** AbstractVillager#getInventory: 8칸 소지품, 주인은 그 주민, 위치는 주민의 지금 위치, 쓰기가 주민에게 바로 반영. */
    @Test
    void inventory() throws Exception {
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            var tp = server.join("Trader");
            server.tick(3);
            var l = tp.player().location();
            BlockPos pos = new BlockPos((int) Math.floor(l.x()) + 12, -50, (int) Math.floor(l.z()));
            server.loadChunk(pos.chunkX(), pos.chunkZ());
            var world = Compat.world(server.overworld());
            server.onRegion(pos, () -> {
                Location at = new Location(world, pos.x() + 0.5, pos.y(), pos.z() + 0.5);
                Villager v = (Villager) world.spawnEntity(at, EntityType.VILLAGER);
                v.setAware(false);
                org.bukkit.inventory.Inventory inv = v.getInventory();
                assertEquals(8, inv.getSize());
                assertEquals(org.bukkit.event.inventory.InventoryType.CHEST, inv.getType());
                assertSame(v, inv.getHolder());
                assertEquals(v.getLocation(), inv.getLocation());
                assertNull(inv.getItem(0));
                inv.setItem(2, new ItemStack(Material.BREAD, 3));
                assertEquals(Material.BREAD, v.getInventory().getItem(2).getType());
                assertEquals(3, v.getInventory().getItem(2).getAmount());
                // 주민은 두 칸 밖에 못 가져도 addItem 이 남기는 것을 돌려준다(8칸)
                var left = v.getInventory().addItem(new ItemStack(Material.WHEAT_SEEDS, 64 * 8));
                assertFalse(left.isEmpty());
                WanderingTrader w = (WanderingTrader) world.spawnEntity(at, EntityType.WANDERING_TRADER);
                w.setAware(false);
                assertEquals(8, w.getInventory().getSize());
                assertSame(w, w.getInventory().getHolder());
                return null;
            });
        }
    }
}
