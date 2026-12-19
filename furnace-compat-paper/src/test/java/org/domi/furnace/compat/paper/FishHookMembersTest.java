package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.entity.FishHook;
import org.domi.furnace.server.entity.FishingHook;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** Paper CraftFishHook: 기다림·끌림 범위·각도·영향 요소·상태·걸린 엔티티·입질 시각. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FishHookMembersTest {

    FurnaceTestServer server;
    org.bukkit.entity.Player bp;
    org.domi.furnace.api.world.BlockPos at;
    FishHook hook;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        var tp = server.join("Angler");
        server.tick(40);
        bp = Compat.player(tp.player());
        var loc = tp.player().location();
        at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
        var sp = server.internals().players().get(0);
        var id = server.onRegion(at, () -> {
            var h = new FishingHook(sp, sp.currentLevel, sp.currentLevel.nextEntityId(), 0, 0);
            sp.currentLevel.addFreshEntity(h);
            return h.uuid();
        });
        hook = (FishHook) server.onRegion(at, () -> Bukkit.getEntity(id));
    }

    @AfterAll
    void stop() { server.close(); }

    private <T> T on(java.util.function.Supplier<T> s) { return server.onRegion(at, s); }

    @Test
    void defaultsMatchPaper() {
        assertEquals(100, on(hook::getMinWaitTime));
        assertEquals(600, on(hook::getMaxWaitTime));
        assertEquals(20, on(hook::getMinLureTime));
        assertEquals(80, on(hook::getMaxLureTime));
        assertEquals(0.0F, on(hook::getMinLureAngle));
        assertEquals(360.0F, on(hook::getMaxLureAngle));
        assertTrue(on(hook::getApplyLure));
        assertTrue(on(hook::isRainInfluenced));
        assertTrue(on(hook::isSkyInfluenced));
        assertEquals(FishHook.HookState.UNHOOKED, on(hook::getState));
        assertEquals(0.002, on(hook::getBiteChance), 1e-12);
    }

    @Test
    void settersValidateLikePaper() {
        on(() -> { hook.setWaitTime(50, 90); hook.setLureTime(5, 15); hook.setLureAngle(10F, 20F); return null; });
        assertEquals(50, on(hook::getMinWaitTime));
        assertEquals(90, on(hook::getMaxWaitTime));
        assertEquals(15, on(hook::getMaxLureTime));
        assertEquals(20F, on(hook::getMaxLureAngle));
        assertThrows(IllegalArgumentException.class, () -> on(() -> { hook.setMinWaitTime(91); return null; }));
        assertThrows(IllegalArgumentException.class, () -> on(() -> { hook.setMaxWaitTime(49); return null; }));
        assertThrows(IllegalArgumentException.class, () -> on(() -> { hook.setLureAngle(5F, 1F); return null; }));
        assertThrows(IllegalArgumentException.class, () -> on(() -> { hook.setBiteChance(1.5); return null; }));
        assertThrows(IllegalArgumentException.class, () -> on(() -> { hook.setTimeUntilBite(0); return null; }));
        on(() -> { hook.setBiteChance(0.5); hook.setSkyInfluenced(false); hook.setRainInfluenced(false); hook.setApplyLure(false); return null; });
        assertEquals(0.5, on(hook::getBiteChance), 1e-12);
        assertFalse(on(hook::isSkyInfluenced));
        assertFalse(on(hook::isRainInfluenced));
        assertFalse(on(hook::getApplyLure));
        on(() -> { hook.setWaitTime(100, 600); hook.setLureTime(20, 80); hook.setLureAngle(0F, 360F); hook.setSkyInfluenced(true); hook.setRainInfluenced(true); hook.setApplyLure(true); return null; });
    }

    @Test
    void waitAndBiteTimers() {
        on(() -> { hook.setWaitTime(70, 70); hook.resetFishingState(); return null; });
        assertEquals(70, on(hook::getWaitTime), "applyLure 켜짐, 낚시 속도 0 → 기다림 범위 값 그대로");
        assertEquals(0, on(hook::getTimeUntilBite));
        on(() -> { hook.setTimeUntilBite(10); return null; });
        assertEquals(10, on(hook::getTimeUntilBite));
        assertEquals(0, on(hook::getWaitTime), "끌리는 중이 아니었으므로 끌림을 끝낸다");
        on(() -> { hook.setWaitTime(100, 600); return null; });
    }

    @Test
    void hookedEntityAndPull() {
        assertNull(on(hook::getHookedEntity));
        assertFalse(on(hook::pullHookedEntity));
        on(() -> { hook.setHookedEntity(bp); return null; });
        assertEquals(bp.getUniqueId(), on(() -> hook.getHookedEntity().getUniqueId()));
        assertTrue(on(hook::pullHookedEntity));
        on(() -> { hook.setHookedEntity(null); return null; });
        assertNull(on(hook::getHookedEntity));
    }
}
