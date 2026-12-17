// S→C 쿠키 저장(플레이 0x6B): 키 문자열 + 바이트 배열(VarInt 길이, 바닐라 상한 5120바이트).
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;
import org.domi.furnace.server.net.protocol.configuration.StoreCookie;

@VanillaPort("net.minecraft.network.protocol.common.ClientboundStoreCookiePacket")
public record PlayStoreCookie(String key, byte[] payload) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_STORE_COOKIE;

    public PlayStoreCookie {
        if (payload.length > StoreCookie.MAX_PAYLOAD) throw new IllegalArgumentException("the cookie value is too large (max " + StoreCookie.MAX_PAYLOAD + " bytes): " + payload.length);
    }

    @Override
    public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        Types.writeString(buf, key);
        Types.writeVarInt(buf, payload.length);
        buf.writeBytes(payload);
    }
}
