// 블록 이벤트(상자 열림·소리 블록 음·피스톤 등). b0·b1 의 뜻은 블록마다 다르다. block 은 "minecraft:chest" 같은 이름.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.world.BlockPos;

public record ClientboundBlockEventPacket(BlockPos pos, int b0, int b1, String block) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundBlockEventPacket> type() { return PacketTypes.Clientbound.BLOCK_EVENT; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("pos", pos).with("b0", b0).with("b1", b1).with("block", block); }

    public static ClientboundBlockEventPacket of(PacketStruct f) { return new ClientboundBlockEventPacket((BlockPos) f.get("pos"), (Integer) f.get("b0"), (Integer) f.get("b1"), (String) f.get("block")); }
}
