package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Paper 서버 권한 파일(permissions.yml)과 {@code Server#reloadPermissions}: 플러그인보다 먼저(기본)·나중에 읽기, 겹친 노드는 먼저 올린 쪽이 남기,
 * 없는 파일은 빈 파일로 만들기, 다시 읽기 때 플러그인·Bukkit 기본 권한까지 다시 올리기. plugin.yml permissions 는 {@code getPermissions} 로도 보인다.
 */
class CustomPermissionsTest {

    private static final String YML = """
            name: Perms
            version: '1'
            main: perms.PermsPlugin
            api-version: '1.21'
            default-permission: not op
            permissions:
              perms.use:
                default: true
              perms.admin:
                description: admin
              perms.shared:
                default: true
            """;

    private static final String PLUGIN = """
            package perms;
            public final class PermsPlugin extends org.bukkit.plugin.java.JavaPlugin {}
            """;

    @TempDir
    Path tmp;

    private FurnaceTestServer start(Path permsFile, boolean beforePlugins) throws Exception {
        Path jar = JarCompiler.jar(tmp.resolve("perms.jar"), YML, Map.of("perms.PermsPlugin", PLUGIN));
        var b = FurnaceTestServer.builder().failFast(false).pluginJar(jar)
                .compatOption(CustomPermissions.FILE_KEY, permsFile.toAbsolutePath().toString());
        if (!beforePlugins) b.compatOption(CustomPermissions.BEFORE_PLUGINS_KEY, "false");
        return b.start();
    }

    @Test
    void permissionsFileLoadsBeforePluginsAndWinsOverlaps() throws Exception {
        Path file = tmp.resolve("perms-a.yml");
        Files.writeString(file, """
                server.vip:
                  default: true
                  children:
                    server.vip.chat: true
                perms.shared:
                  default: false
                """);
        try (FurnaceTestServer server = start(file, true); TestPlayer tp = server.join("Dana")) {
            PluginManager pm = Bukkit.getPluginManager();
            Permission vip = pm.getPermission("server.vip");
            assertNotNull(vip);
            assertEquals(PermissionDefault.TRUE, vip.getDefault());
            assertEquals(Map.of("server.vip.chat", true), vip.getChildren());
            assertEquals(PermissionDefault.FALSE, pm.getPermission("perms.shared").getDefault(), "먼저 읽은 파일 쪽이 남는다(플러그인 것은 경고 뒤 빠짐)");
            assertEquals(PermissionDefault.NOT_OP, pm.getPermission("perms.admin").getDefault(), "default-permission 이 기본값");
            Player dana = Bukkit.getPlayerExact("Dana");
            assertTrue(dana.hasPermission("server.vip.chat"));
            assertFalse(dana.hasPermission("perms.shared"));

            Plugin plugin = pm.getPlugin("Perms");
            List<Permission> declared = plugin.getDescription().getPermissions();
            assertEquals(List.of("perms.use", "perms.admin", "perms.shared"), declared.stream().map(Permission::getName).toList());
            assertEquals(PermissionDefault.NOT_OP, plugin.getDescription().getPermissionDefault());

            // 다시 읽기: 파일을 바꾸면 새 노드가 올라가고, 플러그인·Bukkit 기본 권한도 그대로 다시 있다
            Files.writeString(file, """
                    server.newnode:
                      default: op
                    """);
            server.onGlobal(() -> {
                Bukkit.reloadPermissions();
                return null;
            });
            assertNull(pm.getPermission("server.vip"), "지운 노드는 사라진다");
            assertEquals(PermissionDefault.OP, pm.getPermission("server.newnode").getDefault());
            assertEquals(PermissionDefault.TRUE, pm.getPermission("perms.shared").getDefault(), "겹침이 없어지면 플러그인 값");
            assertNotNull(pm.getPermission("perms.use"));
            assertNotNull(pm.getPermission("craftbukkit"));
            assertNotNull(pm.getPermission("minecraft.command.me"));
        }
    }

    @Test
    void afterPluginsLetsPluginsWinAndMissingFileIsCreated() throws Exception {
        Path file = tmp.resolve("perms-b.yml");
        Files.writeString(file, """
                perms.shared:
                  default: false
                """);
        try (FurnaceTestServer server = start(file, false)) {
            assertEquals(PermissionDefault.TRUE, Bukkit.getPluginManager().getPermission("perms.shared").getDefault(),
                    "플러그인을 다 켠 뒤 읽으면 플러그인 쪽이 남는다(파일 것은 오류 뒤 빠짐)");
        }
        Path missing = tmp.resolve("sub-missing.yml");
        try (FurnaceTestServer server = start(missing, true)) {
            assertTrue(Files.exists(missing), "없는 권한 파일은 빈 파일로 만든다(Paper)");
            assertNotNull(Bukkit.getPluginManager().getPermission("perms.use"));
        }
    }
}
