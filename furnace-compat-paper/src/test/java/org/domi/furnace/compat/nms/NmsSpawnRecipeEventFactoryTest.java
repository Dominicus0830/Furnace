package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.player.PlayerRecipeBookSettingsChangeEvent;
import org.bukkit.event.player.PlayerRecipeDiscoverEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredListener;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper CraftEventFactory 6부 2 — 생물 소환·털 깎기·레시피 책·블록 떨굼: Bukkit 처리기에 Paper 와 같은 내용으로 가고 결과를 Paper 처럼 돌려준다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsSpawnRecipeEventFactoryTest {

    FurnaceTestServer server;
    TestPlayer tp;
    ServerLevel level;
    ServerPlayer player;
    BlockPos at;
    final Plugin plugin = NmsBlockPlaceTest.fakePlugin();
    final List<Event> seen = new ArrayList<>();
    boolean cancel;

    @BeforeAll
    void start() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Shepherd");
        server.tick(3);
        CraftPlayer cp = (CraftPlayer) Compat.player(tp.player());
        player = cp.getHandle();
        level = ((CraftWorld) cp.getWorld()).getHandle();
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 2, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 2);
    }

    @AfterAll
    void stop() { server.close(); }

    @AfterEach
    void clear() {
        HandlerList.unregisterAll(plugin);
        seen.clear();
        cancel = false;
    }

    void listen(HandlerList list) {
        list.register(new RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> {
            seen.add(e);
            if (cancel && e instanceof org.bukkit.event.Cancellable c) c.setCancelled(true);
        }, EventPriority.NORMAL, plugin, false));
    }

    @Test
    void creatureSpawnCarriesTheEntityAndReason() {
        listen(CreatureSpawnEvent.getHandlerList());
        var event = CraftEventFactory.callCreatureSpawnEvent(player, CreatureSpawnEvent.SpawnReason.COMMAND);
        assertEquals(List.of(event), seen);
        assertSame(player.getBukkitEntity(), event.getEntity());
        assertEquals(CreatureSpawnEvent.SpawnReason.COMMAND, event.getSpawnReason());
    }

    @Test
    void shearEventMapsHandAndDrops() {
        listen(PlayerShearEntityEvent.getHandlerList());
        var shears = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SHEARS, 1);
        var drops = List.of(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WHITE_WOOL, 2));
        var event = CraftEventFactory.handlePlayerShearEntityEvent(player, player, shears, InteractionHand.OFF_HAND, drops);
        assertEquals(List.of(event), seen);
        assertEquals(EquipmentSlot.OFF_HAND, event.getHand());
        assertEquals(Material.SHEARS, event.getItem().getType());
        assertEquals(Material.WHITE_WOOL, event.getDrops().get(0).getType());
        assertEquals(2, event.getDrops().get(0).getAmount());
    }

    @Test
    void recipeBookSettingsAndDiscover() {
        listen(PlayerRecipeBookSettingsChangeEvent.getHandlerList());
        listen(PlayerRecipeDiscoverEvent.getHandlerList());
        CraftEventFactory.callRecipeBookSettingsEvent(player, net.minecraft.world.inventory.RecipeBookType.SMOKER, true, false);
        var settings = (PlayerRecipeBookSettingsChangeEvent) seen.get(0);
        assertEquals(PlayerRecipeBookSettingsChangeEvent.RecipeBookType.SMOKER, settings.getRecipeBookType());
        assertTrue(settings.isOpen());
        assertFalse(settings.isFiltering());

        assertTrue(CraftEventFactory.handlePlayerRecipeListUpdateEvent(player, ResourceLocation.withDefaultNamespace("stick")));
        assertEquals("minecraft:stick", ((PlayerRecipeDiscoverEvent) seen.get(1)).getRecipe().toString());
        cancel = true;
        assertFalse(CraftEventFactory.handlePlayerRecipeListUpdateEvent(player, ResourceLocation.withDefaultNamespace("stick")), "막으면 false");
    }

    @Test
    void blockDropKeepsItemsUnlessCancelledThenRemovesThem() {
        listen(BlockDropItemEvent.getHandlerList());
        Block block = player.getBukkitEntity().getWorld().getBlockAt(at.x(), at.y(), at.z());
        var state = server.onRegion(at, block::getState);

        ItemEntity kept = dropped(0.5);
        server.onRegion(at, () -> { CraftEventFactory.handleBlockDropItemEvent(block, state, player, List.of(kept)); return null; });
        var event = (BlockDropItemEvent) seen.get(0);
        assertSame(player.getBukkitEntity(), event.getPlayer());
        assertEquals(Material.DIAMOND, event.getItems().get(0).getItemStack().getType());
        assertTrue(server.onRegion(at, () -> kept.getBukkitEntity().isValid()), "안 막으면 그대로 둔다");

        cancel = true;
        ItemEntity removed = dropped(1.5);
        ItemEntity detached = (ItemEntity) EntityType.ITEM.create(level, EntitySpawnReason.COMMAND);
        detached.setPos(new Vec3(at.x() + 0.5, at.y() + 1, at.z() + 1.5));
        server.onRegion(at, () -> { CraftEventFactory.handleBlockDropItemEvent(block, state, player, List.of(removed, detached)); return null; });
        assertFalse(server.onRegion(at, () -> removed.getBukkitEntity().isValid()), "막으면 월드에 있던 것은 지운다");
        assertFalse(detached.getBukkitEntity().isValid(), "막으면 월드 밖 것은 넣지 않는다");
        server.onRegion(at, () -> { kept.discard(); return null; });
    }

    ItemEntity dropped(double dx) {
        return server.onRegion(at, () -> {
            var world = player.getBukkitEntity().getWorld();
            var item = world.dropItem(new org.bukkit.Location(world, at.x() + dx, at.y() + 1, at.z() + 0.5), new org.bukkit.inventory.ItemStack(Material.DIAMOND));
            return (ItemEntity) ((org.bukkit.craftbukkit.entity.CraftEntity) item).getHandle();
        });
    }
}
