// 열린 창의 모든 칸을 한 번에 채운다(창을 열 때·상태 번호가 어긋났을 때). items 는 칸 번호 순서이고 carriedItem 은 커서에 든 아이템이다.
package org.domi.furnace.api.packet.clientbound;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundContainerSetContentPacket(int containerId, int stateId, List<ItemStack> items, ItemStack carriedItem) implements ClientboundPacket, FieldBacked {

    public ClientboundContainerSetContentPacket {
        items = List.copyOf(Objects.requireNonNull(items, "items"));
        Objects.requireNonNull(carriedItem, "carriedItem");
    }

    @Override
    public PacketType<ClientboundContainerSetContentPacket> type() { return PacketTypes.Clientbound.CONTAINER_SET_CONTENT; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("container_id", containerId).with("state_id", stateId).with("items", items).with("carried_item", carriedItem); }

    public static ClientboundContainerSetContentPacket of(PacketStruct f) {
        List<ItemStack> items = new ArrayList<>();
        for (Object o : (List<?>) f.get("items")) items.add((ItemStack) o);
        return new ClientboundContainerSetContentPacket((Integer) f.get("container_id"), (Integer) f.get("state_id"), items, (ItemStack) f.get("carried_item"));
    }
}
