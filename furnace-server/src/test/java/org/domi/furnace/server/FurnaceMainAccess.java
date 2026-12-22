// 시험용: FurnaceMain 의 패키지 전용 도움 함수를 다른 패키지 시험이 부른다.
package org.domi.furnace.server;

public final class FurnaceMainAccess {

    private FurnaceMainAccess() {}

    public static org.domi.furnace.server.world.anvil.PluginChunkStorage openDefaultStorage(org.domi.furnace.server.plugin.PluginBootstrapper boot,
            org.domi.furnace.server.world.WorldSettings settings, String levelKey, String worldName, long seed, java.nio.file.Path dir)
            throws java.io.IOException {
        return FurnaceMain.openDefaultStorage(boot, settings, levelKey, worldName, seed, dir);
    }
}
