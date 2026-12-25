package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import org.bukkit.Bukkit;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** 서버→클라이언트 패킷의 {@code new XxxPacket(FriendlyByteBuf)} (플러그인이 리플렉션으로 부른다)가 와이어 본문을 읽어 필드를 채우는지. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PacketBodyConstructorTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void setPassengersFromBuffer() throws Exception {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeVarInt(42);
        buf.writeVarIntArray(new int[] {7, 300});
        var c = ClientboundSetPassengersPacket.class.getDeclaredConstructor(FriendlyByteBuf.class);
        c.setAccessible(true);
        ClientboundSetPassengersPacket p = c.newInstance(buf);
        assertEquals(42, p.getVehicle());
        assertArrayEquals(new int[] {7, 300}, p.getPassengers());
        assertEquals(0, buf.readableBytes());
    }

    @Test
    void shortBodyIsRejected() throws Exception {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeVarInt(42);   // 탑승자 목록이 없다
        var c = ClientboundSetPassengersPacket.class.getDeclaredConstructor(FriendlyByteBuf.class);
        c.setAccessible(true);
        assertThrows(java.lang.reflect.InvocationTargetException.class, () -> c.newInstance(buf));
    }

    @Test
    void teleportEntityFromBuffer() throws Exception {   // 홀로그램 플러그인이 순간이동 패킷을 이렇게 만든다(손 타입 패킷)
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeVarInt(42);
        buf.writeDouble(1.5);
        buf.writeDouble(-60.25);
        buf.writeDouble(3.0);
        buf.writeDouble(0.25);   // 1.21.2: 속도와 float 각도, 상대 축(int 비트)이 더해졌다
        buf.writeDouble(0.0);
        buf.writeDouble(-0.5);
        buf.writeFloat(90.0F);
        buf.writeFloat(-45.0F);
        buf.writeInt(0b101);
        buf.writeBoolean(true);
        var c = net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket.class.getDeclaredConstructor(FriendlyByteBuf.class);
        c.setAccessible(true);
        var p = c.newInstance(buf);
        assertEquals(42, p.id());
        assertEquals(1.5, p.change().position().x);
        assertEquals(-60.25, p.change().position().y);
        assertEquals(-0.5, p.change().deltaMovement().z);
        assertEquals(90.0F, p.change().yRot());
        assertEquals(-45.0F, p.change().xRot());
        assertEquals(java.util.Set.of(net.minecraft.world.entity.Relative.X, net.minecraft.world.entity.Relative.Z), p.relatives());
        assertEquals(true, p.onGround());
        assertEquals(0, buf.readableBytes());
    }
}
