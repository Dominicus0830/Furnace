package net.minecraft.network.protocol.game;

import net.minecraft.network.chat.Component;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.compat.nms.NmsPacket;

/** 연결 끊기(Mojang 이름, H7c). 클라이언트가 받고 스스로 끊는다. */
class ClientboundDisconnectPacket implements NmsPacket {

    private final Component reason;

    public ClientboundDisconnectPacket(Component reason) { this.reason = reason; }

    public Component getReason() { return reason; }

    @Override
    public ClientboundPacket toFurnace() { return new org.domi.furnace.api.packet.clientbound.ClientboundDisconnectPacket(Component.furnace(reason)); }
}
