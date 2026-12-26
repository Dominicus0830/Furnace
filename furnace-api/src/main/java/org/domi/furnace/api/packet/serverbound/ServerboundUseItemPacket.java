// 손에 든 아이템 사용(허공 우클릭). 시선 방향은 1.20.1 와이어에 없다(플레이어의 마지막 이동 패킷 값을 쓴다).
package org.domi.furnace.api.packet.serverbound;

import java.util.Objects;
import org.domi.furnace.api.entity.Hand;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.packet.ServerboundPacket;

public record ServerboundUseItemPacket(Hand hand, int sequence) implements ServerboundPacket {

    public ServerboundUseItemPacket {
        Objects.requireNonNull(hand, "hand");
    }

    @Override
    public PacketType<ServerboundUseItemPacket> type() { return PacketTypes.Serverbound.USE_ITEM; }
}
