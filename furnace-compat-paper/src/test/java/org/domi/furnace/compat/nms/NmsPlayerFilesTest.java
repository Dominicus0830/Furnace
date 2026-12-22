package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.thread.PrimaryThread;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** 접속하지 않은 플레이어의 저장 파일 다리(docs/compat/offline-players-2026-12-22.md). 객체 전체의 왕복은 {@code OfflinePlayerShellTest}(전체 껍데기). */
class NmsPlayerFilesTest {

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
            assertTrue(NmsPlayerFiles.load("Nobody", UUID.randomUUID().toString()).isEmpty());
            assertTrue(NmsPlayerFiles.load("Nobody", "not-a-uuid").isEmpty());
        }
    }
}
