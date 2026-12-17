// 점수판 패킷이 같이 쓰는 숫자 형식 ↔ 필드 묶음 변환({type, style | value}, 범용 코덱 number_format 과 같은 꼴).
package org.domi.furnace.api.packet.clientbound;

import java.util.Optional;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.scoreboard.NumberFormat;
import org.domi.furnace.api.text.Text;

final class ScoreFormats {

    private ScoreFormats() {}

    static Optional<PacketStruct> toStruct(Optional<NumberFormat> f) {
        return f.map(n -> switch (n) {
            case NumberFormat.Blank b -> PacketStruct.of().with("type", b.type());
            case NumberFormat.Styled s -> PacketStruct.of().with("type", s.type()).with("style", s.style());
            case NumberFormat.Fixed x -> PacketStruct.of().with("type", x.type()).with("value", x.value());
        });
    }

    static Optional<NumberFormat> of(Object v) {
        return ((Optional<?>) v).map(o -> {
            PacketStruct s = (PacketStruct) o;
            return switch ((String) s.get("type")) {
                case "minecraft:blank" -> NumberFormat.blank();
                case "minecraft:styled" -> NumberFormat.styled((NbtCompound) s.get("style"));
                case "minecraft:fixed" -> NumberFormat.fixed((Text) s.get("value"));
                default -> throw new IllegalArgumentException("unknown number format: " + s.get("type"));
            };
        });
    }
}
