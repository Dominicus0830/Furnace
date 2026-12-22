// 점검 묶음 마: 부트스트랩의 LifecycleEvents.STORAGE 로 등록한 저장 백엔드를 서버 시작이 기본 차원에 붙이는 길(furnace.properties world-storage.*).
// 키를 안 정하면 바닐라, 정한 키가 없으면 시작하지 않음.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import org.domi.furnace.api.plugin.bootstrap.BootstrapContext;
import org.domi.furnace.api.plugin.bootstrap.PluginBootstrap;
import org.domi.furnace.api.plugin.lifecycle.LifecycleEvents;
import org.domi.furnace.api.storage.MemoryChunkStorage;
import org.domi.furnace.api.storage.WorldStorageContext;
import org.domi.furnace.server.FurnaceMainAccess;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StorageBootstrapTest {

    private static final String P = "org.domi.furnace.server.plugin.StorageBootstrapTest$";

    /** 받은 월드 정보. */
    static final java.util.List<WorldStorageContext> OPENED = new java.util.concurrent.CopyOnWriteArrayList<>();

    public static final class DbBoot implements PluginBootstrap {
        @Override
        public void bootstrap(BootstrapContext ctx) {
            ctx.lifecycle().register(LifecycleEvents.STORAGE, reg -> reg.worldStorage("db", c -> {
                OPENED.add(c);
                return new MemoryChunkStorage();
            }));
        }
    }

    public static final class Db extends org.domi.furnace.api.plugin.FurnacePlugin {}

    @TempDir Path tmp;

    @Test
    void storageRegisteredInBootstrapIsUsedForDefaultDimensions() throws Exception {
        OPENED.clear();
        Path dir = tmp.resolve("plugins");
        PluginBootstrapTest.jar(dir.resolve("db.jar"), "name: Db\nversion: 1\nmain: " + P + "Db\nbootstrapper: " + P + "DbBoot\n", Map.of());
        PluginBootstrapper boot = PluginBootstrapper.bootstrap(dir);
        assertNull(boot.storage().world("db:db"), "STORAGE 훅은 월드를 만들기 직전에 돈다");
        boot.collectStorage();
        assertNotNull(boot.storage().world("db:db"));

        Properties p = new Properties();
        p.setProperty("world-storage.overworld", "db:db");
        p.setProperty("world-storage.the_end", "db:missing");
        var settings = org.domi.furnace.server.world.WorldSettingsAccess.from(p);
        var bound = FurnaceMainAccess.openDefaultStorage(boot, settings, "minecraft:overworld", "world", 5L, tmp.resolve("world"));
        assertNotNull(bound);
        assertEquals("db:db", bound.key());
        assertEquals(java.util.List.of(new WorldStorageContext("world", "minecraft:overworld", 5L, tmp.resolve("world"))), OPENED);
        assertNull(FurnaceMainAccess.openDefaultStorage(boot, settings, "minecraft:the_nether", "world_nether", 5L, tmp), "정하지 않은 차원은 바닐라");
        var e = assertThrows(IllegalStateException.class,
                () -> FurnaceMainAccess.openDefaultStorage(boot, settings, "minecraft:the_end", "world_the_end", 5L, tmp), "없는 키면 시작하지 않는다");
        assertTrue(e.getMessage().contains("db:missing"));

        boot.forget("Db");
        assertNull(boot.storage().world("db:db"), "플러그인이 빠지면 새로 여는 월드는 그 키를 못 찾는다");
    }
}
