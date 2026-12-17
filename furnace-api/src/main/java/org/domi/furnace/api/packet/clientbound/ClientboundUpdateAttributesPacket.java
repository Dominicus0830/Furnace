// 엔티티 속성 값(최대 체력·이동 속도 등) 갱신. 클라이언트가 체력 막대·속도 보정에 쓴다.
// attribute 는 "minecraft:generic.max_health" 같은 이름, 수정자 id 는 "minecraft:..." 이름.
package org.domi.furnace.api.packet.clientbound;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundUpdateAttributesPacket(int entityId, List<Attribute> attributes) implements ClientboundPacket, FieldBacked {

    public enum Operation { ADD_VALUE, ADD_MULTIPLIED_BASE, ADD_MULTIPLIED_TOTAL }

    public record Modifier(String id, double amount, Operation operation) {}

    public record Attribute(String attribute, double base, List<Modifier> modifiers) {
        public Attribute { modifiers = List.copyOf(modifiers); }
    }

    public ClientboundUpdateAttributesPacket { attributes = List.copyOf(attributes); }

    @Override
    public PacketType<ClientboundUpdateAttributesPacket> type() { return PacketTypes.Clientbound.UPDATE_ATTRIBUTES; }

    @Override
    public PacketStruct fields() {
        List<PacketStruct> l = new ArrayList<>();
        for (Attribute a : attributes) {
            List<PacketStruct> ms = new ArrayList<>();
            for (Modifier m : a.modifiers()) ms.add(PacketStruct.of().with("id", m.id()).with("amount", m.amount()).with("operation", m.operation().name()));
            l.add(PacketStruct.of().with("attribute", a.attribute()).with("base", a.base()).with("modifiers", ms));
        }
        return PacketStruct.of().with("entity_id", entityId).with("attributes", l);
    }

    public static ClientboundUpdateAttributesPacket of(PacketStruct f) {
        List<Attribute> l = new ArrayList<>();
        for (Object o : (List<?>) f.get("attributes")) {
            PacketStruct s = (PacketStruct) o;
            List<Modifier> ms = new ArrayList<>();
            for (Object mo : (List<?>) s.get("modifiers")) {
                PacketStruct m = (PacketStruct) mo;
                ms.add(new Modifier((String) m.get("id"), (Double) m.get("amount"), Operation.valueOf((String) m.get("operation"))));
            }
            l.add(new Attribute((String) s.get("attribute"), (Double) s.get("base"), ms));
        }
        return new ClientboundUpdateAttributesPacket((Integer) f.get("entity_id"), l);
    }
}
