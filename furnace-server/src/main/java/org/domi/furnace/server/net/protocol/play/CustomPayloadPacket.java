// S→C 커스텀 페이로드: 채널 이름 문자열 + 나머지 바이트 전부.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket")
public record CustomPayloadPacket(String channel, byte[] data) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_CUSTOM_PAYLOAD;
    /** 서버 브랜드 채널(ClientboundCustomPayloadPacket.BRAND). */
    public static final String BRAND = "minecraft:brand";
    /** 클라이언트→서버 페이로드의 바닐라 상한(ServerboundCustomPayloadPacket: 32767바이트). */
    public static final int MAX_SERVERBOUND = 32767;
    /** 서버→클라이언트 상한(ClientboundCustomPayloadPacket: 1048576바이트). */
    public static final int MAX_CLIENTBOUND = 1048576;

    /** 접속할 때 알리는 서버 이름(F3 화면). 내용은 문자열 하나. */
    public static CustomPayloadPacket brand(String name) {
        ByteBuf b = io.netty.buffer.Unpooled.buffer();
        Types.writeString(b, name);
        byte[] data = new byte[b.readableBytes()];
        b.readBytes(data);
        return new CustomPayloadPacket(BRAND, data);
    }

    @Override
    public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        if (data.length > MAX_CLIENTBOUND) throw new IllegalArgumentException("payload too large: " + data.length);
        Types.writeString(buf, channel);
        buf.writeBytes(data);
    }
}
