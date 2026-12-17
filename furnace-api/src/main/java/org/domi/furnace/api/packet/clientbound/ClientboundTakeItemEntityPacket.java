// 아이템·경험치 구슬이 줍는 쪽으로 날아가는 애니메이션(줍기 소리는 따로).
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundTakeItemEntityPacket(int itemId, int playerId, int amount) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundTakeItemEntityPacket> type() { return PacketTypes.Clientbound.TAKE_ITEM_ENTITY; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("item_id", itemId).with("player_id", playerId).with("amount", amount); }

    public static ClientboundTakeItemEntityPacket of(PacketStruct f) { return new ClientboundTakeItemEntityPacket((Integer) f.get("item_id"), (Integer) f.get("player_id"), (Integer) f.get("amount")); }
}
