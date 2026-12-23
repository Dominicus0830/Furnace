package net.minecraft.server.network;

import net.minecraft.server.level.ServerPlayer;

/**
 * 게임 중 설정 단계로 되돌린 접속의 처리자 shim: {@code switchToConfig()} 뒤 클라이언트가 넘어오면 {@code connection.getPacketListener()} 가 이것이다.
 * 첫 접속의 설정 단계에는 만들지 않는다.
 */
class ServerConfigurationPacketListenerImpl {

    private final ServerPlayer furnaceOwner;

    /** 호환 모듈 전용. */
    public ServerConfigurationPacketListenerImpl(ServerPlayer owner, net.minecraft.network.Connection link) {
        super(owner, link);
        this.furnaceOwner = owner;
    }

    /** 호환 모듈 전용: 아직 설정 단계에 잡혀 있나. */
    public boolean compatHeld() { return org.domi.furnace.api.Furnace.server().internals().lifecycle().isHeld(furnaceOwner.getUUID()); }

    /** 바닐라 returnToWorld: 구성 끝을 보내 월드로 다시 들여보낸다(PlayerJoinEvent 가 다시 난다). */
    public void returnToWorld() {
        org.domi.furnace.api.Furnace.server().internals().lifecycle().returnToWorld(furnaceOwner.getUUID());
    }

    /** 설정 단계에는 내보내기 이벤트를 낼 플레이어가 없다 — 접속을 끊는다. */
    public void disconnect(net.minecraft.network.chat.Component reason, org.bukkit.event.player.PlayerKickEvent.Cause cause) {
        var link = furnacePlayer().connection();
        if (link != null) link.disconnect(org.domi.furnace.api.text.Text.text(reason.getString()));
    }
}
