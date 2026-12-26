// S→C 탭 목록 머리말·꼬리말(0x6D).
package org.domi.furnace.server.net.protocol.play;

import org.domi.furnace.server.net.io.Types;
import io.netty.buffer.ByteBuf;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundTabListPacket")
public record TabListHeaderFooter(Text header, Text footer) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_TAB_LIST;

    @Override
    public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        Types.writeText(buf, header);
        Types.writeText(buf, footer);
    }
}
