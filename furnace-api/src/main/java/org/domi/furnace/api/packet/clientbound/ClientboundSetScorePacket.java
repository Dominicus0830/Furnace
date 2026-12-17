// 점수 하나 넣기·바꾸기. owner 는 점수 주인(플레이어 이름 또는 엔티티 UUID 글), display 는 사이드바에 이름 대신 보일 글,
// numberFormat 은 이 점수만의 숫자 형식(없으면 목표의 형식).
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.scoreboard.NumberFormat;
import org.domi.furnace.api.text.Text;

public record ClientboundSetScorePacket(String owner, String objectiveName, int score, Optional<Text> display, Optional<NumberFormat> numberFormat)
        implements ClientboundPacket, FieldBacked {

    public ClientboundSetScorePacket {
        Objects.requireNonNull(display, "display");
        Objects.requireNonNull(numberFormat, "numberFormat");
    }

    public ClientboundSetScorePacket(String owner, String objectiveName, int score) { this(owner, objectiveName, score, Optional.empty(), Optional.empty()); }

    @Override
    public PacketType<ClientboundSetScorePacket> type() { return PacketTypes.Clientbound.SET_SCORE; }

    @Override
    public PacketStruct fields() {
        return PacketStruct.of().with("owner", owner).with("objective_name", objectiveName).with("score", score).with("display", display)
                .with("number_format", ScoreFormats.toStruct(numberFormat));
    }

    @SuppressWarnings("unchecked")
    public static ClientboundSetScorePacket of(PacketStruct f) {
        return new ClientboundSetScorePacket((String) f.get("owner"), (String) f.get("objective_name"), (Integer) f.get("score"),
                (Optional<Text>) f.get("display"), ScoreFormats.of(f.get("number_format")));
    }
}
