// 점검 묶음 마: 저장 백엔드 공급자 저장소 — namespace 규칙, 다른 플러그인 키 거절, 같은 플러그인은 바꾸기, 꺼지면 빠짐, 닫힌 등록기.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.api.storage.MemoryChunkStorage;
import org.domi.furnace.api.storage.WorldStorageProvider;
import org.junit.jupiter.api.Test;

class StorageStoreTest {

    @Test
    void registrationRules() {
        StorageStore store = new StorageStore();
        WorldStorageProvider a = c -> new MemoryChunkStorage(), b = c -> new MemoryChunkStorage();
        var r = store.registrar("Alpha", "alpha", null);
        assertEquals("alpha:db", r.worldStorage("db", a), "namespace 가 없으면 자기 것을 붙인다");
        assertSame(a, store.world("alpha:db"));
        assertThrows(IllegalArgumentException.class, () -> r.worldStorage("beta:x", a), "남의 namespace");
        assertThrows(IllegalArgumentException.class, () -> r.worldStorage("alpha:Bad Key", a), "키 형식");
        r.worldStorage("alpha:db", b);
        assertSame(b, store.world("alpha:db"), "같은 플러그인은 바꾼다(핫 리로드)");
        var other = store.registrar("Other", "alpha", null);
        assertThrows(IllegalArgumentException.class, () -> other.worldStorage("alpha:db", a), "다른 플러그인이 쓰는 키");
        r.close();
        assertThrows(IllegalStateException.class, () -> r.worldStorage("alpha:late", a), "처리기 밖에서는 등록 못 한다");
        assertEquals("Alpha", store.ownerOf("alpha:db"));
        assertEquals(java.util.Set.of("alpha:db"), store.worldKeys());
        store.removeOwner("Alpha");
        assertNull(store.world("alpha:db"), "꺼지면 빠진다(새로 여는 월드는 못 찾는다)");
    }

    @Test
    void playerStorageRegistration() {
        StorageStore store = new StorageStore();
        org.domi.furnace.api.storage.PlayerStorageProvider a = dir -> new org.domi.furnace.api.storage.MemoryPlayerStorage();
        var r = store.registrar("Alpha", "alpha", null);
        assertEquals("alpha:players", r.playerStorage("players", a));
        assertSame(a, store.players("alpha:players"));
        assertNull(store.world("alpha:players"), "월드와 플레이어 키는 따로");
        assertThrows(IllegalArgumentException.class, () -> store.registrar("Other", "alpha", null).playerStorage("alpha:players", a));
        store.removeOwner("Alpha");
        assertNull(store.players("alpha:players"));
    }
}
