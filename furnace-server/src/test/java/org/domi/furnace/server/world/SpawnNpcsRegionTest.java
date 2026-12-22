package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.entity.Cow;
import org.domi.furnace.server.entity.Villager;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * spawn-animals=false·spawn-npcs=false: 이미 있는 동물·주민을 Paper 1.21.1 처럼 지우지 않는다(바닐라 ServerLevel.shouldDiscardEntity 호출을 Paper 가 뺐다 —
 * 도미니코 결정 2026-12-04, docs/user-todo/entries/2026-12-04-spawn-animals-discard.md). 새로 생기는 것만 막는 쪽은 SpawnPolicySpawnTest.
 */
class SpawnNpcsRegionTest {

    @TempDir Path tmp;

    private static void until(BooleanSupplier c, long ms) throws InterruptedException {
        long end = System.nanoTime() + ms * 1_000_000L;
        while (!c.getAsBoolean() && System.nanoTime() < end) Thread.sleep(10);
    }

    @Test
    void existingVillagersAndAnimalsStayLikePaper() throws Exception {
        Files.writeString(tmp.resolve("server.properties"), "spawn-npcs=false\nspawn-animals=false\n");
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        try {
            ServerCore core = TestServers.core(tmp, sched);
            World world = core.world();
            world.setChunkForced(0, 0, true);
            until(() -> world.loadedChunk(0, 0) != null, 10_000);
            world.startTicking();
            Object[] holder = new Object[2];
            var done = new CountDownLatch(1);
            // 청크 한가운데 둔다 — 가장자리면 20틱 안에 옆 청크로 걸어 나갈 수 있고, 그 청크는 둘레가 다 안 올라와 엔티티 틱을 안 받는다(바닐라)
            world.runAt(8.5, 8.5, region -> {
                var lvl = region.level();
                var v = new Villager(lvl, lvl.nextEntityId());
                v.moveTo(7.5, -60, 8.5, 0, 0);
                lvl.addFreshEntity(v);
                var c = new Cow(lvl, lvl.nextEntityId());
                c.moveTo(9.5, -60, 8.5, 0, 0);
                lvl.addFreshEntity(c);
                holder[0] = v;
                holder[1] = c;
                done.countDown();
            });
            assertTrue(done.await(10, TimeUnit.SECONDS));
            var villager = (Villager) holder[0];
            var cow = (Cow) holder[1];
            // 바닐라라면 다음 틱에 둘 다 지워진다. 여러 틱 지나도 남아 있어야 한다
            until(() -> cow.tickCount >= 20 && villager.tickCount >= 20, 10_000);
            assertTrue(cow.tickCount >= 20 && villager.tickCount >= 20, "엔티티 틱이 돌았다");
            assertFalse(villager.isRemoved(), "spawn-npcs=false 여도 있는 주민은 남는다(Paper)");
            assertFalse(cow.isRemoved(), "spawn-animals=false 여도 있는 소는 남는다(Paper)");
        } finally {
            sched.close();
        }
    }

}
