package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.craftbukkit.util.ApiVersion;
import org.domi.furnace.api.GameVersion;
import org.junit.jupiter.api.Test;

/** api-version 규칙: plugin.yml 은 이 서버 판까지, paper-plugin.yml 은 1.19 이상이면 더 새것도(Paper 와 같다). */
class PluginApiVersionTest {

    private static String apiOf(String file, String api) {
        CompatFormat format = new CompatFormat();
        var d = format.readDescriptor(file, "name: Api\nversion: '1'\nmain: a.B\n" + (api == null ? "" : "api-version: '" + api + "'\n"));
        return format.bukkitDescription(d).getAPIVersion();
    }

    /** 이 서버 판에서 끝자리를 하나 올린 판. */
    private static String next() {
        String[] p = ApiVersion.CURRENT.getVersionString().split("\\.");
        return p[0] + "." + p[1] + "." + (Integer.parseInt(p[2]) + 1);
    }

    @Test
    void ceilingFollowsTheServerVersion() {
        assertEquals(GameVersion.MINECRAFT, apiOf("plugin.yml", GameVersion.MINECRAFT));
        assertFalse(CompatFormat.isNewerThanServerApi(GameVersion.MINECRAFT));
        assertTrue(CompatFormat.isNewerThanServerApi(next()));
    }

    @Test
    void pluginYmlRejectsNewerVersions() {
        assertTrue(assertThrows(IllegalArgumentException.class, () -> apiOf("plugin.yml", next())).getMessage().contains("Unsupported API version " + next()));
        assertThrows(IllegalArgumentException.class, () -> apiOf("plugin.yml", "26.1"));
        assertThrows(IllegalArgumentException.class, () -> apiOf("plugin.yml", "1"), "Paper 는 두 칸이나 세 칸만 읽는다");
        assertThrows(IllegalArgumentException.class, () -> apiOf("plugin.yml", "x.y"));
    }

    @Test
    void pluginYmlAcceptsOldAndMissingVersions() {
        assertNull(apiOf("plugin.yml", null));
        assertEquals("none", apiOf("plugin.yml", "none"));
        assertEquals("1.13", apiOf("plugin.yml", "1.13"));
    }

    @Test
    void paperPluginYmlAcceptsNewerVersions() {
        assertEquals(next(), apiOf("paper-plugin.yml", next()));
        assertEquals("26.1.0", apiOf("paper-plugin.yml", "26.1"));
        assertEquals("1.19.0", apiOf("paper-plugin.yml", "1.19"));
    }

    @Test
    void paperPluginYmlNeedsAtLeast119() {
        assertTrue(assertThrows(IllegalArgumentException.class, () -> apiOf("paper-plugin.yml", "1.18.2")).getMessage().contains("1.18.2 is too old for a paper plugin!"));
        assertThrows(IllegalArgumentException.class, () -> apiOf("paper-plugin.yml", null));
        assertThrows(IllegalArgumentException.class, () -> apiOf("paper-plugin.yml", "none"));
    }
}
