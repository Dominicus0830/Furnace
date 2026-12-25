package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import com.destroystokyo.paper.loottable.LootableInventory;
import java.util.UUID;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** Paper LootableInventory(다시 채우기 기록 13개 멤버) — 상자 수레·상자 배는 살아 있는 엔티티, 블록은 상태 사본 → update(). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitLootableInventoryTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("McRefill");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()), -20, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    @Test
    void entityContainersKeepRefillRecord() {
        UUID who = UUID.randomUUID();
        for (EntityType type : new EntityType[] {EntityType.CHEST_MINECART, EntityType.HOPPER_MINECART, EntityType.OAK_CHEST_BOAT}) {
            Entity e = owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), type));
            try {
                var inv = (LootableInventory) e;
                owner(() -> {
                    assertFalse(inv.isRefillEnabled(), "기본은 다시 채우기 꺼짐(Paper)");
                    assertFalse(inv.hasBeenFilled());
                    assertEquals(-1L, inv.getLastFilled());
                    assertEquals(-1L, inv.getNextRefill());
                    assertFalse(inv.hasPendingRefill());
                    assertEquals(-1L, inv.setNextRefill(-5L), "이전 값");
                    assertEquals(-1L, inv.getNextRefill(), "-1 보다 작으면 -1");
                    assertEquals(-1L, inv.setNextRefill(1000L));
                    assertTrue(inv.hasPendingRefill(), "다음 때 > 마지막 때(-1)");
                    assertFalse(inv.setHasPlayerLooted(who, true), "이전 상태");
                    assertTrue(inv.hasPlayerLooted(who));
                    assertNotNull(inv.getLastLooted(who));
                    assertFalse(inv.canPlayerLoot(who), "Paper 기본: 털어 간 사람은 영영 못 턴다");
                    assertTrue(inv.canPlayerLoot(UUID.randomUUID()));
                    assertTrue(inv.setHasPlayerLooted(who, false));
                    assertFalse(inv.hasPlayerLooted(who));
                    assertNull(inv.getLastLooted(who));
                    return null;
                });
            } finally { owner(() -> { e.remove(); return null; }); }
        }
    }

    @Test
    void chestStateCarriesRefillRecordThroughUpdate() {
        var pos = new BlockPos(origin.x() + 6, origin.y(), origin.z());
        server.loadChunk(pos.chunkX(), pos.chunkZ());
        UUID who = UUID.randomUUID();
        var w = server.api().world("minecraft:overworld");
        owner(() -> { w.block(pos).set(new org.domi.furnace.api.world.BlockData("minecraft:barrel", java.util.Map.of())); return null; });
        try {
            owner(() -> {
                var barrel = (org.bukkit.block.Barrel) Compat.block("minecraft:overworld", pos).getState();
                assertTrue(barrel instanceof com.destroystokyo.paper.loottable.LootableBlockInventory, "Paper Barrel 은 LootableBlockInventory");
                barrel.setLootTable(Bukkit.getLootTable(org.bukkit.NamespacedKey.minecraft("chests/simple_dungeon")) == null
                        ? keyOnly("minecraft:chests/simple_dungeon") : Bukkit.getLootTable(org.bukkit.NamespacedKey.minecraft("chests/simple_dungeon")));
                assertEquals(-1L, barrel.setNextRefill(123456L));
                assertFalse(barrel.setHasPlayerLooted(who, true));
                assertTrue(barrel.update(true));
                // 서버 블록 엔티티가 저장한 꼴 = Paper.LootableData
                var nbt = w.blockEntityNbtNow(pos).orElseThrow();
                var root = (org.domi.furnace.api.nbt.NbtCompound) nbt.get("Paper.LootableData");
                assertNotNull(root, "표가 있으면 기록을 쓴다: " + nbt);
                assertEquals(123456L, root.getLong("nextRefill"));
                var again = (org.bukkit.block.Barrel) Compat.block("minecraft:overworld", pos).getState();
                assertEquals(123456L, again.getNextRefill());
                assertTrue(again.hasPlayerLooted(who));
                assertEquals(pos.x(), again.getBlock().getX());
                return null;
            });
        } finally {
            owner(() -> { w.block(pos).set(new org.domi.furnace.api.world.BlockData("minecraft:air", java.util.Map.of())); return null; });
        }
    }

    static org.bukkit.loot.LootTable keyOnly(String key) {
        var nk = org.bukkit.NamespacedKey.fromString(key);
        return new org.bukkit.loot.LootTable() {
            @Override public org.bukkit.NamespacedKey getKey() { return nk; }
            @Override public java.util.Collection<org.bukkit.inventory.ItemStack> populateLoot(java.util.Random r, org.bukkit.loot.LootContext c) { return java.util.List.of(); }
            @Override public void fillInventory(org.bukkit.inventory.Inventory i, java.util.Random r, org.bukkit.loot.LootContext c) {}
        };
    }
}
