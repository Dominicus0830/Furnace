// 열린 창(containerId 0 이 플레이어 인벤토리) 칸 하나의 아이템. stateId 는 클라이언트 동기 번호, slot -1 은 커서.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.item.ItemStack;

public record ClientboundContainerSetSlotPacket(int containerId, int stateId, int slot, ItemStack item) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundContainerSetSlotPacket> type() { return PacketTypes.Clientbound.CONTAINER_SET_SLOT; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("container_id", containerId).with("state_id", stateId).with("slot", slot).with("item_stack", item); }

    public static ClientboundContainerSetSlotPacket of(PacketStruct f) { return new ClientboundContainerSetSlotPacket((Integer) f.get("container_id"), (Integer) f.get("state_id"), (Integer) f.get("slot"), (ItemStack) f.get("item_stack")); }
}
