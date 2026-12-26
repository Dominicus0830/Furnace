// /ride(실제 region 의 소 둘, 오류 키).
package org.domi.furnace.server.command.builtin;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.channel.embedded.EmbeddedChannel;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.entity.Cow;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RideCommandTest {

    @TempDir Path tmp;
    FurnaceSchedulerImpl sched;
    ServerCore core;

    @BeforeEach
    void setUp() {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
    }

    @AfterEach
    void tearDown() { sched.close(); }

    private static String key(CommandSyntaxException e) { return e.getRawMessage().translationKey(); }

    @Test
    void rideMountAndDismountOnRegion() throws Exception {
        Cow[] cows = new Cow[2];
        var done = new CountDownLatch(1);
        core.world().runAt(0.5, 0.5, region -> {
            var lvl = region.level();
            for (int i = 0; i < 2; i++) {
                cows[i] = new Cow(lvl, lvl.nextEntityId());
                cows[i].moveTo(0.5 + i, -60, 0.5, 0, 0);
                lvl.addFreshEntity(cows[i]);
            }
            cows[0].addTag("rider");
            cows[1].addTag("vehicle");
            done.countDown();
        });
        assertTrue(done.await(10, TimeUnit.SECONDS));
        var d = core.commands().getDispatcher();
        var console = CommandSource.console(core);
        core.commands().performPrefixedCommandAsync(console, "ride @e[tag=rider,limit=1] mount @e[tag=vehicle,limit=1]").join();
        TeleportCommandTest.awaitTrue(() -> cows[0].vehicle() == cows[1]);
        assertTrue(cows[1].hasPassenger(cows[0]));
        // 이미 탔다
        assertEquals("commands.ride.already_riding",
                key(assertThrows(CommandSyntaxException.class, () -> RideCommand.mount(console, cows[0], cows[1]))));
        // 자기 자신 / 자기 위에 탄 것에 다시 타기는 순환
        assertEquals("commands.ride.mount.failure.loop",
                key(assertThrows(CommandSyntaxException.class, () -> RideCommand.mount(console, cows[1], cows[1]))));
        assertEquals("commands.ride.mount.failure.loop",
                key(assertThrows(CommandSyntaxException.class, () -> RideCommand.mount(console, cows[1], cows[0]))));
        // 플레이어는 탈것이 될 수 없다
        var p = new Player(11, UUID.randomUUID(), "Steve", new ConcurrentEmbeddedChannel());
        assertEquals("commands.ride.mount.failure.cant_ride_players",
                key(assertThrows(CommandSyntaxException.class, () -> RideCommand.mount(console, cows[1], p))));
        core.commands().performPrefixedCommandAsync(console, "ride @e[tag=rider,limit=1] dismount").join();
        TeleportCommandTest.awaitTrue(() -> cows[0].vehicle() == null);
        assertFalse(cows[1].isVehicle());
        assertEquals("commands.ride.not_riding",
                key(assertThrows(CommandSyntaxException.class, () -> RideCommand.dismount(console, cows[0]))));
    }

}
