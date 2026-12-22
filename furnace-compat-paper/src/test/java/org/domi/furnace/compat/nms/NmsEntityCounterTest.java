package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.atomic.AtomicInteger;
import org.bukkit.Bukkit;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** NMS Entity.ENTITY_COUNTER 는 서버의 번호 발급기다: 플러그인이 올려 받은 번호를 서버 엔티티가 다시 쓰지 않는다. */
class NmsEntityCounterTest {

    @Test
    void reflectedCounterSharesTheServerIdSpace() throws Exception {
        try (var server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            server.tick(3);
            NmsChunks.bridge();   // 플러그인의 첫 NMS 접근이 하듯 이 서버에 다리를 맺는다(시험 JVM 은 서버를 여러 번 띄운다)
            var field = net.minecraft.world.entity.Entity.class.getDeclaredField("ENTITY_COUNTER");
            field.setAccessible(true);
            var counter = (AtomicInteger) field.get(null);
            int fake = counter.incrementAndGet();
            var player = server.join("Dana");
            assertTrue(player.player().entityId() > fake, fake + " / " + player.player().entityId());
            assertTrue(counter.get() >= player.player().entityId());
        }
    }
}
