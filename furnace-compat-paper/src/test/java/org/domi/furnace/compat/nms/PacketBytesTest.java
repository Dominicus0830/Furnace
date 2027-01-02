package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.DecoderException;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.server.MinecraftServer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.api.packet.PacketDirection;
import org.domi.furnace.api.packet.schema.ProtocolIds;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 플러그인이 접속 틀(GameProtocols)을 bind 해 얻은 코덱으로 NMS 패킷을 바이트로 쓰고 읽는다. 전 종류 대조는 PacketCodecShellTest(껍데기 시험). */
class PacketBytesTest {

    @TempDir
    Path tmp;

    private FurnaceTestServer start() throws Exception {
        // 호환 계층은 버킷 플러그인이 있을 때만 켜진다 — 빈 플러그인 하나
        Path jar = JarCompiler.jar(tmp.resolve("bytes.jar"), "name: Bytes\nversion: '1'\nmain: b.P\napi-version: '1.21'\n",
                Map.of("b.P", "package b; public final class P extends org.bukkit.plugin.java.JavaPlugin {}"), Set.of());
        return FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
    }

    /** ViaVersion 처럼 통로에 있는 처리기의 protected encode·decode 를 직접 부른다. */
    private static void call(Object handler, String name, Class<?> message, Object... args) throws Throwable {
        Method m = handler.getClass().getDeclaredMethod(name, ChannelHandlerContext.class, message, name.equals("encode") ? ByteBuf.class : List.class);
        m.setAccessible(true);
        try {
            m.invoke(handler, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    @Test
    void pipelineEncoderAndDecoderTurnPacketsIntoBytesAndBack() throws Throwable {
        try (FurnaceTestServer server = start()) {
            server.join("Bytes");
            server.tick(2);
            var pipeline = ((CraftPlayer) Bukkit.getPlayer("Bytes")).getHandle().connection.connection.channel.pipeline();
            Object encoder = pipeline.get("encoder"), decoder = pipeline.get("decoder");
            ByteBuf out = Unpooled.buffer();
            call(encoder, "encode", Packet.class, pipeline.context("encoder"), new ClientboundRemoveEntitiesPacket(5, 300), out);
            assertArrayEquals(new byte[] {number("remove_entities", PacketDirection.CLIENTBOUND), 2, 5, (byte) 0xAC, 2}, ByteBufUtil.getBytes(out));

            byte held = number("set_carried_item", PacketDirection.SERVERBOUND);
            List<Object> read = new ArrayList<>();
            call(decoder, "decode", ByteBuf.class, pipeline.context("decoder"), Unpooled.wrappedBuffer(new byte[] {held, 0, 4}), read);
            assertEquals(4, assertInstanceOf(ServerboundSetCarriedItemPacket.class, read.getFirst()).getSlot());
            call(decoder, "decode", ByteBuf.class, pipeline.context("decoder"), Unpooled.EMPTY_BUFFER, read);
            assertEquals(1, read.size());
            // 바닐라 예외 문장
            assertEquals("Packet play/serverbound/minecraft:set_carried_item (ServerboundSetCarriedItemPacket) was larger than I expected, found 1 bytes extra whilst reading packet serverbound/minecraft:set_carried_item",
                    assertThrows(IOException.class, () -> call(decoder, "decode", ByteBuf.class, pipeline.context("decoder"), Unpooled.wrappedBuffer(new byte[] {held, 0, 4, 9}), read)).getMessage());
        }
    }

    private static byte number(String wireName, PacketDirection direction) {
        return (byte) ProtocolIds.current().entries("game", direction).stream().map(ProtocolIds.Entry::wireName).toList().indexOf(wireName);
    }

    @Test
    void boundProtocolCodecWritesAndReadsPacketBytes() throws Exception {
        try (FurnaceTestServer server = start()) {
            @SuppressWarnings({"unchecked", "rawtypes"})
            StreamCodec<ByteBuf, Object> codec = (StreamCodec) ((net.minecraft.network.protocol.SimpleUnboundProtocol) GameProtocols.CLIENTBOUND_TEMPLATE).bind(RegistryFriendlyByteBuf.decorator(MinecraftServer.getServer().registryAccess())).codec();
            byte id = number("remove_entities", PacketDirection.CLIENTBOUND);
            ByteBuf out = Unpooled.buffer();
            codec.encode(out, new ClientboundRemoveEntitiesPacket(5, 300));
            assertArrayEquals(new byte[] {id, 2, 5, (byte) 0xAC, 2}, ByteBufUtil.getBytes(out));
            assertEquals(List.of(5, 300), List.copyOf(((ClientboundRemoveEntitiesPacket) codec.decode(out)).getEntityIds()));
            // 잘린 본문·패킷이 아닌 값은 지어내지 않고 던진다
            assertThrows(DecoderException.class, () -> codec.decode(Unpooled.wrappedBuffer(new byte[] {id})));
            assertThrows(RuntimeException.class, () -> codec.encode(Unpooled.buffer(), "x"));
        }
    }
}
