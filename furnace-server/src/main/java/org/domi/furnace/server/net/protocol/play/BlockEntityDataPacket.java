// block_entity_data(clientbound): 칸 위치 + 블록 엔티티 종류 id + 갱신 태그(비었으면 바닐라처럼 null = 0 한 바이트).
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtWriter;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket")
public record BlockEntityDataPacket(int x, int y, int z, int typeId, NbtCompound tag) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_BLOCK_ENTITY_DATA;

    @Override
    public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        Types.writeBlockPos(buf, x, y, z);
        Types.writeVarInt(buf, typeId);
        if (tag == null || tag.tags().isEmpty()) buf.writeByte(0);
        else new NbtWriter(buf).writeCompound(tag);
    }
}
