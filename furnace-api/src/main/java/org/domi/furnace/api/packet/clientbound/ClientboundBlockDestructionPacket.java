// 블록 부수는 금 가기. progress 0~9 가 금 단계, 그 밖(255 등)은 지운다. entityId 는 부수는 쪽 번호이고 칸마다 달라야 겹치지 않는다.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.world.BlockPos;

public record ClientboundBlockDestructionPacket(int entityId, BlockPos pos, int progress) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundBlockDestructionPacket> type() { return PacketTypes.Clientbound.BLOCK_DESTRUCTION; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("id", entityId).with("pos", pos).with("progress", progress); }

    public static ClientboundBlockDestructionPacket of(PacketStruct f) {
        return new ClientboundBlockDestructionPacket((Integer) f.get("id"), (BlockPos) f.get("pos"), (Integer) f.get("progress"));
    }
}
