// 12-27 에 채운 Paper 내부 멤버 가운데 전체 껍데기 없이 볼 수 있는 것: 플러그인이 만든 전역 스케줄러, 플러그인 의존 그래프, 이벤트 처리기 목록의 주인 이름.
package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.papermc.paper.plugin.manager.PaperPluginManagerImpl;
import io.papermc.paper.threadedregions.scheduler.FoliaGlobalRegionScheduler;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.Plugin;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FilledPaperMembersTest {

    /** 처리기 목록을 스스로 만드는 플러그인 이벤트. */
    public static final class ProbeEvent extends Event {
        private static final HandlerList HANDLERS = new HandlerList();

        @Override
        public HandlerList getHandlers() { return HANDLERS; }

        public static HandlerList getHandlerList() { return HANDLERS; }
    }

    @TempDir
    Path tmp;

    private Path jar(String name, String extra) throws Exception {
        String main = "filled." + name + "Plugin";
        return JarCompiler.jar(tmp.resolve(name + ".jar"), "name: " + name + "\nversion: '1'\nmain: " + main + "\napi-version: '1.20'\n" + extra,
                Map.of(main, "package filled; public final class " + name + "Plugin extends org.bukkit.plugin.java.JavaPlugin {}"));
    }

    @Test
    void ownGlobalSchedulerRunsWhenItsOwnerTicksIt() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar("Base", "")).start()) {
            Plugin plugin = Bukkit.getPluginManager().getPlugin("Base");
            FoliaGlobalRegionScheduler own = new FoliaGlobalRegionScheduler();
            List<String> ran = new ArrayList<>();
            own.runDelayed(plugin, t -> ran.add("once"), 2);
            ScheduledTask repeating = own.runAtFixedRate(plugin, t -> ran.add("every"), 1, 2);
            server.tick(3);
            assertEquals(List.of(), ran, "서버 틱과는 따로 돈다");
            own.tick();
            assertEquals(List.of("every"), ran);
            own.tick();
            own.tick();
            assertEquals(List.of("every", "once", "every"), ran);
            assertEquals(ScheduledTask.CancelledState.CANCELLED_BY_CALLER, repeating.cancel());
            own.tick();
            own.tick();
            assertEquals(3, ran.size());

            // 서버의 것은 서버가 돌린다: 플러그인이 한 번 더 돌리면 작업이 두 번 돈다
            var servers = (FoliaGlobalRegionScheduler) Bukkit.getGlobalRegionScheduler();
            assertThrows(UnsupportedOperationException.class, servers::tick);
        }
    }

    @Test
    void dependencyGraphFollowsLoadedPluginsAndKeepsEdits() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false)
                .pluginJar(jar("Base", "provides: [OldBase]\n")).pluginJar(jar("Child", "depend: [Base]\n")).start()) {
            var manager = PaperPluginManagerImpl.getInstance();
            var graph = manager.getInstanceManagerGraph();
            assertTrue(graph.hasEdgeConnecting("Child", "Base"));
            assertFalse(graph.hasEdgeConnecting("Base", "Child"));
            assertTrue(manager.hasDependency("Base"));
            assertFalse(manager.hasDependency("Missing"));

            Plugin base = Bukkit.getPluginManager().getPlugin("Base"), child = Bukkit.getPluginManager().getPlugin("Child");
            assertTrue(manager.isTransitiveDependency(child.getPluginMeta(), base.getPluginMeta()));
            assertFalse(manager.isTransitiveDependency(base.getPluginMeta(), child.getPluginMeta()));
            graph.putEdge("Base", "Child");   // 플러그인 관리 플러그인이 하듯 직접 잇는다
            assertTrue(manager.isTransitiveDependency(base.getPluginMeta(), child.getPluginMeta()));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void handlerListRemembersItsEventClass() throws Exception {
        ProbeEvent.getHandlerList();
        var field = HandlerList.class.getDeclaredField("EVENT_TYPES");
        field.setAccessible(true);
        assertTrue(((Set<String>) field.get(null)).contains(ProbeEvent.class.getName()));
    }
}
