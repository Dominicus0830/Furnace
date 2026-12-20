package org.bukkit.craftbukkit.util;

import java.util.HashSet;
import net.minecraft.server.MinecraftServer;
import org.bukkit.entity.Player;

/** Paper 의 같은 이름 클래스: 처음 쓸 때 접속자 전체로 채워지는 늦은 집합(채팅·명령 이벤트 받는 사람). */
public class LazyPlayerSet extends LazyHashSet<Player> {

    private final MinecraftServer server;

    public LazyPlayerSet(MinecraftServer server) {
        this.server = server;
    }

    @Override
    protected HashSet<Player> makeReference() {
        com.google.common.base.Preconditions.checkState(reference == null, "Reference already created!");
        return makePlayerSet(server);
    }

    public static HashSet<Player> makePlayerSet(MinecraftServer server) {
        var players = server.getPlayerList().getPlayers();
        HashSet<Player> reference = new HashSet<>(players.size());
        for (var player : players) reference.add(player.getBukkitEntity());
        return reference;
    }
}
