// 난이도 표시(설정 화면). locked 면 클라이언트가 난이도 버튼을 잠근다. 서버 난이도는 바꾸지 않는다.
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.world.Difficulty;

public record ClientboundChangeDifficultyPacket(Difficulty difficulty, boolean locked) implements ClientboundPacket, FieldBacked {

    public ClientboundChangeDifficultyPacket { Objects.requireNonNull(difficulty, "difficulty"); }

    @Override
    public PacketType<ClientboundChangeDifficultyPacket> type() { return PacketTypes.Clientbound.CHANGE_DIFFICULTY; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("difficulty", difficulty.name()).with("locked", locked); }   // 바닐라 Difficulty 이름과 같다

    public static ClientboundChangeDifficultyPacket of(PacketStruct f) {
        return new ClientboundChangeDifficultyPacket(Difficulty.valueOf((String) f.get("difficulty")), (Boolean) f.get("locked"));
    }
}
