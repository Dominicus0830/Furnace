// 월드 시간. tickDayTime 이 거짓이면 클라이언트가 하루 시간을 스스로 흘리지 않는다(doDaylightCycle 이 false 일 때).
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundSetTimePacket(long gameTime, long dayTime, boolean tickDayTime) implements ClientboundPacket {

    /** 1.21.1 까지의 표기: 음수 dayTime 은 하루 시간을 멈춘다. */
    public ClientboundSetTimePacket(long gameTime, long dayTime) { this(gameTime, dayTime < 0 ? -dayTime : dayTime, dayTime >= 0); }

    @Override
    public PacketType<ClientboundSetTimePacket> type() { return PacketTypes.Clientbound.SET_TIME; }
}
