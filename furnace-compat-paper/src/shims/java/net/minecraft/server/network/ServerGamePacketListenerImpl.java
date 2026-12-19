package net.minecraft.server.network;

import net.minecraft.server.level.ServerPlayer;

/** 서버 쪽 게임 처리자 shim(Mojang 이름, H7c). {@code ServerPlayer#connection} 이 이것이다. */
class ServerGamePacketListenerImpl {

    /** 바닐라처럼 공개 필드. */
    public final ServerPlayer player;

    /** 호환 모듈 전용(ServerPlayer 가 만든다). */
    public ServerGamePacketListenerImpl(ServerPlayer player) {
        super(player);
        this.player = player;
    }

    public ServerPlayer getPlayer() { return player; }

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
     * 바닐라(Paper internalTeleport 로 넘김): 이벤트 없이 위치·각도를 정하고 클라이언트에 보정 위치를 보낸다(월드는 바꾸지 않는다 — 좌표만).
     * NaN 이면 바닐라처럼 오류. 죽었거나 연결 없는 플레이어는 서버가 무시한다.
     */
    public void teleport(org.bukkit.Location dest) {
        java.util.Objects.requireNonNull(dest, "dest");
        if (Float.isNaN(dest.getYaw()) || Float.isNaN(dest.getPitch())) throw new IllegalArgumentException("Yaw/pitch is NaN");
        org.domi.furnace.compat.nms.NmsChunks.bridge().playerCorrectNow(player.getBukkitEntity().furnaceHandle(), dest.getX(), dest.getY(), dest.getZ(), dest.getYaw(), dest.getPitch());
    }
}
