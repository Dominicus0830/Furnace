// 크래시 보고서에 덧붙일 항목(키 → 값). 바닐라 상한: 32개, 키 128자, 값 4096자(넘으면 보낼 때 거부).
package org.domi.furnace.api.packet.clientbound;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundCustomReportDetailsPacket(Map<String, String> details) implements ClientboundPacket, FieldBacked {

    public ClientboundCustomReportDetailsPacket { details = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(Objects.requireNonNull(details, "details"))); }

    @Override
    public PacketType<ClientboundCustomReportDetailsPacket> type() { return PacketTypes.Clientbound.CUSTOM_REPORT_DETAILS; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("details", PacketStruct.of(details)); }

    public static ClientboundCustomReportDetailsPacket of(PacketStruct f) {
        Map<String, String> m = new LinkedHashMap<>();
        ((PacketStruct) f.get("details")).asMap().forEach((k, v) -> m.put(k, (String) v));
        return new ClientboundCustomReportDetailsPacket(m);
    }
}
