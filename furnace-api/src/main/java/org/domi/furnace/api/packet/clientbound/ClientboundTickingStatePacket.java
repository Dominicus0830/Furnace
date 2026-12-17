// 서버 틱 속도·멈춤 상태(/tick). 클라이언트 보간·애니메이션 속도에 쓰인다.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundTickingStatePacket(float tickRate, boolean isFrozen) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundTickingStatePacket> type() { return PacketTypes.Clientbound.TICKING_STATE; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("tick_rate", tickRate).with("is_frozen", isFrozen); }

    public static ClientboundTickingStatePacket of(PacketStruct f) { return new ClientboundTickingStatePacket((Float) f.get("tick_rate"), (Boolean) f.get("is_frozen")); }
}
