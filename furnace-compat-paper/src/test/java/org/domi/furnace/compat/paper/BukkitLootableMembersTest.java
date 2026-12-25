package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.*;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** Paper Lootable(몹·블록 상태·상자 수레·상자 보트 전리품 표) 멤버. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitLootableMembersTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("McLoot");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()), -20, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    @SuppressWarnings("unchecked")
    <T extends Entity> T spawn(EntityType type, int dx) {
        return (T) owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5 + dx, origin.y(), origin.z() + 0.5), type));
    }

    int count(Class<? extends Entity> c) {
        return owner(() -> world.getNearbyEntities(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), 20, 20, 20, c::isInstance).size());
    }

    /** 데이터 팩 없이 키만 가진 표(setLootTable 은 키만 본다). */
    org.bukkit.loot.LootTable table(String key) {
        var nk = org.bukkit.NamespacedKey.fromString(key);
        return new org.bukkit.loot.LootTable() {
            @Override public org.bukkit.NamespacedKey getKey() { return nk; }
            @Override public java.util.Collection<org.bukkit.inventory.ItemStack> populateLoot(java.util.Random r, org.bukkit.loot.LootContext c) { return java.util.List.of(); }
            @Override public void fillInventory(org.bukkit.inventory.Inventory i, java.util.Random r, org.bukkit.loot.LootContext c) {}
        };
    }

    String mobKey(Entity e) {
        return owner(() -> org.domi.furnace.compat.paper.EntityStates.read(((org.bukkit.craftbukkit.entity.CraftEntity) e).furnaceHandle(), org.domi.furnace.api.entity.MobState.class, org.domi.furnace.api.entity.MobState::lootTable, null, "t"));
    }

    String cartKey(Entity e) {
        return owner(() -> org.domi.furnace.compat.paper.EntityStates.read(((org.bukkit.craftbukkit.entity.CraftEntity) e).furnaceHandle(), org.domi.furnace.api.entity.VehicleState.class, org.domi.furnace.api.entity.VehicleState::lootTable, null, "t"));
    }

    @Test
    void mobHasDefaultTableAndCanChangeIt() {
        Cow cow = spawn(EntityType.COW, 0);
        try {
            assertEquals("minecraft:entities/cow", mobKey(cow));
            assertEquals(0L, owner(cow::getSeed));
            owner(() -> { cow.setLootTable(table("minecraft:chests/simple_dungeon")); return null; });
            assertEquals("minecraft:chests/simple_dungeon", mobKey(cow));
            owner(() -> { cow.setSeed(42L); return null; });
            assertEquals(42L, owner(cow::getSeed));
            owner(() -> { cow.setLootTable(table("minecraft:entities/pig"), 7L); return null; });
            assertEquals("minecraft:entities/pig", mobKey(cow));
            assertEquals(7L, owner(cow::getSeed));
            owner(() -> { cow.clearLootTable(); return null; });
            assertEquals("minecraft:entities/cow", mobKey(cow), "지우면 종류 기본 표");
        } finally { owner(() -> { cow.remove(); return null; }); }
    }

    @Test
    void chestMinecartAndBoatHoldAnUnopenedTable() {
        for (EntityType type : new EntityType[] {EntityType.CHEST_MINECART, EntityType.HOPPER_MINECART, EntityType.OAK_CHEST_BOAT}) {
            Entity e = spawn(type, 0);
            try {
                var l = (org.bukkit.loot.Lootable) e;
                assertNull(cartKey(e), type.name());
                owner(() -> { l.setLootTable(table("minecraft:chests/simple_dungeon"), 99L); return null; });
                assertEquals("minecraft:chests/simple_dungeon", cartKey(e), type.name());
                assertEquals(99L, owner(l::getSeed));
                owner(() -> { l.clearLootTable(); return null; });
                assertNull(cartKey(e));
                assertSame(e, ((com.destroystokyo.paper.loottable.LootableEntityInventory) e).getEntity());
            } finally { owner(() -> { e.remove(); return null; }); }
        }
    }

    Object liveKey(BlockPos pos) {
        return server.api().world("minecraft:overworld").blockEntityNbtNow(pos).map(n -> n.get("LootTable")).orElse(null);
    }

    @Test
    void chestStateCarriesTheTableThroughUpdate() {
        var pos = new BlockPos(origin.x() + 6, origin.y(), origin.z());
        server.loadChunk(pos.chunkX(), pos.chunkZ());
        owner(() -> {
            server.api().world("minecraft:overworld").block(pos).set(new org.domi.furnace.api.world.BlockData("minecraft:chest", java.util.Map.of("facing", "north", "type", "single")));
            return null;
        });
        try {
            owner(() -> {
                org.bukkit.block.Chest c = (org.bukkit.block.Chest) Compat.block("minecraft:overworld", pos).getState();
                assertNull(liveKey(pos));
                c.setLootTable(table("minecraft:chests/simple_dungeon"), 5L);
                assertEquals(5L, c.getSeed());
                assertTrue(c.update(true));
                org.bukkit.block.Chest again = (org.bukkit.block.Chest) Compat.block("minecraft:overworld", pos).getState();
                assertEquals("minecraft:chests/simple_dungeon", liveKey(pos));
                assertEquals(5L, again.getSeed());
                again.clearLootTable();
                again.setSeed(0L);
                assertTrue(again.update(true));
                assertNull(liveKey(pos));
                return null;
            });
        } finally {
            owner(() -> { server.api().world("minecraft:overworld").block(pos).set(new org.domi.furnace.api.world.BlockData("minecraft:air", java.util.Map.of())); return null; });
        }
    }
}
