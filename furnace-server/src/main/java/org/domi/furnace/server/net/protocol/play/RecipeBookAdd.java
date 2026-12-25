// S→C recipe_book_add(바닐라 ClientboundRecipeBookAddPacket) — 표시 정보 목록(각각 플래그 1 알림, 2 강조)과 책을 새로 채우는지.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundRecipeBookAddPacket")
public record RecipeBookAdd(byte[] body) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_RECIPE_BOOK_ADD;

    @Override public int id() { return ID; }

    @Override public void write(ByteBuf buf) { buf.writeBytes(body); }
}
