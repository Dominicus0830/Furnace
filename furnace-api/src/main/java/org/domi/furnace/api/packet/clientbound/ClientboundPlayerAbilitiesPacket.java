// 플레이어 능력 상태 — 무적·날고 있음·날 수 있음·창조 모드(즉시 부수기) 표시와 비행·걷기 속도.
package org.domi.furnace.api.packet.clientbound;


import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundPlayerAbilitiesPacket(boolean invulnerable, boolean flying, boolean canFly, boolean instabuild, float flyingSpeed, float walkingSpeed) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundPlayerAbilitiesPacket> type() { return PacketTypes.Clientbound.PLAYER_ABILITIES; }

    @Override
    public PacketStruct fields() {
        return PacketStruct.of().with("invulnerable", invulnerable).with("is_flying", flying).with("can_fly", canFly).with("instabuild", instabuild)
                .with("flying_speed", flyingSpeed).with("walking_speed", walkingSpeed);
    }

    public static ClientboundPlayerAbilitiesPacket of(PacketStruct f) {
        return new ClientboundPlayerAbilitiesPacket((Boolean) f.get("invulnerable"), (Boolean) f.get("is_flying"), (Boolean) f.get("can_fly"),
                (Boolean) f.get("instabuild"), (Float) f.get("flying_speed"), (Float) f.get("walking_speed"));
    }
}
