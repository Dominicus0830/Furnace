package org.domi.furnace.compat.shimgen.o3;

import io.netty.buffer.*;
import java.util.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketType;
import org.domi.furnace.api.internal.*;
import org.domi.furnace.api.packet.*;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.*;
import org.domi.furnace.test.FurnaceTestServer;

public final class PacketCodecProbe {
    static FurnaceTestServer server;
    static final Map<Integer, Class<?>> CB = new HashMap<>(), SB = new HashMap<>();
    public static void init() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        org.bukkit.Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        server.tick(1);
        for (var d : org.domi.furnace.api.packet.schema.PacketSchema.current().packets()) {
            if (!Set.of("game","common","cookie","ping").contains(d.state())) continue;
            var ids = d.direction() == PacketDirection.CLIENTBOUND ? net.minecraft.network.protocol.game.GameProtocols.CLIENTBOUND_TEMPLATE : net.minecraft.network.protocol.game.GameProtocols.SERVERBOUND_TEMPLATE;
            ids.listPackets((t, id) -> { if (t.id().getPath().equals(d.wireName())) try { (d.direction() == PacketDirection.CLIENTBOUND ? CB : SB).put(id, Class.forName(d.binaryName())); } catch (Exception e) { throw new RuntimeException(e); } });
        }
    }
    public static void close() { if (server != null) server.close(); server = null; }

    static RegistryFriendlyByteBuf buf(byte[] b) { ByteBuf x = Unpooled.buffer(); x.writeBytes(b); return new RegistryFriendlyByteBuf(x, net.minecraft.server.MinecraftServer.getServer().registryAccess()); }

    interface F { Object go() throws Throwable; }
    static Object t(F f) { try { return f.go(); } catch (Throwable e) { Throwable c = e; while (c.getCause() != null) c = c.getCause(); return "!" + c.getClass().getSimpleName() + ": " + c.getMessage(); } }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static Object vDec(boolean cb, int id, byte[] body) {
        return t(() -> { StreamCodec c = (StreamCodec) (cb ? CB : SB).get(id).getField("STREAM_CODEC").get(null); var b = buf(body); Object p = c.decode(b); if (b.isReadable()) throw new IllegalStateException("left " + b.readableBytes()); return p; });
    }
    @SuppressWarnings({"unchecked", "rawtypes"})
    static Object vEnc(boolean cb, int id, Object p) {
        if (p instanceof String) return p;
        return t(() -> { StreamCodec c = (StreamCodec) (cb ? CB : SB).get(id).getField("STREAM_CODEC").get(null); var b = buf(new byte[0]); c.encode(b, p); return ByteBufUtil.getBytes(b); });
    }
    static Object bDec(boolean cb, int id, byte[] body) {
        return t(() -> { var f = Internals.get().packetCodec().decode(cb ? PacketDirection.CLIENTBOUND : PacketDirection.SERVERBOUND, id, body);
            return cb ? PacketDelivery.fromFurnace(f) : ServerboundBridge.fromFurnace((ServerboundPacket) f); });
    }
    static Object bEnc(boolean cb, int id, Object p) {
        if (p instanceof String) return p;
        return t(() -> { var f = cb ? PacketDelivery.convert((Packet<?>) p) : ServerboundBridge.toFurnace((Packet<?>) p); var e = Internals.get().packetCodec().encode(f); return e.id() == id ? e.body() : "!id " + e.id(); });
    }
    static String res(Object r, byte[] want) { return r instanceof byte[] b ? (Arrays.equals(b, want) ? "ok" : "DIFF " + ByteBufUtil.hexDump(want).substring(0, Math.min(60, want.length * 2)) + " -> " + ByteBufUtil.hexDump(b).substring(0, Math.min(60, b.length * 2))) : (String) r; }

    /** 네 길: 바닐라 몸통끼리, 다리끼리, 섞어서. */
    public static String[] routes(boolean cb, int id, byte[] body) {
        Object v = vDec(cb, id, body), b = bDec(cb, id, body);
        return new String[] {res(vEnc(cb, id, v), body), res(bEnc(cb, id, b), body), res(bEnc(cb, id, v), body), res(vEnc(cb, id, b), body)};
    }
}
