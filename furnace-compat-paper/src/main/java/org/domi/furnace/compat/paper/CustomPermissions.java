// 서버 권한 파일(Paper CraftServer.loadCustomPermissions, bukkit.yml settings.permissions-file 자리).
// 설정: plugins.compat.permissions-file(기본 permissions.yml, 서버 작업 디렉터리 기준), plugins.compat.permissions-before-plugins(기본 켜짐 —
// Paper paper-global.yml misc.load-permissions-yml-before-plugins). 켜져 있으면 시작 때 플러그인을 켜기 전에, 꺼져 있으면 다 켠 뒤 읽는다.
package org.domi.furnace.compat.paper;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import org.bukkit.permissions.Permission;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.compat.CompatOptions;

public final class CustomPermissions {

    public static final String FILE_KEY = "plugins.compat.permissions-file";
    public static final String BEFORE_PLUGINS_KEY = "plugins.compat.permissions-before-plugins";
    static final String DEFAULT_FILE = "permissions.yml";

    private CustomPermissions() {}

    /** 권한 파일 이름(설정 그대로 — Paper 로그에 찍히는 모양). */
    static String fileName() {
        String v = CompatOptions.get(Furnace.server(), FILE_KEY);
        return v == null ? DEFAULT_FILE : v;
    }

    /** permissions.yml 을 플러그인 권한보다 먼저 읽는가(Paper 기본 true). */
    public static boolean beforePlugins() { return !"false".equals(CompatOptions.get(Furnace.server(), BEFORE_PLUGINS_KEY)); }

    /** 서버 작업 디렉터리 기준 파일. */
    public static File file(String name) {
        File f = new File(name);
        if (f.isAbsolute()) return f;
        java.nio.file.Path dir;
        try {
            dir = org.domi.furnace.compat.CompatInternals.get().serverDirectory();
        } catch (UnsupportedOperationException e) {
            dir = java.nio.file.Path.of("");
        }
        return dir.resolve(name).toFile();
    }

    /** Paper loadCustomPermissions 와 같은 순서·문구. 파일이 없으면 빈 파일을 만들고 끝. */
    public static void load(org.bukkit.Server server) {
        String file = fileName();
        File path = file(file);
        FileInputStream stream;
        try {
            stream = new FileInputStream(path);
        } catch (FileNotFoundException ex) {
            try {
                path.createNewFile();
            } catch (IOException ignored) {
                // Paper 도 조용히 넘어간다
            }
            return;
        }
        Map<String, Object> perms;
        try {
            // Paper 는 SnakeYAML 로 읽는다 — 같은 YAML 1.1 해석기(서버 설정 읽기)로. 빈 파일은 Paper 처럼 null
            String text = new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            perms = text.isBlank() ? null : org.domi.furnace.api.config.ConfigFormat.YAML.parse(text).toMap();
        } catch (org.domi.furnace.api.config.ConfigParseException ex) {
            server.getLogger().log(Level.WARNING, "Server permissions file " + file + " is not valid YAML: " + ex.toString());
            return;
        } catch (Throwable ex) {
            server.getLogger().log(Level.WARNING, "Server permissions file " + file + " is not valid YAML.", ex);
            return;
        } finally {
            try {
                stream.close();
            } catch (IOException ignored) {
                // 닫기 실패는 무시(Paper)
            }
        }
        if (perms == null) {
            server.getLogger().log(Level.INFO, "Server permissions file " + file + " is empty, ignoring it");
            return;
        }
        List<Permission> list = Permission.loadPermissions(perms, "Permission node '%s' in " + file + " is invalid", Permission.DEFAULT_PERMISSION);
        for (Permission perm : list) {
            try {
                server.getPluginManager().addPermission(perm);
            } catch (IllegalArgumentException ex) {
                server.getLogger().log(Level.SEVERE, "Permission in " + file + " was already defined", ex);
            }
        }
    }
}
