// S→C 플레이어 인벤토리 칸 하나(clientbound set_player_inventory): 인벤토리 번호(창 칸이 아니다)와 아이템. 열린 창과 무관하다.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket")
public record SetPlayerInventory(int slot, ItemStack item) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_SET_PLAYER_INVENTORY;

    @Override public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        Types.writeVarInt(buf, slot);
        ContainerSetContent.writeSlot(buf, item);
    }
}
