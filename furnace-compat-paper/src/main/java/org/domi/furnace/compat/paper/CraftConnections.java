// io.papermc.paper.connection 의 몸: 접속 단계(서버의 PlayerConnection 위)와 플레이 단계(Player 위).
package org.domi.furnace.compat.paper;

import com.destroystokyo.paper.ClientOption;
import com.destroystokyo.paper.profile.PlayerProfile;
import io.papermc.paper.connection.PlayerConfigurationConnection;
import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.connection.PlayerLoginConnection;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.ServerLinks;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public final class CraftConnections {

    private CraftConnections() {}

    /** 로그인 단계의 연결(AsyncPlayerPreLoginEvent). 연결이 없으면(시험·내부 호출) null. */
    public static PlayerLoginConnection login(org.domi.furnace.api.net.PlayerConnection connection, PlayerProfile profile) {
        return connection == null ? null : new Login(connection, profile);
    }

    /** 플레이 중인 플레이어의 연결(Player#getConnection). */
    public static PlayerGameConnection game(Player player) { return new Game(player); }

    /** 설정 단계 모양의 연결(PlayerLinksSendEvent: Furnace 는 플레이 단계에서 부른다). */
    public static PlayerConfigurationConnection configuration(Player player) { return new Configuration(player); }

    private record Login(org.domi.furnace.api.net.PlayerConnection handle, PlayerProfile profile) implements PlayerLoginConnection {
        @Override
        public PlayerProfile getAuthenticatedProfile() { return handle.uniqueId() == null ? null : profile; }

        @Override
        public PlayerProfile getUnsafeProfile() { return profile; }

        @Override
        public void disconnect(Component component) { handle.disconnect(AdventureBridge.text(component)); }

        @Override
        public boolean isTransferred() { return handle.isTransferred(); }

        @Override
        public SocketAddress getAddress() { return handle.address(); }

        @Override
        public InetSocketAddress getClientAddress() { return handle.address(); }

        @Override
        public InetSocketAddress getVirtualHost() {
            return handle.hostname() == null ? null : InetSocketAddress.createUnresolved(handle.hostname(), handle.hostPort());
        }

        @Override
        public InetSocketAddress getHAProxyAddress() { return null; }

        @Override
        public CompletableFuture<byte[]> retrieveCookie(NamespacedKey key) { return handle.requestCookie(key.toString()); }
    }

    private abstract static class OfPlayer {
        final Player player;

        OfPlayer(Player player) { this.player = player; }

        public void disconnect(Component component) { player.kick(component); }

        public boolean isTransferred() { return player.isTransferred(); }

        public SocketAddress getAddress() { return player.getAddress(); }

        public InetSocketAddress getClientAddress() { return player.getAddress(); }

        public InetSocketAddress getVirtualHost() { return player instanceof com.destroystokyo.paper.network.NetworkClient client ? client.getVirtualHost() : null; }

        public InetSocketAddress getHAProxyAddress() { return player.getHAProxyAddress(); }

        public CompletableFuture<byte[]> retrieveCookie(NamespacedKey key) { return player.retrieveCookie(key); }

        public void storeCookie(NamespacedKey key, byte[] value) { player.storeCookie(key, value); }

        public void sendReportDetails(Map<String, String> details) {
            throw new UnsupportedOperationException("sendReportDetails is not supported yet");
        }

        public void sendLinks(ServerLinks links) { player.sendLinks(links); }

        public void transfer(String host, int port) { player.transfer(host, port); }

        public <T> T getClientOption(ClientOption<T> type) { return player.getClientOption(type); }

        public void sendPluginMessage(Plugin source, String channel, byte[] message) { player.sendPluginMessage(source, channel, message); }

        public Set<String> getListeningPluginChannels() { return player.getListeningPluginChannels(); }
    }

    private static final class Game extends OfPlayer implements PlayerGameConnection {
        Game(Player player) { super(player); }

        @Override
        public Player getPlayer() { return player; }

        @Override
        public void reenterConfiguration() { throw new UnsupportedOperationException("reenterConfiguration is not supported yet"); }
    }

    private static final class Configuration extends OfPlayer implements PlayerConfigurationConnection {
        Configuration(Player player) { super(player); }

        @Override
        public Audience getAudience() { return player; }

        @Override
        public PlayerProfile getProfile() { return player.getPlayerProfile(); }

        @Override
        public void clearChat() { throw new UnsupportedOperationException("clearChat is only available during the configuration phase"); }

        @Override
        public void completeReconfiguration() { throw new UnsupportedOperationException("completeReconfiguration is not supported yet"); }
    }
}
