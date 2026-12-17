// 월드 이벤트(문 소리·블록 부수는 입자·레코드 재생 등). type 번호는 바닐라 LevelEvent 상수.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.world.BlockPos;

public record ClientboundLevelEventPacket(int event, BlockPos pos, int data, boolean globalEvent) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundLevelEventPacket> type() { return PacketTypes.Clientbound.LEVEL_EVENT; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("type", event).with("pos", pos).with("data", data).with("global_event", globalEvent); }

    public static ClientboundLevelEventPacket of(PacketStruct f) { return new ClientboundLevelEventPacket((Integer) f.get("type"), (BlockPos) f.get("pos"), (Integer) f.get("data"), (Boolean) f.get("global_event")); }
}
