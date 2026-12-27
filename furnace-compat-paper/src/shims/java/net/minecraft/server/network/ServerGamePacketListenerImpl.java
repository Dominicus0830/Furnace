package net.minecraft.server.network;

import net.minecraft.server.level.ServerPlayer;

/** 서버 쪽 게임 처리자 shim(Mojang 이름, H7c). {@code ServerPlayer#connection} 이 이것이다. */
@org.domi.furnace.compat.nms.NmsInheritable
class ServerGamePacketListenerImpl {

    /** 바닐라: 이 접속의 플레이어. */
    public ServerPlayer player;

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
    public ServerGamePacketListenerImpl(net.minecraft.server.MinecraftServer server, net.minecraft.network.Connection connection, ServerPlayer player) {
        boolean placed = !player.furnaceOutsideWorld() && player.furnacePluginMade();
        if (!player.furnaceOutsideWorld() && !placed) {
            throw new UnsupportedOperationException("a connected player keeps the server's own packet listener; this constructor is only for a player made with the ServerPlayer constructor or placed by a plugin");
        }
        this.player = player;
        this.connection = java.util.Objects.requireNonNull(connection, "connection");
        // 접속시킨 가짜 플레이어에 갈아 끼운 처리기: 보내기는 넘긴 연결의 send(Paper 와 같다), 내보내기는 서버로
        this.furnaceOwn = !placed;
        this.furnaceKeepAlive = placed ? null : new org.domi.furnace.compat.nms.NmsServerFields.DetachedKeepAlive();
        connection.setListener(this);
        player.connection = this;
    }

    /** 호환 모듈 전용: 서버에 접속한 플레이어의 처리기. */
    public ServerGamePacketListenerImpl(ServerPlayer player) {
        this.player = player;
        this.furnaceOwn = false;
        this.connection = net.minecraft.network.Connection.compatFor(this);
    }

    /** 떨어진 처리기의 keep-alive 칸(서버 접속이 없어 이 객체가 든다). 그 밖에는 null. */
    private org.domi.furnace.api.internal.Internals.KeepAlive furnaceKeepAlive;

    /** 호환 모듈 전용. */
    public boolean compatOwn() { return furnaceOwn; }

    /** 호환 모듈 전용: 플러그인이 만든 처리기의 {@code clientBrandName} 칸. */
    public volatile String furnaceBrand;

    /** 호환 모듈 전용. */
    public org.domi.furnace.api.internal.Internals.KeepAlive compatKeepAlive() { return furnaceKeepAlive; }

    private org.domi.furnace.api.entity.Player f() { return player.getBukkitEntity().furnaceHandle(); }

    /**
     * 패킷을 보낸다 — 바닐라처럼 연결({@code connection.send})의 이벤트 루프 작업으로 올려 패킷 라이브러리가 가로챌 수 있게 하고,
     * 실행되면 Furnace 패킷으로 바뀌어 나간다({@link org.domi.furnace.compat.nms.PacketDelivery}: 묶음·변환 규칙·오류).
     */
    public void send(net.minecraft.network.protocol.Packet<?> packet) {
        if (furnaceOwn) furnaceWrite(packet);
        else connection.send(packet);
    }

    /** 떨어진 처리기: 플러그인이 끼운 채널이 열려 있으면 거기에 쓰고, 없으면 버린다(Paper 도 이어지지 않은 연결로는 보내지 않는다). */
    private void furnaceWrite(net.minecraft.network.protocol.Packet<?> packet) {
        io.netty.channel.Channel ch = connection.channel;
        if (packet != null && ch != null && ch.isActive()) ch.writeAndFlush(packet);
    }

    /**
     * 바닐라: 패킷을 보내고 결과를 알린다 — 써지면 {@code onSuccess}, 못 써지면 {@code onFailure} 가 준 패킷을 대신 보낸다({@link net.minecraft.network.Connection#send(Packet, net.minecraft.network.PacketSendListener)}).
     * Paper 처럼 끊김 처리가 끝난 접속이면 아무것도 하지 않는다.
     */
    public void send(net.minecraft.network.protocol.Packet<?> packet, net.minecraft.network.PacketSendListener listener) {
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

    /** 호환 모듈 전용: 접속이 끝났다 — 연결의 가상 채널을 닫는다. */
    public void compatDisconnected() { connection.disconnected(); }

    /** 호환 모듈 전용(ProtocolLib 다리 2b-2): 이 접속의 연결. */
    public net.minecraft.network.Connection compatConnection() { return connection; }

    /** 호환 모듈 전용: 이 접속의 Furnace 플레이어(패킷을 실제로 내보낼 곳). */
    public org.domi.furnace.api.entity.Player furnacePlayer() { return f(); }

    /** Paper(더는 쓰지 않음 표시): 원인 없이 부르면 UNKNOWN. */
    public void disconnect(String reason) { disconnect(reason, org.bukkit.event.player.PlayerKickEvent.Cause.UNKNOWN); }

    /** Paper: 옛 § 글과 원인으로 끊는다. */
    public void disconnect(String reason, org.bukkit.event.player.PlayerKickEvent.Cause cause) {
        disconnect(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(reason), cause);
    }

    /** Paper(더는 쓰지 않음 표시): 원인 없이 부르면 UNKNOWN. */
    public void disconnect(net.minecraft.network.chat.Component reason) { disconnect(reason, org.bukkit.event.player.PlayerKickEvent.Cause.UNKNOWN); }

    /** Paper: 원인과 함께 연결을 끊는다 — 내보내기 이벤트의 원인 칸. 이름이 없는 원인은 UNKNOWN. */
    public void disconnect(net.minecraft.network.chat.Component reason, org.bukkit.event.player.PlayerKickEvent.Cause cause) {
        disconnect(io.papermc.paper.adventure.PaperAdventure.asAdventure(reason), cause);
    }

    /** 떨어진 처리기 끊기: 서버 접속이 없어 내보내기 이벤트 뒤에 플러그인 채널에 끊김 패킷을 쓰고 닫는다. */
    private void furnaceDisconnect(net.kyori.adventure.text.Component text, org.bukkit.event.player.PlayerKickEvent.Cause cause) {
        var event = new org.bukkit.event.player.PlayerKickEvent(player.getBukkitEntity(), text, net.kyori.adventure.text.Component.empty(), cause);
        org.bukkit.Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) return;
        furnaceWrite(new net.minecraft.network.protocol.game.ClientboundDisconnectPacket(
                io.papermc.paper.adventure.PaperAdventure.asVanilla(event.reason())));
        io.netty.channel.Channel ch = connection.channel;
        if (ch != null) ch.close();
    }

    /**
     * Paper: 모든 끊기가 모이는 곳. 끊김 처리가 끝났으면 아무것도 안 하고, 틱 스레드가 아니면 주 스레드(전역)에 맡기고 끝날 때까지 기다린다
     * (내보내기 이벤트는 그 스레드에서 난다). 글은 JSON 으로 옮겨 그대로 이유로 쓴다.
     */
    public void disconnect(net.kyori.adventure.text.Component reason, org.bukkit.event.player.PlayerKickEvent.Cause cause) {
        if (org.domi.furnace.compat.nms.NmsServerFields.processedDisconnect(this)) return;
        var scheduler = org.domi.furnace.api.Furnace.server().scheduler();
        if (!org.domi.furnace.compat.thread.PrimaryThread.isPrimary() && !scheduler.isTickThread()) {
            var waitable = new org.bukkit.craftbukkit.util.Waitable<Void>() {
                @Override
                protected Void evaluate() {
                    disconnect(reason, cause);
                    return null;
                }
            };
            scheduler.global().execute(waitable);
            try {
                waitable.get();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (java.util.concurrent.ExecutionException e) {
                throw new RuntimeException(e);
            }
            return;
        }
        if (furnaceOwn) {
            furnaceDisconnect(reason, cause);
            return;
        }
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

    @Override
    public boolean isAcceptingMessages() { return f().isOnline(); }

    public ServerPlayer getPlayer() { return player; }

    /** 바닐라: 끊김이 알려졌다 — 서버의 퇴장 처리를 한다. */
    public void onDisconnect(net.minecraft.network.chat.Component reason) { onDisconnect(reason, null); }

    /** Paper: 퇴장 글과 함께. */
    public void onDisconnect(net.minecraft.network.chat.Component reason, net.kyori.adventure.text.Component quitMessage) {
        furnaceLeave(quitMessage, net.minecraft.network.chat.Component.furnace(reason));
    }

    private void furnaceLeave(net.kyori.adventure.text.Component quitMessage, org.domi.furnace.api.text.Text why) {
        org.domi.furnace.compat.CompatInternals.get().lifecycle().leave(player.getBukkitEntity().furnaceHandle(),
                quitMessage == null ? null : org.domi.furnace.compat.paper.AdventureBridge.text(quitMessage), why, true);
    }

    /** Paper 비공개 fireFailMove: 마지막으로 {@code PlayerMoveEvent} 를 견준 자리(없으면 지금 자리)에서 시도한 자리로의 실패 이벤트를 부른다. */
    private io.papermc.paper.event.player.PlayerFailMoveEvent fireFailMove(io.papermc.paper.event.player.PlayerFailMoveEvent.FailReason reason,
            double x, double y, double z, float yaw, float pitch, boolean warn) {
        org.bukkit.entity.Player bukkit = player.getBukkitEntity();
        double[] base = org.domi.furnace.compat.CompatInternals.get().moveEventBase(player.getBukkitEntity().furnaceHandle());
        org.bukkit.Location from = base == null ? bukkit.getLocation()
                : new org.bukkit.Location(bukkit.getWorld(), base[0], base[1], base[2], (float) base[3], (float) base[4]);
        var event = new io.papermc.paper.event.player.PlayerFailMoveEvent(bukkit, reason, false, warn, from,
                new org.bukkit.Location(bukkit.getWorld(), x, y, z, yaw, pitch));
        event.callEvent();
        return event;
    }

    /**
     * 바닐라: seq 번 블록 요청까지 처리했다고 알린다(NMS shim 5d — Axiom 블록 놓기). 알림은 그 플레이어가 선 칸의 region 틱 끝, 그 틱의 블록 변경 방송 뒤에
     * 나간다(바닐라: 다음 연결 틱 첫머리 — 같은 차례). 아무 스레드. 음수면 바닐라처럼 IllegalArgumentException.
     */
    public void ackBlockChangesUpTo(int sequence) {
        org.domi.furnace.compat.nms.NmsChunks.bridge().ackBlockChanges(player.getBukkitEntity().furnaceHandle(), sequence);
    }

    /** 바닐라 처리자(Paper 는 까닭 PLAYER 로 아래를 부른다): 클라이언트가 창을 닫았을 때처럼 닫는다. */
    public void handleContainerClose(net.minecraft.network.protocol.game.ServerboundContainerClosePacket packet) {
        handleContainerClose(packet, org.bukkit.event.inventory.InventoryCloseEvent.Reason.PLAYER);
    }

    /**
     * Paper: 죽었거나 자는 플레이어면 무시하고, 아니면 닫기 이벤트(그 까닭) → {@code doCloseContainer}(클라이언트에는 알리지 않는다). 패킷의 창 번호는 보지 않는다(바닐라와 같다).
     * 서버가 메뉴 잠금 안에서 한 번에 한다({@code ServerPlayer#closeContainer} 와 같은 스레드 규칙).
     */
    public void handleContainerClose(net.minecraft.network.protocol.game.ServerboundContainerClosePacket packet, org.bukkit.event.inventory.InventoryCloseEvent.Reason reason) {
        java.util.Objects.requireNonNull(packet, "packet");
        player.furnaceCloseMenu(reason, false, true, true);
    }

    /**
     * 바닐라 연결 틱. Furnace 는 서버가 이 연결의 몫(블록 변경 확인 알림·이동 검증 기준 맞추기·플레이어 틱·방치 확인)을 매 틱 스스로 하므로 따로 할 일이 없다.
     * 플러그인(GSit 등)은 텔레포트 직후에 부른다. Paper 와의 차이: 이 호출만큼 플레이어가 한 틱 더 돌지는 않는다(docs/user-todo/entries/2026-12-22-nms-connection-tick.md).
     */
    public void tick() {
        if (furnaceOwn) furnaceKeepConnectionAlive();   // 떨어진 처리기: 서버가 돌리지 않으므로 keep-alive 판정만(이동 검증은 없다)
    }

    /** 떨어진 처리기의 keep-alive 판정(바닐라 tick 안의 몫: 15초마다 묻고 30초 답이 없으면 끊는다). */
    private void furnaceKeepConnectionAlive() {
        long now = net.minecraft.Util.getMillis();
        long waited = now - furnaceKeepAlive.time();
        if (furnaceKeepAlive.pending()) {
            if (waited >= KEEPALIVE_LIMIT) {
                disconnect(net.minecraft.network.chat.Component.translatable("disconnect.timeout"), org.bukkit.event.player.PlayerKickEvent.Cause.TIMEOUT);
            }
        } else if (waited >= 15000L) {
            furnaceKeepAlive.pending(true);
            furnaceKeepAlive.time(now);
            furnaceKeepAlive.challenge(now);
            send(new net.minecraft.network.protocol.game.ClientboundKeepAlivePacket(now));
        }
    }

    /** Paper 의 시간 초과(30초, {@code -Dpaper.playerconnection.keepalive}). */
    private static final long KEEPALIVE_LIMIT = Long.getLong("paper.playerconnection.keepalive", 30L) * 1000L;

    /** 바닐라: 이동 검증의 처음·마지막 좋은 위치를 지금 위치로 맞춘다(플러그인이 플레이어를 탈것에 태운 직후 불러 되돌림 판정을 막는다). */
    public void resetPosition() {
        org.domi.furnace.compat.nms.NmsChunks.bridge().playerResetPositionNow(player.getBukkitEntity().furnaceHandle());
    }

    /** Paper: 이벤트 없이 위치·각도를 정한다(월드는 바꾸지 않는다 — 좌표만). 절대 좌표 텔레포트. */
    public void teleport(org.bukkit.Location dest) {
        java.util.Objects.requireNonNull(dest, "dest");
        internalTeleport(dest.getX(), dest.getY(), dest.getZ(), dest.getYaw(), dest.getPitch(), java.util.Collections.emptySet());
    }

    /** Paper: 원인 UNKNOWN 으로 아래를 부른다(결과는 버린다). */
    public void teleport(double x, double y, double z, float yaw, float pitch) {
        teleport(x, y, z, yaw, pitch, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.UNKNOWN);
    }

    /** Paper: 상대 축 없이 원인만 준 판(결과는 버린다). */
    public void teleport(double x, double y, double z, float yaw, float pitch, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause cause) {
        teleport(x, y, z, yaw, pitch, java.util.Collections.emptySet(), cause);
    }

    /** Paper: 원인 UNKNOWN 으로 아래를 부른다(결과는 버린다). */
    public void teleport(double x, double y, double z, float yaw, float pitch, java.util.Set<net.minecraft.world.entity.RelativeMovement> relative) {
        teleport(x, y, z, yaw, pitch, relative, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.UNKNOWN);
    }

    /**
     * Paper 몸통: 지금 자리와 같으면 이벤트 없이 internalTeleport 만 하고 false. 아니면 PlayerTeleportEvent(상대 축은 요청한 그대로)를 부르고, 취소됐거나
     * 처리기가 도착 위치를 바꿨으면 그 위치(취소면 출발 자리)의 좌표·각도로 — 상대 축 집합은 그대로 — internalTeleport 한다. 돌려주는 값은 취소됐는지다.
     */
    public boolean teleport(double x, double y, double z, float yaw, float pitch, java.util.Set<net.minecraft.world.entity.RelativeMovement> relative,
                            org.bukkit.event.player.PlayerTeleportEvent.TeleportCause cause) {
        var cp = player.getBukkitEntity();
        var handle = cp.furnaceHandle();
        org.bukkit.Location from = cp.getLocation();
        org.bukkit.Location to = new org.bukkit.Location(cp.getWorld(), x, y, z, yaw, pitch);
        if (from.equals(to)) {
            internalTeleport(x, y, z, yaw, pitch, relative);
            return false;
        }
        double[] r = org.domi.furnace.compat.nms.NmsChunks.bridge().playerTeleportEventNow(handle, x, y, z, yaw, pitch, relativeBits(relative), cause.name());
        if (r == null) {   // 취소: Paper 는 그래도 출발 자리로 보정 텔레포트를 보낸다
            x = from.getX();
            y = from.getY();
            z = from.getZ();
            yaw = from.getYaw();
            pitch = from.getPitch();
        } else {   // 처리기가 setTo 로 바꿨으면 그 값(같으면 그대로)
            x = r[0];
            y = r[1];
            z = r[2];
            yaw = (float) r[3];
            pitch = (float) r[4];
        }
        internalTeleport(x, y, z, yaw, pitch, relative);
        return r == null;
    }

    /**
     * Paper internalTeleport: NaN 각도는 0 으로. 값은 모두 목적지이고, 상대 축은 클라이언트에 지금 값과의 차이가 그 축의 깃발과 함께 간다.
     * 이벤트는 부르지 않는다.
     */
    public void internalTeleport(double x, double y, double z, float yaw, float pitch, java.util.Set<net.minecraft.world.entity.RelativeMovement> relative) {
        if (Float.isNaN(yaw)) yaw = 0.0F;
        if (Float.isNaN(pitch)) pitch = 0.0F;
        org.domi.furnace.compat.nms.NmsChunks.bridge().playerCorrectNow(player.getBukkitEntity().furnaceHandle(), x, y, z, yaw, pitch, relativeBits(relative));
    }

    /** RelativeMovement 집합 → Furnace 의 Entity.TP_RELATIVE_* 비트. */
    private static int relativeBits(java.util.Set<net.minecraft.world.entity.RelativeMovement> relative) {
        int bits = 0;
        // switch 는 쓰지 않는다 — 열거형 switch 는 합성 클래스(…$1)를 만들어 서명 관문의 "없는 형식" 차이가 된다
        if (relative.contains(net.minecraft.world.entity.RelativeMovement.X)) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_X;
        if (relative.contains(net.minecraft.world.entity.RelativeMovement.Y)) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_Y;
        if (relative.contains(net.minecraft.world.entity.RelativeMovement.Z)) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_Z;
        if (relative.contains(net.minecraft.world.entity.RelativeMovement.Y_ROT)) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_YAW;
        if (relative.contains(net.minecraft.world.entity.RelativeMovement.X_ROT)) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_PITCH;
        return bits;
    }

    // 받는 패킷 처리 메서드: 그 플레이어의 클라이언트가 보낸 것처럼 서버에 넣는다({@link org.domi.furnace.compat.nms.NmsInbound}).
    /** Paper checkLimit: 서버의 사용 요청 제한과 같은 창을 쓴다. */
    public boolean checkLimit(long timestamp) { return org.domi.furnace.compat.CompatInternals.get().allowUse(furnacePlayer(), timestamp); }

    /** 바닐라 updateAwaitingTeleport: 순간이동 확인을 기다리는 중이면 참(그동안 이동 패킷을 받지 않는다). 다시 보내기는 서버가 한다. */
    public boolean updateAwaitingTeleport() { return org.domi.furnace.compat.CompatInternals.get().awaitingTeleport(furnacePlayer()); }

    /** 바닐라 updateSignText: 그 글을 클라이언트가 보낸 것처럼 서버에 넣는다(이벤트·편집 권한 검사는 서버의 표지판 처리 그대로). */
    private void updateSignText(net.minecraft.network.protocol.game.ServerboundSignUpdatePacket packet, java.util.List<net.minecraft.server.network.FilteredText> signText) {
        org.domi.furnace.compat.nms.NmsInbound.receive(this, new net.minecraft.network.protocol.game.ServerboundSignUpdatePacket(packet.getPos(), packet.isFrontText(),
                signText.get(0).raw(), signText.get(1).raw(), signText.get(2).raw(), signText.get(3).raw()));
    }

    /** Paper sendServerSuggestions: 서버의 추천 처리(깊이 검사·AsyncPlayerSendSuggestionsEvent)로 보낸다. reader 는 패킷의 글에서 다시 만들어진다. */
    private void sendServerSuggestions(net.minecraft.network.protocol.game.ServerboundCommandSuggestionPacket packet, com.mojang.brigadier.StringReader reader) {
        org.domi.furnace.compat.nms.NmsInbound.receive(this, packet);
    }

    public void handleAcceptTeleportPacket(net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleAnimate(net.minecraft.network.protocol.game.ServerboundSwingPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleBlockEntityTagQuery(net.minecraft.network.protocol.game.ServerboundBlockEntityTagQuery packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleChangeDifficulty(net.minecraft.network.protocol.game.ServerboundChangeDifficultyPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleChat(net.minecraft.network.protocol.game.ServerboundChatPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleChatAck(net.minecraft.network.protocol.game.ServerboundChatAckPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleChatCommand(net.minecraft.network.protocol.game.ServerboundChatCommandPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleChatSessionUpdate(net.minecraft.network.protocol.game.ServerboundChatSessionUpdatePacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleClientCommand(net.minecraft.network.protocol.game.ServerboundClientCommandPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleClientInformation(net.minecraft.network.protocol.game.ServerboundClientInformationPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleContainerButtonClick(net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleContainerClick(net.minecraft.network.protocol.game.ServerboundContainerClickPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleCustomCommandSuggestions(net.minecraft.network.protocol.game.ServerboundCommandSuggestionPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleCustomCommandSuggestions0(net.minecraft.network.protocol.game.ServerboundCommandSuggestionPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleCustomPayload(net.minecraft.network.protocol.game.ServerboundCustomPayloadPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleEditBook(net.minecraft.network.protocol.game.ServerboundEditBookPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleEntityTagQuery(net.minecraft.network.protocol.game.ServerboundEntityTagQuery packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleInteract(net.minecraft.network.protocol.game.ServerboundInteractPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleJigsawGenerate(net.minecraft.network.protocol.game.ServerboundJigsawGeneratePacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleKeepAlive(net.minecraft.network.protocol.game.ServerboundKeepAlivePacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleLockDifficulty(net.minecraft.network.protocol.game.ServerboundLockDifficultyPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleMovePlayer(net.minecraft.network.protocol.game.ServerboundMovePlayerPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleMoveVehicle(net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handlePaddleBoat(net.minecraft.network.protocol.game.ServerboundPaddleBoatPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handlePickItem(net.minecraft.network.protocol.game.ServerboundPickItemPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handlePong(net.minecraft.network.protocol.game.ServerboundPongPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handlePlaceRecipe(net.minecraft.network.protocol.game.ServerboundPlaceRecipePacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handlePlayerAbilities(net.minecraft.network.protocol.game.ServerboundPlayerAbilitiesPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handlePlayerAction(net.minecraft.network.protocol.game.ServerboundPlayerActionPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handlePlayerCommand(net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handlePlayerInput(net.minecraft.network.protocol.game.ServerboundPlayerInputPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleRecipeBookChangeSettingsPacket(net.minecraft.network.protocol.game.ServerboundRecipeBookChangeSettingsPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleResourcePackResponse(net.minecraft.network.protocol.game.ServerboundResourcePackPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleRecipeBookSeenRecipePacket(net.minecraft.network.protocol.game.ServerboundRecipeBookSeenRecipePacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleRenameItem(net.minecraft.network.protocol.game.ServerboundRenameItemPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleSeenAdvancements(net.minecraft.network.protocol.game.ServerboundSeenAdvancementsPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleSelectTrade(net.minecraft.network.protocol.game.ServerboundSelectTradePacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleSetBeaconPacket(net.minecraft.network.protocol.game.ServerboundSetBeaconPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleSetCarriedItem(net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleSetCommandBlock(net.minecraft.network.protocol.game.ServerboundSetCommandBlockPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleSetCommandMinecart(net.minecraft.network.protocol.game.ServerboundSetCommandMinecartPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleSetCreativeModeSlot(net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleSetJigsawBlock(net.minecraft.network.protocol.game.ServerboundSetJigsawBlockPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleSetStructureBlock(net.minecraft.network.protocol.game.ServerboundSetStructureBlockPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleSignUpdate(net.minecraft.network.protocol.game.ServerboundSignUpdatePacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleTeleportToEntityPacket(net.minecraft.network.protocol.game.ServerboundTeleportToEntityPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleUseItem(net.minecraft.network.protocol.game.ServerboundUseItemPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleUseItemOn(net.minecraft.network.protocol.game.ServerboundUseItemOnPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }

    /** Paper chat: 그 플레이어가 친 채팅·명령처럼 처리한다. 서명 글은 쓰지 않고, {@code async} 와 상관없이 서버의 채팅 순서를 따른다. */
    public void chat(String message, net.minecraft.network.chat.PlayerChatMessage original, boolean async) {
        if (!message.isEmpty()) player.getBukkitEntity().chat(message);
    }

    // ---- 채팅 서명(docs/compat/player-lifecycle-chat-signing-2026-12-23.md): 값의 주인은 서버다 ----

    private org.domi.furnace.compat.nms.NmsChatSigning.Views furnaceChat;
    private org.domi.furnace.compat.nms.NmsChatSigning.Own furnaceOwnChat;

    /** 호환 모듈 전용: 떨어진 처리기의 채팅 서명 칸(서버에 물을 접속이 없어 바닐라 생성자처럼 새로 만든다). */
    public synchronized org.domi.furnace.compat.nms.NmsChatSigning.Own furnaceOwnChat() {
        if (furnaceOwnChat == null) furnaceOwnChat = new org.domi.furnace.compat.nms.NmsChatSigning.Own(player);
        return furnaceOwnChat;
    }

    /** 호환 모듈 전용: 이 접속의 채팅 서명 보기(하나). */
    public synchronized org.domi.furnace.compat.nms.NmsChatSigning.Views furnaceChat() {
        if (furnaceChat == null) furnaceChat = new org.domi.furnace.compat.nms.NmsChatSigning.Views(this);
        return furnaceChat;
    }

    /** Paper: 보낸 이가 안 보이면 서명 없는 채팅으로, 아니면 줄이기·보내기·기억하기를 한 번에(서버 잠금 안에서). */
    public void sendPlayerChatMessage(net.minecraft.network.chat.PlayerChatMessage message, net.minecraft.network.chat.ChatType.Bound params) {
        org.domi.furnace.compat.nms.NmsChatSigning.send(this, message, params);
    }

    /** 바닐라: 보낸 것으로 치고 서명을 기억한다. 확인 안 된 것이 너무 많으면 끊는다. */
    public void addPendingMessage(net.minecraft.network.chat.PlayerChatMessage message) { org.domi.furnace.compat.nms.NmsChatSigning.track(this, message); }

    /** 바닐라: 마지막 채팅의 시각. 진짜 접속은 서버가 가진 값을 {@link #updateChatOrder} 때마다 옮겨 적는다. */
    private final java.util.concurrent.atomic.AtomicReference<java.time.Instant> lastChatTimeStamp = new java.util.concurrent.atomic.AtomicReference<>(java.time.Instant.EPOCH);

    private boolean updateChatOrder(java.time.Instant timestamp) { return org.domi.furnace.compat.nms.NmsChatSigning.updateChatOrder(this, timestamp, lastChatTimeStamp); }

    private void detectRateSpam(String message) { org.domi.furnace.compat.nms.NmsChatSigning.detectSpam(this, message); }

    private void resetPlayerChatState(net.minecraft.network.chat.RemoteChatSession session) { org.domi.furnace.compat.nms.NmsChatSigning.reset(this, session); }
}
