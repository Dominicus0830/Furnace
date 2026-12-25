// S→C place_ghost_recipe(바닐라 ClientboundPlaceGhostRecipePacket) — 재료가 모자란 조합법을 격자에 흐리게 보여 준다.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;
import org.domi.furnace.server.recipe.RecipeDisplay;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundPlaceGhostRecipePacket")
public record PlaceGhostRecipe(int containerId, RecipeDisplay display) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_PLACE_GHOST_RECIPE;

    @Override public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        Types.writeVarInt(buf, containerId);
        display.write(buf);
    }
}
