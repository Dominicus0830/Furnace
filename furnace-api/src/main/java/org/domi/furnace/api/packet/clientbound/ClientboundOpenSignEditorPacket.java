// 표지판 편집 화면 열기(앞·뒷면 선택).
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.world.BlockPos;

public record ClientboundOpenSignEditorPacket(BlockPos pos, boolean frontText) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundOpenSignEditorPacket> type() { return PacketTypes.Clientbound.OPEN_SIGN_EDITOR; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("pos", pos).with("is_front_text", frontText); }

    public static ClientboundOpenSignEditorPacket of(PacketStruct f) { return new ClientboundOpenSignEditorPacket((BlockPos) f.get("pos"), (Boolean) f.get("is_front_text")); }
}
