package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.api.entity.GameMode;
import org.domi.furnace.api.entity.ProfileProperty;
import org.domi.furnace.api.packet.clientbound.ClientboundPlayerInfoUpdatePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundPlayerInfoUpdatePacket.Action;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 탭 목록 패킷의 Paper 선 위 메서드 — 서버 코덱이 있어야 해서 서버를 띄운다. */
class PlayerInfoWireTest {

    static FurnaceTestServer server;

    @BeforeAll
    static void start() { server = FurnaceTestServer.builder().failFast(false).start(); }

    @AfterAll
    static void stop() { server.close(); }

    /** Paper 비공개 {@code write}·생성자(동작별 함수)는 서버 코덱과 같은 바이트를 낸다 — 동작 조합 64개 전부, 두 방향. */
    @Test
    void privateWireMethodsMatchTheServerCodecForEveryActionSet() throws Exception {
        var type = net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.class;
        var write = type.getDeclaredMethod("write", net.minecraft.network.RegistryFriendlyByteBuf.class);
        var read = type.getDeclaredConstructor(net.minecraft.network.RegistryFriendlyByteBuf.class);
        write.setAccessible(true);
        read.setAccessible(true);
        var session = new ClientboundPlayerInfoUpdatePacket.ChatSession(UUID.randomUUID(), Instant.now().plusSeconds(86_400), rsaKey(), new byte[] {1, 2});
        var props = List.of(new ProfileProperty("textures", "dmFsdWU=", "c2ln"), new ProfileProperty("extra", "x", null));
        var shim = (net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket) PacketDelivery.fromFurnace(new ClientboundPlayerInfoUpdatePacket(
                EnumSet.allOf(Action.class), List.of(
                        new ClientboundPlayerInfoUpdatePacket.Entry(UUID.randomUUID(), "Steve", props, GameMode.CREATIVE, true, 42, Text.text("tab"), session),
                        new ClientboundPlayerInfoUpdatePacket.Entry(UUID.randomUUID(), "Alex", List.of(), GameMode.ADVENTURE, false, 300, null, null))));
        var all = net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action.values();
        for (int bits = 0; bits < 1 << all.length; bits++) {
            var actions = EnumSet.noneOf(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action.class);
            for (var a : all) if ((bits & 1 << a.ordinal()) != 0) actions.add(a);
            var packet = net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.of(actions, shim.entries());
            byte[] server = bytes(out -> net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.STREAM_CODEC.encode(out, packet));
            byte[] paper = bytes(out -> write.invoke(packet, out));
            assertArrayEquals(server, paper, "write " + actions);
            var back = read.newInstance(new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.wrappedBuffer(server),
                    net.minecraft.core.RegistryAccess.SERVER));
            assertEquals(actions, back.actions());
            assertArrayEquals(server, bytes(out -> write.invoke(back, out)), "read " + actions);
        }
    }

    private interface Writing {
        void to(net.minecraft.network.RegistryFriendlyByteBuf out) throws Exception;
    }

    private static byte[] bytes(Writing writing) throws Exception {
        var out = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), net.minecraft.core.RegistryAccess.SERVER);
        writing.to(out);
        return io.netty.buffer.ByteBufUtil.getBytes(out);
    }

    private static byte[] rsaKey() throws Exception {
        var g = java.security.KeyPairGenerator.getInstance("RSA");
        g.initialize(1024);
        return g.generateKeyPair().getPublic().getEncoded();
    }
}
