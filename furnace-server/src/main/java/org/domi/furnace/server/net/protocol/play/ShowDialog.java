// S→C 대화 창 보이기 — 등록된 것은 번호+1, 직접 정의는 0 뒤에 NBT.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtWriter;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;
import org.domi.furnace.server.net.io.Types;

/** registryId 가 0 이상이면 등록된 대화 창, 아니면 inline 정의. */
@VanillaPort("net.minecraft.network.protocol.common.ClientboundShowDialogPacket")
public record ShowDialog(int registryId, NbtCompound inline) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_SHOW_DIALOG;

    @Override
    public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        Types.writeVarInt(buf, registryId < 0 ? 0 : registryId + 1);
        if (registryId < 0) new NbtWriter(buf).writeCompound(inline);
    }
}
