// 블록에 대고 우클릭.
// cursor 는 클릭한 칸 안의 위치(0~1)이고, insideBlock 은 머리가 블록 안에 있을 때, worldBorderHit 은 월드 경계에 막혔을 때 true 다.
package org.domi.furnace.api.packet.serverbound;

import java.util.Objects;
import org.domi.furnace.api.entity.Hand;
import org.domi.furnace.api.world.BlockFace;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.packet.ServerboundPacket;

public record ServerboundUseItemOnPacket(Hand hand, BlockPos pos, BlockFace face, float cursorX, float cursorY, float cursorZ,
                                         boolean insideBlock, boolean worldBorderHit, int sequence) implements ServerboundPacket {

    public ServerboundUseItemOnPacket {
        Objects.requireNonNull(hand, "hand");
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(face, "face");
    }

    public ServerboundUseItemOnPacket(Hand hand, BlockPos pos, BlockFace face, float cursorX, float cursorY, float cursorZ, boolean insideBlock, int sequence) {
        this(hand, pos, face, cursorX, cursorY, cursorZ, insideBlock, false, sequence);
    }

    @Override
    public PacketType<ServerboundUseItemOnPacket> type() { return PacketTypes.Serverbound.USE_ITEM_ON; }
}
