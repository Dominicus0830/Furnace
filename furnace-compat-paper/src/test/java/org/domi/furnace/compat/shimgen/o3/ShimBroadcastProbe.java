package org.domi.furnace.compat.shimgen.o3;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;

/**
 * 엔티티 추적 방송 정답기의 shim 쪽(껍데기 로더 안). 가까이 선 두 플레이어와 멀리 간 한 플레이어를 두고 Paper {@code ServerLevel#broadcastEntityEvent}
 * (→ {@code ServerChunkCache#broadcastAndSend} → {@code ChunkMap})로 엔티티 이벤트를 보내 누가 받았는지 줄로 낸다.
 */
public final class ShimBroadcastProbe {
    static FurnaceTestServer server;
    static TestPlayer alice, bob, carol;

    private ShimBroadcastProbe() {}

    public static void init() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        alice = server.join("Alice");
        bob = server.join("Bob");
        carol = server.join("Carol");
        server.tick(2);
        var far = Bukkit.getPlayer(carol.uuid()).getLocation().clone().add(2000, 0, 2000);
        Bukkit.getPlayer(carol.uuid()).teleport(far);
        server.tick(5);
    }

    public static void close() {
        for (TestPlayer t : new TestPlayer[] {alice, bob, carol}) if (t != null) t.close();
        if (server != null) server.close();
        server = null;
    }

    private static void event(Object nmsEntity, byte id) throws Throwable {
        var player = ((CraftPlayer) Bukkit.getPlayer(alice.uuid())).getHandle();
        Object level = player.serverLevel();
        MethodHandles.publicLookup().findVirtual(level.getClass(), "broadcastEntityEvent",
                        MethodType.methodType(void.class, net.minecraft.world.entity.Entity.class, byte.class))
                .invoke(level, (net.minecraft.world.entity.Entity) nmsEntity, id);
    }

    private static boolean got(TestPlayer t, int entityId, byte id) {
        t.sync();
        return t.received(PacketTypes.Clientbound.ENTITY_EVENT).stream().anyMatch(p -> p.entityId() == entityId && p.eventId() == id);
    }

    public static String run() throws Throwable {
        StringBuilder out = new StringBuilder();
        CraftPlayer a = (CraftPlayer) Bukkit.getPlayer(alice.uuid());
        event(a.getHandle(), (byte) 60);
        out.append("player event: self=").append(got(alice, a.getEntityId(), (byte) 60)).append(" near=").append(got(bob, a.getEntityId(), (byte) 60))
                .append(" far=").append(got(carol, a.getEntityId(), (byte) 60)).append('\n');
        Location at = a.getLocation();
        Location pigAt = at.clone().add(2, 0, 0);
        var pig = server.onRegion(new org.domi.furnace.api.world.BlockPos(pigAt.getBlockX(), pigAt.getBlockY(), pigAt.getBlockZ()),
                () -> pigAt.getWorld().spawnEntity(pigAt, org.bukkit.entity.EntityType.PIG));
        server.tick(3);
        event(((CraftEntity) pig).getHandle(), (byte) 61);
        out.append("pig event: alice=").append(got(alice, pig.getEntityId(), (byte) 61)).append(" bob=").append(got(bob, pig.getEntityId(), (byte) 61))
                .append(" far=").append(got(carol, pig.getEntityId(), (byte) 61)).append('\n');
        return out.toString();
    }
}
