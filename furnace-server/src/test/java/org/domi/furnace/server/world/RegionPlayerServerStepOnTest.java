// 서 있는 플레이어도 서버 travel 의 move 가 매 틱 발밑 stepOn 을 부른다(바닐라 Entity.move: onGround 면 block.stepOn). 이동 패킷이 없어도 켜지고, 웅크리면 면제된다.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import java.util.concurrent.Executors;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.sched.RegionPos;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerVitals;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.Test;

class RegionPlayerServerStepOnTest {

    /** 발밑(8,-61,8)을 block 으로 바꾸고 4틱 돌린 뒤 {그 칸 상태, 건강}을 돌려준다. */
    private static Object[] stand(String block, boolean sneaking) throws Exception { return stand(block, sneaking, false); }

    private static Object[] stand(String block, boolean sneaking, boolean frostWalker) throws Exception {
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
            p.sneaking(sneaking);
            if (frostWalker) {
                var boots = new org.domi.furnace.server.entity.ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", "diamond_boots"), 1);
                p.inventory().set(8, org.domi.furnace.server.item.EnchantTools.update(boots, m -> m.put("minecraft:frost_walker", 1)));
            }
            p.publishPosition(8.5, -60, 8.5, 0, 0, true);
            int state = reg.defaultStateId(block);
            sched.region(rp).execute(() -> {
                Region r = w.regionAt(rp);
                r.chunkAtBlocking(new ChunkPos(0, 0));
                r.level().setBlock(new org.domi.furnace.server.block.Pos(8, -61, 8), state, 11);
                r.adopt(p);
                try {   // 접속 직후 무적(spawnInvulnerableTime)을 치운다 — 피해 판정 시험
                    var f = PlayerVitals.class.getDeclaredField("spawnInvulnerableTime");
                    f.setAccessible(true);
                    f.setInt(p.vitals(), 0);
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                }
            }).get();
            float before = p.vitals().health();
            int[] st = new int[1];
            for (int i = 0; i < 4; i++) sched.region(rp).execute(() -> w.regionAt(rp).tick()).get();
            sched.region(rp).execute(() -> st[0] = w.regionAt(rp).getBlock(8, -61, 8)).get();
            return new Object[] {st[0], before - p.vitals().health(), state, reg};
        } finally {
            io.shutdown();
            sched.close();
        }
    }

    @Test
    void standingOnRedstoneOreLightsItWithoutAnyMovePacket() throws Exception {
        Object[] r = stand("minecraft:redstone_ore", false);
        assertNotEquals(r[2], r[0], "서 있기만 해도 서버 move 의 stepOn 으로 켜진다(lit=true)");
        assertEquals("minecraft:redstone_ore", ((BlockRegistry) r[3]).nameOf((Integer) r[0]));
    }

    @Test
    void sneakingOnRedstoneOreDoesNotLightIt() throws Exception {
        Object[] r = stand("minecraft:redstone_ore", true);
        assertEquals(r[2], r[0], "웅크리면(isSteppingCarefully) stepOn 면제");
    }

    @Test
    void standingOnMagmaHurtsAndSneakingDoesNot() throws Exception {
        assertTrue((Float) stand("minecraft:magma_block", false)[1] > 0.0F, "마그마 위에 서 있으면 hot_floor 피해");
        assertEquals(0.0F, (Float) stand("minecraft:magma_block", true)[1], "웅크리면 면제");
    }

    @Test
    void frostWalkerBootsProtectOnMagma() throws Exception {
        assertEquals(0.0F, (Float) stand("minecraft:magma_block", false, true)[1], "차가운 걸음 부츠는 마그마에 타지 않는다");
    }
}
