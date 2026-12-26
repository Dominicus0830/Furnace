// S→C play 단계 연결 종료(0x1A). 사유는 글(JSON).
package org.domi.furnace.server.net.protocol.play;

import org.domi.furnace.server.net.io.Types;
import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.nbt.NbtWriter;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.common.ClientboundDisconnectPacket")
public record Disconnect(org.domi.furnace.api.text.Text reason) implements Packet {

    public Disconnect(String literal) {
        this(org.domi.furnace.api.text.Text.text(literal));
    }

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_DISCONNECT;

    @Override
    public int id() {
        return ID;
    }

    @Override
    public void write(ByteBuf buf) {
        Types.writeText(buf, reason);
    }
}
