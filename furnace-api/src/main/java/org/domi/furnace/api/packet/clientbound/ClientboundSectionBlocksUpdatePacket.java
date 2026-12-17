// 한 섹션(16³) 안의 블록 여러 개를 한 번에 바꾼다. sectionPos 는 바닐라 SectionPos.asLong(x 22비트·z 22비트·y 20비트),
// positions 는 섹션 안 칸 번호((x<<8)|(z<<4)|y, 0~4095), states[i] 가 positions[i] 칸의 새 블록 상태다.
package org.domi.furnace.api.packet.clientbound;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.world.BlockData;

public record ClientboundSectionBlocksUpdatePacket(long sectionPos, List<Short> positions, List<BlockData> states) implements ClientboundPacket, FieldBacked {

    public ClientboundSectionBlocksUpdatePacket {
        positions = List.copyOf(Objects.requireNonNull(positions, "positions"));
        states = List.copyOf(Objects.requireNonNull(states, "states"));
        if (positions.size() != states.size()) throw new IllegalArgumentException("positions (" + positions.size() + ") and states (" + states.size() + ") have different lengths");
        for (Short p : positions) if (p < 0 || p > 0xFFF) throw new IllegalArgumentException("position must be in 0~4095: " + p);
    }

    @Override
    public PacketType<ClientboundSectionBlocksUpdatePacket> type() { return PacketTypes.Clientbound.SECTION_BLOCKS_UPDATE; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("section_pos", sectionPos).with("positions", positions).with("states", states); }

    public static ClientboundSectionBlocksUpdatePacket of(PacketStruct f) {
        List<Short> pos = new ArrayList<>();
        for (Object o : (List<?>) f.get("positions")) pos.add((Short) o);
        List<BlockData> st = new ArrayList<>();
        for (Object o : (List<?>) f.get("states")) st.add((BlockData) o);
        return new ClientboundSectionBlocksUpdatePacket((Long) f.get("section_pos"), pos, st);
    }
}
