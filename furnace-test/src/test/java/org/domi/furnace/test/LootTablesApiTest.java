// 공개 API LootTables: 표 있음, 같은 씨앗 같은 결과, 상자 채우기(길이 유지·LootGenerateEvent·취소면 그대로).
package org.domi.furnace.test;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.domi.furnace.api.event.world.LootGenerateEvent;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.loot.LootContext;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.Location;
import org.domi.furnace.test.sample.CounterPlugin;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.world.storage.LevelData;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

class LootTablesApiTest {

    private static final Path VANILLA = Path.of("../tools/vanilla-data/server-" + GameVersion.MINECRAFT);
    private static final String DUNGEON = "minecraft:chests/simple_dungeon";

    @Test
    void rollAndFillFollowTheDataPackTable() {
        Assumptions.assumeTrue(Files.isDirectory(VANILLA.resolve("data/minecraft/loot_tables")), "로컬 바닐라 데이터 없음");
        try (var server = FurnaceTestServer.builder().plugin(CounterPlugin.class).start();
             var packs = DataPackManager.start(VANILLA, server.directory(), LevelData.create("world", 1L, true, false, GameMode.SURVIVAL, false,
                     Difficulty.EASY, List.of("vanilla"), List.of()), RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"), true,
                     List.of("vanilla"), List.of())) {
            server.internals().dataPacks(packs);
            var tables = server.api().lootTables();
            assertTrue(tables.exists(DUNGEON));
            assertTrue(tables.exists("chests/simple_dungeon"), "이름공간이 없으면 minecraft");
            assertFalse(tables.exists("minecraft:chests/nope"));

            BlockPos at = new BlockPos(0, 64, 0);
            server.loadChunk(0, 0);
            var ctx = LootContext.at(new Location("minecraft:overworld", 0.5, 64, 0.5, 0, 0));
            List<ItemStack> a = server.onRegion(at, () -> tables.roll(DUNGEON, ctx, 42L));
            List<ItemStack> b = server.onRegion(at, () -> tables.roll(DUNGEON, ctx, 42L));
            assertFalse(a.isEmpty(), "던전 상자 표는 늘 무언가 나온다");
            assertEquals(a, b, "같은 씨앗이면 같은 결과");
            assertEquals(List.of(), server.onRegion(at, () -> tables.roll("minecraft:chests/nope", ctx, 1L)));

            AtomicReference<LootGenerateEvent> seen = new AtomicReference<>();
            AtomicBoolean cancel = new AtomicBoolean();
            server.api().events().subscribe(server.plugin(CounterPlugin.class), LootGenerateEvent.class, e -> {
                seen.set(e);
                if (cancel.get()) e.setCancelled(true);
            });
            List<ItemStack> empty = new ArrayList<>(Collections.nCopies(27, ItemStack.EMPTY));
            List<ItemStack> filled = server.onRegion(at, () -> tables.fill(DUNGEON, ctx, 42L, empty));
            assertEquals(27, filled.size());
            assertTrue(filled.stream().anyMatch(s -> !s.isEmpty()), "채워졌다");
            assertNotNull(seen.get());
            assertEquals(DUNGEON, seen.get().lootTable());

            cancel.set(true);
            assertEquals(empty, server.onRegion(at, () -> tables.fill(DUNGEON, ctx, 42L, empty)), "취소하면 그대로");
        }
    }
}
