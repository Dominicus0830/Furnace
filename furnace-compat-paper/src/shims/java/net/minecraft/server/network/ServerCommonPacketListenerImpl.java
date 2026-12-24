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
    public final net.minecraft.network.Connection connection;   // Paper 는 public(접근 변환)

    /** 호환 모듈 전용: 서버 접속의 처리기가 아니라 플러그인이 월드 밖 플레이어에게 만들어 단 처리기인가(바닐라 생성자). */
    protected final boolean furnaceOwn;

    /**
     * 바닐라 생성자(가짜 플레이어 플러그인이 상속해 빈 연결로 만든다 — docs/compat/connection-handler-state-2026-12-23.md ⑤). 서버를 건드리지 않고 넘긴
     * 연결을 그대로 든다. 월드 밖 플레이어에게만 쓴다 — 접속한 플레이어에게 새 처리기를 붙이면 서버 연결과 어긋난다.
     */
    public ServerCommonPacketListenerImpl(net.minecraft.server.MinecraftServer server, net.minecraft.network.Connection connection,
                                          CommonListenerCookie clientData, ServerPlayer player) {
        boolean placed = !player.furnaceOutsideWorld() && player.furnacePluginMade();
        if (!player.furnaceOutsideWorld() && !placed) {
            throw new UnsupportedOperationException("a connected player keeps the server's own packet listener; this constructor is only for a player made with the ServerPlayer constructor or placed by a plugin");
        }
        this.player = player;
        this.connection = java.util.Objects.requireNonNull(connection, "connection");
        // 접속시킨 가짜 플레이어에 갈아 끼운 처리기: 보내기는 넘긴 연결의 send(Paper 와 같다), 내보내기는 서버로
        this.furnaceOwn = !placed;
        this.furnaceKeepAlive = placed ? null : new org.domi.furnace.compat.nms.NmsServerFields.DetachedKeepAlive();
        this.furnaceLatency = clientData == null ? 0 : clientData.latency();
    }

    /** 떨어진 처리기의 keep-alive 칸(서버 접속이 없어 이 객체가 든다). 그 밖에는 null. */
    private org.domi.furnace.api.internal.Internals.KeepAlive furnaceKeepAlive;
    private int furnaceLatency;

    /** 호환 모듈 전용. */
    public boolean compatOwn() { return furnaceOwn; }

    /** 호환 모듈 전용. */
    public org.domi.furnace.api.internal.Internals.KeepAlive compatKeepAlive() { return furnaceKeepAlive; }

    /** 호환 모듈 전용: 떨어진 처리기의 지연. */
    public int compatLatency() { return furnaceLatency; }

    /** 호환 모듈 전용. */
    public void compatLatency(int value) { furnaceLatency = value; }

    protected ServerCommonPacketListenerImpl(ServerPlayer owner) {
        this.player = owner;
        this.furnaceOwn = false;
        this.connection = net.minecraft.network.Connection.compatFor(this);
    }

    /** 호환 모듈 전용: 같은 연결을 이어받는 처리자(설정 단계). */
    protected ServerCommonPacketListenerImpl(ServerPlayer owner, net.minecraft.network.Connection link) {
        this.player = owner;
        this.furnaceOwn = false;
        this.connection = link;
    }

    /** Paper: 이 접속의 프로필. */
    public com.mojang.authlib.GameProfile getOwner() { return player.getGameProfile(); }

    private org.domi.furnace.api.entity.Player f() { return player.getBukkitEntity().furnaceHandle(); }

    /**
     * 패킷을 보낸다 — 바닐라처럼 연결({@code connection.send})의 이벤트 루프 작업으로 올려 패킷 라이브러리가 가로챌 수 있게 하고,
     * 실행되면 Furnace 패킷으로 바뀌어 나간다({@link org.domi.furnace.compat.nms.PacketDelivery}: 묶음·변환 규칙·오류).
     */
    public void send(Packet<?> packet) {
        if (furnaceOwn) furnaceWrite(packet);
        else connection.send(packet);
    }

    /** 떨어진 처리기: 플러그인이 끼운 채널이 열려 있으면 거기에 쓰고, 없으면 버린다(Paper 도 이어지지 않은 연결로는 보내지 않는다). */
    private void furnaceWrite(Packet<?> packet) {
        io.netty.channel.Channel ch = connection.channel;
        if (packet != null && ch != null && ch.isActive()) ch.writeAndFlush(packet);
    }

    /**
     * 바닐라: 패킷을 보내고 결과를 알린다 — 써지면 {@code onSuccess}, 못 써지면 {@code onFailure} 가 준 패킷을 대신 보낸다({@link net.minecraft.network.Connection#send(Packet, net.minecraft.network.PacketSendListener)}).
     * Paper 처럼 끊김 처리가 끝난 접속이면 아무것도 하지 않는다.
     */
    public void send(Packet<?> packet, net.minecraft.network.PacketSendListener listener) {
        if (furnaceOwn) {
            furnaceWrite(packet);
            return;
        }
        if (packet == null || org.domi.furnace.compat.nms.NmsServerFields.processedDisconnect(this)) return;
        connection.send(packet, listener);
    }

    /**
     * Paper: {@code (!player.joining && !connection.isConnected()) || processedDisconnect} — 끊김 처리가 끝났거나, 접속을 마친 뒤 연결이 닫혔다.
     * 이 shim 의 연결은 가상 채널이라 "접속 중(joining)"은 채널이 아직 없는 때다({@link net.minecraft.network.Connection#isConnecting()}).
     * 퇴장 이벤트 처리기 안에서는 참이다(Paper 도 끊김 처리 표시 뒤 PlayerQuitEvent).
     */
    public final boolean isDisconnected() {
        if (!furnaceOwn && player.furnacePluginMade() && !f().isOnline()) return true;
        return !connection.isConnecting() && !connection.isConnected() || org.domi.furnace.compat.nms.NmsServerFields.processedDisconnect(this);
    }

    /** Paper: 내보내기를 잠깐 모았다 한꺼번에 보내는 최적화의 켜기·끄기. 여기서는 모으지 않아 할 일이 없다(보내는 패킷과 순서는 같다). */
    public void suspendFlushing() {}

    public void resumeFlushing() {}

    /** 호환 모듈 전용: 접속이 끝났다 — 연결의 가상 채널을 닫는다. */
    public void compatDisconnected() { connection.disconnected(); }

    /** 호환 모듈 전용(ProtocolLib 다리 2b-2): 이 접속의 연결. */
    public net.minecraft.network.Connection compatConnection() { return connection; }

    /** 호환 모듈 전용: 이 접속의 Furnace 플레이어(패킷을 실제로 내보낼 곳). */
    public org.domi.furnace.api.entity.Player furnacePlayer() { return f(); }

    /**
     * Paper 비공개 disconnect0: 내보내기 이벤트 없이 끊는다(부르는 쪽이 이미 불렀다). 끊김 패킷을 보내고 퇴장 처리를 {@code quitMessage} 로 한다.
     */
    private void disconnect0(net.minecraft.network.DisconnectionDetails details, net.kyori.adventure.text.Component quitMessage) {
        connection.compatDisconnectionDetails(details);
        send(new net.minecraft.network.protocol.common.ClientboundDisconnectPacket(details.reason()));
        org.domi.furnace.compat.CompatInternals.get().lifecycle().leave(f(),
                quitMessage == null ? null : org.domi.furnace.compat.paper.AdventureBridge.text(quitMessage), Component.furnace(details.reason()), true);
    }

    /** Paper(더는 쓰지 않음 표시): 원인 없이 부르면 UNKNOWN. */
    public void disconnect(Component reason) { disconnect(reason, org.bukkit.event.player.PlayerKickEvent.Cause.UNKNOWN); }

    /** Paper: 원인과 함께 연결을 끊는다 — 내보내기 이벤트의 원인 칸. 이름이 없는 원인은 UNKNOWN. */
    public void disconnect(Component reason, org.bukkit.event.player.PlayerKickEvent.Cause cause) {
        if (furnaceOwn) {
            furnaceDisconnect(reason, cause);
            return;
        }
        f().kick(Component.furnace(reason), furnaceCause(cause));
    }

    /** 떨어진 처리기 끊기: 서버 접속이 없어 내보내기 이벤트 뒤에 플러그인 채널에 끊김 패킷을 쓰고 닫는다. */
    private void furnaceDisconnect(Component reason, org.bukkit.event.player.PlayerKickEvent.Cause cause) {
        var text = io.papermc.paper.adventure.PaperAdventure.asAdventure(reason);
        var legacy = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection();
        var event = new org.bukkit.event.player.PlayerKickEvent(player.getBukkitEntity(), legacy.serialize(text), "", cause);
        org.bukkit.Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) return;
        furnaceWrite(new net.minecraft.network.protocol.common.ClientboundDisconnectPacket(
                io.papermc.paper.adventure.PaperAdventure.asVanilla(event.reason())));
        io.netty.channel.Channel ch = connection.channel;
        if (ch != null) ch.close();
    }

    /** Paper adventure: 원인 없이 부르면 UNKNOWN. */
    public void disconnect(net.kyori.adventure.text.Component reason) { disconnect(reason, org.bukkit.event.player.PlayerKickEvent.Cause.UNKNOWN); }

    /** Paper adventure: 글을 JSON 으로 옮겨 그대로 이유로 쓴다. */
    public void disconnect(net.kyori.adventure.text.Component reason, org.bukkit.event.player.PlayerKickEvent.Cause cause) {
        f().kick(org.domi.furnace.api.text.serializer.JsonTextSerializer.json().deserialize(
                net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().serialize(reason)), furnaceCause(cause));
    }

    /** Paper: 끊는 이유 묶음으로 끊는다(이유 글만 클라이언트에 간다 — 보고서 경로·버그 링크는 단일 플레이 화면용). 끊김 처리가 끝났으면 아무것도 안 한다. */
    public void disconnect(net.minecraft.network.DisconnectionDetails details, org.bukkit.event.player.PlayerKickEvent.Cause cause) {
        if (org.domi.furnace.compat.nms.NmsServerFields.processedDisconnect(this)) return;
        disconnect(details.reason(), cause);
    }

    /**
     * Paper disconnectAsync: 틱 스레드면 바로 끊고, 아니면 끊기를 주 스레드(전역)에 맡기고 바로 돌아온다(내보내기 이벤트는 그 스레드에서 난다).
     */
    public void disconnectAsync(net.minecraft.network.DisconnectionDetails details, org.bukkit.event.player.PlayerKickEvent.Cause cause) {
        var server = org.domi.furnace.api.Furnace.server();
        if (org.domi.furnace.compat.thread.PrimaryThread.isPrimary() || server.scheduler().isTickThread()) {
            disconnect(details, cause);
            return;
        }
        server.scheduler().global().execute(() -> disconnect(details, cause));
    }

    /** Paper disconnectAsync(글, 원인). */
    public void disconnectAsync(Component reason, org.bukkit.event.player.PlayerKickEvent.Cause cause) {
        disconnectAsync(new net.minecraft.network.DisconnectionDetails(reason, java.util.Optional.empty(), java.util.Optional.empty()), cause);   // 바닐라 1인자 생성자와 같다
    }

    /** Paper disconnectAsync(adventure 글, 원인): Paper 처럼 NMS 글로 옮겨 맡긴다. */
    public void disconnectAsync(net.kyori.adventure.text.Component reason, org.bukkit.event.player.PlayerKickEvent.Cause cause) {
        disconnectAsync(io.papermc.paper.adventure.PaperAdventure.asVanilla(reason), cause);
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
    public int latency() { return furnaceOwn ? furnaceLatency : f().ping(); }

    @Override
    public boolean isAcceptingMessages() { return f().isOnline(); }

    // 받는 패킷 처리 메서드: 그 플레이어의 클라이언트가 보낸 것처럼 서버에 넣는다({@link org.domi.furnace.compat.nms.NmsInbound}).
    public void handleCookieResponse(net.minecraft.network.protocol.cookie.ServerboundCookieResponsePacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleResourcePackResponse(net.minecraft.network.protocol.common.ServerboundResourcePackPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
}
