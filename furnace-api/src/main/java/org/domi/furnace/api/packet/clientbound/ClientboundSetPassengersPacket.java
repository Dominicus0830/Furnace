// 탑승자 목록(전체 교체). vehicle 엔티티에 passengers 가 앉은 것으로 보인다. 빈 배열이면 모두 내린다.
package org.domi.furnace.api.packet.clientbound;

import java.util.Arrays;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundSetPassengersPacket(int vehicle, int[] passengers) implements ClientboundPacket, FieldBacked {

    public ClientboundSetPassengersPacket { passengers = passengers.clone(); }

    @Override
    public int[] passengers() { return passengers.clone(); }

    @Override
    public PacketType<ClientboundSetPassengersPacket> type() { return PacketTypes.Clientbound.SET_PASSENGERS; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("vehicle", vehicle).with("passengers", passengers); }

    public static ClientboundSetPassengersPacket of(PacketStruct f) { return new ClientboundSetPassengersPacket((Integer) f.get("vehicle"), (int[]) f.get("passengers")); }

    @Override
    public boolean equals(Object o) { return o instanceof ClientboundSetPassengersPacket p && vehicle == p.vehicle && Arrays.equals(passengers, p.passengers); }

    @Override
    public int hashCode() { return 31 * vehicle + Arrays.hashCode(passengers); }

    @Override
    public String toString() { return "ClientboundSetPassengersPacket[vehicle=" + vehicle + ", passengers=" + Arrays.toString(passengers) + "]"; }
}
