package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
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
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 엔티티 추적 표(ChunkMap.entityMap·TrackedEntity·serverEntity, 2026-12-18) — 전체 껍데기 로더에서({@link TrackedEntitiesShellTest}).
 * E1: 번호로 찾은 추적 보기가 서버 추적기를 비춘다. E2: removePlayer·updatePlayer·broadcastRemoved, removePlayer 로 뺀 관찰자는 Paper 추적기처럼
 * 주변 플레이어가 바뀔 때까지 숨는다. E3: serverEntity 의 스폰 묶음·마지막으로 보낸 값·짝 맺기·풀기.
 */
public final class TrackedEntitiesProbe {
    private TrackedEntitiesProbe() {}

    public static List<String> run() {
        List<String> out = new ArrayList<>();
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            mirrors(server, out);
        } catch (Throwable t) {
            out.add("mirror threw: " + t);
        }
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            edits(server, out);
        } catch (Throwable t) {
            out.add("edits threw: " + t);
        }
        return out;
    }

    private static void mirrors(FurnaceTestServer server, List<String> out) throws Exception {
                        var alice = server.join("Alice");
            var bob = server.join("Bob");
            server.tick(2);
            CraftPlayer a = (CraftPlayer) Bukkit.getPlayer(alice.uuid()), b = (CraftPlayer) Bukkit.getPlayer(bob.uuid());
            Location far = b.getLocation().clone().add(2000, 0, 2000);
            b.teleport(far);
            // 비동기 순간이동이 끝날 때까지(고정 틱 수에 기대면 느린 러너에서 Bob 이 아직 가까이 있다)
            until(server, () -> Math.abs(b.getLocation().getX() - far.getX()) < 16);
            Location at = a.getLocation().clone().add(2, 0, 0);
            BlockPos pos = new BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ());
            var pig = server.onRegion(pos, () -> at.getWorld().spawnEntity(at, EntityType.PIG));
            var marker = server.onRegion(pos, () -> at.getWorld().spawnEntity(at, EntityType.MARKER));
            server.tick(3);

            ChunkMap map = ((CraftWorld) a.getWorld()).getHandle().getChunkSource().chunkMap;
            until(server, () -> { var x = get(server, pos, map, pig.getEntityId()); return x != null && x.seenBy.contains(a.getHandle().connection); });
            ChunkMap.TrackedEntity t = get(server, pos, map, pig.getEntityId());
            notNull(out, t, "a pig in the world is tracked");
            eq(out, Set.of(a.getHandle().connection), Set.copyOf(t.seenBy), "near player sees it, far player does not");
            yes(out, t.seenBy.contains(a.getHandle().connection));
            no(out, t.seenBy.contains(b.getHandle().connection));
            eq(out, t, get(server, pos, map, pig.getEntityId()), "same entity id, equal tracked entity");

            var self = get(server, pos, map, a.getEntityId());
            notNull(out, self, "players are tracked too");
            no(out, self.seenBy.contains(a.getHandle().connection), "seenBy never holds the entity itself");

            isNull(out, get(server, pos, map, marker.getEntityId()), "markers have tracking range 0 - never tracked (vanilla addEntity)");
            isNull(out, get(server, pos, map, -12345), "unknown id");
            yes(out, map.entityMap.containsKey(pig.getEntityId()));
            yes(out, map.entityMap.keySet().contains(a.getEntityId()));
            try { map.entityMap.remove(pig.getEntityId()); out.add("entityMap must be read-only"); } catch (UnsupportedOperationException expected) { }

            var nmsPig = ((CraftEntity) pig).getHandle();
            t.sendToTrackingPlayersAndSelf(new net.minecraft.network.protocol.game.ClientboundEntityEventPacket(nmsPig, (byte) 61));
            alice.sync();
            yes(out, alice.received(PacketTypes.Clientbound.ENTITY_EVENT).stream().anyMatch(p -> p.entityId() == pig.getEntityId() && p.eventId() == 61));
            alice.close();
            bob.close();    }

    private static void edits(FurnaceTestServer server, List<String> out) throws Exception {
                        var alice = server.join("Alice");
            var bob = server.join("Bob");
            server.tick(2);
            CraftPlayer a = (CraftPlayer) Bukkit.getPlayer(alice.uuid()), b = (CraftPlayer) Bukkit.getPlayer(bob.uuid());
            Location at = a.getLocation().clone().add(2, 0, 0);
            BlockPos pos = new BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ());
            var pig = server.onRegion(pos, () -> at.getWorld().spawnEntity(at, EntityType.PIG));
            server.tick(3);
            ChunkMap map = ((CraftWorld) a.getWorld()).getHandle().getChunkSource().chunkMap;
            until(server, () -> {
                var x = get(server, pos, map, pig.getEntityId());
                var y = get(server, pos, map, b.getEntityId());
                var c = a.getHandle().connection;
                return x != null && y != null && x.seenBy.contains(c) && y.seenBy.contains(c);
            });
            ChunkMap.TrackedEntity t = get(server, pos, map, pig.getEntityId());
            ChunkMap.TrackedEntity tb = get(server, pos, map, b.getEntityId());
            var conn = a.getHandle().connection;
            yes(out, t.seenBy.contains(conn));
            yes(out, tb.seenBy.contains(conn));

            alice.sync();
            alice.clearReceived();
            server.onRegion(pos, () -> { t.removePlayer(a.getHandle()); return null; });
            tb.removePlayer(a.getHandle());
            server.tick(5);
            alice.sync();
            no(out, t.seenBy.contains(conn), "removePlayer drops the viewer");
            yes(out, removed(alice, pig.getEntityId()), "and despawns the entity for it");
            yes(out, removed(alice, b.getEntityId()), "removePlayer on a player target despawns it for that viewer");
            no(out, t.seenBy.contains(conn), "nothing changed around the pig - still hidden (Paper tracker)");
            no(out, tb.seenBy.contains(conn), "nothing changed around Bob - still hidden (Paper tracker)");
            no(out, spawned(alice, pig.getEntityId()) || spawned(alice, b.getEntityId()));

            alice.clearReceived();
            server.onRegion(pos, () -> { t.updatePlayer(a.getHandle()); return null; });
            alice.sync();
            yes(out, t.seenBy.contains(conn), "updatePlayer re-adds a viewer in range");
            yes(out, spawned(alice, pig.getEntityId()), "with a spawn packet");

            alice.clearReceived();
            server.onRegion(pos, () -> { t.broadcastRemoved(); return null; });
            alice.sync();
            yes(out, removed(alice, pig.getEntityId()), "broadcastRemoved despawns for every viewer");
            yes(out, t.seenBy.contains(conn), "but keeps them in seenBy (vanilla)");


            // E3: serverEntity — 엔티티마다 하나, 스폰 묶음·마지막으로 보낸 값·짝 맺기·풀기
            var se = t.serverEntity;
            if (se == null || se != get(server, pos, map, pig.getEntityId()).serverEntity) out.add("one serverEntity per entity");
            java.util.List<net.minecraft.network.protocol.Packet<?>> pairing = new java.util.ArrayList<>();
            server.onRegion(pos, () -> { se.sendPairingData(a.getHandle(), pairing::add); return null; });
            yes(out, !pairing.isEmpty() && pairing.get(0) instanceof net.minecraft.network.protocol.game.ClientboundAddEntityPacket add
                    && add.getId() == pig.getEntityId(), "sendPairingData starts with add_entity: " + pairing);
            var base = server.onRegion(pos, se::getPositionBase);
            var nmsPig = ((org.bukkit.craftbukkit.entity.CraftEntity) pig).getHandle();
            yes(out, base.distanceTo(nmsPig.position()) < 0.5, "position base " + base + " near " + nmsPig.position());
            alice.clearReceived();
            server.onRegion(pos, () -> { se.removePairing(a.getHandle()); return null; });
            alice.sync();
            yes(out, removed(alice, pig.getEntityId()), "removePairing despawns");
            alice.clearReceived();
            server.onRegion(pos, () -> { se.addPairing(a.getHandle()); se.sendChanges(); return null; });
            alice.sync();
            yes(out, spawned(alice, pig.getEntityId()), "addPairing spawns");
            java.util.List<net.minecraft.network.protocol.Packet<?>> bobPairing = new java.util.ArrayList<>();
            var bse = get(server, pos, map, b.getEntityId()).serverEntity;
            server.onRegion(new BlockPos(b.getLocation().getBlockX(), b.getLocation().getBlockY(), b.getLocation().getBlockZ()), () -> {
                bse.sendPairingData(a.getHandle(), bobPairing::add);
                return null;
            });
            yes(out, !bobPairing.isEmpty() && bobPairing.get(0) instanceof net.minecraft.network.protocol.game.ClientboundAddEntityPacket add
                    && add.getId() == b.getEntityId(), "player pairing starts with add_entity: " + bobPairing);

            // 주변 플레이어가 바뀌면(새 플레이어) Paper 추적기가 다시 본다 — 붙잡힌 Bob 이 다시 보인다
            alice.clearReceived();
            var carol = server.join("Carol");
            until(server, () -> tb.seenBy.contains(conn));
            alice.sync();
            yes(out, tb.seenBy.contains(conn), "a new player nearby changes the neighbourhood - Bob is tracked again");
            yes(out, spawned(alice, b.getEntityId()));
            carol.close();
            alice.close();
            bob.close();    }

    /** 추적 보기를 엔티티 주인 region 에서 찾는다(처음 만드는 serverEntity 가 엔티티를 읽는다 — NMS 엔티티 읽기 규칙). */
    private static ChunkMap.TrackedEntity get(FurnaceTestServer server, BlockPos pos, ChunkMap map, int id) {
        return server.onRegion(pos, () -> map.entityMap.get(id));
    }

    /** 조건이 참이 될 때까지 틱을 돌린다(최대 400틱). 시간 초과는 뒤의 단언이 잡는다. */
    private static void until(FurnaceTestServer server, java.util.function.BooleanSupplier cond) {
        for (int i = 0; i < 400 && !cond.getAsBoolean(); i++) server.tick(1);
    }

    private static boolean removed(org.domi.furnace.test.TestPlayer p, int id) {
        return p.received(PacketTypes.Clientbound.REMOVE_ENTITIES).stream().anyMatch(r -> r.entityIds().contains(id));
    }

    private static boolean spawned(org.domi.furnace.test.TestPlayer p, int id) {
        return p.received(PacketTypes.Clientbound.ADD_ENTITY).stream().anyMatch(x -> x.entityId() == id);
    }

    private static void eq(List<String> out, Object want, Object got) { eq(out, want, got, "values differ"); }

    private static void eq(List<String> out, Object want, Object got, String what) {
        if (!Objects.equals(want, got)) out.add(what + ": want " + want + " got " + got);
    }

    private static void yes(List<String> out, boolean v) { yes(out, v, "expected true"); }

    private static void yes(List<String> out, boolean v, String what) { if (!v) out.add(what); }

    private static void no(List<String> out, boolean v) { no(out, v, "expected false"); }

    private static void no(List<String> out, boolean v, String what) { if (v) out.add(what); }

    private static void notNull(List<String> out, Object v, String what) { if (v == null) out.add(what); }

    private static void isNull(List<String> out, Object v, String what) { if (v != null) out.add(what); }
}
