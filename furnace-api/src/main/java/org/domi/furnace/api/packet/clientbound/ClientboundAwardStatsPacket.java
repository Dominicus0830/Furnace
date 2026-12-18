// 통계 값 보내기. 바닐라는 통계→숫자 맵이라 같은 통계를 두 번 담지 못한다(담으면 쓸 때 IllegalArgumentException).
// type 은 stat_type 이름("minecraft:mined"), value 는 그 종류의 레지스트리 이름(mined 면 블록 이름). 줄여 쓴 이름도 쓸 때는 받는다.
package org.domi.furnace.api.packet.clientbound;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundAwardStatsPacket(List<Stat> stats) implements ClientboundPacket, FieldBacked {

    public record Stat(String type, String value, int amount) {
        public Stat {
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(value, "value");
        }
    }

    public ClientboundAwardStatsPacket { stats = List.copyOf(stats); }

    @Override
    public PacketType<ClientboundAwardStatsPacket> type() { return PacketTypes.Clientbound.AWARD_STATS; }

    @Override
    public PacketStruct fields() {
        List<PacketStruct> l = new ArrayList<>();
        for (Stat s : stats) l.add(PacketStruct.of().with("type", s.type()).with("value", s.value()).with("amount", s.amount()));
        return PacketStruct.of().with("stats", l);
    }

    public static ClientboundAwardStatsPacket of(PacketStruct f) {
        List<Stat> l = new ArrayList<>();
        for (Object o : (List<?>) f.get("stats")) {
            PacketStruct s = (PacketStruct) o;
            l.add(new Stat((String) s.get("type"), (String) s.get("value"), (Integer) s.get("amount")));
        }
        return new ClientboundAwardStatsPacket(l);
    }
}
