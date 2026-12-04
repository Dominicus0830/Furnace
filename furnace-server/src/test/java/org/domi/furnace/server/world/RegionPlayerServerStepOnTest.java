// 서 있는 플레이어도 서버 travel 의 move 가 매 틱 발밑 stepOn 을 부른다(바닐라 Entity.move: onGround 면 block.stepOn). 이동 패킷이 없어도 켜진다.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import java.util.concurrent.Executors;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.sched.RegionPos;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.Test;

class RegionPlayerServerStepOnTest {

    @Test
    void standingOnRedstoneOreLightsItWithoutAnyMovePacket() throws Exception {
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        var io = Executors.newSingleThreadExecutor();
        try {
            World w = new World(new SuperflatWorldSource(reg, 0), new ChunkWorkerPool(1), sched, sched.regionThreadCount(), 16, 5, 5, reg.directBits(), 7, io);
            w.setRegistries(reg, ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
            RegionPos rp = new RegionPos(0, 0);
            var ch = new ConcurrentEmbeddedChannel();
            Player p = new Player(1, UUID.randomUUID(), "Steve", ch);
            p.teleporter(t -> {});
            p.publishPosition(8.5, -60, 8.5, 0, 0, true);
            int ore = reg.defaultStateId("minecraft:redstone_ore");
            sched.region(rp).execute(() -> {
                Region r = w.regionAt(rp);
                r.chunkAtBlocking(new ChunkPos(0, 0));
                r.level().setBlock(new org.domi.furnace.server.block.Pos(8, -61, 8), ore, 11);
                r.adopt(p);
            }).get();
            int[] st = new int[1];
            for (int i = 0; i < 4; i++) {
                sched.region(rp).execute(() -> w.regionAt(rp).tick()).get();
            }
            sched.region(rp).execute(() -> st[0] = w.regionAt(rp).getBlock(8, -61, 8)).get();
            assertEquals("minecraft:redstone_ore", reg.nameOf(st[0]));
            assertNotEquals(ore, st[0], "서 있기만 해도 서버 move 의 stepOn 으로 켜진다(lit=true)");
        } finally {
            io.shutdown();
            sched.close();
        }
    }
}
