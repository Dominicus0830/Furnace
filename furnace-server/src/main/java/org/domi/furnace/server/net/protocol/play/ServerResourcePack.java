// S→C 리소스팩 보내기(resource_pack): 주소, SHA-1(40자), 꼭 받아야 하나, 안내 글(없을 수 있음). 팩은 한 번에 하나고 id 가 없다.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundResourcePackPacket")
public record ServerResourcePack(String url, String hash, boolean required, Text prompt) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_RESOURCE_PACK;
    public static final int MAX_HASH_LENGTH = 40;

    public ServerResourcePack {
        if (hash.length() > MAX_HASH_LENGTH) throw new IllegalArgumentException("Hash is too long (max 40, was " + hash.length() + ")");
    }

    @Override
    public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        Types.writeString(buf, url);
        Types.writeString(buf, hash);
        buf.writeBoolean(required);
        buf.writeBoolean(prompt != null);
        if (prompt != null) Types.writeText(buf, prompt);
    }
}
