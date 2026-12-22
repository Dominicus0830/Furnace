package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.thread.PrimaryThread;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 접속하지 않은 플레이어의 저장 파일 다리(docs/compat/offline-players-2026-12-22.md). 객체 전체의 왕복은 {@code OfflinePlayerShellTest}(전체 껍데기). */
class NmsPlayerFilesTest {

    @BeforeAll
    static void bukkit() { Bukkit.setServer(CraftServer.INSTANCE); }

    /** 달라진 키만 옮긴다: 읽은 뒤 다른 플러그인이 파일에 쓴 것과 이 서버가 모르는 키가 남는다. */
    @Test
    void savingKeepsKeysTheObjectDoesNotChange() {
        CompoundTag base = tag(t -> { t.putInt("Health", 20); t.putInt("Gone", 1); t.put("bukkit", tag(b -> { b.putInt("mine", 1); b.putInt("other", 1); })); });
        CompoundTag now = tag(t -> { t.putInt("Health", 5); t.put("bukkit", tag(b -> { b.putInt("mine", 2); b.putInt("other", 1); })); });
        CompoundTag file = tag(t -> { t.putInt("Health", 20); t.putInt("Gone", 1); t.putInt("Unknown", 7);
            t.put("bukkit", tag(b -> { b.putInt("mine", 1); b.putInt("other", 9); })); });
        CompoundTag out = NmsPlayerFiles.merge(base, now, file);
        assertEquals(5, out.getInt("Health"));
        assertFalse(out.contains("Gone"));
        assertEquals(7, out.getInt("Unknown"));
        assertEquals(2, out.getCompound("bukkit").getInt("mine"));
        assertEquals(9, out.getCompound("bukkit").getInt("other"));
    }

    private static CompoundTag tag(java.util.function.Consumer<CompoundTag> fill) {
        CompoundTag t = new CompoundTag();
        fill.accept(t);
        return t;
    }

    @Test
    void aPlayerWithoutAFileLoadsNothing() {
        try (var server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
                var scope = PrimaryThread.enter()) {
            org.bukkit.Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);   // 이 시험만 돌려도 되게
            assertTrue(NmsPlayerFiles.load("Nobody", UUID.randomUUID().toString()).isEmpty());
            assertTrue(NmsPlayerFiles.load("Nobody", "not-a-uuid").isEmpty());
        }
    }

    /** 구간 밖(비동기 작업)에서 저장하다가 그 안에서 같은 파일을 다시 읽어도(InvSee++ 의 가짜 플레이어) 제 자리를 기다리지 않는다. */
    @Test
    void readingInsideASaveOutsideASectionDoesNotWaitForItself() {
        try (var server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start()) {
            org.bukkit.Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);   // 이 시험만 돌려도 되게
            UUID id = UUID.randomUUID();
            assertTrue(NmsPlayerFiles.editing(id, () -> NmsPlayerFiles.load("Nobody", id.toString())).isEmpty());
            var other = java.util.concurrent.CompletableFuture.supplyAsync(() -> NmsPlayerFiles.load("Nobody", id.toString()));
            assertTrue(other.join().isEmpty(), "끝난 뒤에는 자리가 남지 않는다");
        }
    }

    /** 이벤트 처리기 구간: 안에서 표시가 열리고 닫혀도 자리는 구간이 끝날 때 한 번 놓인다. */
    @Test
    void aSectionEndsOnceAfterNestedScopes() {
        var ran = new java.util.concurrent.atomic.AtomicInteger();
        assertFalse(PrimaryThread.atEnd(ran::incrementAndGet));
        try (var section = PrimaryThread.section()) {
            assertTrue(PrimaryThread.atEnd(ran::incrementAndGet));
            try (var inner = PrimaryThread.section()) { }
            try (var scope = PrimaryThread.enter()) { }
            assertEquals(0, ran.get());
        }
        assertEquals(1, ran.get());
        assertFalse(PrimaryThread.atEnd(ran::incrementAndGet));
    }
}
