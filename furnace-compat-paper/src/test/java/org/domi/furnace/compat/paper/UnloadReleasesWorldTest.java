package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** 내린 월드(생성기·청크, 하나에 수십 MB)를 아무도 붙들지 않는다 — 어댑터 월드 표, 생성 대기열에 남은 스폰 청크, 생성기의 압축 예약이 붙들었다. */
class UnloadReleasesWorldTest {

    /** 기본(노이즈) 월드를 만들어 청크 하나를 올리고, 스폰 청크를 준비하는 도중에 내린다. */
    private static void createAndUnload(int i, List<WeakReference<Object>> gone) throws Exception {
        World w = new WorldCreator("gone" + i).seed(i).createWorld();
        CraftWorld cw = (CraftWorld) w;
        assertTrue(cw.furnaceHandle().loadChunkAsync(0, 0, true).get(60, TimeUnit.SECONDS));
        gone.add(new WeakReference<>(cw));
        gone.add(new WeakReference<>(cw.getHandle()));
        gone.add(new WeakReference<>(cw.furnaceHandle()));
        gone.add(new WeakReference<>(((org.domi.furnace.server.plugin.WorldHandle) cw.furnaceHandle()).handle()));
        assertTrue(Bukkit.unloadWorld(w, false));
    }

    @Test
    void unloadedWorldsAreCollected() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).multiWorld(true).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            List<WeakReference<Object>> gone = new ArrayList<>();
            for (int i = 0; i < 3; i++) createAndUnload(i, gone);
            for (int i = 0; i < 200 && gone.stream().anyMatch(r -> r.get() != null); i++) {
                server.tick(1);
                System.gc();
                Thread.sleep(50);
            }
            assertEquals(List.of(), gone.stream().map(WeakReference::get).filter(java.util.Objects::nonNull).map(o -> o.getClass().getSimpleName()).toList(),
                    "내린 월드를 아직 붙들고 있다");
            assertFalse(Bukkit.getWorlds().stream().anyMatch(w -> w.getName().startsWith("gone")));
        }
    }
}
