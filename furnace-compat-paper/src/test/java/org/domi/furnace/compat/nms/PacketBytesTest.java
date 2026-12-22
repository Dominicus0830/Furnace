package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.server.MinecraftServer;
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

    @Test
    void boundProtocolCodecWritesAndReadsPacketBytes() throws Exception {
        // 호환 계층은 버킷 플러그인이 있을 때만 켜진다 — 빈 플러그인 하나
        Path jar = JarCompiler.jar(tmp.resolve("bytes.jar"), "name: Bytes\nversion: '1'\nmain: b.P\napi-version: '1.21'\n",
                Map.of("b.P", "package b; public final class P extends org.bukkit.plugin.java.JavaPlugin {}"), Set.of());
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            @SuppressWarnings({"unchecked", "rawtypes"})
            StreamCodec<ByteBuf, Object> codec = (StreamCodec) ((ProtocolInfo.Unbound) GameProtocols.CLIENTBOUND_TEMPLATE).bind(RegistryFriendlyByteBuf.decorator(MinecraftServer.getServer().registryAccess())).codec();
            byte id = (byte) ProtocolIds.current().entries("game", PacketDirection.CLIENTBOUND).stream().map(ProtocolIds.Entry::wireName).toList().indexOf("remove_entities");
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
