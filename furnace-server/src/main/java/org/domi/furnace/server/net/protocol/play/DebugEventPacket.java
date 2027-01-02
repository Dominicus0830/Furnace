// S→C debug/event — 잠깐 보였다 사라지는 사건: [debug_subscription 번호][값].
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.debug.DebugKind;
import org.domi.furnace.server.debug.DebugValues;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundDebugEventPacket")
public record DebugEventPacket(DebugKind kind, DebugValues.Value value) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_DEBUG_EVENT;

    @Override
    public int id() {
        return ID;
    }

    @Override
    public void write(ByteBuf buf) {
        Types.writeVarInt(buf, kind.ordinal());
        value.write(buf);
    }
}
