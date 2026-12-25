// S→C 커서에 든 아이템(clientbound set_cursor_item).
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundSetCursorItemPacket")
public record SetCursorItem(ItemStack item) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_SET_CURSOR_ITEM;

    @Override public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) { ContainerSetContent.writeSlot(buf, item); }
}
