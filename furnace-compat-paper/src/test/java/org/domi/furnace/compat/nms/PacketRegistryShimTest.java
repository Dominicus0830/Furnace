// N3 1단계 패킷 등록부 shim: 패킷 라이브러리(ProtocolLib)가 1.20.1 에서 리플렉션으로 읽는 모양(ConnectionProtocol 의 방향별 번호·패킷 클래스)을
// 번호 표(furnace-api ProtocolIds)·스키마와 대조한다.
package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelFuture;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerConnectionListener;
import org.domi.furnace.api.packet.PacketDirection;
import org.domi.furnace.api.packet.schema.PacketDef;
import org.domi.furnace.api.packet.schema.PacketSchema;
import org.domi.furnace.api.packet.schema.ProtocolIds;
import org.junit.jupiter.api.Test;

class PacketRegistryShimTest {

    private static final ProtocolIds IDS = ProtocolIds.current();
    private static final PacketSchema SCHEMA = PacketSchema.current();

    private static ConnectionProtocol connectionProtocol(String protocol) {
        return switch (protocol) {
            case "game" -> ConnectionProtocol.PLAY;
            case "handshake" -> ConnectionProtocol.HANDSHAKING;
            case "status" -> ConnectionProtocol.STATUS;
            case "login" -> ConnectionProtocol.LOGIN;
            default -> throw new IllegalArgumentException(protocol);
        };
    }

    @Test
    void connectionProtocolAndFlowMatchVanillaOrder() {
        assertArrayEquals(new String[] {"HANDSHAKING", "PLAY", "STATUS", "LOGIN"},
                java.util.Arrays.stream(ConnectionProtocol.values()).map(Enum::name).toArray(String[]::new));
        assertEquals(0, ConnectionProtocol.PLAY.getId());
        assertEquals(PacketFlow.SERVERBOUND, PacketFlow.values()[0]);
        assertEquals(PacketFlow.CLIENTBOUND, PacketFlow.SERVERBOUND.getOpposite());
    }

    @Test
    void everyProtocolRegistryMatchesTheIdTable() {
        for (String protocol : IDS.protocols()) {
            for (PacketDirection d : PacketDirection.values()) {
                List<ProtocolIds.Entry> expected = IDS.entries(protocol, d);
                var byId = connectionProtocol(protocol).getPacketsByIds(d == PacketDirection.CLIENTBOUND ? PacketFlow.CLIENTBOUND : PacketFlow.SERVERBOUND);
                assertEquals(expected.size(), byId.size(), protocol + " " + d);
                for (int i = 0; i < expected.size(); i++) {
                    ProtocolIds.Entry e = expected.get(i);
                    PacketDef def = SCHEMA.packet(e.holder(), d, e.wireName()).orElseThrow();
                    assertEquals(def.binaryName(), byId.get(i).getName(), protocol + " " + d + " #" + i);
                }
            }
        }
    }

    @Test
    void serverConnectionListenerHasAReplaceableChannelFutureList() throws Exception {
        ServerConnectionListener conn = MinecraftServer.getServer().getConnection();
        assertSame(conn, MinecraftServer.getServer().getConnection());
        // ProtocolLib: List 파생 필드 중 제네릭 이름에 ChannelFuture 가 든 것을 찾아 갈아 끼운다
        Field channels = null;
        for (Field f : ServerConnectionListener.class.getDeclaredFields()) {
            if (List.class.isAssignableFrom(f.getType()) && !Modifier.isStatic(f.getModifiers()) && f.getGenericType().getTypeName().contains(ChannelFuture.class.getName())) channels = f;
        }
        assertNotNull(channels);
        channels.setAccessible(true);
        List<?> original = (List<?>) channels.get(conn);
        assertEquals(1, original.size(), "새 접속을 받는 가상 서버 채널 하나");
        assertTrue(((ChannelFuture) original.getFirst()).channel().isActive());
        List<ChannelFuture> replacement = new ArrayList<>();
        channels.set(conn, replacement);
        assertSame(replacement, channels.get(conn));
        channels.set(conn, original);
    }

    @Test
    void friendlyByteBufWritesTheProtocolValueFormats() {
        ByteBuf raw = Unpooled.buffer();
        FriendlyByteBuf buf = new FriendlyByteBuf(raw);
        UUID id = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");
        buf.writeVarInt(0).writeVarInt(127).writeVarInt(128).writeVarInt(-1).writeVarInt(Integer.MAX_VALUE)
                .writeVarLong(-1L).writeVarLong(300L).writeUtf("héllo 월드").writeUUID(id).writeByteArray(new byte[] {1, 2, 3})
                .writeBlockPos(new BlockPos(-5, 70, 12345)).writeResourceLocation(new ResourceLocation("stone"))
                .writeVarIntArray(new int[] {1, 300}).writeLongArray(new long[] {7L, -7L}).writeEnum(PacketFlow.CLIENTBOUND);
        // 바닐라 와이어와 같은 바이트: 128 → 0x80 0x01, -1 → ff ff ff ff 0f
        ByteBuf probe = Unpooled.buffer();
        new FriendlyByteBuf(probe).writeVarInt(128).writeVarInt(-1);
        assertArrayEquals(new byte[] {(byte) 0x80, 0x01, (byte) 0xff, (byte) 0xff, (byte) 0xff, (byte) 0xff, 0x0f}, bytes(probe));
        assertEquals(1, FriendlyByteBuf.getVarIntSize(127));
        assertEquals(2, FriendlyByteBuf.getVarIntSize(128));
        assertEquals(5, FriendlyByteBuf.getVarIntSize(-1));
        assertEquals(10, FriendlyByteBuf.getVarLongSize(-1L));

        assertEquals(0, buf.readVarInt());
        assertEquals(127, buf.readVarInt());
        assertEquals(128, buf.readVarInt());
        assertEquals(-1, buf.readVarInt());
        assertEquals(Integer.MAX_VALUE, buf.readVarInt());
        assertEquals(-1L, buf.readVarLong());
        assertEquals(300L, buf.readVarLong());
        assertEquals("héllo 월드", buf.readUtf());
        assertEquals(id, buf.readUUID());
        assertArrayEquals(new byte[] {1, 2, 3}, buf.readByteArray());
        BlockPos pos = buf.readBlockPos();
        assertEquals(-5, pos.getX());
        assertEquals(70, pos.getY());
        assertEquals(12345, pos.getZ());
        assertEquals(new ResourceLocation("stone"), buf.readResourceLocation());
        assertArrayEquals(new int[] {1, 300}, buf.readVarIntArray());
        assertArrayEquals(new long[] {7L, -7L}, buf.readLongArray());
        assertEquals(PacketFlow.CLIENTBOUND, buf.readEnum(PacketFlow.class));
        assertEquals(0, buf.readableBytes());
        // 위임: 읽기·쓰기 위치는 안쪽 버퍼와 같다
        assertEquals(raw.readerIndex(), buf.readerIndex());
        assertEquals(raw.writerIndex(), buf.writerIndex());
    }

    @Test
    void friendlyByteBufDelegatesAndDoesNotWrapDerivedBuffers() {
        ByteBuf raw = Unpooled.buffer();
        FriendlyByteBuf buf = new FriendlyByteBuf(raw);
        buf.writeInt(0x01020304).writeByte(9);
        assertEquals(5, raw.writableBytes() >= 0 ? raw.readableBytes() : -1);
        assertSame(buf, buf.writeShort(1), "체이닝은 감싼 객체를 돌려준다");
        // 바닐라(vw.copy)처럼 안쪽 ByteBuf 를 감싸지 않고 그대로 돌려준다
        assertFalse(buf.copy() instanceof FriendlyByteBuf);
        assertFalse(buf.duplicate() instanceof FriendlyByteBuf);
        assertFalse(buf.slice() instanceof FriendlyByteBuf);
        assertEquals(0x01020304, buf.getInt(0));
        assertEquals(1, buf.refCnt());
        assertTrue(buf.release());
        assertEquals(0, raw.refCnt());
        // 문자열 길이 상한
        FriendlyByteBuf small = new FriendlyByteBuf(Unpooled.buffer());
        assertThrows(io.netty.handler.codec.EncoderException.class, () -> small.writeUtf("abcd", 3));
        small.writeUtf("abc", 3);
        assertThrows(io.netty.handler.codec.DecoderException.class, () -> small.readUtf(2));
        // 바닐라 wp.a: 길이가 남은 바이트보다 크면 DecoderException
        FriendlyByteBuf truncated = new FriendlyByteBuf(Unpooled.buffer());
        truncated.writeVarInt(5).writeBytes(new byte[] {1, 2});
        var ex = assertThrows(io.netty.handler.codec.DecoderException.class, truncated::readUtf);
        assertEquals("Not enough bytes in buffer, expected 5, but got 2", ex.getMessage());
    }

    private static byte[] bytes(ByteBuf b) {
        byte[] out = new byte[b.readableBytes()];
        b.getBytes(b.readerIndex(), out);
        return out;
    }
}
