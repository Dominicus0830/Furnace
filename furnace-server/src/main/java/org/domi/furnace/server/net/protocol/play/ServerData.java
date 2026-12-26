// S→C server_data(0x4B, 바닐라 ClientboundServerDataPacket) — MOTD(글(JSON))와 서버 아이콘 PNG(있으면), 서명 채팅 강제 여부.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundServerDataPacket")
public record ServerData(Text motd, byte[] icon, boolean enforcesSecureChat) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_SERVER_DATA;

    @Override public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        Types.writeText(buf, motd);
        buf.writeBoolean(icon != null);
        if (icon != null) {
            Types.writeVarInt(buf, icon.length);
            buf.writeBytes(icon);
        }
        buf.writeBoolean(enforcesSecureChat);
    }
}
