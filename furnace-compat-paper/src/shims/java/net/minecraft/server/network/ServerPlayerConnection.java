package net.minecraft.server.network;

import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerPlayer;

/** 바닐라: 엔티티 추적기가 보는 사람을 가리키는 면({@link ServerGamePacketListenerImpl}). */
interface ServerPlayerConnection {

    ServerPlayer getPlayer();

    void send(Packet<?> packet);
}
