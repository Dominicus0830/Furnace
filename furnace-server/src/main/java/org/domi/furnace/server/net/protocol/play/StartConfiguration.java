// S→C 게임 중 구성 단계로 되돌리기. 클라는 configuration_acknowledged 로 답하고 구성 단계로 넘어간다. 본문 없음.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundStartConfigurationPacket")
public record StartConfiguration() implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_START_CONFIGURATION;

    @Override
    public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {}
}
