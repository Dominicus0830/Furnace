// 점수 하나 넣기·바꾸기·지우기. owner 는 점수 주인(플레이어 이름 또는 엔티티 UUID 글)이다.
// objectiveName 이 null 이면 지우기(REMOVE)에서 모든 목표의 점수를 지운다(와이어는 빈 글). score 는 CHANGE 일 때만 나간다.
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundSetScorePacket(String owner, String objectiveName, int score, Method method) implements ClientboundPacket, FieldBacked {

    /** 바닐라 ServerScoreboard.Method. */
    public enum Method { CHANGE, REMOVE }

    public ClientboundSetScorePacket {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(method, "method");
        if (method == Method.CHANGE) Objects.requireNonNull(objectiveName, "objectiveName");
        else score = 0;
    }

    /** 점수를 넣거나 바꾼다. */
    public ClientboundSetScorePacket(String owner, String objectiveName, int score) { this(owner, objectiveName, score, Method.CHANGE); }

    /** 점수를 지운다. objectiveName 이 null 이면 모든 목표에서 지운다. */
    public static ClientboundSetScorePacket remove(String owner, String objectiveName) { return new ClientboundSetScorePacket(owner, objectiveName, 0, Method.REMOVE); }

    @Override
    public PacketType<ClientboundSetScorePacket> type() { return PacketTypes.Clientbound.SET_SCORE; }

    @Override
    public PacketStruct fields() {
        return PacketStruct.of().with("owner", owner).with("method", method.name()).with("objective_name", Optional.ofNullable(objectiveName))
                .with("score", method == Method.CHANGE ? Optional.of(score) : Optional.empty());
    }

    public static ClientboundSetScorePacket of(PacketStruct f) {
        return new ClientboundSetScorePacket((String) f.get("owner"), (String) ((Optional<?>) f.get("objective_name")).orElse(null),
                ((Optional<?>) f.get("score")).map(o -> (Integer) o).orElse(0), Method.valueOf((String) f.get("method")));
    }
}
