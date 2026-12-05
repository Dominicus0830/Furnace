package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.api.concurrent.ThreadOwnershipException;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.port.gen.EntityCorePorts;
import org.domi.furnace.compat.nms.port.gen.ServerCommandsStatsPorts;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 플레이어 받는 쪽(kind=player): 스텁이 플레이어 주인 region 에서 서버 플레이어를 받아 서버를 직접 부른 값과 같은가, 주인이 아닌 스레드는 넘겨 기다리는가,
 * 메뉴 잠금을 쥔 채 기다리지 않는가(설계 6.1 R1).
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PortBridgePlayerTest {

    FurnaceTestServer server;
    TestPlayer tp;
    ServerPlayer handle;
    org.domi.furnace.server.entity.Player sp;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Porter");
        server.tick(3);
        handle = ((CraftPlayer) Compat.player(tp.player())).getHandle();
        sp = ((org.domi.furnace.server.plugin.PlayerHandle) tp.player()).handle();
    }

    @AfterAll
    void stop() { server.close(); }

    /** 플레이어가 선 칸의 주인 region 에서(플레이어 주인 스레드). */
    <T> T onOwner(Supplier<T> task) {
        var loc = tp.player().location();
        var at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
        return server.onRegion(at, task);
    }

    @Test
    void ownerThreadCallsMatchTheServer() {
        onOwner(() -> { ServerCommandsStatsPorts.ServerPlayer$setRaidOmenPosition(handle, new BlockPos(5, 64, -7)); return null; });
        BlockPos got = onOwner(() -> ServerCommandsStatsPorts.ServerPlayer$getRaidOmenPosition(handle));
        assertEquals(new BlockPos(5, 64, -7), got);
        assertEquals(new org.domi.furnace.server.block.Pos(5, 64, -7), onOwner(() -> sp.raidOmenPosition()));
        onOwner(() -> { sp.setRaidOmenPosition(null); return null; });
        assertNull(onOwner(() -> ServerCommandsStatsPorts.ServerPlayer$getRaidOmenPosition(handle)), "no raid omen position is null like vanilla");
        boolean listing = onOwner(() -> ServerCommandsStatsPorts.ServerPlayer$allowsListing(handle));
        assertEquals(sp.allowsListing(), listing);
    }

    @Test
    void displayNameIsTheServersDecoratedName() {
        // 글 반환(K4): 바닐라 Player.getDisplayName(팀 꾸밈 + /tell 클릭 + show_entity 호버 + 삽입) = 서버 displayName
        net.minecraft.network.chat.Component c = onOwner(() -> EntityCorePorts.Player$getDisplayName(handle));
        assertEquals(onOwner(() -> sp.displayName()), net.minecraft.network.chat.Component.furnace(c));
    }

    @Test
    void otherThreadWaitsForThePlayersOwner() {
        CompletableFuture<Boolean> f = CompletableFuture.supplyAsync(() -> ServerCommandsStatsPorts.ServerPlayer$allowsListing(handle));
        for (int i = 0; i < 40 && !f.isDone(); i++) server.tick(1);
        assertEquals(sp.allowsListing(), f.join());
    }

    @Test
    void doesNotWaitWhileHoldingAMenuLock() {
        // 메뉴 잠금을 쥔 비틱 스레드(클릭 처리 꼴)가 주인 region 을 기다리면 그 region 이 같은 잠금을 기다릴 수 있다 — 기다리지 않고 거절
        Throwable t = CompletableFuture.supplyAsync(() -> {
            try (var held = sp.menuLock().hold()) {
                return assertThrows(ThreadOwnershipException.class, () -> ServerCommandsStatsPorts.ServerPlayer$allowsListing(handle));
            }
        }).join();
        assertTrue(t.getMessage().contains("menu lock"), t.getMessage());
    }
}
