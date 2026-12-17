// S→C 쿠키 요청(플레이 0x16): 키 문자열. 클라이언트는 플레이 cookie_response(0x11)로 답한다.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.cookie.ClientboundCookieRequestPacket")
public record PlayCookieRequest(String key) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_COOKIE_REQUEST;

    @Override
    public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) { Types.writeString(buf, key); }
}
