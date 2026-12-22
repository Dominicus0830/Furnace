package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 플러그인이 NMS 처리 메서드를 직접 부르면 클라이언트가 보낸 것처럼 서버가 처리하는가({@link NmsInbound}). */
class NmsInboundTest {

    @TempDir
    Path tmp;

    @Test
    void handlerMethodReachesServer() throws Exception {
        Path jar = JarCompiler.jar(tmp.resolve("in.jar"), "name: In\nversion: '1'\nmain: in.P\napi-version: '1.21'\n",
                Map.of("in.P", "package in; public final class P extends org.bukkit.plugin.java.JavaPlugin {}"), Set.of());
        try (var server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            TestPlayer tp = server.join("Inbound");
            server.tick(2);
            tp.sync();
            var player = Bukkit.getPlayer("Inbound");
            var connection = ((CraftPlayer) player).getHandle().connection;
            NmsInbound.receive(connection, new ServerboundSetCarriedItemPacket(5));
            server.tick(2);
            tp.sync();
            assertEquals(5, player.getInventory().getHeldItemSlot());
        }
    }

    /** 처리 메서드의 인자 종류를 서버 종류로 바꿀 수 있는가(못 바꾸는 것은 아래 목록뿐). */
    @Test
    void handlerPacketKinds() {
        java.util.Set<String> refused = new java.util.TreeSet<>();
        for (Class<?> c : new Class<?>[] {net.minecraft.server.network.ServerGamePacketListenerImpl.class,
                net.minecraft.server.network.ServerCommonPacketListenerImpl.class}) {
            for (var m : c.getDeclaredMethods()) {
                if (!m.getName().startsWith("handle") || m.getParameterCount() != 1 || java.lang.reflect.Modifier.isAbstract(m.getParameterTypes()[0].getModifiers())) continue;   // 이동은 하위 종류로 온다
                var type = ServerboundBridge.furnaceType(m.getParameterTypes()[0]);
                if (type == null || ServerboundBridge.refusal(type) != null) refused.add(m.getName());
            }
        }
        assertEquals(Set.of(), refused);
    }
}
