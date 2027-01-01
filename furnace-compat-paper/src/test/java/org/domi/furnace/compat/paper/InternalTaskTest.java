package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.scheduler.CraftScheduler;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 플러그인이 부른 서버 이름 작업(Paper MCUtil.scheduleTask 가 쓰는 길)은 늦춘 만큼 뒤에 한 번 돌고, 주인은 부른 플러그인이다. */
public class InternalTaskTest {

    public static final List<String> LOG = new CopyOnWriteArrayList<>();

    private static final String PLUGIN = """
            package internal;
            public class Main extends org.bukkit.plugin.java.JavaPlugin {
                @Override public void onEnable() {
                    var log = org.domi.furnace.compat.paper.InternalTaskTest.LOG;
                    var scheduler = (org.bukkit.craftbukkit.scheduler.CraftScheduler) getServer().getScheduler();
                    var task = scheduler.scheduleInternalTask(() -> log.add("ran"), 3, "short");
                    scheduler.scheduleInternalTask(() -> log.add("too early"), 100000, null);
                    log.add("owner " + task.getOwner().getName() + " sync " + task.isSync());
                }
            }
            """;

    @TempDir
    Path tmp;

    @Test
    void internalTasksRunOnceUnderTheCallingPlugin() throws Exception {
        LOG.clear();
        Path jar = JarCompiler.jar(tmp.resolve("internal.jar"), "name: Internal\nversion: '1'\nmain: internal.Main\napi-version: '1.20'\n", Map.of("internal.Main", PLUGIN));
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            assertEquals("owner Internal sync true", LOG.get(0));
            server.tick(10);
            assertEquals(List.of("owner Internal sync true", "ran"), LOG);
            CraftScheduler scheduler = (CraftScheduler) Bukkit.getScheduler();
            assertThrows(UnsupportedNmsCall.class, () -> scheduler.scheduleInternalTask(() -> {}, 1, "no plugin"));
        }
    }
}
