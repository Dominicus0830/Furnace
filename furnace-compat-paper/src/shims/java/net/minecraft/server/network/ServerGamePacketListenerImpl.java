package net.minecraft.server.network;

import net.minecraft.server.level.ServerPlayer;

/** 서버 쪽 게임 처리자 shim(Mojang 이름, H7c). {@code ServerPlayer#connection} 이 이것이다. */
@org.domi.furnace.compat.nms.NmsInheritable
class ServerGamePacketListenerImpl {

    /** 바닐라처럼 공개 필드. */
    public final ServerPlayer player;

    /** 호환 모듈 전용(ServerPlayer 가 만든다). */
    public ServerGamePacketListenerImpl(ServerPlayer player) {
        super(player);
        this.player = player;
    }

    /**
     * 바닐라 생성자(플러그인이 직접 만들거나 상속한다). 월드 밖 플레이어에게 {@code player.connection} 으로 단다. {@code placeNewPlayer} 는 Paper 처럼
     * 새 처리기로 바꿔 단다.
     */
    public ServerGamePacketListenerImpl(net.minecraft.server.MinecraftServer server, net.minecraft.network.Connection connection, ServerPlayer player,
                                        CommonListenerCookie clientData) {
        super(server, connection, clientData, player);
        this.player = player;
        player.connection = this;
    }

    public ServerPlayer getPlayer() { return player; }

    /** Paper 필드: 설정 단계로 되돌리는 중. */
    private boolean waitingForSwitchToConfig;

    /**
     * 바닐라 switchToConfig: 퇴장 처리(PlayerQuitEvent·저장)를 하고 접속은 남긴 채 설정 단계로 보낸다. 클라이언트가 넘어오면 {@code connection} 의 처리기가
     * {@link ServerConfigurationPacketListenerImpl} 이 된다 — 그 {@code returnToWorld()} 로 다시 들여보낸다.
     */
    public void switchToConfig() {
        if (waitingForSwitchToConfig) return;
        waitingForSwitchToConfig = true;   // 퇴장 처리가 연결의 가상 채널을 닫지 않게 먼저
        var owner = player;
        var link = connection;
        if (!org.domi.furnace.compat.CompatInternals.get().lifecycle().switchToConfig(furnacePlayer(),
                () -> {
                    link.compatConfigurationListener(new ServerConfigurationPacketListenerImpl(owner, link));
                    var open = net.minecraft.server.MinecraftServer.getServer().getConnection().getConnections();
                    if (!open.contains(link)) open.add(link);
                })) {
            waitingForSwitchToConfig = false;
        }
    }

    /** 호환 모듈 전용: 설정 단계로 되돌리는 중이라 접속이 남는다. */
    public boolean compatSwitchingToConfig() { return waitingForSwitchToConfig; }

    /** 바닐라: 설정 단계로 되돌리는 중에는 그 확인만 받는다. */
    public boolean shouldHandleMessage(net.minecraft.network.protocol.Packet<?> packet) {
        return isAcceptingMessages() || waitingForSwitchToConfig && connection.isConnected()
                && packet instanceof net.minecraft.network.protocol.game.ServerboundConfigurationAcknowledgedPacket;
    }

    /** 바닐라: 접속이 끊겼을 때의 처리(보통 퇴장 문구). */
    public void onDisconnect(net.minecraft.network.DisconnectionDetails info) { onDisconnect(info, null); }

    /** Paper: 끊긴 까닭을 기록하고 이 퇴장 문구(null 이면 보통 문구)로 내보내며 알린다. 이미 했으면 아무것도 하지 않는다. */
    public void onDisconnect(net.minecraft.network.DisconnectionDetails info, net.kyori.adventure.text.Component quitMessage) {
        furnaceLeave(quitMessage, org.domi.furnace.compat.paper.AdventureBridge.text(io.papermc.paper.adventure.PaperAdventure.asAdventure(info.reason())));
    }

    private void removePlayerFromWorld() { removePlayerFromWorld(null); }

    private void removePlayerFromWorld(net.kyori.adventure.text.Component quitMessage) { furnaceLeave(quitMessage, null); }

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

    /** Paper keepConnectionAlive(전체 껍데기의 몸통) — 하위 클래스가 덮었으면 그것이 불린다. */
    private void furnaceKeepConnectionAlive() {
        try {
            var method = ServerCommonPacketListenerImpl.class.getDeclaredMethod("keepConnectionAlive");
            method.setAccessible(true);
            method.invoke(this);
        } catch (java.lang.reflect.InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException r) throw r;
            if (e.getCause() instanceof Error err) throw err;
            throw new IllegalStateException("keepConnectionAlive", e);
        } catch (NoSuchMethodException e) {
            // 전체 껍데기가 없는 구성: 부를 몸통이 없다
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("keepConnectionAlive", e);
        }
    }

    /** 바닐라: 이동 검증의 처음·마지막 좋은 위치를 지금 위치로 맞춘다(플러그인이 플레이어를 탈것에 태운 직후 불러 되돌림 판정을 막는다). */
    public void resetPosition() {
        org.domi.furnace.compat.nms.NmsChunks.bridge().playerResetPositionNow(player.getBukkitEntity().furnaceHandle());
    }

    /** Paper: 이벤트 없이 위치·각도를 정한다(월드는 바꾸지 않는다 — 좌표만). 절대 좌표 텔레포트. */
    public void teleport(org.bukkit.Location dest) {
        java.util.Objects.requireNonNull(dest, "dest");
        internalTeleport(new net.minecraft.world.entity.PositionMoveRotation(new net.minecraft.world.phys.Vec3(dest.getX(), dest.getY(), dest.getZ()),
                net.minecraft.world.phys.Vec3.ZERO, dest.getYaw(), dest.getPitch()), java.util.Collections.emptySet());
    }

    /** Paper: 원인 UNKNOWN 으로 아래를 부른다(결과는 버린다). */
    public void teleport(double x, double y, double z, float yaw, float pitch) {
        teleport(x, y, z, yaw, pitch, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.UNKNOWN);
    }

    /** Paper: 상대 축 없이 원인만 준 판. */
    public boolean teleport(double x, double y, double z, float yaw, float pitch, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause cause) {
        return teleport(new net.minecraft.world.entity.PositionMoveRotation(new net.minecraft.world.phys.Vec3(x, y, z), net.minecraft.world.phys.Vec3.ZERO, yaw, pitch),
                java.util.Collections.emptySet(), cause);
    }

    /** Paper: 원인 UNKNOWN 으로 아래를 부른다(결과는 버린다). */
    public void teleport(net.minecraft.world.entity.PositionMoveRotation to, java.util.Set<net.minecraft.world.entity.Relative> relative) {
        teleport(to, relative, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.UNKNOWN);
    }

    /**
     * Paper 몸통: 지금 자리와 같으면 이벤트 없이 internalTeleport 만 하고 false. 아니면 PlayerTeleportEvent(상대 축은 요청한 그대로)를 부르고, 취소됐거나
     * 처리기가 도착 위치를 바꿨으면 그 위치(취소면 출발 자리)의 좌표·각도로 — 상대 축 집합은 그대로 — internalTeleport 한다. 취소가 아니면 true.
     */
    public boolean teleport(net.minecraft.world.entity.PositionMoveRotation change, java.util.Set<net.minecraft.world.entity.Relative> relative,
                            org.bukkit.event.player.PlayerTeleportEvent.TeleportCause cause) {
        double x = change.position().x, y = change.position().y, z = change.position().z;
        float yaw = change.yRot(), pitch = change.xRot();
        var cp = player.getBukkitEntity();
        var handle = cp.furnaceHandle();
        org.bukkit.Location from = cp.getLocation();
        org.bukkit.Location to = new org.bukkit.Location(cp.getWorld(), x, y, z, yaw, pitch);
        if (from.equals(to)) {
            internalTeleport(new net.minecraft.world.entity.PositionMoveRotation(new net.minecraft.world.phys.Vec3(x, y, z), change.deltaMovement(), yaw, pitch), relative);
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
        internalTeleport(new net.minecraft.world.entity.PositionMoveRotation(new net.minecraft.world.phys.Vec3(x, y, z), change.deltaMovement(), yaw, pitch), relative);
        return r != null;
    }

    /**
     * Paper internalTeleport: NaN 각도는 0 으로. 클라이언트에는 요청한 값과 그 축의 상대 깃발이 그대로 가고, 서버 위치는 상대 축을 지금 값에 더해 정한다.
     * 이벤트는 부르지 않는다.
     */
    public void internalTeleport(net.minecraft.world.entity.PositionMoveRotation to, java.util.Set<net.minecraft.world.entity.Relative> relative) {
        // TODO(1.21.3 순간이동): 도착 속도(deltaMovement)와 속도 쪽 상대 깃발은 서버가 아직 받지 않는다
        double x = to.position().x, y = to.position().y, z = to.position().z;
        float yaw = to.yRot(), pitch = to.xRot();
        if (Float.isNaN(yaw)) yaw = 0.0F;
        if (Float.isNaN(pitch)) pitch = 0.0F;
        org.domi.furnace.compat.nms.NmsChunks.bridge().playerCorrectNow(player.getBukkitEntity().furnaceHandle(), x, y, z, yaw, pitch, relativeBits(relative));
    }

    /** Relative 집합 → Furnace 의 Entity.TP_RELATIVE_* 비트. */
    private static int relativeBits(java.util.Set<net.minecraft.world.entity.Relative> relative) {
        int bits = 0;
        // switch 는 쓰지 않는다 — 열거형 switch 는 합성 클래스(…$1)를 만들어 서명 관문의 "없는 형식" 차이가 된다
        if (relative.contains(net.minecraft.world.entity.Relative.X)) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_X;
        if (relative.contains(net.minecraft.world.entity.Relative.Y)) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_Y;
        if (relative.contains(net.minecraft.world.entity.Relative.Z)) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_Z;
        if (relative.contains(net.minecraft.world.entity.Relative.Y_ROT)) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_YAW;
        if (relative.contains(net.minecraft.world.entity.Relative.X_ROT)) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_PITCH;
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
    public void handleBlockEntityTagQuery(net.minecraft.network.protocol.game.ServerboundBlockEntityTagQueryPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleChangeDifficulty(net.minecraft.network.protocol.game.ServerboundChangeDifficultyPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleChat(net.minecraft.network.protocol.game.ServerboundChatPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleChatAck(net.minecraft.network.protocol.game.ServerboundChatAckPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleChatCommand(net.minecraft.network.protocol.game.ServerboundChatCommandPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleChatSessionUpdate(net.minecraft.network.protocol.game.ServerboundChatSessionUpdatePacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleChunkBatchReceived(net.minecraft.network.protocol.game.ServerboundChunkBatchReceivedPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleClientCommand(net.minecraft.network.protocol.game.ServerboundClientCommandPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleClientInformation(net.minecraft.network.protocol.common.ServerboundClientInformationPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleConfigurationAcknowledged(net.minecraft.network.protocol.game.ServerboundConfigurationAcknowledgedPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleContainerButtonClick(net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleContainerClick(net.minecraft.network.protocol.game.ServerboundContainerClickPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleContainerSlotStateChanged(net.minecraft.network.protocol.game.ServerboundContainerSlotStateChangedPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleCustomCommandSuggestions(net.minecraft.network.protocol.game.ServerboundCommandSuggestionPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleCustomCommandSuggestions0(net.minecraft.network.protocol.game.ServerboundCommandSuggestionPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleDebugSampleSubscription(net.minecraft.network.protocol.game.ServerboundDebugSampleSubscriptionPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleEditBook(net.minecraft.network.protocol.game.ServerboundEditBookPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleEntityTagQuery(net.minecraft.network.protocol.game.ServerboundEntityTagQueryPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleInteract(net.minecraft.network.protocol.game.ServerboundInteractPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleJigsawGenerate(net.minecraft.network.protocol.game.ServerboundJigsawGeneratePacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleLockDifficulty(net.minecraft.network.protocol.game.ServerboundLockDifficultyPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleMovePlayer(net.minecraft.network.protocol.game.ServerboundMovePlayerPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleMoveVehicle(net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handlePaddleBoat(net.minecraft.network.protocol.game.ServerboundPaddleBoatPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handlePickItem(net.minecraft.network.protocol.game.ServerboundPickItemPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handlePlaceRecipe(net.minecraft.network.protocol.game.ServerboundPlaceRecipePacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handlePlayerAbilities(net.minecraft.network.protocol.game.ServerboundPlayerAbilitiesPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handlePlayerAction(net.minecraft.network.protocol.game.ServerboundPlayerActionPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handlePlayerCommand(net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handlePlayerInput(net.minecraft.network.protocol.game.ServerboundPlayerInputPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
    public void handleRecipeBookChangeSettingsPacket(net.minecraft.network.protocol.game.ServerboundRecipeBookChangeSettingsPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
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
    public void handleSignedChatCommand(net.minecraft.network.protocol.game.ServerboundChatCommandSignedPacket packet) { org.domi.furnace.compat.nms.NmsInbound.receive(this, packet); }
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

    private void detectRateSpam(String message) { org.domi.furnace.compat.nms.NmsChatSigning.detectSpam(this, message); }

    private void resetPlayerChatState(net.minecraft.network.chat.RemoteChatSession session) { org.domi.furnace.compat.nms.NmsChatSigning.reset(this, session); }
}
