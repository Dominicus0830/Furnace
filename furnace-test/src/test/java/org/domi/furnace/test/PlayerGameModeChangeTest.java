// 게임 모드 바꾸기(바닐라·Paper ServerPlayer.setGameMode): 까닭, 관전자가 되면 탈것에서 내림, 관전을 끝내면 자기 시점, 하드코어 죽음 뒤 관전자.
package org.domi.furnace.test;

import org.domi.furnace.server.net.protocol.PacketIds;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import org.domi.furnace.api.entity.GameMode;
import org.domi.furnace.api.event.player.PlayerGameModeChangeEvent;
import org.domi.furnace.server.entity.Entities;
import org.domi.furnace.server.entity.Mob;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.world.Region;
import org.domi.furnace.test.sample.CounterPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PlayerGameModeChangeTest {

    private FurnaceTestServer server;
    private TestPlayer tp;
    private final List<String> events = new CopyOnWriteArrayList<>();

    @BeforeEach
    void start() {
        server = FurnaceTestServer.builder().plugin(CounterPlugin.class).gameRule("doMobSpawning", "false").start();
        tp = server.join("Mode");
        server.tick(3);
        tp.sync();
        server.api().events().subscribe(server.plugin(CounterPlugin.class), PlayerGameModeChangeEvent.class, e -> events.add(e.newGameMode() + " " + e.cause()));
    }

    @AfterEach
    void stop() { server.close(); }

    private Player nms() { return server.internals().playerByName("Mode"); }

    private <T> T on(Function<Region, T> task) { return server.await(server.internals().world().submitAtChunk(nms().chunkPos(), task)); }

    private boolean yes(java.util.function.Predicate<Region> task) { return on(task::test); }

    private void until(String what, BooleanSupplier done) {
        for (int i = 0; i < 100 && !done.getAsBoolean(); i++) server.tick(1);
        assertTrue(done.getAsBoolean(), what);
    }

    private Mob pig() {
        Player p = nms();
        return on(r -> {
            Mob pig = (Mob) Entities.create(r.level(), "minecraft:pig");
            pig.setNoAi(true);
            pig.moveTo(p.x() + 1, p.y(), p.z(), 0, 0);
            r.level().addFreshEntity(pig);
            return pig;
        });
    }

    @Test
    void theCauseSaysWhoChangedIt() {
        assertTrue(tp.player().setGameMode(GameMode.CREATIVE));
        assertFalse(tp.player().setGameMode(GameMode.CREATIVE));   // 같은 모드: 이벤트 없음
        server.execute("gamemode adventure Mode");
        until("명령으로 바뀜", () -> tp.player().gameMode() == GameMode.ADVENTURE);
        assertEquals(List.of("CREATIVE PLUGIN", "ADVENTURE COMMAND"), events);
    }

    @Test
    void aSpectatorLeavesTheVehicleAndLeavingSpectatorEndsTheView() {
        Mob pig = pig();
        assertTrue(yes(r -> nms().startRiding(pig, true)));
        tp.player().setGameMode(GameMode.SPECTATOR);
        until("관전자는 탈것에서 내린다", () -> yes(r -> nms().vehicle() == null));
        on(r -> { r.setCamera(nms(), pig); return null; });
        until("돼지 시점", () -> yes(r -> nms().cameraOrSelf() == pig));
        tp.player().setGameMode(GameMode.SURVIVAL);
        until("자기 시점으로 돌아온다", () -> yes(r -> nms().cameraOrSelf() == nms()));
    }

    @Test
    void dyingInHardcoreMakesASpectator() {
        var world = tp.player().world();
        world.setHardcore(true);
        on(r -> { nms().vitals().hurt(DamageType.byKey("generic_kill"), Float.MAX_VALUE); return null; });
        tp.sendPacket(PacketIds.PLAY_SERVERBOUND_CLIENT_COMMAND, b -> b.writeByte(0));   // client_command: 되살아나기
        until("관전자로 되살아난다", () -> tp.player().gameMode() == GameMode.SPECTATOR);
        assertEquals(List.of("SPECTATOR HARDCORE_DEATH"), events);
        assertEquals("false", world.gameRule("spectatorsGenerateChunks"));
    }
}
