// 코드로 등록·고친 전리품 표: 데이터 팩 표 위에 겹치고, /reload 뒤에도 남고, 되돌리면 데이터 팩 표로 돌아간다.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.loot.LootContext;
import org.domi.furnace.api.world.Location;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LootTableEditsTest {

    private static final ChunkPos C00 = new ChunkPos(0, 0);

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private DataPackManager packs;
    private final TestPlugins.Gamma plugin = new TestPlugins.Gamma();

    private static String table(String item, int count) {
        return "{\"pools\":[{\"rolls\":1,\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"" + item
                + "\",\"functions\":[{\"function\":\"minecraft:set_count\",\"count\":" + count + "}]}]}]}";
    }

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        core.world().setRegistries(org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"),
                org.domi.furnace.server.world.ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        Path vanilla = tmp.resolve("vanilla");
        Files.createDirectories(vanilla.resolve("data/minecraft/loot_tables/chests"));
        Files.writeString(vanilla.resolve("data/minecraft/loot_tables/chests/a.json"), table("minecraft:stone", 2));
        packs = DataPackManager.start(vanilla, tmp, org.domi.furnace.server.world.storage.LevelData.create("world", 1L, true, false,
                org.domi.furnace.server.world.GameMode.SURVIVAL, false, org.domi.furnace.server.world.Difficulty.EASY, List.of("vanilla"), List.of()),
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"), true, List.of("vanilla"), List.of());
        core.dataPacks(packs);
        plugin.setEnabled(true);
        core.world().submitAtChunk(C00, r -> r.chunkAtBlocking(C00)).get(30, TimeUnit.SECONDS);
    }

    @AfterEach
    void tearDown() throws Exception {
        core.plugins().close();
        sched.close();
        packs.close();
        TestServers.drainIoPools();
    }

    private String roll(String table) throws Exception {
        return core.world().submitAtChunk(C00, r -> {
            var out = core.plugins().lootTables().roll(table, LootContext.at(new Location("minecraft:overworld", 8, -50, 8)), 1L);
            return out.stream().map(s -> s.type() + "x" + s.amount()).collect(java.util.stream.Collectors.joining(","));
        }).get(30, TimeUnit.SECONDS);
    }

    private void reload() throws Exception {
        packs.reload(packs.repository().selectedIds(), ForkJoinPool.commonPool()).get(30, TimeUnit.SECONDS);
    }

    @Test
    void registerModifyReloadAndUnregister() throws Exception {
        var api = core.plugins().lootTables();
        assertEquals("minecraft:stonex2", roll("chests/a"));

        api.modify(plugin, "chests/a", json -> json.replace("minecraft:stone", "minecraft:diamond"));
        assertEquals("minecraft:diamondx2", roll("chests/a"));
        api.register(plugin, "demo:new", table("minecraft:emerald", 3));
        assertTrue(api.exists("demo:new"));
        assertEquals("minecraft:emeraldx3", roll("demo:new"));

        reload();
        assertEquals("minecraft:diamondx2", roll("chests/a"), "/reload 뒤에도 남는다");
        assertEquals("minecraft:emeraldx3", roll("demo:new"));

        assertThrows(IllegalArgumentException.class, () -> api.modify(plugin, "chests/none", json -> json), "없는 표");
        assertThrows(IllegalArgumentException.class, () -> api.register(plugin, "chests/a", "{\"pools\":3}"), "표가 아닌 JSON");
        assertEquals("minecraft:diamondx2", roll("chests/a"), "실패한 등록은 아무것도 바꾸지 않는다");

        assertTrue(api.unregister(plugin, "demo:new"));
        assertFalse(api.exists("demo:new"));
        core.plugins().removeLootEdits(plugin);
        assertEquals("minecraft:stonex2", roll("chests/a"), "꺼지면 데이터 팩 표로");
        assertFalse(api.unregister(plugin, "chests/a"));
    }
}
