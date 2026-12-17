// 멈춘 상태에서 /tick step 으로 돌릴 남은 틱 수.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundTickingStepPacket(int tickSteps) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundTickingStepPacket> type() { return PacketTypes.Clientbound.TICKING_STEP; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("tick_steps", tickSteps); }

    public static ClientboundTickingStepPacket of(PacketStruct f) { return new ClientboundTickingStepPacket((Integer) f.get("tick_steps")); }
}
