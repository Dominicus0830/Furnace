package net.minecraft.server.network;

import net.minecraft.network.PacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerPlayer;

/**
 * 서버 쪽 연결 공통 처리자 shim(Mojang 이름, H7c): {@code player.connection.send(packet)}.
 * {@code connection} 필드는 바닐라처럼 있고 그 채널은 가상 채널이다({@link net.minecraft.network.Connection}) — 보내는 쪽 가로채기는 되고 들어오는 쪽은 아직이다.
 */
class ServerCommonPacketListenerImpl {

    /** Paper 필드(공통 처리자의 플레이어) — Paper 몸통이 이 이름으로 읽는다. */
    protected final ServerPlayer player;

    /** Paper 필드(CraftServer). */
    protected final org.bukkit.craftbukkit.CraftServer cserver = org.bukkit.craftbukkit.CraftServer.INSTANCE;

    /** 바닐라: 이 접속의 연결(패킷 라이브러리가 형식으로 이 필드를 찾는다). */
    protected final net.minecraft.network.Connection connection;

    protected ServerCommonPacketListenerImpl(ServerPlayer owner) {
        this.player = owner;
        this.connection = new net.minecraft.network.Connection(this);
    }

    private org.domi.furnace.api.entity.Player f() { return player.getBukkitEntity().furnaceHandle(); }

    /**
     * 패킷을 보낸다 — 바닐라처럼 연결({@code connection.send})의 이벤트 루프 작업으로 올려 패킷 라이브러리가 가로챌 수 있게 하고,
     * 실행되면 Furnace 패킷으로 바뀌어 나간다({@link org.domi.furnace.compat.nms.PacketDelivery}: 묶음·변환 규칙·오류).
     */
    public void send(Packet<?> packet) {
        connection.send(packet);
    }

    /** 호환 모듈 전용: 접속이 끝났다 — 연결의 가상 채널을 닫는다. */
    public void compatDisconnected() { connection.disconnected(); }

    /** 호환 모듈 전용(ProtocolLib 다리 2b-2): 이 접속의 연결. */
    public net.minecraft.network.Connection compatConnection() { return connection; }

    /** 호환 모듈 전용: 이 접속의 Furnace 플레이어(패킷을 실제로 내보낼 곳). */
    public org.domi.furnace.api.entity.Player furnacePlayer() { return f(); }

    /** Paper(더는 쓰지 않음 표시): 원인 없이 부르면 UNKNOWN. */
    public void disconnect(Component reason) { disconnect(reason, org.bukkit.event.player.PlayerKickEvent.Cause.UNKNOWN); }

    /** Paper: 원인과 함께 연결을 끊는다 — 내보내기 이벤트의 원인 칸. 이름이 없는 원인은 UNKNOWN. */
    public void disconnect(Component reason, org.bukkit.event.player.PlayerKickEvent.Cause cause) {
        f().kick(Component.furnace(reason), furnaceCause(cause));
    }

    /** Paper adventure: 원인 없이 부르면 UNKNOWN. */
    public void disconnect(net.kyori.adventure.text.Component reason) { disconnect(reason, org.bukkit.event.player.PlayerKickEvent.Cause.UNKNOWN); }

    /** Paper adventure: 글을 JSON 으로 옮겨 그대로 이유로 쓴다. */
    public void disconnect(net.kyori.adventure.text.Component reason, org.bukkit.event.player.PlayerKickEvent.Cause cause) {
        f().kick(org.domi.furnace.api.text.serializer.JsonTextSerializer.json().deserialize(
                net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().serialize(reason)), furnaceCause(cause));
    }

    private static org.domi.furnace.api.event.player.PlayerKickEvent.Cause furnaceCause(org.bukkit.event.player.PlayerKickEvent.Cause cause) {
        try {
            return org.domi.furnace.api.event.player.PlayerKickEvent.Cause.valueOf(cause.name());
        } catch (IllegalArgumentException e) {
            return org.domi.furnace.api.event.player.PlayerKickEvent.Cause.UNKNOWN;
        }
    }

    /** Paper TransferCookieConnection: 다른 서버에서 전송(transfer)으로 들어온 연결인가. */
    public boolean isTransferred() {
        var c = f().connection();
        return c != null && c.isTransferred();
    }

    /** Paper TransferCookieConnection: 이 shim 은 접속 후(게임) 단계 하나뿐이라 늘 PLAY 다. */
    public net.minecraft.network.ConnectionProtocol getProtocol() { return net.minecraft.network.ConnectionProtocol.PLAY; }

    /** Paper TransferCookieConnection: {@link #send} 와 같다. */
    public void sendPacket(Packet<?> packet) { send(packet); }

    /** Paper TransferCookieConnection: 원인과 함께 내보낸다(내보내기 이벤트의 원인 칸). 이름이 없는 원인은 UNKNOWN. */
    public void kickPlayer(Component reason, org.bukkit.event.player.PlayerKickEvent.Cause cause) { disconnect(reason, cause); }

    /** 바닐라: 지연(ms). */
    public int latency() { return f().ping(); }

    @Override
    public boolean isAcceptingMessages() { return f().isOnline(); }
}
