// save-all·종료 저장 하나가 아직 레인에 넣지 못한 것. 첫 회차에 정해지고 그 뒤로는 줄기만 한다 — 회차마다 그때의 dirty 를 다시 세면 틱이 도는 동안
// 새로 바뀌는 청크를 쫓느라 끝나지 않는다. 청크는 저장본을 떠 레인에 넣은 뒤에만 빠지므로, 도중에 실패한 것은(메모리 부족 등) 남아서 다시 시도된다.
package org.domi.furnace.server.world;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 여러 region 스레드가 함께 고친다. */
final class SaveSweep {

    private static final Logger log = LoggerFactory.getLogger(SaveSweep.class);

    static {   // catch 의 예외 종류를 미리 찾아 둔다(SafeLog.probe)
        try { throw org.domi.furnace.server.SafeLog.probe(); } catch (Throwable ignored) { }
    }

    /** 메모리 부족이 아닌 까닭으로 이만큼 실패한 청크는 그만둔다(다시 해도 같다). */
    static final int MAX_FAILURES = 3;

    /** 청크 키 → 메모리 부족이 아닌 실패 수. */
    private final LongTable<Integer> chunks = new LongTable<>();
    /** 엔티티·POI 저장본을 뜨다 실패한 청크. */
    private final LongTable<Integer> entities = new LongTable<>();
    private final AtomicInteger gaveUp = new AtomicInteger();
    private final AtomicLong saved = new AtomicLong();
    private volatile boolean logged;

    void addChunk(long key) { chunks.put(key, 0); }

    boolean hasChunk(long key) { return chunks.containsKey(key); }

    void chunkSaved(long key) {
        chunks.remove(key);
        saved.incrementAndGet();
    }

    void chunkFailed(long key, Throwable t) { failed(chunks, key, t); }

    void entitiesFailed(long key, Throwable t) { failed(entities, key, t); }

    void entitiesSaved(long key) { entities.remove(key); }

    long[] entityKeys() { return entities.isEmpty() ? new long[0] : entities.keys(); }

    /** 청크 하나에 매이지 않은 일(탈것·습격 등)이 실패했다. */
    void stepFailed(Throwable t) {
        gaveUp.incrementAndGet();
        report(t);
    }

    private void failed(LongTable<Integer> table, long key, Throwable t) {
        if (World.outOfMemory(t)) {   // 자리가 나면 된다 — 마감까지 다시 해 본다
            if (table == entities) table.put(key, 0);
        } else if (table.merge(key, 1, Integer::sum) >= MAX_FAILURES) {
            table.remove(key);
            gaveUp.incrementAndGet();
        }
        report(t);
    }

    /** 첫 실패만 적는다 — 메모리가 모자라면 청크 수만큼 되풀이된다. */
    private void report(Throwable t) {
        if (logged) return;
        logged = true;
        try {
            log.error(Lang.t("world.save-step-failed", Lang.t("world.what-save")), t);
        } catch (OutOfMemoryError ignored) {
            // 적을 메모리도 없다
        }
    }

    /** 그 사이 내려갔거나(내리며 저장했다) 자동 저장이 먼저 쓴 청크를 뺀다. region 의 일이 끝난 뒤 저장 스레드에서. */
    void prune(World w) {
        if (!chunks.isEmpty()) {
            for (long k : chunks.keys()) {
                ChunkColumn col = w.loadedChunk(Regionizer.chunkX(k), Regionizer.chunkZ(k));
                if (col == null || !col.dirty()) chunks.remove(k);
            }
        }
        if (!entities.isEmpty()) {
            for (long k : entities.keys()) if (w.loadedChunk(Regionizer.chunkX(k), Regionizer.chunkZ(k)) == null) entities.remove(k);
        }
    }

    /** 다시 해 볼 것(청크·엔티티 묶음) 수. */
    int remaining() { return chunks.size() + entities.size(); }

    /** 저장하지 못한 것 모두(그만둔 것 포함). */
    int unsaved() { return remaining() + gaveUp.get(); }

    long saved() { return saved.get(); }
}
