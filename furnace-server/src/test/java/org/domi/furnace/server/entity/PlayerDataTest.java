// 플레이어 위치 NBT write→read 라운드트립
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlayerDataTest {

    @Test
    void writeRead_position(@TempDir Path dir) throws Exception {
        UUID id = UUID.randomUUID();
        ItemStack[] slots = new ItemStack[46];
        java.util.Arrays.fill(slots, ItemStack.EMPTY);
        slots[36] = new ItemStack(123, 64, org.domi.furnace.server.item.ComponentPatch.of(java.util.Map.of("minecraft:custom_model_data", 3)));
        PlayerData.save(dir, id, 12.5, -60, -7.25, 90f, 10f, true, slots);
        PlayerData.Snapshot snapshot = PlayerData.load(dir, id);
        assertNotNull(snapshot);
        assertEquals(12.5, snapshot.x());
        assertEquals(-60, snapshot.y());
        assertEquals(-7.25, snapshot.z());
        assertEquals(90f, snapshot.yaw());
        assertEquals(10f, snapshot.pitch());
        assertTrue(snapshot.onGround());
        assertEquals(123, snapshot.slots()[36].itemId());
        assertEquals(64, snapshot.slots()[36].count());
        assertEquals(org.domi.furnace.server.item.ComponentPatch.of(java.util.Map.of("minecraft:custom_model_data", 3)), snapshot.slots()[36].patch());
        assertNull(PlayerData.load(dir, UUID.randomUUID())); // 없음
    }

    /** 여러 스레드가 같은 플레이어를 동시에 저장해도 파일이 깨지지 않고(.corrupt 없음) 항상 읽혀야 한다. */
    @Test
    void concurrentSaves_neverCorruptTheFile(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        java.util.UUID id = java.util.UUID.randomUUID();
        ItemStack[] slots = new ItemStack[46];
        java.util.Arrays.fill(slots, ItemStack.EMPTY);
        PlayerData.save(dir, id, 0, 0, 0, 0f, 0f, true, slots);
        var pool = java.util.concurrent.Executors.newFixedThreadPool(8);
        java.util.List<java.util.concurrent.Future<?>> fs = new java.util.ArrayList<>();
        for (int t = 0; t < 6; t++) {
            final int tt = t;
            fs.add(pool.submit(() -> { for (int i = 0; i < 150; i++) PlayerData.save(dir, id, tt, i, 0, 0f, 0f, true, slots); }));
        }
        for (int t = 0; t < 2; t++) {
            fs.add(pool.submit(() -> { for (int i = 0; i < 150; i++) assertNotNull(PlayerData.load(dir, id)); }));
        }
        for (var f : fs) f.get();
        pool.shutdown();
        assertNotNull(PlayerData.load(dir, id));
        try (var st = java.nio.file.Files.list(dir.resolve("playerdata"))) {
            // 바닐라처럼 <uuid>.dat 과 이전본 <uuid>.dat_old 만 남고 임시/손상 파일은 없어야 한다.
            assertEquals(java.util.Set.of(id + ".dat", id + ".dat_old"),
                    st.map(p -> p.getFileName().toString()).collect(java.util.stream.Collectors.toSet()));
        }
    }

    /** 있을 때만 쓰는 칸은 없어지면 파일에서도 사라져야 한다 — 남으면 끝난 효과·내려놓은 앵무새가 재접속 때 되살아난다. */
    @Test
    void optionalFieldsDisappearFromTheFile(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) {
        java.util.UUID id = java.util.UUID.randomUUID();
        ItemStack[] slots = new ItemStack[46];
        java.util.Arrays.fill(slots, ItemStack.EMPTY);
        var full = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        for (String k : new String[] {"active_effects", "ShoulderEntityLeft", "ShoulderEntityRight", "current_explosion_impact_pos"}) {
            full.putCompound(k, new org.domi.furnace.server.net.io.nbt.NbtCompound());
        }
        for (String k : new String[] {"Glowing", "Silent", "NoGravity", "CustomNameVisible", "TicksFrozen"}) full.putInt(k, 1);
        PlayerData.save(dir, id, 0, 0, 0, 0f, 0f, true, slots, full);
        for (String k : full.tags().keySet()) assertTrue(PlayerData.load(dir, id).root().contains(k), k);
        PlayerData.save(dir, id, 0, 0, 0, 0f, 0f, true, slots, new org.domi.furnace.server.net.io.nbt.NbtCompound());
        for (String k : full.tags().keySet()) assertFalse(PlayerData.load(dir, id).root().contains(k), k);
    }

    /** 늦게 도착한(오래된 시퀀스) 저장이 최신 저장을 덮어쓰면 안 된다. */
    @Test
    void staleSequencedSave_doesNotOverwriteNewer(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) {
        java.util.UUID id = java.util.UUID.randomUUID();
        ItemStack[] slots = new ItemStack[46];
        java.util.Arrays.fill(slots, ItemStack.EMPTY);
        long older = PlayerData.nextSeq();
        long newer = PlayerData.nextSeq();
        PlayerData.saveSequenced(newer, dir, id, 2, 0, 0, 0f, 0f, true, slots);
        PlayerData.saveSequenced(older, dir, id, 1, 0, 0, 0f, 0f, true, slots);
        assertEquals(2.0, PlayerData.load(dir, id).x());
    }

    /** 네더에 들어온 자리(nether_travel 의 시작점)는 저장했다 다시 읽고, 네더를 떠나 없어지면 파일에서도 지운다. */
    @Test
    void enteredNetherPositionSurvivesARestart(@TempDir Path dir) throws Exception {
        UUID id = UUID.randomUUID();
        var p = new Player(5, id, "A", new io.netty.channel.embedded.EmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.enteredNetherPosition = new double[] {8.5, -60, -9.5};
        PlayerData.save(dir, id, 0, 64, 0, 0, 0, true, p.inventory().snapshot(), PlayerData.detachedNbt(p, p.inventory().snapshot(), p.enderChest().snapshot(), 0));
        var back = new Player(6, id, "A", new io.netty.channel.embedded.EmbeddedChannel());
        back.loadEnteredNether(PlayerData.load(dir, id).root());
        assertArrayEquals(new double[] {8.5, -60, -9.5}, back.enteredNetherPosition);
        p.enteredNetherPosition = null;
        PlayerData.save(dir, id, 0, 64, 0, 0, 0, true, p.inventory().snapshot(), PlayerData.detachedNbt(p, p.inventory().snapshot(), p.enderChest().snapshot(), 0));
        assertFalse(PlayerData.load(dir, id).root().tags().containsKey("enteredNetherPosition"));
    }
}
