// 플레이어 시선을 한 점이나 엔티티로 돌린다. entity 가 null 이면 (x, y, z) 를 보고, 있으면 그 엔티티의 toAnchor 쪽을 본다(그때 toAnchor 필수).
package org.domi.furnace.api.packet.clientbound;

import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundPlayerLookAtPacket(Anchor fromAnchor, double x, double y, double z, Integer entity, Anchor toAnchor) implements ClientboundPacket, FieldBacked {

    /** 바닐라 EntityAnchorArgument.Anchor. */
    public enum Anchor { FEET, EYES }

    public ClientboundPlayerLookAtPacket {
        Objects.requireNonNull(fromAnchor, "fromAnchor");
        if ((entity == null) != (toAnchor == null)) throw new IllegalArgumentException("entity and toAnchor must be given together");
    }

    public static ClientboundPlayerLookAtPacket atPoint(Anchor from, double x, double y, double z) { return new ClientboundPlayerLookAtPacket(from, x, y, z, null, null); }

    @Override
    public PacketType<ClientboundPlayerLookAtPacket> type() { return PacketTypes.Clientbound.PLAYER_LOOK_AT; }

    @Override
    public PacketStruct fields() {
        Optional<PacketStruct> at = Optional.empty();
        if (entity != null) {
            var m = new LinkedHashMap<String, Object>();
            m.put("entity", entity);
            m.put("to_anchor", toAnchor.name());
            at = Optional.of(PacketStruct.of(m));
        }
        return PacketStruct.of().with("from_anchor", fromAnchor.name()).with("x", x).with("y", y).with("z", z).with("at_entity", at);
    }

    public static ClientboundPlayerLookAtPacket of(PacketStruct f) {
        PacketStruct at = (PacketStruct) ((Optional<?>) f.get("at_entity")).orElse(null);
        return new ClientboundPlayerLookAtPacket(Anchor.valueOf((String) f.get("from_anchor")), (Double) f.get("x"), (Double) f.get("y"), (Double) f.get("z"),
                at == null ? null : (Integer) at.get("entity"), at == null ? null : Anchor.valueOf((String) at.get("to_anchor")));
    }
}
