// S→C debug/entity_value — 구독 값 하나의 갱신: [대상][debug_subscription 번호][값 있음][값]. value 가 null 이면 지움.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.debug.DebugKind;
import org.domi.furnace.server.debug.DebugValues;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundDebugEntityValuePacket")
public record DebugEntityValue(int entityId, DebugKind kind, DebugValues.Value value) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_DEBUG_ENTITY_VALUE;

    @Override
    public int id() {
        return ID;
    }

    @Override
    public void write(ByteBuf buf) {
        Types.writeVarInt(buf, entityId);
        Types.writeVarInt(buf, kind.ordinal());
        buf.writeBoolean(value != null);
        if (value != null) value.write(buf);
    }
}
