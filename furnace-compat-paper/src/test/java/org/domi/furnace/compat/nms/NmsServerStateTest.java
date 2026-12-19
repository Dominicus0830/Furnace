package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import net.minecraft.server.MinecraftServer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** {@code MinecraftServer} 설정성 필드 리다이렉트(playerIdleTimeout·motd·localIp·preventProxyConnections)가 서버 값을 준다. */
class NmsServerStateTest {

    @Test
    void settingFieldsFollowTheServer() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            var mc = MinecraftServer.getServer();
            int before = NmsServerState.playerIdleTimeout(mc);
            assertEquals(CraftServer.INSTANCE.getIdleTimeout(), before);
            NmsServerState.playerIdleTimeout(mc, before + 7);
            assertEquals(before + 7, CraftServer.INSTANCE.getIdleTimeout());
            assertEquals(before + 7, mc.getPlayerIdleTimeout());
            NmsServerState.playerIdleTimeout(mc, before);

            assertEquals(CraftServer.INSTANCE.motd(), NmsServerState.motd(mc));
            assertEquals("", NmsServerState.localIp(mc));
            assertFalse(NmsServerState.preventProxyConnections(mc));
            assertEquals(CraftServer.INSTANCE.getAllowFlight(), NmsServerState.allowFlight(mc));
            assertEquals(true, NmsServerState.pvp(mc));
            assertFalse(NmsServerState.isRestarting(mc));
            var list = mc.getPlayerList();
            assertEquals(CraftServer.INSTANCE.getViewDistance(), NmsServerState.viewDistance(list));
            assertEquals(CraftServer.INSTANCE.getSimulationDistance(), NmsServerState.simulationDistance(list));
        }
    }
}
