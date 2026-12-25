// 플레이어가 한 틱에 지나온 칸의 효과(1.21.3 Entity.applyEffectsFromBlocks): 건너뛴 칸도 세고, 가만히 있어도 틱마다 한 번 돈다.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.sched.RegionPos;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeModifier;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerMoveValidator;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RegionPlayerPassedBlocksTest {

    private final RegionPos rp = new RegionPos(0, 0);
    private final BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
    private FurnaceSchedulerImpl sched;
    private ExecutorService io;
    private World w;
    private Player p;

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        io = Executors.newSingleThreadExecutor();
        w = new World(new SuperflatWorldSource(reg, 0), new ChunkWorkerPool(1), sched, sched.regionThreadCount(), 16, 5, 5, reg.directBits(), 7, io);
        w.setRegistries(reg, ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        p = new Player(1, UUID.randomUUID(), "Runner", new ConcurrentEmbeddedChannel());
        p.teleporter(t -> {});
        p.publishPosition(2.5, -60, 8.5, 0, 0, true);
        on(() -> {
            w.regionAt(rp).chunkAtBlocking(new ChunkPos(0, 0));
            w.regionAt(rp).adopt(p);
        });
        tick(2);
    }

    @AfterEach
    void tearDown() {
        io.shutdown();
        sched.close();
    }

    private void on(Runnable r) throws Exception { sched.region(rp).execute(r).get(); }

    private void tick(int n) throws Exception { for (int i = 0; i < n; i++) on(() -> w.regionAt(rp).tick()); }

    private void place(int x, int y, int z, String name) throws Exception { on(() -> w.regionAt(rp).placeBlock(x, y, z, reg.defaultStateId(name))); }

    private String property(int x, int y, int z, String key) throws Exception {
        String[] out = {null};
        on(() -> out[0] = property(reg.canonicalKeyOf(w.regionAt(rp).level().getBlockState(new org.domi.furnace.server.block.Pos(x, y, z))), key));
        return out[0];
    }

    private static String property(String key, String name) {
        int i = key.indexOf(name + "=");
        return i < 0 ? null : key.substring(i + name.length() + 1).split("[,\\]]")[0];
    }

    private void move(double x, double y, double z, boolean ground) {
        p.pushCheckedMove(new PlayerMoveValidator.Check(true, true, x, y, z, 0f, 0f), ground);
    }

    @Test
    void aFastMovePressesTheTripwireItJumpedOver() throws Exception {
        place(4, -60, 8, "minecraft:tripwire");
        place(4, -60, 11, "minecraft:tripwire");
        move(6.5, -60, 8.5, true);   // 한 틱에 네 칸 — 출발·도착 몸통은 철사 칸에 걸치지 않는다
        tick(1);
        assertEquals("true", property(4, -60, 8, "powered"), "지나온 칸의 철사가 눌린다");
        assertEquals("false", property(4, -60, 11, "powered"), "길 밖의 철사는 그대로");
    }

    @Test
    void fallingThroughACobwebResetsTheFallDistance() throws Exception {
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        place(8, -50, 8, "minecraft:cobweb");
        p.pushTeleport(8.5, -47, 8.5);
        tick(1);
        p.vitals().setFallDistance(20.0F);
        move(8.5, -52.5, 8.5, false);
        tick(1);
        assertEquals(0.0F, p.vitals().fallDistance(), "거미줄 칸을 지나쳤으면 낙하 거리가 0 이 된다");
    }

    @Test
    void standingStillInPowderSnowKeepsFreezing() throws Exception {
        place(2, -60, 8, "minecraft:powder_snow");
        tick(1);
        int before = p.vitals().ticksFrozen();
        tick(10);
        assertEquals(before + 10, p.vitals().ticksFrozen(), "이동 패킷이 없어도 틱마다 1 씩 언다");
    }

    @Test
    void returningFromTheEndKeepsOnlySavedModifiers() throws Exception {
        on(() -> {
            var hp = p.attributes().get(Attribute.MAX_HEALTH);
            hp.addOrReplaceModifier(new AttributeModifier("test:kept", 4.0, AttributeModifier.ADD_VALUE));
            hp.addOrReplaceTransientModifier(new AttributeModifier("test:gone", 10.0, AttributeModifier.ADD_VALUE));
        });
        tick(1);
        on(() -> p.vitals().setHealthValue(34.0F));
        assertEquals(34.0F, p.vitals().health());
        on(p::restoreAfterWinning);
        var hp = p.attributes().get(Attribute.MAX_HEALTH);
        assertTrue(hp.hasModifier("test:kept"));
        assertFalse(hp.hasModifier("test:gone"));
        assertEquals(24.0F, p.vitals().health(), "남은 수정자로 셈한 최대 체력까지");
    }
}
