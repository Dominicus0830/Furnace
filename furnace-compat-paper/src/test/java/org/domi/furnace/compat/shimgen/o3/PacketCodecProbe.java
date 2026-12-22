package org.domi.furnace.compat.shimgen.o3;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.server.MinecraftServer;
import org.domi.furnace.api.packet.schema.PacketSchema;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/** {@link PacketCodecShellTest} 의 shim 쪽: 플러그인이 쓰는 바로 그 코덱({@code GameProtocols…bind(…).codec()})으로 읽고 다시 쓴다. 전체 껍데기 로더에서 돈다. */
public final class PacketCodecProbe {

    private PacketCodecProbe() {}

    private static FurnaceTestServer server;
    private static StreamCodec<ByteBuf, Object> clientbound, serverbound;

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void init() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        org.bukkit.Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        server.tick(1);
        var buffers = RegistryFriendlyByteBuf.decorator(MinecraftServer.getServer().registryAccess());
        clientbound = (StreamCodec) GameProtocols.CLIENTBOUND_TEMPLATE.bind((java.util.function.Function) buffers).codec();
        serverbound = (StreamCodec) GameProtocols.SERVERBOUND_TEMPLATE.bind((java.util.function.Function) buffers).codec();
    }

    public static void close() {
        if (server != null) server.close();
        server = null;
    }

    /** 읽어서 다시 쓴 바이트. 실패하면 가장 안쪽 까닭 글. */
    public static Object rewrite(boolean cb, byte[] frame) {
        StreamCodec<ByteBuf, Object> c = cb ? clientbound : serverbound;
        try {
            ByteBuf in = Unpooled.wrappedBuffer(frame), out = Unpooled.buffer();
            Object packet = c.decode(in);
            if (in.isReadable()) return "left " + in.readableBytes() + " bytes unread";
            c.encode(out, packet);
            return ByteBufUtil.getBytes(out);
        } catch (Throwable t) {
            Throwable root = t;
            while (root.getCause() != null) root = root.getCause();
            StackTraceElement at = root.getStackTrace().length == 0 ? null : root.getStackTrace()[0];
            return root.getClass().getSimpleName() + ": " + root.getMessage() + " @" + at;
        }
    }

    /** 이 조각을 읽고 남기는 바이트 수(못 읽으면 -1). 본문 뒤에 군더더기가 붙은 패킷을 가려낼 수 있나 본다. */
    public static int left(boolean cb, byte[] frame) {
        try {
            ByteBuf in = Unpooled.wrappedBuffer(frame);
            (cb ? clientbound : serverbound).decode(in);
            return in.readableBytes();
        } catch (Throwable t) {
            return -1;
        }
    }

    /** 게임 단계 패킷 클래스 → STREAM_CODEC 상태("ok"·"null"·"missing"). 플러그인은 이 상수를 직접 쓰기도 한다. */
    public static Map<String, String> declaredCodecs() throws ClassNotFoundException, IllegalAccessException {
        Map<String, String> out = new TreeMap<>();
        for (var d : PacketSchema.current().packets()) {
            if (!java.util.Set.of("game", "common", "cookie", "ping").contains(d.state())) continue;
            String state;
            try {
                state = Class.forName(d.binaryName()).getField("STREAM_CODEC").get(null) == null ? "null" : "ok";
            } catch (NoSuchFieldException e) {
                state = "missing";
            }
            out.put(d.binaryName().substring(d.binaryName().lastIndexOf('.') + 1), state);
        }
        return out;
    }
}
