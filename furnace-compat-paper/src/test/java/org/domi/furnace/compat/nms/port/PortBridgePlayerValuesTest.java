package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.port.gen.ServerCommandsStatsPorts;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** ServerPlayer 값 읽기·쓰기 줄(경험치·리스폰·마지막 행동·IP) — 바닐라 몸통과 같은 값. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PortBridgePlayerValuesTest {
    FurnaceTestServer server;
    TestPlayer tp;
    ServerPlayer handle;
    org.domi.furnace.server.entity.Player sp;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Porter");
        server.tick(1);
        handle = ((CraftPlayer) Compat.player(tp.player())).getHandle();
        sp = ((org.domi.furnace.server.plugin.PlayerHandle) tp.player()).handle();
        // 플레이어가 region 에 편입될 때까지 틱을 돌린다(편입 전엔 위치 칸의 region 과 주인 region 이 달라 줄이 거절한다) — 시각이 아니라 조건으로 기다린다
        for (int i = 0; i < 400; i++) {
            try {
                onOwner(() -> ServerCommandsStatsPorts.ServerPlayer$allowsListing(handle));
                break;
            } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException e) {
                server.tick(1);
            }
        }
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T onOwner(Supplier<T> task) {
        var loc = tp.player().location();
        var at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
        return server.onRegion(at, task);
    }

    @Test
    void experienceLines() {
        onOwner(() -> { ServerCommandsStatsPorts.ServerPlayer$setExperienceLevels(handle, 5); return null; });
        assertEquals(5, (int) onOwner(() -> sp.vitals().xpLevel()));
        // 레벨 5 필요량 17 — 99 는 거부 없이 [0, 16/17] 로 잘린다
        onOwner(() -> { ServerCommandsStatsPorts.ServerPlayer$setExperiencePoints(handle, 99); return null; });
        assertEquals(16.0f / 17.0f, onOwner(() -> sp.vitals().xpProgress()), 1e-6f);
        onOwner(() -> { ServerCommandsStatsPorts.ServerPlayer$giveExperienceLevels(handle, 2); return null; });
        assertEquals(7, (int) onOwner(() -> sp.vitals().xpLevel()));
        int before = onOwner(() -> sp.vitals().xpTotal());
        onOwner(() -> { ServerCommandsStatsPorts.ServerPlayer$giveExperiencePoints(handle, 10); return null; });
        assertEquals(before + 10, (int) onOwner(() -> sp.vitals().xpTotal()));
    }

    @Test
    void respawnAndActionLines() {
        assertNull(onOwner(() -> org.domi.furnace.compat.nms.NmsPlayerState.respawnConfig(handle)), "리스폰 자리가 없으면 null");
        onOwner(() -> { sp.vitals().setRespawnPosition("minecraft:overworld", new int[] {1, 70, -3}, 90.0f, true); return null; });
        assertEquals(new net.minecraft.server.level.ServerPlayer.RespawnConfig(new net.minecraft.world.level.storage.LevelData.RespawnData(
                new net.minecraft.core.GlobalPos(net.minecraft.world.level.Level.OVERWORLD, new net.minecraft.core.BlockPos(1, 70, -3)), 90.0f, 0.0f), true), onOwner(() -> org.domi.furnace.compat.nms.NmsPlayerState.respawnConfig(handle)));
        long t0 = onOwner(() -> ServerCommandsStatsPorts.ServerPlayer$getLastActionTime(handle));
        onOwner(() -> { ServerCommandsStatsPorts.ServerPlayer$resetLastActionTime(handle); return null; });
        assertTrue(onOwner(() -> ServerCommandsStatsPorts.ServerPlayer$getLastActionTime(handle)) >= t0);
        onOwner(() -> { sp.setRaidOmenPosition(new org.domi.furnace.server.block.Pos(1, 2, 3)); return null; });
        onOwner(() -> { ServerCommandsStatsPorts.ServerPlayer$clearRaidOmenPosition(handle); return null; });
        assertNull(onOwner(() -> sp.raidOmenPosition()));
    }

    @Test
    void clientInformationRawValues() {
        // ClientInformation 원값(서버는 클램프 전 값을 그대로 둔다): 호환 줄과 서버 값이 같고, 색 기본은 켬
        assertEquals((int) onOwner(() -> sp.requestedViewDistance()), (int) onOwner(() -> ServerCommandsStatsPorts.ServerPlayer$requestedViewDistance(handle)));
        assertTrue(onOwner(() -> ServerCommandsStatsPorts.ServerPlayer$canChatInColor(handle)));
        assertEquals(onOwner(() -> sp.isTextFilteringEnabled()), onOwner(() -> ServerCommandsStatsPorts.ServerPlayer$isTextFilteringEnabled(handle)));
        onOwner(() -> { sp.clientInfoRaw(3, false, true, 2); return null; });
        assertEquals(3, (int) onOwner(() -> ServerCommandsStatsPorts.ServerPlayer$requestedViewDistance(handle)));
        assertEquals(false, onOwner(() -> ServerCommandsStatsPorts.ServerPlayer$canChatInColor(handle)));
        assertTrue(onOwner(() -> ServerCommandsStatsPorts.ServerPlayer$isTextFilteringEnabled(handle)));
    }
}
