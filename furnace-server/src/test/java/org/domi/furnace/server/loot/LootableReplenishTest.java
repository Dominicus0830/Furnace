// Paper "replenishable lootables"(LootTable-API-and-replenishable-lootables.patch): 다시 채우기 기록·판정·저장, 설정 키, 서버 풀기 길.
package org.domi.furnace.server.loot;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.Properties;
import java.util.UUID;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.BarrelBlockEntity;
import org.domi.furnace.server.block.entity.BlockEntities;
import org.domi.furnace.server.block.entity.DecoratedPotBlockEntity;
import org.domi.furnace.server.config.LootableSettings;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.AbstractMinecart;
import org.domi.furnace.server.entity.ContainerEntity;
import org.domi.furnace.server.entity.Entities;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChestBlockEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LootableReplenishTest {

    @TempDir Path tmp;

    @BeforeAll
    static void install() { ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"))); }

    @AfterEach
    void reset() { LootableSettings.install(LootableSettings.DEFAULT); }

    static LootableSettings replenish(boolean restrict, int maxRefills) {
        var d = LootableSettings.DEFAULT;
        return new LootableSettings(true, restrict, d.restrictPlayerRelootSeconds(), true, maxRefills, d.refreshMinSeconds(), d.refreshMaxSeconds(), true);
    }

    // ------------------------------------------------------------------ 설정

    @Test
    void settingsDefaultsAndDurationsMatchPaper() {
        var d = LootableSettings.DEFAULT;
        assertFalse(d.autoReplenish());
        assertTrue(d.restrictPlayerReloot());
        assertEquals(LootableSettings.DISABLED, d.restrictPlayerRelootSeconds());
        assertTrue(d.resetSeedOnFill());
        assertEquals(-1, d.maxRefills());
        assertEquals(12 * 3600, d.refreshMinSeconds());
        assertEquals(2 * 86400, d.refreshMaxSeconds());
        assertTrue(d.retainUnlootedShulkerBoxLootTableOnNonPlayerBreak());
        // Paper Duration.getSeconds: 마지막 글자가 단위, 그 밖은 초, 소수는 int 로 자름
        assertEquals(5400, LootableSettings.durationSeconds("1.5h"));
        assertEquals(30, LootableSettings.durationSeconds("30"));
        assertEquals(130, LootableSettings.durationSeconds("1 m 30"));   // 빈칸 지움 → "1m30": 마지막 글자 0 = 초, 숫자만 남겨 130
    }

    @Test
    void settingsParseFromProperties() {
        Properties p = new Properties();
        p.setProperty(LootableSettings.AUTO_REPLENISH, "true");
        p.setProperty(LootableSettings.RESTRICT_RELOOT_TIME, "6h");
        p.setProperty(LootableSettings.MAX_REFILLS, "3");
        p.setProperty(LootableSettings.REFRESH_MIN, "1m");
        p.setProperty(LootableSettings.REFRESH_MAX, "2m");
        var s = LootableSettings.fromProperties(p, null);
        assertTrue(s.autoReplenish());
        assertEquals(6 * 3600, s.restrictPlayerRelootSeconds());
        assertEquals(3, s.maxRefills());
        assertEquals(60, s.refreshMinSeconds());
        assertEquals(120, s.refreshMaxSeconds());
        p.setProperty(LootableSettings.RESTRICT_RELOOT_TIME, "Disabled");
        assertEquals(LootableSettings.DISABLED, LootableSettings.fromProperties(p, null).restrictPlayerRelootSeconds());
        p.setProperty(LootableSettings.REFRESH_MAX, "30s");
        assertThrows(IllegalArgumentException.class, () -> LootableSettings.fromProperties(p, null));
    }

    // ------------------------------------------------------------------ 판정

    @Test
    void firstFillAlwaysAndVanillaModeClearsTable() {
        var data = new LootableData();
        var cfg = LootableSettings.DEFAULT;
        assertFalse(data.shouldReplenish(false, cfg, null, LootableData.ReplenishGate.NONE), "표가 없으면 채우지 않는다");
        assertTrue(data.shouldReplenish(true, cfg, null, LootableData.ReplenishGate.NONE), "처음은 늘 채운다");
        boolean[] reset = {false};
        assertTrue(data.shouldClearLootTable(cfg, UUID.randomUUID(), () -> reset[0] = true), "다시 채우기가 꺼져 있으면 표를 지운다");
        assertNotEquals(-1, data.lastFill());
        assertEquals(-1, data.nextRefill());
        assertEquals(0, data.numRefills());
        assertFalse(reset[0]);
        assertTrue(data.shouldReplenish(true, cfg, null, LootableData.ReplenishGate.NONE), "꺼져 있으면 표가 남은 한 늘 채운다(바닐라)");
    }

    @Test
    void refillSchedulesWithinRangeAndRecordsOpener() {
        var data = new LootableData();
        var cfg = replenish(true, -1);
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        boolean[] reset = {false};
        assertFalse(data.shouldClearLootTable(cfg, a, () -> reset[0] = true), "켜져 있으면 표를 남긴다");
        assertTrue(reset[0], "reset-seed-on-fill");
        assertEquals(1, data.numRefills());
        long gap = data.nextRefill() - data.lastFill();
        assertTrue(gap >= cfg.refreshMinSeconds() * 1000L && gap <= cfg.refreshMaxSeconds() * 1000L, "다음 때는 [min, max] 초 안: " + gap);
        assertTrue(data.hasPlayerLooted(a));
        assertFalse(data.shouldReplenish(true, cfg, null, LootableData.ReplenishGate.NONE), "다시 채우기는 플레이어가 열 때만");
        assertFalse(data.shouldReplenish(true, cfg, b, LootableData.ReplenishGate.NONE), "때가 안 됐다");
        data.setNextRefill(System.currentTimeMillis() - 1);
        assertTrue(data.shouldReplenish(true, cfg, b, LootableData.ReplenishGate.NONE), "새 플레이어는 턴다");
        boolean[] seen = {true};
        assertFalse(data.shouldReplenish(true, cfg, a, canLoot -> seen[0] = canLoot), "털어 간 플레이어는 이벤트가 취소된 채로 시작");
        assertFalse(seen[0]);
        assertTrue(data.shouldReplenish(true, cfg, a, canLoot -> true), "이벤트가 취소를 풀면 채운다");
        assertTrue(data.shouldReplenish(true, replenish(false, -1), a, LootableData.ReplenishGate.NONE), "제한이 꺼져 있으면 턴다");
        assertFalse(data.shouldReplenish(true, replenish(true, 1), b, LootableData.ReplenishGate.NONE), "횟수 상한");
        data.setNextRefill(-1);
        assertFalse(data.shouldReplenish(true, cfg, b, LootableData.ReplenishGate.NONE), "예약이 없으면 안 채운다");
    }

    @Test
    void relootTimeLiftsRestriction() {
        var data = new LootableData();
        UUID a = UUID.randomUUID();
        data.setPlayerLootedState(a, true);
        var d = LootableSettings.DEFAULT;
        var never = new LootableSettings(true, true, LootableSettings.DISABLED, true, -1, d.refreshMinSeconds(), d.refreshMaxSeconds(), true);
        var zero = new LootableSettings(true, true, 0, true, -1, d.refreshMinSeconds(), d.refreshMaxSeconds(), true);
        assertFalse(data.canPlayerLoot(a, never));
        assertTrue(data.canPlayerLoot(UUID.randomUUID(), never));
        // 0 초: lastLooted < now 이면 풀린다(같은 밀리초면 아직)
        long until = System.currentTimeMillis() + 50;
        while (System.currentTimeMillis() <= until) Thread.onSpinWait();
        assertTrue(data.canPlayerLoot(a, zero));
        data.setPlayerLootedState(a, false);
        assertFalse(data.hasPlayerLooted(a));
        assertNull(data.getLastLooted(a));
    }

    /** 이벤트(gate)가 취소하면 채우지 않는다 — 기록(횟수·다음 때·털어 간 사람)이 그대로. 털 수 없는 사람이면 취소된 채로 시작한다. */
    @Test
    void cancelledReplenishLeavesContainerUntouched() {
        var data = new LootableData();
        var cfg = replenish(true, -1);
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        data.shouldClearLootTable(cfg, a, () -> { });
        data.setNextRefill(System.currentTimeMillis() - 1);
        long next = data.nextRefill(), last = data.lastFill();
        java.util.List<Boolean> starts = new java.util.ArrayList<>();
        assertFalse(data.shouldReplenish(true, cfg, b, canLoot -> { starts.add(canLoot); return false; }));
        assertFalse(data.shouldReplenish(true, cfg, a, canLoot -> { starts.add(canLoot); return false; }));
        assertEquals(java.util.List.of(true, false), starts, "털 수 없는 플레이어(a)는 취소된 채로 시작");
        assertEquals(1, data.numRefills());
        assertEquals(next, data.nextRefill());
        assertEquals(last, data.lastFill());
        assertFalse(data.hasPlayerLooted(b));
    }

    // ------------------------------------------------------------------ 저장

    @Test
    void nbtRoundTripAndPartialLoadKeepsOldValues() {
        var data = new LootableData();
        UUID a = new UUID(0x1122334455667788L, 0x99AABBCCDDEEFF00L);
        data.shouldClearLootTable(replenish(true, -1), a, () -> { });
        NbtCompound tag = new NbtCompound();
        data.save(tag);
        var root = (NbtCompound) tag.tags().get(LootableData.ROOT);
        assertEquals(data.lastFill(), root.getLong("lastFill"));
        assertEquals(data.nextRefill(), root.getLong("nextRefill"));
        assertEquals(1, root.getInt("numRefills"));
        var back = new LootableData();
        back.load(tag);
        assertEquals(data.lastFill(), back.lastFill());
        assertEquals(data.nextRefill(), back.nextRefill());
        assertEquals(1, back.numRefills());
        assertEquals(data.getLastLooted(a), back.getLastLooted(a));
        // Paper loadNbt: 없는 칸·빈 목록은 이전 값을 남긴다
        NbtCompound partial = new NbtCompound();
        NbtCompound r = new NbtCompound();
        r.putLong("nextRefill", 5L);
        partial.putCompound(LootableData.ROOT, r);
        back.load(partial);
        assertEquals(5L, back.nextRefill());
        assertEquals(data.lastFill(), back.lastFill());
        assertTrue(back.hasPlayerLooted(a));
        // 기본값뿐이면 루트를 쓰지 않는다
        NbtCompound empty = new NbtCompound();
        new LootableData().save(empty);
        assertFalse(empty.contains(LootableData.ROOT));
    }

    @Test
    void randomizableContainerKeepsItemsAndRecordWithLootTable() {
        var barrel = new BarrelBlockEntity(new Pos(1, 2, 3), -1);
        barrel.lootTable = "minecraft:chests/simple_dungeon";
        barrel.lootSeed = 7L;
        barrel.items[4] = new ItemStack(ItemContext.id("minecraft:item", "stone"), 9);
        barrel.lootableData().shouldClearLootTable(replenish(true, -1), null, () -> { });
        NbtCompound tag = barrel.saveWithFullMetadata();
        assertTrue(tag.contains(LootableData.ROOT));
        assertTrue(tag.contains("Items"), "Paper: 다시 채울 수 있는 용기는 표가 있어도 아이템을 쓴다");
        var keys = new java.util.ArrayList<>(tag.tags().keySet());
        assertTrue(keys.indexOf("LootTable") < keys.indexOf(LootableData.ROOT) && keys.indexOf(LootableData.ROOT) < keys.indexOf("LootTableSeed"), "Paper 쓰는 순서: " + keys);
        var back = (BarrelBlockEntity) BlockEntities.loadStatic(barrel.pos(), -1, tag);
        assertEquals("minecraft:chests/simple_dungeon", back.lootTable);
        assertEquals(7L, back.lootSeed);
        assertEquals(9, back.items[4].count());
        assertEquals(barrel.lootableData().nextRefill(), back.lootableData().nextRefill());
        assertNull(new DecoratedPotBlockEntity(new Pos(0, 0, 0), -1).lootableData(), "장식 항아리는 다시 채우지 않는다(Paper lootableData null)");
    }

    @Test
    void chestMinecartKeepsItemsAndRecordWithLootTable() {
        var level = new org.domi.furnace.server.block.BlockPlacementTest.TestLevel();
        var cart = AbstractMinecart.create(level, 0.5, -60, 0.5, AbstractMinecart.Type.CHEST);
        var ce = (ContainerEntity) cart;
        ce.setLootTable("minecraft:chests/abandoned_mineshaft");
        ce.chestVehicleItems()[2] = new ItemStack(ItemContext.id("minecraft:item", "stone"), 3);
        ce.lootableData().setPlayerLootedState(new UUID(1, 2), true);
        NbtCompound t = cart.save();
        assertTrue(t.contains("Items"));
        assertTrue(t.contains(LootableData.ROOT));
        var back = (ContainerEntity) Entities.load(level, t);
        assertEquals("minecraft:chests/abandoned_mineshaft", back.lootTable());
        assertEquals(3, back.chestVehicleItems()[2].count());
        assertTrue(back.lootableData().hasPlayerLooted(new UUID(1, 2)));
    }

    // ------------------------------------------------------------------ 서버 풀기 길

    @Test
    void serverUnpackKeepsTableWhenReplenishingAndResetsSeed() {
        ServerCore core = TestServers.core(tmp, new FurnaceSchedulerImpl(50_000_000L, 1));
        var chest = ChestBlockEntity.empty(0, 100, 0);
        chest.lootTable = "minecraft:chests/simple_dungeon";
        chest.lootSeed = 42L;
        core.unpackLoot(core.world(), chest, null);
        assertNull(chest.lootTable, "기본(바닐라): 처음 풀면 표를 지운다");
        assertEquals(42L, chest.lootSeed, "바닐라는 씨앗을 건드리지 않는다");

        LootableSettings.install(replenish(true, -1));
        var kept = ChestBlockEntity.empty(1, 100, 0);
        kept.lootTable = "minecraft:chests/simple_dungeon";
        kept.lootSeed = 42L;
        core.unpackLoot(core.world(), kept, null);
        assertEquals("minecraft:chests/simple_dungeon", kept.lootTable, "다시 채우기: 표를 남긴다");
        assertEquals(0L, kept.lootSeed, "reset-seed-on-fill");
        assertEquals(1, kept.lootableData().numRefills());
        long next = kept.lootableData().nextRefill();
        core.unpackLoot(core.world(), kept, null);   // 깔때기 등 플레이어 없는 풀기
        assertEquals(1, kept.lootableData().numRefills(), "플레이어 없이 다시 채우지 않는다");
        assertEquals(next, kept.lootableData().nextRefill());

        var forced = new org.domi.furnace.server.block.entity.ShulkerBoxBlockEntity(new Pos(2, 100, 0), -1);
        forced.lootTable = "minecraft:chests/simple_dungeon";
        forced.lootableData().shouldClearLootTable(replenish(true, -1), null, () -> { });   // 이미 한 번 채움
        core.unpackLoot(core.world(), forced, null, true);
        assertNull(forced.lootTable, "셜커 상자를 플레이어가 부수면 채우지 않아도 표를 지운다");
    }
}
