package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 실제 스펀지를 놓아 SpongeAbsorbEvent 가 불리고 취소·그대로가 월드에 반영되는가. */
class SpongeAbsorbEventTest {

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() { RecorderPlugin.reset(); }

    @Test
    void cancelKeepsWaterAndDrySpongeThenAllowAbsorbs() throws Exception {
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            var tp = server.join("Dana");
            server.tick(2);
            var at = tp.player().location();
            var sponge = new BlockPos((int) Math.floor(at.x()) + 3, (int) Math.floor(at.y()) + 3, (int) Math.floor(at.z()));
            var water = new BlockPos(sponge.x() + 1, sponge.y(), sponge.z());
            var world = server.overworld();
            server.await(world.editBlocks(ed -> ed.set(water, BlockData.of("minecraft:water"))));
            List<Integer> sizes = new CopyOnWriteArrayList<>();
            var cancel = new java.util.concurrent.atomic.AtomicBoolean(true);
            RecorderPlugin.ACTIONS.put("SpongeAbsorbEvent", e -> {
                var s = (org.bukkit.event.block.SpongeAbsorbEvent) e;
                sizes.add(s.getBlocks().size());
                s.setCancelled(cancel.get());
            });
            var bukkit = org.bukkit.Bukkit.getWorlds().get(0).getBlockAt(sponge.x(), sponge.y(), sponge.z());
            var side = org.bukkit.Bukkit.getWorlds().get(0).getBlockAt(water.x(), water.y(), water.z());
            server.await(world.editBlocks(ed -> ed.set(sponge, BlockData.of("minecraft:sponge"))));
            server.tick(2);
            assertEquals(List.of(1), sizes.subList(0, Math.min(1, sizes.size())), "이벤트가 불린다");
            assertEquals(org.bukkit.Material.SPONGE, bukkit.getType());
            assertEquals(org.bukkit.Material.WATER, side.getType());

            cancel.set(false);
            server.await(world.editBlocks(ed -> ed.set(sponge, BlockData.of("minecraft:air"))));
            server.await(world.editBlocks(ed -> ed.set(sponge, BlockData.of("minecraft:sponge"))));
            server.tick(2);
            assertEquals(org.bukkit.Material.WET_SPONGE, bukkit.getType());
            assertEquals(org.bukkit.Material.AIR, side.getType());
        }
    }
}
