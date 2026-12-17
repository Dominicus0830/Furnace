// 엔티티가 입은 장비 표시(이 플레이어 화면에만). 여러 칸을 한 번에 바꾼다. 빈 목록은 못 보낸다(바닐라가 적어도 한 칸을 읽는다).
package org.domi.furnace.api.packet.clientbound;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundSetEquipmentPacket(int entityId, List<Entry> slots) implements ClientboundPacket, FieldBacked {

    /** 바닐라 EquipmentSlot 상수 이름. */
    public enum Slot { MAINHAND, OFFHAND, FEET, LEGS, CHEST, HEAD, BODY }

    public record Entry(Slot slot, ItemStack item) {}

    public ClientboundSetEquipmentPacket { slots = List.copyOf(slots); }

    @Override
    public PacketType<ClientboundSetEquipmentPacket> type() { return PacketTypes.Clientbound.SET_EQUIPMENT; }

    @Override
    public PacketStruct fields() {
        List<PacketStruct> l = new ArrayList<>();
        for (Entry e : slots) l.add(PacketStruct.of().with("slot", e.slot().name()).with("item", e.item()));
        return PacketStruct.of().with("entity", entityId).with("slots", l);
    }

    public static ClientboundSetEquipmentPacket of(PacketStruct f) {
        List<Entry> l = new ArrayList<>();
        for (Object o : (List<?>) f.get("slots")) {
            PacketStruct s = (PacketStruct) o;
            l.add(new Entry(Slot.valueOf((String) s.get("slot")), (ItemStack) s.get("item")));
        }
        return new ClientboundSetEquipmentPacket((Integer) f.get("entity"), l);
    }
}
