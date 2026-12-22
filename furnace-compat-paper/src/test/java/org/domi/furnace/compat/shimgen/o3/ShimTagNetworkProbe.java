package org.domi.furnace.compat.shimgen.o3;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.NmsTagNetwork;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 네트워크 태그 묶음(2026-12-22) — shim 쪽. {@link TagNetworkShellTest} 가 따로 된 로더에 올려 부른다. 레지스트리마다 묶음의 바닐라
 * {@code NetworkPayload.write} 출력이 서버 태그 표를 태그 패킷 형식(VarInt 개수, 이름, VarInt 번호 목록)으로 쓴 것과 같은지, 태그 없는 레지스트리는
 * 빠지는지 본다.
 */
public final class ShimTagNetworkProbe {
    private ShimTagNetworkProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    static void varInt(ByteBuf b, int v) {
        while ((v & ~0x7F) != 0) { b.writeByte((v & 0x7F) | 0x80); v >>>= 7; }
        b.writeByte(v);
    }

    static String expected(Map<String, int[]> tags) {
        ByteBuf b = Unpooled.buffer();
        varInt(b, tags.size());
        for (var e : tags.entrySet()) {
            byte[] name = e.getKey().getBytes(StandardCharsets.UTF_8);
            varInt(b, name.length);
            b.writeBytes(name);
            varInt(b, e.getValue().length);
            for (int id : e.getValue()) varInt(b, id);
        }
        return ByteBufUtil.hexDump(b);
    }

    public static List<String> run() {
        List<String> out = new ArrayList<>();
        FurnaceTestServer server = null;
        try {
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
            Map<String, Map<String, int[]>> sent = Furnace.server().gameRegistries().networkTags();
            Map<ResourceKey<?>, Object> payloads = NmsTagNetwork.serializeTagsToNetwork(null);
            long withTags = sent.values().stream().filter(m -> !m.isEmpty()).count();
            check(out, "registry count", withTags, (long) payloads.size());
            check(out, "has block tags", true, sent.containsKey("minecraft:block") && !sent.get("minecraft:block").isEmpty());
            for (var e : sent.entrySet()) {
                if (e.getValue().isEmpty()) continue;
                Object p = payloads.get(ResourceKey.createRegistryKey(net.minecraft.resources.ResourceLocation.parse(e.getKey())));
                if (p == null) { out.add("missing payload for " + e.getKey()); continue; }
                int size = (int) MethodHandles.publicLookup().findVirtual(p.getClass(), "size", MethodType.methodType(int.class)).invoke(p);
                check(out, e.getKey() + " size", e.getValue().size(), size);
                FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
                MethodHandles.publicLookup().findVirtual(p.getClass(), "write", MethodType.methodType(void.class, FriendlyByteBuf.class)).invoke(p, buf);
                check(out, e.getKey() + " bytes", expected(e.getValue()), ByteBufUtil.hexDump(buf));
            }
        } catch (Throwable t) {
            var sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            out.add("threw: " + sw);
        } finally {
            if (server != null) server.close();
        }
        return out;
    }
}
