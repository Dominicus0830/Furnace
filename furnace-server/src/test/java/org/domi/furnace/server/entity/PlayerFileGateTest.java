package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** 접속과 플러그인의 저장 파일 고치기가 겹치지 않는가(docs/compat/offline-players-2026-12-22.md 3장). */
@Timeout(30)
class PlayerFileGateTest {

    final UUID id = UUID.randomUUID();
    final String name = "Gate" + id.toString().substring(0, 6);

    @AfterEach
    void nothingLeaks() { assertEquals(0, PlayerFileGate.liveEntries()); }

    private PlayerFileGate.Enter enter(Runnable again) { return PlayerFileGate.enter(id, name, PlayerFileGate.writeStamp(id), again); }

    @Test
    void aLoginWaitsForEveryWatcherAndEditor() {
        AtomicInteger woken = new AtomicInteger();
        var watchId = PlayerFileGate.watch(id);
        var edit = PlayerFileGate.edit(id, this);
        assertEquals(PlayerFileGate.Enter.WAIT, enter(woken::incrementAndGet));
        watchId.release();
        assertEquals(0, woken.get(), "고치는 자리가 남았다");
        edit.release();
        edit.release();   // 두 번 놓아도 된다
        assertEquals(1, woken.get());
        assertEquals(PlayerFileGate.Enter.GO, enter(() -> {}));
        PlayerFileGate.entered(id, name);
    }

    @Test
    void watchingTheNameBlocksTheLoginToo() {
        AtomicInteger woken = new AtomicInteger();
        var byName = PlayerFileGate.watchName(name.toUpperCase(java.util.Locale.ROOT));
        assertEquals(PlayerFileGate.Enter.WAIT, enter(woken::incrementAndGet));
        byName.release();
        assertEquals(1, woken.get());
    }

    /** 읽은 뒤 플러그인이 쓴 파일로 들어오면 고친 것이 사라지고 꺼낸 아이템이 돌아온다(복사). */
    @Test
    void aLoginThatReadBeforeAPluginWriteReadsAgain() {
        long stamp = PlayerFileGate.writeStamp(id);
        PlayerFileGate.written(id);
        assertEquals(PlayerFileGate.Enter.REREAD, PlayerFileGate.enter(id, name, stamp, () -> {}));
        assertEquals(PlayerFileGate.Enter.GO, enter(() -> {}));
        PlayerFileGate.entered(id, name);
    }

    @Test
    void aPluginLooksAgainAfterAPlayerWhoIsComingIn() throws Exception {
        assertEquals(PlayerFileGate.Enter.GO, enter(() -> {}));
        var looked = CompletableFuture.supplyAsync(() -> PlayerFileGate.watch(id) == null);
        var edited = CompletableFuture.supplyAsync(() -> PlayerFileGate.edit(id, "editor"));
        Thread.sleep(100);
        assertFalse(looked.isDone());
        assertFalse(edited.isDone());
        assertNull(PlayerFileGate.watch(id), "들이는 스레드 자신(접속 이벤트 안의 플러그인)은 기다리지 않는다");
        PlayerFileGate.entered(id, name);
        assertTrue(looked.get(5, TimeUnit.SECONDS));
        edited.get(5, TimeUnit.SECONDS).release();
    }

    @Test
    void onlyOneEditorAtATimeButTheSameOneNests() throws Exception {
        var a = PlayerFileGate.edit(id, "a");
        var again = PlayerFileGate.edit(id, "a");
        assertNotNull(again);
        var other = CompletableFuture.supplyAsync(() -> PlayerFileGate.edit(id, "b"));
        again.release();
        Thread.sleep(50);
        assertFalse(other.isDone());
        a.release();
        other.get(5, TimeUnit.SECONDS).release();
    }

    @Test
    void aLoginThatGaveUpIsNotWoken() {
        AtomicInteger woken = new AtomicInteger();
        Runnable again = woken::incrementAndGet;
        var hold = PlayerFileGate.watch(id);
        assertEquals(PlayerFileGate.Enter.WAIT, enter(again));
        PlayerFileGate.giveUp(id, name, again);
        hold.release();
        assertEquals(0, woken.get());
    }
}
