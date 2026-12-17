// 책 화면 열기. 그 손에 든 책(쓰인 책)을 연다 — 손에 책이 없으면 클라이언트가 아무것도 하지 않는다.
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import org.domi.furnace.api.entity.Hand;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundOpenBookPacket(Hand hand) implements ClientboundPacket, FieldBacked {

    public ClientboundOpenBookPacket { Objects.requireNonNull(hand, "hand"); }

    @Override
    public PacketType<ClientboundOpenBookPacket> type() { return PacketTypes.Clientbound.OPEN_BOOK; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("hand", hand.name()); }   // 바닐라 InteractionHand 이름과 같다

    public static ClientboundOpenBookPacket of(PacketStruct f) { return new ClientboundOpenBookPacket(Hand.valueOf((String) f.get("hand"))); }
}
