// 1.20.1 /place jigsaw 는 안 올라온 청크도 읽어 가며 놓는다(올라온 청크를 따지는 것은 1.20.2 부터).
package org.domi.furnace.server.command.builtin;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.gen.NoiseWorldSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlaceJigsawUnloadedTest {

    @TempDir Path tmp;

    @Test
    void jigsawLoadsUnloadedChunks() throws Exception {
        var sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        try {
            ServerCore core = TestServers.core(tmp, sched, reg -> NoiseWorldSource.overworld(0L, reg, RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
            var console = new CopyOnWriteArrayList<String>();
            core.addConsoleListener(t -> console.add(t.getString()));
            assertFalse(core.world().isChunkLoaded(62, 62));
            core.commands().performPrefixedCommandAsync(CommandSource.console(core),
                    "place jigsaw minecraft:village/plains/town_centers minecraft:bottom 1 1000 100 1000").get(180, TimeUnit.SECONDS);
            assertEquals(List.of("Generated jigsaw at 1000, 100, 1000"), List.copyOf(console));
            var solid = new CompletableFuture<Integer>();
            core.world().runAt(1000.5, 1000.5, region -> {
                int n = 0;
                for (int x = 984; x < 1016; x++) for (int z = 984; z < 1016; z++) for (int y = 100; y < 110; y++)
                    if (region.level().getBlockState(new Pos(x, y, z)) != 0) n++;
                solid.complete(n);
            });
            assertTrue(solid.get(30, TimeUnit.SECONDS) > 0);
        } finally {
            sched.close();
        }
    }
}
