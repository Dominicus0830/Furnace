package org.domi.furnace.test;

import org.domi.furnace.api.entity.attribute.Attribute;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerAttributeOwnerTest {

    /** 다른 스레드가 맡긴 작업이 밀려 있어도 주인 스레드의 속성 접근은 그 자리에서 끝난다(바닐라처럼). */
    @Test
    void ownerThreadEditRunsInPlaceWhileAnotherTaskIsQueued() {
        try (FurnaceTestServer server = FurnaceTestServer.builder().gameRule("doMobSpawning", "false").start()) {
            TestPlayer tp = server.join("Dana");
            server.awaitPlayersTicking();
            var nms = server.internals().playerByName(tp.name());
            boolean done = server.await(server.internals().world().submitAtChunk(nms.chunkPos(), r -> {
                var speed = tp.player().attribute(Attribute.MOVEMENT_SPEED).orElseThrow();
                CompletableFuture.runAsync(() -> speed.edit(a -> null)).join();   // 주인 밖에서 부른 것은 대기열로 간다
                return speed.edit(a -> a.value()).isDone();
            }));
            assertTrue(done);
        }
    }
}
