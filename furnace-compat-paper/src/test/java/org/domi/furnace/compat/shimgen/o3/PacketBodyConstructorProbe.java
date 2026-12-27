package org.domi.furnace.compat.shimgen.o3;

import io.netty.buffer.Unpooled;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;

/** 껍데기 로더 안에서 도는 몸통: {@code new XxxPacket(FriendlyByteBuf)} 가 와이어 본문을 읽어 필드를 채우고 {@code write} 가 그대로 되쓴다. */
public final class PacketBodyConstructorProbe {

    private PacketBodyConstructorProbe() {}

    public static List<String> run() throws Exception {
        List<String> bad = new ArrayList<>();
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeVarInt(42);
        buf.writeVarIntArray(new int[] {7, 300});
        ClientboundSetPassengersPacket s = make(ClientboundSetPassengersPacket.class, buf);
        if (s.getVehicle() != 42 || !Arrays.equals(new int[] {7, 300}, s.getPassengers())) bad.add("set_passengers " + s.getVehicle() + " " + Arrays.toString(s.getPassengers()));
        if (buf.isReadable()) bad.add("set_passengers left " + buf.readableBytes());
        FriendlyByteBuf again = new FriendlyByteBuf(Unpooled.buffer());
        s.write(again);
        if (again.readVarInt() != 42 || !Arrays.equals(new int[] {7, 300}, again.readVarIntArray()) || again.isReadable()) bad.add("set_passengers write");

        FriendlyByteBuf cut = new FriendlyByteBuf(Unpooled.buffer());
        cut.writeVarInt(42);   // 탑승자 목록이 없다
        try {
            make(ClientboundSetPassengersPacket.class, cut);
            bad.add("a short body was accepted");
        } catch (InvocationTargetException e) {
            if (!(e.getCause() instanceof IndexOutOfBoundsException)) bad.add("short body: " + e.getCause());
        }

        // 홀로그램 플러그인이 순간이동 패킷을 이렇게 만든다
        FriendlyByteBuf t = new FriendlyByteBuf(Unpooled.buffer());
        t.writeVarInt(42);
        t.writeDouble(1.5);
        t.writeDouble(-60.25);
        t.writeDouble(3.0);
        t.writeByte(64);
        t.writeByte(-32);
        t.writeBoolean(true);
        ClientboundTeleportEntityPacket p = make(ClientboundTeleportEntityPacket.class, t);
        if (p.getId() != 42 || p.getX() != 1.5 || p.getY() != -60.25 || p.getZ() != 3.0 || p.getyRot() != 64 || p.getxRot() != -32 || !p.isOnGround()) bad.add("teleport_entity values");
        if (t.isReadable()) bad.add("teleport_entity left " + t.readableBytes());
        return bad;
    }

    private static <T> T make(Class<T> type, FriendlyByteBuf buf) throws Exception {
        var c = type.getDeclaredConstructor(FriendlyByteBuf.class);
        c.setAccessible(true);
        return c.newInstance(buf);
    }
}
