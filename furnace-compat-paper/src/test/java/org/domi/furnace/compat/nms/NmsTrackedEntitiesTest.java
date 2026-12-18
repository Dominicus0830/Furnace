package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import net.minecraft.server.level.ChunkMap;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.EntityType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/**
 * 엔티티 추적 표(ChunkMap.entityMap, 2026-12-18): 번호로 찾은 추적 보기가 서버 추적기를 비추는가 — 가까운 플레이어는 seenBy 에 있고 먼 플레이어는 없고,
 * 플레이어도 표에 있고(자기 자신은 seenBy 에 없음), 모르는 번호·표지 엔티티는 없고, 방송은 보는 사람에게 가고, 표는 읽기 전용이다.
 */
class NmsTrackedEntitiesTest {

    @Test
    void entityMapMirrorsTheServerTracker() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            var alice = server.join("Alice");
            var bob = server.join("Bob");
            server.tick(2);
            CraftPlayer a = (CraftPlayer) Bukkit.getPlayer(alice.uuid()), b = (CraftPlayer) Bukkit.getPlayer(bob.uuid());
            b.teleport(b.getLocation().clone().add(2000, 0, 2000));
            server.tick(5);
            Location at = a.getLocation().clone().add(2, 0, 0);
            BlockPos pos = new BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ());
            var pig = server.onRegion(pos, () -> at.getWorld().spawnEntity(at, EntityType.PIG));
            var marker = server.onRegion(pos, () -> at.getWorld().spawnEntity(at, EntityType.MARKER));
            server.tick(3);

            ChunkMap map = ((CraftWorld) a.getWorld()).getHandle().getChunkSource().chunkMap;
            ChunkMap.TrackedEntity t = map.entityMap.get(pig.getEntityId());
            assertNotNull(t, "a pig in the world is tracked");
            assertEquals(Set.of(a.getHandle().connection), Set.copyOf(t.seenBy), "near player sees it, far player does not");
            assertTrue(t.seenBy.contains(a.getHandle().connection));
            assertFalse(t.seenBy.contains(b.getHandle().connection));
            assertEquals(t, map.entityMap.get(pig.getEntityId()), "same entity id, equal tracked entity");

            var self = map.entityMap.get(a.getEntityId());
            assertNotNull(self, "players are tracked too");
            assertFalse(self.seenBy.contains(a.getHandle().connection), "seenBy never holds the entity itself");

            assertNull(map.entityMap.get(marker.getEntityId()), "markers have tracking range 0 - never tracked (vanilla addEntity)");
            assertNull(map.entityMap.get(-12345), "unknown id");
            assertTrue(map.entityMap.containsKey(pig.getEntityId()));
            assertTrue(map.entityMap.keySet().contains(a.getEntityId()));
            assertThrows(UnsupportedOperationException.class, () -> map.entityMap.remove(pig.getEntityId()));

            var nmsPig = ((CraftEntity) pig).getHandle();
            t.broadcast(new net.minecraft.network.protocol.game.ClientboundEntityEventPacket(nmsPig, (byte) 61));
            alice.sync();
            assertTrue(alice.received(PacketTypes.Clientbound.ENTITY_EVENT).stream().anyMatch(p -> p.entityId() == pig.getEntityId() && p.eventId() == 61));
            alice.close();
            bob.close();
        }
    }

    /**
     * E2: removePlayer·updatePlayer·broadcastRemoved 가 서버 추적기를 고친다 — 몹은 엔티티 주인 스레드에서, 플레이어 대상은 관찰자 쪽에서.
     * removePlayer 로 뺀 관찰자는 Paper 추적기처럼 엔티티 청크 주변 플레이어가 바뀔 때까지 다시 보이지 않는다.
     */
    @Test
    void trackedEntityEditsGoToTheServerTracker() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            var alice = server.join("Alice");
            var bob = server.join("Bob");
            server.tick(2);
            CraftPlayer a = (CraftPlayer) Bukkit.getPlayer(alice.uuid()), b = (CraftPlayer) Bukkit.getPlayer(bob.uuid());
            Location at = a.getLocation().clone().add(2, 0, 0);
            BlockPos pos = new BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ());
            var pig = server.onRegion(pos, () -> at.getWorld().spawnEntity(at, EntityType.PIG));
            server.tick(3);
            ChunkMap map = ((CraftWorld) a.getWorld()).getHandle().getChunkSource().chunkMap;
            ChunkMap.TrackedEntity t = map.entityMap.get(pig.getEntityId());
            ChunkMap.TrackedEntity tb = map.entityMap.get(b.getEntityId());
            var conn = a.getHandle().connection;
            assertTrue(t.seenBy.contains(conn));
            assertTrue(tb.seenBy.contains(conn));

            alice.sync();
            alice.clearReceived();
            server.onRegion(pos, () -> { t.removePlayer(a.getHandle()); return null; });
            tb.removePlayer(a.getHandle());
            server.tick(5);
            alice.sync();
            assertFalse(t.seenBy.contains(conn), "removePlayer drops the viewer");
            assertTrue(removed(alice, pig.getEntityId()), "and despawns the entity for it");
            assertTrue(removed(alice, b.getEntityId()), "removePlayer on a player target despawns it for that viewer");
            assertFalse(t.seenBy.contains(conn), "nothing changed around the pig - still hidden (Paper tracker)");
            assertFalse(tb.seenBy.contains(conn), "nothing changed around Bob - still hidden (Paper tracker)");
            assertFalse(spawned(alice, pig.getEntityId()) || spawned(alice, b.getEntityId()));

            alice.clearReceived();
            server.onRegion(pos, () -> { t.updatePlayer(a.getHandle()); return null; });
            alice.sync();
            assertTrue(t.seenBy.contains(conn), "updatePlayer re-adds a viewer in range");
            assertTrue(spawned(alice, pig.getEntityId()), "with a spawn packet");

            alice.clearReceived();
            server.onRegion(pos, () -> { t.broadcastRemoved(); return null; });
            alice.sync();
            assertTrue(removed(alice, pig.getEntityId()), "broadcastRemoved despawns for every viewer");
            assertTrue(t.seenBy.contains(conn), "but keeps them in seenBy (vanilla)");

            // 주변 플레이어가 바뀌면(새 플레이어) Paper 추적기가 다시 본다 — 붙잡힌 Bob 이 다시 보인다
            alice.clearReceived();
            var carol = server.join("Carol");
            server.tick(5);
            alice.sync();
            assertTrue(tb.seenBy.contains(conn), "a new player nearby changes the neighbourhood - Bob is tracked again");
            assertTrue(spawned(alice, b.getEntityId()));
            carol.close();
            alice.close();
            bob.close();
        }
    }

    private static boolean spawned(org.domi.furnace.test.TestPlayer p, int id) {
        return p.received(PacketTypes.Clientbound.ADD_ENTITY).stream().anyMatch(x -> x.entityId() == id);
    }

    private static boolean removed(org.domi.furnace.test.TestPlayer p, int id) {
        return p.received(PacketTypes.Clientbound.REMOVE_ENTITIES).stream().anyMatch(r -> r.entityIds().contains(id));
    }
}
