// 바닐라 NotificationService — 서버에서 일어난 일을 관리 접속에 알리는 구멍. 관리 서버를 켜지 않으면 아무 일도 하지 않는다.
// 어느 스레드에서 불러도 된다(받는 쪽은 서버 상태를 바꾸지 않고 보내기만 한다).
package org.domi.furnace.server.management;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.players.GameProfile;
import org.domi.furnace.server.players.IpBanListEntry;
import org.domi.furnace.server.players.ServerOpListEntry;
import org.domi.furnace.server.players.UserBanListEntry;

@VanillaPort("net.minecraft.server.notifications.NotificationService")
public interface ServerNotifications {

    ServerNotifications NONE = new ServerNotifications() {};

    default void playerJoined(Player player) {}
    default void playerLeft(Player player) {}
    default void serverStarted() {}
    default void serverShuttingDown() {}
    default void serverSaveStarted() {}
    default void serverSaveCompleted() {}
    default void playerOped(ServerOpListEntry entry) {}
    default void playerDeoped(ServerOpListEntry entry) {}
    default void playerAddedToAllowlist(GameProfile player) {}
    default void playerRemovedFromAllowlist(GameProfile player) {}
    default void ipBanned(IpBanListEntry entry) {}
    default void ipUnbanned(String ip) {}
    default void playerBanned(UserBanListEntry entry) {}
    default void playerUnbanned(GameProfile player) {}
    default void onGameRuleChanged(String key, String value, boolean isBoolean) {}
    default void statusHeartbeat() {}
}
