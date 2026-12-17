// 피해 이벤트 — 클라이언트가 맞는 모션·소리를 낸다. sourceType 은 "minecraft:fall" 같은 damage_type 이름이다.
// causeId·directId 는 엔티티 번호이고 -1 이 없음이다(와이어는 번호 + 1, 0 = 없음). position 은 명시 위치(없으면 null).
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundDamageEventPacket(int entityId, String sourceType, int causeId, int directId, double[] position) implements ClientboundPacket, FieldBacked {

    public ClientboundDamageEventPacket {
        Objects.requireNonNull(sourceType, "sourceType");
        if (causeId < -1 || directId < -1) throw new IllegalArgumentException("entity id must be at least -1 (none)");
        if (position != null) {
            if (position.length != 3) throw new IllegalArgumentException("position must be {x, y, z}");
            position = position.clone();
        }
    }

    @Override
    public double[] position() { return position == null ? null : position.clone(); }

    @Override
    public boolean equals(Object o) {
        return o instanceof ClientboundDamageEventPacket p && entityId == p.entityId && sourceType.equals(p.sourceType) && causeId == p.causeId
                && directId == p.directId && java.util.Arrays.equals(position, p.position);
    }

    @Override
    public int hashCode() { return Objects.hash(entityId, sourceType, causeId, directId, java.util.Arrays.hashCode(position)); }

    @Override
    public String toString() {
        return "ClientboundDamageEventPacket[entityId=" + entityId + ", sourceType=" + sourceType + ", causeId=" + causeId + ", directId=" + directId
                + ", position=" + java.util.Arrays.toString(position) + "]";
    }

    @Override
    public PacketType<ClientboundDamageEventPacket> type() { return PacketTypes.Clientbound.DAMAGE_EVENT; }

    @Override
    public PacketStruct fields() {
        Optional<PacketStruct> pos = position == null ? Optional.empty()
                : Optional.of(PacketStruct.of().with("x", position[0]).with("y", position[1]).with("z", position[2]));
        return PacketStruct.of().with("entity_id", entityId).with("source_type", sourceType).with("source_cause_id", causeId)
                .with("source_direct_id", directId).with("source_position", pos);
    }

    public static ClientboundDamageEventPacket of(PacketStruct f) {
        double[] pos = null;
        if (((Optional<?>) f.get("source_position")).orElse(null) instanceof PacketStruct s) pos = new double[]{(Double) s.get("x"), (Double) s.get("y"), (Double) s.get("z")};
        return new ClientboundDamageEventPacket((Integer) f.get("entity_id"), (String) f.get("source_type"), (Integer) f.get("source_cause_id"),
                (Integer) f.get("source_direct_id"), pos);
    }
}
