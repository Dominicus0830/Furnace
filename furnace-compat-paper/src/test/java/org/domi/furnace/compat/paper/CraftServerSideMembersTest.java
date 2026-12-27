package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.bukkit.BanList;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.entity.Player;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;

/** Bukkit API 밖의 CraftBukkit 메서드(서버·보관함 묶음): NMS·반사로 부르는 플러그인이 예외 대신 Paper 와 같은 값을 받는다. */
class CraftServerSideMembersTest {

    private static Object call(Object target, Class<?> type, String name, Class<?>[] parameters, Object... args) throws Exception {
        var m = type.getDeclaredMethod(name, parameters);
        m.setAccessible(true);
        return m.invoke(target, args);
    }

    private static Object call(Object target, String name) throws Exception { return call(target, target.getClass(), name, new Class<?>[0]); }

    @Test
    void serverOfflinePlayerBanAndTaskMembers() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            TestPlayer tp = server.join("Iris");
            server.tick(2);
            Player p = Compat.player(tp.player());
            CraftServer craft = CraftServer.INSTANCE;

            assertEquals(1, craft.getOnlinePlayers().size());
            assertNotNull(craft.getServerIcon());
            assertNotNull(craft.getPlayerMetadata());
            assertEquals(-1, craft.getBukkitSpawnRadius());
            assertFalse(craft.getCommandBlockOverride("say"));

            var profile = new com.mojang.authlib.GameProfile(p.getUniqueId(), p.getName());
            org.bukkit.craftbukkit.ban.CraftProfileBanList bans = craft.getBanList(BanList.Type.PROFILE);
            bans.addBan(profile, "r", null, "s");
            assertNotNull(bans.getBanEntry(profile));
            assertTrue((boolean) call(bans, bans.getClass(), "isBanned", new Class<?>[] {com.mojang.authlib.GameProfile.class}, profile));
            call(bans, bans.getClass(), "pardon", new Class<?>[] {com.mojang.authlib.GameProfile.class}, profile);
            assertNull(bans.getBanEntry(profile));

            var offline = craft.getOfflinePlayer(UUID.randomUUID());
            assertSame(craft, call(offline, "getServer"));
            assertNull(call(offline, "getData"));   // 저장 파일이 없는 플레이어
            assertNotNull(call(offline, "getStatisticManager"));
        }
    }
}
