// 시뮬레이션 거리(청크). 클라이언트가 그 밖의 엔티티를 예측하지 않는다.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundSetSimulationDistancePacket(int simulationDistance) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundSetSimulationDistancePacket> type() { return PacketTypes.Clientbound.SET_SIMULATION_DISTANCE; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("simulation_distance", simulationDistance); }

    public static ClientboundSetSimulationDistancePacket of(PacketStruct f) { return new ClientboundSetSimulationDistancePacket((Integer) f.get("simulation_distance")); }
}
