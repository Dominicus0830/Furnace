// 아이템 재사용 대기(화면의 회색 덮개). item 은 "minecraft:ender_pearl" 같은 아이템 이름, duration 은 틱(0 = 풀기).
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

/** 사용 대기. cooldownGroup 은 use_cooldown 컴포넌트의 묶음 이름이고, 없으면 아이템 이름이다. */
public record ClientboundCooldownPacket(String cooldownGroup, int duration) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundCooldownPacket> type() { return PacketTypes.Clientbound.COOLDOWN; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("cooldown_group", cooldownGroup).with("duration", duration); }

    public static ClientboundCooldownPacket of(PacketStruct f) { return new ClientboundCooldownPacket((String) f.get("cooldown_group"), (Integer) f.get("duration")); }
}
