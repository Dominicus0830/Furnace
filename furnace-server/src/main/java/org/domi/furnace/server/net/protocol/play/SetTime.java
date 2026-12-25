// S→C 월드 시간: 게임 시간, 하루 시간, 하루 시간이 흐르나(doDaylightCycle).
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundSetTimePacket")
public record SetTime(long gameTime, long dayTime, boolean tickDayTime) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_SET_TIME;

    @Override
    public int id() {
        return ID;
    }

    @Override
    public void write(ByteBuf buf) {
        buf.writeLong(gameTime);
        buf.writeLong(dayTime);
        buf.writeBoolean(tickDayTime);
    }
}
