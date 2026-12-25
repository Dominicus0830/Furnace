// S→C recipe_book_remove(바닐라 ClientboundRecipeBookRemovePacket) — 잊은 표시 번호들.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundRecipeBookRemovePacket")
public record RecipeBookRemove(int[] displayIds) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_RECIPE_BOOK_REMOVE;

    @Override public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        Types.writeVarInt(buf, displayIds.length);
        for (int id : displayIds) Types.writeVarInt(buf, id);
    }
}
