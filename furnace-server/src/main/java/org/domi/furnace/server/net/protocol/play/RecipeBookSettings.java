// S→C recipe_book_settings(바닐라 ClientboundRecipeBookSettingsPacket) — 책 4종의 열림·제작 가능 필터(boolean 8개).
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundRecipeBookSettingsPacket")
public record RecipeBookSettings(boolean[] settings) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_RECIPE_BOOK_SETTINGS;

    @Override public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        for (boolean b : settings) buf.writeBoolean(b);
    }
}
